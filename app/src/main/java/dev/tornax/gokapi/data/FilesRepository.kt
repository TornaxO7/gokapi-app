package dev.tornax.gokapi.data

import dev.tornax.gokapi.data.api.GokapiApi
import dev.tornax.gokapi.data.api.PasswordChange
import dev.tornax.gokapi.data.api.dto.GokapiFile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * In-memory cache of the file list for one logged-in session, shared by all screens so that
 * details and edit see the same data without re-fetching.
 */
class FilesRepository(val api: GokapiApi) {

    private val _files = MutableStateFlow<List<GokapiFile>?>(null)

    /** `null` until the first successful load. */
    val files: StateFlow<List<GokapiFile>?> = _files.asStateFlow()

    suspend fun refresh(): List<GokapiFile> {
        val list = api.listFiles()
            .filterNot { it.isPendingDeletion }
            .sortedByDescending { it.uploadDate }
        _files.value = list
        return list
    }

    fun get(id: String): GokapiFile? = _files.value?.firstOrNull { it.id == id }

    suspend fun delete(id: String) {
        api.deleteFile(id)
        _files.update { list -> list?.filterNot { it.id == id } }
    }

    suspend fun modify(id: String, allowedDownloads: Int, expiryTimestamp: Long, password: PasswordChange): GokapiFile {
        val updated = api.modifyFile(id, allowedDownloads, expiryTimestamp, password)
        replace(updated)
        return updated
    }

    fun add(file: GokapiFile) {
        _files.update { list -> listOf(file) + (list ?: emptyList()).filterNot { it.id == file.id } }
    }

    private fun replace(file: GokapiFile) {
        _files.update { list -> list?.map { if (it.id == file.id) file else it } }
    }
}
