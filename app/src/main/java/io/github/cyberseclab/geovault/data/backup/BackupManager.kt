package io.github.cyberseclab.geovault.data.backup

import io.github.cyberseclab.geovault.BuildConfig
import io.github.cyberseclab.geovault.data.local.PhotoStorage
import io.github.cyberseclab.geovault.data.local.dao.CategoryDao
import io.github.cyberseclab.geovault.data.local.dao.FolderDao
import io.github.cyberseclab.geovault.data.local.dao.PlaceDao
import io.github.cyberseclab.geovault.data.local.dao.TagDao
import io.github.cyberseclab.geovault.data.local.dao.VisitDao
import io.github.cyberseclab.geovault.data.local.entity.CategoryEntity
import io.github.cyberseclab.geovault.data.local.entity.FolderEntity
import io.github.cyberseclab.geovault.data.local.entity.PlaceEntity
import io.github.cyberseclab.geovault.data.local.entity.PlaceTagCrossRef
import io.github.cyberseclab.geovault.data.local.entity.TagEntity
import io.github.cyberseclab.geovault.data.local.entity.VisitEntity
import io.github.cyberseclab.geovault.domain.model.parsePhotoPaths
import io.github.cyberseclab.geovault.domain.model.serializePhotoPaths
import io.github.cyberseclab.geovault.security.BackupCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

data class BackupManifest(
    val backupFormatVersion: Int = CURRENT_BACKUP_FORMAT_VERSION,
    val appVersion: String = BuildConfig.VERSION_NAME,
    val schemaVersion: Int = 8,
    val createdAt: Long = System.currentTimeMillis(),
    val encrypted: Boolean = false,
    val includePhotos: Boolean = true,
    val placeCount: Int = 0,
    val visitCount: Int = 0,
    val categoryCount: Int = 0,
    val tagCount: Int = 0,
    val photoCount: Int = 0,
) {
    companion object {
        const val CURRENT_BACKUP_FORMAT_VERSION = 1
    }
}

data class BackupRestoreResult(
    val placesRestored: Int,
    val visitsRestored: Int,
    val categoriesRestored: Int,
    val tagsRestored: Int,
    val photosRestored: Int,
)

/**
 * Full-database & photo archive packager/restorer for GeoVault.
 *
 * Archive structure (ZIP, optionally wrapped in AES-256-GCM):
 * - `manifest.json`: backup version, counts, timestamp
 * - `data.json`: complete Room snapshot (places, visits, categories, tags, placeTags)
 * - `photos/place_<id>.jpg`: attached place photos
 * - `photos/visit_<id>_<idx>.jpg`: attached visit photos
 */
object BackupArchiveCodec {

    const val MANIFEST_ENTRY = "manifest.json"
    const val DATA_ENTRY = "data.json"
    const val PHOTOS_PREFIX = "photos/"

    fun buildZipArchive(
        manifest: BackupManifest,
        dataJson: String,
        photos: Map<String, ByteArray>,
    ): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            writeEntry(zos, MANIFEST_ENTRY, serializeManifest(manifest).toByteArray(Charsets.UTF_8))
            writeEntry(zos, DATA_ENTRY, dataJson.toByteArray(Charsets.UTF_8))
            for ((entryName, bytes) in photos) {
                validateSafeEntryName(entryName)
                writeEntry(zos, entryName, bytes)
            }
        }
        return baos.toByteArray()
    }

    data class ExtractedArchive(
        val manifest: BackupManifest,
        val dataJson: String,
        val photos: Map<String, ByteArray>,
    )

    fun extractZipArchive(zipBytes: ByteArray): ExtractedArchive {
        var manifestJson: String? = null
        var dataJson: String? = null
        val photos = mutableMapOf<String, ByteArray>()

        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val name = entry.name
                    validateSafeEntryName(name)
                    val bytes = zis.readBytes()
                    when {
                        name == MANIFEST_ENTRY -> manifestJson = bytes.toString(Charsets.UTF_8)
                        name == DATA_ENTRY -> dataJson = bytes.toString(Charsets.UTF_8)
                        name.startsWith(PHOTOS_PREFIX) -> photos[name] = bytes
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val manifest = manifestJson?.let { deserializeManifest(it) }
            ?: throw IllegalArgumentException("Backup archive is missing manifest.json")
        val data = dataJson
            ?: throw IllegalArgumentException("Backup archive is missing data.json")

        return ExtractedArchive(manifest, data, photos)
    }

    internal fun validateSafeEntryName(name: String) {
        if (name.isBlank() || name.startsWith("/") || name.startsWith("\\") || name.contains("..")) {
            throw SecurityException("Unsafe ZIP entry path rejected: $name")
        }
    }

    private fun writeEntry(zos: ZipOutputStream, name: String, bytes: ByteArray) {
        zos.putNextEntry(ZipEntry(name))
        zos.write(bytes)
        zos.closeEntry()
    }

    fun serializeManifest(manifest: BackupManifest): String {
        val obj = JSONObject()
        obj.put("backupFormatVersion", manifest.backupFormatVersion)
        obj.put("appVersion", manifest.appVersion)
        obj.put("schemaVersion", manifest.schemaVersion)
        obj.put("createdAt", manifest.createdAt)
        obj.put("encrypted", manifest.encrypted)
        obj.put("includePhotos", manifest.includePhotos)
        obj.put("placeCount", manifest.placeCount)
        obj.put("visitCount", manifest.visitCount)
        obj.put("categoryCount", manifest.categoryCount)
        obj.put("tagCount", manifest.tagCount)
        obj.put("photoCount", manifest.photoCount)
        return obj.toString(2)
    }

    fun deserializeManifest(json: String): BackupManifest {
        val obj = JSONObject(json)
        return BackupManifest(
            backupFormatVersion = obj.optInt("backupFormatVersion", 1),
            appVersion = obj.optString("appVersion", ""),
            schemaVersion = obj.optInt("schemaVersion", 7),
            createdAt = obj.optLong("createdAt", 0L),
            encrypted = obj.optBoolean("encrypted", false),
            includePhotos = obj.optBoolean("includePhotos", true),
            placeCount = obj.optInt("placeCount", 0),
            visitCount = obj.optInt("visitCount", 0),
            categoryCount = obj.optInt("categoryCount", 0),
            tagCount = obj.optInt("tagCount", 0),
            photoCount = obj.optInt("photoCount", 0),
        )
    }
}

@Singleton
class BackupManager @Inject constructor(
    private val placeDao: PlaceDao,
    private val visitDao: VisitDao,
    private val categoryDao: CategoryDao,
    private val tagDao: TagDao,
    private val folderDao: FolderDao,
    private val photoStorage: PhotoStorage,
) {
    /**
     * Creates a complete local backup (including place & visit photos when [includePhotos] is true),
     * optionally encrypted with AES-256-GCM if [password] is provided.
     */
    suspend fun createBackup(
        output: OutputStream,
        includePhotos: Boolean = true,
        password: CharArray? = null,
    ): BackupManifest = withContext(Dispatchers.IO) {
        val places = placeDao.getAllIncludingDeleted().filter { !it.deleted }
        val visits = visitDao.getAllIncludingDeleted().filter { !it.deleted }
        val categories = categoryDao.getAll()
        val tags = tagDao.getAllTags()
        val folders = folderDao.getAll()

        val photosMap = mutableMapOf<String, ByteArray>()
        val placePhotoEntryById = mutableMapOf<String, String>()
        val visitPhotoEntriesById = mutableMapOf<String, List<String>>()

        if (includePhotos) {
            for (place in places) {
                if (place.photoPath.isNotBlank()) {
                    val bytes = photoStorage.readPhotoBytes(place.photoPath)
                    if (bytes != null) {
                        val entry = "${BackupArchiveCodec.PHOTOS_PREFIX}place_${place.id}.jpg"
                        photosMap[entry] = bytes
                        placePhotoEntryById[place.id] = entry
                    }
                }
            }
            for (visit in visits) {
                val paths = parsePhotoPaths(visit.photoPaths)
                val entries = mutableListOf<String>()
                paths.forEachIndexed { idx, path ->
                    val bytes = photoStorage.readPhotoBytes(path)
                    if (bytes != null) {
                        val entry = "${BackupArchiveCodec.PHOTOS_PREFIX}visit_${visit.id}_$idx.jpg"
                        photosMap[entry] = bytes
                        entries.add(entry)
                    }
                }
                if (entries.isNotEmpty()) {
                    visitPhotoEntriesById[visit.id] = entries
                }
            }
        }

        // Build full data.json including place tags
        val tagsByPlaceId = mutableMapOf<String, List<String>>()
        for (place in places) {
            val t = tagDao.getTagNamesForPlace(place.id)
            if (t.isNotEmpty()) tagsByPlaceId[place.id] = t
        }

        val dataJson = serializeFullSnapshot(
            places = places,
            visits = visits,
            categories = categories,
            tags = tags,
            folders = folders,
            tagsByPlaceId = tagsByPlaceId,
            placePhotoEntryById = placePhotoEntryById,
            visitPhotoEntriesById = visitPhotoEntriesById,
        )

        val manifest = BackupManifest(
            encrypted = password != null && password.isNotEmpty(),
            includePhotos = includePhotos,
            placeCount = places.size,
            visitCount = visits.size,
            categoryCount = categories.size,
            tagCount = tags.size,
            photoCount = photosMap.size,
        )

        val zipBytes = BackupArchiveCodec.buildZipArchive(manifest, dataJson, photosMap)
        val finalBytes = if (password != null && password.isNotEmpty()) {
            BackupCrypto.encrypt(zipBytes, password)
        } else {
            zipBytes
        }

        output.write(finalBytes)
        output.flush()
        manifest
    }

    /** Reads raw bytes from [input] and checks whether the backup is encrypted. */
    suspend fun readBackupBytes(input: InputStream): ByteArray = withContext(Dispatchers.IO) {
        input.readBytes()
    }

    fun isEncrypted(rawBytes: ByteArray): Boolean = BackupCrypto.isEncryptedArchive(rawBytes)

    /** Decrypts (if needed) and parses the backup manifest without modifying the database. */
    suspend fun inspectBackup(rawBytes: ByteArray, password: CharArray? = null): BackupManifest =
        withContext(Dispatchers.IO) {
            val zipBytes = if (BackupCrypto.isEncryptedArchive(rawBytes)) {
                val pwd = password ?: throw IllegalArgumentException("Password required")
                BackupCrypto.decrypt(rawBytes, pwd)
            } else {
                rawBytes
            }
            BackupArchiveCodec.extractZipArchive(zipBytes).manifest
        }

    /**
     * Restores all categories, tags, places, visits, and photo files from the backup archive
     * into the local Room database and app photo directory.
     */
    suspend fun restoreBackup(
        rawBytes: ByteArray,
        password: CharArray? = null,
    ): BackupRestoreResult = withContext(Dispatchers.IO) {
        val zipBytes = if (BackupCrypto.isEncryptedArchive(rawBytes)) {
            val pwd = password ?: throw IllegalArgumentException("Password required")
            BackupCrypto.decrypt(rawBytes, pwd)
        } else {
            rawBytes
        }

        val extracted = BackupArchiveCodec.extractZipArchive(zipBytes)
        val root = JSONObject(extracted.dataJson)

        // 1. Restore categories
        var categoriesRestored = 0
        val catArray = root.optJSONArray("categories") ?: JSONArray()
        for (i in 0 until catArray.length()) {
            val obj = catArray.getJSONObject(i)
            val entity = CategoryEntity(
                id = obj.getString("id"),
                storageKey = obj.getString("storageKey"),
                name = obj.getString("name"),
                iconName = obj.optString("iconName", "place"),
                isBuiltIn = obj.optBoolean("isBuiltIn", false),
                sortOrder = obj.optInt("sortOrder", 100),
                createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
            )
            categoryDao.insertIgnore(entity)
            categoriesRestored++
        }

        // 1b. Restore folders
        val folderArray = root.optJSONArray("folders") ?: JSONArray()
        for (i in 0 until folderArray.length()) {
            val obj = folderArray.getJSONObject(i)
            folderDao.insertIgnore(
                FolderEntity(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    description = obj.optString("description", ""),
                    sortOrder = obj.optInt("sortOrder", 0),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                )
            )
        }

        // 2. Restore tags
        var tagsRestored = 0
        val tagArray = root.optJSONArray("tags") ?: JSONArray()
        for (i in 0 until tagArray.length()) {
            val obj = tagArray.getJSONObject(i)
            val name = obj.getString("name")
            if (tagDao.findByNameIgnoreCase(name) == null) {
                tagDao.insertTag(
                    TagEntity(
                        id = obj.getString("id"),
                        name = name,
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    )
                )
                tagsRestored++
            }
        }

        // 3. Restore places & their photos
        var photosRestored = 0
        val placesArray = root.optJSONArray("places") ?: JSONArray()
        val placesToUpsert = mutableListOf<PlaceEntity>()
        val placeTagNamesToLink = mutableMapOf<String, List<String>>()

        for (i in 0 until placesArray.length()) {
            val obj = placesArray.getJSONObject(i)
            val id = obj.getString("id")

            var localPhotoPath = ""
            val photoEntry = obj.optString("photoEntry", "")
            if (photoEntry.isNotEmpty()) {
                val photoBytes = extracted.photos[photoEntry]
                if (photoBytes != null) {
                    val savedPath = photoStorage.savePhotoBytes(photoBytes, id)
                    if (savedPath != null) {
                        localPhotoPath = savedPath
                        photosRestored++
                    }
                }
            }

            placesToUpsert.add(
                PlaceEntity(
                    id = id,
                    name = obj.getString("name"),
                    category = obj.optString("category", "attraction"),
                    latitude = obj.getDouble("latitude"),
                    longitude = obj.getDouble("longitude"),
                    altitude = obj.optNullableDouble("altitude"),
                    accuracyMeters = obj.optNullableDouble("accuracyMeters")?.toFloat(),
                    coordinateSystem = obj.optString("coordinateSystem", "WGS-84"),
                    originalLatitude = obj.optNullableDouble("originalLatitude"),
                    originalLongitude = obj.optNullableDouble("originalLongitude"),
                    address = obj.optString("address", ""),
                    city = obj.optString("city", ""),
                    country = obj.optString("country", ""),
                    note = obj.optString("note", ""),
                    visited = obj.optBoolean("visited", false),
                    photoPath = localPhotoPath,
                    source = obj.optString("source", "manual"),
                    privacyLevel = obj.optString("privacyLevel", "normal"),
                    capturedAt = obj.optNullableLong("capturedAt"),
                    folderId = if (obj.has("folderId") && !obj.isNull("folderId")) obj.optString("folderId").takeIf { it.isNotBlank() } else null,
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    deleted = false,
                )
            )

            val tagsArr = obj.optJSONArray("tags")
            if (tagsArr != null && tagsArr.length() > 0) {
                placeTagNamesToLink[id] = List(tagsArr.length()) { tagsArr.getString(it) }
            }
        }

        if (placesToUpsert.isNotEmpty()) {
            placeDao.upsertAll(placesToUpsert)
        }

        // Link place tags
        for ((placeId, names) in placeTagNamesToLink) {
            tagDao.clearTagsForPlace(placeId)
            for (name in names) {
                val tag = tagDao.findByNameIgnoreCase(name) ?: run {
                    val created = TagEntity(name = name)
                    tagDao.insertTag(created)
                    tagDao.findByNameIgnoreCase(name) ?: created
                }
                tagDao.insertPlaceTag(PlaceTagCrossRef(placeId = placeId, tagId = tag.id))
            }
        }

        // 4. Restore visits & their photos
        val visitsArray = root.optJSONArray("visits") ?: JSONArray()
        val visitsToUpsert = mutableListOf<VisitEntity>()
        for (i in 0 until visitsArray.length()) {
            val obj = visitsArray.getJSONObject(i)
            val visitId = obj.getString("id")
            val photoEntriesArr = obj.optJSONArray("photoEntries") ?: JSONArray()
            val restoredPaths = mutableListOf<String>()
            for (j in 0 until photoEntriesArr.length()) {
                val entryName = photoEntriesArr.getString(j)
                val bytes = extracted.photos[entryName]
                if (bytes != null) {
                    val savedPath = photoStorage.savePhotoBytes(bytes, "visit-$visitId-$j")
                    if (savedPath != null) {
                        restoredPaths.add(savedPath)
                        photosRestored++
                    }
                }
            }
            visitsToUpsert.add(
                VisitEntity(
                    id = visitId,
                    placeId = obj.getString("placeId"),
                    visitedAt = obj.optLong("visitedAt", System.currentTimeMillis()),
                    note = obj.optString("note", ""),
                    photoPaths = serializePhotoPaths(restoredPaths),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    deleted = false,
                )
            )
        }

        if (visitsToUpsert.isNotEmpty()) {
            visitDao.upsertAll(visitsToUpsert)
        }

        BackupRestoreResult(
            placesRestored = placesToUpsert.size,
            visitsRestored = visitsToUpsert.size,
            categoriesRestored = categoriesRestored,
            tagsRestored = tagsRestored,
            photosRestored = photosRestored,
        )
    }

    private fun serializeFullSnapshot(
        places: List<PlaceEntity>,
        visits: List<VisitEntity>,
        categories: List<CategoryEntity>,
        tags: List<TagEntity>,
        folders: List<FolderEntity>,
        tagsByPlaceId: Map<String, List<String>>,
        placePhotoEntryById: Map<String, String>,
        visitPhotoEntriesById: Map<String, List<String>>,
    ): String {
        val root = JSONObject()
        root.put("schemaVersion", 8)

        val foldersArr = JSONArray()
        folders.forEach { f ->
            foldersArr.put(
                JSONObject()
                    .put("id", f.id)
                    .put("name", f.name)
                    .put("description", f.description)
                    .put("sortOrder", f.sortOrder)
                    .put("createdAt", f.createdAt)
                    .put("updatedAt", f.updatedAt)
            )
        }
        root.put("folders", foldersArr)

        val catsArr = JSONArray()
        categories.forEach { c ->
            catsArr.put(
                JSONObject()
                    .put("id", c.id)
                    .put("storageKey", c.storageKey)
                    .put("name", c.name)
                    .put("iconName", c.iconName)
                    .put("isBuiltIn", c.isBuiltIn)
                    .put("sortOrder", c.sortOrder)
                    .put("createdAt", c.createdAt)
            )
        }
        root.put("categories", catsArr)

        val tagsArr = JSONArray()
        tags.forEach { t ->
            tagsArr.put(
                JSONObject()
                    .put("id", t.id)
                    .put("name", t.name)
                    .put("createdAt", t.createdAt)
            )
        }
        root.put("tags", tagsArr)

        val placesArr = JSONArray()
        places.forEach { p ->
            val obj = JSONObject()
                .put("id", p.id)
                .put("name", p.name)
                .put("category", p.category)
                .put("latitude", p.latitude)
                .put("longitude", p.longitude)
                .put("altitude", p.altitude ?: JSONObject.NULL)
                .put("accuracyMeters", p.accuracyMeters?.toDouble() ?: JSONObject.NULL)
                .put("coordinateSystem", p.coordinateSystem)
                .put("originalLatitude", p.originalLatitude ?: JSONObject.NULL)
                .put("originalLongitude", p.originalLongitude ?: JSONObject.NULL)
                .put("address", p.address)
                .put("city", p.city)
                .put("country", p.country)
                .put("note", p.note)
                .put("visited", p.visited)
                .put("photoEntry", placePhotoEntryById[p.id].orEmpty())
                .put("source", p.source)
                .put("privacyLevel", p.privacyLevel)
                .put("capturedAt", p.capturedAt ?: JSONObject.NULL)
                .put("folderId", p.folderId ?: JSONObject.NULL)
                .put("createdAt", p.createdAt)
                .put("updatedAt", p.updatedAt)

            val pTags = JSONArray()
            tagsByPlaceId[p.id].orEmpty().forEach { pTags.put(it) }
            obj.put("tags", pTags)
            placesArr.put(obj)
        }
        root.put("places", placesArr)

        val visitsArr = JSONArray()
        visits.forEach { v ->
            val vPhotos = JSONArray()
            visitPhotoEntriesById[v.id].orEmpty().forEach { vPhotos.put(it) }
            visitsArr.put(
                JSONObject()
                    .put("id", v.id)
                    .put("placeId", v.placeId)
                    .put("visitedAt", v.visitedAt)
                    .put("note", v.note)
                    .put("photoEntries", vPhotos)
                    .put("createdAt", v.createdAt)
                    .put("updatedAt", v.updatedAt)
            )
        }
        root.put("visits", visitsArr)

        return root.toString(2)
    }

    private fun JSONObject.optNullableDouble(key: String): Double? =
        if (has(key) && !isNull(key)) optDouble(key).takeUnless { it.isNaN() } else null

    private fun JSONObject.optNullableLong(key: String): Long? =
        if (has(key) && !isNull(key)) optLong(key) else null
}
