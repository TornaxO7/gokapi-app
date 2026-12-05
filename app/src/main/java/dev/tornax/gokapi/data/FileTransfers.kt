package dev.tornax.gokapi.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import dev.tornax.gokapi.data.api.GokapiApi
import dev.tornax.gokapi.data.api.dto.GokapiFile
import io.ktor.utils.io.jvm.javaio.toInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Downloads Gokapi files to the public Downloads folder. */
class FileTransfers(private val context: Context, private val api: GokapiApi) {

    /** Saves the file to „Downloads“ via MediaStore (no storage permission needed). */
    suspend fun saveToDownloads(file: GokapiFile): Uri = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, file.name)
            put(MediaStore.Downloads.MIME_TYPE, file.contentType.ifBlank { "application/octet-stream" })
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: error("Could not create an entry in Downloads")
        try {
            api.download(file.id) { channel, _ ->
                withContext(Dispatchers.IO) {
                    resolver.openOutputStream(uri)!!.use { out ->
                        channel.toInputStream().use { it.copyTo(out) }
                    }
                }
            }
            resolver.update(uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
            uri
        } catch (e: Throwable) {
            resolver.delete(uri, null, null)
            throw e
        }
    }

}
