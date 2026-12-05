package uk.co.kilfeder.damask.podcasts.presentation.episodes

import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph

/**
 * Mark played by hand: it leaves every queue (undo from Played). If it's playing it carries on, or
 * with [playNext] moves on to the next in its queue.
 */
internal suspend fun AppGraph.markPlayed(id: EpisodeId, playNext: Boolean = false) = playback.markPlayed(id, playNext)

/** Mark unplayed: also resets the position, per the spec, so it starts again. */
internal suspend fun AppGraph.markUnplayed(id: EpisodeId) = playback.markUnplayed(id)
