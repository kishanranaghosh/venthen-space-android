package dev.venthen.space.data.repository

import android.content.ContentResolver
import dev.venthen.space.data.local.FileDao
import dev.venthen.space.data.local.FileEntity
import dev.venthen.space.data.remote.api.FilesApiService
import dev.venthen.space.data.remote.api.FoldersApiService
import dev.venthen.space.data.remote.dto.DeleteFileResponse
import dev.venthen.space.data.remote.dto.FileDto
import dev.venthen.space.data.remote.mapper.HttpErrorMapper
import dev.venthen.space.domain.model.AuthState
import dev.venthen.space.domain.model.AuthUser
import dev.venthen.space.domain.model.SpaceResult
import dev.venthen.space.domain.repository.AuthRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class FileRepositoryImplTest {

    private val filesApi = mockk<FilesApiService>()
    private val foldersApi = mockk<FoldersApiService>()
    private val fileDao = mockk<FileDao>(relaxed = true)
    private val authRepository = mockk<AuthRepository>()
    private val contentResolver = mockk<ContentResolver>()
    private val errorMapper = HttpErrorMapper(Json { ignoreUnknownKeys = true })

    private lateinit var repository: FileRepositoryImpl

    @Before
    fun setUp() {
        val authFlow = MutableStateFlow<AuthState>(
            AuthState.Authenticated(AuthUser("user_1", "Test", "t@example.com", null))
        )
        every { authRepository.authState } returns authFlow
        every { authRepository.currentUserId() } returns "user_1"
        repository = FileRepositoryImpl(
            filesApi = filesApi,
            foldersApi = foldersApi,
            fileDao = fileDao,
            authRepository = authRepository,
            errorMapper = errorMapper,
            contentResolver = contentResolver
        )
    }

    @Test
    fun `refreshStarredFiles walks nested folders and filters starred non-trashed items`() = runTest {
        coEvery { filesApi.listFiles(null) } returns listOf(
            FileDto(id = "folder-1", name = "Work", isFolder = true, isStarred = false, isTrash = false),
            FileDto(id = "file-root", name = "RootStar.txt", isFolder = false, isStarred = true, isTrash = false),
            FileDto(id = "file-trashed-star", name = "TrashedStar.txt", isFolder = false, isStarred = true, isTrash = true)
        )
        coEvery { filesApi.listFiles("folder-1") } returns listOf(
            FileDto(id = "file-nested", name = "NestedStar.pdf", parentId = "folder-1", isFolder = false, isStarred = true, isTrash = false)
        )

        val result = repository.refreshStarredFiles()
        assertTrue(result is SpaceResult.Success)
        val starred = (result as SpaceResult.Success).data
        assertEquals(listOf("NestedStar.pdf", "RootStar.txt"), starred.map { it.name })
        coVerify { fileDao.replaceAllForOwner("user_1", match { it.size == 4 }) }
    }

    @Test
    fun `moveItem to root sends explicit null parentId in PATCH body`() = runTest {
        val capturedBody = mutableListOf<JsonObject>()
        coEvery { filesApi.updateFile("file-1", capture(capturedBody)) } returns FileDto(
            id = "file-1",
            name = "Doc.pdf",
            parentId = null
        )

        val result = repository.moveItem("file-1", null)
        assertTrue(result is SpaceResult.Success)
        assertEquals(JsonNull, capturedBody.single()["parentId"])
    }

    @Test
    fun `deletePermanently deletes from Room only after API success`() = runTest {
        coEvery { filesApi.deleteFilePermanently("file-1") } returns DeleteFileResponse(success = true, id = "file-1")

        val result = repository.deletePermanently("file-1")
        assertTrue(result is SpaceResult.Success)
        coVerify(exactly = 1) { fileDao.deleteById("user_1", "file-1") }
    }
}
