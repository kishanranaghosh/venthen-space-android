package dev.venthen.space.data.remote.mapper

import dev.venthen.space.data.remote.dto.ApiKeyDto
import dev.venthen.space.data.remote.dto.CreatedApiKeyDto
import dev.venthen.space.data.remote.dto.ErrorResponseDto
import dev.venthen.space.data.remote.dto.FileDto
import dev.venthen.space.domain.model.ApiKeyInfo
import dev.venthen.space.domain.model.CreatedApiKey
import dev.venthen.space.domain.model.SpaceError
import dev.venthen.space.domain.model.SpaceItem
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

object IsoTimestampParser {
    private val patterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ss.SSSX",
        "yyyy-MM-dd'T'HH:mm:ssX"
    )

    fun parseToEpochMs(iso: String?): Long {
        if (iso.isNullOrBlank()) return 0L
        val normalized = normalizeFractionalSeconds(iso.trim())
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val date = sdf.parse(normalized)
                if (date != null) return date.time
            } catch (_: Exception) {
                // Try next pattern
            }
        }
        return 0L
    }

    private fun normalizeFractionalSeconds(input: String): String {
        val dotIndex = input.indexOf('.')
        if (dotIndex == -1) return input
        val suffixStart = input.indexOfAny(charArrayOf('Z', '+', '-'), startIndex = dotIndex)
        if (suffixStart == -1) return input
        val fraction = input.substring(dotIndex + 1, suffixStart)
        val millis = fraction.padEnd(3, '0').take(3)
        return input.substring(0, dotIndex + 1) + millis + input.substring(suffixStart)
    }
}

object FileDtoMapper {
    fun toDomain(dto: FileDto): SpaceItem = SpaceItem(
        id = dto.id,
        name = dto.name,
        size = dto.size,
        mimeType = dto.type,
        isFolder = dto.isFolder,
        parentId = dto.parentId,
        isStarred = dto.isStarred,
        isTrash = dto.isTrash,
        fileUrl = dto.fileUrl,
        thumbnailUrl = dto.thumbnailUrl,
        createdAtEpochMs = IsoTimestampParser.parseToEpochMs(dto.createdAt),
        updatedAtEpochMs = IsoTimestampParser.parseToEpochMs(dto.updatedAt)
    )
}

object ApiKeyDtoMapper {
    fun toDomain(dto: ApiKeyDto): ApiKeyInfo = ApiKeyInfo(
        id = dto.id,
        name = dto.name,
        isActive = dto.isActive,
        expiredAtEpochMs = dto.expiredAt?.let { IsoTimestampParser.parseToEpochMs(it) }?.takeIf { it > 0L },
        createdAtEpochMs = IsoTimestampParser.parseToEpochMs(dto.createdAt),
        updatedAtEpochMs = IsoTimestampParser.parseToEpochMs(dto.updatedAt)
    )

    fun toDomain(dto: CreatedApiKeyDto): CreatedApiKey = CreatedApiKey(
        info = ApiKeyInfo(
            id = dto.id,
            name = dto.name,
            isActive = dto.isActive,
            expiredAtEpochMs = dto.expiredAt?.let { IsoTimestampParser.parseToEpochMs(it) }?.takeIf { it > 0L },
            createdAtEpochMs = IsoTimestampParser.parseToEpochMs(dto.createdAt),
            updatedAtEpochMs = IsoTimestampParser.parseToEpochMs(dto.updatedAt)
        ),
        secretKey = dto.apiKey
    )
}

class HttpErrorMapper(private val json: Json) {
    fun map(throwable: Throwable): SpaceError {
        if (throwable is SpaceError) return throwable
        if (throwable is CancellationException) return SpaceError.Cancelled(cause = throwable)
        if (throwable is SocketTimeoutException) {
            return SpaceError.Network(
                message = "The request timed out. Please check your connection.",
                isTimeout = true,
                cause = throwable
            )
        }
        if (throwable is IOException) {
            return SpaceError.Network(cause = throwable)
        }
        if (throwable is HttpException) {
            val serverMessage = extractServerMessage(throwable)
            return when (throwable.code()) {
                400 -> SpaceError.Validation(
                    message = serverMessage ?: "Invalid request. Please check your input.",
                    cause = throwable
                )
                401 -> SpaceError.Unauthorized(
                    message = serverMessage ?: "Your session has expired. Please sign in again.",
                    cause = throwable
                )
                403 -> SpaceError.Forbidden(
                    message = serverMessage ?: "You are not authorized to perform this action.",
                    cause = throwable
                )
                404 -> SpaceError.NotFound(
                    message = serverMessage ?: "The requested item or folder could not be found.",
                    cause = throwable
                )
                in 500..599 -> SpaceError.Server(
                    message = serverMessage ?: "Server error (${throwable.code()}). Please try again later.",
                    cause = throwable
                )
                else -> SpaceError.Unknown(
                    message = serverMessage ?: "Request failed (${throwable.code()}).",
                    cause = throwable
                )
            }
        }
        return SpaceError.Unknown(
            message = throwable.message ?: "An unexpected error occurred.",
            cause = throwable
        )
    }

    private fun extractServerMessage(exception: HttpException): String? {
        val rawBody = try {
            exception.response()?.errorBody()?.string()
        } catch (_: Exception) {
            null
        } ?: return null

        return try {
            val parsed = json.decodeFromString<ErrorResponseDto>(rawBody)
            parsed.error?.takeIf { it.isNotBlank() } ?: parsed.message?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }
}
