package io.github.cyberseclab.geovault.ui.theme

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Camera
import androidx.compose.material.icons.outlined.Hotel
import androidx.compose.material.icons.outlined.LocalBar
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.Park
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import io.github.cyberseclab.geovault.R
import io.github.cyberseclab.geovault.domain.model.Category

/**
 * Built-in category keys for saved places. Custom user categories are stored
 * alongside these in the Room `categories` table.
 */
enum class PlaceCategory(val storageKey: String) {
    RESTAURANT("restaurant"),
    CAFE("cafe"),
    BAR("bar"),
    HOTEL("hotel"),
    ATTRACTION("attraction"),
    MUSEUM("museum"),
    PARK("park"),
    ACTIVITY("activity"),
    SHOP("shop");

    companion object {
        fun fromStorageKey(key: String): PlaceCategory =
            entries.firstOrNull { it.storageKey == key } ?: RESTAURANT

        fun findBuiltIn(key: String): PlaceCategory? =
            entries.firstOrNull { it.storageKey == key }
    }
}

fun PlaceCategory.labelRes(): Int = when (this) {
    PlaceCategory.RESTAURANT -> R.string.category_restaurant
    PlaceCategory.CAFE -> R.string.category_cafe
    PlaceCategory.BAR -> R.string.category_bar
    PlaceCategory.HOTEL -> R.string.category_hotel
    PlaceCategory.ATTRACTION -> R.string.category_attraction
    PlaceCategory.MUSEUM -> R.string.category_museum
    PlaceCategory.PARK -> R.string.category_park
    PlaceCategory.ACTIVITY -> R.string.category_activity
    PlaceCategory.SHOP -> R.string.category_shop
}

fun PlaceCategory.icon(): ImageVector = when (this) {
    PlaceCategory.RESTAURANT -> Icons.Outlined.Restaurant
    PlaceCategory.CAFE -> Icons.Outlined.LocalCafe
    PlaceCategory.BAR -> Icons.Outlined.LocalBar
    PlaceCategory.HOTEL -> Icons.Outlined.Hotel
    PlaceCategory.ATTRACTION -> Icons.Outlined.Camera
    PlaceCategory.MUSEUM -> Icons.Outlined.AccountBalance
    PlaceCategory.PARK -> Icons.Outlined.Park
    PlaceCategory.ACTIVITY -> Icons.AutoMirrored.Outlined.DirectionsWalk
    PlaceCategory.SHOP -> Icons.Outlined.ShoppingBag
}

fun categoryIconForKey(storageKey: String): ImageVector =
    PlaceCategory.findBuiltIn(storageKey)?.icon() ?: Icons.Outlined.Place

@Composable
fun categoryAccentColorForKey(storageKey: String): Color {
    val builtIn = PlaceCategory.findBuiltIn(storageKey)
    return if (builtIn != null) categoryColor(builtIn) else MaterialTheme.colorScheme.primary
}

@Composable
fun categoryDisplayName(category: Category): String {
    val builtIn = if (category.isBuiltIn) PlaceCategory.findBuiltIn(category.storageKey) else null
    return if (builtIn != null) stringResource(builtIn.labelRes()) else category.name
}

@Composable
fun resolveCategoryDisplayName(storageKey: String, categories: List<Category>): String {
    val match = categories.firstOrNull { it.storageKey == storageKey }
    if (match != null) return categoryDisplayName(match)
    val builtIn = PlaceCategory.findBuiltIn(storageKey)
    return if (builtIn != null) stringResource(builtIn.labelRes()) else storageKey
}
