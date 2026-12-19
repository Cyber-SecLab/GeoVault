package io.github.cyberseclab.geovault.ui.screens.list

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import io.github.cyberseclab.geovault.R
import io.github.cyberseclab.geovault.domain.model.Category
import io.github.cyberseclab.geovault.domain.model.Folder
import io.github.cyberseclab.geovault.domain.model.Place as DomainPlace
import io.github.cyberseclab.geovault.domain.model.Tag
import io.github.cyberseclab.geovault.ui.components.PlaceListItem
import io.github.cyberseclab.geovault.ui.theme.LocalIsDark
import io.github.cyberseclab.geovault.ui.theme.categoryAccentColorForKey
import io.github.cyberseclab.geovault.ui.theme.categoryDisplayName
import io.github.cyberseclab.geovault.ui.theme.categoryIconForKey
import io.github.cyberseclab.geovault.ui.theme.geoVaultBackground
import io.github.cyberseclab.geovault.ui.theme.geoVaultCard
import io.github.cyberseclab.geovault.ui.theme.geoVaultCardElevated
import io.github.cyberseclab.geovault.ui.theme.geoVaultChip
import io.github.cyberseclab.geovault.ui.theme.resolveCategoryDisplayName
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlacesScreen(
    onAddPlace: (String, String?) -> Unit,
    onPlaceDetail: (String) -> Unit,
    onEditPlace: (String) -> Unit,
    onCategoriesTags: () -> Unit,
    onDataExchange: (Collection<String>) -> Unit,
    onSettings: () -> Unit,
    viewModel: PlacesViewModel = hiltViewModel(),
) {
    val sections by viewModel.countrySections.collectAsState()
    val uiState by viewModel.uiState.collectAsState()
    val allCategories by viewModel.allCategories.collectAsState()
    val allTags by viewModel.allTags.collectAsState()
    val allFolders by viewModel.allFolders.collectAsState()
    val folderSummaries by viewModel.folderSummaries.collectAsState()
    val unfiledCount by viewModel.unfiledCount.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
    val totalCount by viewModel.totalCount.collectAsState()

    var showMoreFilters by remember { mutableStateOf(false) }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }
    var showBatchTagDialog by remember { mutableStateOf(false) }
    var showBatchMoveFolderDialog by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var editingFolder by remember { mutableStateOf<Folder?>(null) }
    var deletingFolder by remember { mutableStateOf<Folder?>(null) }

    val isDark = LocalIsDark.current
    val defaultGpsPrefix = stringResource(R.string.gps_default_place_prefix)

    // Back press closes opened folder first instead of exiting app
    BackHandler(enabled = uiState.viewMode == HomeViewMode.FOLDERS && uiState.openedFolderId != null) {
        viewModel.closeOpenedFolder()
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            viewModel.captureAndSaveCurrentLocation(defaultGpsPrefix)
        }
    }

    fun triggerGpsCapture() {
        if (viewModel.hasLocationPermission()) {
            viewModel.captureAndSaveCurrentLocation(defaultGpsPrefix)
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                )
            )
        }
    }

    val themeIcon = when (themeMode) {
        "dark" -> Icons.Outlined.DarkMode
        else -> Icons.Outlined.LightMode
    }

    val openedFolderTitle = when (uiState.openedFolderId) {
        null -> null
        UNFILED_FOLDER_ID -> stringResource(R.string.folder_unfiled)
        else -> allFolders.firstOrNull { it.id == uiState.openedFolderId }?.name
    }

    Scaffold(
        topBar = {
            if (uiState.isSelectionMode) {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.batch_selected_count, uiState.selectedPlaceIds.size),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = viewModel::clearSelection) {
                            Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.dialog_cancel))
                        }
                    },
                    actions = {
                        IconButton(onClick = viewModel::selectAllVisible) {
                            Icon(Icons.Outlined.SelectAll, contentDescription = stringResource(R.string.batch_select_all))
                        }
                        IconButton(onClick = { showBatchMoveFolderDialog = true }) {
                            Icon(
                                Icons.AutoMirrored.Outlined.DriveFileMove,
                                contentDescription = stringResource(R.string.folder_move_places),
                            )
                        }
                        IconButton(onClick = {
                            val ids = uiState.selectedPlaceIds.toList()
                            viewModel.clearSelection()
                            onDataExchange(ids)
                        }) {
                            Icon(Icons.Outlined.FileDownload, contentDescription = stringResource(R.string.batch_export))
                        }
                        IconButton(onClick = { showBatchTagDialog = true }) {
                            Icon(Icons.AutoMirrored.Outlined.Label, contentDescription = stringResource(R.string.batch_add_tag))
                        }
                        IconButton(onClick = { showBatchDeleteConfirm = true }) {
                            Icon(
                                Icons.Outlined.Delete,
                                contentDescription = stringResource(R.string.batch_delete),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                )
            } else {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            if (totalCount > 0) {
                                Text(
                                    text = stringResource(R.string.places_count_format, totalCount),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = { onDataExchange(emptyList()) }) {
                            Icon(Icons.Outlined.FileDownload, contentDescription = stringResource(R.string.exchange_title))
                        }
                        IconButton(onClick = onCategoriesTags) {
                            Icon(Icons.AutoMirrored.Outlined.Label, contentDescription = stringResource(R.string.taxonomy_title))
                        }
                        IconButton(onClick = { viewModel.toggleTheme() }) {
                            Icon(themeIcon, contentDescription = stringResource(R.string.settings_theme_label))
                        }
                        IconButton(onClick = onSettings) {
                            Icon(Icons.Outlined.Settings, contentDescription = stringResource(R.string.nav_settings))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                )
            }
        },
        floatingActionButton = {
            if (!uiState.isSelectionMode) {
                FloatingActionButton(
                    onClick = { onAddPlace("", uiState.activeFolderIdForCreation) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add_place_title))
                }
            }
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
                    .padding(padding),
            ) {
                // Prominent One-Tap Offline GPS Capture Card
                QuickGpsCaptureCard(
                    gpsState = uiState.gpsState,
                    targetFolderName = if (uiState.activeFolderIdForCreation != null) openedFolderTitle else null,
                    isDark = isDark,
                    onCaptureClick = { triggerGpsCapture() },
                    onDismissStatus = viewModel::dismissGpsStatus,
                )

                // Top View Mode Toggle: Folders (default) vs All Places (by Country)
                ViewModeToggleBar(
                    viewMode = uiState.viewMode,
                    isDark = isDark,
                    onSelectMode = viewModel::setViewMode,
                    onCreateFolder = { showCreateFolderDialog = true },
                )

                val showingFolderRoot = uiState.viewMode == HomeViewMode.FOLDERS && uiState.openedFolderId == null

                if (showingFolderRoot) {
                    FolderRootList(
                        summaries = folderSummaries,
                        unfiledCount = unfiledCount,
                        isDark = isDark,
                        onOpenFolder = viewModel::openFolder,
                        onOpenUnfiled = { viewModel.openFolder(UNFILED_FOLDER_ID) },
                        onRenameFolder = { editingFolder = it },
                        onMoveUp = viewModel::moveFolderUp,
                        onMoveDown = viewModel::moveFolderDown,
                        onDeleteFolder = { deletingFolder = it },
                        onCreateFolder = { showCreateFolderDialog = true },
                    )
                } else {
                    if (openedFolderTitle != null) {
                        OpenedFolderBreadcrumb(
                            folderName = openedFolderTitle,
                            onBack = viewModel::closeOpenedFolder,
                        )
                    }

                    SearchBar(
                        query = uiState.searchQuery,
                        onQueryChange = viewModel::setSearchQuery,
                    )

                    CategoryFilterRow(
                        categories = allCategories,
                        selectedKeys = uiState.selectedCategoryKeys,
                        onToggle = viewModel::toggleCategory,
                        onMoreFilters = { showMoreFilters = true },
                        isDark = isDark,
                    )

                    if (allTags.isNotEmpty()) {
                        TagFilterRow(
                            tags = allTags,
                            selectedTags = uiState.selectedTags,
                            onToggle = viewModel::toggleTagFilter,
                            isDark = isDark,
                        )
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
                        if (sections.isEmpty()) {
                            EmptyState(
                                hasFilters = uiState.searchQuery.isNotBlank() ||
                                    uiState.selectedCategoryKeys.isNotEmpty() ||
                                    uiState.selectedTags.isNotEmpty(),
                                searchQuery = uiState.searchQuery,
                                onAddPlace = { q -> onAddPlace(q, uiState.activeFolderIdForCreation) },
                            )
                        } else {
                            CountryGroupedList(
                                sections = sections,
                                categories = allCategories,
                                selectedIds = uiState.selectedPlaceIds,
                                isSelectionMode = uiState.isSelectionMode,
                                onPlaceClick = { placeId ->
                                    if (uiState.isSelectionMode) {
                                        viewModel.toggleSelection(placeId)
                                    } else {
                                        onPlaceDetail(placeId)
                                    }
                                },
                                onPlaceLongClick = { placeId ->
                                    viewModel.toggleSelection(placeId)
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showMoreFilters) {
        MoreFiltersSheet(
            categories = allCategories,
            selectedKeys = uiState.selectedCategoryKeys,
            showVisited = uiState.showVisited,
            onToggleCategory = viewModel::toggleCategory,
            onShowVisitedChange = viewModel::setShowVisited,
            onDismiss = { showMoreFilters = false },
        )
    }

    if (showCreateFolderDialog) {
        FolderEditorDialog(
            title = stringResource(R.string.folder_create_title),
            initialName = "",
            initialDescription = "",
            onDismiss = { showCreateFolderDialog = false },
            onConfirm = { name, desc ->
                viewModel.createFolder(name, desc)
                showCreateFolderDialog = false
            },
        )
    }

    editingFolder?.let { folder ->
        FolderEditorDialog(
            title = stringResource(R.string.folder_rename_title),
            initialName = folder.name,
            initialDescription = folder.description,
            onDismiss = { editingFolder = null },
            onConfirm = { name, desc ->
                viewModel.renameFolder(folder.id, name, desc)
                editingFolder = null
            },
        )
    }

    deletingFolder?.let { folder ->
        AlertDialog(
            onDismissRequest = { deletingFolder = null },
            title = { Text(stringResource(R.string.folder_delete_confirm_title, folder.name)) },
            text = { Text(stringResource(R.string.folder_delete_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteFolder(folder.id)
                    deletingFolder = null
                }) {
                    Text(stringResource(R.string.place_detail_confirm_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingFolder = null }) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            },
        )
    }

    if (showBatchMoveFolderDialog) {
        AlertDialog(
            onDismissRequest = { showBatchMoveFolderDialog = false },
            title = { Text(stringResource(R.string.folder_move_places)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            viewModel.moveSelectedPlacesToFolder(null)
                            showBatchMoveFolderDialog = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.folder_unfiled))
                    }
                    allFolders.forEach { folder ->
                        OutlinedButton(
                            onClick = {
                                viewModel.moveSelectedPlacesToFolder(folder.id)
                                showBatchMoveFolderDialog = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(folder.name)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBatchMoveFolderDialog = false }) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            },
        )
    }

    if (showBatchDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showBatchDeleteConfirm = false },
            title = { Text(stringResource(R.string.batch_delete_confirm_title, uiState.selectedPlaceIds.size)) },
            text = { Text(stringResource(R.string.place_detail_delete_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    showBatchDeleteConfirm = false
                    viewModel.deleteSelectedPlaces()
                }) {
                    Text(stringResource(R.string.place_detail_confirm_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBatchDeleteConfirm = false }) {
                    Text(stringResource(R.string.place_detail_cancel))
                }
            },
        )
    }

    if (showBatchTagDialog) {
        var tagInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBatchTagDialog = false },
            title = { Text(stringResource(R.string.batch_add_tag)) },
            text = {
                OutlinedTextField(
                    value = tagInput,
                    onValueChange = { tagInput = it },
                    placeholder = { Text(stringResource(R.string.taxonomy_new_tag_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = tagInput.isNotBlank(),
                    onClick = {
                        viewModel.addTagToSelectedPlaces(tagInput)
                        showBatchTagDialog = false
                    },
                ) {
                    Text(stringResource(R.string.dialog_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showBatchTagDialog = false }) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            },
        )
    }
}

@Composable
private fun ViewModeToggleBar(
    viewMode: HomeViewMode,
    isDark: Boolean,
    onSelectMode: (HomeViewMode) -> Unit,
    onCreateFolder: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(36.dp)
                .geoVaultChip(isDark = isDark, selected = viewMode == HomeViewMode.FOLDERS)
                .clip(RoundedCornerShape(50))
                .clickable { onSelectMode(HomeViewMode.FOLDERS) }
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Outlined.Folder,
                contentDescription = null,
                tint = if (viewMode == HomeViewMode.FOLDERS) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.home_mode_folders),
                style = MaterialTheme.typography.labelMedium,
                color = if (viewMode == HomeViewMode.FOLDERS) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .height(36.dp)
                .geoVaultChip(isDark = isDark, selected = viewMode == HomeViewMode.ALL_PLACES)
                .clip(RoundedCornerShape(50))
                .clickable { onSelectMode(HomeViewMode.ALL_PLACES) }
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Outlined.Public,
                contentDescription = null,
                tint = if (viewMode == HomeViewMode.ALL_PLACES) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.home_mode_all_places),
                style = MaterialTheme.typography.labelMedium,
                color = if (viewMode == HomeViewMode.ALL_PLACES) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (viewMode == HomeViewMode.FOLDERS) {
            IconButton(
                onClick = onCreateFolder,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    Icons.Outlined.CreateNewFolder,
                    contentDescription = stringResource(R.string.folder_create_title),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun OpenedFolderBreadcrumb(
    folderName: String,
    onBack: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onBack)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.AutoMirrored.Outlined.ArrowBack,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Icon(
            Icons.Outlined.FolderOpen,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = folderName,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FolderRootList(
    summaries: List<FolderSummary>,
    unfiledCount: Int,
    isDark: Boolean,
    onOpenFolder: (String) -> Unit,
    onOpenUnfiled: () -> Unit,
    onRenameFolder: (Folder) -> Unit,
    onMoveUp: (String) -> Unit,
    onMoveDown: (String) -> Unit,
    onDeleteFolder: (Folder) -> Unit,
    onCreateFolder: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (summaries.isEmpty() && unfiledCount == 0) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stringResource(R.string.folder_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.folder_empty_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                        OutlinedButton(
                            onClick = onCreateFolder,
                            modifier = Modifier.padding(top = 16.dp),
                        ) {
                            Icon(Icons.Outlined.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.folder_create_title))
                        }
                    }
                }
            }
        }

        itemsIndexed(summaries, key = { _, s -> s.folder.id }) { index, summary ->
            var menuExpanded by remember { mutableStateOf(false) }
            Surface(
                onClick = { onOpenFolder(summary.folder.id) },
                shape = RoundedCornerShape(16.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .geoVaultCard(isDark, cornerRadius = 16.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Outlined.Folder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = summary.folder.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val sub = if (summary.folder.description.isNotBlank()) {
                            "${stringResource(R.string.places_count_format, summary.placeCount)} · ${summary.folder.description}"
                        } else {
                            stringResource(R.string.places_count_format, summary.placeCount)
                        }
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(
                                Icons.Outlined.MoreVert,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.folder_rename_action)) },
                                onClick = {
                                    menuExpanded = false
                                    onRenameFolder(summary.folder)
                                },
                            )
                            if (index > 0) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.taxonomy_move_up)) },
                                    onClick = {
                                        menuExpanded = false
                                        onMoveUp(summary.folder.id)
                                    },
                                )
                            }
                            if (index < summaries.lastIndex) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.taxonomy_move_down)) },
                                    onClick = {
                                        menuExpanded = false
                                        onMoveDown(summary.folder.id)
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.place_detail_confirm_delete), color = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    menuExpanded = false
                                    onDeleteFolder(summary.folder)
                                },
                            )
                        }
                    }
                }
            }
        }

        if (unfiledCount > 0) {
            item(key = UNFILED_FOLDER_ID) {
                Surface(
                    onClick = onOpenUnfiled,
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .geoVaultCard(isDark, cornerRadius = 16.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Outlined.FolderOpen,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.folder_unfiled),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.places_count_format, unfiledCount),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderEditorDialog(
    title: String,
    initialName: String,
    initialDescription: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    var description by remember(initialDescription) { mutableStateOf(initialDescription) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.folder_name_label)) },
                    placeholder = { Text(stringResource(R.string.folder_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.folder_desc_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = { onConfirm(name, description) },
            ) {
                Text(stringResource(R.string.dialog_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.dialog_cancel))
            }
        },
    )
}

@Composable
private fun QuickGpsCaptureCard(
    gpsState: GpsCaptureState,
    targetFolderName: String?,
    isDark: Boolean,
    onCaptureClick: () -> Unit,
    onDismissStatus: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .geoVaultCardElevated(isDark = isDark, cornerRadius = 18.dp)
            .clickable(enabled = gpsState !is GpsCaptureState.Capturing, onClick = onCaptureClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            if (gpsState is GpsCaptureState.Capturing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.MyLocation,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = when (gpsState) {
                    is GpsCaptureState.Capturing -> stringResource(R.string.gps_capturing_title)
                    is GpsCaptureState.Saved -> stringResource(R.string.gps_saved_title, gpsState.placeName)
                    else -> if (targetFolderName != null) {
                        stringResource(R.string.gps_quick_save_in_folder, targetFolderName)
                    } else {
                        stringResource(R.string.gps_quick_save_title)
                    }
                },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = when (gpsState) {
                is GpsCaptureState.Capturing -> stringResource(R.string.gps_capturing_subtitle)
                is GpsCaptureState.Saved -> {
                    val acc = gpsState.location.accuracyMeters?.let { " ±${it.toInt()}m" }.orEmpty()
                    val alt = gpsState.location.altitude?.let { " · ${it.toInt()}m" }.orEmpty()
                    String.format(Locale.US, "%.5f, %.5f%s%s", gpsState.location.latitude, gpsState.location.longitude, acc, alt)
                }
                is GpsCaptureState.PermissionRequired -> stringResource(R.string.gps_permission_needed)
                is GpsCaptureState.ProvidersDisabled -> stringResource(R.string.gps_disabled_error)
                is GpsCaptureState.Timeout -> stringResource(R.string.gps_timeout_error)
                is GpsCaptureState.Error -> gpsState.message
                is GpsCaptureState.Idle -> stringResource(R.string.gps_quick_save_subtitle)
            }
            val subColor = when (gpsState) {
                is GpsCaptureState.PermissionRequired,
                is GpsCaptureState.ProvidersDisabled,
                is GpsCaptureState.Timeout,
                is GpsCaptureState.Error,
                -> MaterialTheme.colorScheme.error
                is GpsCaptureState.Saved -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = subColor,
            )
        }

        if (gpsState !is GpsCaptureState.Idle && gpsState !is GpsCaptureState.Capturing) {
            IconButton(onClick = onDismissStatus, modifier = Modifier.size(28.dp)) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun TagFilterRow(
    tags: List<Tag>,
    selectedTags: Set<String>,
    onToggle: (String) -> Unit,
    isDark: Boolean,
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(tags, key = { it.id }) { tag ->
            val selected = tag.name in selectedTags
            Row(
                modifier = Modifier
                    .height(32.dp)
                    .geoVaultChip(isDark = isDark, selected = selected)
                    .clip(RoundedCornerShape(50))
                    .clickableNoIndication { onToggle(tag.name) }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "#${tag.name}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SearchBar(query: String, onQueryChange: (String) -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .height(44.dp)
            .geoVaultPillBackground(),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Outlined.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.places_search_placeholder),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                    modifier = Modifier.fillMaxWidth(),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                )
            }
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(28.dp)) {
                    Icon(
                        Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.places_search_clear),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun Modifier.geoVaultPillBackground(): Modifier {
    val isDark = LocalIsDark.current
    return this.then(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (isDark) Color.White.copy(alpha = 0.06f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            )
    )
}

@Composable
private fun CategoryFilterRow(
    categories: List<Category>,
    selectedKeys: Set<String>,
    onToggle: (String) -> Unit,
    onMoreFilters: () -> Unit,
    isDark: Boolean,
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            FilterIconChip(
                icon = Icons.Outlined.FilterList,
                selected = false,
                isDark = isDark,
                onClick = onMoreFilters,
                contentDescription = stringResource(R.string.places_more_filters),
            )
        }
        items(categories, key = { it.id }) { category ->
            CategoryChip(
                category = category,
                selected = category.storageKey in selectedKeys,
                isDark = isDark,
                onClick = { onToggle(category.storageKey) },
            )
        }
    }
}

@Composable
private fun FilterIconChip(
    icon: ImageVector,
    selected: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
    contentDescription: String,
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(50))
            .geoVaultChip(isDark = isDark, selected = selected)
            .clickableNoIndication(onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun CategoryChip(
    category: Category,
    selected: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
) {
    val accent = categoryAccentColorForKey(category.storageKey)
    Row(
        modifier = Modifier
            .height(36.dp)
            .geoVaultChip(isDark = isDark, selected = selected)
            .clip(RoundedCornerShape(50))
            .clickableNoIndication(onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = categoryIconForKey(category.storageKey),
            contentDescription = null,
            tint = if (selected) MaterialTheme.colorScheme.primary else accent,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = categoryDisplayName(category),
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Modifier.clickableNoIndication(onClick: () -> Unit): Modifier {
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    return this.clickable(
        interactionSource = interactionSource,
        indication = null,
        onClick = onClick,
    )
}

private sealed class ListRow {
    data class Header(val country: String) : ListRow()
    data class Item(val place: DomainPlace) : ListRow()
    data class VisitedLabel(val country: String) : ListRow()
}

@Composable
private fun CountryGroupedList(
    sections: List<CountrySection>,
    categories: List<Category>,
    selectedIds: Set<String>,
    isSelectionMode: Boolean,
    onPlaceClick: (String) -> Unit,
    onPlaceLongClick: (String) -> Unit,
) {
    val rows = remember(sections) {
        buildList {
            for (section in sections) {
                add(ListRow.Header(section.country))
                section.activePlaces.forEach { add(ListRow.Item(it)) }
                if (section.visitedPlaces.isNotEmpty()) {
                    add(ListRow.VisitedLabel(section.country))
                    section.visitedPlaces.forEach { add(ListRow.Item(it)) }
                }
            }
        }
    }

    val countryToIndex = remember(rows) {
        val map = linkedMapOf<String, Int>()
        rows.forEachIndexed { index, row ->
            if (row is ListRow.Header) map.putIfAbsent(row.country, index)
        }
        map
    }

    val letters = remember(countryToIndex) {
        countryToIndex.keys
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .distinct()
            .sorted()
    }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    Row(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(rows.size) { index ->
                when (val row = rows[index]) {
                    is ListRow.Header -> CountryHeader(country = row.country)
                    is ListRow.VisitedLabel -> VisitedSectionLabel()
                    is ListRow.Item -> PlaceListItem(
                        place = row.place,
                        categoryLabel = resolveCategoryDisplayName(row.place.categoryKey, categories),
                        selected = row.place.id in selectedIds,
                        onClick = { onPlaceClick(row.place.id) },
                        onLongClick = { onPlaceLongClick(row.place.id) },
                        modifier = if (row.place.visited && !isSelectionMode) Modifier.alpha(0.5f) else Modifier,
                    )
                }
            }
        }

        if (letters.size > 1) {
            AlphabetSidebar(
                letters = letters,
                onLetterSelected = { letter ->
                    val targetCountry = countryToIndex.keys.firstOrNull {
                        it.firstOrNull()?.uppercaseChar() == letter
                    }
                    val targetIndex = targetCountry?.let { countryToIndex[it] }
                    if (targetIndex != null) {
                        coroutineScope.launch {
                            listState.animateScrollToItem(targetIndex)
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun CountryHeader(country: String) {
    Text(
        text = country,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
    )
}

@Composable
private fun VisitedSectionLabel() {
    Text(
        text = stringResource(R.string.places_visited_section_label),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
    )
}

@Composable
private fun AlphabetSidebar(
    letters: List<Char>,
    onLetterSelected: (Char) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .padding(end = 4.dp, top = 8.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        letters.forEach { letter ->
            Text(
                text = letter.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .clickableNoIndication { onLetterSelected(letter) },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MoreFiltersSheet(
    categories: List<Category>,
    selectedKeys: Set<String>,
    showVisited: Boolean,
    onToggleCategory: (String) -> Unit,
    onShowVisitedChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = stringResource(R.string.places_more_filters),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Spacer(Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.add_place_category_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            categories.forEach { category ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickableNoIndication { onToggleCategory(category.storageKey) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = category.storageKey in selectedKeys,
                        onCheckedChange = { onToggleCategory(category.storageKey) },
                    )
                    Icon(
                        imageVector = categoryIconForKey(category.storageKey),
                        contentDescription = null,
                        tint = categoryAccentColorForKey(category.storageKey),
                        modifier = Modifier
                            .size(18.dp)
                            .padding(horizontal = 4.dp),
                    )
                    Text(
                        text = categoryDisplayName(category),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.places_show_visited),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Switch(
                    checked = showVisited,
                    onCheckedChange = onShowVisitedChange,
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun EmptyState(hasFilters: Boolean, searchQuery: String, onAddPlace: (String) -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (hasFilters) stringResource(R.string.places_empty_filtered_title) else stringResource(R.string.places_empty_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (hasFilters) stringResource(R.string.places_empty_filtered_subtitle) else stringResource(R.string.places_empty_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
            if (searchQuery.isNotBlank()) {
                Button(
                    onClick = { onAddPlace(searchQuery) },
                    modifier = Modifier.padding(top = 20.dp),
                ) {
                    Text(stringResource(R.string.places_search_add_new, searchQuery))
                }
            }
        }
    }
}
