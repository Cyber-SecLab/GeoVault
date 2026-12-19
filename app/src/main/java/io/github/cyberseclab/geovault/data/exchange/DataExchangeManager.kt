package io.github.cyberseclab.geovault.data.exchange

import io.github.cyberseclab.geovault.data.repository.PlacesRepository
import io.github.cyberseclab.geovault.domain.model.Place
import io.github.cyberseclab.geovault.domain.model.PrivacyLevel
import io.github.cyberseclab.geovault.domain.util.DuplicateDetector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Coordinates safe, privacy-aware export and preview-first import across
 * CSV, KML, GPX, and JSON formats.
 */
@Singleton
class DataExchangeManager @Inject constructor(
    private val placesRepository: PlacesRepository,
) {
    /**
     * Filters places according to [options], enforcing privacy restrictions
     * (private & sensitive places are excluded unless explicitly opted in).
     */
    suspend fun filterPlacesForExport(options: ExportOptions): List<Place> {
        var places = placesRepository.places.first()
        if (options.onlyPlaceIds != null) {
            places = places.filter { it.id in options.onlyPlaceIds }
        }
        if (options.categoryFilter != null) {
            places = places.filter { it.category == options.categoryFilter }
        }
        if (!options.includePrivateAndSensitive) {
            places = places.filter {
                it.privacyLevel != PrivacyLevel.PRIVATE && it.privacyLevel != PrivacyLevel.SENSITIVE
            }
        }
        return places
    }

    suspend fun exportToStream(
        options: ExportOptions,
        output: OutputStream,
    ): Int = withContext(Dispatchers.IO) {
        val places = filterPlacesForExport(options)
        val payload = when (options.format) {
            DataFormat.CSV -> CsvExchangeCodec.export(places)
            DataFormat.KML -> KmlExchangeCodec.export(places)
            DataFormat.GPX -> GpxExchangeCodec.export(places)
            DataFormat.JSON -> JsonExchangeCodec.export(places)
        }
        output.write(payload.toByteArray(Charsets.UTF_8))
        output.flush()
        places.size
    }

    /**
     * Parses [input] and matches against existing places without mutating the database.
     * Callers must present [ImportPreview] to the user for explicit confirmation.
     */
    suspend fun previewImport(
        input: InputStream,
        fileName: String,
        explicitFormat: DataFormat? = null,
    ): ImportPreview = withContext(Dispatchers.IO) {
        val rawBytes = input.readBytes()
        val rawText = rawBytes.toString(Charsets.UTF_8)
        val format = explicitFormat
            ?: DataFormat.detectFromFileName(fileName)
            ?: detectFormatFromContent(rawText)
            ?: throw IllegalArgumentException("Unsupported or unrecognized file format")

        val (parsed, invalidRows) = when (format) {
            DataFormat.CSV -> CsvExchangeCodec.importFromString(rawText)
            DataFormat.KML -> KmlExchangeCodec.importFromString(rawText)
            DataFormat.GPX -> GpxExchangeCodec.importFromString(rawText)
            DataFormat.JSON -> JsonExchangeCodec.importFromString(rawText)
        }

        val existing = placesRepository.places.first()
        val existingById = existing.associateBy { it.id }

        val candidates = parsed.map { candidate ->
            val idMatch = existingById[candidate.id]
            val duplicate = if (idMatch != null) {
                val dist = DuplicateDetector.distanceMeters(
                    candidate.latitude,
                    candidate.longitude,
                    idMatch.latitude,
                    idMatch.longitude,
                )
                io.github.cyberseclab.geovault.domain.util.DuplicateMatch(
                    place = idMatch,
                    distanceMeters = dist,
                    nameSimilar = true,
                )
            } else {
                DuplicateDetector.findDuplicates(
                    candidateName = candidate.name,
                    latitude = candidate.latitude,
                    longitude = candidate.longitude,
                    existingPlaces = existing,
                ).firstOrNull()
            }
            ImportCandidate(place = candidate, duplicateMatch = duplicate)
        }

        ImportPreview(
            format = format,
            fileName = fileName,
            candidates = candidates,
            skippedInvalidRows = invalidRows,
        )
    }

    /**
     * Executes a previously previewed import using the user-confirmed [strategy].
     */
    suspend fun executeImport(
        preview: ImportPreview,
        strategy: ImportConflictStrategy,
    ): ImportExecutionResult = withContext(Dispatchers.IO) {
        var imported = 0
        var updated = 0
        var skipped = 0
        val toSave = mutableListOf<Place>()

        for (candidate in preview.candidates) {
            val dup = candidate.duplicateMatch
            if (dup == null) {
                toSave.add(candidate.place)
                imported++
            } else {
                when (strategy) {
                    ImportConflictStrategy.SKIP_DUPLICATES -> skipped++
                    ImportConflictStrategy.KEEP_BOTH -> {
                        toSave.add(candidate.place.copy(id = UUID.randomUUID().toString()))
                        imported++
                    }
                    ImportConflictStrategy.OVERWRITE_EXISTING -> {
                        toSave.add(
                            candidate.place.copy(
                                id = dup.place.id,
                                createdAt = dup.place.createdAt,
                                photoPath = candidate.place.photoPath.ifBlank { dup.place.photoPath },
                            )
                        )
                        updated++
                    }
                }
            }
        }

        if (toSave.isNotEmpty()) {
            placesRepository.importPlaces(toSave)
        }

        ImportExecutionResult(
            importedCount = imported,
            updatedCount = updated,
            skippedCount = skipped,
        )
    }

    internal fun detectFormatFromContent(text: String): DataFormat? {
        val trimmed = text.trimStart('\uFEFF', ' ', '\t', '\r', '\n')
        return when {
            trimmed.startsWith("{") -> DataFormat.JSON
            trimmed.contains("<kml", ignoreCase = true) -> DataFormat.KML
            trimmed.contains("<gpx", ignoreCase = true) -> DataFormat.GPX
            trimmed.contains(",") && trimmed.lines().size >= 2 -> DataFormat.CSV
            else -> null
        }
    }
}
