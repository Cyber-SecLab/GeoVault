package io.github.cyberseclab.geovault.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import io.github.cyberseclab.geovault.di.SettingsDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Local app settings persisted in DataStore (app lock & backup history metadata).
 * Display preferences live in [io.github.cyberseclab.geovault.ui.theme.DisplayPreferencesRepository].
 */
@Singleton
class SettingsRepository @Inject constructor(
    @SettingsDataStore private val dataStore: DataStore<Preferences>,
) {
    private object Keys {
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val LAST_BACKUP_AT = longPreferencesKey("last_backup_at")
    }

    val appLockEnabled: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[Keys.APP_LOCK_ENABLED] ?: false
    }

    val lastBackupAt: Flow<Long?> = dataStore.data.map { prefs ->
        prefs[Keys.LAST_BACKUP_AT]
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.APP_LOCK_ENABLED] = enabled }
    }

    suspend fun setLastBackupAt(timestamp: Long) {
        dataStore.edit { prefs -> prefs[Keys.LAST_BACKUP_AT] = timestamp }
    }
}
