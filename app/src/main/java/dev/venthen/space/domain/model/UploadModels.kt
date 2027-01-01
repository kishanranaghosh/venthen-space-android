package dev.venthen.space.domain.model

object UploadConstraints {
    const val MIN_BYTES: Long = 1L
    const val MAX_BYTES: Long = 25L * 1024L * 1024L // 25 MiB

    val ALLOWED_MIME_TYPES: Set<String> = setOf(
        "image/jpeg",
        "image/png",
        "image/gif",
        "image/webp",
        "image/avif",
        "application/pdf",
        "application/msword",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.ms-excel",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "application/vnd.ms-powerpoint",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "text/plain",
        "text/csv",
        "application/zip",
        "application/x-zip-compressed"
    )
}

data class UploadCandidate(
    val uriString: String,
    val displayName: String,
    val mimeType: String?,
    val sizeBytes: Long
)

sealed interface UploadValidationResult {
    data class Valid(val candidate: UploadCandidate) : UploadValidationResult
    data class Invalid(val candidate: UploadCandidate, val reason: String) : UploadValidationResult
}

data class UploadProgress(
    val uriString: String,
    val displayName: String,
    val bytesUploaded: Long,
    val totalBytes: Long,
    val status: UploadStatus,
    val errorMessage: String? = null,
    val isAmbiguousTimeout: Boolean = false
)

enum class UploadStatus {
    QUEUED,
    UPLOADING,
    SUCCEEDED,
    FAILED,
    CANCELLED
}
