package dev.tornax.gokapi.ui.detail

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.tornax.gokapi.AppContainer
import dev.tornax.gokapi.data.FileTransfers
import dev.tornax.gokapi.data.api.Action
import dev.tornax.gokapi.data.api.ErrorMapping
import dev.tornax.gokapi.data.api.UiError
import dev.tornax.gokapi.data.api.dto.GokapiFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class Busy { DOWNLOAD, EMAIL, DELETE }

class DetailViewModel(private val container: AppContainer, val fileId: String) : ViewModel() {

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val file: StateFlow<GokapiFile?> = container.repository
        .flatMapLatest { repo -> repo?.files?.map { list -> list?.firstOrNull { it.id == fileId } } ?: flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, container.repository.value?.get(fileId))

    var busy by mutableStateOf<Busy?>(null)
        private set
    var error by mutableStateOf<UiError?>(null)
        private set

    fun clearError() {
        error = null
    }

    fun showError(err: UiError) {
        error = err
    }

    fun download(onSaved: () -> Unit) = run(Busy.DOWNLOAD, Action.DOWNLOAD) { repo, f ->
        FileTransfers(container.appContext, repo.api).saveToDownloads(f)
        onSaved()
    }

    fun prepareEmail(onReady: (Uri, GokapiFile) -> Unit) = run(Busy.EMAIL, Action.DOWNLOAD) { repo, f ->
        val uri = FileTransfers(container.appContext, repo.api).downloadForSharing(f)
        onReady(uri, f)
    }

    fun delete(onDeleted: () -> Unit) = run(Busy.DELETE, Action.DELETE) { repo, f ->
        repo.delete(f.id)
        onDeleted()
    }

    private fun run(
        kind: Busy,
        action: Action,
        block: suspend (dev.tornax.gokapi.data.FilesRepository, GokapiFile) -> Unit,
    ) {
        val repo = container.repository.value ?: return
        val f = file.value ?: return
        if (busy != null) return
        viewModelScope.launch {
            busy = kind
            error = null
            try {
                block(repo, f)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                error = ErrorMapping.forAction(action, e)
            } finally {
                busy = null
            }
        }
    }
}
