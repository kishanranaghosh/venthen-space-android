package dev.venthen.space.domain.repository

import dev.venthen.space.domain.model.AuthState
import dev.venthen.space.domain.model.AuthUser
import dev.venthen.space.domain.model.OAuthProviderChoice
import dev.venthen.space.domain.model.SpaceResult
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    val authState: Flow<AuthState>
    suspend fun signInWithProvider(provider: OAuthProviderChoice): SpaceResult<AuthUser>
    suspend fun refreshSession(): Boolean
    suspend fun signOut(): SpaceResult<Unit>
    fun currentUserId(): String?
}
