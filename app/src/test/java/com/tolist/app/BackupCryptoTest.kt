package com.tolist.app

import com.tolist.app.domain.BackupCrypto
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.InputStream
import java.io.OutputStream
import java.util.Base64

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
    fun exactChunkMultipleRoundtrips() {
        val data = ByteArray(BackupCrypto.CHUNK_BYTES) { (it % 251).toByte() }
        val encrypted = encrypt(data)
        assertArrayEquals(data, BackupCrypto.decryptBytes(encrypted, passphrase.copyOf()))
    }

    @Test
    fun multiChunkPayloadRoundtrips() {
        val data = ByteArray(BackupCrypto.CHUNK_BYTES * 2 + 12_345) { (it % 251).toByte() }
        val encrypted = encrypt(data)
        assertArrayEquals(data, BackupCrypto.decryptBytes(encrypted, passphrase.copyOf()))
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
            it[BackupCrypto.HEADER2_BYTES + 10] = (it[BackupCrypto.HEADER2_BYTES + 10].toInt() xor 0x01).toByte()
        }
        assertNull(BackupCrypto.decryptBytes(flippedBody, passphrase.copyOf()))

        val flippedTag = encrypted.copyOf().also {
            it[it.lastIndex] = (it[it.lastIndex].toInt() xor 0x01).toByte()
        }
        assertNull(BackupCrypto.decryptBytes(flippedTag, passphrase.copyOf()))
    }

    @Test
    fun tamperedTlst2ChunkFails() {
        val data = ByteArray(BackupCrypto.CHUNK_BYTES * 2) { (it % 251).toByte() }
        val encrypted = encrypt(data)
        val flipped = encrypted.copyOf()
        // A byte inside the second chunk, not the header.
        val index = BackupCrypto.HEADER2_BYTES + BackupCrypto.CHUNK_BYTES + BackupCrypto.TAG_BYTES + 100
        flipped[index] = (flipped[index].toInt() xor 0x01).toByte()
        assertNull(BackupCrypto.decryptBytes(flipped, passphrase.copyOf()))
    }

    @Test
    fun truncatedTlst2FileFails() {
        val data = ByteArray(BackupCrypto.CHUNK_BYTES * 2) { (it % 251).toByte() }
        val encrypted = encrypt(data)
        // Cut right after the first full chunk: a reader must not mistake it
        // for the final chunk.
        val cut = encrypted.copyOfRange(
            0,
            BackupCrypto.HEADER2_BYTES + BackupCrypto.CHUNK_BYTES + BackupCrypto.TAG_BYTES,
        )
        assertNull(BackupCrypto.decryptBytes(cut, passphrase.copyOf()))
    }

    @Test
    fun swappedTlst2ChunksFail() {
        val data = ByteArray(BackupCrypto.CHUNK_BYTES * 2) { (it % 251).toByte() }
        val encrypted = encrypt(data)
        val chunk = BackupCrypto.CHUNK_BYTES + BackupCrypto.TAG_BYTES
        val first = encrypted.copyOfRange(BackupCrypto.HEADER2_BYTES, BackupCrypto.HEADER2_BYTES + chunk)
        val second = encrypted.copyOfRange(BackupCrypto.HEADER2_BYTES + chunk, BackupCrypto.HEADER2_BYTES + 2 * chunk)
        val swapped = encrypted.copyOf()
        first.copyInto(swapped, BackupCrypto.HEADER2_BYTES + chunk)
        second.copyInto(swapped, BackupCrypto.HEADER2_BYTES)
        assertNull(BackupCrypto.decryptBytes(swapped, passphrase.copyOf()))
    }

    @Test
    fun everyExportUsesAFreshSaltAndNoncePrefix() {
        val first = encrypt()
        val second = encrypt()
        assertFalse("ciphertext should differ", first.contentEquals(second))

        val saltStart = BackupCrypto.MAGIC2.size
        val prefixStart = saltStart + BackupCrypto.SALT_BYTES
        val firstSalt = first.copyOfRange(saltStart, prefixStart)
        val secondSalt = second.copyOfRange(saltStart, prefixStart)
        val firstPrefix = first.copyOfRange(prefixStart, BackupCrypto.HEADER2_BYTES)
        val secondPrefix = second.copyOfRange(prefixStart, BackupCrypto.HEADER2_BYTES)
        assertFalse("salt should be random", firstSalt.contentEquals(secondSalt))
        assertFalse("nonce prefix should be random", firstPrefix.contentEquals(secondPrefix))

        assertArrayEquals(payload, BackupCrypto.decryptBytes(first, passphrase.copyOf()))
        assertArrayEquals(payload, BackupCrypto.decryptBytes(second, passphrase.copyOf()))
    }

    @Test
    fun magicHeaderDetection() {
        val encrypted = encrypt()
        assertTrue(BackupCrypto.hasMagicHeader(encrypted))
        assertTrue("a legacy file is still recognized as encrypted", BackupCrypto.hasMagicHeader(tlst1Fixture()))
        assertFalse(BackupCrypto.hasMagicHeader(payload))
        assertFalse(BackupCrypto.hasMagicHeader(ByteArray(0)))
        assertFalse(BackupCrypto.hasMagicHeader(ByteArray(3)))
    }

    @Test
    fun newExportsWriteTheChunkedHeader() {
        val encrypted = encrypt()
        assertArrayEquals(BackupCrypto.MAGIC2, encrypted.copyOf(BackupCrypto.MAGIC2.size))
    }

    @Test
    fun legacyTlst1FileStillDecrypts() {
        val plain = BackupCrypto.decryptBytes(tlst1Fixture(), "legacy passphrase".toCharArray())
        assertNotNull("a backup written before the chunked format must still restore", plain)
        assertEquals(TLST1_PLAIN.length, plain!!.size)
        assertEquals(TLST1_PLAIN, String(plain, Charsets.UTF_8))
    }

    @Test
    fun legacyTlst1WrongPassphraseFails() {
        assertNull(BackupCrypto.decryptBytes(tlst1Fixture(), "wrong passphrase".toCharArray()))
    }

    @Test
    fun malformedInputIsRejected() {
        assertNull(BackupCrypto.decryptBytes(ByteArray(0), passphrase.copyOf()))
        assertNull(BackupCrypto.decryptBytes("not an encrypted backup".toByteArray(), passphrase.copyOf()))
        val truncated = encrypt().copyOfRange(0, BackupCrypto.HEADER2_BYTES - 1)
        assertNull(BackupCrypto.decryptBytes(truncated, passphrase.copyOf()))
    }

    @Test
    fun tlst2DecryptsOneChunkAtATime() {
        // With the old single-stream format a provider buffers the whole
        // ciphertext before it writes the first plaintext byte. The chunked
        // format must write after about one chunk, however big the file is.
        val data = ByteArray(BackupCrypto.CHUNK_BYTES * 3 + 999) { (it % 251).toByte() }
        val encrypted = encrypt(data)
        var consumed = 0L
        var consumedAtFirstWrite = -1L

        val source = object : InputStream() {
            private var index = 0

            override fun read(): Int {
                if (index >= encrypted.size) return -1
                consumed++
                return encrypted[index++].toInt() and 0xFF
            }

            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                if (index >= encrypted.size) return -1
                val count = minOf(length, encrypted.size - index)
                System.arraycopy(encrypted, index, buffer, offset, count)
                index += count
                consumed += count
                return count
            }
        }
        val target = object : OutputStream() {
            override fun write(b: Int) {
                if (consumedAtFirstWrite < 0) consumedAtFirstWrite = consumed
            }

            override fun write(b: ByteArray, offset: Int, length: Int) {
                if (consumedAtFirstWrite < 0) consumedAtFirstWrite = consumed
            }
        }

        assertTrue(BackupCrypto.decrypt(source, target, passphrase.copyOf()))
        assertTrue(
            "first write after $consumedAtFirstWrite of ${encrypted.size} bytes",
            consumedAtFirstWrite in 1..(BackupCrypto.CHUNK_BYTES + 64 * 1024).toLong(),
        )
    }

    private fun tlst1Fixture(): ByteArray = Base64.getDecoder().decode(TLST1_FIXTURE)

    private companion object {
        const val TLST1_PLAIN_SENTENCE = "TLST1 still restores this payload. "
        val TLST1_PLAIN: String = TLST1_PLAIN_SENTENCE.repeat(40)

        // One TLST1 file (magic, salt, IV, AES-GCM stream) written by the old
        // code with the passphrase "legacy passphrase" and fixed salt and IV.
        // Embedded as a fixture so the legacy reader is tested against real
        // old output, not against a writer the new code still keeps.
        const val TLST1_FIXTURE = "VExTVDEAAQIDBAUGBwgJCgsMDQ4PAQIDBAUGBwgJCgsM6mR1ujO0DoZNZdIBMMHSYiZooUUWNbV5wuYUcU2DzuY2nvK6zQRsjN+QbOHb2wpxwfxFANgOZePWVNgaiYmGqMWpOs0lHbiMq6VmEIBiO3xfgo3iRSASrv41FcFPlScgoVYLbMlowfSHaa9fRH8kpp+HnM2pd9wrDrn3wjAIFfW947MZsz/zguBIFCB4gnMoGeAC9sI1wkrX4ciXOlQtOHOBoHTta7dq3SBI9dR/d/QHqXfgxU63rhIut9AubSWHrldfZgBZjJbwB++v9Mwnc1PeJd4YdNW1whZYxngDC7tbXdudHDxHqZdb4tmwJ3O+TBclp2rmDp/yO4DYX8UlK0rmqpp9LqSXr6Losu/T07RqVaJGbgeYt0xX+cS1E7q9W+ls8D5l5fGdsnFjbQDMK89Hip/0IhbFvxArtjPrz+Kr1Bs7NujyvIpUCfvFfO8P7znfF/FGlfq3d0yMgtuBDQyPOPtn6MhqPA6iQLOLBx/gbhqJwykGT4iNdIckNDXOUW299tDhbzugqJW8LySezSnrybSY95vRlXUZULrlIU57tNylo1dWkTD//WHkumxBnnkRP8ziNq4K//zhL/XgmQ8mjFPD17xzl7GhvJU50z0rH0OUf4UZMwn5vSVGCq+y/ViteSBxZGG5oWSSILYnOOtLc9W74gJ4WR4BxFzx5JA0pRTMvXlhDm8lJxv3CaZ1TvMHdNDQiRk1BUmGnxkptAF/jFDz8SSunojYTvaQyyARzQ/wDQ/+Y9SPcMaR+VUoBhP9ghO3z2cve4tx54ZOiv1jWFIkl+mCQqOwZSl8r4lXw3/U1OVlcKeFClo0xWG47xaBPKqGDr3d8pUqAno6Qz+tsF3eX69TTn3fN6ZdpVdh2ZZqBn9dGE7nueojmf6KjjwOmesRf9mMWEz5o6xPobLhZhbpfXVMxl/kCjCDDpdMj9apRjrQUAA6kUdZS6WiEW4UxX5RbWkZcGMHIVSgRmW5yrCUbOLq+x9PWG3NvKzphxQZHAFJ66GzMjm8XEga08d5Y3mNWrva3xLJ2WziEHh5c/EayR46zA+TDWu1h9j0sl4eNq5DujV7eudfjPds20comGAq7qVuF38K4dDgQFLP2FbBpY7hN0DTKjpqAihC/oTFlL2O8l5M2kVsguuQfUK3i1vGit7fF3Cns1BzvsPlU03t/VkG5uS22YQ8hLoHAlR8f0mhnUzBGDYghy1Ec6+s/mbCGEGaOtGVlxGVfsLaSXLNsKuvS5EFpD9VuJfGuIFvlSBQpos2sq/tAyJI2YDlRR9m0XDhFE1HiJ/Yvx+lb3xuiF7WwOewvI9FXTkduVufIYezSU7jRF9phyUavxa8exIN5TCFPuwpe08iTbpD5mHaZ0pJhJWCjyBSIllIOmRx7dPV7j7hsRdxsIXbOth/L+5CpwxfWkrmwMKzaWdwSVXm5+UPo9W81lMm2RzDGS4mdJaYeUeHJCxwZwFOqnYJ3A3UneC2wI4ohfacWe7xyW8N07c/GY6UlJht1h/WIw8QAKiqig+FKNZNNBYO4gOv4pr1/lDlUcBFib9ZR9tKQPYuxlbxv41EfKsWcn0DckPLFeh4PAvj4hfvrike2vIjB/Kot1XT8/0/2xUshlF383JR37g1sg40Rvz5ol/P9GPgVNFBli2rjL0EG+MUVmADvJlEFIwutJNnCX4mQ6odvKePVriJiiD3rO8Oh9Aj7Bqdog0XxkocXsDGDlC7eP/wCuLPgNbpU+qRQLueB3VrHMBwQF4gBSMr2CX/FHp1pe6EgLnpJTLABizKkTBod1XqFfe6w9WperyD3IzQ6tY+n1ZzKnI9Hj7aO2X0axL+RFVLbuta0xMe6SJeV+JkTH0+soOPFL8PeuhSWPcsJ6M3LIdy9TRn"
    }
}
