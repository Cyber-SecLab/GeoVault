package io.github.cyberseclab.geovault.data.backup

import io.github.cyberseclab.geovault.security.BackupCrypto
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupArchiveCodecTest {

    @Test
    fun `build and extract ZIP archive preserves manifest, dataJson, and binary photos`() {
        val manifest = BackupManifest(
            backupFormatVersion = 1,
            appVersion = "0.1.0",
            schemaVersion = 7,
            createdAt = 1_750_000_000_000L,
            encrypted = true,
            includePhotos = true,
            placeCount = 2,
            visitCount = 1,
            categoryCount = 10,
            tagCount = 3,
            photoCount = 2,
        )
        val dataJson = """{"schemaVersion":7,"places":[],"visits":[]}"""
        val placePhotoBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0x01, 0x02, 0x03)
        val visitPhotoBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0x0A, 0x0B, 0x0C)

        val zipBytes = BackupArchiveCodec.buildZipArchive(
            manifest = manifest,
            dataJson = dataJson,
            photos = mapOf(
                "photos/place_1.jpg" to placePhotoBytes,
                "photos/visit_1_0.jpg" to visitPhotoBytes,
            ),
        )

        // Wrap in AES-256-GCM encryption and decrypt back
        val encrypted = BackupCrypto.encrypt(zipBytes, "vault-secret".toCharArray())
        val decryptedZip = BackupCrypto.decrypt(encrypted, "vault-secret".toCharArray())
        val extracted = BackupArchiveCodec.extractZipArchive(decryptedZip)

        assertEquals(2, extracted.manifest.placeCount)
        assertEquals(2, extracted.manifest.photoCount)
        assertEquals(dataJson, extracted.dataJson)
        assertArrayEquals(placePhotoBytes, extracted.photos["photos/place_1.jpg"])
        assertArrayEquals(visitPhotoBytes, extracted.photos["photos/visit_1_0.jpg"])
    }

    @Test(expected = SecurityException::class)
    fun `zip slip traversal entry name is rejected`() {
        BackupArchiveCodec.validateSafeEntryName("../evil.txt")
    }
}
