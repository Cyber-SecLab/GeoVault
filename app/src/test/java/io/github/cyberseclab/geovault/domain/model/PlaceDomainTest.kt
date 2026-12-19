package io.github.cyberseclab.geovault.domain.model

import io.github.cyberseclab.geovault.ui.screens.add.AddPlaceUiState
import io.github.cyberseclab.geovault.ui.theme.PlaceCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaceDomainTest {

    @Test
    fun `place entity domain round trip preserves fields`() {
        val original = newPlace(
            id = "test-uuid-1",
            name = "West Lake",
            category = PlaceCategory.PARK,
            latitude = 30.242945,
            longitude = 120.148732,
            address = "Xihu District, Hangzhou, China",
            note = "Scenic lake",
            country = "China",
            photoPath = "/tmp/photo.jpg",
        )

        val roundTripped = original.toEntity().toDomain()

        assertEquals(original.id, roundTripped.id)
        assertEquals(original.name, roundTripped.name)
        assertEquals(original.category, roundTripped.category)
        assertEquals(original.latitude, roundTripped.latitude, 1e-9)
        assertEquals(original.longitude, roundTripped.longitude, 1e-9)
        assertEquals(original.address, roundTripped.address)
        assertEquals(original.note, roundTripped.note)
        assertEquals(original.country, roundTripped.country)
        assertEquals(original.photoPath, roundTripped.photoPath)
    }

    @Test
    fun `deriveCountryFromAddress extracts last non-empty segment`() {
        assertEquals("China", deriveCountryFromAddress("Xihu District, Hangzhou, China"))
        assertEquals("Japan", deriveCountryFromAddress("Shibuya, Tokyo, Japan, "))
        assertEquals("", deriveCountryFromAddress("   "))
    }

    @Test
    fun `add place coordinate validation accepts valid WGS-84 range and rejects out of bounds`() {
        val valid = AddPlaceUiState(name = "Home", latitudeText = "31.2304", longitudeText = "121.4737")
        assertTrue(valid.canSave)
        assertEquals(31.2304, valid.parsedLatitude!!, 1e-6)
        assertEquals(121.4737, valid.parsedLongitude!!, 1e-6)

        val invalidLat = AddPlaceUiState(name = "Bad", latitudeText = "91.0", longitudeText = "121.0")
        assertFalse(invalidLat.canSave)
        assertNull(invalidLat.parsedLatitude)

        val invalidLon = AddPlaceUiState(name = "Bad", latitudeText = "30.0", longitudeText = "-181.5")
        assertFalse(invalidLon.canSave)
        assertNull(invalidLon.parsedLongitude)

        val blankName = AddPlaceUiState(name = "  ", latitudeText = "30.0", longitudeText = "120.0")
        assertFalse(blankName.canSave)
    }
}
