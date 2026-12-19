package io.github.cyberseclab.geovault.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.cyberseclab.geovault.R
import io.github.cyberseclab.geovault.domain.model.Folder

@Composable
fun FolderPicker(
    folders: List<Folder>,
    selectedFolderId: String?,
    onSelect: (String?) -> Unit,
) {
    LazyRow(
        modifier = Modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(end = 4.dp),
    ) {
        item(key = "__unfiled__") {
            FilterChip(
                selected = selectedFolderId == null,
                onClick = { onSelect(null) },
                label = { Text(stringResource(R.string.folder_unfiled)) },
                leadingIcon = {
                    Icon(Icons.Outlined.FolderOff, contentDescription = null)
                },
            )
        }
        items(folders, key = { it.id }) { folder ->
            FilterChip(
                selected = selectedFolderId == folder.id,
                onClick = { onSelect(folder.id) },
                label = { Text(folder.name) },
                leadingIcon = {
                    Icon(Icons.Outlined.Folder, contentDescription = null)
                },
            )
        }
    }
}
