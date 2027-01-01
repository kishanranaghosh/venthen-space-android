package dev.venthen.space.data.remote.api

import dev.venthen.space.data.remote.dto.ApiKeyListResponse
import dev.venthen.space.data.remote.dto.CreateFolderRequest
import dev.venthen.space.data.remote.dto.CreateFolderResponse
import dev.venthen.space.data.remote.dto.CreatedApiKeyDto
import dev.venthen.space.data.remote.dto.DeleteApiKeyResponse
import dev.venthen.space.data.remote.dto.DeleteFileResponse
import dev.venthen.space.data.remote.dto.EmptyTrashResponse
import dev.venthen.space.data.remote.dto.FileDto
import kotlinx.serialization.json.JsonObject
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

interface FilesApiService {
    @GET("api/files")
    suspend fun listFiles(
        @Query("parentId") parentId: String? = null
    ): List<FileDto>

    @GET("api/files/{fileId}")
    suspend fun getFile(
        @Path("fileId") fileId: String
    ): FileDto

    @Multipart
    @POST("api/files/upload")
    suspend fun uploadFile(
        @Part file: MultipartBody.Part,
        @Part("parentId") parentId: RequestBody? = null
    ): FileDto

    @PATCH("api/files/{fileId}")
    suspend fun updateFile(
        @Path("fileId") fileId: String,
        @Body body: JsonObject
    ): FileDto

    @DELETE("api/files/{fileId}")
    suspend fun deleteFilePermanently(
        @Path("fileId") fileId: String
    ): DeleteFileResponse

    @DELETE("api/files/trash")
    suspend fun emptyTrash(): EmptyTrashResponse
}

interface FoldersApiService {
    @POST("api/folders/create")
    suspend fun createFolder(
        @Body request: CreateFolderRequest
    ): CreateFolderResponse
}

interface IntegrationsApiService {
    @GET("api/api")
    suspend fun getApiKeys(): ApiKeyListResponse

    @Multipart
    @POST("api/api/create")
    suspend fun createApiKey(
        @Part("name") name: RequestBody
    ): List<CreatedApiKeyDto>

    @Multipart
    @POST("api/api/delete")
    suspend fun deleteApiKey(
        @Part("apiKeyId") apiKeyId: RequestBody
    ): DeleteApiKeyResponse
}
