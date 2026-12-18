package io.github.cyberseclab.geovault.domain.util

import io.github.cyberseclab.geovault.domain.model.CoordinateSystem
import java.net.URLDecoder

data class ParsedSharedLocation(
    val latitude: Double,
    val longitude: Double,
    val name: String = "",
    val coordinateSystem: CoordinateSystem = CoordinateSystem.WGS84,
)

/**
 * Parses shared location text or URIs from external map apps:
 * - Standard `geo:lat,lng` and `geo:lat,lng?q=lat,lng(Label)`
 * - Google Maps URLs (`@lat,lng`, `?q=lat,lng`, `ll=lat,lng`)
 * - Amap / 高德地图 URLs (`position=lng,lat&name=...`, `lat=...&lon=...` — tagged as GCJ-02)
 * - Plain coordinate text (`31.2304, 121.4737`)
 */
object LocationLinkParser {

    private val GEO_URI_REGEX = Regex(
        """geo:\s*(-?\d+(?:\.\d+)?)\s*,\s*(-?\d+(?:\.\d+)?)(?:\?([^\s]+))?""",
        RegexOption.IGNORE_CASE,
    )
    private val AMAP_POSITION_REGEX = Regex(
        """position=(-?\d+(?:\.\d+)?)\s*,\s*(-?\d+(?:\.\d+)?)""",
        RegexOption.IGNORE_CASE,
    )
    private val AMAP_NAME_REGEX = Regex(
        """[?&](?:name|poiname)=([^&\s]+)""",
        RegexOption.IGNORE_CASE,
    )
    private val GOOGLE_AT_REGEX = Regex(
        """@(-?\d+(?:\.\d+)?)\s*,\s*(-?\d+(?:\.\d+)?)""",
    )
    private val QUERY_COORD_REGEX = Regex(
        """[?&](?:q|query|ll|center)=(-?\d+(?:\.\d+)?)\s*,\s*(-?\d+(?:\.\d+)?)(?:\(([^)]+)\))?""",
        RegexOption.IGNORE_CASE,
    )
    private val LAT_LON_PARAMS_REGEX = Regex(
        """(?:lat|latitude)=(-?\d+(?:\.\d+)?).*?(?:lon|lng|longitude)=(-?\d+(?:\.\d+)?)""",
        RegexOption.IGNORE_CASE,
    )
    private val PLAIN_COORD_REGEX = Regex(
        """(-?\d{1,2}\.\d{3,})\s*[,，\s]\s*(-?\d{1,3}\.\d{3,})""",
    )

    fun parse(rawInput: String): ParsedSharedLocation? {
        val input = rawInput.trim()
        if (input.isEmpty()) return null

        val isAmap = input.contains("amap.com", ignoreCase = true) ||
            input.contains("autonavi.com", ignoreCase = true) ||
            input.contains("androidamap://", ignoreCase = true)
        val crs = if (isAmap) CoordinateSystem.GCJ02 else CoordinateSystem.WGS84

        // 1. Amap position=lng,lat (note: Amap uses longitude first!)
        if (isAmap) {
            AMAP_POSITION_REGEX.find(input)?.let { match ->
                val lon = match.groupValues[1].toDoubleOrNull()
                val lat = match.groupValues[2].toDoubleOrNull()
                if (isValidLatLon(lat, lon)) {
                    val label = AMAP_NAME_REGEX.find(input)?.groupValues?.getOrNull(1)
                        ?.let { safeDecode(it) }.orEmpty()
                    return ParsedSharedLocation(lat!!, lon!!, label, CoordinateSystem.GCJ02)
                }
            }
        }

        // 2. Standard geo: URI
        GEO_URI_REGEX.find(input)?.let { match ->
            var lat = match.groupValues[1].toDoubleOrNull()
            var lon = match.groupValues[2].toDoubleOrNull()
            val queryPart = match.groupValues.getOrNull(3).orEmpty()
            var label = ""

            if (queryPart.isNotEmpty()) {
                val qMatch = QUERY_COORD_REGEX.find("?$queryPart")
                if (qMatch != null) {
                    val qLat = qMatch.groupValues[1].toDoubleOrNull()
                    val qLon = qMatch.groupValues[2].toDoubleOrNull()
                    if (isValidLatLon(qLat, qLon) && (lat == 0.0 && lon == 0.0 || !isValidLatLon(lat, lon))) {
                        lat = qLat
                        lon = qLon
                    }
                    label = safeDecode(qMatch.groupValues.getOrNull(3).orEmpty())
                }
            }
            if (isValidLatLon(lat, lon)) {
                return ParsedSharedLocation(lat!!, lon!!, label, crs)
            }
        }

        // 3. Query params ?q=lat,lng(Label) or ?ll=lat,lng
        QUERY_COORD_REGEX.find(input)?.let { match ->
            val lat = match.groupValues[1].toDoubleOrNull()
            val lon = match.groupValues[2].toDoubleOrNull()
            if (isValidLatLon(lat, lon)) {
                val label = safeDecode(match.groupValues.getOrNull(3).orEmpty())
                return ParsedSharedLocation(lat!!, lon!!, label, crs)
            }
        }

        // 4. Google Maps @lat,lng
        GOOGLE_AT_REGEX.find(input)?.let { match ->
            val lat = match.groupValues[1].toDoubleOrNull()
            val lon = match.groupValues[2].toDoubleOrNull()
            if (isValidLatLon(lat, lon)) {
                return ParsedSharedLocation(lat!!, lon!!, "", crs)
            }
        }

        // 5. Explicit lat=...&lon=... params
        LAT_LON_PARAMS_REGEX.find(input)?.let { match ->
            val lat = match.groupValues[1].toDoubleOrNull()
            val lon = match.groupValues[2].toDoubleOrNull()
            if (isValidLatLon(lat, lon)) {
                val label = AMAP_NAME_REGEX.find(input)?.groupValues?.getOrNull(1)
                    ?.let { safeDecode(it) }.orEmpty()
                return ParsedSharedLocation(lat!!, lon!!, label, crs)
            }
        }

        // 6. Plain decimal coordinates anywhere in text
        PLAIN_COORD_REGEX.find(input)?.let { match ->
            val lat = match.groupValues[1].toDoubleOrNull()
            val lon = match.groupValues[2].toDoubleOrNull()
            if (isValidLatLon(lat, lon)) {
                return ParsedSharedLocation(lat!!, lon!!, "", crs)
            }
        }

        return null
    }

    private fun isValidLatLon(lat: Double?, lon: Double?): Boolean =
        lat != null && lon != null && lat in -90.0..90.0 && lon in -180.0..180.0

    private fun safeDecode(value: String): String =
        runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value).trim()
}
