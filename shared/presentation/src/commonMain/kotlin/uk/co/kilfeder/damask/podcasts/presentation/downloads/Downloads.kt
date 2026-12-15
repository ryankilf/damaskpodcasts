package uk.co.kilfeder.damask.podcasts.presentation.downloads

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uk.co.kilfeder.damask.podcasts.core.downloads.AudioTransfer
import uk.co.kilfeder.damask.podcasts.core.downloads.Connection
import uk.co.kilfeder.damask.podcasts.core.downloads.DownloadFiles
import uk.co.kilfeder.damask.podcasts.core.downloads.DownloadRecord
import uk.co.kilfeder.damask.podcasts.core.downloads.DownloadState
import uk.co.kilfeder.damask.podcasts.core.downloads.NetworkKind
import uk.co.kilfeder.damask.podcasts.core.model.DownloadOrigin
import uk.co.kilfeder.damask.podcasts.core.model.EpisodeKey
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph

/**
 * Downloads on this device (spec › Storage): the one place that asks for, keeps, removes and
 * runs them. Screens read [view]; the queue ([DownloadQueue]) and the sweeps ([DownloadSweep])
 * run in the background for the life of the process.
 */
internal class Downloads(
    private val graph: AppGraph,
    val platform: DownloadPlatform,
    private val scope: CoroutineScope,
    transfer: AudioTransfer = AudioTransfer(),
) {
    val files = DownloadFiles(platform.directory)
    private val queue = DownloadQueue(graph, platform, files, scope, transfer, graph.wallClockMs)
    private val sweeps = DownloadSweep(graph, this, scope)

    val records: StateFlow<Map<EpisodeKey, DownloadRecord>> = graph.downloadRepository
        .observeAll(graph.dbDispatcher).map { all -> all.associateBy { it.key } }
        .stateIn(scope, SharingStarted.Eagerly, emptyMap())

    val connection: StateFlow<Connection> = platform.network
        .map { Connection(it.type.toKind(), it.dataSaver) }
        .stateIn(scope, SharingStarted.Eagerly, Connection(platform.network.value.type.toKind()))

    val settings: StateFlow<DownloadSettings> = graph.preferences.downloads
        .stateIn(scope, SharingStarted.Eagerly, DownloadSettings())

    /**
     * Deleted but still undoable ([DownloadRequests.deleteWithUndo]): gone from [view], so every
     * screen shows them as not downloaded, though the files stay until the Undo has passed.
     */
    val deleting = MutableStateFlow<Set<EpisodeKey>>(emptySet())

    val view: StateFlow<DownloadsView> = combine(
        combine(records, queue.progress, queue.running, queue.spaceFull, ::Partial),
        connection,
        settings,
        platform.cache.complete,
        deleting,
    ) { part, connection, settings, temporary, deleting ->
        DownloadsView(
            available = platform.available,
            records = part.records - deleting,
            progress = part.progress,
            running = part.running,
            connection = connection,
            settings = settings,
            temporary = temporary,
            spaceFull = part.spaceFull,
            freeBytes = platform.freeBytes(),
        )
    }.stateIn(scope, SharingStarted.Eagerly, DownloadsView(available = platform.available))

    private data class Partial(
        val records: Map<EpisodeKey, DownloadRecord>,
        val progress: Map<EpisodeKey, Progress>,
        val running: EpisodeKey?,
        val spaceFull: Boolean,
    )

    /** Starts the queue and the sweeps. Once per process. */
    fun start() {
        if (!platform.available) return
        queue.start(records, connection, settings)
        sweeps.start()
        scope.launch {
            records.map { all -> all.values.any { it.state == DownloadState.QUEUED } }
                .distinctUntilChanged()
                .collect(platform::onPendingChanged)
        }
    }

    /** Runs auto download and auto delete now ([AppGraph.sweepDownloads]). */
    suspend fun sweepNow() = sweeps.sweep()

    /** Asks for these downloads; [mobileOk] = "Download now on mobile data". */
    suspend fun request(keys: Collection<EpisodeKey>, mobileOk: Boolean) = graph.onDb {
        keys.forEach { graph.downloadRepository.request(it, DownloadOrigin.CHOSEN, mobileOk, graph.wallClockMs()) }
    }

    suspend fun allowMobile(key: EpisodeKey, allowed: Boolean) =
        graph.onDb { graph.downloadRepository.allowMobile(key, allowed) }

    /**
     * Keep: an auto download becomes yours; a temporary copy is copied out of the streaming cache
     * into a download, with no network. If the copy has been cleared meanwhile, it's downloaded.
     * Never during a sweep, which could otherwise delete it half-way.
     */
    suspend fun keep(key: EpisodeKey, audioUrl: String?): Unit = sweeps.between {
        if (records.value[key] != null) {
            graph.onDb { graph.downloadRepository.keep(key) }
            return@between
        }
        if (audioUrl == null) return@between
        val file = files.fileFor(key, audioUrl)
        val bytes = platform.cache.copyTo(audioUrl, file)
        graph.onDb {
            if (bytes != null) {
                graph.downloadRepository.markDone(key, DownloadOrigin.CHOSEN, file, bytes, graph.wallClockMs())
            } else {
                graph.downloadRepository.request(key, DownloadOrigin.CHOSEN, false, graph.wallClockMs())
            }
        }
        platform.cache.refresh()
    }

    /** Cancels or deletes these downloads: their rows and their files. */
    suspend fun remove(keys: Collection<EpisodeKey>) {
        if (keys.isEmpty()) return
        val gone = graph.onDb {
            val all = graph.downloadRepository.all().filter { it.key in keys }
            all.forEach { graph.downloadRepository.delete(it.key) }
            all
        }
        gone.forEach { record ->
            record.path?.let(files::delete)
            graph.onDb { graph.episodes.media(record.key) }?.url
                ?.let { files.partFor(files.fileFor(record.key, it)) }
                ?.let(files::delete)
        }
    }

    /** Delete all: every download, done or on its way. */
    suspend fun removeAll() = remove(records.value.keys)

    /**
     * The storage card's clear: switches auto download off first (otherwise its next sweep would
     * fetch the same episodes again), then deletes everything it downloaded, done or on its way.
     */
    suspend fun stopAuto() {
        val current = settings.value
        if (current.policy.autoDownload) setSettings(current.copy(policy = current.policy.copy(autoDownload = false)))
        val auto = graph.onDb { graph.downloadRepository.all().filter { it.origin == DownloadOrigin.AUTO } }
        remove(auto.map { it.key })
    }

    /** An episode played through: a copy left whole by streaming it is now a temporary copy. */
    fun onPlayedThrough() = platform.cache.refresh()

    /** Clears every temporary copy that isn't also a download. */
    suspend fun clearTemporary(urls: Collection<String>) {
        platform.cache.remove(urls)
        platform.cache.refresh()
    }

    suspend fun setSettings(value: DownloadSettings) {
        graph.onDb { graph.preferences.setDownloads(value) }
        sweeps.sweep()
    }
}

internal fun NetworkType.toKind() = when (this) {
    NetworkType.NONE -> NetworkKind.NONE
    NetworkType.WIFI -> NetworkKind.WIFI
    NetworkType.MOBILE -> NetworkKind.MOBILE
    NetworkType.ROAMING -> NetworkKind.ROAMING
}
