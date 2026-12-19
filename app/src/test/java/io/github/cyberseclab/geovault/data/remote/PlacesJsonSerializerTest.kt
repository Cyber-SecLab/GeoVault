package io.github.cyberseclab.geovault.data.remote

import io.github.cyberseclab.geovault.data.local.entity.PlaceEntity
import io.github.cyberseclab.geovault.data.local.entity.VisitEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class PlacesJsonSerializerTest {

    @Test
    fun `serialize and deserialize v7 places, tags, and visits round trip`() {
        val place = PlaceEntity(
            id = "place-001",
            name = "Observatory",
            category = "attraction",
            latitude = 51.476852,
            longitude = -0.000500,
            altitude = 46.5,
            accuracyMeters = 8.0f,
            coordinateSystem = "WGS-84",
            address = "Greenwich, London, UK",
            city = "London",
            note = "Prime Meridian",
            country = "UK",
            visited = true,
            source = "gps",
            privacyLevel = "private",
            capturedAt = 1_700_000_000_000L,
            folderId = "folder-uk-trip",
            createdAt = 1_700_000_000_000L,
            updatedAt = 1_700_000_100_000L,
        )
        val visit = VisitEntity(
            id = "visit-001",
            placeId = "place-001",
            visitedAt = 1_700_000_050_000L,
            note = "Clear sky",
            photoPaths = "[]",
            createdAt = 1_700_000_050_000L,
            updatedAt = 1_700_000_050_000L,
        )

        val json = PlacesJsonSerializer.serialize(
            places = listOf(place),
            visitsByPlaceId = mapOf(place.id to listOf(visit)),
            tagsByPlaceId = mapOf(place.id to listOf("astronomy", "london")),
        )

        val decodedPlaces = PlacesJsonSerializer.deserialize(json)
        val decodedVisits = PlacesJsonSerializer.deserializeVisits(json)
        val decodedTags = PlacesJsonSerializer.deserializeTags(json)

        assertEquals(1, decodedPlaces.size)
        val p = decodedPlaces[0]
        assertEquals(place.id, p.id)
        assertEquals(place.name, p.name)
        assertEquals(place.latitude, p.latitude, 1e-9)
        assertEquals(place.longitude, p.longitude, 1e-9)
        assertEquals(46.5, p.altitude!!, 1e-6)
        assertEquals(8.0f, p.accuracyMeters!!, 1e-4f)
        assertEquals("WGS-84", p.coordinateSystem)
        assertEquals("London", p.city)
        assertEquals("gps", p.source)
        assertEquals("private", p.privacyLevel)
        assertEquals(1_700_000_000_000L, p.capturedAt)
        assertEquals("folder-uk-trip", p.folderId)

        assertEquals(listOf("astronomy", "london"), decodedTags[place.id])

        assertEquals(1, decodedVisits.size)
        assertEquals(visit.id, decodedVisits[0].id)
        assertEquals(visit.note, decodedVisits[0].note)
    }
}
