package dev.venthen.space.data.local

import androidx.room.Entity
import androidx.room.Index

@Entity(
    tableName = "space_items",
    primaryKeys = ["ownerId", "id"],
    indices = [
        Index(value = ["ownerId", "parentId"]),
        Index(value = ["ownerId", "isStarred", "isTrash"]),
        Index(value = ["ownerId", "isTrash"])
    ]
)
data class FileEntity(
    val ownerId: String,
    val id: String,
    val name: String,
    val parentId: String?,
    val mimeType: String,
    val size: Long,
    val isFolder: Boolean,
    val isStarred: Boolean,
    val isTrash: Boolean,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)
