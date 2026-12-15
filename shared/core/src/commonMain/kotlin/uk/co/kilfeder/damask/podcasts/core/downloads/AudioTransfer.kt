package uk.co.kilfeder.damask.podcasts.core.downloads

import uk.co.kilfeder.damask.podcasts.core.model.KIBIBYTE
import io.ktor.http.HttpStatusCode
import io.ktor.client.HttpClient
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import okio.buffer
import okio.use

/**
 * Fetches an episode's audio into a file, carrying on from whatever is already in it (an HTTP
 * range request), so a download interrupted by a lost network or a killed app resumes. The
 * caller decides where; this only moves bytes.
 */
class AudioTransfer(
    private val audio: AudioFetch = AudioFetch(),
    private val fileSystem: FileSystem = FileSystem.SYSTEM,
) {
    constructor(client: HttpClient, fileSystem: FileSystem = FileSystem.SYSTEM) : this(AudioFetch(client), fileSystem)

    /**
     * Downloads [url] into [partPath], reporting (bytes so far, total if known) as it goes.
     * Returns the file's size once complete. Cancelling leaves the part file to resume from.
     */
    suspend fun fetch(url: String, partPath: String, onProgress: (Long, Long?) -> Unit): Long {
        val path = partPath.toPath()
        path.parent?.let(fileSystem::createDirectories)
        val existing = fileSystem.metadataOrNull(path)?.size ?: 0L
        val body = try {
            audio.open(url, from = existing)
        } catch (failure: TransferFailed) {
            // Asked for past the end: it's all here already.
            if (failure.status == HttpStatusCode.RequestedRangeNotSatisfiable.value && existing > 0) return existing
            throw failure
        }
        return try {
            // A server that ignored the range sends it all again; what's here may not match it
            // (ads differ fetch to fetch), so start again rather than skip.
            val resuming = body.start > 0
            copy(body, path, append = resuming, body.start, body.length?.let { it + body.start }, onProgress)
        } finally {
            body.close()
        }
    }

    private suspend fun copy(
        body: AudioBody,
        path: Path,
        append: Boolean,
        start: Long,
        total: Long?,
        onProgress: (Long, Long?) -> Unit,
    ): Long {
        val sink = (if (append) fileSystem.appendingSink(path) else fileSystem.sink(path)).buffer()
        var done = start
        val buffer = ByteArray(COPY_CHUNK_BYTES)
        sink.use {
            while (true) {
                val read = body.read(buffer, 0, buffer.size)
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

    companion object {
        /** How much audio is copied to a file at a time: a download, or Android's copy of what it streamed. */
        const val COPY_CHUNK_BYTES: Int = (64 * KIBIBYTE).toInt()
    }
}
