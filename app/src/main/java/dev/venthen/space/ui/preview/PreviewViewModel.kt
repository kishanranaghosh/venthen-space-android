package dev.venthen.space.ui.preview

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.venthen.space.domain.model.SpaceError
import dev.venthen.space.domain.model.SpaceItem
import dev.venthen.space.domain.model.SpaceResult
import dev.venthen.space.domain.usecase.DeletePermanentlyUseCase
import dev.venthen.space.domain.usecase.GetFileDetailUseCase
import dev.venthen.space.domain.usecase.ListAllActiveFoldersUseCase
import dev.venthen.space.domain.usecase.MoveItemUseCase
import dev.venthen.space.domain.usecase.ObserveFileDetailUseCase
import dev.venthen.space.domain.usecase.RenameItemUseCase
import dev.venthen.space.domain.usecase.SetStarredUseCase
import dev.venthen.space.domain.usecase.SetTrashUseCase
import dev.venthen.space.domain.usecase.SignOutUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import javax.inject.Inject

data class PreviewUiState(
    val item: SpaceItem? = null,
    val isLoading: Boolean = true,
    val isExporting: Boolean = false,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null,
    val showRenameDialog: Boolean = false,
    val showMoveDialog: Boolean = false,
    val availableMoveFolders: List<SpaceItem> = emptyList(),
    val isMoveFoldersLoading: Boolean = false,
    val showDeleteDialog: Boolean = false,
    val shouldNavigateBack: Boolean = false
)

@HiltViewModel
class PreviewViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    observeFileDetail: ObserveFileDetailUseCase,
    private val getFileDetail: GetFileDetailUseCase,
    private val setStarredUseCase: SetStarredUseCase,
    private val renameItemUseCase: RenameItemUseCase,
    private val moveItemUseCase: MoveItemUseCase,
    private val setTrashUseCase: SetTrashUseCase,
    private val deletePermanentlyUseCase: DeletePermanentlyUseCase,
    private val listAllActiveFolders: ListAllActiveFoldersUseCase,
    private val signOutUseCase: SignOutUseCase,
    private val okHttpClient: OkHttpClient,
    private val contentResolver: ContentResolver
) : ViewModel() {

    private val fileId: String = checkNotNull(savedStateHandle["fileId"])
    private val remoteItem = MutableStateFlow<SpaceItem?>(null)
    private val transient = MutableStateFlow(TransientState())

    private data class TransientState(
        val isLoading: Boolean = true,
        val isExporting: Boolean = false,
        val errorMessage: String? = null,
        val snackbarMessage: String? = null,
        val showRenameDialog: Boolean = false,
        val showMoveDialog: Boolean = false,
        val availableMoveFolders: List<SpaceItem> = emptyList(),
        val isMoveFoldersLoading: Boolean = false,
        val showDeleteDialog: Boolean = false,
        val shouldNavigateBack: Boolean = false
    )

    val uiState: StateFlow<PreviewUiState> = combine(
        observeFileDetail(fileId),
        remoteItem,
        transient
    ) { cached, remote, state ->
        val resolved = remote ?: cached
        PreviewUiState(
            item = resolved,
            isLoading = state.isLoading && resolved == null,
            isExporting = state.isExporting,
            errorMessage = state.errorMessage,
            snackbarMessage = state.snackbarMessage,
            showRenameDialog = state.showRenameDialog,
            showMoveDialog = state.showMoveDialog,
            availableMoveFolders = state.availableMoveFolders,
            isMoveFoldersLoading = state.isMoveFoldersLoading,
            showDeleteDialog = state.showDeleteDialog,
            shouldNavigateBack = state.shouldNavigateBack
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PreviewUiState()
    )

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            transient.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = getFileDetail(fileId)) {
                is SpaceResult.Success -> {
                    remoteItem.value = result.data
                    transient.update { it.copy(isLoading = false) }
                }
                is SpaceResult.Error -> {
                    if (result.error is SpaceError.Unauthorized) {
                        signOutUseCase()
                    } else {
                        transient.update {
                            it.copy(isLoading = false, errorMessage = result.error.message)
                        }
                    }
                }
            }
        }
    }

    fun toggleStar() {
        val current = uiState.value.item ?: return
        viewModelScope.launch {
            when (val result = setStarredUseCase(current.id, !current.isStarred)) {
                is SpaceResult.Success -> remoteItem.value = result.data
                is SpaceResult.Error -> handleMutationError(result.error)
            }
        }
    }

    fun showRename(show: Boolean) {
        transient.update { it.copy(showRenameDialog = show) }
    }

    fun rename(newName: String) {
        val current = uiState.value.item ?: return
        transient.update { it.copy(showRenameDialog = false) }
        viewModelScope.launch {
            when (val result = renameItemUseCase(current.id, newName)) {
                is SpaceResult.Success -> {
                    remoteItem.value = result.data
                    transient.update { it.copy(snackbarMessage = "Renamed to \"${result.data.name}\"") }
                }
                is SpaceResult.Error -> handleMutationError(result.error)
            }
        }
    }

    fun startMove() {
        transient.update {
            it.copy(showMoveDialog = true, availableMoveFolders = emptyList(), isMoveFoldersLoading = true)
        }
        viewModelScope.launch {
            when (val result = listAllActiveFolders()) {
                is SpaceResult.Success -> {
                    transient.update {
                        it.copy(availableMoveFolders = result.data, isMoveFoldersLoading = false)
                    }
                }
                is SpaceResult.Error -> {
                    transient.update { it.copy(showMoveDialog = false, isMoveFoldersLoading = false) }
                    handleMutationError(result.error)
                }
            }
        }
    }

    fun dismissMove() {
        transient.update { it.copy(showMoveDialog = false, availableMoveFolders = emptyList()) }
    }

    fun moveTo(targetParentId: String?) {
        val current = uiState.value.item ?: return
        transient.update { it.copy(showMoveDialog = false, availableMoveFolders = emptyList()) }
        viewModelScope.launch {
            when (val result = moveItemUseCase(current.id, targetParentId)) {
                is SpaceResult.Success -> {
                    remoteItem.value = result.data
                    transient.update { it.copy(snackbarMessage = "Moved \"${result.data.name}\"") }
                }
                is SpaceResult.Error -> handleMutationError(result.error)
            }
        }
    }

    fun toggleTrash() {
        val current = uiState.value.item ?: return
        val targetTrash = !current.isTrash
        viewModelScope.launch {
            when (val result = setTrashUseCase(current.id, targetTrash)) {
                is SpaceResult.Success -> {
                    remoteItem.value = result.data
                    transient.update {
                        it.copy(
                            snackbarMessage = if (targetTrash) "Moved to Trash" else "Restored"
                        )
                    }
                }
                is SpaceResult.Error -> handleMutationError(result.error)
            }
        }
    }

    fun showDeleteConfirmation(show: Boolean) {
        transient.update { it.copy(showDeleteDialog = show) }
    }

    fun deletePermanently() {
        val current = uiState.value.item ?: return
        transient.update { it.copy(showDeleteDialog = false) }
        viewModelScope.launch {
            when (val result = deletePermanentlyUseCase(current.id)) {
                is SpaceResult.Success -> {
                    transient.update { it.copy(shouldNavigateBack = true) }
                }
                is SpaceResult.Error -> handleMutationError(result.error)
            }
        }
    }

    fun exportToUri(destinationUri: Uri) {
        val fileUrl = uiState.value.item?.fileUrl
        if (fileUrl.isNullOrBlank()) {
            transient.update { it.copy(snackbarMessage = "No downloadable file URL is available.") }
            return
        }
        viewModelScope.launch {
            transient.update { it.copy(isExporting = true) }
            val result = withContext(Dispatchers.IO) {
                try {
                    val request = Request.Builder().url(fileUrl).build()
                    okHttpClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            throw IOException("Download failed (${response.code})")
                        }
                        val body = response.body ?: throw IOException("Empty file response")
                        val output = contentResolver.openOutputStream(destinationUri)
                            ?: throw IOException("Unable to open destination file")
                        output.use { out ->
                            body.byteStream().use { input ->
                                input.copyTo(out)
                            }
                        }
                    }
                    Result.success(Unit)
                } catch (t: Throwable) {
                    Result.failure(t)
                }
            }
            transient.update {
                it.copy(
                    isExporting = false,
                    snackbarMessage = if (result.isSuccess) {
                        "Saved file to selected location"
                    } else {
                        result.exceptionOrNull()?.message ?: "Export failed"
                    }
                )
            }
        }
    }

    fun clearSnackbar() {
        transient.update { it.copy(snackbarMessage = null) }
    }

    private suspend fun handleMutationError(error: SpaceError) {
        if (error is SpaceError.Unauthorized) {
            signOutUseCase()
        } else {
            transient.update { it.copy(snackbarMessage = error.message) }
        }
    }
}
