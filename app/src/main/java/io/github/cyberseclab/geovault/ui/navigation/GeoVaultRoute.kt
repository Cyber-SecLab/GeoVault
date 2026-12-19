package io.github.cyberseclab.geovault.ui.navigation

import android.net.Uri

/**
 * Top-level navigation destinations for GeoVault.
 */
sealed class GeoVaultRoute(val route: String) {
    object AppLock : GeoVaultRoute("app_lock")
    object Places : GeoVaultRoute("places")
    object AddPlace : GeoVaultRoute(
        "add_place?$INITIAL_QUERY_ARG={$INITIAL_QUERY_ARG}" +
            "&$PREFILL_LAT_ARG={$PREFILL_LAT_ARG}" +
            "&$PREFILL_LON_ARG={$PREFILL_LON_ARG}" +
            "&$PREFILL_CRS_ARG={$PREFILL_CRS_ARG}" +
            "&$PREFILL_SOURCE_ARG={$PREFILL_SOURCE_ARG}" +
            "&$PREFILL_FOLDER_ARG={$PREFILL_FOLDER_ARG}"
    ) {
        fun createRoute(
            initialQuery: String = "",
            lat: Double? = null,
            lon: Double? = null,
            crs: String = "WGS-84",
            source: String = "manual",
            folderId: String? = null,
        ): String {
            val encodedQuery = Uri.encode(initialQuery)
            val latStr = lat?.toString().orEmpty()
            val lonStr = lon?.toString().orEmpty()
            val encodedCrs = Uri.encode(crs)
            val encodedSource = Uri.encode(source)
            val encodedFolder = Uri.encode(folderId.orEmpty())
            return "add_place?$INITIAL_QUERY_ARG=$encodedQuery" +
                "&$PREFILL_LAT_ARG=$latStr" +
                "&$PREFILL_LON_ARG=$lonStr" +
                "&$PREFILL_CRS_ARG=$encodedCrs" +
                "&$PREFILL_SOURCE_ARG=$encodedSource" +
                "&$PREFILL_FOLDER_ARG=$encodedFolder"
        }
    }
    object EditPlace : GeoVaultRoute("edit_place/{$PLACE_ID_ARG}") {
        fun createRoute(placeId: String) = "edit_place/$placeId"
    }
    object PlaceDetail : GeoVaultRoute("place_detail/{$PLACE_ID_ARG}") {
        fun createRoute(placeId: String) = "place_detail/$placeId"
    }
    object CategoriesTags : GeoVaultRoute("categories_tags")
    object DataExchange : GeoVaultRoute("data_exchange?$PLACE_IDS_ARG={$PLACE_IDS_ARG}") {
        fun createRoute(placeIds: Collection<String> = emptyList()): String {
            val encoded = Uri.encode(placeIds.joinToString(","))
            return "data_exchange?$PLACE_IDS_ARG=$encoded"
        }
    }
    object BackupRestore : GeoVaultRoute("backup_restore")
    object Settings : GeoVaultRoute("settings")

    companion object {
        const val PLACE_ID_ARG = "placeId"
        const val PLACE_IDS_ARG = "placeIds"
        const val INITIAL_QUERY_ARG = "initialQuery"
        const val PREFILL_LAT_ARG = "prefillLat"
        const val PREFILL_LON_ARG = "prefillLon"
        const val PREFILL_CRS_ARG = "prefillCrs"
        const val PREFILL_SOURCE_ARG = "prefillSource"
        const val PREFILL_FOLDER_ARG = "prefillFolder"
    }
}
