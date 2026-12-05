package uk.co.kilfeder.damask.podcasts.core.feed

import io.ktor.http.HttpStatusCode

/**
 * What a failed request means, decided once for feeds, the directory, downloads and streaming:
 * which statuses are redirects or worth retrying, and which [FeedProblem] a failure is.
 */

/** Redirects the app follows itself; [isPermanent] ones mean the feed has moved for good. */
internal val HttpStatusCode.isRedirect: Boolean get() = this in REDIRECTS

internal val HttpStatusCode.isPermanent: Boolean
    get() = this == HttpStatusCode.MovedPermanently || this == HttpStatusCode.PermanentRedirect

internal val HttpStatusCode.isError: Boolean get() = value >= HttpStatusCode.BadRequest.value

internal val HttpStatusCode.isServerError: Boolean get() = value >= HttpStatusCode.InternalServerError.value

/** Worth trying again later: the server's busy (honour Retry-After) or having problems. */
internal val HttpStatusCode.isTransient: Boolean get() = this == HttpStatusCode.TooManyRequests || isServerError

/** A private feed that needs a login, or whose subscription has lapsed. */
internal val HttpStatusCode.needsLogin: Boolean
    get() = this == HttpStatusCode.Unauthorized || this == HttpStatusCode.Forbidden

/** What an HTTP error status means for a feed. */
internal fun describeStatus(status: Int): FeedProblem = when {
    status == HttpStatusCode.NotFound.value || status == HttpStatusCode.Gone.value -> FeedProblem.GONE
    status == HttpStatusCode.TooManyRequests.value -> FeedProblem.BUSY
    HttpStatusCode.fromValue(status).isServerError -> FeedProblem.SERVER_TROUBLE
    else -> FeedProblem.OTHER
}

/**
 * What a failed request means. Exception types differ by platform (JVM, Android, Darwin), so
 * they're matched by name, through the causes too.
 */
internal fun describeNetworkFailure(e: Throwable): FeedProblem = when {
    // Android refusing plain HTTP ("CLEARTEXT communication not permitted").
    e.causedBy(CLEARTEXT_REFUSED) -> FeedProblem.INSECURE_ONLY
    e.causedBy(SECURE_CONNECTION_FAILED) -> FeedProblem.SECURE_FAILED
    e.causedBy(TIMED_OUT) -> FeedProblem.TIMED_OUT
    else -> FeedProblem.NO_CONNECTION
}

/** Worth another try? Not a certificate or TLS failure, or HTTP refused: those fail the same way every time. */
internal fun isTransientNetworkFailure(cause: Throwable): Boolean =
    !cause.causedBy(SECURE_CONNECTION_FAILED) && !cause.causedBy(CLEARTEXT_REFUSED)

private fun Throwable.causedBy(names: List<String>): Boolean =
    generateSequence(this) { it.cause }.take(MAX_CAUSE_DEPTH)
        .map { it::class.simpleName.orEmpty() }
        .any { name -> names.any { it in name } }

private val REDIRECTS = setOf(
    HttpStatusCode.MovedPermanently,
    HttpStatusCode.Found,
    HttpStatusCode.SeeOther,
    HttpStatusCode.TemporaryRedirect,
    HttpStatusCode.PermanentRedirect,
)
private val CLEARTEXT_REFUSED = listOf("UnknownServiceException", "Cleartext")
private val SECURE_CONNECTION_FAILED = listOf("SSL", "Certificate", "CertPath")
private val TIMED_OUT = listOf("Timeout")
private const val MAX_CAUSE_DEPTH = 8
