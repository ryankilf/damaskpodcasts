package uk.co.kilfeder.damask.podcasts.presentation.car

import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph
import uk.co.kilfeder.damask.podcasts.presentation.episodes.markPlayed
import uk.co.kilfeder.damask.podcasts.presentation.playback.toContext

/** The car's Speed button steps through these (design open question, settled: a fixed set). */
private val CAR_SPEEDS = listOf(1f, 1.2f, 1.5f)

/** Allows for float rounding when finding the current speed in [CAR_SPEEDS]. */
private const val SPEED_EPSILON = 0.01f

/** What the car can do: play a row, and the Speed and Mark played buttons (design: Playback and browse actions). */
class CarControls internal constructor(private val graph: AppGraph) {
    /** Plays a car's choice through the app's own rules. false: not an episode. */
    fun play(mediaId: String): Boolean {
        val node = CarIds.parse(mediaId) as? CarNode.Episode ?: return false
        graph.playback.play(node.id, node.source.toContext())
        return true
    }

    /**
     * Mark played on the playback screen: the playing episode. It moves on to the next in its
     * context first, so the car doesn't fall silent.
     */
    suspend fun markPlayed() {
        val playing = graph.playback.state.value?.id ?: return
        graph.playback.skipToNext()
        graph.markPlayed(playing)
    }

    /** The Speed button: 1×, 1.2×, 1.5×, then round again. Returns the new speed. */
    fun cycleSpeed(): Float {
        val now = graph.playback.state.value?.speed ?: 1f
        val next = CAR_SPEEDS.firstOrNull { it > now + SPEED_EPSILON } ?: CAR_SPEEDS.first()
        graph.playback.setSpeed(next)
        return next
    }
}
