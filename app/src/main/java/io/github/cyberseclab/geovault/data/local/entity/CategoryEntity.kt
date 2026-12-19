package io.github.cyberseclab.geovault.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "categories",
    indices = [Index(value = ["storageKey"], unique = true)],
)
data class CategoryEntity(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val storageKey: String,
    val name: String,
    val iconName: String = "place",
    val isBuiltIn: Boolean = false,
    val sortOrder: Int = 100,
    val createdAt: Long = System.currentTimeMillis(),
)
