package uk.co.kilfeder.damask.podcasts.presentation.playback

import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import uk.co.kilfeder.damask.podcasts.core.model.CategoryId
import uk.co.kilfeder.damask.podcasts.core.model.EpisodeKey
import uk.co.kilfeder.damask.podcasts.core.model.PlayContext
import uk.co.kilfeder.damask.podcasts.core.model.PlayedBy
import uk.co.kilfeder.damask.podcasts.core.model.PositionState
import uk.co.kilfeder.damask.podcasts.core.playback.ResumePosition
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph
import kotlin.time.Instant

/**
 * The episode being played and its bookkeeping (spec › Sync › Write triggers): the position is
 * saved every 30 seconds while playing and on pause, stop and seek, and each save adds the time
 * listened since the last one to today's `listen_stats`. Time skipped by seeking never counts.
 */
internal class ListeningSession(
    private val graph: AppGraph,
    val key: EpisodeKey,
    val context: PlayContext,
    private val categoryId: CategoryId?,
) {
    /** Wall-clock start and position of the current stretch of listening; null while paused. */
    private var stretchWallMs: Long? = null
    private var stretchPositionMs = 0L
    private var lastSaveWallMs = 0L

    var durationMs: Long? = null

    /**
     * Marked played while it's playing. It carries on, but its place is no longer saved: a position
     * written after the mark would make it In Progress again (that's how a re-listen is told
     * apart). Listening time still counts, and reaching the end still finishes it.
     */
    var markedPlayed = false

    /** The place it resumed from, until [adRewind] has checked it against the real length. */
    var resumed: PositionState? = null

    /**
     * The first time the player knows this copy's length: where to go back to if it differs from
     * the copy the place was saved on (ads vary per fetch), or null to stay put. Asks only once.
     */
    fun adRewind(playerDurationMs: Long): Long? {
        val saved = resumed ?: return null
        resumed = null
        return ResumePosition.resumeAtMs(saved, playerDurationMs).takeIf { it < saved.positionMs }
    }

    /** The engine has reported a play state for this episode at least once. */
    var hasStarted = false

    fun startStretch(positionMs: Long) {
        stretchWallMs = graph.wallClockMs()
        stretchPositionMs = positionMs
        lastSaveWallMs = graph.wallClockMs()
    }

    fun isSaveDue(): Boolean =
        stretchWallMs != null && graph.wallClockMs() - lastSaveWallMs >= SAVE_INTERVAL_MS

    /**
     * Saves [positionMs] and the listening time up to it. With [stopped], also applies the finish
     * rule (stopping in the last couple of minutes finishes the episode). With [continueFromMs],
     * a new stretch starts there (still playing, or after a seek).
     */
    suspend fun save(positionMs: Long, stopped: Boolean, continueFromMs: Long? = null) =
        record(savedMs = positionMs, listenedToMs = positionMs, stopped = stopped, continueFromMs = continueFromMs)

    /**
     * A seek from [fromMs] to [toMs]: listening time counts up to [fromMs] only, and the new
     * position is saved. A new stretch starts at [toMs] when still [playing].
     */
    suspend fun seeked(fromMs: Long, toMs: Long, playing: Boolean) =
        record(savedMs = toMs, listenedToMs = fromMs, stopped = false, continueFromMs = toMs.takeIf { playing })

    private suspend fun record(savedMs: Long, listenedToMs: Long, stopped: Boolean, continueFromMs: Long?) {
        val now = graph.wallClockMs()
        val wallMs = stretchWallMs?.let { now - it } ?: 0
        val contentMs = if (stretchWallMs == null) 0 else (listenedToMs - stretchPositionMs).coerceAtLeast(0)
        val finished = stopped && graph.rules.isFinishedOnStop(savedMs, durationMs, reachedEnd = false)
        write(savedMs, finished, today(now), wallMs, contentMs)
        lastSaveWallMs = now
        stretchWallMs = continueFromMs?.let { now }
        stretchPositionMs = continueFromMs ?: stretchPositionMs
    }

    /**
     * One transaction, so the position, the listening time and the finish land together. Once
     * [markedPlayed], only the listening time is written.
     */
    private suspend fun write(savedMs: Long, finished: Boolean, day: String, wallMs: Long, contentMs: Long) =
        graph.onDb {
            graph.db.transaction {
                if (!markedPlayed) graph.listening.savePosition(key, savedMs, durationMs, context)
                categoryId?.let { graph.listening.addListenTime(it, day, wallMs, contentMs) }
                if (finished && !markedPlayed) graph.listening.markPlayed(key, PlayedBy.FINISHED)
            }
        }

    /** Played to the true end: the position goes to the end, and the episode is finished. */
    suspend fun finish(positionMs: Long) {
        save(positionMs, stopped = false)
        graph.onDb { graph.listening.markPlayed(key, PlayedBy.FINISHED) }
    }

    private fun today(nowMs: Long): String =
        Instant.fromEpochMilliseconds(nowMs).toLocalDateTime(TimeZone.currentSystemDefault()).date.toString()

    companion object {
        const val SAVE_INTERVAL_MS = 30_000L
    }
}
