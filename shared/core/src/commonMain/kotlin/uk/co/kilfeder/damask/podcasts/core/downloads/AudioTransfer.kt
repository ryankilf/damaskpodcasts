package uk.co.kilfeder.damask.podcasts.core.downloads

import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentLength
import io.ktor.http.isSuccess
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readAvailable
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import okio.buffer
import okio.use
import uk.co.kilfeder.damask.podcasts.core.feed.HttpClients

private const val CHUNK_BYTES = 64 * 1024

/** A download that the server refused or broke off; [status] is its HTTP status, if it answered. */
class TransferFailed(val status: Int?, message: String) : Exception(message)

/**
 * Fetches an episode's audio into a file, carrying on from whatever is already in it (an HTTP
 * range request), so a download interrupted by a lost network or a killed app resumes. The
 * caller decides where; this only moves bytes.
 */
class AudioTransfer(
    private val client: HttpClient = HttpClients.audio,
    private val fileSystem: FileSystem = FileSystem.SYSTEM,
) {
    /**
     * Downloads [url] into [partPath], reporting (bytes so far, total if known) as it goes.
     * Returns the file's size once complete. Cancelling leaves the part file to resume from.
     */
    suspend fun fetch(url: String, partPath: String, onProgress: (Long, Long?) -> Unit): Long {
        val path = partPath.toPath()
        path.parent?.let(fileSystem::createDirectories)
        val existing = fileSystem.metadataOrNull(path)?.size ?: 0L
        return client.prepareGet(url) {
            if (existing > 0) header(HttpHeaders.Range, "bytes=$existing-")
        }.execute { response ->
            val status = response.status
            when {
                // Asked for past the end: it's all here already.
                status == HttpStatusCode.RequestedRangeNotSatisfiable && existing > 0 -> existing
                // Anything but 2xx isn't the audio: an error, or a redirect left unfollowed.
                !status.isSuccess() -> throw TransferFailed(status.value, "The server said ${status.value}")
                else -> {
                    val resuming = status == HttpStatusCode.PartialContent
                    val start = if (resuming) existing else 0L
                    val total = response.contentLength()?.let { it + start }
                    copy(response.bodyAsChannel(), path, append = resuming, start, total, onProgress)
                }
            }
        }
    }

    private suspend fun copy(
        body: ByteReadChannel,
        path: Path,
        append: Boolean,
        start: Long,
        total: Long?,
        onProgress: (Long, Long?) -> Unit,
    ): Long {
        val sink = (if (append) fileSystem.appendingSink(path) else fileSystem.sink(path)).buffer()
        var done = start
        val buffer = ByteArray(CHUNK_BYTES)
        sink.use {
            while (true) {
                val read = body.readAvailable(buffer, 0, buffer.size)
                if (read < 0) break
                if (read > 0) {
                    it.write(buffer, 0, read)
                    done += read
                    onProgress(done, total)
                }
            }
        }
        if (total != null && done < total) throw TransferFailed(null, "The connection closed early")
        if (done == 0L) throw TransferFailed(null, "The server sent nothing")
        return done
    }
}
