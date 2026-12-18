package com.example.core

import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * Errors the UI can explain. [message] is written for people, not developers.
 */
sealed class DockError(val message: String) {
    data object Offline : DockError("You're offline. Showing the last saved data.")
    data object Timeout : DockError("The server took too long to answer. Try again in a moment.")
    data class Server(val code: Int) : DockError("The server had a problem ($code). Try again later.")
    data class Rejected(val code: Int) : DockError(
        if (code == 401 || code == 403) "The server refused the request. Check the address or key." else "The request wasn't accepted ($code)."
    )
    data object Secure : DockError("A secure connection couldn't be made.")
    data class Unexpected(val detail: String?) : DockError("Something went wrong.")

    companion object {
        fun from(t: Throwable): DockError = when (t) {
            is HttpStatusException -> if (t.code >= 500) Server(t.code) else Rejected(t.code)
            is UnknownHostException -> Offline
            is SocketTimeoutException -> Timeout
            is SSLException -> Secure
            is OfflineException -> Offline
            is IOException -> Offline
            else -> Unexpected(t.message)
        }
    }
}

/** Thrown for non-2xx responses so callers can tell server errors from network errors. */
class HttpStatusException(val code: Int, message: String = "HTTP $code") : IOException(message)

/** No network and nothing usable in the cache. */
class OfflineException : IOException("offline and not cached")

/**
 * Throws [OfflineException] for OkHttp's synthetic 504 (offline, cache miss) and
 * [HttpStatusException] for other non-2xx responses.
 */
fun okhttp3.Response.requireSuccess(): okhttp3.Response {
    if (isSuccessful) return this
    if (code == 504 && networkResponse == null) throw OfflineException()
    throw HttpStatusException(code)
}
