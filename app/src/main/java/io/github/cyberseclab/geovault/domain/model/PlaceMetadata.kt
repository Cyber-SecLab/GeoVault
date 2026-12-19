package io.github.cyberseclab.geovault.domain.model

import io.github.cyberseclab.geovault.data.local.entity.CategoryEntity
import io.github.cyberseclab.geovault.data.local.entity.FolderEntity
import io.github.cyberseclab.geovault.data.local.entity.TagEntity

/**
 * Coordinate Reference System (CRS) identifier.
 * GeoVault stores canonical WGS-84 coordinates internally and preserves
 * original coordinates + CRS metadata when imported from other systems.
 */
enum class CoordinateSystem(val storageKey: String, val displayName: String) {
    WGS84("WGS-84", "WGS-84"),
    GCJ02("GCJ-02", "GCJ-02"),
    BD09("BD-09", "BD-09"),
    OTHER("OTHER", "Other");

    companion object {
        fun fromStorageKey(key: String?): CoordinateSystem =
            entries.firstOrNull { it.storageKey.equals(key?.trim(), ignoreCase = true) } ?: WGS84
    }
}

/**
 * Privacy classification for a saved location.
 * Sensitive and private places can be restricted during export or backup.
 */
enum class PrivacyLevel(val storageKey: String) {
    PUBLIC("public"),
    NORMAL("normal"),
    PRIVATE("private"),
    SENSITIVE("sensitive");

    companion object {
        fun fromStorageKey(key: String?): PrivacyLevel =
            entries.firstOrNull { it.storageKey.equals(key?.trim(), ignoreCase = true) } ?: NORMAL
    }
}

object PlaceSource {
    const val GPS = "gps"
    const val MANUAL = "manual"
    const val SHARE = "share"
    const val IMPORT_GPX = "import_gpx"
    const val IMPORT_CSV = "import_csv"
    const val IMPORT_KML = "import_kml"
    const val IMPORT_JSON = "import_json"
}

data class Category(
    val id: String,
    val storageKey: String,
    val name: String,
    val iconName: String,
    val isBuiltIn: Boolean,
    val sortOrder: Int,
)

fun CategoryEntity.toDomain(): Category = Category(
    id = id,
    storageKey = storageKey,
    name = name,
    iconName = iconName,
    isBuiltIn = isBuiltIn,
    sortOrder = sortOrder,
)

data class Tag(
    val id: String,
    val name: String,
    val createdAt: Long,
)

fun TagEntity.toDomain(): Tag = Tag(
    id = id,
    name = name,
    createdAt = createdAt,
)

data class Folder(
    val id: String,
    val name: String,
    val description: String = "",
    val sortOrder: Int = 0,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

fun FolderEntity.toDomain(): Folder = Folder(
    id = id,
    name = name,
    description = description,
    sortOrder = sortOrder,
    createdAt = createdAt,
    updatedAt = updatedAt,
)
