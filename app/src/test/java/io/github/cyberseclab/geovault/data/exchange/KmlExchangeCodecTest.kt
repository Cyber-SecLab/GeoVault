package io.github.cyberseclab.geovault.data.exchange

import io.github.cyberseclab.geovault.domain.model.CoordinateSystem
import io.github.cyberseclab.geovault.domain.model.newPlace
import io.github.cyberseclab.geovault.ui.theme.PlaceCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KmlExchangeCodecTest {

    @Test
    fun `export and import KML preserves folder category, lon-lat-alt order, and extended data`() {
        val place = newPlace(
            id = "kml-uuid-1",
            name = "West Lake & Pagoda",
            category = PlaceCategory.PARK,
            latitude = 30.242945,
            longitude = 120.148732,
            altitude = 25.0,
            coordinateSystem = CoordinateSystem.WGS84,
            city = "Hangzhou",
            country = "China",
            note = "Sunset spot",
            tags = listOf("nature", "lake"),
        )

        val kml = KmlExchangeCodec.export(listOf(place))
        assertTrue(kml.contains("<Folder>"))
        assertTrue(kml.contains("<coordinates>120.148732,30.242945,25.0</coordinates>"))

        val (imported, invalid) = KmlExchangeCodec.importFromString(kml)
        assertEquals(0, invalid)
        assertEquals(1, imported.size)

        val p = imported[0]
        assertEquals("kml-uuid-1", p.id)
        assertEquals("West Lake & Pagoda", p.name)
        assertEquals(30.242945, p.latitude, 1e-6)
        assertEquals(120.148732, p.longitude, 1e-6)
        assertEquals(25.0, p.altitude!!, 1e-6)
        assertEquals(PlaceCategory.PARK, p.category)
        assertEquals("Hangzhou", p.city)
        assertEquals(listOf("nature", "lake"), p.tags)
    }
}
