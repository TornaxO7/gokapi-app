package dev.tornax.gokapi.ui.login

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.tornax.gokapi.AppContainer
import dev.tornax.gokapi.data.api.ApiException
import dev.tornax.gokapi.data.api.ErrorMapping
import dev.tornax.gokapi.data.api.UiError
import kotlinx.coroutines.launch

enum class LoginField { SERVER, TOKEN }

class LoginViewModel(private val container: AppContainer) : ViewModel() {

    var serverUrl by mutableStateOf("")
    var token by mutableStateOf("")
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<UiError?>(null)
        private set
    var errorField by mutableStateOf<LoginField?>(null)
        private set

    init {
        viewModelScope.launch {
            if (serverUrl.isEmpty()) serverUrl = container.credentialStore.lastServerUrl().orEmpty()
        }
    }

    fun clearError() {
        error = null
        errorField = null
    }

    fun login(onSuccess: () -> Unit) {
        val url = serverUrl.trim()
        val key = token.trim()
        when {
            url.isEmpty() -> {
                fail(LoginField.SERVER, UiError("Server-URL fehlt", "Gib die Adresse deiner Gokapi-Instanz ein, z. B. https://share.example.com.", "validation: server url empty"))
                return
            }
            key.isEmpty() -> {
                fail(LoginField.TOKEN, UiError("API-Token fehlt", "Lege in Gokapi unter „API“ einen Key an und füge ihn hier ein.", "validation: api token empty"))
                return
            }
        }
        val api = runCatching { container.createApi(url, key) }.getOrElse {
            fail(LoginField.SERVER, UiError("Ungültige Server-URL", "Die Adresse konnte nicht gelesen werden. Beispiel: https://share.example.com", "validation: $url"))
            return
        }
        loading = true
        clearError()
        viewModelScope.launch {
            try {
                // /info/version needs a valid key but no permission → distinguishes server vs. token problems.
                api.version()
                // /files/list needs „View“ – the app is useless without it.
                api.listFiles()
                container.startSession(api, key)
                serverUrl = api.baseUrl
                onSuccess()
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                val field = when {
                    e is ApiException.Http && (e.status == 401 || e.status == 429) -> LoginField.TOKEN
                    else -> LoginField.SERVER
                }
                fail(field, ErrorMapping.forLogin(e))
            } finally {
                loading = false
            }
        }
    }

    private fun fail(field: LoginField, err: UiError) {
        errorField = field
        error = err
    }
}
