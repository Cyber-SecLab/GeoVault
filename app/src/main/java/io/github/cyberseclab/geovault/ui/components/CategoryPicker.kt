package io.github.cyberseclab.geovault.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.cyberseclab.geovault.domain.model.Category
import io.github.cyberseclab.geovault.ui.theme.categoryAccentColorForKey
import io.github.cyberseclab.geovault.ui.theme.categoryDisplayName
import io.github.cyberseclab.geovault.ui.theme.categoryIconForKey

@Composable
fun CategoryPicker(
    categories: List<Category>,
    selectedKey: String,
    onSelect: (String) -> Unit,
) {
    LazyRow(
        modifier = Modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(end = 4.dp),
    ) {
        items(categories, key = { it.id }) { category ->
            val isSelected = category.storageKey == selectedKey
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(category.storageKey) },
                label = { Text(categoryDisplayName(category)) },
                leadingIcon = {
                    Icon(
                        imageVector = categoryIconForKey(category.storageKey),
                        contentDescription = null,
                        tint = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            categoryAccentColorForKey(category.storageKey)
                        },
                    )
                },
            )
        }
    }
}
