package dev.venthen.space.domain.usecase

import dev.venthen.space.domain.model.AuthState
import dev.venthen.space.domain.model.AuthUser
import dev.venthen.space.domain.model.OAuthProviderChoice
import dev.venthen.space.domain.model.SpaceResult
import dev.venthen.space.domain.repository.AuthRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveAuthStateUseCase @Inject constructor(
    private val authRepository: AuthRepository
) {
    operator fun invoke(): Flow<AuthState> = authRepository.authState
}

class SignInWithGoogleUseCase @Inject constructor(
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(): SpaceResult<AuthUser> =
        authRepository.signInWithProvider(OAuthProviderChoice.GOOGLE)
}

class SignInWithGitHubUseCase @Inject constructor(
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(): SpaceResult<AuthUser> =
        authRepository.signInWithProvider(OAuthProviderChoice.GITHUB)
}

class SignOutUseCase @Inject constructor(
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(): SpaceResult<Unit> = authRepository.signOut()
}
