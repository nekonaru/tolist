package com.tolist.app.domain

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Optional passphrase encryption for backup files.
 *
 * File format: the magic header "TLST1", a 16 byte random salt, a 12 byte
 * random IV, then the AES-256-GCM ciphertext with its 16 byte tag. The key is
 * PBKDF2-HMAC-SHA256 over the passphrase and the salt. Every export draws a
 * fresh salt and IV, so two exports of the same data never share a key stream.
 *
 * Nothing here stores the passphrase. The derived key bytes are wiped after
 * use, and the PBKDF2 password buffer is cleared, which is the most a JVM
 * process can do while the garbage collector still owns the key copies.
 *
 * The decrypt functions stream their output before GCM can verify the tag, so
 * a caller that gets false must discard whatever was written to the target.
 */
object BackupCrypto {
    /** "TLST1" as bytes, the first five bytes of every encrypted backup. */
    val MAGIC: ByteArray = byteArrayOf(0x54, 0x4C, 0x53, 0x54, 0x31)
    const val SALT_BYTES = 16
    const val IV_BYTES = 12
    const val TAG_BITS = 128
    const val KEY_BITS = 256

    /** OWASP's current floor for PBKDF2-HMAC-SHA256. */
    const val ITERATIONS = 600_000

    const val HEADER_BYTES = 5 + SALT_BYTES + IV_BYTES

    /** Same ceiling as the import path, so a decrypted file cannot be bigger. */
    const val MAX_INPUT_BYTES = 250_000_000L

    private const val BUFFER_BYTES = 16 * 1024
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val KEY_FACTORY = "PBKDF2WithHmacSHA256"

    fun hasMagicHeader(header: ByteArray): Boolean =
        header.size >= MAGIC.size && MAGIC.indices.all { header[it] == MAGIC[it] }

    /** Reads only the first bytes of [file] to tell an encrypted backup apart. */
    fun isEncrypted(file: File): Boolean = file.inputStream().use { input ->
        val header = ByteArray(MAGIC.size)
        val read = readFully(input, header)
        hasMagicHeader(header.copyOf(read))
    }

    /**
     * Writes an encrypted copy of [plain] to [target]. Returns false when the
     * source is over the size cap or the cipher fails; the target is then
     * incomplete and belongs to the caller to delete.
     */
    fun encrypt(plain: InputStream, target: OutputStream, passphrase: CharArray): Boolean {
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        var rawKey: ByteArray? = null
        return try {
            rawKey = deriveKey(passphrase, salt)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(rawKey, "AES"), GCMParameterSpec(TAG_BITS, iv))
            target.write(MAGIC)
            target.write(salt)
            target.write(iv)
            val buffer = ByteArray(BUFFER_BYTES)
            var total = 0L
            while (true) {
                val read = plain.read(buffer)
                if (read < 0) break
                total += read
                if (total > MAX_INPUT_BYTES) return false
                target.write(cipher.update(buffer, 0, read))
            }
            target.write(cipher.doFinal())
            target.flush()
            true
        } catch (e: Exception) {
            false
        } finally {
            rawKey?.fill(0)
        }
    }

    /**
     * Reads an encrypted stream from [source] and writes the plaintext to
     * [target]. Returns false for a wrong passphrase, tampered data or a file
     * over the size cap.
     */
    fun decrypt(source: InputStream, target: OutputStream, passphrase: CharArray): Boolean {
        val header = ByteArray(HEADER_BYTES)
        if (readFully(source, header) != HEADER_BYTES) return false
        if (!hasMagicHeader(header)) return false
        val salt = header.copyOfRange(MAGIC.size, MAGIC.size + SALT_BYTES)
        val iv = header.copyOfRange(MAGIC.size + SALT_BYTES, HEADER_BYTES)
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
}
