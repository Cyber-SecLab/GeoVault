package io.github.cyberseclab.geovault.ui.screens.edit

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
import io.github.cyberseclab.geovault.domain.model.PrivacyLevel
import io.github.cyberseclab.geovault.domain.model.deriveCountryFromAddress
import io.github.cyberseclab.geovault.ui.navigation.GeoVaultRoute
import io.github.cyberseclab.geovault.ui.theme.PlaceCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class EditPlaceUiState(
    val isLoading: Boolean = true,
    val name: String = "",
    val categoryKey: String = PlaceCategory.ATTRACTION.storageKey,
    val folderId: String? = null,
    val note: String = "",
    val address: String = "",
    val city: String = "",
    val country: String = "",
    val latitudeText: String = "",
    val longitudeText: String = "",
    val altitudeText: String = "",
    val coordinateSystem: CoordinateSystem = CoordinateSystem.WGS84,
    val tagsText: String = "",
    val privacyLevel: PrivacyLevel = PrivacyLevel.NORMAL,
    val photoPath: String = "",
    val coordinateError: Boolean = false,
    val isLookupLoading: Boolean = false,
    val lookupError: String? = null,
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
class EditPlaceViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val placesRepository: PlacesRepository,
    private val photoStorage: PhotoStorage,
    private val osmReverseGeocoder: OsmReverseGeocoder,
) : ViewModel() {

    private val placeId: String = checkNotNull(savedStateHandle[GeoVaultRoute.PLACE_ID_ARG])

    val categories: StateFlow<List<Category>> = placesRepository.categories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val folders: StateFlow<List<Folder>> = placesRepository.folders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _uiState = MutableStateFlow(EditPlaceUiState())
    val uiState: StateFlow<EditPlaceUiState> = _uiState.asStateFlow()

    private var original: Place? = null

    init {
        viewModelScope.launch {
            placesRepository.ensureBuiltInCategories()
            val place = placesRepository.places.first().firstOrNull { it.id == placeId }
            if (place != null) {
                original = place
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        name = place.name,
                        categoryKey = place.categoryKey.ifBlank { place.category.storageKey },
                        folderId = place.folderId,
                        note = place.note,
                        address = place.address,
                        city = place.city,
                        country = place.country,
                        latitudeText = place.latitude.toString(),
                        longitudeText = place.longitude.toString(),
                        altitudeText = place.altitude?.toString().orEmpty(),
                        coordinateSystem = place.coordinateSystem,
                        tagsText = place.tags.joinToString(", "),
                        privacyLevel = place.privacyLevel,
                        photoPath = place.photoPath,
                    )
                }
            } else {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    fun onNameChange(name: String) {
        _uiState.update { it.copy(name = name) }
    }

    fun onLatitudeChange(lat: String) {
        _uiState.update { it.copy(latitudeText = lat, coordinateError = false, lookupError = null) }
    }

    fun onLongitudeChange(lon: String) {
        _uiState.update { it.copy(longitudeText = lon, coordinateError = false, lookupError = null) }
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
            val previous = _uiState.value.photoPath.ifBlank { null }
            val newPath = photoStorage.savePhoto(uri, placeId, previousPhotoPath = previous)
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
        val base = original ?: return
        val lat = state.parsedLatitude
        val lon = state.parsedLongitude
        if (state.name.isBlank() || lat == null || lon == null) {
            _uiState.update { it.copy(coordinateError = lat == null || lon == null) }
            return
        }

        viewModelScope.launch {
            val address = state.address.trim()
            val country = state.country.trim().ifBlank { deriveCountryFromAddress(address) }
            val updated = base.copy(
                name = state.name.trim(),
                category = PlaceCategory.fromStorageKey(state.categoryKey),
                categoryKey = state.categoryKey,
                folderId = state.folderId,
                note = state.note.trim(),
                address = address,
                city = state.city.trim(),
                country = country,
                latitude = lat,
                longitude = lon,
                altitude = state.parsedAltitude,
                coordinateSystem = state.coordinateSystem,
                tags = state.parsedTags,
                privacyLevel = state.privacyLevel,
                photoPath = state.photoPath,
            )
            placesRepository.updatePlace(updated)
            _uiState.update { it.copy(isSaved = true) }
        }
    }
}
