package uk.co.kilfeder.damask.podcasts.core.feed

import uk.co.kilfeder.damask.podcasts.core.data.FeedRepository
import uk.co.kilfeder.damask.podcasts.core.model.CategoryId
import uk.co.kilfeder.damask.podcasts.core.model.ShowId
import uk.co.kilfeder.damask.podcasts.core.model.ShowType
import uk.co.kilfeder.damask.podcasts.core.retention.Retention
import uk.co.kilfeder.damask.podcasts.core.rules.ListeningRules

/**
 * Stores a fetched feed and keeps what [Retention] says to, in one transaction. Subscribing,
 * previewing, import and refresh all store feeds here; [FeedRepository] only reads and writes.
 */
class FeedWriter(
    private val feeds: FeedRepository,
    rules: ListeningRules = ListeningRules(),
    private val nowMs: () -> Long,
) {
    private val retention = Retention(rules)

    /**
     * Subscribes (or resubscribes) to [feedUrl] in [categoryId], storing [feed] if already fetched.
     * With [subscribe] false it's a preview: see [FeedRepository.saveShow].
     */
    fun subscribe(feedUrl: String, categoryId: CategoryId, feed: FetchedFeed?, subscribe: Boolean = true): ShowId =
        feeds.transaction {
            feeds.saveShow(feedUrl, categoryId, subscribe).also { id -> feed?.let { apply(id, it) } }
        }

    /**
     * Stores [fetched] for show [id], then keeps what the show's queues reach (`Retention`), or
     * everything once the whole show is loaded ([whole], or before). Notes whether the feed
     * offered more than was kept, so the show's page can load the rest.
     */
    fun apply(id: ShowId, fetched: FetchedFeed, whole: Boolean = false) = feeds.transaction {
        val doc = fetched.document
        feeds.writeFeed(id, fetched)
        val cached = feeds.cachedShow(id, ShowType.fromItunesType(doc.itunesType))
        val wholeFeed = whole || cached?.show?.wholeFeed == true
        val pruned = cached?.let {
            retention.episodesToPrune(it.show.copy(wholeFeed = wholeFeed), it.episodes, nowMs(), it.genreOrder)
        }.orEmpty()
        feeds.deleteEpisodes(pruned)
        feeds.setReach(id, wholeFeed, hasMore = !wholeFeed && (pruned.isNotEmpty() || doc.nextPageUrl != null))
    }
}
