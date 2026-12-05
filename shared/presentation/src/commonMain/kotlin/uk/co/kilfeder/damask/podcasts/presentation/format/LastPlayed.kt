package uk.co.kilfeder.damask.podcasts.presentation.format

import uk.co.kilfeder.damask.podcasts.core.model.CategoryId
import uk.co.kilfeder.damask.podcasts.core.model.ShowId
import uk.co.kilfeder.damask.podcasts.core.rotation.Rotation

/**
 * "Last played …" for a genre: when anything in it was last played at all (not the listen
 * threshold, which orders it); null = never played.
 */
internal fun Rotation.lastPlayed(id: CategoryId, nowMs: Long): Summarised? =
    history.lastPlayed(id)?.let { Formats.lastPlayed(it.wallMs, nowMs) }

/** "Last played …" for a show, the same way; null = never played. */
internal fun Rotation.lastPlayed(id: ShowId, nowMs: Long): Summarised? =
    history.lastPlayed(id)?.let { Formats.lastPlayed(it.wallMs, nowMs) }
