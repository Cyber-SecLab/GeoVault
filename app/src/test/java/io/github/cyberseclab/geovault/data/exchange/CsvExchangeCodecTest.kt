package io.github.cyberseclab.geovault.data.exchange

import io.github.cyberseclab.geovault.domain.model.CoordinateSystem
import io.github.cyberseclab.geovault.domain.model.PrivacyLevel
import io.github.cyberseclab.geovault.domain.model.newPlace
import io.github.cyberseclab.geovault.ui.theme.PlaceCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvExchangeCodecTest {

    @Test
    fun `export and import CSV preserves fields including commas and quotes`() {
        val place = newPlace(
            id = "csv-uuid-1",
            name = "Cafe \"Aroma\", Central",
            category = PlaceCategory.CAFE,
            latitude = 31.230416,
            longitude = 121.473701,
            altitude = 12.5,
            coordinateSystem = CoordinateSystem.WGS84,
            address = "No. 1, Nanjing Rd",
            city = "Shanghai",
            country = "China",
            note = "Great espresso,\nquiet upstairs",
            tags = listOf("coffee", "wifi"),
            privacyLevel = PrivacyLevel.NORMAL,
        )

        val csv = CsvExchangeCodec.export(listOf(place), includeBom = true)
        assertTrue(csv.startsWith("\uFEFF"))

        val (imported, invalid) = CsvExchangeCodec.importFromString(csv)
        assertEquals(0, invalid)
        assertEquals(1, imported.size)

        val p = imported[0]
        assertEquals(place.id, p.id)
        assertEquals(place.name, p.name)
        assertEquals(place.latitude, p.latitude, 1e-6)
        assertEquals(place.longitude, p.longitude, 1e-6)
        assertEquals(12.5, p.altitude!!, 1e-6)
        assertEquals("Shanghai", p.city)
        assertEquals("China", p.country)
        assertEquals("Great espresso,\nquiet upstairs", p.note)
        assertEquals(listOf("coffee", "wifi"), p.tags)
    }

    @Test
    fun `import supports Google My Maps style flexible headers and skips invalid rows`() {
        val raw = """
            Title,Lat,Lng,Description,Folder
            Tower,35.658581,139.745433,Nice view,attraction
            Broken,999.0,139.0,Invalid lat,park
        """.trimIndent()

        val (imported, invalid) = CsvExchangeCodec.importFromString(raw)
        assertEquals(1, imported.size)
        assertEquals(1, invalid)
        assertEquals("Tower", imported[0].name)
        assertEquals(35.658581, imported[0].latitude, 1e-6)
        assertEquals(PlaceCategory.ATTRACTION, imported[0].category)
    }
}
