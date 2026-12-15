package uk.co.kilfeder.damask.podcasts.core.feed

import uk.co.kilfeder.damask.podcasts.core.data.FeedRepository
import uk.co.kilfeder.damask.podcasts.core.data.FeedStatus
import uk.co.kilfeder.damask.podcasts.core.model.ShowId
import uk.co.kilfeder.damask.podcasts.core.sync.FeedUrl

enum class RefreshOutcome { UPDATED, NOT_MODIFIED, UNAVAILABLE, FAILED, SKIPPED }

/**
 * Refreshes subscribed feeds on the device (feeds are never fetched by the server). Callers
 * schedule it (WorkManager on Android) and serialise its database writes.
 */
class FeedRefresher(
    private val reader: FeedReader,
    private val feeds: FeedRepository,
    private val writer: FeedWriter,
) {
    suspend fun refreshAll(concurrency: Int = FEED_CONCURRENCY): Map<ShowId, RefreshOutcome> =
        refresh(feeds.subscribedShowIds(), concurrency)

    /** Refreshes [ids], a few at a time. */
    suspend fun refresh(ids: Collection<ShowId>, concurrency: Int = FEED_CONCURRENCY): Map<ShowId, RefreshOutcome> =
        ids.fetchEach(concurrency) { id -> id to refresh(id) }.toMap()

    suspend fun refresh(id: ShowId): RefreshOutcome {
        val source = feeds.feedSource(id)?.takeIf { it.subscribed } ?: return RefreshOutcome.SKIPPED
        return handle(id, source.url, reader.read(source.url, source.etag, source.lastModified), whole = false)
    }

    /** Loads [ids] whole ([loadWhole]), a few at a time. */
    suspend fun loadWhole(ids: Collection<ShowId>, concurrency: Int = FEED_CONCURRENCY): Map<ShowId, RefreshOutcome> =
        ids.fetchEach(concurrency) { id -> id to loadWhole(id) }.toMap()

    /**
     * Loads the whole show, for its page's end or a switch to oldest first: the feed in full (no
     * cache headers) and every page after it ([FeedReader.read] with all pages); from then on the
     * show keeps every episode. Works for a show you're only looking at, too.
     */
    suspend fun loadWhole(id: ShowId): RefreshOutcome {
        val source = feeds.feedSource(id) ?: return RefreshOutcome.SKIPPED
        return handle(id, source.url, reader.read(source.url, allPages = true), whole = true)
    }

    private fun handle(id: ShowId, currentUrl: String, read: FeedRead, whole: Boolean): RefreshOutcome = when (read) {
        is FeedRead.Read -> apply(id, currentUrl, read, whole)
        FeedRead.NotModified -> RefreshOutcome.NOT_MODIFIED.also { feeds.recordNotModified(id) }
        // A lapsed private feed: keep everything, prompt to replace the URL.
        is FeedRead.Unreadable -> if (read.problem == FeedProblem.NEEDS_LOGIN) {
            RefreshOutcome.UNAVAILABLE.also { feeds.recordProblem(id, FeedStatus.UNAVAILABLE, read.problem) }
        } else {
            RefreshOutcome.FAILED.also { feeds.recordProblem(id, FeedStatus.FAILED, read.problem) }
        }
    }

    private fun apply(id: ShowId, currentUrl: String, read: FeedRead.Read, whole: Boolean): RefreshOutcome {
        read.movedPermanentlyTo?.let { feeds.moveFeed(id, it) }
        val document = read.feed.document
        val announced = document.newFeedUrl?.takeIf { !FeedUrl.same(it, currentUrl) }
        announced?.let { feeds.moveFeed(id, it) }
        // After an announced move, drop the old URL's cache headers so the next fetch is unconditional.
        val fetched = if (announced == null) read.feed else FetchedFeed(document)
        // Whole only if every page came: one that failed leaves its next link, so the page offers it again.
        writer.apply(id, fetched, whole = whole && document.nextPageUrl == null)
        return RefreshOutcome.UPDATED
    }
}
