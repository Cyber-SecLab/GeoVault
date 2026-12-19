package io.github.cyberseclab.geovault.ui.screens.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.cyberseclab.geovault.data.remote.GpxParser
import io.github.cyberseclab.geovault.data.repository.PlacesRepository
import io.github.cyberseclab.geovault.data.repository.SettingsRepository
import io.github.cyberseclab.geovault.domain.model.newPlace
import io.github.cyberseclab.geovault.ui.theme.DisplayPreferencesRepository
import io.github.cyberseclab.geovault.ui.theme.PlaceCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val appLockEnabled: Boolean = false,
    val themeMode: String = "system",
    val textSize: String = "default",
    val useCustomFont: Boolean = false,
    val importResult: ImportResult? = null,
)

sealed class ImportResult {
    data class Success(val count: Int) : ImportResult()
    object NoWaypoints : ImportResult()
    data class Error(val message: String) : ImportResult()
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val displayPrefs: DisplayPreferencesRepository,
    private val placesRepository: PlacesRepository,
) : ViewModel() {

    private val _importResult = MutableStateFlow<ImportResult?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.appLockEnabled,
        displayPrefs.preferences,
        _importResult,
    ) { appLock, display, importResult ->
        SettingsUiState(
            appLockEnabled = appLock,
            themeMode = display.themeMode,
            textSize = display.textSize,
            useCustomFont = display.useCustomFont,
            importResult = importResult,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsUiState())

    fun setThemeMode(mode: String) {
        viewModelScope.launch { displayPrefs.setThemeMode(mode) }
    }

    fun setTextSize(size: String) {
        viewModelScope.launch { displayPrefs.setTextSize(size) }
    }

    fun setUseCustomFont(enabled: Boolean) {
        viewModelScope.launch { displayPrefs.setUseCustomFont(enabled) }
    }

    fun setAppLock(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAppLockEnabled(enabled) }
    }

    /** Parses the GPX file at [uri] and imports its waypoints as new places. */
    fun importFromGpx(uri: Uri) {
        viewModelScope.launch {
            try {
                val waypoints = context.contentResolver.openInputStream(uri)?.use { stream ->
                    GpxParser.parseWaypoints(stream)
                } ?: emptyList()

                if (waypoints.isEmpty()) {
                    _importResult.value = ImportResult.NoWaypoints
                    return@launch
                }

                val places = waypoints.map { wpt ->
                    newPlace(
                        name = wpt.name,
                        category = PlaceCategory.ATTRACTION,
                        latitude = wpt.latitude,
                        longitude = wpt.longitude,
                        address = "",
                        note = wpt.description,
                    )
                }

                val count = placesRepository.importPlaces(places)
                _importResult.value = ImportResult.Success(count)
            } catch (e: Exception) {
                _importResult.value = ImportResult.Error(e.message ?: e.javaClass.simpleName)
            }
        }
    }

    fun dismissImportResult() {
        _importResult.value = null
    }
}
