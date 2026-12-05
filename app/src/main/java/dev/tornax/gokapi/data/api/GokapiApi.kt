package dev.tornax.gokapi.data.api

import dev.tornax.gokapi.data.api.dto.ConfigInfo
import dev.tornax.gokapi.data.api.dto.ErrorBody
import dev.tornax.gokapi.data.api.dto.GokapiFile
import dev.tornax.gokapi.data.api.dto.UploadResult
import dev.tornax.gokapi.data.api.dto.VersionInfo
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.onUpload
import io.ktor.client.plugins.timeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.forms.formData
import io.ktor.client.request.forms.submitFormWithBinaryData
import io.ktor.client.request.header
import io.ktor.client.request.prepareRequest
import io.ktor.client.request.request
import io.ktor.client.request.url
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.isSuccess
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.Base64

/**
 * Thin client for the Gokapi REST API (v2.x).
 *
 * Gokapi expects most parameters as HTTP headers; only chunk uploads use multipart forms.
 * Every failure is reported as an [ApiException].
 */
class GokapiApi(
    private val client: HttpClient,
    serverUrl: String,
    private val apiKey: String,
) {
    val baseUrl: String = normalizeServerUrl(serverUrl)
    private val apiUrl = "$baseUrl/api"

    suspend fun version(): VersionInfo =
        decode(call(HttpMethod.Get, "/info/version"), "/info/version", HttpMethod.Get)

    suspend fun config(): ConfigInfo =
        decode(call(HttpMethod.Get, "/info/config"), "/info/config", HttpMethod.Get)

    /** All non-expired files. Gokapi returns `null` when there are none. */
    suspend fun listFiles(): List<GokapiFile> {
        val text = call(HttpMethod.Get, "/files/list")
        if (text.isBlank() || text.trim() == "null") return emptyList()
        return decode(text, "/files/list", HttpMethod.Get)
    }

    suspend fun deleteFile(id: String) {
        call(HttpMethod.Delete, "/files/delete") { header("id", id) }
    }

    /**
     * Changes download limit, expiry and password of a file.
     *
     * @param allowedDownloads remaining downloads, `0` = unlimited
     * @param expiryTimestamp unix seconds, `0` = never expires
     */
    suspend fun modifyFile(
        id: String,
        allowedDownloads: Int,
        expiryTimestamp: Long,
        password: PasswordChange,
    ): GokapiFile {
        val text = call(HttpMethod.Put, "/files/modify") {
            header("id", id)
            header("allowedDownloads", allowedDownloads.toString())
            header("expiryTimestamp", expiryTimestamp.toString())
            when (password) {
                PasswordChange.Keep -> header("originalPassword", "true")
                PasswordChange.Remove -> header("password", "")
                is PasswordChange.Set -> header("password", password.value)
            }
        }
        return decode(text, "/files/modify", HttpMethod.Put)
    }

    /**
     * Streams the file content to [consume]. The download counter is not increased.
     * [consume] receives the body channel and the content length (or -1 if unknown).
     */
    suspend fun download(id: String, consume: suspend (ByteReadChannel, Long) -> Unit) {
        val path = "/files/download/$id"
        try {
            client.prepareRequest {
                method = HttpMethod.Get
                url("$apiUrl$path")
                header("apikey", apiKey)
                header("increaseCounter", "false")
                timeout { requestTimeoutMillis = null; socketTimeoutMillis = REQUEST_TIMEOUT_MS }
            }.execute { response ->
                if (!response.status.isSuccess()) throw httpError(response, HttpMethod.Get, path)
                val length = response.headers[HttpHeaders.ContentLength]?.toLongOrNull() ?: -1L
                consume(response.bodyAsChannel(), length)
            }
        } catch (e: Throwable) {
            throw mapThrowable(e, HttpMethod.Get, path)
        }
    }

    /** Uploads one chunk of a file. [onProgress] reports bytes of *this* chunk sent so far. */
    suspend fun uploadChunk(
        uuid: String,
        totalSize: Long,
        offset: Long,
        bytes: ByteArray,
        length: Int,
        fileName: String,
        onProgress: (Long) -> Unit = {},
    ) {
        val path = "/chunk/add"
        try {
            val response = client.submitFormWithBinaryData(
                url = "$apiUrl$path",
                formData = formData {
                    append("uuid", uuid)
                    append("filesize", totalSize.toString())
                    append("offset", offset.toString())
                    append(
                        "file",
                        if (length == bytes.size) bytes else bytes.copyOf(length),
                        Headers.build {
                            append(HttpHeaders.ContentType, "application/octet-stream")
                            append(HttpHeaders.ContentDisposition, "filename=\"${asciiFallback(fileName)}\"")
                        },
                    )
                },
            ) {
                header("apikey", apiKey)
                timeout { requestTimeoutMillis = null; socketTimeoutMillis = UPLOAD_SOCKET_TIMEOUT_MS }
                onUpload { sent, _ -> onProgress(sent) }
            }
            if (!response.status.isSuccess()) throw httpError(response, HttpMethod.Post, path)
        } catch (e: Throwable) {
            throw mapThrowable(e, HttpMethod.Post, path)
        }
    }

    /**
     * Assembles the uploaded chunks into a file.
     *
     * @param allowedDownloads `0` = unlimited
     * @param expiryDays `0` = never expires
     */
    suspend fun completeUpload(
        uuid: String,
        fileName: String,
        totalSize: Long,
        contentType: String?,
        allowedDownloads: Int,
        expiryDays: Int,
        password: String?,
    ): GokapiFile {
        val path = "/chunk/complete"
        val text = call(HttpMethod.Post, path, timeoutMs = UPLOAD_SOCKET_TIMEOUT_MS) {
            header("uuid", uuid)
            header("filename", encodeHeaderValue(fileName))
            header("filesize", totalSize.toString())
            if (!contentType.isNullOrBlank()) header("contenttype", contentType)
            header("allowedDownloads", allowedDownloads.toString())
            header("expiryDays", expiryDays.toString())
            if (!password.isNullOrEmpty()) header("password", password)
        }
        val result: UploadResult = decode(text, path, HttpMethod.Post)
        return result.fileInfo ?: throw ApiException.InvalidResponse(HttpMethod.Post.value, "/api$path", 200)
    }

    // ---------------------------------------------------------------------------------------

    private suspend fun call(
        method: HttpMethod,
        path: String,
        timeoutMs: Long = REQUEST_TIMEOUT_MS,
        block: HttpRequestBuilder.() -> Unit = {},
    ): String {
        val response: HttpResponse
        val text: String
        try {
            response = client.request {
                this.method = method
                url("$apiUrl$path")
                header("apikey", apiKey)
                timeout { requestTimeoutMillis = timeoutMs }
                block()
            }
            if (!response.status.isSuccess()) throw httpError(response, method, path)
            text = response.bodyAsText()
        } catch (e: Throwable) {
            throw mapThrowable(e, method, path)
        }
        return text
    }

    private suspend fun httpError(response: HttpResponse, method: HttpMethod, path: String): ApiException.Http {
        val body = runCatching { response.bodyAsText() }.getOrDefault("")
        val parsed = runCatching { json.decodeFromString<ErrorBody>(body) }.getOrNull()
        val message = parsed?.errorMessage?.takeIf { it.isNotBlank() }
            ?: response.status.description
        return ApiException.Http(
            method = method.value,
            path = "/api$path",
            status = response.status.value,
            errorCode = parsed?.errorCode?.takeIf { it >= 0 },
            serverMessage = message,
        )
    }

    private fun mapThrowable(e: Throwable, method: HttpMethod, path: String): Throwable = when (e) {
        is ApiException, is CancellationException -> e
        is HttpRequestTimeoutException, is SocketTimeoutException ->
            ApiException.Network(method.value, "/api$path", isTimeout = true, cause = e)
        is IOException -> ApiException.Network(method.value, "/api$path", isTimeout = false, cause = e)
        else -> ApiException.Network(method.value, "/api$path", isTimeout = false, cause = e)
    }

    private inline fun <reified T> decode(text: String, path: String, method: HttpMethod): T = try {
        json.decodeFromString<T>(text)
    } catch (e: SerializationException) {
        throw ApiException.InvalidResponse(method.value, "/api$path", 200, e)
    } catch (e: IllegalArgumentException) {
        throw ApiException.InvalidResponse(method.value, "/api$path", 200, e)
    }

    companion object {
        const val REQUEST_TIMEOUT_MS = 30_000L
        const val UPLOAD_SOCKET_TIMEOUT_MS = 120_000L

        val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
            explicitNulls = false
        }

        /**
         * Accepts what users typically paste (`share.example.com/`, `https://x/admin`, `…/api/`)
         * and returns the bare base URL without trailing slash.
         */
        fun normalizeServerUrl(input: String): String {
            var url = input.trim()
            if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
                url = "https://$url"
            }
            url = url.trimEnd('/')
            for (suffix in listOf("/api", "/admin", "/login")) {
                if (url.endsWith(suffix, ignoreCase = true)) url = url.dropLast(suffix.length)
            }
            return url.trimEnd('/')
        }

        /** OkHttp only accepts ASCII header values – Gokapi understands a `base64:` prefix. */
        fun encodeHeaderValue(value: String): String =
            if (value.all { it.code in 0x20..0x7E }) {
                value
            } else {
                "base64:" + Base64.getEncoder().encodeToString(value.toByteArray(Charsets.UTF_8))
            }

        private fun asciiFallback(value: String): String =
            value.map { if (it.code in 0x20..0x7E && it != '"') it else '_' }.joinToString("")

        fun isAsciiPrintable(value: String): Boolean = value.all { it.code in 0x20..0x7E }
    }
}

/** How `/files/modify` should treat the password. */
sealed interface PasswordChange {
    data object Keep : PasswordChange
    data object Remove : PasswordChange
    data class Set(val value: String) : PasswordChange
}
