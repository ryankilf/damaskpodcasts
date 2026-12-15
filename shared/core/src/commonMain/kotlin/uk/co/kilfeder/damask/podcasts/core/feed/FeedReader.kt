package uk.co.kilfeder.damask.podcasts.core.feed

import io.ktor.http.URLBuilder
import io.ktor.http.takeFrom

/** What reading a feed came to. */
sealed interface FeedRead {
    /** Fetched and parsed. [movedPermanentlyTo] is set when every redirect hop was permanent. */
    data class Read(val feed: FetchedFeed, val movedPermanentlyTo: String?) : FeedRead

    /** The cached copy is current (only when cache headers were sent). */
    data object NotModified : FeedRead

    /** It couldn't be fetched, or isn't a feed. A login wall is [FeedProblem.NEEDS_LOGIN]. */
    data class Unreadable(val problem: FeedProblem) : FeedRead
}

/**
 * Reads a feed: fetches it (with the cache headers given, if any), parses it and, when asked,
 * follows its RFC 5005 next-page links. Refresh, import and adding one show all read feeds here.
 */
class FeedReader(private val fetcher: FeedFetcher) {

    /**
     * Reads [url], sending [etag] and [lastModified] when given. With [allPages], every page after
     * the first is read too (up to [MAX_FEED_PAGES]); the result's next link is left only if one
     * didn't come.
     */
    suspend fun read(
        url: String,
        etag: String? = null,
        lastModified: String? = null,
        allPages: Boolean = false,
    ): FeedRead = when (val result = fetcher.fetch(url, etag, lastModified)) {
        is FetchResult.Fetched -> parseOrNull(result.body)?.let { first ->
            val document = if (allPages) withLaterPages(first, result.movedPermanentlyTo ?: url) else first
            FeedRead.Read(FetchedFeed(document, result.etag, result.lastModified), result.movedPermanentlyTo)
        } ?: FeedRead.Unreadable(FeedProblem.NOT_A_FEED)
        FetchResult.NotModified -> FeedRead.NotModified
        // A lapsed or private feed.
        is FetchResult.Unavailable -> FeedRead.Unreadable(FeedProblem.NEEDS_LOGIN)
        is FetchResult.Failed -> FeedRead.Unreadable(result.reason)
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
