package dev.tornax.gokapi.data.api

/** Everything that can go wrong when talking to a Gokapi server. */
sealed class ApiException(
    val method: String,
    val path: String,
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause) {

    /** The server answered with a non-2xx status. */
    class Http(
        method: String,
        path: String,
        val status: Int,
        val errorCode: Int?,
        val serverMessage: String,
    ) : ApiException(method, path, "$method $path → $status $serverMessage")

    /** Timeout, DNS failure, connection refused, TLS error … */
    class Network(
        method: String,
        path: String,
        val isTimeout: Boolean,
        cause: Throwable,
    ) : ApiException(method, path, "$method $path → ${describe(isTimeout, cause)}", cause)

    /** The server answered 2xx but with something that is not Gokapi JSON. */
    class InvalidResponse(
        method: String,
        path: String,
        val status: Int,
        cause: Throwable? = null,
    ) : ApiException(method, path, "$method $path → $status, keine gültige Gokapi-Antwort", cause)

    /** Raw one-line description shown in monospace in the error card. */
    val raw: String get() = message ?: "$method $path"

    companion object {
        private fun describe(isTimeout: Boolean, cause: Throwable): String =
            if (isTimeout) {
                "timeout after ${GokapiApi.REQUEST_TIMEOUT_MS / 1000} s"
            } else {
                cause.message?.takeIf { it.isNotBlank() } ?: cause::class.java.simpleName
            }
    }
}
