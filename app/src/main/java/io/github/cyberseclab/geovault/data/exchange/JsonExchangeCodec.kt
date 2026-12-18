package io.github.cyberseclab.geovault.data.exchange

import io.github.cyberseclab.geovault.data.remote.PlacesJsonSerializer
import io.github.cyberseclab.geovault.domain.model.Place
import io.github.cyberseclab.geovault.domain.model.toDomain
import io.github.cyberseclab.geovault.domain.model.toEntity
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader

/**
 * Full-fidelity GeoVault JSON importer/exporter preserving all v7 metadata & tags.
 */
object JsonExchangeCodec {

    fun export(places: List<Place>): String {
        val entities = places.map { it.toEntity() }
        val tagsByPlaceId = places.associate { it.id to it.tags }
        return PlacesJsonSerializer.serialize(
            places = entities,
            tagsByPlaceId = tagsByPlaceId,
        )
    }

    fun import(input: InputStream): Pair<List<Place>, Int> {
        val text = BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
        return importFromString(text)
    }

    fun importFromString(json: String): Pair<List<Place>, Int> {
        val entities = PlacesJsonSerializer.deserialize(json)
        val tagsByPlaceId = PlacesJsonSerializer.deserializeTags(json)
        val places = entities.filter { !it.deleted }.map { entity ->
            entity.toDomain(tags = tagsByPlaceId[entity.id].orEmpty())
        }
        return places to 0
    }
}
