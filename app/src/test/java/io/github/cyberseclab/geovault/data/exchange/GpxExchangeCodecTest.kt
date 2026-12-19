package io.github.cyberseclab.geovault.data.exchange

import io.github.cyberseclab.geovault.domain.model.newPlace
import io.github.cyberseclab.geovault.ui.theme.PlaceCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GpxExchangeCodecTest {

    @Test
    fun `export and import GPX 1_1 preserves coordinates, elevation, name, note, and type`() {
        val place = newPlace(
            name = "Summit Peak",
            category = PlaceCategory.ACTIVITY,
            latitude = 46.5422,
            longitude = 7.9821,
            altitude = 3454.0,
            note = "Alpine trailhead",
        )

        val gpx = GpxExchangeCodec.export(listOf(place))
        assertTrue(gpx.contains("version=\"1.1\""))
        assertTrue(gpx.contains("<ele>3454.0</ele>"))

        val (imported, invalid) = GpxExchangeCodec.importFromString(gpx)
        assertEquals(0, invalid)
        assertEquals(1, imported.size)

        val p = imported[0]
        assertEquals("Summit Peak", p.name)
        assertEquals(46.5422, p.latitude, 1e-6)
        assertEquals(7.9821, p.longitude, 1e-6)
        assertEquals(3454.0, p.altitude!!, 1e-6)
        assertEquals("Alpine trailhead", p.note)
        assertEquals(PlaceCategory.ACTIVITY, p.category)
    }
}
