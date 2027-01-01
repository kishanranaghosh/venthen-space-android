package dev.venthen.space.domain.model

data class SpaceItem(
    val id: String,
    val name: String,
    val size: Long,
    val mimeType: String,
    val isFolder: Boolean,
    val parentId: String?,
    val isStarred: Boolean,
    val isTrash: Boolean,
    val fileUrl: String?,
    val thumbnailUrl: String?,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
) {
    val isImage: Boolean
        get() = !isFolder && mimeType.startsWith("image/", ignoreCase = true)

    val isPdf: Boolean
        get() = !isFolder && mimeType.equals("application/pdf", ignoreCase = true)
}

data class BreadcrumbItem(
    val folderId: String?,
    val title: String
)
