package io.github.cyberseclab.geovault.domain.util

import io.github.cyberseclab.geovault.domain.model.Place
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class DuplicateMatch(
    val place: Place,
    val distanceMeters: Double,
    val nameSimilar: Boolean,
)

/**
 * Offline duplicate location detector based on WGS-84 Haversine distance
 * and normalized name comparison.
 */
object DuplicateDetector {

    private const val EARTH_RADIUS_METERS = 6_371_000.0
    const val DEFAULT_STRICT_RADIUS_METERS = 50.0
    const val DEFAULT_NAME_MATCH_RADIUS_METERS = 150.0

    /** Great-circle distance between two WGS-84 coordinates, in meters. */
    fun distanceMeters(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double,
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val radLat1 = Math.toRadians(lat1)
        val radLat2 = Math.toRadians(lat2)

        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(radLat1) * cos(radLat2) * sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_METERS * c
    }

    /**
     * Finds existing places that are likely duplicates of a candidate location.
     * Matches if:
     * - Distance <= [strictRadiusMeters] (default 50 m), OR
     * - Distance <= [nameMatchRadiusMeters] (default 150 m) AND names are similar.
     */
    fun findDuplicates(
        candidateName: String,
        latitude: Double,
        longitude: Double,
        existingPlaces: List<Place>,
        excludePlaceId: String? = null,
        strictRadiusMeters: Double = DEFAULT_STRICT_RADIUS_METERS,
        nameMatchRadiusMeters: Double = DEFAULT_NAME_MATCH_RADIUS_METERS,
    ): List<DuplicateMatch> {
        val normCandidate = normalizeName(candidateName)
        return existingPlaces
            .asSequence()
            .filter { it.id != excludePlaceId }
            .map { place ->
                val dist = distanceMeters(latitude, longitude, place.latitude, place.longitude)
                val similar = isNameSimilar(normCandidate, normalizeName(place.name))
                DuplicateMatch(place, dist, similar)
            }
            .filter { match ->
                match.distanceMeters <= strictRadiusMeters ||
                    (match.distanceMeters <= nameMatchRadiusMeters && match.nameSimilar)
            }
            .sortedBy { it.distanceMeters }
            .toList()
    }

    internal fun normalizeName(name: String): String =
        name.trim().lowercase().replace(Regex("""[\s\-_.,，。·]+"""), "")

    internal fun isNameSimilar(a: String, b: String): Boolean {
        if (a.isEmpty() || b.isEmpty()) return false
        if (a == b) return true
        return a.length >= 3 && b.length >= 3 && (a.contains(b) || b.contains(a))
    }
}
