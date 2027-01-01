package dev.venthen.space.domain.model

data class ApiKeyInfo(
    val id: String,
    val name: String,
    val isActive: Boolean,
    val expiredAtEpochMs: Long?,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

data class CreatedApiKey(
    val info: ApiKeyInfo,
    val secretKey: String
)
