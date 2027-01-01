package dev.venthen.space.data.repository

import android.content.ContentResolver
import android.net.Uri
import dev.venthen.space.data.local.FileDao
import dev.venthen.space.data.local.FileEntityMapper
import dev.venthen.space.data.remote.StreamingUriRequestBody
import dev.venthen.space.data.remote.api.FilesApiService
import dev.venthen.space.data.remote.api.FoldersApiService
import dev.venthen.space.data.remote.dto.CreateFolderRequest
import dev.venthen.space.data.remote.dto.FileDto
import dev.venthen.space.data.remote.mapper.FileDtoMapper
import dev.venthen.space.data.remote.mapper.HttpErrorMapper
import dev.venthen.space.domain.model.AuthState
import dev.venthen.space.domain.model.SpaceError
import dev.venthen.space.domain.model.SpaceItem
import dev.venthen.space.domain.model.SpaceResult
import dev.venthen.space.domain.model.UploadCandidate
import dev.venthen.space.domain.repository.AuthRepository
import dev.venthen.space.domain.repository.FileRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
@OptIn(ExperimentalCoroutinesApi::class)
class FileRepositoryImpl @Inject constructor(
    private val filesApi: FilesApiService,
    private val foldersApi: FoldersApiService,
    private val fileDao: FileDao,
    private val authRepository: AuthRepository,
    private val errorMapper: HttpErrorMapper,
    private val contentResolver: ContentResolver
) : FileRepository {

    // In-memory only cache of direct URLs; never persisted to Room or disk.
    private val urlCache = ConcurrentHashMap<String, Pair<String?, String?>>()

    private fun ownerIdFlow(): Flow<String?> = authRepository.authState
        .map { state -> (state as? AuthState.Authenticated)?.user?.id }
        .distinctUntilChanged()
        .map { ownerId ->
            if (ownerId == null) {
                urlCache.clear()
            }
            ownerId
        }

    override fun observeFolderContents(parentId: String?): Flow<List<SpaceItem>> =
        ownerIdFlow().flatMapLatest { ownerId ->
            if (ownerId == null) {
                flowOf(emptyList())
            } else {
                fileDao.observeFolderContents(ownerId, parentId).map { entities ->
                    entities.map { entity ->
                        val urls = urlCache[entity.id]
                        FileEntityMapper.toDomain(entity, urls?.first, urls?.second)
                    }
                }
            }
        }

    override fun observeStarredFiles(): Flow<List<SpaceItem>> =
        ownerIdFlow().flatMapLatest { ownerId ->
            if (ownerId == null) {
                flowOf(emptyList())
            } else {
                fileDao.observeStarredItems(ownerId).map { entities ->
                    entities.map { entity ->
                        val urls = urlCache[entity.id]
                        FileEntityMapper.toDomain(entity, urls?.first, urls?.second)
                    }
                }
            }
        }

    override fun observeTrashItems(): Flow<List<SpaceItem>> =
        ownerIdFlow().flatMapLatest { ownerId ->
            if (ownerId == null) {
                flowOf(emptyList())
            } else {
                fileDao.observeTrashItems(ownerId).map { entities ->
                    entities.map { entity ->
                        val urls = urlCache[entity.id]
                        FileEntityMapper.toDomain(entity, urls?.first, urls?.second)
                    }
                }
            }
        }

    override fun observeItem(fileId: String): Flow<SpaceItem?> =
        ownerIdFlow().flatMapLatest { ownerId ->
            if (ownerId == null) {
                flowOf(null)
            } else {
                fileDao.observeItem(ownerId, fileId).map { entity ->
                    entity?.let {
                        val urls = urlCache[it.id]
                        FileEntityMapper.toDomain(it, urls?.first, urls?.second)
                    }
                }
            }
        }

    override suspend fun refreshFolder(parentId: String?): SpaceResult<List<SpaceItem>> =
        withContext(Dispatchers.IO) {
            val ownerId = authRepository.currentUserId()
                ?: return@withContext SpaceResult.Error(SpaceError.Unauthorized())
            try {
                val dtos = filesApi.listFiles(parentId)
                val items = dtos.map { dto -> cacheAndMap(dto) }
                fileDao.replaceFolderChildren(
                    ownerId = ownerId,
                    parentId = parentId,
                    items = items.map { FileEntityMapper.toEntity(ownerId, it) }
                )
                SpaceResult.Success(items.filter { !it.isTrash })
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                SpaceResult.Error(errorMapper.map(t))
            }
        }

    override suspend fun refreshStarredFiles(): SpaceResult<List<SpaceItem>> =
        withContext(Dispatchers.IO) {
            val ownerId = authRepository.currentUserId()
                ?: return@withContext SpaceResult.Error(SpaceError.Unauthorized())
            try {
                val allItems = fetchHierarchy(ownerId)
                val starred = allItems
                    .filter { it.isStarred && !it.isTrash }
                    .sortedWith(compareByDescending<SpaceItem> { it.isFolder }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name })
                SpaceResult.Success(starred)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                SpaceResult.Error(errorMapper.map(t))
            }
        }

    override suspend fun refreshTrashItems(): SpaceResult<List<SpaceItem>> =
        withContext(Dispatchers.IO) {
            val ownerId = authRepository.currentUserId()
                ?: return@withContext SpaceResult.Error(SpaceError.Unauthorized())
            try {
                val allItems = fetchHierarchy(ownerId)
                val trashed = allItems
                    .filter { it.isTrash }
                    .sortedByDescending { it.updatedAtEpochMs }
                SpaceResult.Success(trashed)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                SpaceResult.Error(errorMapper.map(t))
            }
        }

    override suspend fun listAllActiveFolders(): SpaceResult<List<SpaceItem>> =
        withContext(Dispatchers.IO) {
            val ownerId = authRepository.currentUserId()
                ?: return@withContext SpaceResult.Error(SpaceError.Unauthorized())
            try {
                val allItems = fetchHierarchy(ownerId, traverseTrashedFolders = false)
                val folders = allItems
                    .filter { it.isFolder && !it.isTrash }
                    .sortedBy { it.name.lowercase() }
                SpaceResult.Success(folders)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                SpaceResult.Error(errorMapper.map(t))
            }
        }

    override suspend fun getFileDetail(fileId: String): SpaceResult<SpaceItem> =
        withContext(Dispatchers.IO) {
            val ownerId = authRepository.currentUserId()
                ?: return@withContext SpaceResult.Error(SpaceError.Unauthorized())
            try {
                val dto = filesApi.getFile(fileId)
                val item = cacheAndMap(dto)
                fileDao.upsert(FileEntityMapper.toEntity(ownerId, item))
                SpaceResult.Success(item)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                SpaceResult.Error(errorMapper.map(t))
            }
        }

    override suspend fun createFolder(name: String, parentId: String?): SpaceResult<SpaceItem> =
        withContext(Dispatchers.IO) {
            val ownerId = authRepository.currentUserId()
                ?: return@withContext SpaceResult.Error(SpaceError.Unauthorized())
            try {
                val response = foldersApi.createFolder(CreateFolderRequest(name = name, parentId = parentId))
                val item = cacheAndMap(response.folder)
                fileDao.upsert(FileEntityMapper.toEntity(ownerId, item))
                SpaceResult.Success(item)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                SpaceResult.Error(errorMapper.map(t))
            }
        }

    override suspend fun uploadFile(
        candidate: UploadCandidate,
        parentId: String?,
        onProgress: (bytesUploaded: Long, totalBytes: Long) -> Unit
    ): SpaceResult<SpaceItem> = withContext(Dispatchers.IO) {
        val ownerId = authRepository.currentUserId()
            ?: return@withContext SpaceResult.Error(SpaceError.Unauthorized())
        try {
            val uri = Uri.parse(candidate.uriString)
            val mimeType = candidate.mimeType ?: "application/octet-stream"
            val requestBody = StreamingUriRequestBody(
                contentResolver = contentResolver,
                uri = uri,
                mimeType = mimeType,
                totalBytes = candidate.sizeBytes,
                onProgress = onProgress
            )
            val filePart = MultipartBody.Part.createFormData(
                name = "file",
                filename = candidate.displayName,
                body = requestBody
            )
            val parentIdPart = parentId?.toRequestBody("text/plain".toMediaType())
            val dto = filesApi.uploadFile(file = filePart, parentId = parentIdPart)
            val item = cacheAndMap(dto)
            fileDao.upsert(FileEntityMapper.toEntity(ownerId, item))
            SpaceResult.Success(item)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            SpaceResult.Error(errorMapper.map(t))
        }
    }

    override suspend fun renameItem(fileId: String, newName: String): SpaceResult<SpaceItem> =
        patchItem(fileId, buildJsonObject { put("name", JsonPrimitive(newName)) })

    override suspend fun moveItem(fileId: String, targetParentId: String?): SpaceResult<SpaceItem> =
        patchItem(fileId, buildJsonObject { put("parentId", JsonPrimitive(targetParentId)) })

    override suspend fun setStarred(fileId: String, isStarred: Boolean): SpaceResult<SpaceItem> =
        patchItem(fileId, buildJsonObject { put("isStarred", JsonPrimitive(isStarred)) })

    override suspend fun setTrash(fileId: String, isTrash: Boolean): SpaceResult<SpaceItem> =
        patchItem(fileId, buildJsonObject { put("isTrash", JsonPrimitive(isTrash)) })

    override suspend fun deletePermanently(fileId: String): SpaceResult<Unit> =
        withContext(Dispatchers.IO) {
            val ownerId = authRepository.currentUserId()
                ?: return@withContext SpaceResult.Error(SpaceError.Unauthorized())
            try {
                filesApi.deleteFilePermanently(fileId)
                urlCache.remove(fileId)
                fileDao.deleteById(ownerId, fileId)
                SpaceResult.Success(Unit)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                SpaceResult.Error(errorMapper.map(t))
            }
        }

    override suspend fun emptyTrash(): SpaceResult<Int> =
        withContext(Dispatchers.IO) {
            val ownerId = authRepository.currentUserId()
                ?: return@withContext SpaceResult.Error(SpaceError.Unauthorized())
            try {
                val response = filesApi.emptyTrash()
                fileDao.deleteTrashedForOwner(ownerId)
                SpaceResult.Success(response.deleted)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                SpaceResult.Error(errorMapper.map(t))
            }
        }

    fun clearInMemoryCache() {
        urlCache.clear()
    }

    private suspend fun patchItem(fileId: String, body: JsonObject): SpaceResult<SpaceItem> =
        withContext(Dispatchers.IO) {
            val ownerId = authRepository.currentUserId()
                ?: return@withContext SpaceResult.Error(SpaceError.Unauthorized())
            try {
                val dto = filesApi.updateFile(fileId, body)
                val item = cacheAndMap(dto)
                fileDao.upsert(FileEntityMapper.toEntity(ownerId, item))
                SpaceResult.Success(item)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                SpaceResult.Error(errorMapper.map(t))
            }
        }

    private suspend fun fetchHierarchy(
        ownerId: String,
        traverseTrashedFolders: Boolean = true
    ): List<SpaceItem> = coroutineScope {
        val semaphore = Semaphore(4)
        val visitedFolders = mutableSetOf<String>()
        val collected = mutableListOf<SpaceItem>()
        var currentLevelParents: List<String?> = listOf(null)

        while (currentLevelParents.isNotEmpty()) {
            val levelResults = currentLevelParents.map { parentId ->
                async {
                    semaphore.withPermit {
                        try {
                            filesApi.listFiles(parentId).map { cacheAndMap(it) }
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (t: Throwable) {
                            val mapped = errorMapper.map(t)
                            if (parentId != null && mapped is SpaceError.NotFound) {
                                emptyList()
                            } else {
                                throw mapped
                            }
                        }
                    }
                }
            }.awaitAll()

            val nextLevelParents = mutableListOf<String>()
            for (children in levelResults) {
                collected.addAll(children)
                for (child in children) {
                    if (child.isFolder && (traverseTrashedFolders || !child.isTrash)) {
                        if (visitedFolders.add(child.id)) {
                            nextLevelParents.add(child.id)
                        }
                    }
                }
            }
            currentLevelParents = nextLevelParents
        }

        fileDao.replaceAllForOwner(
            ownerId = ownerId,
            items = collected.map { FileEntityMapper.toEntity(ownerId, it) }
        )
        collected
    }

    private fun cacheAndMap(dto: FileDto): SpaceItem {
        val item = FileDtoMapper.toDomain(dto)
        if (!item.isFolder && (item.fileUrl != null || item.thumbnailUrl != null)) {
            urlCache[item.id] = item.fileUrl to item.thumbnailUrl
        }
        return item
    }
}
