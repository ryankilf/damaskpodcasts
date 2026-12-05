package uk.co.kilfeder.damask.podcasts.presentation.app

import uk.co.kilfeder.damask.podcasts.core.model.CategoryId
import uk.co.kilfeder.damask.podcasts.core.model.EpisodeOrder
import uk.co.kilfeder.damask.podcasts.core.model.GenreOrder
import uk.co.kilfeder.damask.podcasts.core.model.ShowId

/** A show's order (its page and the order it plays in). See [loadWholeIfOldestFirst]. */
internal suspend fun AppGraph.setShowOrder(id: ShowId, order: EpisodeOrder) {
    onDb { shows.setEpisodeOrder(id, order) }
    loadWholeIfOldestFirst(order == EpisodeOrder.OLDEST_FIRST, listOf(id))
}

/** A genre's order (its queue, and what autoplay plays next in it). See [loadWholeIfOldestFirst]. */
internal suspend fun AppGraph.setGenreOrder(id: CategoryId, order: GenreOrder, shows: Collection<ShowId>) {
    onDb { genres.setOrder(id, order) }
    loadWholeIfOldestFirst(order == GenreOrder.OLDEST_FIRST, shows)
}

/**
 * Oldest first reaches every episode (core's `Show.queueReach`), but a refresh kept only the newest:
 * load the shows whole now, to bring the older episodes back.
 */
private suspend fun AppGraph.loadWholeIfOldestFirst(oldestFirst: Boolean, shows: Collection<ShowId>) {
    if (oldestFirst) loadWholeShows(shows)
}
