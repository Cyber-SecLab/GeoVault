package com.brbrs.qarib.ui.screens.map

import android.graphics.Color as AndroidColor
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.drawable.GradientDrawable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.brbrs.qarib.domain.model.Place
import com.brbrs.qarib.ui.theme.LocalIsDark
import com.brbrs.qarib.ui.theme.categoryColor
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

/**
 * Warm light filter — shifts OSM MAPNIK's cold grey tones toward the cream/
 * beige palette of the original Carto Positron tiles. Applied in light mode.
 * Reduces blue channel slightly and boosts red/green to add warmth.
 */
private val WARM_LIGHT_FILTER: ColorMatrixColorFilter by lazy {
    // Saturate toward warm cream: slight red boost, slight blue reduction,
    // overall brightness kept high.
    val matrix = ColorMatrix(
        floatArrayOf(
            1.05f,  0f,    0f,    0f, -8f,   // R: slight boost
             0f,   1.02f,  0f,    0f, -4f,   // G: slight boost
             0f,    0f,   0.88f,  0f,  8f,   // B: reduce + offset for warmth
             0f,    0f,    0f,    1f,  0f,   // A: unchanged
        )
    )
    ColorMatrixColorFilter(matrix)
}

/**
 * Dark mode filter — maps OSM MAPNIK tile colours to Qarib's dark palette:
 *   water (#AAD3DF) → ~#262626
 *   land  (#F2EFE9) → ~#090909
 *   roads remain visible as slightly lighter greys
 *
 * Method: invert, desaturate to luminance, scale.
 *   out = s * (0.299*(255-R) + 0.587*(255-G) + 0.114*(255-B))
 * where s=0.7416 is solved so that OSM water maps to ~38 and land to ~12.
 */
private val WARM_DARK_FILTER: ColorMatrixColorFilter by lazy {
    val s = 0.7416f
    val cr = -s * 0.299f; val cg = -s * 0.587f; val cb = -s * 0.114f
    val bias = s * 255f
    val matrix = ColorMatrix(
        floatArrayOf(
            cr, cg, cb, 0f, bias,
            cr, cg, cb, 0f, bias,
            cr, cg, cb, 0f, bias,
             0f, 0f, 0f, 1f,   0f,
        )
    )
    ColorMatrixColorFilter(matrix)
}

private fun MapView.applyDarkFilter(isDark: Boolean) {
    overlayManager.tilesOverlay.setColorFilter(
        if (isDark) WARM_DARK_FILTER else WARM_LIGHT_FILTER
    )
}

/**
 * Map view backed by osmdroid (OpenStreetMap MAPNIK tiles) — no API key
 * required. In dark mode a colour-matrix inversion is applied to the tile
 * layer so no second tile provider is needed.
 */
@Composable
fun OsmMapView(
    places: List<Place>,
    onMarkerClick: (Place) -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val isDark = LocalIsDark.current

    val markerArgbByPlaceId: Map<String, Int> = places.associate { place ->
        place.id to categoryColor(place.category).toArgb()
    }

    val hasFitBounds = remember { mutableStateOf(false) }

    AndroidView(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds(),
        factory = { ctx ->
            Configuration.getInstance().userAgentValue = "Qarib-Android-App/1.4"

            MapView(ctx).apply {
                layoutParams = android.view.ViewGroup.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                )
                setTileSource(TileSourceFactory.MAPNIK)
                setMultiTouchControls(true)
                applyDarkFilter(isDark)

                controller.setZoom(12.0)
                val fallbackCenter = if (places.isNotEmpty()) {
                    GeoPoint(places.first().latitude, places.first().longitude)
                } else {
                    GeoPoint(52.3676, 4.9041)
                }
                controller.setCenter(fallbackCenter)
            }
        },
        update = { mapView ->
            mapView.applyDarkFilter(isDark)
            mapView.overlays.clear()

            for (place in places) {
                val marker = Marker(mapView)
                marker.position = GeoPoint(place.latitude, place.longitude)
                marker.title = place.name
                marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                val argb = markerArgbByPlaceId[place.id] ?: AndroidColor.GRAY
                marker.icon = createMarkerDrawable(argb)
                marker.setOnMarkerClickListener { _, _ ->
                    onMarkerClick(place)
                    true
                }
                mapView.overlays.add(marker)
            }
            mapView.invalidate()

            if (!hasFitBounds.value && places.isNotEmpty()) {
                hasFitBounds.value = true
                fitToPlaces(mapView, places)
            }
        }
    )

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> Unit
                Lifecycle.Event.ON_RESUME -> Unit
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
}

private fun fitToPlaces(mapView: MapView, places: List<Place>) {
    if (places.size == 1) {
        val place = places.first()
        mapView.controller.setZoom(14.0)
        mapView.controller.setCenter(GeoPoint(place.latitude, place.longitude))
        return
    }

    val latitudes = places.map { it.latitude }
    val longitudes = places.map { it.longitude }
    val boundingBox = org.osmdroid.util.BoundingBox(
        latitudes.max(),
        longitudes.max(),
        latitudes.min(),
        longitudes.min(),
    )

    if (mapView.width > 0 && mapView.height > 0) {
        mapView.zoomToBoundingBox(boundingBox, false, 64)
    } else {
        mapView.addOnFirstLayoutListener { view, _, _, _, _ ->
            (view as MapView).zoomToBoundingBox(boundingBox, false, 64)
        }
    }
}

private fun createMarkerDrawable(color: Int): android.graphics.drawable.Drawable {
    val size = 64
    val drawable = GradientDrawable()
    drawable.shape = GradientDrawable.OVAL
    drawable.setColor(color)
    drawable.setStroke(4, AndroidColor.WHITE)
    drawable.setSize(size, size)
    drawable.setBounds(0, 0, size, size)
    return drawable
}

/**
 * Small, read-only map preview for Add/Edit place screens.
 */
@Composable
fun PlacePreviewMap(
    latitude: Double,
    longitude: Double,
    accentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalIsDark.current
    val markerArgb = accentColor.toArgb()

    AndroidView(
        modifier = modifier.clipToBounds(),
        factory = { ctx ->
            Configuration.getInstance().userAgentValue = "Qarib-Android-App/1.4"

            MapView(ctx).apply {
                layoutParams = android.view.ViewGroup.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                )
                setTileSource(TileSourceFactory.MAPNIK)
                setMultiTouchControls(false)
                setBuiltInZoomControls(false)
                setOnTouchListener { _, _ -> true }
                applyDarkFilter(isDark)
                controller.setZoom(15.0)
                controller.setCenter(GeoPoint(latitude, longitude))

                val marker = Marker(this)
                marker.position = GeoPoint(latitude, longitude)
                marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                marker.icon = createMarkerDrawable(markerArgb)
                overlays.add(marker)
            }
        },
        update = { mapView ->
            mapView.applyDarkFilter(isDark)
            mapView.controller.setCenter(GeoPoint(latitude, longitude))

            mapView.overlays.clear()
            val marker = Marker(mapView)
            marker.position = GeoPoint(latitude, longitude)
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            marker.icon = createMarkerDrawable(markerArgb)
            mapView.overlays.add(marker)
            mapView.invalidate()
        }
    )
}
