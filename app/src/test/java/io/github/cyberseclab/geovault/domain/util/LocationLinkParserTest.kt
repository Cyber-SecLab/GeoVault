package io.github.cyberseclab.geovault.domain.util

import io.github.cyberseclab.geovault.domain.model.CoordinateSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class LocationLinkParserTest {

    @Test
    fun `parses standard geo URI with label`() {
        val parsed = LocationLinkParser.parse("geo:30.242945,120.148732?q=30.242945,120.148732(West%20Lake)")
        assertNotNull(parsed)
        assertEquals(30.242945, parsed!!.latitude, 1e-6)
        assertEquals(120.148732, parsed.longitude, 1e-6)
        assertEquals("West Lake", parsed.name)
        assertEquals(CoordinateSystem.WGS84, parsed.coordinateSystem)
    }

    @Test
    fun `parses Google Maps @lat,lng URL`() {
        val parsed = LocationLinkParser.parse("https://www.google.com/maps/place/Tokyo/@35.6762,139.6503,15z")
        assertNotNull(parsed)
        assertEquals(35.6762, parsed!!.latitude, 1e-6)
        assertEquals(139.6503, parsed.longitude, 1e-6)
        assertEquals(CoordinateSystem.WGS84, parsed.coordinateSystem)
    }

    @Test
    fun `parses Amap marker URL with longitude-first position and tags as GCJ-02`() {
        val parsed = LocationLinkParser.parse("https://uri.amap.com/marker?position=116.397428,39.90923&name=Tiananmen")
        assertNotNull(parsed)
        assertEquals(39.90923, parsed!!.latitude, 1e-6)
        assertEquals(116.397428, parsed.longitude, 1e-6)
        assertEquals("Tiananmen", parsed.name)
        assertEquals(CoordinateSystem.GCJ02, parsed.coordinateSystem)
    }

    @Test
    fun `parses plain coordinate text`() {
        val parsed = LocationLinkParser.parse("Meet here: -33.8688, 151.2093")
        assertNotNull(parsed)
        assertEquals(-33.8688, parsed!!.latitude, 1e-6)
        assertEquals(151.2093, parsed.longitude, 1e-6)
    }

    @Test
    fun `rejects out of range or invalid strings`() {
        assertNull(LocationLinkParser.parse("Hello world without coordinates"))
        assertNull(LocationLinkParser.parse("geo:95.000,120.000"))
    }
}
