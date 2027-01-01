package dev.venthen.space.data.remote.mapper

import dev.venthen.space.data.remote.dto.ApiKeyDto
import dev.venthen.space.data.remote.dto.CreatedApiKeyDto
import dev.venthen.space.data.remote.dto.FileDto
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteMappersTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Test
    fun `FileDto ignores unknown internal fields like userId, path, and providerFileId`() {
        val raw = """
            {
              "id": "file-1",
              "name": "report.pdf",
              "size": 2048,
              "type": "application/pdf",
              "isFolder": false,
              "parentId": null,
              "isStarred": true,
              "isTrash": false,
              "fileUrl": "https://ik.imagekit.io/demo/report.pdf",
              "thumbnailUrl": null,
              "userId": "user_internal_123",
              "path": "/venthen/report.pdf",
              "providerFileId": "ik_provider_999",
              "createdAt": "2026-05-01T10:15:30.123Z",
              "updatedAt": "2026-05-02T12:00:00Z"
            }
        """.trimIndent()

        val dto = json.decodeFromString<FileDto>(raw)
        val domain = FileDtoMapper.toDomain(dto)

        assertEquals("file-1", domain.id)
        assertEquals("report.pdf", domain.name)
        assertEquals(2048L, domain.size)
        assertEquals("application/pdf", domain.mimeType)
        assertFalse(domain.isFolder)
        assertNull(domain.parentId)
        assertTrue(domain.isStarred)
        assertFalse(domain.isTrash)
        assertEquals("https://ik.imagekit.io/demo/report.pdf", domain.fileUrl)
        assertNull(domain.thumbnailUrl)
        assertTrue(domain.createdAtEpochMs > 0L)
        assertTrue(domain.updatedAtEpochMs > domain.createdAtEpochMs)
    }

    @Test
    fun `ApiKeyDto and CreatedApiKeyDto map safely`() {
        val infoDto = ApiKeyDto(
            id = "key-1",
            name = "CI Backup",
            isActive = true,
            expiredAt = null,
            createdAt = "2026-01-01T00:00:00Z",
            updatedAt = "2026-01-02T00:00:00Z"
        )
        val info = ApiKeyDtoMapper.toDomain(infoDto)
        assertEquals("key-1", info.id)
        assertEquals("CI Backup", info.name)
        assertTrue(info.isActive)
        assertNull(info.expiredAtEpochMs)

        val createdDto = CreatedApiKeyDto(
            id = "key-2",
            name = "Server Sync",
            apiKey = "secret-uuid-1234",
            isActive = true
        )
        val created = ApiKeyDtoMapper.toDomain(createdDto)
        assertEquals("secret-uuid-1234", created.secretKey)
        assertEquals("Server Sync", created.info.name)
    }
}
