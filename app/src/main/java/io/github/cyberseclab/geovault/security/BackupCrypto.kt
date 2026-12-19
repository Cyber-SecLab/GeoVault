package io.github.cyberseclab.geovault.security

import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class BackupCryptoException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Password-based authenticated encryption for GeoVault backup archives.
 *
 * Binary format:
 * - Bytes 0..3:   Magic header "GVBK"
 * - Byte  4:      Format version (0x01)
 * - Bytes 5..20:  16-byte random PBKDF2 salt
 * - Bytes 21..32: 12-byte random AES-GCM IV/nonce
 * - Bytes 33..N:  AES-256-GCM ciphertext + 128-bit authentication tag
 */
object BackupCrypto {

    private val MAGIC = byteArrayOf('G'.code.toByte(), 'V'.code.toByte(), 'B'.code.toByte(), 'K'.code.toByte())
    private const val FORMAT_VERSION: Byte = 0x01
    private const val SALT_LENGTH = 16
    private const val IV_LENGTH = 12
    private const val KEY_LENGTH_BITS = 256
    private const val GCM_TAG_BITS = 128
    private const val PBKDF2_ITERATIONS = 210_000
    private const val HEADER_LENGTH = 4 + 1 + SALT_LENGTH + IV_LENGTH

    private val secureRandom = SecureRandom()

    fun isEncryptedArchive(data: ByteArray): Boolean {
        if (data.size < HEADER_LENGTH + 16) return false
        return data[0] == MAGIC[0] &&
            data[1] == MAGIC[1] &&
            data[2] == MAGIC[2] &&
            data[3] == MAGIC[3]
    }

    fun encrypt(plaintext: ByteArray, password: CharArray): ByteArray {
        if (password.isEmpty()) {
            throw BackupCryptoException("Password must not be empty")
        }
        val salt = ByteArray(SALT_LENGTH).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_LENGTH).also { secureRandom.nextBytes(it) }
        val key = deriveKey(password, salt)

        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            val ciphertext = cipher.doFinal(plaintext)

            ByteBuffer.allocate(HEADER_LENGTH + ciphertext.size)
                .put(MAGIC)
                .put(FORMAT_VERSION)
                .put(salt)
                .put(iv)
                .put(ciphertext)
                .array()
        } catch (e: Exception) {
            throw BackupCryptoException("Failed to encrypt backup", e)
        } finally {
            key.encoded?.fill(0)
        }
    }

    fun decrypt(encrypted: ByteArray, password: CharArray): ByteArray {
        if (!isEncryptedArchive(encrypted)) {
            throw BackupCryptoException("Not a valid encrypted GeoVault backup")
        }
        val version = encrypted[4]
        if (version != FORMAT_VERSION) {
            throw BackupCryptoException("Unsupported encrypted backup version: $version")
        }
        val salt = encrypted.copyOfRange(5, 5 + SALT_LENGTH)
        val iv = encrypted.copyOfRange(5 + SALT_LENGTH, HEADER_LENGTH)
        val ciphertext = encrypted.copyOfRange(HEADER_LENGTH, encrypted.size)
        val key = deriveKey(password, salt)

        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.doFinal(ciphertext)
        } catch (e: AEADBadTagException) {
            throw BackupCryptoException("Incorrect password or corrupted backup file", e)
        } catch (e: Exception) {
            throw BackupCryptoException("Failed to decrypt backup", e)
        } finally {
            key.encoded?.fill(0)
        }
    }

    private fun deriveKey(password: CharArray, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val keyBytes = factory.generateSecret(spec).encoded
            SecretKeySpec(keyBytes, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}
