package uk.co.kilfeder.damask.podcasts.core.feed

import uk.co.kilfeder.damask.podcasts.core.data.FeedStatus
import uk.co.kilfeder.damask.podcasts.core.data.FeedRepository
import uk.co.kilfeder.damask.podcasts.core.data.FetchedFeed
import uk.co.kilfeder.damask.podcasts.core.model.ShowId
import uk.co.kilfeder.damask.podcasts.core.sync.FeedUrl

enum class RefreshOutcome { UPDATED, NOT_MODIFIED, UNAVAILABLE, FAILED, SKIPPED }

/**
 * Refreshes subscribed feeds on the device (feeds are never fetched by the server). Callers
 * schedule it (WorkManager on Android) and serialise its database writes.
 */
class FeedRefresher(
    private val fetcher: FeedFetcher,
    private val feeds: FeedRepository,
) {
    suspend fun refreshAll(concurrency: Int = FEED_CONCURRENCY): Map<ShowId, RefreshOutcome> =
        refresh(feeds.subscribedShowIds(), concurrency)

    /** Refreshes [ids], a few at a time. */
    suspend fun refresh(ids: Collection<ShowId>, concurrency: Int = FEED_CONCURRENCY): Map<ShowId, RefreshOutcome> =
        ids.fetchEach(concurrency) { id -> id to refresh(id) }.toMap()

    suspend fun refresh(id: ShowId): RefreshOutcome {
        val show = feeds.show(id)?.takeIf { it.subscribed == 1L } ?: return RefreshOutcome.SKIPPED
        val cache = feeds.fetchState(id)
        return when (val result = fetcher.fetch(show.feed_url, cache?.etag, cache?.last_modified)) {
            is FetchResult.Fetched -> apply(id, show.feed_url, result)
            FetchResult.NotModified -> RefreshOutcome.NOT_MODIFIED.also { feeds.recordNotModified(id) }
            is FetchResult.Unavailable -> RefreshOutcome.UNAVAILABLE.also {
                // A lapsed private feed: keep everything, prompt to replace the URL.
                feeds.recordProblem(id, FeedStatus.UNAVAILABLE, FeedProblem.NEEDS_LOGIN)
            }
            is FetchResult.Failed -> RefreshOutcome.FAILED.also {
                feeds.recordProblem(id, FeedStatus.FAILED, result.reason)
            }
        }
    }

    private fun apply(id: ShowId, currentUrl: String, result: FetchResult.Fetched): RefreshOutcome {
        val document = try {
            FeedParser.parse(result.body)
        } catch (_: FeedParseException) {
            feeds.recordProblem(id, FeedStatus.FAILED, FeedProblem.NOT_A_FEED)
            return RefreshOutcome.FAILED
        }
        result.movedPermanentlyTo?.let { feeds.moveFeed(id, it) }
        val announced = document.newFeedUrl?.takeIf { !FeedUrl.same(it, currentUrl) }
        announced?.let { feeds.moveFeed(id, it) }
        // After an announced move, drop the old URL's cache headers so the next fetch is unconditional.
        val fetched = when (announced) {
            null -> FetchedFeed(document, result.etag, result.lastModified)
            else -> FetchedFeed(document)
        }
        feeds.applyFeed(id, fetched)
        return RefreshOutcome.UPDATED
    }
}
