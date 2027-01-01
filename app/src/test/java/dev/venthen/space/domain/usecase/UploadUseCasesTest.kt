package dev.venthen.space.domain.usecase

import dev.venthen.space.domain.model.UploadCandidate
import dev.venthen.space.domain.model.UploadConstraints
import dev.venthen.space.domain.model.UploadValidationResult
import org.junit.Assert.assertTrue
import org.junit.Test

class UploadUseCasesTest {

    private val validate = ValidateUploadCandidateUseCase()

    @Test
    fun `accepts valid PDF within 25 MiB`() {
        val result = validate(
            UploadCandidate(
                uriString = "content://doc/1",
                displayName = "invoice.pdf",
                mimeType = "application/pdf",
                sizeBytes = 1024L
            )
        )
        assertTrue(result is UploadValidationResult.Valid)
    }

    @Test
    fun `rejects null or unknown MIME type`() {
        val nullMime = validate(
            UploadCandidate("content://doc/1", "unknown.bin", null, 100L)
        )
        val exeMime = validate(
            UploadCandidate("content://doc/2", "app.exe", "application/x-msdownload", 100L)
        )
        assertTrue(nullMime is UploadValidationResult.Invalid)
        assertTrue(exeMime is UploadValidationResult.Invalid)
    }

    @Test
    fun `rejects 0 byte and over 25 MiB files`() {
        val empty = validate(
            UploadCandidate("content://doc/1", "empty.txt", "text/plain", 0L)
        )
        val tooBig = validate(
            UploadCandidate("content://doc/2", "huge.zip", "application/zip", UploadConstraints.MAX_BYTES + 1L)
        )
        assertTrue(empty is UploadValidationResult.Invalid)
        assertTrue(tooBig is UploadValidationResult.Invalid)
    }
}
