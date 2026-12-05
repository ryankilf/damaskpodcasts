package uk.co.kilfeder.damask.podcasts.presentation.downloads

import uk.co.kilfeder.damask.podcasts.core.model.MEBIBYTE
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uk.co.kilfeder.damask.podcasts.core.downloads.AudioTransfer
import uk.co.kilfeder.damask.podcasts.core.downloads.Connection
import uk.co.kilfeder.damask.podcasts.core.downloads.DownloadFiles
import uk.co.kilfeder.damask.podcasts.core.downloads.DownloadRecord
import uk.co.kilfeder.damask.podcasts.core.downloads.DownloadRules
import uk.co.kilfeder.damask.podcasts.core.downloads.DownloadState
import uk.co.kilfeder.damask.podcasts.core.model.DownloadOrigin
import uk.co.kilfeder.damask.podcasts.core.model.EpisodeKey
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph

/** Below this much free space, downloads pause ("Waiting for space"). */
private const val RESERVE_BYTES = 200 * MEBIBYTE

/** While storage is full, look again this often. */
private const val SPACE_RETRY_MS = 60_000L

/** Progress reaches the screens at most this often. */
private const val PROGRESS_EVERY_MS = 500L

/** Free space is checked again after every this many bytes. */
private const val SPACE_CHECK_BYTES = 8 * MEBIBYTE

/**
 * Runs downloads one at a time: the first queued one the network allows, yours before auto
 * downloads, oldest request first. It stops one when it's cancelled or the network stops
 * allowing it (the part file stays, so it resumes), and pauses everything when space runs low.
 */
internal class DownloadQueue(
    private val graph: AppGraph,
    private val platform: DownloadPlatform,
    private val files: DownloadFiles,
    private val scope: CoroutineScope,
    private val transfer: AudioTransfer,
    private val now: () -> Long,
) {
    val progress = MutableStateFlow<Map<EpisodeKey, Progress>>(emptyMap())
    val running = MutableStateFlow<EpisodeKey?>(null)
    val spaceFull = MutableStateFlow(false)
    private val retry = MutableStateFlow(0)
    private var job: Job? = null

    fun start(
        records: StateFlow<Map<EpisodeKey, DownloadRecord>>,
        connection: StateFlow<Connection>,
        settings: StateFlow<DownloadSettings>,
    ) {
        scope.launch {
            combine(records, connection, settings, retry) { r, c, s, _ -> Triple(r, c, s) }
                .collect { (r, c, s) -> reconsider(r, c, s) }
        }
    }

    private fun reconsider(
        records: Map<EpisodeKey, DownloadRecord>,
        connection: Connection,
        settings: DownloadSettings,
    ) {
        fun runnable(record: DownloadRecord) =
            record.state == DownloadState.QUEUED && DownloadRules.hold(record, connection, settings.policy) == null
        val current = running.value
        if (job?.isActive == true && current != null && records[current]?.let(::runnable) == true) return
        job?.cancel()
        val next = records.values.filter(::runnable)
            .minWithOrNull(compareBy<DownloadRecord> { it.origin != DownloadOrigin.CHOSEN }.thenBy { it.requestedAtMs })
        running.value = next?.key
        job = next?.let { record -> scope.launch { run(record) } }
    }

    private suspend fun run(record: DownloadRecord) {
        if (platform.freeBytes() < RESERVE_BYTES) return waitForSpace()
        spaceFull.value = false
        val url = graph.onDb { graph.episodes.media(record.key) }?.url
            ?: return graph.onDb { graph.downloadRepository.markFailed(record.key) }
        val file = files.fileFor(record.key, url)
        val part = files.partFor(file)
        try {
            val bytes = transfer.fetch(url, part, progressFor(record.key))
            files.finish(part, file)
            graph.onDb { graph.downloadRepository.markDone(record.key, record.origin, file, bytes, now()) }
        } catch (cancelled: CancellationException) {
            // Cancelled by the listener (its row is gone): drop what we had. Paused: keep it to resume.
            if (graph.onDb { graph.downloadRepository.all() }.none { it.key == record.key }) files.delete(part)
            throw cancelled
        } catch (_: SpaceFull) {
            waitForSpace()
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") failure: Exception) {
            failed(record)
        } finally {
            progress.update { it - record.key }
        }
    }

    /** Reports progress (at most every [PROGRESS_EVERY_MS]) and stops when space runs low. */
    private fun progressFor(key: EpisodeKey): (Long, Long?) -> Unit {
        var shown = 0L
        var checked = 0L
        return { done, total ->
            if (done - checked > SPACE_CHECK_BYTES) {
                checked = done
                if (platform.freeBytes() < RESERVE_BYTES) throw SpaceFull()
            }
            val t = now()
            if (t - shown >= PROGRESS_EVERY_MS) {
                shown = t
                progress.update { it + (key to Progress(done, total)) }
            }
        }
    }

    /** Offline mid-download isn't a failure: it carries on when the network's back. */
    private suspend fun failed(record: DownloadRecord) {
        if (platform.network.value.type != NetworkType.NONE) {
            graph.onDb { graph.downloadRepository.markFailed(record.key) }
        } else {
            running.value = null
        }
    }

    /** Paused for space: looks again in a minute. */
    private fun waitForSpace() {
        spaceFull.value = true
        running.value = null
        scope.launch {
            delay(SPACE_RETRY_MS)
            retry.update { it + 1 }
        }
    }

    private class SpaceFull : Exception("Storage is nearly full")
}
