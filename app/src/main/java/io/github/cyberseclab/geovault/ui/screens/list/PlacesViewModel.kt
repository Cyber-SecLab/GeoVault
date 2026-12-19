package io.github.cyberseclab.geovault.ui.screens.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.cyberseclab.geovault.data.location.CapturedLocation
import io.github.cyberseclab.geovault.data.location.LocationCaptureResult
import io.github.cyberseclab.geovault.data.location.OfflineLocationProvider
import io.github.cyberseclab.geovault.data.repository.PlacesRepository
import io.github.cyberseclab.geovault.domain.model.Category
import io.github.cyberseclab.geovault.domain.model.CoordinateSystem
import io.github.cyberseclab.geovault.domain.model.Folder
import io.github.cyberseclab.geovault.domain.model.Place
import io.github.cyberseclab.geovault.domain.model.PlaceSource
import io.github.cyberseclab.geovault.domain.model.Tag
import io.github.cyberseclab.geovault.domain.model.newPlace
import io.github.cyberseclab.geovault.ui.theme.DisplayPreferencesRepository
import io.github.cyberseclab.geovault.ui.theme.PlaceCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

const val UNFILED_FOLDER_ID = "__unfiled__"

enum class HomeViewMode { FOLDERS, ALL_PLACES }

/** A country section in the grouped list, with active and visited places. */
data class CountrySection(
    val country: String,
    val activePlaces: List<Place>,
    val visitedPlaces: List<Place>,
)

data class FolderSummary(
    val folder: Folder,
    val placeCount: Int,
)

sealed class GpsCaptureState {
    object Idle : GpsCaptureState()
    object Capturing : GpsCaptureState()
    data class Saved(val placeName: String, val location: CapturedLocation) : GpsCaptureState()
    object PermissionRequired : GpsCaptureState()
    object ProvidersDisabled : GpsCaptureState()
    object Timeout : GpsCaptureState()
    data class Error(val message: String) : GpsCaptureState()
}

data class PlacesUiState(
    val viewMode: HomeViewMode = HomeViewMode.FOLDERS,
    /** null = folder root list; UNFILED_FOLDER_ID = unfiled places; otherwise a Folder.id */
    val openedFolderId: String? = null,
    val searchQuery: String = "",
    val selectedCategoryKeys: Set<String> = emptySet(),
    val selectedTags: Set<String> = emptySet(),
    val showVisited: Boolean = true,
    val selectedPlaceIds: Set<String> = emptySet(),
    val gpsState: GpsCaptureState = GpsCaptureState.Idle,
) {
    val isSelectionMode: Boolean get() = selectedPlaceIds.isNotEmpty()
    val activeFolderIdForCreation: String?
        get() = openedFolderId?.takeUnless { it == UNFILED_FOLDER_ID }
}

@HiltViewModel
class PlacesViewModel @Inject constructor(
    private val placesRepository: PlacesRepository,
    private val displayPrefs: DisplayPreferencesRepository,
    private val locationProvider: OfflineLocationProvider,
) : ViewModel() {

    private val allPlaces: StateFlow<List<Place>> = placesRepository.places
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allCategories: StateFlow<List<Category>> = placesRepository.categories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTags: StateFlow<List<Tag>> = placesRepository.tags
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allFolders: StateFlow<List<Folder>> = placesRepository.folders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _uiState = MutableStateFlow(PlacesUiState())
    val uiState: StateFlow<PlacesUiState> = _uiState.asStateFlow()

    val totalCount: StateFlow<Int> = allPlaces
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val folderSummaries: StateFlow<List<FolderSummary>> = combine(allFolders, allPlaces) { folders, places ->
        val counts = places.groupingBy { it.folderId }.eachCount()
        folders.map { folder -> FolderSummary(folder = folder, placeCount = counts[folder.id] ?: 0) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unfiledCount: StateFlow<Int> = combine(allFolders, allPlaces) { folders, places ->
        val validFolderIds = folders.map { it.id }.toSet()
        places.count { it.folderId == null || it.folderId !in validFolderIds }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    /** Current theme mode string ("system", "light", "dark") — for the top-bar toggle. */
    val themeMode: StateFlow<String> = displayPrefs.preferences
        .map { it.themeMode }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "system")

    /** Places grouped by country (sorted), filtered by current folder (when in folder view) & search/filters. */
    val countrySections: StateFlow<List<CountrySection>> = combine(
        allPlaces,
        allFolders,
        _uiState,
    ) { places, folders, state ->
        val validFolderIds = folders.map { it.id }.toSet()
        val scoped = if (state.viewMode == HomeViewMode.FOLDERS && state.openedFolderId != null) {
            if (state.openedFolderId == UNFILED_FOLDER_ID) {
                places.filter { it.folderId == null || it.folderId !in validFolderIds }
            } else {
                places.filter { it.folderId == state.openedFolderId }
            }
        } else {
            places
        }
        val filtered = applyFilters(scoped, state)
        groupByCountry(filtered)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            placesRepository.ensureBuiltInCategories()
            placesRepository.backfillCountries()
        }
    }

    // ── View Mode & Folder Navigation ────────────────────────────────────────

    fun setViewMode(mode: HomeViewMode) {
        _uiState.update {
            it.copy(
                viewMode = mode,
                openedFolderId = if (mode == HomeViewMode.ALL_PLACES) null else it.openedFolderId,
                selectedPlaceIds = emptySet(),
            )
        }
    }

    fun openFolder(folderId: String) {
        _uiState.update {
            it.copy(
                viewMode = HomeViewMode.FOLDERS,
                openedFolderId = folderId,
                selectedPlaceIds = emptySet(),
            )
        }
    }

    fun closeOpenedFolder() {
        _uiState.update { it.copy(openedFolderId = null, selectedPlaceIds = emptySet()) }
    }

    fun createFolder(name: String, description: String = "") {
        viewModelScope.launch {
            placesRepository.createFolder(name, description)
        }
    }

    fun renameFolder(folderId: String, newName: String, newDescription: String = "") {
        viewModelScope.launch {
            placesRepository.renameFolder(folderId, newName, newDescription)
        }
    }

    fun deleteFolder(folderId: String) {
        viewModelScope.launch {
            placesRepository.deleteFolder(folderId)
            if (_uiState.value.openedFolderId == folderId) {
                _uiState.update { it.copy(openedFolderId = null) }
            }
        }
    }

    fun moveFolderUp(folderId: String) {
        viewModelScope.launch { placesRepository.moveFolderUp(folderId) }
    }

    fun moveFolderDown(folderId: String) {
        viewModelScope.launch { placesRepository.moveFolderDown(folderId) }
    }

    // ── Offline GPS Capture ──────────────────────────────────────────────────

    fun hasLocationPermission(): Boolean = locationProvider.hasLocationPermission()

    /** Captures a fresh offline GPS fix and immediately saves it (into the opened folder if any). */
    fun captureAndSaveCurrentLocation(defaultNamePrefix: String) {
        if (_uiState.value.gpsState is GpsCaptureState.Capturing) return
        val targetFolderId = _uiState.value.activeFolderIdForCreation
        viewModelScope.launch {
            _uiState.update { it.copy(gpsState = GpsCaptureState.Capturing) }
            when (val result = locationProvider.captureCurrentLocation()) {
                is LocationCaptureResult.Success -> {
                    val loc = result.location
                    val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                        .format(Date(loc.capturedAt))
                    val name = "$defaultNamePrefix $timestamp"
                    val place = newPlace(
                        name = name,
                        category = PlaceCategory.ATTRACTION,
                        latitude = loc.latitude,
                        longitude = loc.longitude,
                        altitude = loc.altitude,
                        accuracyMeters = loc.accuracyMeters,
                        coordinateSystem = CoordinateSystem.WGS84,
                        source = PlaceSource.GPS,
                        capturedAt = loc.capturedAt,
                        folderId = targetFolderId,
                    )
                    placesRepository.savePlace(place)
                    _uiState.update { it.copy(gpsState = GpsCaptureState.Saved(name, loc)) }
                }
                is LocationCaptureResult.PermissionDenied -> {
                    _uiState.update { it.copy(gpsState = GpsCaptureState.PermissionRequired) }
                }
                is LocationCaptureResult.ProvidersDisabled -> {
                    _uiState.update { it.copy(gpsState = GpsCaptureState.ProvidersDisabled) }
                }
                is LocationCaptureResult.Timeout -> {
                    _uiState.update { it.copy(gpsState = GpsCaptureState.Timeout) }
                }
                is LocationCaptureResult.Error -> {
                    _uiState.update { it.copy(gpsState = GpsCaptureState.Error(result.message)) }
                }
            }
        }
    }

    fun dismissGpsStatus() {
        _uiState.update { it.copy(gpsState = GpsCaptureState.Idle) }
    }

    /** Cycles: system -> light -> dark -> system. */
    fun toggleTheme() {
        val next = when (themeMode.value) {
            "light" -> "dark"
            "dark" -> "system"
            else -> "light"
        }
        viewModelScope.launch { displayPrefs.setThemeMode(next) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun toggleCategory(categoryKey: String) {
        _uiState.update {
            val current = it.selectedCategoryKeys
            val updated = if (categoryKey in current) current - categoryKey else current + categoryKey
            it.copy(selectedCategoryKeys = updated)
        }
    }

    fun toggleTagFilter(tagName: String) {
        _uiState.update {
            val current = it.selectedTags
            val updated = if (tagName in current) current - tagName else current + tagName
            it.copy(selectedTags = updated)
        }
    }

    fun setShowVisited(show: Boolean) {
        _uiState.update { it.copy(showVisited = show) }
    }

    // ── Batch selection ───────────────────────────────────────────────────────

    fun toggleSelection(placeId: String) {
        _uiState.update { state ->
            val updated = if (placeId in state.selectedPlaceIds) {
                state.selectedPlaceIds - placeId
            } else {
                state.selectedPlaceIds + placeId
            }
            state.copy(selectedPlaceIds = updated)
        }
    }

    fun selectAllVisible() {
        val visibleIds = countrySections.value.flatMap { section ->
            (section.activePlaces + section.visitedPlaces).map { it.id }
        }.toSet()
        _uiState.update { it.copy(selectedPlaceIds = visibleIds) }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedPlaceIds = emptySet()) }
    }

    fun deleteSelectedPlaces() {
        val ids = _uiState.value.selectedPlaceIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            placesRepository.deletePlaces(ids)
            _uiState.update { it.copy(selectedPlaceIds = emptySet()) }
        }
    }

    fun addTagToSelectedPlaces(tagName: String) {
        val ids = _uiState.value.selectedPlaceIds
        if (ids.isEmpty() || tagName.isBlank()) return
        viewModelScope.launch {
            placesRepository.addTagToPlaces(ids, tagName)
            _uiState.update { it.copy(selectedPlaceIds = emptySet()) }
        }
    }

    fun moveSelectedPlacesToFolder(folderId: String?) {
        val ids = _uiState.value.selectedPlaceIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            placesRepository.movePlacesToFolder(ids, folderId)
            _uiState.update { it.copy(selectedPlaceIds = emptySet()) }
        }
    }

    private fun applyFilters(places: List<Place>, state: PlacesUiState): List<Place> {
        var result = places
        if (state.searchQuery.isNotBlank()) {
            val q = state.searchQuery.trim().lowercase()
            result = result.filter { place ->
                place.name.lowercase().contains(q) ||
                    place.country.lowercase().contains(q) ||
                    place.city.lowercase().contains(q) ||
                    place.address.lowercase().contains(q) ||
                    place.note.lowercase().contains(q) ||
                    place.tags.any { it.lowercase().contains(q) }
            }
        }
        if (state.selectedCategoryKeys.isNotEmpty()) {
            result = result.filter { it.categoryKey in state.selectedCategoryKeys }
        }
        if (state.selectedTags.isNotEmpty()) {
            result = result.filter { place ->
                state.selectedTags.all { selectedTag ->
                    place.tags.any { it.equals(selectedTag, ignoreCase = true) }
                }
            }
        }
        if (!state.showVisited) {
            result = result.filter { !it.visited }
        }
        return result
    }

    private fun groupByCountry(places: List<Place>): List<CountrySection> {
        return places
            .groupBy { it.country.ifBlank { "—" } }
            .toSortedMap(compareBy { it })
            .map { (country, group) ->
                val active = group.filter { !it.visited }.sortedBy { it.name.lowercase() }
                val visited = group.filter { it.visited }.sortedBy { it.name.lowercase() }
                CountrySection(country = country, activePlaces = active, visitedPlaces = visited)
            }
            .filter { it.activePlaces.isNotEmpty() || it.visitedPlaces.isNotEmpty() }
    }
}
