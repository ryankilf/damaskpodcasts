package uk.co.kilfeder.damask.podcasts.presentation.downloads

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import uk.co.kilfeder.damask.podcasts.core.downloads.DownloadRules
import uk.co.kilfeder.damask.podcasts.core.downloads.DownloadState
import uk.co.kilfeder.damask.podcasts.core.model.DownloadOrigin
import uk.co.kilfeder.damask.podcasts.core.model.HOUR_MS
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph
import uk.co.kilfeder.damask.podcasts.presentation.app.freshRotation

/** A sweep waits for the library to settle this long (a feed refresh writes in bursts). */
private const val SETTLE_MS = 10_000L

/** And runs at least this often while the app is alive. */
private const val EVERY_MS = 6 * HOUR_MS

/**
 * Auto download and auto delete (spec › Storage): what the rules say to fetch and to remove, and
 * stray files cleared. Runs at start, when the library settles after a change, and every few hours.
 */
internal class DownloadSweep(
    private val graph: AppGraph,
    private val downloads: Downloads,
    private val scope: CoroutineScope,
) {
    private val mutex = Mutex()

    @OptIn(FlowPreview::class)
    fun start() {
        scope.launch {
            merge(graph.library.drop(1).map { }, downloads.connection.map { })
                .debounce(SETTLE_MS)
                .collect { sweep() }
        }
        scope.launch {
            while (true) {
                sweep()
                delay(EVERY_MS)
            }
        }
    }

    /**
     * Runs [block] with no sweep in between: for a change a sweep could undo half-way, such as
     * Keep (a file written before its record, or an auto download made yours after the sweep read it).
     */
    suspend fun <T> between(block: suspend () -> T): T = mutex.withLock { block() }

    suspend fun sweep() = mutex.withLock {
        requeueBroken()
        // Records before the library: a record's episode is stored before the record is, so the
        // library read after has it. The other way round, one asked for in between would look
        // like an episode that's gone, and be deleted.
        val all = graph.onDb { graph.downloadRepository.all() }
        val rotation = graph.freshRotation()
        val library = rotation.library
        val policy = downloads.settings.value.policy
        val expired = DownloadRules.toDelete(all, library, graph.rules, policy, graph.wallClockMs()).toSet()
        val left = all.filter { it.key !in expired }.associateBy { it.key }
        val plan = DownloadRules.autoPlan(rotation.upNext(), left, library, policy)
        downloads.remove(expired + plan.drop)
        graph.onDb {
            plan.fetch.forEach {
                graph.downloadRepository.request(it, DownloadOrigin.AUTO, mobileOk = false, nowMs = graph.wallClockMs())
            }
        }
        clearStrays()
    }

    /**
     * Downloads that say they're done but whose file is gone or empty (deleted from outside, or
     * saved empty by an older build) go back in the queue, as they were asked for.
     */
    private suspend fun requeueBroken() {
        val broken = graph.onDb { graph.downloadRepository.all() }.filter { record ->
            record.state == DownloadState.DONE && (record.path?.let(downloads.files::sizeOf) ?: 0L) == 0L
        }
        broken.forEach { record -> record.path?.let(downloads.files::delete) }
        graph.onDb {
            broken.forEach { record ->
                graph.downloadRepository.markFailed(record.key)
                graph.downloadRepository.request(record.key, record.origin, record.mobileOk, record.requestedAtMs)
            }
        }
    }

    /** Files nothing points to: left by a crash, a killed download or a deleted row. */
    private suspend fun clearStrays() {
        val records = graph.onDb { graph.downloadRepository.all() }
        // Every row's file and part file, done or not: a download finishing now has its file
        // before its row says so.
        val keep = records.flatMap { record ->
            val url = graph.onDb { graph.episodes.media(record.key) }?.url
            val file = url?.let { downloads.files.fileFor(record.key, it) }
            listOfNotNull(record.path, file, file?.let(downloads.files::partFor))
        }.toSet()
        downloads.files.strays(keep).forEach(downloads.files::delete)
    }
}
