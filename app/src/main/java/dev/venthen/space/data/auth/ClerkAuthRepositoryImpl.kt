package dev.venthen.space.data.auth

import com.clerk.api.Clerk
import com.clerk.api.network.serialization.ClerkResult
import com.clerk.api.sso.OAuthProvider
import com.clerk.api.user.User
import dev.venthen.space.BuildConfig
import dev.venthen.space.data.local.FileDao
import dev.venthen.space.domain.model.AuthState
import dev.venthen.space.domain.model.AuthUser
import dev.venthen.space.domain.model.OAuthProviderChoice
import dev.venthen.space.domain.model.SpaceError
import dev.venthen.space.domain.model.SpaceResult
import dev.venthen.space.domain.repository.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ClerkAuthRepositoryImpl @Inject constructor(
    private val fileDao: FileDao,
    private val tokenProvider: SessionTokenProvider
) : AuthRepository {

    private var lastObservedUserId: String? = null

    override val authState: Flow<AuthState> = combine(
        Clerk.isInitialized,
        Clerk.sessionFlow,
        Clerk.userFlow
    ) { initialized, session, user ->
        when {
            !initialized -> {
                if (BuildConfig.CLERK_PUBLISHABLE_KEY.isBlank()) {
                    AuthState.Unauthenticated
                } else {
                    AuthState.Loading
                }
            }
            session != null && user != null -> {
                val previous = lastObservedUserId
                if (previous != null && previous != user.id) {
                    fileDao.deleteAllForOwner(previous)
                }
                lastObservedUserId = user.id
                AuthState.Authenticated(user.toAuthUser())
            }
            else -> {
                lastObservedUserId = null
                AuthState.Unauthenticated
            }
        }
    }.distinctUntilChanged()

    override fun currentUserId(): String? = Clerk.user?.id

    override suspend fun signInWithProvider(provider: OAuthProviderChoice): SpaceResult<AuthUser> =
        withContext(Dispatchers.Main) {
            if (BuildConfig.CLERK_PUBLISHABLE_KEY.isBlank() || !Clerk.isInitialized.value) {
                return@withContext SpaceResult.Error(
                    SpaceError.Validation(
                        "Clerk is not configured. Set CLERK_PUBLISHABLE_KEY in local.properties."
                    )
                )
            }

            val clerkProvider = when (provider) {
                OAuthProviderChoice.GOOGLE -> OAuthProvider.GOOGLE
                OAuthProviderChoice.GITHUB -> OAuthProvider.GITHUB
            }

            try {
                when (val result = Clerk.auth.signInWithOAuth(clerkProvider)) {
                    is ClerkResult.Success -> {
                        val user = Clerk.user
                        if (user != null) {
                            SpaceResult.Success(user.toAuthUser())
                        } else {
                            SpaceResult.Error(
                                SpaceError.Cancelled("Sign-in did not complete. Please try again.")
                            )
                        }
                    }
                    is ClerkResult.Failure -> {
                        val firstError = result.error?.errors?.firstOrNull()
                        val msg = firstError?.longMessage
                            ?: firstError?.message
                            ?: result.throwable?.message
                            ?: "Authentication failed."
                        if (msg.contains("cancel", ignoreCase = true)) {
                            SpaceResult.Error(SpaceError.Cancelled("Sign-in cancelled."))
                        } else {
                            SpaceResult.Error(SpaceError.Unauthorized(msg, result.throwable))
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                if (t.message?.contains("cancel", ignoreCase = true) == true) {
                    SpaceResult.Error(SpaceError.Cancelled("Sign-in cancelled.", t))
                } else {
                    SpaceResult.Error(SpaceError.Unknown(t.message ?: "Sign-in failed.", t))
                }
            }
        }

    override suspend fun refreshSession(): Boolean {
        return tokenProvider.getSessionToken(forceRefresh = true) != null
    }

    override suspend fun signOut(): SpaceResult<Unit> = withContext(Dispatchers.IO) {
        try {
            if (Clerk.isInitialized.value) {
                Clerk.auth.signOut()
            }
            fileDao.clearAll()
            lastObservedUserId = null
            SpaceResult.Success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            fileDao.clearAll()
            lastObservedUserId = null
            SpaceResult.Error(SpaceError.Unknown(t.message ?: "Sign-out failed.", t))
        }
    }

    private fun User.toAuthUser(): AuthUser {
        val fullName = listOfNotNull(
            firstName?.takeIf { it.isNotBlank() },
            lastName?.takeIf { it.isNotBlank() }
        ).joinToString(" ").ifBlank { null }
        val primaryEmail = emailAddresses?.firstOrNull()?.emailAddress
        return AuthUser(
            id = id,
            displayName = fullName ?: primaryEmail,
            email = primaryEmail,
            avatarUrl = imageUrl.takeIf { it.isNotBlank() }
        )
    }
}
