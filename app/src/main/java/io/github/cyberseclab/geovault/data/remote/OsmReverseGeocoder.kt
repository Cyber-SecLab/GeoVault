package io.github.cyberseclab.geovault.data.remote

import io.github.cyberseclab.geovault.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class ReverseGeocodeResult(
    val countryZh: String,
    val cityZh: String,
    val localAddress: String,
)

sealed class ReverseGeocodeOutcome {
    data class Success(val result: ReverseGeocodeResult) : ReverseGeocodeOutcome()
    data class Error(val message: String) : ReverseGeocodeOutcome()
}

/**
 * Strictly on-demand, user-triggered OpenStreetMap Nominatim reverse geocoder.
 *
 * - NEVER called automatically in the background or on save.
 * - Uses HTTPS only (`https://nominatim.openstreetmap.org/reverse`).
 * - Fetches Chinese country/region & city (`accept-language=zh-CN`) and
 *   local-language street address (native OSM script).
 */
@Singleton
class OsmReverseGeocoder @Inject constructor() {

    companion object {
        private const val BASE_URL = "https://nominatim.openstreetmap.org/reverse"
        private const val TIMEOUT_MS = 12_000
    }

    suspend fun reverseGeocode(latitude: Double, longitude: Double): ReverseGeocodeOutcome =
        withContext(Dispatchers.IO) {
            try {
                val latStr = String.format(Locale.US, "%.7f", latitude)
                val lonStr = String.format(Locale.US, "%.7f", longitude)

                val zhUrl = "$BASE_URL?format=jsonv2&lat=$latStr&lon=$lonStr&addressdetails=1&accept-language=zh-CN"
                val localUrl = "$BASE_URL?format=jsonv2&lat=$latStr&lon=$lonStr&addressdetails=1"

                val zhJson = fetchHttpsJson(zhUrl, acceptLanguage = "zh-CN")
                val localJson = runCatching { fetchHttpsJson(localUrl, acceptLanguage = null) }
                    .getOrDefault(zhJson)

                val parsed = parseReverseGeocodeJson(zhJson, localJson)
                if (parsed.countryZh.isBlank() && parsed.localAddress.isBlank()) {
                    ReverseGeocodeOutcome.Error("No address found for these coordinates")
                } else {
                    ReverseGeocodeOutcome.Success(parsed)
                }
            } catch (e: Exception) {
                ReverseGeocodeOutcome.Error(e.message ?: e.javaClass.simpleName)
            }
        }

    private fun fetchHttpsJson(urlString: String, acceptLanguage: String?): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("User-Agent", "GeoVault/${BuildConfig.VERSION_NAME} (Android; GPL-3.0)")
            setRequestProperty("Accept", "application/json")
            if (acceptLanguage != null) {
                setRequestProperty("Accept-Language", acceptLanguage)
            }
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code from OpenStreetMap Nominatim")
            }
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    internal fun parseReverseGeocodeJson(zhJson: String, localJson: String): ReverseGeocodeResult {
        val zhRoot = JSONObject(zhJson)
        val zhAddr = zhRoot.optJSONObject("address")

        val countryZh = zhAddr?.optString("country", "")?.trim().orEmpty()
        val cityZh = listOf("city", "town", "municipality", "village", "county", "state")
            .firstNotNullOfOrNull { key ->
                zhAddr?.optString(key, "")?.trim()?.takeIf { it.isNotEmpty() }
            }
            .orEmpty()

        val localRoot = runCatching { JSONObject(localJson) }.getOrDefault(zhRoot)
        val localAddress = localRoot.optString("display_name", "").trim()

        return ReverseGeocodeResult(
            countryZh = countryZh,
            cityZh = cityZh,
            localAddress = localAddress,
        )
    }
}
