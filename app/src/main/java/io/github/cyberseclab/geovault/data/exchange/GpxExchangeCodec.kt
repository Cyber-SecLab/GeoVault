package io.github.cyberseclab.geovault.data.exchange

import io.github.cyberseclab.geovault.domain.model.CoordinateSystem
import io.github.cyberseclab.geovault.domain.model.Place
import io.github.cyberseclab.geovault.domain.model.PlaceSource
import io.github.cyberseclab.geovault.domain.model.newPlace
import io.github.cyberseclab.geovault.ui.theme.PlaceCategory
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.InputStream
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * GPX 1.1 waypoint (<wpt>) importer/exporter using XXE-hardened DOM XML parsing.
 */
object GpxExchangeCodec {

    private fun isoFormatter(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

    fun export(places: List<Place>): String {
        val fmt = isoFormatter()
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        sb.append("<gpx version=\"1.1\" creator=\"GeoVault\" xmlns=\"http://www.topografix.com/GPX/1/1\">\n")
        sb.append("  <metadata>\n")
        sb.append("    <name>GeoVault Export</name>\n")
        sb.append("    <time>${fmt.format(Date())}</time>\n")
        sb.append("  </metadata>\n")

        for (place in places) {
            sb.append("  <wpt lat=\"${place.latitude}\" lon=\"${place.longitude}\">\n")
            place.altitude?.let { sb.append("    <ele>$it</ele>\n") }
            val ts = place.capturedAt ?: place.createdAt
            sb.append("    <time>${fmt.format(Date(ts))}</time>\n")
            sb.append("    <name>${escapeXml(place.name)}</name>\n")
            if (place.note.isNotBlank()) {
                sb.append("    <desc>${escapeXml(place.note)}</desc>\n")
            }
            val commentParts = buildList {
                if (place.address.isNotBlank()) add(place.address)
                if (place.tags.isNotEmpty()) add(place.tags.joinToString(" ") { "#$it" })
            }
            if (commentParts.isNotEmpty()) {
                sb.append("    <cmt>${escapeXml(commentParts.joinToString(" | "))}</cmt>\n")
            }
            sb.append("    <type>${escapeXml(place.categoryKey.ifBlank { place.category.storageKey })}</type>\n")
            sb.append("  </wpt>\n")
        }

        sb.append("</gpx>\n")
        return sb.toString()
    }

    fun import(input: InputStream): Pair<List<Place>, Int> {
        val doc = KmlExchangeCodec.newHardenedDocumentBuilder().parse(input)
        return parseDocument(doc)
    }

    fun importFromString(gpx: String): Pair<List<Place>, Int> {
        val doc = KmlExchangeCodec.newHardenedDocumentBuilder().parse(InputSource(StringReader(gpx)))
        return parseDocument(doc)
    }

    private fun parseDocument(doc: Document): Pair<List<Place>, Int> {
        val places = mutableListOf<Place>()
        var invalidCount = 0

        val wptNodes = doc.getElementsByTagName("wpt")
        for (i in 0 until wptNodes.length) {
            val wpt = wptNodes.item(i) as? Element ?: continue
            val lat = wpt.getAttribute("lat")?.toDoubleOrNull()?.takeIf { it in -90.0..90.0 }
            val lon = wpt.getAttribute("lon")?.toDoubleOrNull()?.takeIf { it in -180.0..180.0 }
            if (lat == null || lon == null) {
                invalidCount++
                continue
            }

            val name = directChildText(wpt, "name")
            val desc = directChildText(wpt, "desc")
            val cmt = directChildText(wpt, "cmt")
            val ele = directChildText(wpt, "ele").toDoubleOrNull()
            val type = directChildText(wpt, "type")
            val catKey = type.lowercase().ifBlank { PlaceCategory.ATTRACTION.storageKey }

            places.add(
                newPlace(
                    name = name.ifBlank { "Imported waypoint" },
                    category = PlaceCategory.fromStorageKey(catKey),
                    categoryKey = catKey,
                    latitude = lat,
                    longitude = lon,
                    altitude = ele,
                    coordinateSystem = CoordinateSystem.WGS84,
                    note = desc.ifBlank { cmt },
                    source = PlaceSource.IMPORT_GPX,
                )
            )
        }

        return places to invalidCount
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

    private fun escapeXml(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
