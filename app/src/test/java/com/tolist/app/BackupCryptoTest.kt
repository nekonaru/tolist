package com.tolist.app

import com.tolist.app.domain.BackupCrypto
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure JVM tests for the backup passphrase encryption. */
class BackupCryptoTest {
    private val passphrase = "correct horse battery staple".toCharArray()
    private val payload = ByteArray(4096) { index -> (index % 251).toByte() }

    private fun encrypt(data: ByteArray = payload, pass: CharArray = passphrase): ByteArray {
        val encrypted = BackupCrypto.encryptBytes(data, pass.copyOf())
        assertNotNull("encryption should succeed", encrypted)
        return encrypted!!
    }

    @Test
    fun roundtripRestoresThePlaintext() {
        val encrypted = encrypt()
        val decrypted = BackupCrypto.decryptBytes(encrypted, passphrase.copyOf())
        assertArrayEquals(payload, decrypted)
    }

    @Test
    fun emptyPayloadRoundtrips() {
        val encrypted = encrypt(ByteArray(0))
        assertArrayEquals(ByteArray(0), BackupCrypto.decryptBytes(encrypted, passphrase.copyOf()))
    }

    @Test
    fun wrongPassphraseFails() {
        val encrypted = encrypt()
        assertNull(BackupCrypto.decryptBytes(encrypted, "wrong passphrase".toCharArray()))
    }

    @Test
    fun tamperedCiphertextFails() {
        val encrypted = encrypt()
        val flippedBody = encrypted.copyOf().also {
            it[BackupCrypto.HEADER_BYTES + 10] = (it[BackupCrypto.HEADER_BYTES + 10].toInt() xor 0x01).toByte()
        }
        assertNull(BackupCrypto.decryptBytes(flippedBody, passphrase.copyOf()))

        val flippedTag = encrypted.copyOf().also {
            it[it.lastIndex] = (it[it.lastIndex].toInt() xor 0x01).toByte()
        }
        assertNull(BackupCrypto.decryptBytes(flippedTag, passphrase.copyOf()))
    }

    @Test
    fun everyExportUsesAFreshSaltAndIv() {
        val first = encrypt()
        val second = encrypt()
        assertFalse("ciphertext should differ", first.contentEquals(second))

        val saltStart = BackupCrypto.MAGIC.size
        val ivStart = saltStart + BackupCrypto.SALT_BYTES
        val firstSalt = first.copyOfRange(saltStart, ivStart)
        val secondSalt = second.copyOfRange(saltStart, ivStart)
        val firstIv = first.copyOfRange(ivStart, BackupCrypto.HEADER_BYTES)
        val secondIv = second.copyOfRange(ivStart, BackupCrypto.HEADER_BYTES)
        assertFalse("salt should be random", firstSalt.contentEquals(secondSalt))
        assertFalse("iv should be random", firstIv.contentEquals(secondIv))

        assertArrayEquals(payload, BackupCrypto.decryptBytes(first, passphrase.copyOf()))
        assertArrayEquals(payload, BackupCrypto.decryptBytes(second, passphrase.copyOf()))
    }

    @Test
    fun magicHeaderDetection() {
        val encrypted = encrypt()
        assertTrue(BackupCrypto.hasMagicHeader(encrypted))
        assertFalse(BackupCrypto.hasMagicHeader(payload))
        assertFalse(BackupCrypto.hasMagicHeader(ByteArray(0)))
        assertFalse(BackupCrypto.hasMagicHeader(ByteArray(3)))
    }

    @Test
    fun malformedInputIsRejected() {
        assertNull(BackupCrypto.decryptBytes(ByteArray(0), passphrase.copyOf()))
        assertNull(BackupCrypto.decryptBytes("not an encrypted backup".toByteArray(), passphrase.copyOf()))
        val truncated = encrypt().copyOfRange(0, BackupCrypto.HEADER_BYTES - 1)
        assertNull(BackupCrypto.decryptBytes(truncated, passphrase.copyOf()))
    }
}
