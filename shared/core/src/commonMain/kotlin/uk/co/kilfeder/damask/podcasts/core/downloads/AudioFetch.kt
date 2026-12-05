package uk.co.kilfeder.damask.podcasts.core.downloads

import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentLength
import io.ktor.http.isSuccess
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.discard
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import uk.co.kilfeder.damask.podcasts.core.feed.HttpClients

/** A request for audio that the server refused or broke off; [status] is its HTTP status, if it answered. */
class TransferFailed(val status: Int?, message: String) : Exception(message)

/**
 * An answer with audio in it, held open until [close]: read it with [read].
 */
class AudioBody internal constructor(
    /** Where the audio came from in the end: after redirects, and over HTTPS where it could be. */
    val url: String,
    /** The byte it starts at: what was asked for, or 0 when the server ignored the range. */
    val start: Long,
    /** How many bytes it has, if the server said. */
    val length: Long?,
    val headers: Map<String, List<String>>,
    private val channel: ByteReadChannel,
    private val release: () -> Unit,
) {
    /** Up to [count] bytes into [buffer]; -1 at the end. */
    suspend fun read(buffer: ByteArray, offset: Int, count: Int): Int = channel.readAvailable(buffer, offset, count)

    /** Throws away [bytes] from the front: to reach the byte asked for when the range was ignored. */
    suspend fun skip(bytes: Long) {
        if (bytes > 0 && channel.discard(bytes) < bytes) throw TransferFailed(null, "The connection closed early")
    }

    fun close() = release()
}

/**
 * Episode audio over the network, for downloads ([AudioTransfer]) and for the platform players'
 * streaming alike, so both go through one client with one set of rules: [HttpClients.audio]'s
 * user agent, redirects, HTTPS upgrade and retries.
 */
class AudioFetch(
    private val client: HttpClient = HttpClients.audio,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    /**
     * Opens [url] from byte [from], [length] bytes long (or to the end). Anything but audio throws
     * [TransferFailed]: an error status, a redirect left unfollowed, or nothing to range over (416).
     */
    suspend fun open(url: String, from: Long = 0, length: Long? = null): AudioBody {
        val ready = CompletableDeferred<AudioBody>()
        val done = CompletableDeferred<Unit>()
        // The response stays open while the body is read, so the request runs in its own coroutine
        // until close().
        val job = scope.launch {
            try {
                client.prepareGet(url) {
                    header(HttpHeaders.AcceptEncoding, "identity")
                    if (from > 0 || length != null) {
                        header(HttpHeaders.Range, "bytes=$from-${length?.let { from + it - 1 } ?: ""}")
                    }
                }.execute { response ->
                    ready.complete(bodyOf(response, from) { done.complete(Unit) })
                    done.await()
                }
            } catch (@Suppress("TooGenericExceptionCaught") failure: Throwable) {
                ready.completeExceptionally(failure)
                if (failure is CancellationException) throw failure
            }
        }
        return try {
            ready.await()
        } catch (cancelled: CancellationException) {
            job.cancel()
            throw cancelled
        }
    }

    private suspend fun bodyOf(response: HttpResponse, from: Long, release: () -> Unit): AudioBody {
        val status = response.status
        // Anything but 2xx isn't the audio: an error, or a redirect left unfollowed.
        if (!status.isSuccess()) throw TransferFailed(status.value, "The server said ${status.value}")
        return AudioBody(
            url = response.call.request.url.toString(),
            start = if (status == HttpStatusCode.PartialContent) from else 0L,
            length = response.contentLength(),
            headers = response.headers.entries().associate { it.key to it.value },
            channel = response.bodyAsChannel(),
            release = release,
        )
    }
}
