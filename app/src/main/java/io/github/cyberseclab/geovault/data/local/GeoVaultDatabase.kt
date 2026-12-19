package io.github.cyberseclab.geovault.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import io.github.cyberseclab.geovault.data.local.dao.CategoryDao
import io.github.cyberseclab.geovault.data.local.dao.FolderDao
import io.github.cyberseclab.geovault.data.local.dao.PlaceDao
import io.github.cyberseclab.geovault.data.local.dao.TagDao
import io.github.cyberseclab.geovault.data.local.dao.VisitDao
import io.github.cyberseclab.geovault.data.local.entity.CategoryEntity
import io.github.cyberseclab.geovault.data.local.entity.FolderEntity
import io.github.cyberseclab.geovault.data.local.entity.PlaceEntity
import io.github.cyberseclab.geovault.data.local.entity.PlaceTagCrossRef
import io.github.cyberseclab.geovault.data.local.entity.TagEntity
import io.github.cyberseclab.geovault.data.local.entity.VisitEntity

@Database(
    entities = [
        PlaceEntity::class,
        VisitEntity::class,
        CategoryEntity::class,
        TagEntity::class,
        PlaceTagCrossRef::class,
        FolderEntity::class,
    ],
    version = 8,
    exportSchema = true,
)
abstract class GeoVaultDatabase : RoomDatabase() {
    abstract fun placeDao(): PlaceDao
    abstract fun visitDao(): VisitDao
    abstract fun categoryDao(): CategoryDao
    abstract fun tagDao(): TagDao
    abstract fun folderDao(): FolderDao

    companion object {
        const val DATABASE_NAME = "geovault.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE places ADD COLUMN country TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE places ADD COLUMN visited INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE places ADD COLUMN notificationsMuted INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE places ADD COLUMN photoPath TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE places ADD COLUMN geofenceRadiusMeters INTEGER DEFAULT NULL")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE places ADD COLUMN snoozedUntil INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE places ADD COLUMN snoozedUntilExit INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS visits (
                        id TEXT NOT NULL PRIMARY KEY,
                        placeId TEXT NOT NULL,
                        visitedAt INTEGER NOT NULL,
                        note TEXT NOT NULL DEFAULT '',
                        photoPaths TEXT NOT NULL DEFAULT '[]',
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        deleted INTEGER NOT NULL DEFAULT 0,
                        FOREIGN KEY (placeId) REFERENCES places(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_visits_placeId ON visits(placeId)")
            }
        }

        /**
         * GeoVault v7 migration:
         * - Extends `places` with altitude, accuracyMeters, coordinateSystem,
         *   originalLatitude, originalLongitude, city, source, privacyLevel, capturedAt.
         * - Adds `categories`, `tags`, and `place_tags` tables.
         * Strictly non-destructive: all existing places and visits are preserved.
         */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE places ADD COLUMN altitude REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE places ADD COLUMN accuracyMeters REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE places ADD COLUMN coordinateSystem TEXT NOT NULL DEFAULT 'WGS-84'")
                db.execSQL("ALTER TABLE places ADD COLUMN originalLatitude REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE places ADD COLUMN originalLongitude REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE places ADD COLUMN city TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE places ADD COLUMN source TEXT NOT NULL DEFAULT 'manual'")
                db.execSQL("ALTER TABLE places ADD COLUMN privacyLevel TEXT NOT NULL DEFAULT 'normal'")
                db.execSQL("ALTER TABLE places ADD COLUMN capturedAt INTEGER DEFAULT NULL")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS categories (
                        id TEXT NOT NULL PRIMARY KEY,
                        storageKey TEXT NOT NULL,
                        name TEXT NOT NULL,
                        iconName TEXT NOT NULL DEFAULT 'place',
                        isBuiltIn INTEGER NOT NULL DEFAULT 0,
                        sortOrder INTEGER NOT NULL DEFAULT 100,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_categories_storageKey ON categories(storageKey)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS tags (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_tags_name ON tags(name)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS place_tags (
                        placeId TEXT NOT NULL,
                        tagId TEXT NOT NULL,
                        PRIMARY KEY(placeId, tagId),
                        FOREIGN KEY (placeId) REFERENCES places(id) ON DELETE CASCADE,
                        FOREIGN KEY (tagId) REFERENCES tags(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_place_tags_placeId ON place_tags(placeId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_place_tags_tagId ON place_tags(tagId)")
            }
        }

        /**
         * GeoVault v8 migration:
         * - Adds `folders` table for trip/topic folder organization.
         * - Adds nullable `folderId` column to `places` (null = Unfiled).
         * Strictly non-destructive: all existing places, visits, categories, and tags are preserved.
         */
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS folders (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        description TEXT NOT NULL DEFAULT '',
                        sortOrder INTEGER NOT NULL DEFAULT 0,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("ALTER TABLE places ADD COLUMN folderId TEXT DEFAULT NULL")
            }
        }
    }
}
