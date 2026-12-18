package io.github.cyberseclab.geovault.ui.screens.backup

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.cyberseclab.geovault.data.backup.BackupManager
import io.github.cyberseclab.geovault.data.backup.BackupManifest
import io.github.cyberseclab.geovault.data.backup.BackupRestoreResult
import io.github.cyberseclab.geovault.data.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BackupRestoreUiState(
    val includePhotos: Boolean = true,
    val encryptBackup: Boolean = true,
    val backupPassword: String = "",
    val backupPasswordConfirm: String = "",
    val isBusy: Boolean = false,
    val createdManifest: BackupManifest? = null,
    val restoreResult: BackupRestoreResult? = null,
    val pendingRestoreEncrypted: Boolean = false,
    val pendingRestoreManifest: BackupManifest? = null,
    val restorePassword: String = "",
    val errorMessage: String? = null,
) {
    val canCreateBackup: Boolean
        get() = !isBusy && (
            !encryptBackup ||
                (backupPassword.length >= 6 && backupPassword == backupPasswordConfirm)
            )
}

@HiltViewModel
class BackupRestoreViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val backupManager: BackupManager,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BackupRestoreUiState())
    val uiState: StateFlow<BackupRestoreUiState> = _uiState.asStateFlow()

    val lastBackupAt: StateFlow<Long?> = settingsRepository.lastBackupAt
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private var pendingRestoreBytes: ByteArray? = null

    fun setIncludePhotos(include: Boolean) {
        _uiState.update { it.copy(includePhotos = include) }
    }

    fun setEncryptBackup(encrypt: Boolean) {
        _uiState.update { it.copy(encryptBackup = encrypt, errorMessage = null) }
    }

    fun onBackupPasswordChange(password: String) {
        _uiState.update { it.copy(backupPassword = password, errorMessage = null) }
    }

    fun onBackupPasswordConfirmChange(password: String) {
        _uiState.update { it.copy(backupPasswordConfirm = password, errorMessage = null) }
    }

    fun onRestorePasswordChange(password: String) {
        _uiState.update { it.copy(restorePassword = password, errorMessage = null) }
    }

    fun createBackupToUri(uri: Uri) {
        val state = _uiState.value
        if (!state.canCreateBackup) return

        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, createdManifest = null) }
            try {
                val passwordChars = if (state.encryptBackup) state.backupPassword.toCharArray() else null
                val manifest = context.contentResolver.openOutputStream(uri)?.use { out ->
                    backupManager.createBackup(
                        output = out,
                        includePhotos = state.includePhotos,
                        password = passwordChars,
                    )
                } ?: throw IllegalStateException("Could not open backup destination")
                passwordChars?.fill('\u0000')
                settingsRepository.setLastBackupAt(manifest.createdAt)
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        createdManifest = manifest,
                        backupPassword = "",
                        backupPasswordConfirm = "",
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isBusy = false, errorMessage = e.message ?: e.javaClass.simpleName) }
            }
        }
    }

    fun loadBackupForRestore(uri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    errorMessage = null,
                    restoreResult = null,
                    pendingRestoreManifest = null,
                    pendingRestoreEncrypted = false,
                    restorePassword = "",
                )
            }
            try {
                val rawBytes = context.contentResolver.openInputStream(uri)?.use { input ->
                    backupManager.readBackupBytes(input)
                } ?: throw IllegalStateException("Could not read backup file")
                pendingRestoreBytes = rawBytes

                if (backupManager.isEncrypted(rawBytes)) {
                    _uiState.update { it.copy(isBusy = false, pendingRestoreEncrypted = true) }
                } else {
                    val manifest = backupManager.inspectBackup(rawBytes, password = null)
                    _uiState.update { it.copy(isBusy = false, pendingRestoreManifest = manifest) }
                }
            } catch (e: Exception) {
                pendingRestoreBytes = null
                _uiState.update { it.copy(isBusy = false, errorMessage = e.message ?: e.javaClass.simpleName) }
            }
        }
    }

    fun unlockEncryptedRestore() {
        val rawBytes = pendingRestoreBytes ?: return
        val password = _uiState.value.restorePassword
        if (password.isEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            try {
                val manifest = backupManager.inspectBackup(rawBytes, password.toCharArray())
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        pendingRestoreEncrypted = false,
                        pendingRestoreManifest = manifest,
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isBusy = false, errorMessage = e.message ?: e.javaClass.simpleName) }
            }
        }
    }

    fun confirmRestore() {
        val rawBytes = pendingRestoreBytes ?: return
        val password = _uiState.value.restorePassword.takeIf { it.isNotEmpty() }?.toCharArray()

        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, pendingRestoreManifest = null, errorMessage = null) }
            try {
                val result = backupManager.restoreBackup(rawBytes, password)
                password?.fill('\u0000')
                pendingRestoreBytes = null
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        restoreResult = result,
                        restorePassword = "",
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isBusy = false, errorMessage = e.message ?: e.javaClass.simpleName) }
            }
        }
    }

    fun dismissRestoreDialogs() {
        pendingRestoreBytes = null
        _uiState.update {
            it.copy(
                pendingRestoreEncrypted = false,
                pendingRestoreManifest = null,
                restorePassword = "",
            )
        }
    }
}
