package io.github.cyberseclab.geovault.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * A saved geolocation record in GeoVault (Room schema v7).
 *
 * Coordinates are stored as [Double] in canonical WGS-84 whenever possible.
 * When data originates from another CRS (e.g., GCJ-02 or BD-09),
 * [coordinateSystem], [originalLatitude], and [originalLongitude] preserve
 * the original values to prevent repeated lossy conversions.
 */
@Entity(tableName = "places")
data class PlaceEntity(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val category: String,
    val latitude: Double,
    val longitude: Double,
    val address: String,
    val note: String,
    val createdAt: Long,
    val updatedAt: Long,
    val deleted: Boolean = false,
    val country: String = "",
    val visited: Boolean = false,
    // Legacy v2–v5 columns retained for non-destructive migration compatibility
    val notificationsMuted: Boolean = false,
    val photoPath: String = "",
    val geofenceRadiusMeters: Int? = null,
    val snoozedUntil: Long? = null,
    val snoozedUntilExit: Boolean = false,
    // GeoVault v7 geolocation metadata fields
    val altitude: Double? = null,
    val accuracyMeters: Float? = null,
    val coordinateSystem: String = "WGS-84",
    val originalLatitude: Double? = null,
    val originalLongitude: Double? = null,
    val city: String = "",
    val source: String = "manual",
    val privacyLevel: String = "normal",
    val capturedAt: Long? = null,
    // GeoVault v8 folder assignment (null = Unfiled)
    val folderId: String? = null,
)
