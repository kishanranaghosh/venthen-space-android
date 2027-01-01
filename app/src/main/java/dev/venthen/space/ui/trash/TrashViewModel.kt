package dev.venthen.space.ui.trash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.venthen.space.domain.model.SpaceError
import dev.venthen.space.domain.model.SpaceItem
import dev.venthen.space.domain.model.SpaceResult
import dev.venthen.space.domain.usecase.DeletePermanentlyUseCase
import dev.venthen.space.domain.usecase.EmptyTrashUseCase
import dev.venthen.space.domain.usecase.ObserveTrashItemsUseCase
import dev.venthen.space.domain.usecase.RefreshTrashItemsUseCase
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

data class TrashUiState(
    val items: List<SpaceItem> = emptyList(),
    val isRefreshing: Boolean = false,
    val isInitialLoading: Boolean = true,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null,
    val itemToDeletePermanently: SpaceItem? = null,
    val showEmptyTrashConfirmation: Boolean = false
)

@HiltViewModel
class TrashViewModel @Inject constructor(
    observeTrashItems: ObserveTrashItemsUseCase,
    private val refreshTrashItems: RefreshTrashItemsUseCase,
    private val setTrashUseCase: SetTrashUseCase,
    private val deletePermanentlyUseCase: DeletePermanentlyUseCase,
    private val emptyTrashUseCase: EmptyTrashUseCase,
    private val signOutUseCase: SignOutUseCase
) : ViewModel() {

    private val transient = MutableStateFlow(TransientState())
    private var refreshJob: Job? = null

    private data class TransientState(
        val isRefreshing: Boolean = false,
        val isInitialLoading: Boolean = true,
        val errorMessage: String? = null,
        val snackbarMessage: String? = null,
        val itemToDeletePermanently: SpaceItem? = null,
        val showEmptyTrashConfirmation: Boolean = false
    )

    val uiState: StateFlow<TrashUiState> = combine(
        observeTrashItems(),
        transient
    ) { items, state ->
        TrashUiState(
            items = items,
            isRefreshing = state.isRefreshing,
            isInitialLoading = state.isInitialLoading && items.isEmpty(),
            errorMessage = state.errorMessage,
            snackbarMessage = state.snackbarMessage,
            itemToDeletePermanently = state.itemToDeletePermanently,
            showEmptyTrashConfirmation = state.showEmptyTrashConfirmation
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TrashUiState()
    )

    init {
        refresh()
    }

    fun refresh() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            transient.update { it.copy(isRefreshing = true, errorMessage = null) }
            when (val result = refreshTrashItems()) {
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

    fun restoreItem(item: SpaceItem) {
        viewModelScope.launch {
            when (val result = setTrashUseCase(item.id, false)) {
                is SpaceResult.Success -> transient.update { it.copy(snackbarMessage = "Restored \"${item.name}\"") }
                is SpaceResult.Error -> handleMutationError(result.error)
            }
        }
    }

    fun promptDeletePermanently(item: SpaceItem?) {
        transient.update { it.copy(itemToDeletePermanently = item) }
    }

    fun confirmDeletePermanently(item: SpaceItem) {
        transient.update { it.copy(itemToDeletePermanently = null) }
        viewModelScope.launch {
            when (val result = deletePermanentlyUseCase(item.id)) {
                is SpaceResult.Success -> transient.update { it.copy(snackbarMessage = "Permanently deleted \"${item.name}\"") }
                is SpaceResult.Error -> handleMutationError(result.error)
            }
        }
    }

    fun promptEmptyTrash(show: Boolean) {
        transient.update { it.copy(showEmptyTrashConfirmation = show) }
    }

    fun confirmEmptyTrash() {
        transient.update { it.copy(showEmptyTrashConfirmation = false) }
        viewModelScope.launch {
            when (val result = emptyTrashUseCase()) {
                is SpaceResult.Success -> transient.update {
                    it.copy(snackbarMessage = "Emptied trash (${result.data} root entries deleted)")
                }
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
