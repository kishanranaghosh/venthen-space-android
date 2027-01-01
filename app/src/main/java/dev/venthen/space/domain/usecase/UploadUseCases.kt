package dev.venthen.space.domain.usecase

import dev.venthen.space.domain.model.SpaceError
import dev.venthen.space.domain.model.SpaceItem
import dev.venthen.space.domain.model.SpaceResult
import dev.venthen.space.domain.model.UploadCandidate
import dev.venthen.space.domain.model.UploadConstraints
import dev.venthen.space.domain.model.UploadValidationResult
import dev.venthen.space.domain.repository.FileRepository
import javax.inject.Inject

class ValidateUploadCandidateUseCase @Inject constructor() {
    operator fun invoke(candidate: UploadCandidate): UploadValidationResult {
        if (candidate.displayName.isBlank()) {
            return UploadValidationResult.Invalid(candidate, "File has no valid display name.")
        }
        val mime = candidate.mimeType?.trim()?.lowercase()
        if (mime.isNullOrEmpty()) {
            return UploadValidationResult.Invalid(
                candidate,
                "Could not determine file type. Only supported image, document, text, CSV, and ZIP files can be uploaded."
            )
        }
        if (mime !in UploadConstraints.ALLOWED_MIME_TYPES) {
            return UploadValidationResult.Invalid(
                candidate,
                "Unsupported file type ($mime). Accepted: JPEG, PNG, GIF, WebP, AVIF, PDF, DOC/DOCX, XLS/XLSX, PPT/PPTX, TXT, CSV, ZIP."
            )
        }
        if (candidate.sizeBytes < UploadConstraints.MIN_BYTES) {
            return UploadValidationResult.Invalid(
                candidate,
                "File is empty (0 bytes). Minimum size is 1 byte."
            )
        }
        if (candidate.sizeBytes > UploadConstraints.MAX_BYTES) {
            return UploadValidationResult.Invalid(
                candidate,
                "File exceeds the 25 MiB upload limit."
            )
        }
        return UploadValidationResult.Valid(candidate.copy(mimeType = mime))
    }
}

class UploadFileUseCase @Inject constructor(
    private val fileRepository: FileRepository,
    private val validateUploadCandidate: ValidateUploadCandidateUseCase
) {
    suspend operator fun invoke(
        candidate: UploadCandidate,
        parentId: String?,
        onProgress: (bytesUploaded: Long, totalBytes: Long) -> Unit
    ): SpaceResult<SpaceItem> {
        return when (val validation = validateUploadCandidate(candidate)) {
            is UploadValidationResult.Invalid -> SpaceResult.Error(SpaceError.Validation(validation.reason))
            is UploadValidationResult.Valid -> fileRepository.uploadFile(validation.candidate, parentId, onProgress)
        }
    }
}
