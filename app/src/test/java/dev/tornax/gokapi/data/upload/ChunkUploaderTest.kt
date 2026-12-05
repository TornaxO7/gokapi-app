package dev.tornax.gokapi.data.upload

import dev.tornax.gokapi.data.api.GokapiApi
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpTimeout
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class ChunkUploaderTest {

    @Test
    fun `chunk size respects server limit and cap`() {
        val mb = 1024 * 1024
        assertEquals(16 * mb, ChunkUploader.chunkSizeFor(45))
        assertEquals(10 * mb, ChunkUploader.chunkSizeFor(10))
        assertEquals(16 * mb, ChunkUploader.chunkSizeFor(0))
    }

    @Test
    fun `uploads all chunks with correct offsets then completes`() = runTest {
        val chunkPaths = mutableListOf<String>()
        val bodies = mutableListOf<String>()
        var completeHeaders: io.ktor.http.Headers? = null
        val engine = MockEngine { request ->
            chunkPaths += request.url.encodedPath
            if (request.url.encodedPath.endsWith("/chunk/add")) {
                bodies += String(request.body.toByteArray(), Charsets.ISO_8859_1)
                respond("""{"Result":"OK"}""", HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
            } else {
                completeHeaders = request.headers
                respond(
                    """{"Result":"OK","FileInfo":{"Id":"f1","Name":"data.bin"}}""",
                    HttpStatusCode.OK,
                    headersOf(HttpHeaders.ContentType, "application/json"),
                )
            }
        }
        val api = GokapiApi(HttpClient(engine) { install(HttpTimeout) }, "https://s.example", "k")
        val data = ByteArray(25) { it.toByte() }
        val progress = mutableListOf<Long>()

        val result = ChunkUploader(api).upload(
            source = UploadSource("data.bin", data.size.toLong(), "application/octet-stream") { ByteArrayInputStream(data) },
            options = UploadOptions(allowedDownloads = 3, expiryDays = null, password = "pw"),
            chunkSize = 10,
        ) { sent, _ -> progress += sent }

        assertEquals("f1", result.id)
        assertEquals(listOf("/api/chunk/add", "/api/chunk/add", "/api/chunk/add", "/api/chunk/complete"), chunkPaths)
        // offsets 0, 10, 20 – total size 25 in every chunk
        listOf("0", "10", "20").forEachIndexed { i, offset ->
            assertTrue(bodies[i].contains("name=offset") && bodies[i].contains("\r\n\r\n$offset\r\n"))
            assertTrue(bodies[i].contains("\r\n\r\n25\r\n"))
        }
        assertEquals("3", completeHeaders!!["allowedDownloads"])
        assertEquals("0", completeHeaders!!["expiryDays"])
        assertEquals("pw", completeHeaders!!["password"])
        assertEquals(25L, progress.last())
    }

    @Test
    fun `readChunk fills buffer across short reads`() {
        val input = object : java.io.InputStream() {
            var pos = 0
            override fun read(): Int = if (pos < 7) pos++ else -1
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (pos >= 7) return -1
                b[off] = pos.toByte()
                pos++
                return 1 // always short
            }
        }
        val buffer = ByteArray(5)
        with(ChunkUploader) {
            assertEquals(5, input.readChunk(buffer))
            assertEquals(2, input.readChunk(buffer))
            assertEquals(-1, input.readChunk(buffer))
        }
    }
}
