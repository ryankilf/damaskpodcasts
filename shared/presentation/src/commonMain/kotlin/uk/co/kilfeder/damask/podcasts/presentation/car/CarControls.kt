package uk.co.kilfeder.damask.podcasts.presentation.car

import uk.co.kilfeder.damask.podcasts.presentation.playback.Speeds
import uk.co.kilfeder.damask.podcasts.presentation.playback.cycleSpeed
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph
import uk.co.kilfeder.damask.podcasts.presentation.episodes.markPlayed
import uk.co.kilfeder.damask.podcasts.presentation.playback.toContext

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

    /** The Speed button: the car's [Speeds], then round again. Returns the new speed. */
    fun cycleSpeed(): Float = graph.playback.cycleSpeed(Speeds.CAR)
}
