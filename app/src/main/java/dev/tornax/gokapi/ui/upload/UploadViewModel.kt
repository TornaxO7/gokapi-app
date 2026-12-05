package dev.tornax.gokapi.ui.upload

import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.tornax.gokapi.AppContainer
import dev.tornax.gokapi.data.api.Action
import dev.tornax.gokapi.data.api.ApiException
import dev.tornax.gokapi.data.api.ErrorMapping
import dev.tornax.gokapi.data.api.GokapiApi
import dev.tornax.gokapi.data.api.UiError
import dev.tornax.gokapi.data.api.dto.GokapiFile
import dev.tornax.gokapi.data.upload.ChunkUploader
import dev.tornax.gokapi.data.upload.UploadOptions
import dev.tornax.gokapi.data.upload.UploadSource
import dev.tornax.gokapi.ui.Format
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SelectedFile(val uri: Uri, val name: String, val size: Long, val mimeType: String?)

enum class UploadField { FILE, DOWNLOADS, EXPIRY, PASSWORD }

class UploadViewModel(private val container: AppContainer) : ViewModel() {

    var selected by mutableStateOf<SelectedFile?>(null)
        private set

    var limitDownloads by mutableStateOf(true)
    var downloads by mutableStateOf("1")
    var expiry by mutableStateOf(true)
    var expiryDays by mutableStateOf("14")
    var usePassword by mutableStateOf(false)
    var password by mutableStateOf("")

    /** 0..1 while uploading, `null` otherwise. */
    var progress by mutableStateOf<Float?>(null)
        private set
    var error by mutableStateOf<UiError?>(null)
        private set
    var errorField by mutableStateOf<UploadField?>(null)
        private set

    /** Whether the screen should open the picker by itself (nothing selected, nothing shared). */
    var autoOpenPicker = true
        private set

    private var job: Job? = null

    init {
        container.pendingShare.value?.let { uri ->
            container.pendingShare.value = null
            autoOpenPicker = false
            select(uri)
        }
    }

    fun pickerOpened() {
        autoOpenPicker = false
    }

    fun clearError() {
        error = null
        errorField = null
    }

    fun select(uri: Uri) {
        clearError()
        viewModelScope.launch {
            selected = withContext(Dispatchers.IO) { describe(uri) }
            if (selected == null) {
                fail(UploadField.FILE, UiError("Datei nicht lesbar", "Die gewählte Datei konnte nicht geöffnet werden. Wähle sie erneut aus.", "ContentResolver.query($uri) → null"))
            }
        }
    }

    fun cancel() {
        job?.cancel()
    }

    fun upload(onDone: (GokapiFile) -> Unit) {
        val repo = container.repository.value ?: return
        val file = selected ?: run {
            fail(UploadField.FILE, UiError("Keine Datei gewählt", "Tippe auf „Ändern“, um eine Datei auszuwählen.", "validation: no file"))
            return
        }
        val options = validate() ?: return
        if (job?.isActive == true) return

        job = viewModelScope.launch {
            clearError()
            progress = 0f
            var lastProgress = 0f
            try {
                val config = repo.api.config()
                val maxBytes = config.maxFilesizeMb.toLong() * 1024 * 1024
                if (config.maxFilesizeMb > 0 && file.size > maxBytes) {
                    fail(
                        UploadField.FILE,
                        UiError(
                            "Datei zu groß",
                            "${file.name} ist ${Format.bytes(file.size)} groß, der Server erlaubt aber höchstens " +
                                "${config.maxFilesizeMb} MB pro Datei. Wähle eine kleinere Datei oder erhöhe das " +
                                "Limit (MaxFileSizeMB) in der Gokapi-Konfiguration.",
                            "GET /api/info/config → MaxFilesize: ${config.maxFilesizeMb}",
                        ),
                    )
                    return@launch
                }
                val resolver = container.appContext.contentResolver
                val source = UploadSource(file.name, file.size, file.mimeType) {
                    resolver.openInputStream(file.uri) ?: error("Datei konnte nicht geöffnet werden")
                }
                val uploaded = ChunkUploader(repo.api).upload(
                    source = source,
                    options = options,
                    chunkSize = ChunkUploader.chunkSizeFor(config.maxChunksizeMb),
                ) { sent, total ->
                    lastProgress = if (total == 0L) 1f else sent.toFloat() / total
                    progress = lastProgress
                }
                repo.add(uploaded)
                onDone(uploaded)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val mapped = ErrorMapping.forAction(Action.UPLOAD, e)
                error = if (e is ApiException.Network && lastProgress > 0f) {
                    mapped.copy(detail = "Die Verbindung ist bei ${(lastProgress * 100).toInt()} % abgerissen. " + mapped.detail)
                } else {
                    mapped
                }
                errorField = null
            } finally {
                progress = null
            }
        }
    }

    private fun validate(): UploadOptions? {
        val dl = if (limitDownloads) {
            downloads.trim().toIntOrNull()?.takeIf { it >= 1 } ?: run {
                fail(UploadField.DOWNLOADS, UiError("Ungültiges Download-Limit", "Gib eine Zahl ab 1 ein oder schalte „Limit downloads“ aus.", "validation: allowedDownloads = \"$downloads\""))
                return null
            }
        } else {
            null
        }
        val days = if (expiry) {
            expiryDays.trim().toIntOrNull()?.takeIf { it >= 1 } ?: run {
                fail(UploadField.EXPIRY, UiError("Ungültige Ablaufzeit", "Gib die Anzahl Tage ab 1 ein oder schalte „Expiry“ aus, damit die Datei unbegrenzt gespeichert bleibt.", "validation: expiryDays = \"$expiryDays\""))
                return null
            }
        } else {
            null
        }
        val pw = if (usePassword) {
            when {
                password.isEmpty() -> {
                    fail(UploadField.PASSWORD, UiError("Passwort fehlt", "Gib ein Passwort ein oder schalte „Password“ aus.", "validation: password empty"))
                    return null
                }
                !GokapiApi.isAsciiPrintable(password) -> {
                    fail(UploadField.PASSWORD, UiError("Passwort enthält Sonderzeichen", "Gokapi erwartet das Passwort als HTTP-Header – Umlaute, Emojis und andere Nicht-ASCII-Zeichen sind dort nicht erlaubt.", "validation: password contains non-ASCII characters"))
                    return null
                }
                else -> password
            }
        } else {
            null
        }
        return UploadOptions(allowedDownloads = dl, expiryDays = days, password = pw)
    }

    private fun fail(field: UploadField, err: UiError) {
        errorField = field
        error = err
    }

    private fun describe(uri: Uri): SelectedFile? {
        val resolver = container.appContext.contentResolver
        return runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val name = cursor.getString(0) ?: uri.lastPathSegment ?: "upload"
                val size = if (cursor.isNull(1)) -1L else cursor.getLong(1)
                SelectedFile(uri, name, if (size >= 0) size else measure(uri), resolver.getType(uri))
            }
        }.getOrNull()
    }

    /** Some providers do not report a size – count the bytes instead. */
    private fun measure(uri: Uri): Long =
        container.appContext.contentResolver.openInputStream(uri)?.use { input ->
            val buffer = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                total += n
            }
            total
        } ?: 0L
}
