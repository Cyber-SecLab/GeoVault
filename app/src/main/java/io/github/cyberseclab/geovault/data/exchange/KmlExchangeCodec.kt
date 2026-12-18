package io.github.cyberseclab.geovault.data.exchange

import io.github.cyberseclab.geovault.domain.model.CoordinateSystem
import io.github.cyberseclab.geovault.domain.model.Place
import io.github.cyberseclab.geovault.domain.model.PlaceSource
import io.github.cyberseclab.geovault.domain.model.PrivacyLevel
import io.github.cyberseclab.geovault.domain.model.deriveCountryFromAddress
import io.github.cyberseclab.geovault.domain.model.newPlace
import io.github.cyberseclab.geovault.ui.theme.PlaceCategory
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.InputStream
import java.io.StringReader
import java.util.UUID
import javax.xml.parsers.DocumentBuilderFactory

/**
 * KML 2.2 importer/exporter compatible with Google My Maps and Google Earth.
 * Groups exported placemarks into <Folder> elements by category and preserves
 * GeoVault metadata in <ExtendedData>.
 */
object KmlExchangeCodec {

    fun export(places: List<Place>, documentName: String = "GeoVault Export"): String {
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        sb.append("<kml xmlns=\"http://www.opengis.net/kml/2.2\">\n")
        sb.append("  <Document>\n")
        sb.append("    <name>${escapeXml(documentName)}</name>\n")

        val grouped = places.groupBy { it.categoryKey.ifBlank { it.category.storageKey } }
        for ((categoryKey, group) in grouped) {
            sb.append("    <Folder>\n")
            sb.append("      <name>${escapeXml(categoryKey)}</name>\n")
            for (place in group) {
                sb.append("      <Placemark>\n")
                sb.append("        <name>${escapeXml(place.name)}</name>\n")
                if (place.note.isNotBlank() || place.address.isNotBlank()) {
                    val desc = listOf(place.address, place.note).filter { it.isNotBlank() }.joinToString("\n")
                    sb.append("        <description>${escapeXml(desc)}</description>\n")
                }
                sb.append("        <ExtendedData>\n")
                sb.appendData("uuid", place.id)
                sb.appendData("category", categoryKey)
                if (place.country.isNotBlank()) sb.appendData("country", place.country)
                if (place.city.isNotBlank()) sb.appendData("city", place.city)
                if (place.address.isNotBlank()) sb.appendData("address", place.address)
                if (place.note.isNotBlank()) sb.appendData("note", place.note)
                if (place.tags.isNotEmpty()) sb.appendData("tags", place.tags.joinToString(";"))
                sb.appendData("coordinateSystem", place.coordinateSystem.storageKey)
                sb.appendData("privacyLevel", place.privacyLevel.storageKey)
                sb.appendData("source", place.source)
                sb.append("        </ExtendedData>\n")
                sb.append("        <Point>\n")
                // KML coordinate order is strictly: longitude,latitude[,altitude]
                val coordText = if (place.altitude != null) {
                    "${place.longitude},${place.latitude},${place.altitude}"
                } else {
                    "${place.longitude},${place.latitude}"
                }
                sb.append("          <coordinates>$coordText</coordinates>\n")
                sb.append("        </Point>\n")
                sb.append("      </Placemark>\n")
            }
            sb.append("    </Folder>\n")
        }

        sb.append("  </Document>\n")
        sb.append("</kml>\n")
        return sb.toString()
    }

    fun import(input: InputStream): Pair<List<Place>, Int> {
        val doc = newHardenedDocumentBuilder().parse(input)
        return parseDocument(doc)
    }

    fun importFromString(kml: String): Pair<List<Place>, Int> {
        val doc = newHardenedDocumentBuilder().parse(InputSource(StringReader(kml)))
        return parseDocument(doc)
    }

    private fun parseDocument(doc: Document): Pair<List<Place>, Int> {
        val places = mutableListOf<Place>()
        var invalidCount = 0

        val placemarkNodes = doc.getElementsByTagName("Placemark")
        for (i in 0 until placemarkNodes.length) {
            val pm = placemarkNodes.item(i) as? Element ?: continue

            val folderName = findParentFolderName(pm)
            val name = directChildText(pm, "name")
            val description = directChildText(pm, "description")
            val coordsText = firstDescendantText(pm, "coordinates")
            val extData = parseExtendedData(pm)

            val parsedCoord = parseKmlCoordinates(coordsText)
            if (parsedCoord == null) {
                invalidCount++
                continue
            }

            val (lat, lon, alt) = parsedCoord
            val catKey = extData["category"]
                ?.takeIf { it.isNotBlank() }
                ?: folderName.lowercase().ifBlank { PlaceCategory.ATTRACTION.storageKey }
            val address = extData["address"].orEmpty()
            val country = extData["country"].orEmpty().ifBlank { deriveCountryFromAddress(address) }
            val note = extData["note"].orEmpty().ifBlank { description }
            val tags = extData["tags"].orEmpty()
                .split(";", ",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            val crs = CoordinateSystem.fromStorageKey(extData["coordinateSystem"])
            val preserveOriginal = crs != CoordinateSystem.WGS84

            places.add(
                newPlace(
                    id = extData["uuid"]?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(),
                    name = name.ifBlank { "Imported place" },
                    category = PlaceCategory.fromStorageKey(catKey),
                    categoryKey = catKey,
                    latitude = lat,
                    longitude = lon,
                    altitude = alt,
                    coordinateSystem = crs,
                    originalLatitude = if (preserveOriginal) lat else null,
                    originalLongitude = if (preserveOriginal) lon else null,
                    address = address,
                    city = extData["city"].orEmpty(),
                    country = country,
                    note = note,
                    tags = tags,
                    source = PlaceSource.IMPORT_KML,
                    privacyLevel = PrivacyLevel.fromStorageKey(extData["privacyLevel"]),
                )
            )
        }

        return places to invalidCount
    }

    private fun findParentFolderName(element: Element): String {
        var parent: Node? = element.parentNode
        while (parent != null) {
            if (parent is Element && parent.tagName.equals("Folder", ignoreCase = true)) {
                return directChildText(parent, "name")
            }
            parent = parent.parentNode
        }
        return ""
    }

    private fun parseExtendedData(placemark: Element): Map<String, String> {
        val result = mutableMapOf<String, String>()
        val dataNodes = placemark.getElementsByTagName("Data")
        for (i in 0 until dataNodes.length) {
            val dataEl = dataNodes.item(i) as? Element ?: continue
            val key = dataEl.getAttribute("name")?.trim().orEmpty()
            val value = directChildText(dataEl, "value")
            if (key.isNotEmpty() && value.isNotEmpty()) {
                result[key] = value
            }
        }
        return result
    }

    private fun directChildText(parent: Element, tagName: String): String {
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node is Element && node.tagName.equals(tagName, ignoreCase = true)) {
                return node.textContent?.trim().orEmpty()
            }
        }
        return ""
    }

    private fun firstDescendantText(parent: Element, tagName: String): String {
        val list = parent.getElementsByTagName(tagName)
        return if (list.length > 0) list.item(0)?.textContent?.trim().orEmpty() else ""
    }

    private fun parseKmlCoordinates(raw: String): Triple<Double, Double, Double?>? {
        val firstTuple = raw.trim().split(Regex("\\s+")).firstOrNull() ?: return null
        val parts = firstTuple.split(",")
        if (parts.size < 2) return null
        val lon = parts[0].trim().toDoubleOrNull()?.takeIf { it in -180.0..180.0 } ?: return null
        val lat = parts[1].trim().toDoubleOrNull()?.takeIf { it in -90.0..90.0 } ?: return null
        val alt = parts.getOrNull(2)?.trim()?.toDoubleOrNull()
        return Triple(lat, lon, alt)
    }

    internal fun newHardenedDocumentBuilder() = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = false
        isExpandEntityReferences = false
        runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
        runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
    }.newDocumentBuilder()

    private fun StringBuilder.appendData(key: String, value: String) {
        append("          <Data name=\"${escapeXml(key)}\"><value>${escapeXml(value)}</value></Data>\n")
    }

    private fun escapeXml(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
