package uk.co.kilfeder.damask.podcasts.core.downloads

import uk.co.kilfeder.damask.podcasts.core.model.HOUR_MS
import uk.co.kilfeder.damask.podcasts.core.model.MEBIBYTE
import uk.co.kilfeder.damask.podcasts.core.model.SECOND_MS
import uk.co.kilfeder.damask.podcasts.core.model.DownloadOrigin
import uk.co.kilfeder.damask.podcasts.core.model.Episode
import uk.co.kilfeder.damask.podcasts.core.model.EpisodeKey
import uk.co.kilfeder.damask.podcasts.core.model.ShowType
import uk.co.kilfeder.damask.podcasts.core.rotation.Library
import uk.co.kilfeder.damask.podcasts.core.rules.ListeningRules

/** 128 kbit/s, a common podcast bitrate: the guess when a feed doesn't give the size. */
private const val GUESS_BYTES_PER_SECOND = 16_000L

/** A guess for an episode with neither a size nor a length: an hour at that bitrate. */
private const val GUESS_BYTES = HOUR_MS / SECOND_MS * GUESS_BYTES_PER_SECOND

/** Up Next is looked at this far for auto download's "furthest back" (further = furthest). */
private const val UP_NEXT_LOOKAHEAD = 200

/**
 * The download rules (spec › Storage): which network a download may use, which runs next, what
 * auto download fetches and drops, and what auto delete removes. Pure: no I/O, no clock.
 */
object DownloadRules {

    /** Below this much free space, downloads pause ("Waiting for space"). */
    const val RESERVE_BYTES = 200 * MEBIBYTE

    /** About how big [episode]'s audio is: the feed's figure, else its length at 128 kbit/s. */
    fun estimateBytes(episode: Episode): Long =
        episode.enclosureBytes?.takeIf { it > 0 }
            ?: episode.durationMs?.let { it / SECOND_MS * GUESS_BYTES_PER_SECOND }
            ?: GUESS_BYTES

    /** Why [record] can't download on [connection] now; null = it can. Space is checked apart. */
    fun hold(record: DownloadRecord, connection: Connection, policy: DownloadPolicy): Hold? {
        val mobileAllowed = when (record.origin) {
            DownloadOrigin.CHOSEN -> record.mobileOk || !policy.askBeforeMobile
            DownloadOrigin.AUTO -> policy.autoOnMobile && !connection.dataSaver
        }
        return when (connection.kind) {
            NetworkKind.NONE -> Hold.OFFLINE
            NetworkKind.WIFI -> null
            NetworkKind.ROAMING -> if (policy.allowRoaming && mobileAllowed) null else Hold.WIFI
            NetworkKind.MOBILE -> if (mobileAllowed) null else Hold.WIFI
        }
    }

    /**
     * The download to run now: [running] while it's still queued and allowed, else the first
     * queued one the network allows, yours before auto downloads, oldest request first. Null: none.
     */
    fun next(
        records: Map<EpisodeKey, DownloadRecord>,
        running: EpisodeKey?,
        connection: Connection,
        policy: DownloadPolicy,
    ): DownloadRecord? {
        val runnable = { record: DownloadRecord ->
            record.state == DownloadState.QUEUED && hold(record, connection, policy) == null
        }
        val order = compareBy<DownloadRecord> { it.origin != DownloadOrigin.CHOSEN }.thenBy { it.requestedAtMs }
        return running?.let(records::get)?.takeIf(runnable) ?: records.values.filter(runnable).minWithOrNull(order)
    }

    /** Whether a transfer that broke counts as failed: offline mid-download isn't, it carries on later. */
    fun failsOn(connection: Connection): Boolean = connection.online

    /**
     * Whether asking for a download now should first ask about mobile data (spec › Networks).
     * Roaming with downloads off never asks: the download waits for Wi-Fi.
     */
    fun asksAboutMobile(connection: Connection, policy: DownloadPolicy): Boolean = when (connection.kind) {
        NetworkKind.MOBILE -> policy.askBeforeMobile
        NetworkKind.ROAMING -> policy.allowRoaming && policy.askBeforeMobile
        NetworkKind.NONE, NetworkKind.WIFI -> false
    }

    /**
     * Auto download (spec › Storage › Auto download): keeps the first [DownloadPolicy.autoCount]
     * episodes of [upNext] downloaded, up to [DownloadPolicy.autoLimitBytes]. Episodes it fetched
     * that slip back are kept; a newer one from an episodic show replaces the show's older unplayed
     * one; when the limit is full, the one furthest back makes room, episodic before serial.
     * Downloads you chose don't count and are never dropped. Switched off, it starts nothing and
     * drops only what it hasn't fetched yet.
     */
    fun autoPlan(
        upNext: Sequence<Episode>,
        records: Map<EpisodeKey, DownloadRecord>,
        library: Library,
        policy: DownloadPolicy,
    ): AutoPlan {
        val autos = records.values.filter { it.origin == DownloadOrigin.AUTO }
        if (!policy.autoDownload) {
            return AutoPlan(emptyList(), autos.filter { it.state != DownloadState.DONE }.map { it.key })
        }
        val ahead = upNext.take(UP_NEXT_LOOKAHEAD).toList()
        val wanted = wanted(ahead, records, policy)
        val fetch = wanted.filter { records[it.key].let { r -> r == null || r.state == DownloadState.FAILED } }
        val drop = replacedByNewer(fetch, autos, library, wanted).toMutableSet()
        val kept = autos.filter { it.key !in drop && wanted.none { w -> w.key == it.key } }
        var total = wanted.sumOf { sizeOf(it, records) } + kept.sumOf { sizeOf(it, library) }
        val position = ahead.withIndex().associate { (i, e) -> e.key to i }
        val victims = kept.sortedWith(
            compareBy<DownloadRecord> { library.showsById[it.key.showId]?.type == ShowType.SERIAL }
                .thenByDescending { position[it.key] ?: Int.MAX_VALUE },
        )
        for (victim in victims) {
            if (total <= policy.autoLimitBytes) break
            drop += victim.key
            total -= sizeOf(victim, library)
        }
        return AutoPlan(fetch.map { it.key }, drop.toList())
    }

    /** Up Next's first episodes that auto download should hold, within the count and the limit. */
    private fun wanted(
        upNext: List<Episode>,
        records: Map<EpisodeKey, DownloadRecord>,
        policy: DownloadPolicy,
    ): List<Episode> {
        var bytes = 0L
        return upNext.take(policy.autoCount)
            .filter { !it.videoOnly && records[it.key]?.origin != DownloadOrigin.CHOSEN }
            .takeWhile { episode ->
                bytes += sizeOf(episode, records)
                bytes <= policy.autoLimitBytes
            }
    }

    /** An episodic show's older, unplayed auto downloads, when a newer one of it is fetched. */
    private fun replacedByNewer(
        fetch: List<Episode>,
        autos: List<DownloadRecord>,
        library: Library,
        wanted: List<Episode>,
    ): List<EpisodeKey> = fetch
        .filter { library.showsById[it.key.showId]?.type != ShowType.SERIAL }
        .flatMap { newer ->
            autos.mapNotNull { record -> library.episode(record.key) }
                .filter { older ->
                    older.key.showId == newer.key.showId && older.key != newer.key &&
                        older.publishedAt < newer.publishedAt && !older.isPlayed &&
                        wanted.none { it.key == older.key }
                }
                .map { it.key }
        }
        .distinct()

    private fun sizeOf(episode: Episode, records: Map<EpisodeKey, DownloadRecord>): Long =
        records[episode.key]?.bytes ?: estimateBytes(episode)

    private fun sizeOf(record: DownloadRecord, library: Library): Long =
        record.bytes ?: library.episode(record.key)?.let(::estimateBytes) ?: 0

    /**
     * What auto delete and the other clean-ups remove now (spec › Storage › Deleting): any
     * download [DownloadPolicy.deleteAfterPlayedDays] after its episode was played (here or on
     * another device), or [DownloadPolicy.deleteUnplayedAfterDays] after it was downloaded if
     * never played; auto downloads of shows you've left or of expired In Progress episodes; and
     * any download whose episode has gone.
     */
    fun toDelete(
        records: Collection<DownloadRecord>,
        library: Library,
        rules: ListeningRules,
        policy: DownloadPolicy,
        nowMs: Long,
    ): List<EpisodeKey> = records.filter { record ->
        val episode = library.episode(record.key)
        val show = library.showsById[record.key.showId]
        val auto = record.origin == DownloadOrigin.AUTO
        when {
            episode == null || show == null -> true
            auto && (!show.subscribed || rules.hasExpiredInProgress(episode, show, nowMs)) -> true
            record.state != DownloadState.DONE -> false
            // From the later of finishing it and downloading it: one downloaded or kept after it
            // was played was wanted again, so it gets its full days too.
            episode.isPlayed -> policy.deleteAfterPlayedDays?.let { days ->
                val since = maxOf(episode.played?.hlc?.wallMs ?: nowMs, record.completedAtMs ?: nowMs)
                nowMs - since >= days.days()
            } == true
            else -> policy.deleteUnplayedAfterDays
                ?.let { days -> nowMs - (record.completedAtMs ?: nowMs) >= days.days() } == true
        }
    }.map { it.key }
}
