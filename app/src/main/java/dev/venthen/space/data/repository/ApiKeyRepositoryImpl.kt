package dev.venthen.space.data.repository

import dev.venthen.space.data.remote.api.IntegrationsApiService
import dev.venthen.space.data.remote.mapper.ApiKeyDtoMapper
import dev.venthen.space.data.remote.mapper.HttpErrorMapper
import dev.venthen.space.domain.model.ApiKeyInfo
import dev.venthen.space.domain.model.CreatedApiKey
import dev.venthen.space.domain.model.SpaceError
import dev.venthen.space.domain.model.SpaceResult
import dev.venthen.space.domain.repository.ApiKeyRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ApiKeyRepositoryImpl @Inject constructor(
    private val integrationsApi: IntegrationsApiService,
    private val errorMapper: HttpErrorMapper
) : ApiKeyRepository {

    override suspend fun getApiKeys(): SpaceResult<List<ApiKeyInfo>> = withContext(Dispatchers.IO) {
        try {
            val response = integrationsApi.getApiKeys()
            SpaceResult.Success(response.data.map(ApiKeyDtoMapper::toDomain))
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            SpaceResult.Error(errorMapper.map(t))
        }
    }

    override suspend fun createApiKey(name: String): SpaceResult<CreatedApiKey> = withContext(Dispatchers.IO) {
        try {
            val nameBody = name.toRequestBody("text/plain".toMediaType())
            val createdList = integrationsApi.createApiKey(nameBody)
            val created = createdList.firstOrNull()
                ?: return@withContext SpaceResult.Error(SpaceError.Server("Server returned an empty API key response."))
            SpaceResult.Success(ApiKeyDtoMapper.toDomain(created))
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            SpaceResult.Error(errorMapper.map(t))
        }
    }

    override suspend fun deleteApiKey(apiKeyId: String): SpaceResult<Unit> = withContext(Dispatchers.IO) {
        try {
            val idBody = apiKeyId.toRequestBody("text/plain".toMediaType())
            integrationsApi.deleteApiKey(idBody)
            SpaceResult.Success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            SpaceResult.Error(errorMapper.map(t))
        }
    }
}
