package io.github.cyberseclab.geovault.ui.screens.exchange

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import io.github.cyberseclab.geovault.R
import io.github.cyberseclab.geovault.data.exchange.DataFormat
import io.github.cyberseclab.geovault.data.exchange.ImportConflictStrategy
import io.github.cyberseclab.geovault.ui.theme.LocalIsDark
import io.github.cyberseclab.geovault.ui.theme.PlaceCategory
import io.github.cyberseclab.geovault.ui.theme.geoVaultBackground
import io.github.cyberseclab.geovault.ui.theme.geoVaultCard
import io.github.cyberseclab.geovault.ui.theme.geoVaultChip
import io.github.cyberseclab.geovault.ui.theme.labelRes
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataExchangeScreen(
    onBack: () -> Unit,
    viewModel: DataExchangeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val isDark = LocalIsDark.current

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        uri?.let { viewModel.exportToUri(it) }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.previewImportUri(it) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.exchange_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
        containerColor = Color.Transparent,
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .geoVaultBackground(isDark),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Status / error banners
                uiState.errorMessage?.let { err ->
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                uiState.exportSuccessCount?.let { count ->
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.exchange_export_success, count, uiState.selectedExportFormat.displayName),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                uiState.importResult?.let { res ->
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.exchange_import_result,
                                res.importedCount,
                                res.updatedCount,
                                res.skippedCount,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                // ── Export Section ────────────────────────────────────────────
                Text(
                    text = stringResource(R.string.exchange_export_section),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .geoVaultCard(isDark, cornerRadius = 16.dp)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (uiState.batchPlaceIds != null) {
                        Text(
                            text = stringResource(R.string.exchange_batch_scope, uiState.batchPlaceIds!!.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    // Format chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DataFormat.entries.forEach { fmt ->
                            val selected = uiState.selectedExportFormat == fmt
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .geoVaultChip(isDark = isDark, selected = selected)
                                    .clickable { viewModel.selectExportFormat(fmt) }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = fmt.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }

                    // Format description + explicit field-loss notice
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Outlined.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(formatNoticeRes(uiState.selectedExportFormat)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    // Optional category filter (when not in batch selection mode)
                    if (uiState.batchPlaceIds == null) {
                        Text(
                            text = stringResource(R.string.exchange_filter_category),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 2.dp),
                        ) {
                            item {
                                val allSelected = uiState.selectedCategory == null
                                Box(
                                    modifier = Modifier
                                        .geoVaultChip(isDark = isDark, selected = allSelected)
                                        .clickable { viewModel.selectCategoryFilter(null) }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.exchange_all_categories),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (allSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            items(PlaceCategory.entries.toList()) { cat ->
                                val selected = uiState.selectedCategory == cat
                                Box(
                                    modifier = Modifier
                                        .geoVaultChip(isDark = isDark, selected = selected)
                                        .clickable { viewModel.selectCategoryFilter(cat) }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = stringResource(cat.labelRes()),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    // Privacy guard toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.exchange_include_sensitive),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.exchange_include_sensitive_subtitle),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = uiState.includePrivateAndSensitive,
                            onCheckedChange = viewModel::setIncludePrivateAndSensitive,
                        )
                    }

                    Button(
                        onClick = {
                            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                            val ext = uiState.selectedExportFormat.extension
                            exportLauncher.launch("geovault_$stamp.$ext")
                        },
                        enabled = !uiState.isBusy && uiState.exportPreviewCount > 0,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (uiState.isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                stringResource(
                                    R.string.exchange_export_button,
                                    uiState.exportPreviewCount,
                                    uiState.selectedExportFormat.displayName,
                                )
                            )
                        }
                    }
                }

                // ── Import Section ────────────────────────────────────────────
                Text(
                    text = stringResource(R.string.exchange_import_section),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .geoVaultCard(isDark, cornerRadius = 16.dp)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.exchange_import_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("*/*")) },
                        enabled = !uiState.isBusy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Outlined.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.exchange_import_choose_file))
                    }
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }

    // ── Safe Import Preview & Conflict Confirmation Dialog ───────────────────
    uiState.pendingImportPreview?.let { preview ->
        AlertDialog(
            onDismissRequest = viewModel::dismissImportPreview,
            title = { Text(stringResource(R.string.exchange_import_preview_title, preview.format.displayName)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(
                            R.string.exchange_import_preview_summary,
                            preview.fileName,
                            preview.totalParsed,
                            preview.newCount,
                            preview.duplicateCount,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (preview.skippedInvalidRows > 0) {
                        Text(
                            text = stringResource(R.string.exchange_import_invalid_rows, preview.skippedInvalidRows),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    if (preview.duplicateCount > 0) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.exchange_conflict_prompt),
                            style = MaterialTheme.typography.labelLarge,
                        )
                        val options = listOf(
                            ImportConflictStrategy.SKIP_DUPLICATES to R.string.exchange_conflict_skip,
                            ImportConflictStrategy.KEEP_BOTH to R.string.exchange_conflict_keep_both,
                            ImportConflictStrategy.OVERWRITE_EXISTING to R.string.exchange_conflict_overwrite,
                        )
                        options.forEach { (strategy, labelRes) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.setConflictStrategy(strategy) },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = uiState.selectedConflictStrategy == strategy,
                                    onClick = { viewModel.setConflictStrategy(strategy) },
                                )
                                Text(
                                    text = stringResource(labelRes),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = viewModel::confirmImport,
                    enabled = preview.totalParsed > 0,
                ) {
                    Text(stringResource(R.string.exchange_import_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissImportPreview) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            },
        )
    }
}

private fun formatNoticeRes(format: DataFormat): Int = when (format) {
    DataFormat.CSV -> R.string.exchange_notice_csv
    DataFormat.KML -> R.string.exchange_notice_kml
    DataFormat.GPX -> R.string.exchange_notice_gpx
    DataFormat.JSON -> R.string.exchange_notice_json
}
