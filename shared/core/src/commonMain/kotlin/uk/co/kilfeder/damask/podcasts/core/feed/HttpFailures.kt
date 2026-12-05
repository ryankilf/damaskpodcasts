package uk.co.kilfeder.damask.podcasts.core.feed

import io.ktor.http.HttpStatusCode

/**
 * What a failed request means, decided once for feeds, the directory, downloads and streaming:
 * which statuses are redirects or worth retrying, and how a failure is put in plain English.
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

/** 401 / 403: a private feed whose subscription has lapsed, or one that needs a login. */
const val NEEDS_LOGIN = "Needs a login or subscription"

/** A plain-English reason for an HTTP error status (never the number itself). */
internal fun describeStatus(status: Int): String = when {
    status == HttpStatusCode.NotFound.value || status == HttpStatusCode.Gone.value -> "This show has gone"
    status == HttpStatusCode.TooManyRequests.value -> "The show’s server is busy"
    HttpStatusCode.fromValue(status).isServerError -> "The show’s server is having problems"
    else -> "Couldn’t load it"
}

/**
 * A short, plain-English reason for a failed request, shown to users and logged. Never includes
 * the URL. Exception types differ by platform (JVM, Android, Darwin), so they're matched by name,
 * through the causes too.
 */
internal fun describeNetworkFailure(e: Throwable): String = when {
    // Android refusing plain HTTP ("CLEARTEXT communication not permitted").
    e.causedBy(CLEARTEXT_REFUSED) -> "No secure connection available"
    e.causedBy(SECURE_CONNECTION_FAILED) -> "Secure connection failed"
    e.causedBy(TIMED_OUT) -> "Took too long"
    else -> "Couldn’t connect"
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
