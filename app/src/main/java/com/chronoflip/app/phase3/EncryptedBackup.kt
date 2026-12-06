package com.chronoflip.app.phase3

import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Portable, passphrase-based AES-256-GCM envelope for user-exported/cloud-stored backups.
 * The passphrase is never stored. Losing it makes the archive unrecoverable.
 */
object EncryptedBackup {
    private val MAGIC = byteArrayOf(0x43, 0x46, 0x42, 0x4B) // CFBK
    private const val VERSION: Byte = 1
    private const val ITERATIONS = 210_000
    private const val SALT_BYTES = 16
    private const val NONCE_BYTES = 12
    private const val KEY_BITS = 256
    private const val TAG_BITS = 128
    private const val HEADER_BYTES = 4 + 1 + 4 + SALT_BYTES + NONCE_BYTES
    private const val MIN_PASSPHRASE_CHARS = 12
    private const val MAX_PAYLOAD_BYTES = 64 * 1024 * 1024
    private val random = SecureRandom()

    /** Cheap format check used before encrypted bytes cross a network boundary. */
    fun isEncryptedEnvelope(envelope: ByteArray): Boolean =
        envelope.size >= HEADER_BYTES + 16 && envelope.size <= MAX_PAYLOAD_BYTES + HEADER_BYTES + 16 &&
            envelope.copyOfRange(0, MAGIC.size).contentEquals(MAGIC) && envelope[MAGIC.size] == VERSION

    fun encrypt(plainText: ByteArray, passphrase: CharArray): ByteArray {
        require(plainText.size <= MAX_PAYLOAD_BYTES) { "Backup is too large" }
        require(passphrase.size >= MIN_PASSPHRASE_CHARS) { "Use a passphrase of at least 12 characters" }
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val nonce = ByteArray(NONCE_BYTES).also(random::nextBytes)
        val header = ByteBuffer.allocate(HEADER_BYTES)
            .put(MAGIC).put(VERSION).putInt(ITERATIONS).put(salt).put(nonce).array()
        val key = deriveKey(passphrase, salt, ITERATIONS)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, nonce))
            cipher.updateAAD(header)
            header + cipher.doFinal(plainText)
        } finally {
            key.encoded?.fill(0)
        }
    }

    @Throws(BackupDecryptionException::class)
    fun decrypt(envelope: ByteArray, passphrase: CharArray): ByteArray {
        try {
            require(envelope.size >= HEADER_BYTES + 16) { "Truncated backup" }
            require(envelope.size <= MAX_PAYLOAD_BYTES + HEADER_BYTES + 16) { "Backup is too large" }
            val header = envelope.copyOfRange(0, HEADER_BYTES)
            val buffer = ByteBuffer.wrap(header)
            val magic = ByteArray(4).also(buffer::get)
            require(magic.contentEquals(MAGIC)) { "Not a ChronoFlip backup" }
            require(buffer.get() == VERSION) { "Unsupported backup version" }
            val iterations = buffer.int
            require(iterations in 100_000..1_000_000) { "Invalid KDF parameters" }
            val salt = ByteArray(SALT_BYTES).also(buffer::get)
            val nonce = ByteArray(NONCE_BYTES).also(buffer::get)
            val key = deriveKey(passphrase, salt, iterations)
            return try {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, nonce))
                cipher.updateAAD(header)
                cipher.doFinal(envelope.copyOfRange(HEADER_BYTES, envelope.size))
            } finally {
                key.encoded?.fill(0)
            }
        } catch (error: Exception) {
            if (error is BackupDecryptionException) throw error
            throw BackupDecryptionException("Could not decrypt backup; check passphrase or file integrity", error)
        }
    }

    private fun deriveKey(passphrase: CharArray, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(passphrase, salt, iterations, KEY_BITS)
        val encoded = try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
        return try {
            SecretKeySpec(encoded, "AES")
        } finally {
            encoded.fill(0)
        }
    }
}

class BackupDecryptionException(message: String, cause: Throwable? = null) : Exception(message, cause)
