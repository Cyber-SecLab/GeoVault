package io.github.cyberseclab.geovault.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

data class CapturedLocation(
    val latitude: Double,
    val longitude: Double,
    val altitude: Double?,
    val accuracyMeters: Float?,
    val capturedAt: Long,
    val provider: String,
)

sealed class LocationCaptureResult {
    data class Success(val location: CapturedLocation) : LocationCaptureResult()
    object PermissionDenied : LocationCaptureResult()
    object ProvidersDisabled : LocationCaptureResult()
    object Timeout : LocationCaptureResult()
    data class Error(val message: String) : LocationCaptureResult()
}

/**
 * 100% offline, Play-Services-free GPS location capture using Android's
 * standard [LocationManager].
 *
 * Enforces fix freshness so stale cached coordinates are never silently saved
 * as the user's current position.
 */
@Singleton
class OfflineLocationProvider @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    companion object {
        const val MAX_FIX_AGE_MS = 60_000L
        const val CAPTURE_TIMEOUT_MS = 18_000L
    }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    suspend fun captureCurrentLocation(
        timeoutMs: Long = CAPTURE_TIMEOUT_MS,
    ): LocationCaptureResult {
        if (!hasLocationPermission()) return LocationCaptureResult.PermissionDenied

        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return LocationCaptureResult.Error("LocationManager unavailable")

        val gpsEnabled = runCatching { manager.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)
        val networkEnabled = runCatching { manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)
        val fusedEnabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            runCatching { manager.isProviderEnabled(LocationManager.FUSED_PROVIDER) }.getOrDefault(false)

        if (!gpsEnabled && !networkEnabled && !fusedEnabled) {
            return LocationCaptureResult.ProvidersDisabled
        }

        // Prefer GPS_PROVIDER for offline accuracy, fall back to FUSED / NETWORK if GPS is disabled.
        val preferredProvider = when {
            gpsEnabled -> LocationManager.GPS_PROVIDER
            fusedEnabled -> LocationManager.FUSED_PROVIDER
            else -> LocationManager.NETWORK_PROVIDER
        }

        val freshLocation = withTimeoutOrNull(timeoutMs) {
            requestFreshFix(manager, preferredProvider)
        }

        if (freshLocation != null && isFresh(freshLocation)) {
            return LocationCaptureResult.Success(freshLocation.toCapturedLocation())
        }

        // Fallback: check last known location ONLY if it is genuinely fresh (<= MAX_FIX_AGE_MS).
        val lastKnown = runCatching { manager.getLastKnownLocation(preferredProvider) }.getOrNull()
        if (lastKnown != null && isFresh(lastKnown)) {
            return LocationCaptureResult.Success(lastKnown.toCapturedLocation())
        }

        return LocationCaptureResult.Timeout
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestFreshFix(
        manager: LocationManager,
        provider: String,
    ): Location? = suspendCancellableCoroutine { cont ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val signal = CancellationSignal()
            cont.invokeOnCancellation { signal.cancel() }
            try {
                manager.getCurrentLocation(
                    provider,
                    signal,
                    ContextCompat.getMainExecutor(context),
                ) { location ->
                    if (cont.isActive) cont.resume(location)
                }
            } catch (_: Exception) {
                if (cont.isActive) cont.resume(null)
            }
        } else {
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    manager.removeUpdates(this)
                    if (cont.isActive) cont.resume(location)
                }

                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                override fun onProviderEnabled(provider: String) {}
                override fun onProviderDisabled(provider: String) {}
            }
            cont.invokeOnCancellation { runCatching { manager.removeUpdates(listener) } }
            try {
                @Suppress("DEPRECATION")
                manager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
            } catch (_: Exception) {
                if (cont.isActive) cont.resume(null)
            }
        }
    }

    private fun isFresh(location: Location): Boolean {
        val elapsedNanos = location.elapsedRealtimeNanos
        if (elapsedNanos > 0L) {
            val ageMs = (SystemClock.elapsedRealtimeNanos() - elapsedNanos) / 1_000_000L
            return ageMs in 0..MAX_FIX_AGE_MS
        }
        val wallAgeMs = System.currentTimeMillis() - location.time
        return wallAgeMs in 0..MAX_FIX_AGE_MS
    }

    private fun Location.toCapturedLocation(): CapturedLocation = CapturedLocation(
        latitude = latitude,
        longitude = longitude,
        altitude = if (hasAltitude()) altitude else null,
        accuracyMeters = if (hasAccuracy()) accuracy else null,
        capturedAt = if (time > 0L) time else System.currentTimeMillis(),
        provider = provider ?: "gps",
    )
}
