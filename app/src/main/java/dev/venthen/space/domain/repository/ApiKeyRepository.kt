package dev.venthen.space.domain.repository

import dev.venthen.space.domain.model.ApiKeyInfo
import dev.venthen.space.domain.model.CreatedApiKey
import dev.venthen.space.domain.model.SpaceResult

interface ApiKeyRepository {
    suspend fun getApiKeys(): SpaceResult<List<ApiKeyInfo>>
    suspend fun createApiKey(name: String): SpaceResult<CreatedApiKey>
    suspend fun deleteApiKey(apiKeyId: String): SpaceResult<Unit>
}
