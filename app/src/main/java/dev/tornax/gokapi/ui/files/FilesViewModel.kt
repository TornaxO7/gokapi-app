package dev.tornax.gokapi.ui.files

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.tornax.gokapi.AppContainer
import dev.tornax.gokapi.data.api.Action
import dev.tornax.gokapi.data.api.ErrorMapping
import dev.tornax.gokapi.data.api.UiError
import dev.tornax.gokapi.data.api.dto.GokapiFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FilesViewModel(private val container: AppContainer) : ViewModel() {

    val query = MutableStateFlow("")

    var refreshing by mutableStateOf(false)
        private set
    var error by mutableStateOf<UiError?>(null)
        private set

    val serverUrl: String get() = container.repository.value?.api?.baseUrl.orEmpty()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val allFiles = container.repository.flatMapLatest { it?.files ?: flowOf(null) }

    /** `null` while the very first load is running. */
    val files: StateFlow<List<GokapiFile>?> = combine(allFiles, query) { list, q ->
        list?.filter { q.isBlank() || it.name.contains(q.trim(), ignoreCase = true) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        if (container.repository.value?.files?.value == null) refresh()
    }

    fun refresh() {
        val repo = container.repository.value ?: return
        viewModelScope.launch {
            refreshing = true
            try {
                repo.refresh()
                error = null
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                error = ErrorMapping.forAction(Action.LIST, e)
            } finally {
                refreshing = false
            }
        }
    }

    fun clearError() {
        error = null
    }

    fun logout(onDone: () -> Unit) {
        viewModelScope.launch {
            container.logout()
            onDone()
        }
    }
}
