package dev.venthen.space.domain.usecase

import dev.venthen.space.domain.model.ApiKeyInfo
import dev.venthen.space.domain.model.CreatedApiKey
import dev.venthen.space.domain.model.SpaceError
import dev.venthen.space.domain.model.SpaceResult
import dev.venthen.space.domain.repository.ApiKeyRepository
import javax.inject.Inject

class GetApiKeysUseCase @Inject constructor(
    private val apiKeyRepository: ApiKeyRepository
) {
    suspend operator fun invoke(): SpaceResult<List<ApiKeyInfo>> = apiKeyRepository.getApiKeys()
}

class CreateApiKeyUseCase @Inject constructor(
    private val apiKeyRepository: ApiKeyRepository
) {
    suspend operator fun invoke(name: String): SpaceResult<CreatedApiKey> {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            return SpaceResult.Error(SpaceError.Validation("API key name cannot be empty."))
        }
        if (trimmed.length > 100) {
            return SpaceResult.Error(SpaceError.Validation("API key name must be 100 characters or fewer."))
        }
        return apiKeyRepository.createApiKey(trimmed)
    }
}

class DeleteApiKeyUseCase @Inject constructor(
    private val apiKeyRepository: ApiKeyRepository
) {
    suspend operator fun invoke(apiKeyId: String): SpaceResult<Unit> =
        apiKeyRepository.deleteApiKey(apiKeyId)
}
