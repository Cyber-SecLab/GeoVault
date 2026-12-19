package io.github.cyberseclab.geovault.data.remote

import io.github.cyberseclab.geovault.data.local.entity.PlaceEntity
import io.github.cyberseclab.geovault.data.local.entity.VisitEntity
import io.github.cyberseclab.geovault.domain.model.deriveCountryFromAddress
import org.json.JSONArray
import org.json.JSONObject

/**
 * Serializes/deserializes GeoVault JSON payloads (schema v7, backward-compatible with Qarib v5).
 */
object PlacesJsonSerializer {

    const val SCHEMA_VERSION = 7

    fun serialize(
        places: List<PlaceEntity>,
        visitsByPlaceId: Map<String, List<VisitEntity>> = emptyMap(),
        tagsByPlaceId: Map<String, List<String>> = emptyMap(),
    ): String {
        val root = JSONObject()
        root.put("version", SCHEMA_VERSION)
        root.put("exportedAt", System.currentTimeMillis())

        val array = JSONArray()
        for (place in places) {
            val obj = JSONObject()
            obj.put("id", place.id)
            obj.put("name", place.name)
            obj.put("category", place.category)
            obj.put("latitude", place.latitude)
            obj.put("longitude", place.longitude)
            obj.put("altitude", place.altitude ?: JSONObject.NULL)
            obj.put("accuracyMeters", place.accuracyMeters?.toDouble() ?: JSONObject.NULL)
            obj.put("coordinateSystem", place.coordinateSystem)
            obj.put("originalLatitude", place.originalLatitude ?: JSONObject.NULL)
            obj.put("originalLongitude", place.originalLongitude ?: JSONObject.NULL)
            obj.put("address", place.address)
            obj.put("city", place.city)
            obj.put("country", place.country)
            obj.put("note", place.note)
            obj.put("visited", place.visited)
            obj.put("hasPhoto", place.photoPath.isNotEmpty())
            obj.put("source", place.source)
            obj.put("privacyLevel", place.privacyLevel)
            obj.put("capturedAt", place.capturedAt ?: JSONObject.NULL)
            obj.put("folderId", place.folderId ?: JSONObject.NULL)
            obj.put("createdAt", place.createdAt)
            obj.put("updatedAt", place.updatedAt)
            obj.put("deleted", place.deleted)

            val tagsArray = JSONArray()
            tagsByPlaceId[place.id].orEmpty().forEach { tagsArray.put(it) }
            obj.put("tags", tagsArray)

            val visitsArray = JSONArray()
            visitsByPlaceId[place.id]?.forEach { visit ->
                val v = JSONObject()
                v.put("id", visit.id)
                v.put("visitedAt", visit.visitedAt)
                v.put("note", visit.note)
                v.put("hasPhotos", visit.photoPaths != "[]" && visit.photoPaths.isNotEmpty())
                val photoCount = try {
                    JSONArray(visit.photoPaths).length()
                } catch (_: Exception) {
                    0
                }
                v.put("photoCount", photoCount)
                v.put("createdAt", visit.createdAt)
                v.put("updatedAt", visit.updatedAt)
                v.put("deleted", visit.deleted)
                visitsArray.put(v)
            }
            obj.put("visits", visitsArray)

            array.put(obj)
        }
        root.put("places", array)
        return root.toString(2)
    }

    fun deserialize(json: String, localPhotoPaths: Map<String, String> = emptyMap()): List<PlaceEntity> {
        if (json.isBlank()) return emptyList()

        val root = JSONObject(json)
        val array = root.optJSONArray("places") ?: JSONArray()
        val result = mutableListOf<PlaceEntity>()

        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val id = obj.getString("id")
            val address = obj.optString("address", "")
            val country = obj.optString("country", "").ifBlank { deriveCountryFromAddress(address) }
            result.add(
                PlaceEntity(
                    id = id,
                    name = obj.getString("name"),
                    category = obj.optString("category", "attraction"),
                    latitude = obj.getDouble("latitude"),
                    longitude = obj.getDouble("longitude"),
                    altitude = obj.optNullableDouble("altitude"),
                    accuracyMeters = obj.optNullableDouble("accuracyMeters")?.toFloat(),
                    coordinateSystem = obj.optString("coordinateSystem", "WGS-84").ifBlank { "WGS-84" },
                    originalLatitude = obj.optNullableDouble("originalLatitude"),
                    originalLongitude = obj.optNullableDouble("originalLongitude"),
                    address = address,
                    city = obj.optString("city", ""),
                    note = obj.optString("note", ""),
                    country = country,
                    visited = obj.optBoolean("visited", false),
                    photoPath = localPhotoPaths[id].orEmpty(),
                    source = obj.optString("source", "import_json").ifBlank { "import_json" },
                    privacyLevel = obj.optString("privacyLevel", "normal").ifBlank { "normal" },
                    capturedAt = obj.optNullableLong("capturedAt"),
                    folderId = if (obj.has("folderId") && !obj.isNull("folderId")) obj.optString("folderId").takeIf { it.isNotBlank() } else null,
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    deleted = obj.optBoolean("deleted", false),
                )
            )
        }
        return result
    }

    fun deserializeTags(json: String): Map<String, List<String>> {
        if (json.isBlank()) return emptyMap()
        val root = JSONObject(json)
        val places = root.optJSONArray("places") ?: JSONArray()
        val result = mutableMapOf<String, List<String>>()
        for (i in 0 until places.length()) {
            val placeObj = places.getJSONObject(i)
            val placeId = placeObj.getString("id")
            val tagsArray = placeObj.optJSONArray("tags") ?: continue
            val tags = List(tagsArray.length()) { tagsArray.optString(it).trim() }.filter { it.isNotEmpty() }
            if (tags.isNotEmpty()) {
                result[placeId] = tags
            }
        }
        return result
    }

    fun deserializeVisits(
        json: String,
        localPhotoPathsByVisitId: Map<String, List<String>> = emptyMap(),
    ): List<VisitEntity> {
        if (json.isBlank()) return emptyList()
        val root = JSONObject(json)
        val places = root.optJSONArray("places") ?: JSONArray()
        val result = mutableListOf<VisitEntity>()

        for (i in 0 until places.length()) {
            val placeObj = places.getJSONObject(i)
            val placeId = placeObj.getString("id")
            val visits = placeObj.optJSONArray("visits") ?: continue

            for (j in 0 until visits.length()) {
                val v = visits.getJSONObject(j)
                val visitId = v.getString("id")
                val localPaths = localPhotoPathsByVisitId[visitId] ?: emptyList()
                val photoPathsJson = if (localPaths.isEmpty()) "[]" else {
                    val arr = JSONArray()
                    localPaths.forEach { arr.put(it) }
                    arr.toString()
                }
                result.add(
                    VisitEntity(
                        id = visitId,
                        placeId = placeId,
                        visitedAt = v.optLong("visitedAt", System.currentTimeMillis()),
                        note = v.optString("note", ""),
                        photoPaths = photoPathsJson,
                        createdAt = v.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = v.optLong("updatedAt", System.currentTimeMillis()),
                        deleted = v.optBoolean("deleted", false),
                    )
                )
            }
        }
        return result
    }

    private fun JSONObject.optNullableDouble(key: String): Double? =
        if (has(key) && !isNull(key)) optDouble(key).takeUnless { it.isNaN() } else null

    private fun JSONObject.optNullableLong(key: String): Long? =
        if (has(key) && !isNull(key)) optLong(key) else null
}
