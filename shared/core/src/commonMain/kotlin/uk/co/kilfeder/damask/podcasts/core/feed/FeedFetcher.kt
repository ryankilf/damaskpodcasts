package uk.co.kilfeder.damask.podcasts.core.feed

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.URLBuilder
import io.ktor.http.takeFrom
import kotlinx.coroutines.CancellationException
import uk.co.kilfeder.damask.podcasts.core.net.HttpClients
import uk.co.kilfeder.damask.podcasts.core.net.isPermanent
import uk.co.kilfeder.damask.podcasts.core.net.isRedirect
import uk.co.kilfeder.damask.podcasts.core.net.needsLogin
import uk.co.kilfeder.damask.podcasts.core.sync.FeedUrl

/** A successfully fetched and parsed feed, with the cache headers to send next time. */
data class FetchedFeed(
    val document: FeedDocument,
    val etag: String? = null,
    val lastModified: String? = null,
)

sealed interface FetchResult {
    data class Fetched(
        val body: String,
        /** Set when every redirect hop was permanent (301/308): the feed has moved for good. */
        val movedPermanentlyTo: String?,
        val etag: String?,
        val lastModified: String?,
    ) : FetchResult

    /** 304: the cached copy is current. */
    data object NotModified : FetchResult

    /** 401 / 403: a lapsed or revoked private feed. */
    data class Unavailable(val status: Int) : FetchResult

    /** Anything else. */
    data class Failed(val reason: FeedProblem) : FetchResult
}

/**
 * Fetches feeds with conditional GETs. Redirects are followed by hand so a permanent move can
 * update the stored URL (spec › Premium feeds › Replace feed URL).
 */
class FeedFetcher(private val client: HttpClient) {

    suspend fun fetch(url: String, etag: String? = null, lastModified: String? = null): FetchResult = try {
        follow(url, etag, lastModified)
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        FetchResult.Failed(describeNetworkFailure(e))
    }

    private suspend fun follow(url: String, etag: String?, lastModified: String?): FetchResult {
        var current = url
        var allPermanent = true
        repeat(MAX_REDIRECTS + 1) {
            val response = request(current, etag, lastModified)
            val location = response.headers[HttpHeaders.Location]
            if (!response.status.isRedirect || location == null) {
                // An http -> https upgrade alone isn't a move: the stored URL stays as subscribed.
                val moved = allPermanent && !FeedUrl.same(current, url)
                return response.toResult(movedTo = current.takeIf { moved })
            }
            allPermanent = allPermanent && response.status.isPermanent
            current = URLBuilder(current).takeFrom(location).buildString()
        }
        return FetchResult.Failed(FeedProblem.TOO_MANY_REDIRECTS)
    }

    private suspend fun request(url: String, etag: String?, lastModified: String?): HttpResponse =
        client.get(url) {
            header(HttpHeaders.Accept, ACCEPT)
            etag?.let { header(HttpHeaders.IfNoneMatch, it) }
            lastModified?.let { header(HttpHeaders.IfModifiedSince, it) }
        }

    private suspend fun HttpResponse.toResult(movedTo: String?): FetchResult = when (status) {
        HttpStatusCode.OK -> FetchResult.Fetched(
            body = bodyAsText(),
            movedPermanentlyTo = movedTo,
            etag = headers[HttpHeaders.ETag],
            lastModified = headers[HttpHeaders.LastModified],
        )
        HttpStatusCode.NotModified -> FetchResult.NotModified
        else -> if (status.needsLogin) {
            FetchResult.Unavailable(status.value)
        } else {
            FetchResult.Failed(describeStatus(status.value))
        }
    }

    companion object {
        private const val ACCEPT = "application/rss+xml, application/xml;q=0.9, text/xml;q=0.8, */*;q=0.5"
        private const val MAX_REDIRECTS = 5

        /** The fetcher the app uses, on the shared feed client ([HttpClients.feeds]). */
        fun create(): FeedFetcher = FeedFetcher(HttpClients.feeds)
    }
}
