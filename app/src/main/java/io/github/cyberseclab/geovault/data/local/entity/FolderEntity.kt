package io.github.cyberseclab.geovault.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * User-defined folder for grouping saved places by trip, project, or theme
 * (e.g., "Japan 2026", "Work", "Favorites").
 *
 * Deleting a folder never deletes its places — member places simply have their
 * [PlaceEntity.folderId] reset to null ("Unfiled").
 */
@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val description: String = "",
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)
