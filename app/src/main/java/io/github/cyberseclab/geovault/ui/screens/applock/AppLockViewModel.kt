package io.github.cyberseclab.geovault.ui.screens.applock

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.cyberseclab.geovault.biometric.BiometricHelper
import io.github.cyberseclab.geovault.data.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AppLockUiState(
    val isLoading: Boolean = true,
    val appLockEnabled: Boolean = false,
    val unlocked: Boolean = false,
)

@HiltViewModel
class AppLockViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    val biometricHelper: BiometricHelper,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AppLockUiState())
    val uiState: StateFlow<AppLockUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepository.appLockEnabled.collect { appLock ->
                _uiState.update { current ->
                    current.copy(
                        isLoading = false,
                        appLockEnabled = appLock,
                    )
                }
            }
        }
    }

    fun onUnlocked() {
        _uiState.update { it.copy(unlocked = true) }
    }
}
