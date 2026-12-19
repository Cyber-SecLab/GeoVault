package io.github.cyberseclab.geovault.domain.map

import io.github.cyberseclab.geovault.domain.model.CoordinateSystem
import org.junit.Assert.assertTrue
import org.junit.Test

class ExternalMapAdapterTest {

    @Test
    fun `builds Google Maps app and web URIs`() {
        val appUri = ExternalMapAdapter.buildGoogleMapsAppUri(35.6762, 139.6503, "Tokyo Station")
        assertTrue(appUri.startsWith("geo:35.6762,139.6503?q=35.6762,139.6503("))
        assertTrue(appUri.contains("Tokyo%20Station"))

        val webUrl = ExternalMapAdapter.buildGoogleMapsWebUrl(35.6762, 139.6503)
        assertTrue(webUrl.contains("query=35.6762,139.6503"))
    }

    @Test
    fun `builds Amap URI with dev=1 for WGS-84 and dev=0 for GCJ-02`() {
        val wgsUri = ExternalMapAdapter.buildAmapAppUri(31.2304, 121.4737, "Bund", CoordinateSystem.WGS84)
        assertTrue(wgsUri.startsWith("androidamap://viewMap?"))
        assertTrue(wgsUri.contains("dev=1"))

        val gcjUri = ExternalMapAdapter.buildAmapAppUri(31.2304, 121.4737, "Bund", CoordinateSystem.GCJ02)
        assertTrue(gcjUri.contains("dev=0"))

        val webUrl = ExternalMapAdapter.buildAmapWebUrl(31.2304, 121.4737, "Bund")
        assertTrue(webUrl.contains("position=121.4737,31.2304"))
    }
}
