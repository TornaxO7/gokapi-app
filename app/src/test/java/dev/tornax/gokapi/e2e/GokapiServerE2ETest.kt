package dev.tornax.gokapi.e2e

import dev.tornax.gokapi.R
import dev.tornax.gokapi.data.api.Action
import dev.tornax.gokapi.text.UiText
import dev.tornax.gokapi.data.api.ApiException
import dev.tornax.gokapi.data.api.ErrorMapping
import dev.tornax.gokapi.data.api.GokapiApi
import dev.tornax.gokapi.data.api.PasswordChange
import dev.tornax.gokapi.data.upload.ChunkUploader
import dev.tornax.gokapi.data.upload.UploadOptions
import dev.tornax.gokapi.data.upload.UploadSource
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.utils.io.jvm.javaio.toInputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream
import java.time.Instant
import kotlin.random.Random

/**
 * Runs the app's data layer against a real Gokapi server.
 *
 * Skipped unless these environment variables are set:
 * - `GOKAPI_E2E_URL`       e.g. http://127.0.0.1:53843
 * - `GOKAPI_E2E_FULL_KEY`  key with View, Upload, Edit, Delete, Download
 * - `GOKAPI_E2E_VIEW_KEY`  key with View only
 */
class GokapiServerE2ETest {

    private lateinit var full: GokapiApi
    private lateinit var viewOnly: GokapiApi
    private lateinit var url: String

    @Before
    fun setUp() {
        url = System.getenv("GOKAPI_E2E_URL").orEmpty()
        val fullKey = System.getenv("GOKAPI_E2E_FULL_KEY").orEmpty()
        val viewKey = System.getenv("GOKAPI_E2E_VIEW_KEY").orEmpty()
        assumeTrue("GOKAPI_E2E_* not set – skipping", url.isNotEmpty() && fullKey.isNotEmpty() && viewKey.isNotEmpty())
        val client = HttpClient(OkHttp) {
            expectSuccess = false
            install(HttpTimeout) { requestTimeoutMillis = GokapiApi.REQUEST_TIMEOUT_MS }
        }
        full = GokapiApi(client, url, fullKey)
        viewOnly = GokapiApi(client, url, viewKey)
    }

    @Test
    fun loginChecks() = runBlocking {
        assertTrue(full.version().versionInt >= 20000)
        val wrong = GokapiApi(HttpClient(OkHttp) { install(HttpTimeout) }, url, "definitely-wrong")
        val e = runCatching { wrong.version() }.exceptionOrNull()
        assertEquals(UiText.res(R.string.err_invalid_token_title), ErrorMapping.forLogin(e!!).title)

        val unreachable = GokapiApi(HttpClient(OkHttp) { install(HttpTimeout) }, "http://127.0.0.1:1", "x")
        val e2 = runCatching { unreachable.version() }.exceptionOrNull()
        assertEquals(UiText.res(R.string.err_unreachable_title), ErrorMapping.forLogin(e2!!).title)

        viewOnly.listFiles() // view key may list
        Unit
    }

    @Test
    fun uploadModifyDownloadDelete() = runBlocking {
        val config = full.config()
        assertTrue(config.maxFilesizeMb > 0)

        val data = Random(42).nextBytes(12 * 1024 * 1024 + 123)
        val name = "Übersicht E2E ${Instant.now().epochSecond}.bin"
        val progress = mutableListOf<Long>()
        val uploaded = ChunkUploader(full).upload(
            source = UploadSource(name, data.size.toLong(), "application/octet-stream") { ByteArrayInputStream(data) },
            options = UploadOptions(allowedDownloads = 1, expiryDays = 14, password = null),
            chunkSize = 5 * 1024 * 1024, // forces 3 chunks
        ) { sent, _ -> progress += sent }
        assertEquals(name, uploaded.name)
        assertEquals(data.size.toLong(), uploaded.sizeBytes)
        assertEquals(1, uploaded.downloadsRemaining)
        assertFalse(uploaded.unlimitedTime)
        assertEquals(data.size.toLong(), progress.last())
        assertTrue(full.listFiles().any { it.id == uploaded.id })

        // Edit: limit + expiry + password
        val expiry = Instant.now().plusSeconds(86_400).epochSecond
        var f = full.modifyFile(uploaded.id, 3, expiry, PasswordChange.Set("geheim123"))
        assertEquals(3, f.downloadsRemaining)
        assertEquals(expiry, f.expireAt)
        assertTrue(f.isPasswordProtected)
        assertEquals("", f.urlHotlink)

        // Keep password, switch to unlimited
        f = full.modifyFile(uploaded.id, 0, 0, PasswordChange.Keep)
        assertTrue(f.unlimitedDownloads)
        assertTrue(f.unlimitedTime)
        assertTrue(f.isPasswordProtected)

        // Remove password
        f = full.modifyFile(uploaded.id, 0, 0, PasswordChange.Remove)
        assertFalse(f.isPasswordProtected)

        // Download (counter must not increase)
        var downloaded = ByteArray(0)
        full.download(uploaded.id) { channel, _ -> downloaded = channel.toInputStream().readBytes() }
        assertArrayEquals(data, downloaded)
        assertEquals(0, full.listFiles().first { it.id == uploaded.id }.downloadCount)

        // View-only key: every write action is rejected with a permission hint
        expectPermissionError(Action.DELETE, "Delete") { viewOnly.deleteFile(uploaded.id) }
        expectPermissionError(Action.EDIT, "Edit") { viewOnly.modifyFile(uploaded.id, 1, 0, PasswordChange.Keep) }
        expectPermissionError(Action.UPLOAD, "Upload") { viewOnly.config() }
        expectPermissionError(Action.DOWNLOAD, "Download") { viewOnly.download(uploaded.id) { _, _ -> } }

        // Delete
        full.deleteFile(uploaded.id)
        assertFalse(full.listFiles().any { it.id == uploaded.id })

        // Deleting again → 404 → „Datei existiert nicht mehr“
        val gone = runCatching { full.deleteFile(uploaded.id) }.exceptionOrNull()
        assertEquals(UiText.res(R.string.err_file_gone_title), ErrorMapping.forAction(Action.DELETE, gone!!).title)
    }

    private suspend fun expectPermissionError(action: Action, permission: String, block: suspend () -> Unit) {
        try {
            block()
            fail("$action should have been rejected")
        } catch (e: ApiException.Http) {
            assertEquals(401, e.status)
            val ui = ErrorMapping.forAction(action, e)
            assertEquals(UiText.res(action.noPermissionTitle), ui.title)
            assertEquals(UiText.res(R.string.err_permission_detail, permission), ui.detail)
        }
    }
}
