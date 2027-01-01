package dev.venthen.space.data.remote.mapper

import dev.venthen.space.domain.model.SpaceError
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException

class HttpErrorMapperTest {

    private val mapper = HttpErrorMapper(Json { ignoreUnknownKeys = true })

    private fun httpException(code: Int, body: String): HttpException {
        val responseBody = body.toResponseBody("application/json".toMediaType())
        return HttpException(Response.error<Any>(code, responseBody))
    }

    @Test
    fun `maps 400 with server error message to Validation`() {
        val error = mapper.map(httpException(400, """{"error":"Unsupported file type"}"""))
        assertTrue(error is SpaceError.Validation)
        assertEquals("Unsupported file type", error.message)
    }

    @Test
    fun `maps 401, 403, 404, 502 appropriately`() {
        assertTrue(mapper.map(httpException(401, "{}")) is SpaceError.Unauthorized)
        assertTrue(mapper.map(httpException(403, "{}")) is SpaceError.Forbidden)
        assertTrue(mapper.map(httpException(404, "{}")) is SpaceError.NotFound)
        assertTrue(mapper.map(httpException(502, "{}")) is SpaceError.Server)
    }

    @Test
    fun `maps SocketTimeoutException with isTimeout true`() {
        val error = mapper.map(SocketTimeoutException("timeout"))
        assertTrue(error is SpaceError.Network)
        assertTrue((error as SpaceError.Network).isTimeout)
    }

    @Test
    fun `maps IOException to Network`() {
        val error = mapper.map(IOException("offline"))
        assertTrue(error is SpaceError.Network)
    }
}
