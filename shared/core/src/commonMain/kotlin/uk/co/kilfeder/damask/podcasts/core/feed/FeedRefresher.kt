package uk.co.kilfeder.damask.podcasts.core.feed

import uk.co.kilfeder.damask.podcasts.core.data.FeedStatus
import uk.co.kilfeder.damask.podcasts.core.data.FeedRepository
import uk.co.kilfeder.damask.podcasts.core.data.FetchedFeed
import uk.co.kilfeder.damask.podcasts.core.model.ShowId
import uk.co.kilfeder.damask.podcasts.core.sync.FeedUrl
import io.ktor.http.URLBuilder
import io.ktor.http.takeFrom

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
        return handle(id, fetcher.fetch(show.feed_url, cache?.etag, cache?.last_modified)) { result ->
            apply(id, show.feed_url, result, whole = false)
        }
    }

    /** Loads [ids] whole ([loadWhole]), a few at a time. */
    suspend fun loadWhole(ids: Collection<ShowId>, concurrency: Int = FEED_CONCURRENCY): Map<ShowId, RefreshOutcome> =
        ids.fetchEach(concurrency) { id -> id to loadWhole(id) }.toMap()

    /**
     * Loads the whole show, for its page's end or a switch to oldest first: the feed in full (no
     * cache headers) and every page after it (RFC 5005's next links, up to [MAX_FEED_PAGES]); from
     * then on the show keeps every episode. Works for a show you're only looking at, too.
     */
    suspend fun loadWhole(id: ShowId): RefreshOutcome {
        val show = feeds.show(id) ?: return RefreshOutcome.SKIPPED
        return handle(id, fetcher.fetch(show.feed_url)) { result -> apply(id, show.feed_url, result, whole = true) }
    }

    private suspend fun handle(
        id: ShowId,
        result: FetchResult,
        onFetched: suspend (FetchResult.Fetched) -> RefreshOutcome,
    ): RefreshOutcome = when (result) {
        is FetchResult.Fetched -> onFetched(result)
        FetchResult.NotModified -> RefreshOutcome.NOT_MODIFIED.also { feeds.recordNotModified(id) }
        is FetchResult.Unavailable -> RefreshOutcome.UNAVAILABLE.also {
            // A lapsed private feed: keep everything, prompt to replace the URL.
            feeds.recordProblem(id, FeedStatus.UNAVAILABLE, FeedProblem.NEEDS_LOGIN)
        }
        is FetchResult.Failed -> RefreshOutcome.FAILED.also {
            feeds.recordProblem(id, FeedStatus.FAILED, result.reason)
        }
    }

    private suspend fun apply(
        id: ShowId,
        currentUrl: String,
        result: FetchResult.Fetched,
        whole: Boolean,
    ): RefreshOutcome {
        val first = parseOrNull(result.body) ?: run {
            feeds.recordProblem(id, FeedStatus.FAILED, FeedProblem.NOT_A_FEED)
            return RefreshOutcome.FAILED
        }
        result.movedPermanentlyTo?.let { feeds.moveFeed(id, it) }
        val announced = first.newFeedUrl?.takeIf { !FeedUrl.same(it, currentUrl) }
        announced?.let { feeds.moveFeed(id, it) }
        val document = if (whole) withLaterPages(first, result.movedPermanentlyTo ?: currentUrl) else first
        // After an announced move, drop the old URL's cache headers so the next fetch is unconditional.
        val fetched = when (announced) {
            null -> FetchedFeed(document, result.etag, result.lastModified)
            else -> FetchedFeed(document)
        }
        // Whole only if every page came: one that failed leaves its next link, so the page offers it again.
        feeds.applyFeed(id, fetched, whole = whole && document.nextPageUrl == null)
        return RefreshOutcome.UPDATED
    }

    /** [first] with the episodes of every page after it; its next link is left only if one didn't come. */
    private suspend fun withLaterPages(first: FeedDocument, firstUrl: String): FeedDocument {
        val episodes = first.episodes.toMutableList()
        val seen = mutableSetOf(firstUrl)
        var pageUrl = firstUrl
        var next = first.nextPageUrl
        while (next != null && seen.size < MAX_FEED_PAGES) {
            val url = URLBuilder(pageUrl).takeFrom(next).buildString()
            if (!seen.add(url)) return first.copy(episodes = episodes.distinctBy { it.guid }, nextPageUrl = null)
            val page = (fetcher.fetch(url) as? FetchResult.Fetched)?.let { parseOrNull(it.body) } ?: break
            episodes += page.episodes
            pageUrl = url
            next = page.nextPageUrl
        }
        return first.copy(episodes = episodes.distinctBy { it.guid }, nextPageUrl = next)
    }

    private fun parseOrNull(body: String): FeedDocument? = try {
        FeedParser.parse(body)
    } catch (_: FeedParseException) {
        null
    }

    private companion object {
        /** A feed with more pages than this is treated as endless (a loop, or a broken host). */
        const val MAX_FEED_PAGES = 100
    }
}
