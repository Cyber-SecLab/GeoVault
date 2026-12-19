package io.github.cyberseclab.geovault.ui.screens.add

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.cyberseclab.geovault.data.local.PhotoStorage
import io.github.cyberseclab.geovault.data.remote.OsmReverseGeocoder
import io.github.cyberseclab.geovault.data.remote.ReverseGeocodeOutcome
import io.github.cyberseclab.geovault.data.repository.PlacesRepository
import io.github.cyberseclab.geovault.domain.model.Category
import io.github.cyberseclab.geovault.domain.model.CoordinateSystem
import io.github.cyberseclab.geovault.domain.model.Folder
import io.github.cyberseclab.geovault.domain.model.Place
import io.github.cyberseclab.geovault.domain.model.PlaceSource
import io.github.cyberseclab.geovault.domain.model.PrivacyLevel
import io.github.cyberseclab.geovault.domain.model.deriveCountryFromAddress
import io.github.cyberseclab.geovault.domain.model.newPlace
import io.github.cyberseclab.geovault.domain.util.DuplicateDetector
import io.github.cyberseclab.geovault.domain.util.DuplicateMatch
import io.github.cyberseclab.geovault.ui.navigation.GeoVaultRoute
import io.github.cyberseclab.geovault.ui.theme.PlaceCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class AddPlaceUiState(
    val name: String = "",
    val latitudeText: String = "",
    val longitudeText: String = "",
    val altitudeText: String = "",
    val coordinateSystem: CoordinateSystem = CoordinateSystem.WGS84,
    val address: String = "",
    val city: String = "",
    val country: String = "",
    val categoryKey: String = PlaceCategory.ATTRACTION.storageKey,
    val folderId: String? = null,
    val tagsText: String = "",
    val privacyLevel: PrivacyLevel = PrivacyLevel.NORMAL,
    val note: String = "",
    val photoPath: String = "",
    val source: String = PlaceSource.MANUAL,
    val coordinateError: Boolean = false,
    val isLookupLoading: Boolean = false,
    val lookupError: String? = null,
    val duplicateMatches: List<DuplicateMatch> = emptyList(),
    val isSaved: Boolean = false,
) {
    val parsedLatitude: Double?
        get() = latitudeText.trim().toDoubleOrNull()?.takeIf { it in -90.0..90.0 }

    val parsedLongitude: Double?
        get() = longitudeText.trim().toDoubleOrNull()?.takeIf { it in -180.0..180.0 }

    val parsedAltitude: Double?
        get() = altitudeText.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()

    val parsedTags: List<String>
        get() = tagsText.split(",", "，", "#")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

    val canSave: Boolean
        get() = name.isNotBlank() && parsedLatitude != null && parsedLongitude != null

    val canLookupAddress: Boolean
        get() = !isLookupLoading && parsedLatitude != null && parsedLongitude != null
}

@HiltViewModel
class AddPlaceViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val placesRepository: PlacesRepository,
    private val photoStorage: PhotoStorage,
    private val osmReverseGeocoder: OsmReverseGeocoder,
) : ViewModel() {

    private val placeId: String = UUID.randomUUID().toString()
    private var existingPlaces: List<Place> = emptyList()

    val categories: StateFlow<List<Category>> = placesRepository.categories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val folders: StateFlow<List<Folder>> = placesRepository.folders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _uiState = MutableStateFlow(AddPlaceUiState())
    val uiState: StateFlow<AddPlaceUiState> = _uiState.asStateFlow()

    init {
        val initialQuery: String? = savedStateHandle[GeoVaultRoute.INITIAL_QUERY_ARG]
        val prefillLat: String? = savedStateHandle[GeoVaultRoute.PREFILL_LAT_ARG]
        val prefillLon: String? = savedStateHandle[GeoVaultRoute.PREFILL_LON_ARG]
        val prefillCrs: String? = savedStateHandle[GeoVaultRoute.PREFILL_CRS_ARG]
        val prefillSource: String? = savedStateHandle[GeoVaultRoute.PREFILL_SOURCE_ARG]
        val prefillFolder: String? = savedStateHandle[GeoVaultRoute.PREFILL_FOLDER_ARG]

        _uiState.update { state ->
            state.copy(
                name = initialQuery.orEmpty(),
                latitudeText = prefillLat.orEmpty(),
                longitudeText = prefillLon.orEmpty(),
                coordinateSystem = CoordinateSystem.fromStorageKey(prefillCrs),
                source = prefillSource?.takeIf { it.isNotBlank() } ?: PlaceSource.MANUAL,
                folderId = prefillFolder?.takeIf { it.isNotBlank() },
            )
        }

        viewModelScope.launch {
            placesRepository.ensureBuiltInCategories()
        }

        viewModelScope.launch {
            placesRepository.places.collect { places ->
                existingPlaces = places
                recomputeDuplicates()
            }
        }
    }

    fun onNameChange(name: String) {
        _uiState.update { it.copy(name = name) }
        recomputeDuplicates()
    }

    fun onLatitudeChange(lat: String) {
        _uiState.update { it.copy(latitudeText = lat, coordinateError = false, lookupError = null) }
        recomputeDuplicates()
    }

    fun onLongitudeChange(lon: String) {
        _uiState.update { it.copy(longitudeText = lon, coordinateError = false, lookupError = null) }
        recomputeDuplicates()
    }

    fun onAltitudeChange(alt: String) {
        _uiState.update { it.copy(altitudeText = alt) }
    }

    fun onCoordinateSystemSelected(crs: CoordinateSystem) {
        _uiState.update { it.copy(coordinateSystem = crs) }
    }

    fun onAddressChange(address: String) {
        _uiState.update { it.copy(address = address) }
    }

    fun onCityChange(city: String) {
        _uiState.update { it.copy(city = city) }
    }

    fun onCountryChange(country: String) {
        _uiState.update { it.copy(country = country) }
    }

    fun onCategorySelected(categoryKey: String) {
        _uiState.update { it.copy(categoryKey = categoryKey) }
    }

    fun onFolderSelected(folderId: String?) {
        _uiState.update { it.copy(folderId = folderId) }
    }

    fun onTagsChange(tagsText: String) {
        _uiState.update { it.copy(tagsText = tagsText) }
    }

    fun onPrivacyLevelSelected(level: PrivacyLevel) {
        _uiState.update { it.copy(privacyLevel = level) }
    }

    fun onNoteChange(note: String) {
        _uiState.update { it.copy(note = note) }
    }

    /** Manually triggered OSM Nominatim lookup: fills Chinese country/city & local-language address. */
    fun lookupAddressFromOsm() {
        val state = _uiState.value
        val lat = state.parsedLatitude ?: return
        val lon = state.parsedLongitude ?: return

        viewModelScope.launch {
            _uiState.update { it.copy(isLookupLoading = true, lookupError = null) }
            when (val outcome = osmReverseGeocoder.reverseGeocode(lat, lon)) {
                is ReverseGeocodeOutcome.Success -> {
                    val res = outcome.result
                    _uiState.update { current ->
                        current.copy(
                            isLookupLoading = false,
                            country = res.countryZh.ifBlank { current.country },
                            city = res.cityZh.ifBlank { current.city },
                            address = res.localAddress.ifBlank { current.address },
                        )
                    }
                }
                is ReverseGeocodeOutcome.Error -> {
                    _uiState.update { it.copy(isLookupLoading = false, lookupError = outcome.message) }
                }
            }
        }
    }

    fun onPhotoPicked(uri: Uri) {
        viewModelScope.launch {
            val newPath = photoStorage.savePhoto(
                uri,
                placeId,
                previousPhotoPath = _uiState.value.photoPath.ifBlank { null },
            )
            if (newPath != null) {
                _uiState.update { it.copy(photoPath = newPath) }
            }
        }
    }

    fun createCameraCaptureTarget(): PhotoStorage.CameraCapture = photoStorage.createCameraCaptureTarget(placeId)

    fun onCameraCaptureComplete(capture: PhotoStorage.CameraCapture) {
        viewModelScope.launch {
            val previous = _uiState.value.photoPath.ifBlank { null }
            val processedPath = photoStorage.processCameraCapture(capture.file)
            if (processedPath != null) {
                if (!previous.isNullOrBlank()) photoStorage.deletePhoto(previous)
                _uiState.update { it.copy(photoPath = processedPath) }
            }
        }
    }

    fun removePhoto() {
        viewModelScope.launch {
            val current = _uiState.value.photoPath
            if (current.isNotBlank()) {
                photoStorage.deletePhoto(current)
                _uiState.update { it.copy(photoPath = "") }
            }
        }
    }

    fun save() {
        val state = _uiState.value
        val lat = state.parsedLatitude
        val lon = state.parsedLongitude
        if (state.name.isBlank() || lat == null || lon == null) {
            _uiState.update { it.copy(coordinateError = lat == null || lon == null) }
            return
        }

        viewModelScope.launch {
            val address = state.address.trim()
            val country = state.country.trim().ifBlank { deriveCountryFromAddress(address) }
            val preserveOriginal = state.coordinateSystem != CoordinateSystem.WGS84
            val place = newPlace(
                id = placeId,
                name = state.name.trim(),
                category = PlaceCategory.fromStorageKey(state.categoryKey),
                categoryKey = state.categoryKey,
                latitude = lat,
                longitude = lon,
                altitude = state.parsedAltitude,
                coordinateSystem = state.coordinateSystem,
                originalLatitude = if (preserveOriginal) lat else null,
                originalLongitude = if (preserveOriginal) lon else null,
                address = address,
                city = state.city.trim(),
                note = state.note.trim(),
                country = country,
                tags = state.parsedTags,
                photoPath = state.photoPath,
                source = state.source,
                privacyLevel = state.privacyLevel,
                folderId = state.folderId,
            )
            placesRepository.savePlace(place)
            _uiState.update { it.copy(isSaved = true) }
        }
    }

    private fun recomputeDuplicates() {
        val state = _uiState.value
        val lat = state.parsedLatitude
        val lon = state.parsedLongitude
        if (lat == null || lon == null) {
            _uiState.update { it.copy(duplicateMatches = emptyList()) }
            return
        }
        val matches = DuplicateDetector.findDuplicates(
            candidateName = state.name,
            latitude = lat,
            longitude = lon,
            existingPlaces = existingPlaces,
        )
        _uiState.update { it.copy(duplicateMatches = matches) }
    }
}
