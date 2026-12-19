package io.github.cyberseclab.geovault.data.repository

import io.github.cyberseclab.geovault.data.local.PhotoStorage
import io.github.cyberseclab.geovault.data.local.dao.CategoryDao
import io.github.cyberseclab.geovault.data.local.dao.FolderDao
import io.github.cyberseclab.geovault.data.local.dao.PlaceDao
import io.github.cyberseclab.geovault.data.local.dao.TagDao
import io.github.cyberseclab.geovault.data.local.dao.VisitDao
import io.github.cyberseclab.geovault.data.local.entity.CategoryEntity
import io.github.cyberseclab.geovault.data.local.entity.FolderEntity
import io.github.cyberseclab.geovault.data.local.entity.PlaceTagCrossRef
import io.github.cyberseclab.geovault.data.local.entity.TagEntity
import io.github.cyberseclab.geovault.domain.model.Category
import io.github.cyberseclab.geovault.domain.model.Folder
import io.github.cyberseclab.geovault.domain.model.Place
import io.github.cyberseclab.geovault.domain.model.Tag
import io.github.cyberseclab.geovault.domain.model.Visit
import io.github.cyberseclab.geovault.domain.model.deriveCountryFromAddress
import io.github.cyberseclab.geovault.domain.model.parsePhotoPaths
import io.github.cyberseclab.geovault.domain.model.toDomain
import io.github.cyberseclab.geovault.domain.model.toEntity
import io.github.cyberseclab.geovault.ui.theme.PlaceCategory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlacesRepository @Inject constructor(
    private val placeDao: PlaceDao,
    private val visitDao: VisitDao,
    private val categoryDao: CategoryDao,
    private val tagDao: TagDao,
    private val folderDao: FolderDao,
    private val photoStorage: PhotoStorage,
) {
    val places: Flow<List<Place>> = combine(
        placeDao.observeAll(),
        tagDao.observeAllPlaceTags(),
    ) { entities, tagRows ->
        val tagsByPlace = tagRows.groupBy({ it.placeId }, { it.tagName })
        entities.map { entity -> entity.toDomain(tags = tagsByPlace[entity.id].orEmpty()) }
    }

    val categories: Flow<List<Category>> = categoryDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val tags: Flow<List<Tag>> = tagDao.observeAllTags().map { list ->
        list.map { it.toDomain() }
    }

    val folders: Flow<List<Folder>> = folderDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    // ── Folder management ────────────────────────────────────────────────────

    suspend fun createFolder(name: String, description: String = ""): Folder? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        val minOrder = folderDao.getMinSortOrder() ?: 0
        val now = System.currentTimeMillis()
        val entity = FolderEntity(
            name = trimmed,
            description = description.trim(),
            sortOrder = minOrder - 1,
            createdAt = now,
            updatedAt = now,
        )
        folderDao.insertIgnore(entity)
        return entity.toDomain()
    }

    suspend fun renameFolder(folderId: String, newName: String, newDescription: String? = null) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        val existing = folderDao.getById(folderId) ?: return
        folderDao.update(
            existing.copy(
                name = trimmed,
                description = newDescription?.trim() ?: existing.description,
                updatedAt = System.currentTimeMillis(),
            )
        )
    }

    /** Safely deletes a folder without deleting its places (moves them to Unfiled). */
    suspend fun deleteFolder(folderId: String) {
        placeDao.clearFolderReference(folderId, System.currentTimeMillis())
        folderDao.deleteById(folderId)
    }

    suspend fun moveFolderUp(folderId: String) {
        val list = folderDao.getAll().toMutableList()
        val idx = list.indexOfFirst { it.id == folderId }
        if (idx <= 0) return
        val item = list.removeAt(idx)
        list.add(idx - 1, item)
        persistFolderOrder(list)
    }

    suspend fun moveFolderDown(folderId: String) {
        val list = folderDao.getAll().toMutableList()
        val idx = list.indexOfFirst { it.id == folderId }
        if (idx < 0 || idx >= list.lastIndex) return
        val item = list.removeAt(idx)
        list.add(idx + 1, item)
        persistFolderOrder(list)
    }

    suspend fun movePlacesToFolder(placeIds: Collection<String>, folderId: String?) {
        if (placeIds.isEmpty()) return
        placeDao.setFolderForPlaces(placeIds.toList(), folderId, System.currentTimeMillis())
    }

    private suspend fun persistFolderOrder(ordered: List<FolderEntity>) {
        val updated = ordered.mapIndexed { index, entity -> entity.copy(sortOrder = index) }
        folderDao.updateAll(updated)
    }

    // ── Built-in categories seeding ──────────────────────────────────────────

    suspend fun ensureBuiltInCategories() {
        val existing = categoryDao.getAll()
        if (existing.any { it.isBuiltIn }) return
        val defaults = PlaceCategory.entries.mapIndexed { index, cat ->
            CategoryEntity(
                id = "builtin_${cat.storageKey}",
                storageKey = cat.storageKey,
                name = cat.storageKey.replaceFirstChar { it.uppercaseChar() },
                iconName = cat.storageKey,
                isBuiltIn = true,
                sortOrder = index,
            )
        }
        categoryDao.insertAllIgnore(defaults)
    }

    suspend fun addCustomCategory(name: String): Category? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        ensureBuiltInCategories()
        val minOrder = categoryDao.getMinSortOrder() ?: 0
        val slug = "custom_" + trimmed.lowercase().replace(Regex("[^a-z0-9\\u4e00-\\u9fa5]+"), "_") +
            "_" + UUID.randomUUID().toString().take(6)
        val entity = CategoryEntity(
            storageKey = slug,
            name = trimmed,
            iconName = "place",
            isBuiltIn = false,
            sortOrder = minOrder - 1,
        )
        categoryDao.insertIgnore(entity)
        return entity.toDomain()
    }

    suspend fun deleteCustomCategory(categoryId: String) {
        categoryDao.deleteCustom(categoryId)
    }

    suspend fun moveCategoryUp(categoryId: String) {
        val list = categoryDao.getAll().toMutableList()
        val idx = list.indexOfFirst { it.id == categoryId }
        if (idx <= 0) return
        val item = list.removeAt(idx)
        list.add(idx - 1, item)
        persistCategoryOrder(list)
    }

    suspend fun moveCategoryDown(categoryId: String) {
        val list = categoryDao.getAll().toMutableList()
        val idx = list.indexOfFirst { it.id == categoryId }
        if (idx < 0 || idx >= list.lastIndex) return
        val item = list.removeAt(idx)
        list.add(idx + 1, item)
        persistCategoryOrder(list)
    }

    suspend fun moveCategoryToTop(categoryId: String) {
        val list = categoryDao.getAll().toMutableList()
        val idx = list.indexOfFirst { it.id == categoryId }
        if (idx <= 0) return
        val item = list.removeAt(idx)
        list.add(0, item)
        persistCategoryOrder(list)
    }

    private suspend fun persistCategoryOrder(ordered: List<CategoryEntity>) {
        val updated = ordered.mapIndexed { index, entity -> entity.copy(sortOrder = index) }
        categoryDao.updateAll(updated)
    }

    // ── Tag management ───────────────────────────────────────────────────────

    suspend fun createTag(name: String): Tag? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        val existing = tagDao.findByNameIgnoreCase(trimmed)
        if (existing != null) return existing.toDomain()
        val entity = TagEntity(name = trimmed)
        tagDao.insertTag(entity)
        return tagDao.findByNameIgnoreCase(trimmed)?.toDomain() ?: entity.toDomain()
    }

    suspend fun deleteTag(tagId: String) {
        tagDao.deleteTag(tagId)
    }

    suspend fun setTagsForPlace(placeId: String, tagNames: List<String>) {
        tagDao.clearTagsForPlace(placeId)
        val normalized = tagNames.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
        for (name in normalized) {
            val tag = tagDao.findByNameIgnoreCase(name) ?: run {
                val created = TagEntity(name = name)
                tagDao.insertTag(created)
                tagDao.findByNameIgnoreCase(name) ?: created
            }
            tagDao.insertPlaceTag(PlaceTagCrossRef(placeId = placeId, tagId = tag.id))
        }
    }

    suspend fun addTagToPlaces(placeIds: Collection<String>, tagName: String) {
        val trimmed = tagName.trim()
        if (trimmed.isEmpty() || placeIds.isEmpty()) return
        val tag = tagDao.findByNameIgnoreCase(trimmed) ?: run {
            val created = TagEntity(name = trimmed)
            tagDao.insertTag(created)
            tagDao.findByNameIgnoreCase(trimmed) ?: created
        }
        for (placeId in placeIds) {
            tagDao.insertPlaceTag(PlaceTagCrossRef(placeId = placeId, tagId = tag.id))
        }
    }

    // ── Visit history ─────────────────────────────────────────────────────────

    fun visitsForPlace(placeId: String): Flow<List<Visit>> =
        visitDao.observeByPlace(placeId).map { entities -> entities.map { it.toDomain() } }

    suspend fun saveVisit(visit: Visit) {
        visitDao.upsert(visit.toEntity())
        placeDao.setVisited(visit.placeId, true, System.currentTimeMillis())
    }

    suspend fun deleteVisit(visitId: String) {
        val entity = visitDao.getById(visitId) ?: return
        parsePhotoPaths(entity.photoPaths).forEach { path ->
            photoStorage.deletePhoto(path)
        }
        visitDao.markDeleted(visitId, System.currentTimeMillis())
    }

    suspend fun getLatestVisit(placeId: String): Visit? =
        visitDao.getLatestByPlace(placeId)?.toDomain()

    // ── Place CRUD ────────────────────────────────────────────────────────────

    suspend fun savePlace(place: Place) {
        placeDao.upsert(place.toEntity())
        setTagsForPlace(place.id, place.tags)
    }

    suspend fun updatePlace(place: Place) {
        placeDao.update(place.copy(updatedAt = System.currentTimeMillis()).toEntity())
        setTagsForPlace(place.id, place.tags)
    }

    suspend fun setVisited(id: String, visited: Boolean) {
        placeDao.setVisited(id, visited, System.currentTimeMillis())
    }

    suspend fun backfillCountries() {
        val toUpdate = placeDao.getPlacesWithEmptyCountry()
        for (entity in toUpdate) {
            val country = deriveCountryFromAddress(entity.address)
            if (country.isNotEmpty()) {
                placeDao.setCountry(entity.id, country)
            }
        }
    }

    suspend fun deletePlace(id: String) {
        val entity = placeDao.getById(id)
        if (entity != null && entity.photoPath.isNotEmpty()) {
            photoStorage.deletePhoto(entity.photoPath)
        }
        placeDao.markDeleted(id, System.currentTimeMillis())
    }

    suspend fun deletePlaces(ids: Collection<String>) {
        for (id in ids) {
            deletePlace(id)
        }
    }

    suspend fun importPlaces(places: List<Place>): Int {
        if (places.isEmpty()) return 0
        placeDao.upsertAll(places.map { it.toEntity() })
        for (place in places) {
            if (place.tags.isNotEmpty()) {
                setTagsForPlace(place.id, place.tags)
            }
        }
        return places.size
    }
}
