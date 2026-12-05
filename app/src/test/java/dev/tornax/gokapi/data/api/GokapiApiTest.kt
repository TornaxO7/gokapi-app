package dev.tornax.gokapi.data.api

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

class GokapiApiTest {

    private val requests = mutableListOf<HttpRequestData>()

    private fun api(handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData): GokapiApi {
        val engine = MockEngine { request ->
            requests += request
            handler(request)
        }
        val client = HttpClient(engine) {
            expectSuccess = false
            install(HttpTimeout)
        }
        return GokapiApi(client, "https://share.example.com/", "KEY123")
    }

    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")

    @Test
    fun `normalizes server urls`() {
        assertEquals("https://share.example.com", GokapiApi.normalizeServerUrl("share.example.com/"))
        assertEquals("https://share.example.com", GokapiApi.normalizeServerUrl(" https://share.example.com/admin "))
        assertEquals("http://10.0.0.2:53842", GokapiApi.normalizeServerUrl("http://10.0.0.2:53842/api/"))
        assertEquals("https://x.org/gokapi", GokapiApi.normalizeServerUrl("https://x.org/gokapi/"))
    }

    @Test
    fun `encodes non ascii header values as base64`() {
        assertEquals("report.pdf", GokapiApi.encodeHeaderValue("report.pdf"))
        assertEquals("base64:w5xiZXJzaWNodC5wZGY=", GokapiApi.encodeHeaderValue("Übersicht.pdf"))
    }

    @Test
    fun `lists files and sends api key`() = runTest {
        val api = api {
            respond(
                """[{"Id":"abc","Name":"a.pdf","Size":"2.4 MB","SizeBytes":2516582,"UrlDownload":"https://share.example.com/d?id=abc",
                   "UrlHotlink":"","ExpireAt":1790000000,"DownloadsRemaining":7,"DownloadCount":3,"UnlimitedDownloads":false,
                   "UnlimitedTime":false,"IsPasswordProtected":true,"SomethingNew":42}]""",
                HttpStatusCode.OK,
                jsonHeaders,
            )
        }
        val files = api.listFiles()
        assertEquals(1, files.size)
        assertEquals("abc", files[0].id)
        assertEquals(7, files[0].downloadsRemaining)
        assertTrue(files[0].isPasswordProtected)
        val req = requests.single()
        assertEquals("https://share.example.com/api/files/list", req.url.toString())
        assertEquals("KEY123", req.headers["apikey"])
    }

    @Test
    fun `null file list is empty`() = runTest {
        val api = api { respond("null", HttpStatusCode.OK, jsonHeaders) }
        assertTrue(api.listFiles().isEmpty())
    }

    @Test
    fun `modify sends unlimited values and password headers`() = runTest {
        val body = """{"Id":"abc","Name":"a.pdf","UnlimitedDownloads":true,"UnlimitedTime":true}"""
        val api = api { respond(body, HttpStatusCode.OK, jsonHeaders) }

        api.modifyFile("abc", allowedDownloads = 0, expiryTimestamp = 0, password = PasswordChange.Keep)
        api.modifyFile("abc", allowedDownloads = 5, expiryTimestamp = 1790000000, password = PasswordChange.Remove)
        api.modifyFile("abc", allowedDownloads = 5, expiryTimestamp = 1790000000, password = PasswordChange.Set("s3cret"))

        val (keep, remove, set) = requests
        assertEquals(HttpMethod.Put, keep.method)
        assertEquals("abc", keep.headers["id"])
        assertEquals("0", keep.headers["allowedDownloads"])
        assertEquals("0", keep.headers["expiryTimestamp"])
        assertEquals("true", keep.headers["originalPassword"])
        assertNull(keep.headers["password"])

        assertEquals("5", remove.headers["allowedDownloads"])
        assertEquals("1790000000", remove.headers["expiryTimestamp"])
        assertEquals("", remove.headers["password"])
        assertNull(remove.headers["originalPassword"])

        assertEquals("s3cret", set.headers["password"])
    }

    @Test
    fun `401 is parsed into Http exception with gokapi error code`() = runTest {
        val api = api {
            respond(
                """{"Result":"error","ErrorMessage":"Unauthorized","ErrorCode":2}""",
                HttpStatusCode.Unauthorized,
                jsonHeaders,
            )
        }
        try {
            api.deleteFile("abc")
            fail("expected exception")
        } catch (e: ApiException.Http) {
            assertEquals(401, e.status)
            assertEquals(2, e.errorCode)
            assertEquals("Unauthorized", e.serverMessage)
            assertEquals("DELETE /api/files/delete → 401 Unauthorized", e.raw)
        }
        assertEquals("abc", requests.single().headers["id"])
    }

    @Test
    fun `html answer is reported as invalid response`() = runTest {
        val api = api { respond("<html>nginx</html>", HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "text/html")) }
        try {
            api.version()
            fail("expected exception")
        } catch (e: ApiException.InvalidResponse) {
            assertEquals("/api/info/version", e.path)
        }
    }

    @Test
    fun `io errors become network exceptions`() = runTest {
        val api = api { throw IOException("connection refused") }
        try {
            api.version()
            fail("expected exception")
        } catch (e: ApiException.Network) {
            assertFalse(e.isTimeout)
            assertEquals("GET /api/info/version → connection refused", e.raw)
        }
    }

    @Test
    fun `complete upload sends headers and returns file info`() = runTest {
        val api = api {
            respond(
                """{"Result":"OK","FileInfo":{"Id":"new1","Name":"Übersicht.pdf"},"IncludeFilename":false}""",
                HttpStatusCode.OK,
                jsonHeaders,
            )
        }
        val file = api.completeUpload(
            uuid = "uuid-123456789",
            fileName = "Übersicht.pdf",
            totalSize = 10,
            contentType = "application/pdf",
            allowedDownloads = 0,
            expiryDays = 14,
            password = null,
        )
        assertEquals("new1", file.id)
        val req = requests.single()
        assertEquals("uuid-123456789", req.headers["uuid"])
        assertEquals("base64:w5xiZXJzaWNodC5wZGY=", req.headers["filename"])
        assertEquals("10", req.headers["filesize"])
        assertEquals("0", req.headers["allowedDownloads"])
        assertEquals("14", req.headers["expiryDays"])
        assertNull(req.headers["password"])
    }
}
