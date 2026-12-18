package io.github.cyberseclab.geovault.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.github.cyberseclab.geovault.data.local.entity.PlaceTagCrossRef
import io.github.cyberseclab.geovault.data.local.entity.TagEntity
import kotlinx.coroutines.flow.Flow

data class PlaceTagRow(
    val placeId: String,
    val tagName: String,
)

@Dao
interface TagDao {
    @Query("SELECT * FROM tags ORDER BY name COLLATE NOCASE ASC")
    fun observeAllTags(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAllTags(): List<TagEntity>

    @Query("SELECT * FROM tags WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun findByNameIgnoreCase(name: String): TagEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTag(tag: TagEntity): Long

    @Query("DELETE FROM tags WHERE id = :tagId")
    suspend fun deleteTag(tagId: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlaceTag(crossRef: PlaceTagCrossRef)

    @Query("DELETE FROM place_tags WHERE placeId = :placeId")
    suspend fun clearTagsForPlace(placeId: String)

    @Query(
        """
        SELECT pt.placeId AS placeId, t.name AS tagName
        FROM place_tags pt
        INNER JOIN tags t ON pt.tagId = t.id
        ORDER BY t.name COLLATE NOCASE ASC
        """
    )
    fun observeAllPlaceTags(): Flow<List<PlaceTagRow>>

    @Query(
        """
        SELECT t.name
        FROM tags t
        INNER JOIN place_tags pt ON pt.tagId = t.id
        WHERE pt.placeId = :placeId
        ORDER BY t.name COLLATE NOCASE ASC
        """
    )
    suspend fun getTagNamesForPlace(placeId: String): List<String>
}
