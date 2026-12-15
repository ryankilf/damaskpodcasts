package uk.co.kilfeder.damask.podcasts.presentation.downloads

import uk.co.kilfeder.damask.podcasts.core.downloads.Connection
import uk.co.kilfeder.damask.podcasts.core.downloads.DownloadPolicy
import uk.co.kilfeder.damask.podcasts.core.downloads.DownloadRecord
import uk.co.kilfeder.damask.podcasts.core.downloads.DownloadRules
import uk.co.kilfeder.damask.podcasts.core.downloads.DownloadState
import uk.co.kilfeder.damask.podcasts.core.downloads.Hold
import uk.co.kilfeder.damask.podcasts.core.downloads.NetworkKind
import uk.co.kilfeder.damask.podcasts.core.model.DownloadOrigin
import uk.co.kilfeder.damask.podcasts.core.model.Episode
import uk.co.kilfeder.damask.podcasts.core.model.EpisodeKey
import uk.co.kilfeder.damask.podcasts.presentation.format.Sizes

/** Bytes so far, and the total once the server says. */
internal data class Progress(val done: Long, val total: Long?) {
    val fraction: Float? get() = total?.takeIf { it > 0 }?.let { (done.toFloat() / it).coerceIn(0f, 1f) }
}

/**
 * What's stored, in raw numbers (the Downloads screen formats them): finished downloads newest
 * first, those still on their way oldest request first, and the temporary copies that aren't
 * also downloads, with each group's bytes.
 */
internal data class StorageUse(
    val downloaded: List<DownloadRecord>,
    val pending: List<DownloadRecord>,
    val temporary: List<Episode>,
    val autoBytes: Long,
    val chosenBytes: Long,
    val temporaryBytes: Long,
) {
    /** The finished downloads auto download fetched: what the storage card's clear deletes. */
    val autoDownloaded: List<DownloadRecord> get() = downloaded.filter { it.origin == DownloadOrigin.AUTO }
}

/** The bytes [this] holds; a record with no size yet counts as none. */
internal fun Collection<DownloadRecord>.bytes(): Long = sumOf { it.bytes ?: 0 }

/**
 * Everything screens need to show downloads, in one snapshot: each episode's state, whether
 * we're offline, and whether storage is full. ViewModels combine it with the rotation.
 */
internal data class DownloadsView(
    val available: Boolean = false,
    val records: Map<EpisodeKey, DownloadRecord> = emptyMap(),
    val progress: Map<EpisodeKey, Progress> = emptyMap(),
    val running: EpisodeKey? = null,
    val connection: Connection = Connection(NetworkKind.WIFI),
    val settings: DownloadSettings = DownloadSettings(),
    /** Audio URL -> bytes: temporary copies. */
    val temporary: Map<String, Long> = emptyMap(),
    val spaceFull: Boolean = false,
    val freeBytes: Long = Long.MAX_VALUE,
) {
    val offline: Boolean get() = available && !connection.online

    val policy: DownloadPolicy get() = settings.policy

    fun status(episode: Episode): DownloadUi {
        if (!available) return DownloadUi.None
        val record = records[episode.key]
        val estimate = Sizes.bytes(record?.bytes ?: DownloadRules.estimateBytes(episode))
        return when {
            record != null -> recordStatus(record, estimate)
            episode.videoOnly -> DownloadUi(DownloadKind.UNAVAILABLE)
            else -> temporary[episode.audioUrl]
                ?.let { DownloadUi(DownloadKind.TEMPORARY, Sizes.bytes(it)) }
                ?: DownloadUi(DownloadKind.NONE, estimate)
        }
    }

    private fun recordStatus(record: DownloadRecord, size: String): DownloadUi = when (record.state) {
        DownloadState.DONE -> DownloadUi(DownloadKind.DOWNLOADED, size)
        DownloadState.FAILED -> DownloadUi(DownloadKind.FAILED, size)
        DownloadState.QUEUED -> when {
            running == record.key -> DownloadUi(DownloadKind.DOWNLOADING, size, progress[record.key]?.fraction ?: 0f)
            else -> when (DownloadRules.hold(record, connection, policy)) {
                Hold.WIFI -> DownloadUi(DownloadKind.WAITING_FOR_WIFI, size)
                null -> DownloadUi(if (spaceFull) DownloadKind.WAITING_FOR_SPACE else DownloadKind.QUEUED, size)
                Hold.OFFLINE -> DownloadUi(DownloadKind.QUEUED, size)
            }
        }
    }

    /** What's stored, of [episodes] (the library's), by origin, with totals. */
    fun storage(episodes: List<Episode>): StorageUse {
        val done = records.values.filter { it.state == DownloadState.DONE }.sortedByDescending { it.completedAtMs }
        val copies = episodes.filter { e -> e.audioUrl in temporary && records[e.key]?.state != DownloadState.DONE }
        return StorageUse(
            downloaded = done,
            pending = records.values.filter { it.state != DownloadState.DONE }.sortedBy { it.requestedAtMs },
            temporary = copies,
            autoBytes = done.filter { it.origin == DownloadOrigin.AUTO }.bytes(),
            chosenBytes = done.filter { it.origin == DownloadOrigin.CHOSEN }.bytes(),
            temporaryBytes = copies.sumOf { temporary[it.audioUrl] ?: 0 },
        )
    }

    /** Plays now: online, or there's a copy on the device. */
    fun playable(episode: Episode): Boolean = !offline || status(episode).kind.local

    /** Hidden from lists: offline, can't play, and the listener chose to hide those. */
    fun hidden(episode: Episode): Boolean = offline && settings.hideUnplayable && !playable(episode)
}
