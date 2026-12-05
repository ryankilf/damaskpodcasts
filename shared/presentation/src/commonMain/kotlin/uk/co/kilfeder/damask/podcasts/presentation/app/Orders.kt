package uk.co.kilfeder.damask.podcasts.presentation.app

import uk.co.kilfeder.damask.podcasts.core.model.CategoryId
import uk.co.kilfeder.damask.podcasts.core.model.EpisodeOrder
import uk.co.kilfeder.damask.podcasts.core.model.GenreOrder
import uk.co.kilfeder.damask.podcasts.core.model.ShowId

/** A show's order (its page and the order it plays in). See [refetchIfOldestFirst]. */
internal suspend fun AppGraph.setShowOrder(id: ShowId, order: EpisodeOrder) {
    onDb { shows.setEpisodeOrder(id, order) }
    refetchIfOldestFirst(order == EpisodeOrder.OLDEST_FIRST, listOf(id))
}

/** A genre's order (its queue, and what autoplay plays next in it). See [refetchIfOldestFirst]. */
internal suspend fun AppGraph.setGenreOrder(id: CategoryId, order: GenreOrder, shows: Collection<ShowId>) {
    onDb { genres.setOrder(id, order) }
    refetchIfOldestFirst(order == GenreOrder.OLDEST_FIRST, shows)
}

/**
 * Oldest first keeps every episode (core's `Show.keepMode`), and the repositories forget the feeds'
 * cache headers: fetch them in full now, to bring the older episodes back.
 */
private suspend fun AppGraph.refetchIfOldestFirst(oldestFirst: Boolean, shows: Collection<ShowId>) {
    if (oldestFirst) refreshShows(shows)
}
