package uk.co.kilfeder.damask.podcasts.presentation.playback

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import uk.co.kilfeder.damask.podcasts.core.downloads.AudioFetch
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AudioStreamsTest {
    private val audio = ByteArray(10_000) { (it % 251).toByte() }

    private fun streams(honourRange: Boolean, status: HttpStatusCode = HttpStatusCode.OK) =
        AudioStreams(AudioFetch(HttpClient(MockEngine { request ->
            val from = request.headers[HttpHeaders.Range]?.removePrefix("bytes=")?.substringBefore('-')?.toInt()
            val partial = honourRange && from != null
            val body = if (partial) audio.copyOfRange(from!!, audio.size) else audio
            val answer = if (status.value >= 400) status else if (partial) HttpStatusCode.PartialContent else status
            respond(body, answer, headersOf(HttpHeaders.ContentLength, body.size.toString()))
        })))

    private suspend fun AudioStream.readAll(): ByteArray {
        val out = mutableListOf<Byte>()
        val buffer = ByteArray(1024)
        while (true) {
            val n = read(buffer, 0, buffer.size)
            if (n < 0) break
            out += buffer.take(n)
        }
        close()
        return out.toByteArray()
    }

    @Test
    fun aSeekAsksForTheRange() = runBlocking {
        val stream = streams(honourRange = true).open("https://x/a.mp3", from = 4_000, length = null)
        assertEquals(6_000L, stream.length)
        assertContentEquals(audio.copyOfRange(4_000, audio.size), stream.readAll())
    }

    @Test
    fun aServerThatIgnoresTheRangeIsSkippedForward() = runBlocking {
        val stream = streams(honourRange = false).open("https://x/a.mp3", from = 4_000, length = null)
        assertEquals(6_000L, stream.length)
        assertContentEquals(audio.copyOfRange(4_000, audio.size), stream.readAll())
    }

    @Test
    fun anErrorIsRefusedWithItsStatus() = runBlocking {
        val refused = assertFailsWith<StreamRefused> {
            streams(honourRange = true, status = HttpStatusCode.NotFound).open("https://x/a.mp3", 0, null)
        }
        assertEquals(404, refused.status)
    }
}
