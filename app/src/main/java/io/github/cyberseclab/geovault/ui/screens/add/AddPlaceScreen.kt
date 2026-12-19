package io.github.cyberseclab.geovault.ui.screens.add

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import io.github.cyberseclab.geovault.R
import io.github.cyberseclab.geovault.domain.model.CoordinateSystem
import io.github.cyberseclab.geovault.domain.model.PrivacyLevel
import io.github.cyberseclab.geovault.ui.components.CategoryPicker
import io.github.cyberseclab.geovault.ui.components.FolderPicker
import io.github.cyberseclab.geovault.ui.components.PhotoPickerRow
import io.github.cyberseclab.geovault.ui.theme.LocalIsDark
import io.github.cyberseclab.geovault.ui.theme.geoVaultBackground
import io.github.cyberseclab.geovault.ui.theme.geoVaultChip

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddPlaceScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: AddPlaceViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val folders by viewModel.folders.collectAsState()
    val isDark = LocalIsDark.current
    var showOsmPrivacyWarning by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.isSaved) {
        if (uiState.isSaved) onSaved()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.add_place_title)) },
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
                    .padding(horizontal = 20.dp),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                ) {
                    if (uiState.duplicateMatches.isNotEmpty()) {
                        val nearest = uiState.duplicateMatches.first()
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                )
                                Text(
                                    text = stringResource(
                                        R.string.duplicate_warning_format,
                                        nearest.place.name,
                                        nearest.distanceMeters.toInt(),
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = uiState.name,
                        onValueChange = viewModel::onNameChange,
                        label = { Text(stringResource(R.string.edit_place_name_label)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedTextField(
                            value = uiState.latitudeText,
                            onValueChange = viewModel::onLatitudeChange,
                            label = { Text(stringResource(R.string.place_latitude_label)) },
                            placeholder = { Text("31.2304") },
                            singleLine = true,
                            isError = uiState.coordinateError && uiState.parsedLatitude == null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = uiState.longitudeText,
                            onValueChange = viewModel::onLongitudeChange,
                            label = { Text(stringResource(R.string.place_longitude_label)) },
                            placeholder = { Text("121.4737") },
                            singleLine = true,
                            isError = uiState.coordinateError && uiState.parsedLongitude == null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                        )
                    }

                    if (uiState.coordinateError) {
                        Text(
                            text = stringResource(R.string.place_coordinate_error),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }

                    // On-demand OpenStreetMap reverse geocoding button
                    OutlinedButton(
                        onClick = {
                            if (uiState.privacyLevel == PrivacyLevel.PRIVATE ||
                                uiState.privacyLevel == PrivacyLevel.SENSITIVE
                            ) {
                                showOsmPrivacyWarning = true
                            } else {
                                viewModel.lookupAddressFromOsm()
                            }
                        },
                        enabled = uiState.canLookupAddress,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                    ) {
                        if (uiState.isLookupLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.osm_lookup_loading))
                        } else {
                            Icon(Icons.Outlined.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.osm_lookup_button))
                        }
                    }

                    uiState.lookupError?.let { err ->
                        Text(
                            text = stringResource(R.string.osm_lookup_error, err),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }

                    OutlinedTextField(
                        value = uiState.altitudeText,
                        onValueChange = viewModel::onAltitudeChange,
                        label = { Text(stringResource(R.string.place_altitude_label)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                    )

                    // Coordinate System selector
                    Text(
                        text = stringResource(R.string.place_crs_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(CoordinateSystem.WGS84, CoordinateSystem.GCJ02, CoordinateSystem.BD09).forEach { crs ->
                            val selected = uiState.coordinateSystem == crs
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .geoVaultChip(isDark = isDark, selected = selected)
                                    .clickable { viewModel.onCoordinateSystemSelected(crs) }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = crs.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedTextField(
                            value = uiState.country,
                            onValueChange = viewModel::onCountryChange,
                            label = { Text(stringResource(R.string.place_country_label)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = uiState.city,
                            onValueChange = viewModel::onCityChange,
                            label = { Text(stringResource(R.string.place_city_label)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    OutlinedTextField(
                        value = uiState.address,
                        onValueChange = viewModel::onAddressChange,
                        label = { Text(stringResource(R.string.place_address_label)) },
                        minLines = 1,
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                    )

                    Text(
                        text = stringResource(R.string.add_place_category_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
                    )
                    CategoryPicker(
                        categories = categories,
                        selectedKey = uiState.categoryKey,
                        onSelect = viewModel::onCategorySelected,
                    )

                    if (folders.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.place_folder_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
                        )
                        FolderPicker(
                            folders = folders,
                            selectedFolderId = uiState.folderId,
                            onSelect = viewModel::onFolderSelected,
                        )
                    }

                    OutlinedTextField(
                        value = uiState.tagsText,
                        onValueChange = viewModel::onTagsChange,
                        label = { Text(stringResource(R.string.place_tags_label)) },
                        placeholder = { Text(stringResource(R.string.place_tags_hint)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp),
                    )

                    // Privacy Level selector
                    Text(
                        text = stringResource(R.string.place_privacy_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PrivacyLevel.entries.forEach { level ->
                            val selected = uiState.privacyLevel == level
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .geoVaultChip(isDark = isDark, selected = selected)
                                    .clickable { viewModel.onPrivacyLevelSelected(level) }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = stringResource(privacyLevelLabelRes(level)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }

                    Text(
                        text = stringResource(R.string.photo_picker_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
                    )
                    PhotoPickerRow(
                        photoPath = uiState.photoPath,
                        onPhotoPicked = viewModel::onPhotoPicked,
                        onCreateCameraCapture = viewModel::createCameraCaptureTarget,
                        onCameraCaptureComplete = viewModel::onCameraCaptureComplete,
                        onRemovePhoto = viewModel::removePhoto,
                    )

                    OutlinedTextField(
                        value = uiState.note,
                        onValueChange = viewModel::onNoteChange,
                        label = { Text(stringResource(R.string.add_place_note_label)) },
                        placeholder = { Text(stringResource(R.string.add_place_note_placeholder)) },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp, bottom = 12.dp),
                    )
                }

                Button(
                    onClick = { viewModel.save() },
                    enabled = uiState.canSave,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                ) {
                    Text(stringResource(R.string.add_place_save_button))
                }
            }
        }
    }

    if (showOsmPrivacyWarning) {
        AlertDialog(
            onDismissRequest = { showOsmPrivacyWarning = false },
            title = { Text(stringResource(R.string.osm_privacy_confirm_title)) },
            text = { Text(stringResource(R.string.osm_privacy_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    showOsmPrivacyWarning = false
                    viewModel.lookupAddressFromOsm()
                }) {
                    Text(stringResource(R.string.osm_privacy_confirm_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { showOsmPrivacyWarning = false }) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            },
        )
    }
}

fun privacyLevelLabelRes(level: PrivacyLevel): Int = when (level) {
    PrivacyLevel.PUBLIC -> R.string.privacy_public
    PrivacyLevel.NORMAL -> R.string.privacy_normal
    PrivacyLevel.PRIVATE -> R.string.privacy_private
    PrivacyLevel.SENSITIVE -> R.string.privacy_sensitive
}
