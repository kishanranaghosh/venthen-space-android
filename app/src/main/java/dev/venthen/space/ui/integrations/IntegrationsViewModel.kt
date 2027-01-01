package dev.venthen.space.ui.integrations

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.venthen.space.domain.model.ApiKeyInfo
import dev.venthen.space.domain.model.CreatedApiKey
import dev.venthen.space.domain.model.SpaceError
import dev.venthen.space.domain.model.SpaceResult
import dev.venthen.space.domain.usecase.CreateApiKeyUseCase
import dev.venthen.space.domain.usecase.DeleteApiKeyUseCase
import dev.venthen.space.domain.usecase.GetApiKeysUseCase
import dev.venthen.space.domain.usecase.SignOutUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class IntegrationsUiState(
    val keys: List<ApiKeyInfo> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null,
    val showCreateDialog: Boolean = false,
    val newlyCreatedKey: CreatedApiKey? = null
)

@HiltViewModel
class IntegrationsViewModel @Inject constructor(
    private val getApiKeys: GetApiKeysUseCase,
    private val createApiKey: CreateApiKeyUseCase,
    private val deleteApiKey: DeleteApiKeyUseCase,
    private val signOutUseCase: SignOutUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(IntegrationsUiState())
    val uiState: StateFlow<IntegrationsUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = getApiKeys()) {
                is SpaceResult.Success -> {
                    _uiState.update { it.copy(keys = result.data, isLoading = false) }
                }
                is SpaceResult.Error -> {
                    if (result.error is SpaceError.Unauthorized) {
                        signOutUseCase()
                    } else {
                        _uiState.update {
                            it.copy(isLoading = false, errorMessage = result.error.message)
                        }
                    }
                }
            }
        }
    }

    fun showCreateDialog(show: Boolean) {
        _uiState.update { it.copy(showCreateDialog = show) }
    }

    fun createKey(name: String) {
        _uiState.update { it.copy(showCreateDialog = false) }
        viewModelScope.launch {
            when (val result = createApiKey(name)) {
                is SpaceResult.Success -> {
                    _uiState.update {
                        it.copy(
                            newlyCreatedKey = result.data,
                            keys = listOf(result.data.info) + it.keys
                        )
                    }
                }
                is SpaceResult.Error -> handleError(result.error)
            }
        }
    }

    fun dismissCreatedKey() {
        _uiState.update { it.copy(newlyCreatedKey = null) }
    }

    fun revokeKey(key: ApiKeyInfo) {
        viewModelScope.launch {
            when (val result = deleteApiKey(key.id)) {
                is SpaceResult.Success -> {
                    _uiState.update {
                        it.copy(
                            keys = it.keys.filterNot { item -> item.id == key.id },
                            snackbarMessage = "Deleted API key \"${key.name}\""
                        )
                    }
                }
                is SpaceResult.Error -> handleError(result.error)
            }
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private suspend fun handleError(error: SpaceError) {
        if (error is SpaceError.Unauthorized) {
            signOutUseCase()
        } else {
            _uiState.update { it.copy(snackbarMessage = error.message) }
        }
    }
}
