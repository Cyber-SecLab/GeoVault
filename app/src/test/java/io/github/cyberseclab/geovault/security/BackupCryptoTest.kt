package io.github.cyberseclab.geovault.security

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCryptoTest {

    @Test
    fun `encrypt and decrypt round trip succeeds with correct password`() {
        val plaintext = "GeoVault sensitive geolocation payload + binary photo bytes".toByteArray(Charsets.UTF_8)
        val password = "strong-passphrase-2026".toCharArray()

        val encrypted = BackupCrypto.encrypt(plaintext, password)
        assertTrue(BackupCrypto.isEncryptedArchive(encrypted))
        assertFalse(encrypted.contentEquals(plaintext))

        val decrypted = BackupCrypto.decrypt(encrypted, "strong-passphrase-2026".toCharArray())
        assertArrayEquals(plaintext, decrypted)
    }

    @Test(expected = BackupCryptoException::class)
    fun `decrypt rejects wrong password`() {
        val encrypted = BackupCrypto.encrypt("secret".toByteArray(), "correct-pwd".toCharArray())
        BackupCrypto.decrypt(encrypted, "wrong-pwd".toCharArray())
    }

    @Test(expected = BackupCryptoException::class)
    fun `decrypt rejects tampered ciphertext`() {
        val encrypted = BackupCrypto.encrypt("secret data".toByteArray(), "password123".toCharArray())
        encrypted[encrypted.lastIndex] = (encrypted[encrypted.lastIndex].toInt() xor 0xFF).toByte()
        BackupCrypto.decrypt(encrypted, "password123".toCharArray())
    }

    @Test
    fun `isEncryptedArchive returns false for plain ZIP or random bytes`() {
        assertFalse(BackupCrypto.isEncryptedArchive("PK\u0003\u0004plain zip".toByteArray()))
        assertFalse(BackupCrypto.isEncryptedArchive(ByteArray(10)))
    }
}
