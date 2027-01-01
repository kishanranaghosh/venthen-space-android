package dev.venthen.space.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class FileDto(
    val id: String,
    val name: String,
    val size: Long = 0L,
    val type: String = "application/octet-stream",
    val isFolder: Boolean = false,
    val parentId: String? = null,
    val isStarred: Boolean = false,
    val isTrash: Boolean = false,
    val fileUrl: String? = null,
    val thumbnailUrl: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null
)

@Serializable
data class CreateFolderRequest(
    val name: String,
    val parentId: String? = null
)

@Serializable
data class CreateFolderResponse(
    val success: Boolean = true,
    val folder: FileDto
)

@Serializable
data class DeleteFileResponse(
    val success: Boolean = true,
    val id: String? = null
)

@Serializable
data class EmptyTrashResponse(
    val success: Boolean = true,
    val deleted: Int = 0
)

@Serializable
data class ApiKeyDto(
    val id: String,
    val name: String,
    val isActive: Boolean = true,
    val expiredAt: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null
)

@Serializable
data class ApiKeyListResponse(
    val data: List<ApiKeyDto> = emptyList()
)

@Serializable
data class CreatedApiKeyDto(
    val id: String,
    val name: String,
    val apiKey: String,
    val isActive: Boolean = true,
    val expiredAt: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null
)

@Serializable
data class DeleteApiKeyResponse(
    val message: String? = null,
    val key: List<DeletedKeySummaryDto> = emptyList()
)

@Serializable
data class DeletedKeySummaryDto(
    val id: String,
    val name: String
)

@Serializable
data class ErrorResponseDto(
    val error: String? = null,
    val message: String? = null
)
