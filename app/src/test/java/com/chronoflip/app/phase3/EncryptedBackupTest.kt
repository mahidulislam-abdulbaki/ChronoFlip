package com.chronoflip.app.phase3

import org.junit.Assert.*
import org.junit.Test

class EncryptedBackupTest {
    @Test fun roundTripPreservesBytes() {
        val original = "ChronoFlip backup বাংলা ⏰".toByteArray(Charsets.UTF_8)
        val encrypted = EncryptedBackup.encrypt(original, "a-long-unique-passphrase".toCharArray())
        assertFalse(original.contentEquals(encrypted))
        assertArrayEquals(original, EncryptedBackup.decrypt(encrypted, "a-long-unique-passphrase".toCharArray()))
    }

    @Test fun networkEnvelopeValidationRejectsPlaintext() {
        val encrypted = EncryptedBackup.encrypt(byteArrayOf(1, 2, 3), "a-long-unique-passphrase".toCharArray())
        assertTrue(EncryptedBackup.isEncryptedEnvelope(encrypted))
        assertFalse(EncryptedBackup.isEncryptedEnvelope("plain backup".toByteArray()))
        assertFalse(EncryptedBackup.isEncryptedEnvelope(encrypted.copyOfRange(0, 8)))
    }

    @Test(expected = BackupDecryptionException::class)
    fun wrongPassphraseIsRejected() {
        val encrypted = EncryptedBackup.encrypt(byteArrayOf(1, 2, 3), "correct-horse-battery".toCharArray())
        EncryptedBackup.decrypt(encrypted, "incorrect-passphrase".toCharArray())
    }

    @Test(expected = BackupDecryptionException::class)
    fun tamperedCiphertextIsRejected() {
        val encrypted = EncryptedBackup.encrypt(byteArrayOf(1, 2, 3), "correct-horse-battery".toCharArray())
        encrypted[encrypted.lastIndex] = (encrypted.last().toInt() xor 1).toByte()
        EncryptedBackup.decrypt(encrypted, "correct-horse-battery".toCharArray())
    }

    @Test(expected = IllegalArgumentException::class)
    fun shortPassphraseIsRejected() {
        EncryptedBackup.encrypt(byteArrayOf(1), "short".toCharArray())
    }
}
