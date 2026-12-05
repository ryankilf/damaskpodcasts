package uk.co.kilfeder.damask.podcasts.presentation.episodes

import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph

/** Mark played by hand: stops it if it's playing, and it leaves every queue (undo from Played). */
internal suspend fun AppGraph.markPlayed(id: EpisodeId) = playback.markPlayed(id)

/** Mark unplayed: also resets the position, per the spec, so it starts again. */
internal suspend fun AppGraph.markUnplayed(id: EpisodeId) {
    onDb { listening.markUnplayed(id.toKey()) }
}
