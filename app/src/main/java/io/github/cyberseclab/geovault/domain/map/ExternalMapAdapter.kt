package io.github.cyberseclab.geovault.domain.map

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import io.github.cyberseclab.geovault.domain.model.CoordinateSystem
import java.net.URLEncoder

enum class ExternalMapProvider {
    GOOGLE_MAPS,
    AMAP,
    GENERIC_GEO,
}

/**
 * Isolated, map-independent adapter for launching external map applications.
 * Decoupled from Room/database entities — operates strictly on plain coordinates,
 * label, and CoordinateSystem metadata.
 */
object ExternalMapAdapter {

    const val GOOGLE_MAPS_PACKAGE = "com.google.android.apps.maps"
    const val AMAP_PACKAGE = "com.autonavi.minimap"

    /** Builds a Google Maps `geo:` URI for native app launch. */
    fun buildGoogleMapsAppUri(latitude: Double, longitude: Double, label: String): String {
        val encodedLabel = encode(label)
        return "geo:$latitude,$longitude?q=$latitude,$longitude($encodedLabel)"
    }

    /** Builds a Google Maps web fallback URL when the native app is unavailable. */
    fun buildGoogleMapsWebUrl(latitude: Double, longitude: Double): String =
        "https://www.google.com/maps/search/?api=1&query=$latitude,$longitude"

    /**
     * Builds an Amap (高德地图) URI scheme.
     * - `dev=1`: input coordinates are WGS-84 (Amap automatically converts to GCJ-02).
     * - `dev=0`: input coordinates are already GCJ-02 (no double conversion).
     */
    fun buildAmapAppUri(
        latitude: Double,
        longitude: Double,
        label: String,
        coordinateSystem: CoordinateSystem = CoordinateSystem.WGS84,
    ): String {
        val devFlag = if (coordinateSystem == CoordinateSystem.GCJ02) 0 else 1
        val encodedLabel = encode(label)
        return "androidamap://viewMap?sourceApplication=GeoVault&poiname=$encodedLabel&lat=$latitude&lon=$longitude&dev=$devFlag"
    }

    /** Builds an Amap web fallback URL (note: Amap web uses `lon,lat` order). */
    fun buildAmapWebUrl(latitude: Double, longitude: Double, label: String): String {
        val encodedLabel = encode(label)
        return "https://uri.amap.com/marker?position=$longitude,$latitude&name=$encodedLabel"
    }

    /** Builds a standard RFC 5870 / Android `geo:` URI for any installed map app. */
    fun buildGenericGeoUri(latitude: Double, longitude: Double, label: String): String {
        val encodedLabel = encode(label)
        return "geo:$latitude,$longitude?q=$latitude,$longitude($encodedLabel)"
    }

    /**
     * Opens the location in the chosen external map provider, falling back to
     * web URL or system chooser if the specific app is not installed.
     */
    fun openInExternalMap(
        context: Context,
        provider: ExternalMapProvider,
        latitude: Double,
        longitude: Double,
        label: String,
        coordinateSystem: CoordinateSystem = CoordinateSystem.WGS84,
    ): Boolean {
        return when (provider) {
            ExternalMapProvider.GOOGLE_MAPS -> {
                val appIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse(buildGoogleMapsAppUri(latitude, longitude, label)),
                ).setPackage(GOOGLE_MAPS_PACKAGE)
                launchWithFallback(
                    context = context,
                    primary = appIntent,
                    fallback = Intent(Intent.ACTION_VIEW, Uri.parse(buildGoogleMapsWebUrl(latitude, longitude))),
                )
            }
            ExternalMapProvider.AMAP -> {
                val appIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse(buildAmapAppUri(latitude, longitude, label, coordinateSystem)),
                ).setPackage(AMAP_PACKAGE)
                launchWithFallback(
                    context = context,
                    primary = appIntent,
                    fallback = Intent(Intent.ACTION_VIEW, Uri.parse(buildAmapWebUrl(latitude, longitude, label))),
                )
            }
            ExternalMapProvider.GENERIC_GEO -> {
                val geoIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse(buildGenericGeoUri(latitude, longitude, label)),
                )
                try {
                    context.startActivity(Intent.createChooser(geoIntent, label))
                    true
                } catch (_: ActivityNotFoundException) {
                    false
                }
            }
        }
    }

    private fun launchWithFallback(
        context: Context,
        primary: Intent,
        fallback: Intent,
    ): Boolean {
        return try {
            context.startActivity(primary)
            true
        } catch (_: ActivityNotFoundException) {
            try {
                context.startActivity(fallback)
                true
            } catch (_: ActivityNotFoundException) {
                false
            }
        }
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}
