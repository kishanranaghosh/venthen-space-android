package dev.venthen.space.domain.usecase

import dev.venthen.space.domain.model.SpaceError
import dev.venthen.space.domain.model.SpaceItem
import dev.venthen.space.domain.model.SpaceResult
import dev.venthen.space.domain.repository.FileRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveFolderContentsUseCase @Inject constructor(
    private val fileRepository: FileRepository
) {
    operator fun invoke(parentId: String?): Flow<List<SpaceItem>> =
        fileRepository.observeFolderContents(parentId)
}

class RefreshFolderUseCase @Inject constructor(
    private val fileRepository: FileRepository
) {
    suspend operator fun invoke(parentId: String?): SpaceResult<List<SpaceItem>> =
        fileRepository.refreshFolder(parentId)
}

class CreateFolderUseCase @Inject constructor(
    private val fileRepository: FileRepository
) {
    suspend operator fun invoke(name: String, parentId: String?): SpaceResult<SpaceItem> {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            return SpaceResult.Error(SpaceError.Validation("Folder name cannot be empty."))
        }
        if (trimmed.length > 255) {
            return SpaceResult.Error(SpaceError.Validation("Folder name must be 255 characters or fewer."))
        }
        return fileRepository.createFolder(trimmed, parentId)
    }
}

class ListAllActiveFoldersUseCase @Inject constructor(
    private val fileRepository: FileRepository
) {
    suspend operator fun invoke(): SpaceResult<List<SpaceItem>> =
        fileRepository.listAllActiveFolders()
}
