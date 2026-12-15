package uk.co.kilfeder.damask.podcasts.presentation.playback

import uk.co.kilfeder.damask.podcasts.core.model.EpisodeKey
import uk.co.kilfeder.damask.podcasts.core.model.PlayedBy

/*
 * The session rules for what the listener does to an episode that may be the one loaded: mark it
 * played or unplayed, or stop for good. Each runs inside [PlaybackCore.locked], so no position
 * saved meanwhile can land after a mark and make it In Progress again.
 */

/**
 * Stops for good (the app closing, on desktop), saving where it got to as a stop
 * ([PlaybackCore.saveAsStop]), then clears the player.
 */
internal suspend fun PlaybackCore.stopForGood() {
    saveAsStop()
    stopWithoutSaving()
}

/**
 * Mark played by hand. If [key] is the one loaded it carries on playing, its place no longer
 * saved ([ListeningSession.markedPlayed]); with [playNext] (holding the tick, or the car's
 * button) it moves on to what's next in its context instead, writing the mark as it leaves.
 */
internal suspend fun PlaybackCore.markPlayed(key: EpisodeKey, playNext: Boolean) {
    suspend fun mark() = graph.onDb { graph.listening.markPlayed(key, PlayedBy.MARKED) }
    val loaded = session?.takeIf { it.key == key }
    when {
        loaded == null -> mark()
        playNext -> moveOn { mark() }
        else -> {
            mark()
            loaded.markedPlayed = true
        }
    }
}

/**
 * Mark unplayed: back to the start (spec). If it's the one loaded and still playing, it's being
 * listened to after all, so its place is saved again from the next save on.
 */
internal suspend fun PlaybackCore.markUnplayed(key: EpisodeKey) {
    graph.onDb { graph.listening.markUnplayed(key) }
    session?.takeIf { it.key == key }?.markedPlayed = false
}
