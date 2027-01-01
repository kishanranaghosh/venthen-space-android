package dev.venthen.space.data.auth

import com.clerk.api.Clerk
import com.clerk.api.network.serialization.ClerkResult
import com.clerk.api.session.GetTokenOptions
import javax.inject.Inject
import javax.inject.Singleton

interface SessionTokenProvider {
    suspend fun getSessionToken(forceRefresh: Boolean = false): String?
}

@Singleton
class ClerkTokenProvider @Inject constructor() : SessionTokenProvider {
    override suspend fun getSessionToken(forceRefresh: Boolean): String? {
        if (!Clerk.isInitialized.value) return null
        if (Clerk.session == null) return null

        return when (val result = Clerk.auth.getToken(GetTokenOptions(skipCache = forceRefresh))) {
            is ClerkResult.Success -> result.value.takeIf { it.isNotBlank() }
            is ClerkResult.Failure -> null
        }
    }
}
