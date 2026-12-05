package dev.tornax.gokapi

import android.content.Context
import android.net.Uri
import dev.tornax.gokapi.data.FilesRepository
import dev.tornax.gokapi.data.api.GokapiApi
import dev.tornax.gokapi.data.settings.CredentialStore
import dev.tornax.gokapi.data.settings.Credentials
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Manual dependency container, created once in [GokapiApplication]. */
class AppContainer(context: Context) {

    val appContext: Context = context.applicationContext

    val httpClient: HttpClient = HttpClient(OkHttp) {
        expectSuccess = false
        followRedirects = true
        install(HttpTimeout) {
            requestTimeoutMillis = GokapiApi.REQUEST_TIMEOUT_MS
            connectTimeoutMillis = 15_000
            socketTimeoutMillis = GokapiApi.REQUEST_TIMEOUT_MS
        }
    }

    val credentialStore = CredentialStore(appContext)

    private val _repository = MutableStateFlow<FilesRepository?>(null)

    /** Repository of the logged-in session, `null` when logged out. */
    val repository: StateFlow<FilesRepository?> = _repository.asStateFlow()

    fun requireRepository(): FilesRepository =
        checkNotNull(_repository.value) { "Nicht angemeldet" }

    /** A file shared into the app („Teilen → Gokapi“) waiting to be uploaded. */
    val pendingShare = MutableStateFlow<Uri?>(null)

    fun createApi(serverUrl: String, apiKey: String) = GokapiApi(httpClient, serverUrl, apiKey)

    /** Restores a saved session; returns `true` if credentials were found. */
    suspend fun restoreSession(): Boolean {
        val creds = credentialStore.current() ?: return false
        _repository.value = FilesRepository(createApi(creds.serverUrl, creds.apiKey))
        return true
    }

    suspend fun startSession(api: GokapiApi, apiKey: String) {
        credentialStore.save(Credentials(api.baseUrl, apiKey))
        _repository.value = FilesRepository(api)
    }

    suspend fun logout() {
        credentialStore.clearApiKey()
        _repository.value = null
    }
}
