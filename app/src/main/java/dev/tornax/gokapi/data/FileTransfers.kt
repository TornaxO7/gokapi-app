package dev.tornax.gokapi.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.core.content.FileProvider
import dev.tornax.gokapi.data.api.GokapiApi
import dev.tornax.gokapi.data.api.dto.GokapiFile
import io.ktor.utils.io.jvm.javaio.toInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Downloads Gokapi files to the public Downloads folder or to the cache for sharing. */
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
            ?: error("Konnte keinen Eintrag in „Downloads“ anlegen")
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

    /** Downloads into the app cache and returns a `content://` URI for share intents. */
    suspend fun downloadForSharing(file: GokapiFile): Uri = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "shared/${file.id}").apply { mkdirs() }
        val target = File(dir, sanitize(file.name))
        if (!(target.exists() && target.length() == file.sizeBytes && file.sizeBytes > 0)) {
            val tmp = File(dir, target.name + ".part")
            try {
                api.download(file.id) { channel, _ ->
                    withContext(Dispatchers.IO) {
                        tmp.outputStream().use { out -> channel.toInputStream().use { it.copyTo(out) } }
                    }
                }
                tmp.renameTo(target)
            } finally {
                tmp.delete()
            }
        }
        FileProvider.getUriForFile(context, "${context.packageName}.files", target)
    }

    private fun sanitize(name: String): String =
        name.replace(Regex("[/\\\\:*?\"<>|\\x00-\\x1F]"), "_").ifBlank { "download" }
}
