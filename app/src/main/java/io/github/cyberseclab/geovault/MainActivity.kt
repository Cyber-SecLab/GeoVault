package io.github.cyberseclab.geovault

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.cyberseclab.geovault.domain.model.PlaceSource
import io.github.cyberseclab.geovault.domain.util.LocationLinkParser
import io.github.cyberseclab.geovault.domain.util.ParsedSharedLocation
import io.github.cyberseclab.geovault.ui.navigation.GeoVaultRoute
import io.github.cyberseclab.geovault.ui.screens.add.AddPlaceScreen
import io.github.cyberseclab.geovault.ui.screens.applock.AppLockScreen
import io.github.cyberseclab.geovault.ui.screens.backup.BackupRestoreScreen
import io.github.cyberseclab.geovault.ui.screens.detail.PlaceDetailScreen
import io.github.cyberseclab.geovault.ui.screens.edit.EditPlaceScreen
import io.github.cyberseclab.geovault.ui.screens.exchange.DataExchangeScreen
import io.github.cyberseclab.geovault.ui.screens.list.PlacesScreen
import io.github.cyberseclab.geovault.ui.screens.settings.SettingsScreen
import io.github.cyberseclab.geovault.ui.screens.taxonomy.CategoriesTagsScreen
import io.github.cyberseclab.geovault.ui.theme.DisplayPreferencesRepository
import io.github.cyberseclab.geovault.ui.theme.GeoVaultTheme
import io.github.cyberseclab.geovault.ui.theme.ThemeMode
import io.github.cyberseclab.geovault.ui.theme.textSizeMultiplier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

// BiometricPrompt requires a FragmentActivity, not a plain ComponentActivity.
@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    private val pendingSharedLocation = MutableStateFlow<ParsedSharedLocation?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            val rootViewModel: RootViewModel = hiltViewModel()
            val state by rootViewModel.uiState.collectAsState()

            val themeMode = when (state.themeMode) {
                "light" -> ThemeMode.LIGHT
                "dark" -> ThemeMode.DARK
                else -> ThemeMode.SYSTEM
            }
            val textScale = textSizeMultiplier(state.textSize)

            GeoVaultTheme(
                themeMode = themeMode,
                textScale = textScale,
                useCustomFont = state.useCustomFont,
            ) {
                if (state.isReady) {
                    GeoVaultNavHost(
                        pendingSharedLocation = pendingSharedLocation.asStateFlow(),
                        onSharedLocationConsumed = { pendingSharedLocation.value = null },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val raw = when (intent.action) {
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            Intent.ACTION_VIEW -> intent.dataString
            else -> null
        } ?: return

        val parsed = LocationLinkParser.parse(raw)
        if (parsed != null) {
            pendingSharedLocation.value = parsed
        }
    }
}

@Composable
private fun GeoVaultNavHost(
    pendingSharedLocation: StateFlow<ParsedSharedLocation?>,
    onSharedLocationConsumed: () -> Unit,
) {
    val navController = rememberNavController()
    val shared by pendingSharedLocation.collectAsState()

    NavHost(
        navController = navController,
        startDestination = GeoVaultRoute.AppLock.route,
        modifier = Modifier.fillMaxSize(),
    ) {
        composable(GeoVaultRoute.AppLock.route) {
            AppLockScreen(
                onUnlocked = {
                    navController.navigate(GeoVaultRoute.Places.route) {
                        popUpTo(GeoVaultRoute.AppLock.route) { inclusive = true }
                    }
                },
            )
        }
        composable(GeoVaultRoute.Places.route) {
            LaunchedEffect(shared) {
                val incoming = shared ?: return@LaunchedEffect
                onSharedLocationConsumed()
                navController.navigate(
                    GeoVaultRoute.AddPlace.createRoute(
                        initialQuery = incoming.name,
                        lat = incoming.latitude,
                        lon = incoming.longitude,
                        crs = incoming.coordinateSystem.storageKey,
                        source = PlaceSource.SHARE,
                    )
                )
            }

            PlacesScreen(
                onAddPlace = { query, folderId ->
                    navController.navigate(GeoVaultRoute.AddPlace.createRoute(initialQuery = query, folderId = folderId))
                },
                onPlaceDetail = { placeId -> navController.navigate(GeoVaultRoute.PlaceDetail.createRoute(placeId)) },
                onEditPlace = { placeId -> navController.navigate(GeoVaultRoute.EditPlace.createRoute(placeId)) },
                onCategoriesTags = { navController.navigate(GeoVaultRoute.CategoriesTags.route) },
                onDataExchange = { ids -> navController.navigate(GeoVaultRoute.DataExchange.createRoute(ids)) },
                onSettings = { navController.navigate(GeoVaultRoute.Settings.route) },
            )
        }
        composable(
            route = GeoVaultRoute.PlaceDetail.route,
            arguments = listOf(navArgument(GeoVaultRoute.PLACE_ID_ARG) {
                type = NavType.StringType
            }),
        ) {
            PlaceDetailScreen(
                onBack = { navController.popBackStack() },
                onEdit = { placeId -> navController.navigate(GeoVaultRoute.EditPlace.createRoute(placeId)) },
                onDeleted = { navController.popBackStack() },
            )
        }
        composable(
            route = GeoVaultRoute.AddPlace.route,
            arguments = listOf(
                navArgument(GeoVaultRoute.INITIAL_QUERY_ARG) {
                    type = NavType.StringType
                    defaultValue = ""
                },
                navArgument(GeoVaultRoute.PREFILL_LAT_ARG) {
                    type = NavType.StringType
                    defaultValue = ""
                },
                navArgument(GeoVaultRoute.PREFILL_LON_ARG) {
                    type = NavType.StringType
                    defaultValue = ""
                },
                navArgument(GeoVaultRoute.PREFILL_CRS_ARG) {
                    type = NavType.StringType
                    defaultValue = "WGS-84"
                },
                navArgument(GeoVaultRoute.PREFILL_SOURCE_ARG) {
                    type = NavType.StringType
                    defaultValue = "manual"
                },
                navArgument(GeoVaultRoute.PREFILL_FOLDER_ARG) {
                    type = NavType.StringType
                    defaultValue = ""
                },
            ),
        ) {
            AddPlaceScreen(
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
            )
        }
        composable(
            route = GeoVaultRoute.EditPlace.route,
            arguments = listOf(navArgument(GeoVaultRoute.PLACE_ID_ARG) {
                type = NavType.StringType
            }),
        ) {
            EditPlaceScreen(
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
            )
        }
        composable(GeoVaultRoute.CategoriesTags.route) {
            CategoriesTagsScreen(
                onBack = { navController.popBackStack() },
            )
        }
        composable(
            route = GeoVaultRoute.DataExchange.route,
            arguments = listOf(navArgument(GeoVaultRoute.PLACE_IDS_ARG) {
                type = NavType.StringType
                defaultValue = ""
            }),
        ) {
            DataExchangeScreen(
                onBack = { navController.popBackStack() },
            )
        }
        composable(GeoVaultRoute.BackupRestore.route) {
            BackupRestoreScreen(
                onBack = { navController.popBackStack() },
            )
        }
        composable(GeoVaultRoute.Settings.route) {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onOpenDataExchange = { navController.navigate(GeoVaultRoute.DataExchange.createRoute()) },
                onOpenBackupRestore = { navController.navigate(GeoVaultRoute.BackupRestore.route) },
            )
        }
    }
}

data class RootUiState(
    val themeMode: String = "system",
    val textSize: String = "default",
    val useCustomFont: Boolean = false,
    val isReady: Boolean = false,
)

@HiltViewModel
class RootViewModel @Inject constructor(
    displayPrefs: DisplayPreferencesRepository,
) : ViewModel() {

    val uiState = displayPrefs.preferences.map { display ->
        RootUiState(
            themeMode = display.themeMode,
            textSize = display.textSize,
            useCustomFont = display.useCustomFont,
            isReady = true,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, RootUiState())
}
