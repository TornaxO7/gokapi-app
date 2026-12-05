package dev.tornax.gokapi.ui.edit

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.tornax.gokapi.AppContainer
import dev.tornax.gokapi.data.api.Action
import dev.tornax.gokapi.data.api.ErrorMapping
import dev.tornax.gokapi.data.api.GokapiApi
import dev.tornax.gokapi.data.api.PasswordChange
import dev.tornax.gokapi.data.api.UiError
import dev.tornax.gokapi.data.api.dto.GokapiFile
import dev.tornax.gokapi.ui.Format
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

enum class EditField { DOWNLOADS, EXPIRY, PASSWORD }

class EditViewModel(private val container: AppContainer, fileId: String) : ViewModel() {

    val file: GokapiFile? = container.repository.value?.get(fileId)

    var limitDownloads by mutableStateOf(file?.let { !it.unlimitedDownloads } ?: true)
    var downloads by mutableStateOf(file?.takeIf { !it.unlimitedDownloads }?.downloadsRemaining?.toString() ?: "1")
    var expiry by mutableStateOf(file?.let { !it.unlimitedTime } ?: true)
    var expiryEpoch by mutableStateOf(
        file?.takeIf { !it.unlimitedTime }?.expireAt
            ?: Instant.now().plus(14, ChronoUnit.DAYS).truncatedTo(ChronoUnit.HOURS).epochSecond,
    )
    var usePassword by mutableStateOf(file?.isPasswordProtected ?: false)
    var password by mutableStateOf("")

    /** The file already has a password → empty field means „keep it“. */
    val hasExistingPassword: Boolean = file?.isPasswordProtected ?: false

    var saving by mutableStateOf(false)
        private set
    var error by mutableStateOf<UiError?>(null)
        private set
    var errorField by mutableStateOf<EditField?>(null)
        private set

    fun clearError() {
        error = null
        errorField = null
    }

    fun save(onSaved: () -> Unit) {
        val f = file ?: return
        val repo = container.repository.value ?: return
        val request = validate(Instant.now().epochSecond) ?: return
        viewModelScope.launch {
            saving = true
            clearError()
            try {
                repo.modify(f.id, request.allowedDownloads, request.expiryTimestamp, request.password)
                onSaved()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                error = ErrorMapping.forAction(Action.EDIT, e)
            } finally {
                saving = false
            }
        }
    }

    data class ModifyRequest(val allowedDownloads: Int, val expiryTimestamp: Long, val password: PasswordChange)

    /** Returns the request to send, or sets [error] and returns `null`. */
    fun validate(nowEpoch: Long): ModifyRequest? {
        val allowed = if (limitDownloads) {
            val n = downloads.trim().toIntOrNull()
            if (n == null || n < 1) {
                fail(
                    EditField.DOWNLOADS,
                    UiError(
                        "Ungültiges Download-Limit",
                        "Gib eine Zahl ab 1 ein oder schalte „Limit downloads“ aus, damit die Datei unbegrenzt oft geladen werden kann.",
                        "validation: allowedDownloads = \"$downloads\"",
                    ),
                )
                return null
            }
            n
        } else {
            0
        }

        val expiryTs = if (expiry) {
            if (expiryEpoch <= nowEpoch) {
                val shown = Format.dateTime(expiryEpoch)
                fail(
                    EditField.EXPIRY,
                    UiError(
                        "Ablaufdatum liegt in der Vergangenheit",
                        "Das gewählte Datum ($shown) ist bereits vorbei. Die Datei würde sofort gelöscht. Wähle ein " +
                            "Datum in der Zukunft oder schalte „Expiry“ aus, damit die Datei unbegrenzt gespeichert bleibt.",
                        "validation: expiry ${isoLocal(expiryEpoch)} < now",
                    ),
                )
                return null
            }
            expiryEpoch
        } else {
            0L
        }

        val pw = when {
            !usePassword -> PasswordChange.Remove
            password.isEmpty() && hasExistingPassword -> PasswordChange.Keep
            password.isEmpty() -> {
                fail(
                    EditField.PASSWORD,
                    UiError(
                        "Passwort fehlt",
                        "Gib ein Passwort ein oder schalte „Password“ aus.",
                        "validation: password empty",
                    ),
                )
                return null
            }
            !GokapiApi.isAsciiPrintable(password) -> {
                fail(
                    EditField.PASSWORD,
                    UiError(
                        "Passwort enthält Sonderzeichen",
                        "Gokapi erwartet das Passwort als HTTP-Header – Umlaute, Emojis und andere Nicht-ASCII-Zeichen " +
                            "sind dort nicht erlaubt. Verwende nur Buchstaben A–Z, Ziffern und gängige Sonderzeichen.",
                        "validation: password contains non-ASCII characters",
                    ),
                )
                return null
            }
            else -> PasswordChange.Set(password)
        }
        return ModifyRequest(allowed, expiryTs, pw)
    }

    private fun fail(field: EditField, err: UiError) {
        errorField = field
        error = err
    }

    private fun isoLocal(epoch: Long): String =
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm").format(Instant.ofEpochSecond(epoch).atZone(ZoneId.systemDefault()))
}
