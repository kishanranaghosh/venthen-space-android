package dev.venthen.space.domain.usecase

import dev.venthen.space.domain.model.SpaceError
import dev.venthen.space.domain.model.SpaceItem
import dev.venthen.space.domain.model.SpaceResult
import dev.venthen.space.domain.repository.FileRepository
import javax.inject.Inject

class RenameItemUseCase @Inject constructor(
    private val fileRepository: FileRepository
) {
    suspend operator fun invoke(fileId: String, newName: String): SpaceResult<SpaceItem> {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) {
            return SpaceResult.Error(SpaceError.Validation("Name cannot be empty."))
        }
        if (trimmed.length > 255) {
            return SpaceResult.Error(SpaceError.Validation("Name must be 255 characters or fewer."))
        }
        return fileRepository.renameItem(fileId, trimmed)
    }
}

class MoveItemUseCase @Inject constructor(
    private val fileRepository: FileRepository
) {
    suspend operator fun invoke(fileId: String, targetParentId: String?): SpaceResult<SpaceItem> {
        if (fileId == targetParentId) {
            return SpaceResult.Error(SpaceError.Validation("Cannot move a folder into itself."))
        }
        return fileRepository.moveItem(fileId, targetParentId)
    }
}

class SetStarredUseCase @Inject constructor(
    private val fileRepository: FileRepository
) {
    suspend operator fun invoke(fileId: String, isStarred: Boolean): SpaceResult<SpaceItem> =
        fileRepository.setStarred(fileId, isStarred)
}

class SetTrashUseCase @Inject constructor(
    private val fileRepository: FileRepository
) {
    suspend operator fun invoke(fileId: String, isTrash: Boolean): SpaceResult<SpaceItem> =
        fileRepository.setTrash(fileId, isTrash)
}

class DeletePermanentlyUseCase @Inject constructor(
    private val fileRepository: FileRepository
) {
    suspend operator fun invoke(fileId: String): SpaceResult<Unit> =
        fileRepository.deletePermanently(fileId)
}

class EmptyTrashUseCase @Inject constructor(
    private val fileRepository: FileRepository
) {
    suspend operator fun invoke(): SpaceResult<Int> =
        fileRepository.emptyTrash()
}
