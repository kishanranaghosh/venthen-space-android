package dev.venthen.space.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.venthen.space.domain.model.OAuthProviderChoice
import dev.venthen.space.domain.model.SpaceError
import dev.venthen.space.domain.model.SpaceResult
import dev.venthen.space.domain.usecase.SignInWithGitHubUseCase
import dev.venthen.space.domain.usecase.SignInWithGoogleUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AuthUiState(
    val activeProvider: OAuthProviderChoice? = null,
    val errorMessage: String? = null
) {
    val isLoading: Boolean get() = activeProvider != null
}

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val signInWithGoogle: SignInWithGoogleUseCase,
    private val signInWithGitHub: SignInWithGitHubUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun onContinueWithGoogle() {
        startSignIn(OAuthProviderChoice.GOOGLE) { signInWithGoogle() }
    }

    fun onContinueWithGitHub() {
        startSignIn(OAuthProviderChoice.GITHUB) { signInWithGitHub() }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun startSignIn(
        provider: OAuthProviderChoice,
        action: suspend () -> SpaceResult<*>
    ) {
        if (_uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.value = AuthUiState(activeProvider = provider, errorMessage = null)
            when (val result = action()) {
                is SpaceResult.Success -> {
                    _uiState.value = AuthUiState()
                }
                is SpaceResult.Error -> {
                    val message = when (result.error) {
                        is SpaceError.Cancelled -> "Sign-in was cancelled. Choose Google or GitHub to continue."
                        else -> result.error.message
                    }
                    _uiState.value = AuthUiState(activeProvider = null, errorMessage = message)
                }
            }
        }
    }
}
