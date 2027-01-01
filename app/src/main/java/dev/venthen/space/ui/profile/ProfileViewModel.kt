package dev.venthen.space.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.venthen.space.BuildConfig
import dev.venthen.space.domain.model.AuthState
import dev.venthen.space.domain.model.AuthUser
import dev.venthen.space.domain.model.SpaceResult
import dev.venthen.space.domain.usecase.ObserveAuthStateUseCase
import dev.venthen.space.domain.usecase.SignOutUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val user: AuthUser? = null,
    val appVersion: String = BuildConfig.VERSION_NAME,
    val backendOrigin: String = BuildConfig.API_BASE_URL,
    val isSigningOut: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    observeAuthState: ObserveAuthStateUseCase,
    private val signOutUseCase: SignOutUseCase
) : ViewModel() {

    private val transient = MutableStateFlow(TransientState())

    private data class TransientState(
        val isSigningOut: Boolean = false,
        val errorMessage: String? = null
    )

    val uiState: StateFlow<ProfileUiState> = combine(
        observeAuthState(),
        transient
    ) { authState, state ->
        ProfileUiState(
            user = (authState as? AuthState.Authenticated)?.user,
            isSigningOut = state.isSigningOut,
            errorMessage = state.errorMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProfileUiState()
    )

    fun signOut() {
        if (transient.value.isSigningOut) return
        viewModelScope.launch {
            transient.update { it.copy(isSigningOut = true, errorMessage = null) }
            when (val result = signOutUseCase()) {
                is SpaceResult.Success -> {
                    transient.update { it.copy(isSigningOut = false) }
                }
                is SpaceResult.Error -> {
                    transient.update {
                        it.copy(isSigningOut = false, errorMessage = result.error.message)
                    }
                }
            }
        }
    }
}
