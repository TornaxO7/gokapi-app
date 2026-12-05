package dev.tornax.gokapi.data.api.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A file as returned by `/api/files/list` (Gokapi `FileApiOutput`). */
@Serializable
data class GokapiFile(
    @SerialName("Id") val id: String,
    @SerialName("Name") val name: String,
    @SerialName("Size") val size: String = "",
    @SerialName("SizeBytes") val sizeBytes: Long = 0,
    @SerialName("ContentType") val contentType: String = "",
    @SerialName("UrlDownload") val urlDownload: String = "",
    @SerialName("UrlHotlink") val urlHotlink: String = "",
    @SerialName("UploadDate") val uploadDate: Long = 0,
    @SerialName("ExpireAt") val expireAt: Long = 0,
    @SerialName("ExpireAtString") val expireAtString: String = "",
    @SerialName("DownloadsRemaining") val downloadsRemaining: Int = 0,
    @SerialName("DownloadCount") val downloadCount: Int = 0,
    @SerialName("UnlimitedDownloads") val unlimitedDownloads: Boolean = false,
    @SerialName("UnlimitedTime") val unlimitedTime: Boolean = false,
    @SerialName("IsPasswordProtected") val isPasswordProtected: Boolean = false,
    @SerialName("IsEndToEndEncrypted") val isEndToEndEncrypted: Boolean = false,
    @SerialName("RequiresClientSideDecryption") val requiresClientSideDecryption: Boolean = false,
    @SerialName("IsPendingDeletion") val isPendingDeletion: Boolean = false,
    @SerialName("IsFileRequest") val isFileRequest: Boolean = false,
)

/** `/api/info/version` */
@Serializable
data class VersionInfo(
    @SerialName("Version") val version: String = "",
    @SerialName("VersionInt") val versionInt: Int = 0,
)

/** `/api/info/config` – sizes are in MB. */
@Serializable
data class ConfigInfo(
    @SerialName("MaxFilesize") val maxFilesizeMb: Int = 0,
    @SerialName("MaxChunksize") val maxChunksizeMb: Int = 0,
    @SerialName("EndToEndEncryptionEnabled") val endToEndEncryptionEnabled: Boolean = false,
)

/** `/api/chunk/complete` (blocking) */
@Serializable
data class UploadResult(
    @SerialName("Result") val result: String = "",
    @SerialName("FileInfo") val fileInfo: GokapiFile? = null,
)

/** Error body produced by Gokapi's `sendError`. */
@Serializable
data class ErrorBody(
    @SerialName("Result") val result: String = "",
    @SerialName("ErrorMessage") val errorMessage: String = "",
    @SerialName("ErrorCode") val errorCode: Int = -1,
)

/** Subset of Gokapi's `errorcodes` package that the app reacts to. */
object GokapiErrorCode {
    const val INVALID_API_KEY = 2
    const val ADMIN_ONLY = 3
    const val NOT_FOUND = 5
    const val NO_PERMISSION = 6
    const val FILE_TOO_LARGE = 9
    const val RATE_LIMITED = 16
}
