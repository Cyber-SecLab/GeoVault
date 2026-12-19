package io.github.cyberseclab.geovault.domain.util

import io.github.cyberseclab.geovault.domain.model.newPlace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DuplicateDetectorTest {

    @Test
    fun `distanceMeters computes accurate Haversine distance`() {
        // 1 degree of latitude at the equator is ~111.195 km
        val dist = DuplicateDetector.distanceMeters(0.0, 0.0, 1.0, 0.0)
        assertEquals(111_195.0, dist, 200.0)
        assertEquals(0.0, DuplicateDetector.distanceMeters(31.23, 121.47, 31.23, 121.47), 1e-6)
    }

    @Test
    fun `detects nearby place within 50m regardless of name`() {
        val existing = listOf(
            newPlace(id = "1", name = "Old Coffee", latitude = 31.230400, longitude = 121.473700),
            newPlace(id = "2", name = "Far Away", latitude = 35.676200, longitude = 139.650300),
        )
        // ~11 meters north
        val matches = DuplicateDetector.findDuplicates(
            candidateName = "Different Name",
            latitude = 31.230500,
            longitude = 121.473700,
            existingPlaces = existing,
        )
        assertEquals(1, matches.size)
        assertEquals("1", matches[0].place.id)
        assertTrue(matches[0].distanceMeters < 20.0)
    }

    @Test
    fun `detects similar name within 150m but ignores different name at 100m`() {
        val existing = listOf(
            newPlace(id = "1", name = "Central Park", latitude = 31.230400, longitude = 121.473700),
        )
        // ~100m north (0.0009 deg lat)
        val sameName = DuplicateDetector.findDuplicates(
            candidateName = "central park",
            latitude = 31.231300,
            longitude = 121.473700,
            existingPlaces = existing,
        )
        assertEquals(1, sameName.size)
        assertTrue(sameName[0].nameSimilar)

        val diffName = DuplicateDetector.findDuplicates(
            candidateName = "Subway Exit",
            latitude = 31.231300,
            longitude = 121.473700,
            existingPlaces = existing,
        )
        assertTrue(diffName.isEmpty())
    }
}
