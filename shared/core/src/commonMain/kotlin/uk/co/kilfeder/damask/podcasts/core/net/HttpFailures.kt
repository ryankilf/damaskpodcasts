package uk.co.kilfeder.damask.podcasts.core.net

import io.ktor.http.HttpStatusCode

/**
 * What a failed request means, decided once for feeds, the directory, downloads and streaming:
 * which statuses are redirects or worth retrying, and which kind of network failure an exception
 * is. Exception types differ by platform (JVM, Android, Darwin), so they're matched by name,
 * through the causes too. Feeds put these into a `FeedProblem` (`describeStatus`,
 * `describeNetworkFailure`).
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

/** Android refusing plain HTTP ("CLEARTEXT communication not permitted"). */
internal val Throwable.isCleartextRefused: Boolean get() = causedBy(CLEARTEXT_REFUSED)

/** The secure connection (TLS, certificates) failed. */
internal val Throwable.isSecureConnectionFailure: Boolean get() = causedBy(SECURE_CONNECTION_FAILED)

internal val Throwable.isTimeout: Boolean get() = causedBy(TIMED_OUT)

/** Worth another try? Not a certificate or TLS failure, or HTTP refused: those fail the same way every time. */
internal fun isTransientNetworkFailure(cause: Throwable): Boolean =
    !cause.isSecureConnectionFailure && !cause.isCleartextRefused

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
