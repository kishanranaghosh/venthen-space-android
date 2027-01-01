package dev.venthen.space.domain.model

data class AuthUser(
    val id: String,
    val displayName: String?,
    val email: String?,
    val avatarUrl: String?
)

sealed interface AuthState {
    data object Loading : AuthState
    data object Unauthenticated : AuthState
    data class Authenticated(val user: AuthUser) : AuthState
}

enum class OAuthProviderChoice {
    GOOGLE,
    GITHUB
}
