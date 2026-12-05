package uk.co.kilfeder.damask.podcasts.presentation.playback

import uk.co.kilfeder.damask.podcasts.core.downloads.AudioBody
import uk.co.kilfeder.damask.podcasts.core.downloads.AudioFetch
import uk.co.kilfeder.damask.podcasts.core.downloads.TransferFailed
import uk.co.kilfeder.damask.podcasts.core.feed.DAMASK_USER_AGENT
import uk.co.kilfeder.damask.podcasts.core.feed.secureUrl

/**
 * Episode audio and video over the network for a platform's player (docs/playback.md ›
 * Networking): the same client, and so the same user agent, redirects, HTTPS upgrade and
 * retries, as downloads. A player that brings its own networking (desktop's FFmpeg) uses
 * [USER_AGENT] and [secure] so it at least asks the same way.
 */
class AudioStreams internal constructor(private val fetch: AudioFetch = AudioFetch()) {
    /**
     * Opens [url] at byte [from], [length] bytes long (or to the end). Starts at [from] even when
     * the server ignores the range. Throws [StreamRefused] when the server answers with anything
     * but audio; network failures are thrown as they come.
     */
    suspend fun open(url: String, from: Long, length: Long?): AudioStream {
        val body = try {
            fetch.open(url, from, length)
        } catch (refused: TransferFailed) {
            throw StreamRefused(refused.status, refused.message, refused)
        }
        try {
            body.skip(from - body.start)
        } catch (refused: TransferFailed) {
            body.close()
            throw StreamRefused(refused.status, refused.message, refused)
        }
        val length = body.length?.let { it - (from - body.start) }
        return AudioStream(body, length)
    }

    companion object {
        /** Sent to every host, which count listeners by app. */
        const val USER_AGENT: String = DAMASK_USER_AGENT

        /** [url] over HTTPS if it's plain `http://`: for handing an address to something else to fetch. */
        fun secure(url: String): String = secureUrl(url)
    }
}

/** One open answer: read until -1, then [close]. */
class AudioStream internal constructor(private val body: AudioBody, val length: Long?) {
    /** Where it came from in the end, after redirects. */
    val url: String get() = body.url

    val headers: Map<String, List<String>> get() = body.headers

    suspend fun read(buffer: ByteArray, offset: Int, count: Int): Int = body.read(buffer, offset, count)

    fun close() = body.close()
}

/** The server answered, but not with audio; [status] is its HTTP status (null: it sent nothing). */
class StreamRefused(val status: Int?, message: String?, cause: Throwable? = null) : Exception(message, cause)
