package uk.co.kilfeder.damask.podcasts.core.playback

import uk.co.kilfeder.damask.podcasts.core.model.Episode
import uk.co.kilfeder.damask.podcasts.core.model.EpisodeKey
import uk.co.kilfeder.damask.podcasts.core.model.PlayContext
import uk.co.kilfeder.damask.podcasts.core.model.ShowId
import uk.co.kilfeder.damask.podcasts.core.rotation.Rotation

/** The two user switches that can stop autoplay. */
data class AutoplaySwitches(
    /** The global autoplay setting. */
    val enabled: Boolean = true,
    /** "Stop after this episode" on Now Playing (also a sleep option). */
    val stopAfterThis: Boolean = false,
)

/**
 * What plays when an episode finishes (spec › Finishing and autoplay). The context the episode was
 * started from decides; serial shows don't override it.
 *
 * [rotation] must be built *after* the finish was recorded, so Up Next has already moved the
 * category just heard to the back.
 */
object Autoplay {
    fun next(
        rotation: Rotation,
        context: PlayContext,
        finished: EpisodeKey,
        switches: AutoplaySwitches = AutoplaySwitches(),
        /** Can play now: offline, only what's on the device (the rest is skipped). */
        playable: (Episode) -> Boolean = { true },
    ): Episode? {
        if (!switches.enabled || switches.stopAfterThis) return null
        fun next(candidates: Sequence<Episode>) = candidates.firstOrNull { it.key != finished && playable(it) }
        return when (context) {
            PlayContext.UpNext -> next(rotation.upNext())
            is PlayContext.Genre -> next(rotation.genreQueue(context.categoryId))
            is PlayContext.Show -> next(afterInShow(rotation, context.showId, finished))
            PlayContext.None -> null
        }
    }

    /** The show's unplayed episodes after [finished], in the show's own order. */
    private fun afterInShow(rotation: Rotation, showId: ShowId, finished: EpisodeKey): Sequence<Episode> {
        val order = rotation.showOrder(showId)
        val after = order.indexOfFirst { it.key == finished }.let { if (it < 0) order else order.drop(it + 1) }
        return after.asSequence().filter { !it.isPlayed }
    }
}
