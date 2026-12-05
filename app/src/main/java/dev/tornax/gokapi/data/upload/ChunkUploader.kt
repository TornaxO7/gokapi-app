package dev.tornax.gokapi.data.upload

import dev.tornax.gokapi.data.api.GokapiApi
import dev.tornax.gokapi.data.api.dto.GokapiFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.util.UUID
import kotlin.coroutines.coroutineContext

/** A file chosen by the user. [open] must return a fresh stream positioned at the start. */
class UploadSource(
    val name: String,
    val size: Long,
    val mimeType: String?,
    val open: () -> InputStream,
)

/**
 * Settings from the upload screen.
 * @param allowedDownloads `null` = unlimited
 * @param expiryDays `null` = never expires
 */
data class UploadOptions(
    val allowedDownloads: Int?,
    val expiryDays: Int?,
    val password: String?,
)

/** Uploads a file via `/chunk/add` + `/chunk/complete`, sequentially, reporting progress. */
class ChunkUploader(private val api: GokapiApi) {

    suspend fun upload(
        source: UploadSource,
        options: UploadOptions,
        chunkSize: Int,
        onProgress: (sent: Long, total: Long) -> Unit,
    ): GokapiFile {
        require(chunkSize > 0) { "chunkSize must be positive" }
        val uuid = UUID.randomUUID().toString()
        val total = source.size
        val buffer = ByteArray(chunkSize)
        var offset = 0L

        withContext(Dispatchers.IO) {
            source.open().use { input ->
                while (offset < total) {
                    coroutineContext.ensureActive()
                    val read = input.readChunk(buffer)
                    if (read <= 0) break
                    val chunkOffset = offset
                    api.uploadChunk(
                        uuid = uuid,
                        totalSize = total,
                        offset = chunkOffset,
                        bytes = buffer,
                        length = read,
                        fileName = source.name,
                    ) { sent -> onProgress((chunkOffset + sent).coerceAtMost(total), total) }
                    offset += read
                    onProgress(offset.coerceAtMost(total), total)
                }
            }
        }
        check(offset == total) { "Datei hat sich während des Uploads geändert ($offset von $total Bytes gelesen)" }

        return api.completeUpload(
            uuid = uuid,
            fileName = source.name,
            totalSize = total,
            contentType = source.mimeType,
            allowedDownloads = options.allowedDownloads ?: 0,
            expiryDays = options.expiryDays ?: 0,
            password = options.password,
        )
    }

    companion object {
        private const val MB = 1024 * 1024

        /** Upper bound for a chunk held in memory. */
        const val MAX_CHUNK_MB = 16

        /** Fallback when the server does not report a chunk size (Gokapi default is 45 MB). */
        const val DEFAULT_CHUNK_MB = 16

        /** Chunk size in bytes: the server's maximum, capped to keep memory usage reasonable. */
        fun chunkSizeFor(serverMaxChunkMb: Int): Int {
            val mb = if (serverMaxChunkMb <= 0) DEFAULT_CHUNK_MB else minOf(serverMaxChunkMb, MAX_CHUNK_MB)
            return mb * MB
        }

        /** Fills [buffer] as far as possible; returns bytes read or -1 at end of stream. */
        internal fun InputStream.readChunk(buffer: ByteArray): Int {
            var total = 0
            while (total < buffer.size) {
                val n = read(buffer, total, buffer.size - total)
                if (n < 0) break
                total += n
            }
            return if (total == 0) -1 else total
        }
    }
}
