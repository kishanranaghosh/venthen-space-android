package dev.venthen.space.ui.files

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.venthen.space.domain.model.BreadcrumbItem
import dev.venthen.space.domain.model.SpaceError
import dev.venthen.space.domain.model.SpaceItem
import dev.venthen.space.domain.model.SpaceResult
import dev.venthen.space.domain.model.UploadCandidate
import dev.venthen.space.domain.model.UploadProgress
import dev.venthen.space.domain.model.UploadStatus
import dev.venthen.space.domain.model.UploadValidationResult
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FilesUiState(
    val breadcrumbs: List<BreadcrumbItem> = listOf(BreadcrumbItem(null, "My Space")),
    val items: List<SpaceItem> = emptyList(),
    val localSearchQuery: String = "",
    val isRefreshing: Boolean = false,
    val isInitialLoading: Boolean = true,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null,
    val currentFolderFileBytes: Long = 0L,
    val uploads: List<UploadProgress> = emptyList(),
    val showCreateFolderDialog: Boolean = false,
    val itemToRename: SpaceItem? = null,
    val itemToMove: SpaceItem? = null,
    val availableMoveFolders: List<SpaceItem> = emptyList(),
    val isMoveFoldersLoading: Boolean = false
) {
    val currentFolderId: String? get() = breadcrumbs.lastOrNull()?.folderId
}

@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class FilesViewModel @Inject constructor(
    private val observeFolderContents: ObserveFolderContentsUseCase,
    private val refreshFolder: RefreshFolderUseCase,
    private val createFolderUseCase: CreateFolderUseCase,
    private val renameItemUseCase: RenameItemUseCase,
    private val moveItemUseCase: MoveItemUseCase,
    private val setStarredUseCase: SetStarredUseCase,
    private val setTrashUseCase: SetTrashUseCase,
    private val listAllActiveFolders: ListAllActiveFoldersUseCase,
    private val validateUploadCandidate: ValidateUploadCandidateUseCase,
    private val uploadFileUseCase: UploadFileUseCase,
    private val signOutUseCase: SignOutUseCase
) : ViewModel() {

    private val breadcrumbsFlow = MutableStateFlow(listOf(BreadcrumbItem(null, "My Space")))
    private val searchQueryFlow = MutableStateFlow("")
    private val transientState = MutableStateFlow(TransientUiState())

    private var refreshJob: Job? = null
    private val uploadJobs = mutableMapOf<String, Job>()
    private val uploadCandidatesByUri = mutableMapOf<String, UploadCandidate>()

    private data class TransientUiState(
        val isRefreshing: Boolean = false,
        val isInitialLoading: Boolean = true,
        val errorMessage: String? = null,
        val snackbarMessage: String? = null,
        val uploads: List<UploadProgress> = emptyList(),
        val showCreateFolderDialog: Boolean = false,
        val itemToRename: SpaceItem? = null,
        val itemToMove: SpaceItem? = null,
        val availableMoveFolders: List<SpaceItem> = emptyList(),
        val isMoveFoldersLoading: Boolean = false
    )

    private val folderItemsFlow = breadcrumbsFlow.flatMapLatest { crumbs ->
        observeFolderContents(crumbs.lastOrNull()?.folderId)
    }

    val uiState: StateFlow<FilesUiState> = combine(
        breadcrumbsFlow,
        folderItemsFlow,
        searchQueryFlow,
        transientState
    ) { crumbs, rawItems, query, transient ->
        val filtered = if (query.isBlank()) {
            rawItems
        } else {
            val q = query.trim()
            rawItems.filter { it.name.contains(q, ignoreCase = true) }
        }
        val currentFileBytes = rawItems.filter { !it.isFolder && !it.isTrash }.sumOf { it.size }
        FilesUiState(
            breadcrumbs = crumbs,
            items = filtered,
            localSearchQuery = query,
            isRefreshing = transient.isRefreshing,
            isInitialLoading = transient.isInitialLoading && rawItems.isEmpty(),
            errorMessage = transient.errorMessage,
            snackbarMessage = transient.snackbarMessage,
            currentFolderFileBytes = currentFileBytes,
            uploads = transient.uploads,
            showCreateFolderDialog = transient.showCreateFolderDialog,
            itemToRename = transient.itemToRename,
            itemToMove = transient.itemToMove,
            availableMoveFolders = transient.availableMoveFolders,
            isMoveFoldersLoading = transient.isMoveFoldersLoading
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FilesUiState()
    )

    init {
        refreshCurrentFolder()
    }

    fun openFolder(folder: SpaceItem) {
        if (!folder.isFolder) return
        searchQueryFlow.value = ""
        breadcrumbsFlow.update { it + BreadcrumbItem(folder.id, folder.name) }
        refreshCurrentFolder()
    }

    fun navigateToBreadcrumb(index: Int) {
        val current = breadcrumbsFlow.value
        if (index < 0 || index >= current.size) return
        if (index == current.lastIndex) return
        searchQueryFlow.value = ""
        breadcrumbsFlow.value = current.take(index + 1)
        refreshCurrentFolder()
    }

    fun navigateBack(): Boolean {
        val current = breadcrumbsFlow.value
        if (current.size <= 1) return false
        searchQueryFlow.value = ""
        breadcrumbsFlow.value = current.dropLast(1)
        refreshCurrentFolder()
        return true
    }

    fun onSearchQueryChanged(query: String) {
        searchQueryFlow.value = query
    }

    fun refreshCurrentFolder() {
        refreshJob?.cancel()
        val folderId = breadcrumbsFlow.value.lastOrNull()?.folderId
        refreshJob = viewModelScope.launch {
            transientState.update { it.copy(isRefreshing = true, errorMessage = null) }
            when (val result = refreshFolder(folderId)) {
                is SpaceResult.Success -> {
                    transientState.update {
                        it.copy(isRefreshing = false, isInitialLoading = false, errorMessage = null)
                    }
                }
                is SpaceResult.Error -> {
                    handleError(result.error, isFolderRefresh = true)
                }
            }
        }
    }

    fun showCreateFolderDialog(show: Boolean) {
        transientState.update { it.copy(showCreateFolderDialog = show) }
    }

    fun createFolder(name: String) {
        val parentId = breadcrumbsFlow.value.lastOrNull()?.folderId
        transientState.update { it.copy(showCreateFolderDialog = false) }
        viewModelScope.launch {
            when (val result = createFolderUseCase(name, parentId)) {
                is SpaceResult.Success -> {
                    showSnackbar("Created folder \"${result.data.name}\"")
                }
                is SpaceResult.Error -> handleError(result.error)
            }
        }
    }

    fun startRename(item: SpaceItem?) {
        transientState.update { it.copy(itemToRename = item) }
    }

    fun renameItem(itemId: String, newName: String) {
        transientState.update { it.copy(itemToRename = null) }
        viewModelScope.launch {
            when (val result = renameItemUseCase(itemId, newName)) {
                is SpaceResult.Success -> showSnackbar("Renamed to \"${result.data.name}\"")
                is SpaceResult.Error -> handleError(result.error)
            }
        }
    }

    fun startMove(item: SpaceItem) {
        transientState.update {
            it.copy(
                itemToMove = item,
                availableMoveFolders = emptyList(),
                isMoveFoldersLoading = true
            )
        }
        viewModelScope.launch {
            when (val result = listAllActiveFolders()) {
                is SpaceResult.Success -> {
                    transientState.update {
                        it.copy(availableMoveFolders = result.data, isMoveFoldersLoading = false)
                    }
                }
                is SpaceResult.Error -> {
                    transientState.update { it.copy(itemToMove = null, isMoveFoldersLoading = false) }
                    handleError(result.error)
                }
            }
        }
    }

    fun dismissMove() {
        transientState.update { it.copy(itemToMove = null, availableMoveFolders = emptyList()) }
    }

    fun moveItem(itemId: String, targetParentId: String?) {
        transientState.update { it.copy(itemToMove = null, availableMoveFolders = emptyList()) }
        viewModelScope.launch {
            when (val result = moveItemUseCase(itemId, targetParentId)) {
                is SpaceResult.Success -> {
                    showSnackbar("Moved \"${result.data.name}\"")
                    refreshCurrentFolder()
                }
                is SpaceResult.Error -> handleError(result.error)
            }
        }
    }

    fun toggleStar(item: SpaceItem) {
        viewModelScope.launch {
            when (val result = setStarredUseCase(item.id, !item.isStarred)) {
                is SpaceResult.Success -> Unit
                is SpaceResult.Error -> handleError(result.error)
            }
        }
    }

    fun moveToTrash(item: SpaceItem) {
        viewModelScope.launch {
            when (val result = setTrashUseCase(item.id, true)) {
                is SpaceResult.Success -> showSnackbar("Moved \"${item.name}\" to Trash")
                is SpaceResult.Error -> handleError(result.error)
            }
        }
    }

    fun enqueueUploads(candidates: List<UploadCandidate>) {
        if (candidates.isEmpty()) return
        val parentId = breadcrumbsFlow.value.lastOrNull()?.folderId

        val newEntries = mutableListOf<UploadProgress>()
        val validQueue = mutableListOf<UploadCandidate>()

        for (candidate in candidates) {
            uploadCandidatesByUri[candidate.uriString] = candidate
            when (val validation = validateUploadCandidate(candidate)) {
                is UploadValidationResult.Invalid -> {
                    newEntries.add(
                        UploadProgress(
                            uriString = candidate.uriString,
                            displayName = candidate.displayName,
                            bytesUploaded = 0L,
                            totalBytes = candidate.sizeBytes,
                            status = UploadStatus.FAILED,
                            errorMessage = validation.reason
                        )
                    )
                }
                is UploadValidationResult.Valid -> {
                    validQueue.add(validation.candidate)
                    newEntries.add(
                        UploadProgress(
                            uriString = candidate.uriString,
                            displayName = candidate.displayName,
                            bytesUploaded = 0L,
                            totalBytes = candidate.sizeBytes,
                            status = UploadStatus.QUEUED
                        )
                    )
                }
            }
        }

        transientState.update { state ->
            val retained = state.uploads.filterNot { existing ->
                newEntries.any { it.uriString == existing.uriString }
            }
            state.copy(uploads = retained + newEntries)
        }

        for (candidate in validQueue) {
            launchUpload(candidate, parentId)
        }
    }

    fun retryUpload(uriString: String) {
        val candidate = uploadCandidatesByUri[uriString] ?: return
        val parentId = breadcrumbsFlow.value.lastOrNull()?.folderId
        updateUploadProgress(uriString) {
            it.copy(
                status = UploadStatus.QUEUED,
                bytesUploaded = 0L,
                errorMessage = null,
                isAmbiguousTimeout = false
            )
        }
        launchUpload(candidate, parentId)
    }

    fun cancelUpload(uriString: String) {
        uploadJobs.remove(uriString)?.cancel()
        updateUploadProgress(uriString) {
            it.copy(status = UploadStatus.CANCELLED, errorMessage = "Cancelled")
        }
    }

    fun dismissCompletedUploads() {
        transientState.update { state ->
            state.copy(
                uploads = state.uploads.filter {
                    it.status == UploadStatus.QUEUED || it.status == UploadStatus.UPLOADING
                }
            )
        }
    }

    private fun launchUpload(candidate: UploadCandidate, parentId: String?) {
        val job = viewModelScope.launch {
            updateUploadProgress(candidate.uriString) {
                it.copy(status = UploadStatus.UPLOADING, errorMessage = null)
            }
            try {
                when (
                    val result = uploadFileUseCase(candidate, parentId) { uploaded, total ->
                        updateUploadProgress(candidate.uriString) {
                            it.copy(bytesUploaded = uploaded, totalBytes = total)
                        }
                    }
                ) {
                    is SpaceResult.Success -> {
                        updateUploadProgress(candidate.uriString) {
                            it.copy(
                                bytesUploaded = candidate.sizeBytes,
                                status = UploadStatus.SUCCEEDED
                            )
                        }
                    }
                    is SpaceResult.Error -> {
                        val isTimeout = (result.error as? SpaceError.Network)?.isTimeout == true
                        val message = if (isTimeout) {
                            "Upload timed out. Check the folder before retrying to avoid duplicate files."
                        } else {
                            result.error.message
                        }
                        updateUploadProgress(candidate.uriString) {
                            it.copy(
                                status = UploadStatus.FAILED,
                                errorMessage = message,
                                isAmbiguousTimeout = isTimeout
                            )
                        }
                        if (result.error is SpaceError.Unauthorized) {
                            signOutUseCase()
                        }
                    }
                }
            } catch (ce: CancellationException) {
                updateUploadProgress(candidate.uriString) {
                    it.copy(status = UploadStatus.CANCELLED, errorMessage = "Cancelled")
                }
                throw ce
            } finally {
                uploadJobs.remove(candidate.uriString)
            }
        }
        uploadJobs[candidate.uriString] = job
    }

    private fun updateUploadProgress(
        uriString: String,
        transform: (UploadProgress) -> UploadProgress
    ) {
        transientState.update { state ->
            state.copy(
                uploads = state.uploads.map { item ->
                    if (item.uriString == uriString) transform(item) else item
                }
            )
        }
    }

    fun clearSnackbar() {
        transientState.update { it.copy(snackbarMessage = null) }
    }

    private fun showSnackbar(message: String) {
        transientState.update { it.copy(snackbarMessage = message) }
    }

    private suspend fun handleError(error: SpaceError, isFolderRefresh: Boolean = false) {
        when (error) {
            is SpaceError.Unauthorized -> {
                transientState.update {
                    it.copy(isRefreshing = false, isInitialLoading = false)
                }
                signOutUseCase()
            }
            is SpaceError.NotFound -> {
                transientState.update {
                    it.copy(
                        isRefreshing = false,
                        isInitialLoading = false,
                        snackbarMessage = error.message
                    )
                }
                if (!isFolderRefresh) {
                    refreshCurrentFolder()
                }
            }
            else -> {
                transientState.update {
                    it.copy(
                        isRefreshing = false,
                        isInitialLoading = false,
                        errorMessage = if (isFolderRefresh) error.message else null,
                        snackbarMessage = if (!isFolderRefresh) error.message else null
                    )
                }
            }
        }
    }
}
