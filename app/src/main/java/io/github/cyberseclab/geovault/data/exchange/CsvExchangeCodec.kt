package io.github.cyberseclab.geovault.data.exchange

import io.github.cyberseclab.geovault.domain.model.CoordinateSystem
import io.github.cyberseclab.geovault.domain.model.Place
import io.github.cyberseclab.geovault.domain.model.PlaceSource
import io.github.cyberseclab.geovault.domain.model.PrivacyLevel
import io.github.cyberseclab.geovault.domain.model.deriveCountryFromAddress
import io.github.cyberseclab.geovault.domain.model.newPlace
import io.github.cyberseclab.geovault.ui.theme.PlaceCategory
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.util.UUID

/**
 * RFC-4180 compliant CSV importer/exporter.
 * Output is directly compatible with Google My Maps and spreadsheet tools.
 */
object CsvExchangeCodec {

    private const val UTF8_BOM = "\uFEFF"

    private val EXPORT_HEADERS = listOf(
        "Name",
        "Latitude",
        "Longitude",
        "Altitude",
        "AccuracyMeters",
        "CoordinateSystem",
        "Category",
        "Tags",
        "Country",
        "City",
        "Address",
        "Note",
        "PrivacyLevel",
        "Source",
        "Visited",
        "CreatedAt",
        "UpdatedAt",
        "UUID",
    )

    fun export(places: List<Place>, includeBom: Boolean = true): String {
        val sb = StringBuilder()
        if (includeBom) sb.append(UTF8_BOM)
        sb.append(EXPORT_HEADERS.joinToString(",") { escapeCsv(it) }).append("\r\n")

        for (place in places) {
            val row = listOf(
                place.name,
                place.latitude.toString(),
                place.longitude.toString(),
                place.altitude?.toString().orEmpty(),
                place.accuracyMeters?.toString().orEmpty(),
                place.coordinateSystem.storageKey,
                place.categoryKey.ifBlank { place.category.storageKey },
                place.tags.joinToString(";"),
                place.country,
                place.city,
                place.address,
                place.note,
                place.privacyLevel.storageKey,
                place.source,
                place.visited.toString(),
                place.createdAt.toString(),
                place.updatedAt.toString(),
                place.id,
            )
            sb.append(row.joinToString(",") { escapeCsv(it) }).append("\r\n")
        }
        return sb.toString()
    }

    fun import(input: InputStream): Pair<List<Place>, Int> {
        val text = BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
        return importFromString(text)
    }

    fun importFromString(rawText: String): Pair<List<Place>, Int> {
        val cleaned = rawText.removePrefix(UTF8_BOM)
        val rows = parseCsvRows(cleaned)
        if (rows.size < 2) return emptyList<Place>() to 0

        val headerIndex = rows.first()
            .mapIndexed { idx, col -> col.trim().lowercase() to idx }
            .toMap()

        fun findCol(vararg aliases: String): Int? =
            aliases.firstNotNullOfOrNull { headerIndex[it] }

        val nameIdx = findCol("name", "title", "place", "地点名称", "名称")
        val latIdx = findCol("latitude", "lat", "y", "纬度")
        val lonIdx = findCol("longitude", "lon", "lng", "long", "x", "经度")
        val altIdx = findCol("altitude", "ele", "elevation", "海拔")
        val accIdx = findCol("accuracymeters", "accuracy", "精度")
        val crsIdx = findCol("coordinatesystem", "crs", "坐标系")
        val catIdx = findCol("category", "folder", "group", "type", "分类")
        val tagsIdx = findCol("tags", "tag", "labels", "标签")
        val countryIdx = findCol("country", "国家")
        val cityIdx = findCol("city", "城市")
        val addressIdx = findCol("address", "addr", "地址")
        val noteIdx = findCol("note", "notes", "description", "desc", "comment", "备注")
        val privacyIdx = findCol("privacylevel", "privacy", "隐私等级")
        val uuidIdx = findCol("uuid", "id")

        if (latIdx == null || lonIdx == null) return emptyList<Place>() to (rows.size - 1)

        val places = mutableListOf<Place>()
        var invalidCount = 0

        for (i in 1 until rows.size) {
            val row = rows[i]
            if (row.all { it.isBlank() }) continue

            fun cell(idx: Int?): String = if (idx != null && idx < row.size) row[idx].trim() else ""

            val lat = cell(latIdx).toDoubleOrNull()?.takeIf { it in -90.0..90.0 }
            val lon = cell(lonIdx).toDoubleOrNull()?.takeIf { it in -180.0..180.0 }
            if (lat == null || lon == null) {
                invalidCount++
                continue
            }

            val name = cell(nameIdx).ifBlank { "Imported place" }
            val address = cell(addressIdx)
            val country = cell(countryIdx).ifBlank { deriveCountryFromAddress(address) }
            val crs = CoordinateSystem.fromStorageKey(cell(crsIdx).ifBlank { "WGS-84" })
            val preserveOriginal = crs != CoordinateSystem.WGS84
            val tags = cell(tagsIdx)
                .split(";", ",", "|")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            val catKey = cell(catIdx).lowercase().ifBlank { PlaceCategory.ATTRACTION.storageKey }
            val id = cell(uuidIdx).ifBlank { UUID.randomUUID().toString() }

            places.add(
                newPlace(
                    id = id,
                    name = name,
                    category = PlaceCategory.fromStorageKey(catKey),
                    categoryKey = catKey,
                    latitude = lat,
                    longitude = lon,
                    altitude = cell(altIdx).toDoubleOrNull(),
                    accuracyMeters = cell(accIdx).toFloatOrNull(),
                    coordinateSystem = crs,
                    originalLatitude = if (preserveOriginal) lat else null,
                    originalLongitude = if (preserveOriginal) lon else null,
                    address = address,
                    city = cell(cityIdx),
                    country = country,
                    note = cell(noteIdx),
                    tags = tags,
                    source = PlaceSource.IMPORT_CSV,
                    privacyLevel = PrivacyLevel.fromStorageKey(cell(privacyIdx)),
                )
            )
        }

        return places to invalidCount
    }

    internal fun escapeCsv(value: String): String {
        val needsQuotes = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuotes) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    internal fun parseCsvRows(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0

        while (i < text.length) {
            val c = text[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') {
                        field.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(c)
                }
            } else {
                when (c) {
                    '"' -> inQuotes = true
                    ',' -> {
                        currentRow.add(field.toString())
                        field.clear()
                    }
                    '\r' -> {
                        if (i + 1 < text.length && text[i + 1] == '\n') i++
                        currentRow.add(field.toString())
                        field.clear()
                        rows.add(currentRow.toList())
                        currentRow.clear()
                    }
                    '\n' -> {
                        currentRow.add(field.toString())
                        field.clear()
                        rows.add(currentRow.toList())
                        currentRow.clear()
                    }
                    else -> field.append(c)
                }
            }
            i++
        }

        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            rows.add(currentRow.toList())
        }
        return rows
    }
}
