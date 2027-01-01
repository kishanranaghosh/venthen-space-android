package dev.venthen.space.ui.starred

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.venthen.space.domain.model.SpaceError
import dev.venthen.space.domain.model.SpaceItem
import dev.venthen.space.domain.model.SpaceResult
import dev.venthen.space.domain.usecase.ObserveStarredFilesUseCase
import dev.venthen.space.domain.usecase.RefreshStarredFilesUseCase
import dev.venthen.space.domain.usecase.RenameItemUseCase
import dev.venthen.space.domain.usecase.SetStarredUseCase
import dev.venthen.space.domain.usecase.SetTrashUseCase
import dev.venthen.space.domain.usecase.SignOutUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StarredUiState(
    val items: List<SpaceItem> = emptyList(),
    val isRefreshing: Boolean = false,
    val isInitialLoading: Boolean = true,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null,
    val itemToRename: SpaceItem? = null
)

@HiltViewModel
class StarredViewModel @Inject constructor(
    observeStarredFiles: ObserveStarredFilesUseCase,
    private val refreshStarredFiles: RefreshStarredFilesUseCase,
    private val setStarredUseCase: SetStarredUseCase,
    private val renameItemUseCase: RenameItemUseCase,
    private val setTrashUseCase: SetTrashUseCase,
    private val signOutUseCase: SignOutUseCase
) : ViewModel() {

    private val transient = MutableStateFlow(TransientState())
    private var refreshJob: Job? = null

    private data class TransientState(
        val isRefreshing: Boolean = false,
        val isInitialLoading: Boolean = true,
        val errorMessage: String? = null,
        val snackbarMessage: String? = null,
        val itemToRename: SpaceItem? = null
    )

    val uiState: StateFlow<StarredUiState> = combine(
        observeStarredFiles(),
        transient
    ) { items, state ->
        StarredUiState(
            items = items,
            isRefreshing = state.isRefreshing,
            isInitialLoading = state.isInitialLoading && items.isEmpty(),
            errorMessage = state.errorMessage,
            snackbarMessage = state.snackbarMessage,
            itemToRename = state.itemToRename
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StarredUiState()
    )

    init {
        refresh()
    }

    fun refresh() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            transient.update { it.copy(isRefreshing = true, errorMessage = null) }
            when (val result = refreshStarredFiles()) {
                is SpaceResult.Success -> {
                    transient.update { it.copy(isRefreshing = false, isInitialLoading = false) }
                }
                is SpaceResult.Error -> {
                    if (result.error is SpaceError.Unauthorized) {
                        signOutUseCase()
                    } else {
                        transient.update {
                            it.copy(
                                isRefreshing = false,
                                isInitialLoading = false,
                                errorMessage = result.error.message
                            )
                        }
                    }
                }
            }
        }
    }

    fun toggleStar(item: SpaceItem) {
        viewModelScope.launch {
            when (val result = setStarredUseCase(item.id, !item.isStarred)) {
                is SpaceResult.Success -> Unit
                is SpaceResult.Error -> handleMutationError(result.error)
            }
        }
    }

    fun startRename(item: SpaceItem?) {
        transient.update { it.copy(itemToRename = item) }
    }

    fun renameItem(itemId: String, newName: String) {
        transient.update { it.copy(itemToRename = null) }
        viewModelScope.launch {
            when (val result = renameItemUseCase(itemId, newName)) {
                is SpaceResult.Success -> transient.update { it.copy(snackbarMessage = "Renamed to \"${result.data.name}\"") }
                is SpaceResult.Error -> handleMutationError(result.error)
            }
        }
    }

    fun moveToTrash(item: SpaceItem) {
        viewModelScope.launch {
            when (val result = setTrashUseCase(item.id, true)) {
                is SpaceResult.Success -> transient.update { it.copy(snackbarMessage = "Moved \"${item.name}\" to Trash") }
                is SpaceResult.Error -> handleMutationError(result.error)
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
