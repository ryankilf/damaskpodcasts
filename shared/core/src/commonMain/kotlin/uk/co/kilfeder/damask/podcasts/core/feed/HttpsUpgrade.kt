package uk.co.kilfeder.damask.podcasts.core.feed

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpSend
import io.ktor.client.plugins.plugin
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.http.URLBuilder
import io.ktor.http.URLProtocol
import kotlinx.coroutines.CancellationException

/**
 * Sends `http://` requests over HTTPS first, like an interceptor: stored URLs are never rewritten.
 * If the HTTPS attempt can't connect or returns an error status, the original `http://` request
 * is sent instead. (Android blocks plain HTTP by default, so on Android that fallback fails with
 * a clear reason; on desktop an HTTP-only feed still works.)
 */
fun HttpClient.upgradeHttpToHttps(): HttpClient = apply {
    plugin(HttpSend).intercept { request ->
        if (request.url.protocol != URLProtocol.HTTP) return@intercept execute(request)
        val call = attempt { execute(secureCopyOf(request)) }
        if (call != null && !call.response.status.isError) call else execute(request)
    }
}

private fun secureCopyOf(request: HttpRequestBuilder) = HttpRequestBuilder().takeFrom(request).apply { url.secure() }

/**
 * [url] over HTTPS if it's plain `http://`, else as it is: the one rule for asking for a podcast's
 * address securely, used by [upgradeHttpToHttps] and by anything that hands an address to
 * something else to fetch (a Chromecast, which plays from a secure page).
 */
fun secureUrl(url: String): String {
    if (!url.startsWith("http:", ignoreCase = true)) return url
    return URLBuilder(url).apply { secure() }.buildString()
}

private fun URLBuilder.secure() {
    if (protocol != URLProtocol.HTTP) return
    protocol = URLProtocol.HTTPS
    if (port == URLProtocol.HTTP.defaultPort) port = URLProtocol.HTTPS.defaultPort
}

/** Runs [block], turning any failure except cancellation into null. */
private suspend fun <T> attempt(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
    null
}
