package dev.venthen.space.domain.repository

import dev.venthen.space.domain.model.SpaceItem
import dev.venthen.space.domain.model.SpaceResult
import dev.venthen.space.domain.model.UploadCandidate
import kotlinx.coroutines.flow.Flow

interface FileRepository {
    fun observeFolderContents(parentId: String?): Flow<List<SpaceItem>>
    fun observeStarredFiles(): Flow<List<SpaceItem>>
    fun observeTrashItems(): Flow<List<SpaceItem>>
    fun observeItem(fileId: String): Flow<SpaceItem?>

    suspend fun refreshFolder(parentId: String?): SpaceResult<List<SpaceItem>>
    suspend fun refreshStarredFiles(): SpaceResult<List<SpaceItem>>
    suspend fun refreshTrashItems(): SpaceResult<List<SpaceItem>>
    suspend fun getFileDetail(fileId: String): SpaceResult<SpaceItem>

    suspend fun createFolder(name: String, parentId: String?): SpaceResult<SpaceItem>
    suspend fun uploadFile(
        candidate: UploadCandidate,
        parentId: String?,
        onProgress: (bytesUploaded: Long, totalBytes: Long) -> Unit
    ): SpaceResult<SpaceItem>

    suspend fun renameItem(fileId: String, newName: String): SpaceResult<SpaceItem>
    suspend fun moveItem(fileId: String, targetParentId: String?): SpaceResult<SpaceItem>
    suspend fun setStarred(fileId: String, isStarred: Boolean): SpaceResult<SpaceItem>
    suspend fun setTrash(fileId: String, isTrash: Boolean): SpaceResult<SpaceItem>
    suspend fun deletePermanently(fileId: String): SpaceResult<Unit>
    suspend fun emptyTrash(): SpaceResult<Int>
    suspend fun listAllActiveFolders(): SpaceResult<List<SpaceItem>>
}
