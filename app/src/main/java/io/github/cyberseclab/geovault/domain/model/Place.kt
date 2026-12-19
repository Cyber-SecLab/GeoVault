package io.github.cyberseclab.geovault.domain.model

import io.github.cyberseclab.geovault.data.local.entity.PlaceEntity
import io.github.cyberseclab.geovault.ui.theme.PlaceCategory
import java.util.UUID

/**
 * UI/domain representation of a saved geolocation record in GeoVault.
 */
data class Place(
    val id: String,
    val name: String,
    val categoryKey: String,
    val category: PlaceCategory,
    val latitude: Double,
    val longitude: Double,
    val altitude: Double? = null,
    val accuracyMeters: Float? = null,
    val coordinateSystem: CoordinateSystem = CoordinateSystem.WGS84,
    val originalLatitude: Double? = null,
    val originalLongitude: Double? = null,
    val address: String,
    val city: String = "",
    val country: String,
    val note: String,
    val tags: List<String> = emptyList(),
    val visited: Boolean,
    val photoPath: String,
    val source: String = PlaceSource.MANUAL,
    val privacyLevel: PrivacyLevel = PrivacyLevel.NORMAL,
    val capturedAt: Long? = null,
    val folderId: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

fun PlaceEntity.toDomain(tags: List<String> = emptyList()): Place = Place(
    id = id,
    name = name,
    categoryKey = category,
    category = PlaceCategory.fromStorageKey(category),
    latitude = latitude,
    longitude = longitude,
    altitude = altitude,
    accuracyMeters = accuracyMeters,
    coordinateSystem = CoordinateSystem.fromStorageKey(coordinateSystem),
    originalLatitude = originalLatitude,
    originalLongitude = originalLongitude,
    address = address,
    city = city,
    country = country,
    note = note,
    tags = tags,
    visited = visited,
    photoPath = photoPath,
    source = source,
    privacyLevel = PrivacyLevel.fromStorageKey(privacyLevel),
    capturedAt = capturedAt,
    folderId = folderId,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun Place.toEntity(): PlaceEntity = PlaceEntity(
    id = id,
    name = name,
    category = categoryKey.ifBlank { category.storageKey },
    latitude = latitude,
    longitude = longitude,
    altitude = altitude,
    accuracyMeters = accuracyMeters,
    coordinateSystem = coordinateSystem.storageKey,
    originalLatitude = originalLatitude,
    originalLongitude = originalLongitude,
    address = address,
    city = city,
    country = country,
    note = note,
    visited = visited,
    photoPath = photoPath,
    source = source,
    privacyLevel = privacyLevel.storageKey,
    capturedAt = capturedAt,
    folderId = folderId,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deleted = false,
)

/**
 * Creates a new Place with a fresh UUID and current timestamps.
 */
fun newPlace(
    name: String,
    category: PlaceCategory = PlaceCategory.ATTRACTION,
    categoryKey: String = category.storageKey,
    latitude: Double,
    longitude: Double,
    altitude: Double? = null,
    accuracyMeters: Float? = null,
    coordinateSystem: CoordinateSystem = CoordinateSystem.WGS84,
    originalLatitude: Double? = null,
    originalLongitude: Double? = null,
    address: String = "",
    city: String = "",
    note: String = "",
    country: String = "",
    tags: List<String> = emptyList(),
    photoPath: String = "",
    source: String = PlaceSource.MANUAL,
    privacyLevel: PrivacyLevel = PrivacyLevel.NORMAL,
    capturedAt: Long? = null,
    folderId: String? = null,
    id: String = UUID.randomUUID().toString(),
): Place {
    val now = System.currentTimeMillis()
    return Place(
        id = id,
        name = name,
        categoryKey = categoryKey.ifBlank { category.storageKey },
        category = PlaceCategory.fromStorageKey(categoryKey.ifBlank { category.storageKey }),
        latitude = latitude,
        longitude = longitude,
        altitude = altitude,
        accuracyMeters = accuracyMeters,
        coordinateSystem = coordinateSystem,
        originalLatitude = originalLatitude,
        originalLongitude = originalLongitude,
        address = address,
        city = city,
        country = country,
        note = note,
        tags = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
        visited = false,
        photoPath = photoPath,
        source = source,
        privacyLevel = privacyLevel,
        capturedAt = capturedAt,
        folderId = folderId,
        createdAt = now,
        updatedAt = now,
    )
}

/**
 * Derives a country name from the last non-empty comma-separated segment
 * of an address string.
 */
fun deriveCountryFromAddress(address: String): String =
    address.split(",")
        .map { it.trim() }
        .lastOrNull { it.isNotEmpty() }
        ?: ""
