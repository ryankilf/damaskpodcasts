package uk.co.kilfeder.damask.podcasts.core.feed

import io.ktor.http.HttpStatusCode
import uk.co.kilfeder.damask.podcasts.core.net.isCleartextRefused
import uk.co.kilfeder.damask.podcasts.core.net.isSecureConnectionFailure
import uk.co.kilfeder.damask.podcasts.core.net.isServerError
import uk.co.kilfeder.damask.podcasts.core.net.isTimeout

/**
 * Why a feed couldn't be read, for the UI to put into words (strings live in the app's
 * resources, never here). Never carries the URL: private feed addresses are secrets.
 */
enum class FeedProblem {
    /** 404 or 410: the show's address leads nowhere now. */
    GONE,

    /** 429: the show's server asked us to slow down. */
    BUSY,

    /** 5xx: the show's server is having problems. */
    SERVER_TROUBLE,

    /** 401 or 403: a private feed that needs a login, or whose subscription has lapsed. */
    NEEDS_LOGIN,

    /** Only offered over plain HTTP, which the platform refuses. */
    INSECURE_ONLY,

    /** The secure connection (TLS, certificates) failed. */
    SECURE_FAILED,

    /** The server took too long to answer. */
    TIMED_OUT,

    /** No connection could be made. */
    NO_CONNECTION,

    /** Redirected too many times. */
    TOO_MANY_REDIRECTS,

    /** It answered, but not with a podcast feed. */
    NOT_A_FEED,

    /** Any other error status. */
    OTHER,
}

/** What an HTTP error status means for a feed. */
internal fun describeStatus(status: Int): FeedProblem = when {
    status == HttpStatusCode.NotFound.value || status == HttpStatusCode.Gone.value -> FeedProblem.GONE
    status == HttpStatusCode.TooManyRequests.value -> FeedProblem.BUSY
    HttpStatusCode.fromValue(status).isServerError -> FeedProblem.SERVER_TROUBLE
    else -> FeedProblem.OTHER
}

/** What a failed request means for a feed. */
internal fun describeNetworkFailure(e: Throwable): FeedProblem = when {
    e.isCleartextRefused -> FeedProblem.INSECURE_ONLY
    e.isSecureConnectionFailure -> FeedProblem.SECURE_FAILED
    e.isTimeout -> FeedProblem.TIMED_OUT
    else -> FeedProblem.NO_CONNECTION
}
