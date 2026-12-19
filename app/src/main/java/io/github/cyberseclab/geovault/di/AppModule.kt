package io.github.cyberseclab.geovault.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.cyberseclab.geovault.data.local.GeoVaultDatabase
import io.github.cyberseclab.geovault.data.local.dao.CategoryDao
import io.github.cyberseclab.geovault.data.local.dao.FolderDao
import io.github.cyberseclab.geovault.data.local.dao.PlaceDao
import io.github.cyberseclab.geovault.data.local.dao.TagDao
import io.github.cyberseclab.geovault.data.local.dao.VisitDao
import javax.inject.Singleton

private val Context.settingsDataStoreDelegate: DataStore<Preferences> by preferencesDataStore(name = "geovault_settings")

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    @SettingsDataStore
    fun provideSettingsDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        context.settingsDataStoreDelegate

    @Provides
    @Singleton
    fun provideGeoVaultDatabase(@ApplicationContext context: Context): GeoVaultDatabase =
        Room.databaseBuilder(context, GeoVaultDatabase::class.java, GeoVaultDatabase.DATABASE_NAME)
            .addMigrations(
                GeoVaultDatabase.MIGRATION_1_2,
                GeoVaultDatabase.MIGRATION_2_3,
                GeoVaultDatabase.MIGRATION_3_4,
                GeoVaultDatabase.MIGRATION_4_5,
                GeoVaultDatabase.MIGRATION_5_6,
                GeoVaultDatabase.MIGRATION_6_7,
                GeoVaultDatabase.MIGRATION_7_8,
            )
            .build()

    @Provides
    fun providePlaceDao(database: GeoVaultDatabase): PlaceDao = database.placeDao()

    @Provides
    @Singleton
    fun provideVisitDao(database: GeoVaultDatabase): VisitDao = database.visitDao()

    @Provides
    @Singleton
    fun provideCategoryDao(database: GeoVaultDatabase): CategoryDao = database.categoryDao()

    @Provides
    @Singleton
    fun provideTagDao(database: GeoVaultDatabase): TagDao = database.tagDao()

    @Provides
    @Singleton
    fun provideFolderDao(database: GeoVaultDatabase): FolderDao = database.folderDao()
}
