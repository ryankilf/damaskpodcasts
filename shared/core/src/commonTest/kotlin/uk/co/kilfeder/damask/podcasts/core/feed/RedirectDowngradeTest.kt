package uk.co.kilfeder.damask.podcasts.core.feed

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class RedirectDowngradeTest {
    /**
     * An `http://` enclosure, sent as https, that redirects to `http://` (as BBC's do, via a
     * tracker): followed, not handed back as an empty 302.
     */
    @Test
    fun aRedirectToHttpIsFollowed() = runTest {
        val client = HttpClient(
            MockEngine { request ->
                when (request.url.host) {
                    "a.test" -> respond(
                        content = "",
                        status = HttpStatusCode.Found,
                        headers = headersOf(HttpHeaders.Location, "http://b.test/x.mp3"),
                    )
                    else -> respond("audio", HttpStatusCode.OK)
                }
            },
        ) {
            expectSuccess = false
            followUpgradedRedirects()
        }.upgradeHttpToHttps()
        val response = client.get("http://a.test/x.mp3")
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("audio", response.bodyAsText())
    }
}
