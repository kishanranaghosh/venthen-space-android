package dev.venthen.space.domain.usecase

import dev.venthen.space.domain.model.SpaceItem
import dev.venthen.space.domain.model.SpaceResult
import dev.venthen.space.domain.repository.FileRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveStarredFilesUseCase @Inject constructor(
    private val fileRepository: FileRepository
) {
    operator fun invoke(): Flow<List<SpaceItem>> = fileRepository.observeStarredFiles()
}

class RefreshStarredFilesUseCase @Inject constructor(
    private val fileRepository: FileRepository
) {
    suspend operator fun invoke(): SpaceResult<List<SpaceItem>> = fileRepository.refreshStarredFiles()
}

class ObserveTrashItemsUseCase @Inject constructor(
    private val fileRepository: FileRepository
) {
    operator fun invoke(): Flow<List<SpaceItem>> = fileRepository.observeTrashItems()
}

class RefreshTrashItemsUseCase @Inject constructor(
    private val fileRepository: FileRepository
) {
    suspend operator fun invoke(): SpaceResult<List<SpaceItem>> = fileRepository.refreshTrashItems()
}

class ObserveFileDetailUseCase @Inject constructor(
    private val fileRepository: FileRepository
) {
    operator fun invoke(fileId: String): Flow<SpaceItem?> = fileRepository.observeItem(fileId)
}

class GetFileDetailUseCase @Inject constructor(
    private val fileRepository: FileRepository
) {
    suspend operator fun invoke(fileId: String): SpaceResult<SpaceItem> =
        fileRepository.getFileDetail(fileId)
}
