package dev.venthen.space.data.local

import dev.venthen.space.domain.model.SpaceItem

object FileEntityMapper {
    fun toDomain(
        entity: FileEntity,
        fileUrl: String? = null,
        thumbnailUrl: String? = null
    ): SpaceItem = SpaceItem(
        id = entity.id,
        name = entity.name,
        size = entity.size,
        mimeType = entity.mimeType,
        isFolder = entity.isFolder,
        parentId = entity.parentId,
        isStarred = entity.isStarred,
        isTrash = entity.isTrash,
        fileUrl = fileUrl,
        thumbnailUrl = thumbnailUrl,
        createdAtEpochMs = entity.createdAtEpochMs,
        updatedAtEpochMs = entity.updatedAtEpochMs
    )

    fun toEntity(ownerId: String, item: SpaceItem): FileEntity = FileEntity(
        ownerId = ownerId,
        id = item.id,
        name = item.name,
        parentId = item.parentId,
        mimeType = item.mimeType,
        size = item.size,
        isFolder = item.isFolder,
        isStarred = item.isStarred,
        isTrash = item.isTrash,
        createdAtEpochMs = item.createdAtEpochMs,
        updatedAtEpochMs = item.updatedAtEpochMs
    )
}
