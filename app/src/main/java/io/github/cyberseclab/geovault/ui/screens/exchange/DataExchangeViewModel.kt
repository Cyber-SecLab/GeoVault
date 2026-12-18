package io.github.cyberseclab.geovault.ui.screens.exchange

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.cyberseclab.geovault.data.exchange.DataExchangeManager
import io.github.cyberseclab.geovault.data.exchange.DataFormat
import io.github.cyberseclab.geovault.data.exchange.ExportOptions
import io.github.cyberseclab.geovault.data.exchange.ImportConflictStrategy
import io.github.cyberseclab.geovault.data.exchange.ImportExecutionResult
import io.github.cyberseclab.geovault.data.exchange.ImportPreview
import io.github.cyberseclab.geovault.ui.navigation.GeoVaultRoute
import io.github.cyberseclab.geovault.ui.theme.PlaceCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DataExchangeUiState(
    val selectedExportFormat: DataFormat = DataFormat.KML,
    val selectedCategory: PlaceCategory? = null,
    val includePrivateAndSensitive: Boolean = false,
    val batchPlaceIds: Set<String>? = null,
    val exportPreviewCount: Int = 0,
    val isBusy: Boolean = false,
    val pendingImportPreview: ImportPreview? = null,
    val selectedConflictStrategy: ImportConflictStrategy = ImportConflictStrategy.SKIP_DUPLICATES,
    val exportSuccessCount: Int? = null,
    val importResult: ImportExecutionResult? = null,
    val errorMessage: String? = null,
)

@HiltViewModel
class DataExchangeViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val exchangeManager: DataExchangeManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DataExchangeUiState())
    val uiState: StateFlow<DataExchangeUiState> = _uiState.asStateFlow()

    init {
        val rawIds: String? = savedStateHandle[GeoVaultRoute.PLACE_IDS_ARG]
        val parsedIds = rawIds?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet()
        if (!parsedIds.isNullOrEmpty()) {
            _uiState.update { it.copy(batchPlaceIds = parsedIds) }
        }
        refreshExportCount()
    }

    fun selectExportFormat(format: DataFormat) {
        _uiState.update { it.copy(selectedExportFormat = format, exportSuccessCount = null, errorMessage = null) }
    }

    fun selectCategoryFilter(category: PlaceCategory?) {
        _uiState.update { it.copy(selectedCategory = category, exportSuccessCount = null) }
        refreshExportCount()
    }

    fun setIncludePrivateAndSensitive(include: Boolean) {
        _uiState.update { it.copy(includePrivateAndSensitive = include, exportSuccessCount = null) }
        refreshExportCount()
    }

    fun refreshExportCount() {
        val state = _uiState.value
        viewModelScope.launch {
            val count = exchangeManager.filterPlacesForExport(
                ExportOptions(
                    format = state.selectedExportFormat,
                    categoryFilter = state.selectedCategory,
                    includePrivateAndSensitive = state.includePrivateAndSensitive,
                    onlyPlaceIds = state.batchPlaceIds,
                )
            ).size
            _uiState.update { it.copy(exportPreviewCount = count) }
        }
    }

    fun exportToUri(uri: Uri) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, exportSuccessCount = null) }
            try {
                val count = context.contentResolver.openOutputStream(uri)?.use { out ->
                    exchangeManager.exportToStream(
                        options = ExportOptions(
                            format = state.selectedExportFormat,
                            categoryFilter = state.selectedCategory,
                            includePrivateAndSensitive = state.includePrivateAndSensitive,
                            onlyPlaceIds = state.batchPlaceIds,
                        ),
                        output = out,
                    )
                } ?: throw IllegalStateException("Could not open output file")
                _uiState.update { it.copy(isBusy = false, exportSuccessCount = count) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isBusy = false, errorMessage = e.message ?: e.javaClass.simpleName) }
            }
        }
    }

    fun previewImportUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, importResult = null) }
            try {
                val fileName = resolveFileName(uri) ?: "import"
                val preview = context.contentResolver.openInputStream(uri)?.use { input ->
                    exchangeManager.previewImport(input, fileName)
                } ?: throw IllegalStateException("Could not read selected file")
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        pendingImportPreview = preview,
                        selectedConflictStrategy = ImportConflictStrategy.SKIP_DUPLICATES,
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isBusy = false, errorMessage = e.message ?: e.javaClass.simpleName) }
            }
        }
    }

    fun setConflictStrategy(strategy: ImportConflictStrategy) {
        _uiState.update { it.copy(selectedConflictStrategy = strategy) }
    }

    fun dismissImportPreview() {
        _uiState.update { it.copy(pendingImportPreview = null) }
    }

    fun confirmImport() {
        val preview = _uiState.value.pendingImportPreview ?: return
        val strategy = _uiState.value.selectedConflictStrategy
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, pendingImportPreview = null, errorMessage = null) }
            try {
                val result = exchangeManager.executeImport(preview, strategy)
                _uiState.update { it.copy(isBusy = false, importResult = result) }
                refreshExportCount()
            } catch (e: Exception) {
                _uiState.update { it.copy(isBusy = false, errorMessage = e.message ?: e.javaClass.simpleName) }
            }
        }
    }

    private fun resolveFileName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment
    }
}
