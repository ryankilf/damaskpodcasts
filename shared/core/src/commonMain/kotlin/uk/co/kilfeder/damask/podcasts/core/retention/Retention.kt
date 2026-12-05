package uk.co.kilfeder.damask.podcasts.core.retention

import uk.co.kilfeder.damask.podcasts.core.model.GenreOrder
import uk.co.kilfeder.damask.podcasts.core.model.newestFirst
import uk.co.kilfeder.damask.podcasts.core.model.Episode
import uk.co.kilfeder.damask.podcasts.core.model.DownloadOrigin
import uk.co.kilfeder.damask.podcasts.core.model.EpisodeKey
import uk.co.kilfeder.damask.podcasts.core.model.KeepMode
import uk.co.kilfeder.damask.podcasts.core.model.Show
import uk.co.kilfeder.damask.podcasts.core.rules.ListeningRules

/**
 * Feed-cache retention, applied when a feed is fetched (spec › Retention and show type). Only the
 * local `episode` cache is pruned; `episode_meta` (what Played needs) is never touched here.
 *
 * Pinned episodes are never pruned: anything in progress (expired in-progress episodes lose this
 * protection) and any download you asked for or kept. Auto downloads aren't pinned: when their
 * episode is pruned, the next download sweep deletes the file.
 */
class Retention(private val rules: ListeningRules) {

    /** What to drop from [show]'s cache; [genreOrder] is its genre's order (oldest first keeps all). */
    fun episodesToPrune(
        show: Show,
        episodes: List<Episode>,
        nowMs: Long,
        genreOrder: GenreOrder = GenreOrder.VARIETY,
    ): List<EpisodeKey> {
        if (show.keepMode(genreOrder) == KeepMode.ALL) return emptyList()
        val kept = episodes
            .sortedWith(newestFirst)
            .take(show.keepCount.coerceAtLeast(0))
            .mapTo(mutableSetOf()) { it.key }
        return episodes
            .filter { it.key !in kept && !isPinned(it, show, nowMs) }
            .map { it.key }
    }

    private fun isPinned(episode: Episode, show: Show, nowMs: Long): Boolean =
        episode.download?.origin == DownloadOrigin.CHOSEN || rules.isInProgress(episode, show, nowMs)
}
