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

/** A country section in the grouped list, with active and visited places. */
data class CountrySection(
    val country: String,
    val activePlaces: List<Place>,
    val visitedPlaces: List<Place>,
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
    val searchQuery: String = "",
    val selectedCategoryKeys: Set<String> = emptySet(),
    val selectedTags: Set<String> = emptySet(),
    val showVisited: Boolean = true,
    val selectedPlaceIds: Set<String> = emptySet(),
    val gpsState: GpsCaptureState = GpsCaptureState.Idle,
) {
    val isSelectionMode: Boolean get() = selectedPlaceIds.isNotEmpty()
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

    private val _uiState = MutableStateFlow(PlacesUiState())
    val uiState: StateFlow<PlacesUiState> = _uiState.asStateFlow()

    val totalCount: StateFlow<Int> = allPlaces
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    /** Current theme mode string ("system", "light", "dark") — for the top-bar toggle. */
    val themeMode: StateFlow<String> = displayPrefs.preferences
        .map { it.themeMode }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "system")

    /** Places grouped by country (sorted), each split into active/visited. */
    val countrySections: StateFlow<List<CountrySection>> = combine(allPlaces, _uiState) { places, state ->
        val filtered = applyFilters(places, state)
        groupByCountry(filtered)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            placesRepository.ensureBuiltInCategories()
            placesRepository.backfillCountries()
        }
    }

    fun hasLocationPermission(): Boolean = locationProvider.hasLocationPermission()

    /** Captures a fresh offline GPS fix and immediately saves it as a place. */
    fun captureAndSaveCurrentLocation(defaultNamePrefix: String) {
        if (_uiState.value.gpsState is GpsCaptureState.Capturing) return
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
