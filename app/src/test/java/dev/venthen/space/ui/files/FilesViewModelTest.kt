package dev.venthen.space.ui.files

import dev.venthen.space.domain.model.SpaceError
import dev.venthen.space.domain.model.SpaceItem
import dev.venthen.space.domain.model.SpaceResult
import dev.venthen.space.domain.model.UploadCandidate
import dev.venthen.space.domain.model.UploadStatus
import dev.venthen.space.domain.repository.AuthRepository
import dev.venthen.space.domain.repository.FileRepository
import dev.venthen.space.domain.usecase.CreateFolderUseCase
import dev.venthen.space.domain.usecase.ListAllActiveFoldersUseCase
import dev.venthen.space.domain.usecase.MoveItemUseCase
import dev.venthen.space.domain.usecase.ObserveFolderContentsUseCase
import dev.venthen.space.domain.usecase.RefreshFolderUseCase
import dev.venthen.space.domain.usecase.RenameItemUseCase
import dev.venthen.space.domain.usecase.SetStarredUseCase
import dev.venthen.space.domain.usecase.SetTrashUseCase
import dev.venthen.space.domain.usecase.SignOutUseCase
import dev.venthen.space.domain.usecase.UploadFileUseCase
import dev.venthen.space.domain.usecase.ValidateUploadCandidateUseCase
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FilesViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val fileRepository = mockk<FileRepository>(relaxed = true)
    private val authRepository = mockk<AuthRepository>(relaxed = true)

    private val rootItemsFlow = MutableStateFlow(
        listOf(
            SpaceItem("folder-1", "Invoices", 0L, "folder", true, null, false, false, null, null, 1L, 1L),
            SpaceItem("file-1", "Notes.txt", 120L, "text/plain", false, null, false, false, null, null, 1L, 1L)
        )
    )
    private val childItemsFlow = MutableStateFlow(
        listOf(
            SpaceItem("file-2", "2026-01.pdf", 500L, "application/pdf", false, "folder-1", false, false, null, null, 1L, 1L)
        )
    )

    private lateinit var viewModel: FilesViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { fileRepository.observeFolderContents(null) } returns rootItemsFlow
        every { fileRepository.observeFolderContents("folder-1") } returns childItemsFlow
        coEvery { fileRepository.refreshFolder(any()) } returns SpaceResult.Success(emptyList())

        val validate = ValidateUploadCandidateUseCase()
        viewModel = FilesViewModel(
            observeFolderContents = ObserveFolderContentsUseCase(fileRepository),
            refreshFolder = RefreshFolderUseCase(fileRepository),
            createFolderUseCase = CreateFolderUseCase(fileRepository),
            renameItemUseCase = RenameItemUseCase(fileRepository),
            moveItemUseCase = MoveItemUseCase(fileRepository),
            setStarredUseCase = SetStarredUseCase(fileRepository),
            setTrashUseCase = SetTrashUseCase(fileRepository),
            listAllActiveFolders = ListAllActiveFoldersUseCase(fileRepository),
            validateUploadCandidate = validate,
            uploadFileUseCase = UploadFileUseCase(fileRepository, validate),
            signOutUseCase = SignOutUseCase(authRepository)
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `folder navigation updates breadcrumbs and navigateBack returns to root`() = runTest {
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        advanceUntilIdle()

        assertEquals(1, viewModel.uiState.value.breadcrumbs.size)
        assertEquals(2, viewModel.uiState.value.items.size)

        val folder = viewModel.uiState.value.items.first { it.isFolder }
        viewModel.openFolder(folder)
        advanceUntilIdle()

        assertEquals(listOf("My Space", "Invoices"), viewModel.uiState.value.breadcrumbs.map { it.title })
        assertEquals("folder-1", viewModel.uiState.value.currentFolderId)
        assertEquals(listOf("2026-01.pdf"), viewModel.uiState.value.items.map { it.name })

        assertTrue(viewModel.navigateBack())
        advanceUntilIdle()
        assertEquals(listOf("My Space"), viewModel.uiState.value.breadcrumbs.map { it.title })
        assertFalse(viewModel.navigateBack())
        job.cancel()
    }

    @Test
    fun `local search filters current folder items by name`() = runTest {
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        advanceUntilIdle()

        viewModel.onSearchQueryChanged("Notes")
        advanceUntilIdle()

        assertEquals(listOf("Notes.txt"), viewModel.uiState.value.items.map { it.name })
        job.cancel()
    }

    @Test
    fun `timeout upload surfaces ambiguous warning instead of auto retrying`() = runTest {
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        coEvery { fileRepository.uploadFile(any(), any(), any()) } returns
            SpaceResult.Error(SpaceError.Network("timeout", isTimeout = true))

        viewModel.enqueueUploads(
            listOf(UploadCandidate("content://doc/1", "report.pdf", "application/pdf", 1024L))
        )
        advanceUntilIdle()

        val progress = viewModel.uiState.value.uploads.single()
        assertEquals(UploadStatus.FAILED, progress.status)
        assertTrue(progress.isAmbiguousTimeout)
        assertTrue(progress.errorMessage.orEmpty().contains("Check the folder before retrying"))
        job.cancel()
    }
}
