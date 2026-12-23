package com.tolist.app.domain

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.io.PushbackInputStream
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Optional passphrase encryption for backup files.
 *
 * TLST2 is what every new export writes: the header "TLST2", a 16 byte random
 * salt and an 8 byte random nonce prefix, then a sequence of AES-256-GCM
 * chunks of at most 1 MiB of plaintext. A chunk nonce is the prefix followed
 * by the 4 byte big endian chunk counter, and its AAD holds the counter and
 * whether it is the final chunk, so a reordered or truncated file fails the
 * tag check. A full chunk is never final: a file whose plaintext ends exactly
 * on a chunk boundary closes with an empty final chunk. A reader only holds
 * one chunk, so a restore never buffers the whole backup.
 *
 * TLST1 stays readable: "TLST1", salt, a 12 byte IV, then one AES-GCM stream
 * over the whole file. Some providers buffer the entire ciphertext before
 * they verify the tag, so an old file can still need a lot of memory.
 *
 * The key is PBKDF2-HMAC-SHA256 over the passphrase and the salt. Every
 * export draws a fresh salt and nonce prefix, so two exports of the same
 * data never share a key stream.
 *
 * Nothing here stores the passphrase. The derived key bytes are wiped after
 * use, and the PBKDF2 password buffer is cleared, which is the most a JVM
 * process can do while the garbage collector still owns the key copies.
 *
 * The decrypt functions stream their output before GCM can verify a tag, so
 * a caller that gets false must discard whatever was written to the target.
 */
object BackupCrypto {
    /** "TLST1" as bytes, the header of the legacy single-stream format. */
    val MAGIC: ByteArray = byteArrayOf(0x54, 0x4C, 0x53, 0x54, 0x31)

    /** "TLST2" as bytes, the header of the chunked format new exports use. */
    val MAGIC2: ByteArray = byteArrayOf(0x54, 0x4C, 0x53, 0x54, 0x32)

    const val SALT_BYTES = 16
    const val IV_BYTES = 12
    const val NONCE_PREFIX_BYTES = 8
    const val TAG_BITS = 128
    const val TAG_BYTES = TAG_BITS / 8
    const val KEY_BITS = 256

    /** Plaintext per TLST2 chunk: small enough to keep a restore in a few MB. */
    const val CHUNK_BYTES = 1 shl 20

    /** OWASP's current floor for PBKDF2-HMAC-SHA256. */
    const val ITERATIONS = 600_000

    /** TLST1 header: magic, salt and IV. */
    const val HEADER_BYTES = 5 + SALT_BYTES + IV_BYTES

    /** TLST2 header: magic, salt and nonce prefix. */
    const val HEADER2_BYTES = 5 + SALT_BYTES + NONCE_PREFIX_BYTES

    /** Same ceiling as the import path, so a decrypted file cannot be bigger. */
    const val MAX_INPUT_BYTES = BackupLimits.MAX_BACKUP_BYTES

    private const val BUFFER_BYTES = 16 * 1024
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val KEY_FACTORY = "PBKDF2WithHmacSHA256"
    private const val COUNTER_BYTES = 4
    private const val FINAL_FLAG_BYTES = 1

    fun hasMagicHeader(header: ByteArray): Boolean =
        hasMagic(header, MAGIC) || hasMagic(header, MAGIC2)

    private fun hasMagic(header: ByteArray, magic: ByteArray): Boolean =
        header.size >= magic.size && magic.indices.all { header[it] == magic[it] }

    /** Reads only the first bytes of [file] to tell an encrypted backup apart. */
    fun isEncrypted(file: File): Boolean = file.inputStream().use { input ->
        val header = ByteArray(MAGIC.size)
        val read = readFully(input, header)
        hasMagicHeader(header.copyOf(read))
    }

    /**
     * Writes an encrypted copy of [plain] to [target] in the TLST2 format.
     * Returns false when the source is over the size cap or the cipher fails;
     * the target is then incomplete and belongs to the caller to delete.
     */
    fun encrypt(plain: InputStream, target: OutputStream, passphrase: CharArray): Boolean {
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val prefix = ByteArray(NONCE_PREFIX_BYTES).also(random::nextBytes)
        var rawKey: ByteArray? = null
        return try {
            rawKey = deriveKey(passphrase, salt)
            target.write(MAGIC2)
            target.write(salt)
            target.write(prefix)
            val input = PushbackInputStream(plain, 1)
            val buffer = ByteArray(CHUNK_BYTES)
            var total = 0L
            var counter = 0
            while (true) {
                val read = readUpTo(input, buffer)
                total += read
                if (total > MAX_INPUT_BYTES) return false
                // Look one byte ahead so a full chunk at the end is known
                // before it is written.
                val next = input.read()
                val atEnd = next < 0
                if (!atEnd) input.unread(next)
                if (read == CHUNK_BYTES && atEnd) {
                    // A full chunk is never final, so the reader can tell a
                    // complete file from one cut at a chunk boundary.
                    if (!writeChunk(target, rawKey, prefix, counter++, buffer, read, final = false)) return false
                    if (!writeChunk(target, rawKey, prefix, counter++, buffer, 0, final = true)) return false
                    break
                }
                if (!writeChunk(target, rawKey, prefix, counter++, buffer, read, final = atEnd)) return false
                if (atEnd) break
            }
            target.flush()
            true
        } catch (e: Exception) {
            false
        } finally {
            rawKey?.fill(0)
            salt.fill(0)
            prefix.fill(0)
        }
    }

    /**
     * Reads an encrypted stream from [source] and writes the plaintext to
     * [target]. Both TLST1 and TLST2 are accepted. Returns false for a wrong
     * passphrase, tampered data or a file over the size cap.
     */
    fun decrypt(source: InputStream, target: OutputStream, passphrase: CharArray): Boolean {
        val magic = ByteArray(MAGIC.size)
        if (readFully(source, magic) != magic.size) return false
        return when {
            hasMagic(magic, MAGIC) -> decryptTlst1(source, target, passphrase)
            hasMagic(magic, MAGIC2) -> decryptTlst2(source, target, passphrase)
            else -> false
        }
    }

    /** The legacy single-stream format. Kept so old backups still restore. */
    private fun decryptTlst1(source: InputStream, target: OutputStream, passphrase: CharArray): Boolean {
        val rest = ByteArray(SALT_BYTES + IV_BYTES)
        if (readFully(source, rest) != rest.size) return false
        val salt = rest.copyOfRange(0, SALT_BYTES)
        val iv = rest.copyOfRange(SALT_BYTES, rest.size)
        var rawKey: ByteArray? = null
        return try {
            rawKey = deriveKey(passphrase, salt)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(rawKey, "AES"), GCMParameterSpec(TAG_BITS, iv))
            val buffer = ByteArray(BUFFER_BYTES)
            var total = 0L
            while (true) {
                val read = source.read(buffer)
                if (read < 0) break
                total += read
                if (total > MAX_INPUT_BYTES) return false
                target.write(cipher.update(buffer, 0, read))
            }
            target.write(cipher.doFinal())
            target.flush()
            true
        } catch (e: Exception) {
            // A wrong passphrase or any changed byte fails the GCM tag check.
            false
        } finally {
            rawKey?.fill(0)
            salt.fill(0)
            iv.fill(0)
        }
    }

    /** The chunked format: one independently authenticated 1 MiB chunk at a time. */
    private fun decryptTlst2(source: InputStream, target: OutputStream, passphrase: CharArray): Boolean {
        val rest = ByteArray(SALT_BYTES + NONCE_PREFIX_BYTES)
        if (readFully(source, rest) != rest.size) return false
        val salt = rest.copyOfRange(0, SALT_BYTES)
        val prefix = rest.copyOfRange(SALT_BYTES, rest.size)
        var rawKey: ByteArray? = null
        return try {
            rawKey = deriveKey(passphrase, salt)
            val chunk = ByteArray(CHUNK_BYTES + TAG_BYTES)
            var total = 0L
            var counter = 0
            while (true) {
                val read = readFully(source, chunk)
                // A final chunk is at least its tag. Nothing left means the
                // file was cut after a full chunk, which is not a valid end.
                if (read < TAG_BYTES) return false
                val final = read < chunk.size
                val plain = decryptChunk(rawKey, prefix, counter, chunk, read, final) ?: return false
                total += plain.size
                if (total > MAX_INPUT_BYTES) return false
                target.write(plain)
                counter++
                if (final) break
            }
            target.flush()
            true
        } catch (e: Exception) {
            false
        } finally {
            rawKey?.fill(0)
            salt.fill(0)
            prefix.fill(0)
        }
    }

    private fun writeChunk(
        target: OutputStream,
        key: ByteArray,
        prefix: ByteArray,
        counter: Int,
        data: ByteArray,
        length: Int,
        final: Boolean,
    ): Boolean = try {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, nonce(prefix, counter)))
        cipher.updateAAD(aad(counter, final))
        target.write(cipher.doFinal(data, 0, length))
        true
    } catch (e: Exception) {
        false
    }

    private fun decryptChunk(
        key: ByteArray,
        prefix: ByteArray,
        counter: Int,
        data: ByteArray,
        length: Int,
        final: Boolean,
    ): ByteArray? = try {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, nonce(prefix, counter)))
        cipher.updateAAD(aad(counter, final))
        cipher.doFinal(data, 0, length)
    } catch (e: Exception) {
        null
    }

    private fun nonce(prefix: ByteArray, counter: Int): ByteArray {
        val nonce = prefix.copyOf(NONCE_PREFIX_BYTES + COUNTER_BYTES)
        putCounter(nonce, NONCE_PREFIX_BYTES, counter)
        return nonce
    }

    private fun aad(counter: Int, final: Boolean): ByteArray {
        val aad = ByteArray(MAGIC2.size + COUNTER_BYTES + FINAL_FLAG_BYTES)
        MAGIC2.copyInto(aad)
        putCounter(aad, MAGIC2.size, counter)
        aad[aad.lastIndex] = if (final) 1 else 0
        return aad
    }

    private fun putCounter(target: ByteArray, offset: Int, counter: Int) {
        target[offset] = (counter ushr 24).toByte()
        target[offset + 1] = (counter ushr 16).toByte()
        target[offset + 2] = (counter ushr 8).toByte()
        target[offset + 3] = counter.toByte()
    }

    /** Encrypts [plain] in memory. Null when the cipher fails or the input is too big. */
    fun encryptBytes(plain: ByteArray, passphrase: CharArray): ByteArray? =
        ByteArrayOutputStream().use { out ->
            if (encrypt(ByteArrayInputStream(plain), out, passphrase)) out.toByteArray() else null
        }

    /** Decrypts [data] in memory. Null for a wrong passphrase or tampered data. */
    fun decryptBytes(data: ByteArray, passphrase: CharArray): ByteArray? =
        ByteArrayOutputStream().use { out ->
            if (decrypt(ByteArrayInputStream(data), out, passphrase)) out.toByteArray() else null
        }

    private fun deriveKey(passphrase: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(passphrase, salt, ITERATIONS, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance(KEY_FACTORY).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    /** Fills [buffer] as far as [input] allows and returns how many bytes it holds. */
    private fun readFully(input: InputStream, buffer: ByteArray): Int {
        var offset = 0
        while (offset < buffer.size) {
            val read = input.read(buffer, offset, buffer.size - offset)
            if (read < 0) break
            offset += read
        }
        return offset
    }

    /** Fills [buffer] unless the stream ends first, and returns the byte count. */
    private fun readUpTo(input: InputStream, buffer: ByteArray): Int {
        var offset = 0
        while (offset < buffer.size) {
            val read = input.read(buffer, offset, buffer.size - offset)
            if (read < 0) break
            offset += read
        }
        return offset
    }
}
