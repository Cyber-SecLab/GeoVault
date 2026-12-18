package io.github.cyberseclab.geovault.data.exchange

import io.github.cyberseclab.geovault.domain.model.Place
import io.github.cyberseclab.geovault.domain.util.DuplicateMatch
import io.github.cyberseclab.geovault.ui.theme.PlaceCategory

enum class DataFormat(
    val extension: String,
    val mimeType: String,
    val displayName: String,
) {
    CSV("csv", "text/csv", "CSV"),
    KML("kml", "application/vnd.google-earth.kml+xml", "KML"),
    GPX("gpx", "application/gpx+xml", "GPX"),
    JSON("json", "application/json", "JSON");

    companion object {
        fun detectFromFileName(fileName: String?): DataFormat? {
            val lower = fileName?.lowercase().orEmpty()
            return when {
                lower.endsWith(".csv") -> CSV
                lower.endsWith(".kml") -> KML
                lower.endsWith(".gpx") -> GPX
                lower.endsWith(".json") -> JSON
                else -> null
            }
        }
    }
}

enum class ImportConflictStrategy {
    SKIP_DUPLICATES,
    KEEP_BOTH,
    OVERWRITE_EXISTING,
}

data class ExportOptions(
    val format: DataFormat,
    val categoryFilter: PlaceCategory? = null,
    val includePrivateAndSensitive: Boolean = false,
    val onlyPlaceIds: Set<String>? = null,
)

data class ImportCandidate(
    val place: Place,
    val duplicateMatch: DuplicateMatch? = null,
)

data class ImportPreview(
    val format: DataFormat,
    val fileName: String,
    val candidates: List<ImportCandidate>,
    val skippedInvalidRows: Int = 0,
) {
    val totalParsed: Int get() = candidates.size
    val duplicateCount: Int get() = candidates.count { it.duplicateMatch != null }
    val newCount: Int get() = candidates.count { it.duplicateMatch == null }
}

data class ImportExecutionResult(
    val importedCount: Int,
    val updatedCount: Int,
    val skippedCount: Int,
)
