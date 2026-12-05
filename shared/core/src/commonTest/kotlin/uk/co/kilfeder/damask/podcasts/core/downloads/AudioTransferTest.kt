package uk.co.kilfeder.damask.podcasts.core.downloads

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.Path.Companion.toPath
import okio.buffer
import okio.use
import uk.co.kilfeder.damask.podcasts.core.model.EpisodeKey
import uk.co.kilfeder.damask.podcasts.core.model.ShowId
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class AudioTransferTest {
    private val fs = FileSystem.SYSTEM
    private val dir = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "damask-transfer-${Random.nextLong().toULong()}"
    private val audio = ByteArray(200_000) { (it % 251).toByte() }

    @AfterTest
    fun cleanUp() = fs.deleteRecursively(dir)

    private fun client(handler: (String?) -> Pair<HttpStatusCode, ByteArray>) = HttpClient(MockEngine { request ->
        val (status, body) = handler(request.headers[HttpHeaders.Range])
        respond(body, status, headersOf(HttpHeaders.ContentLength, body.size.toString()))
    })

    @Test
    fun fetchesTheWholeFile() = runTest {
        val part = (dir / "a.mp3.part").toString()
        var last = 0L
        val transfer = AudioTransfer(client { HttpStatusCode.OK to audio })
        val size = transfer.fetch("https://x/a.mp3", part) { done, _ -> last = done }
        assertEquals(audio.size.toLong(), size)
        assertEquals(size, last)
        assertContentEquals(audio, fs.read(part.toPath()) { readByteArray() })
    }

    @Test
    fun carriesOnFromWhereItStopped() = runTest {
        val part = dir / "b.mp3.part"
        fs.createDirectories(dir)
        fs.sink(part).buffer().use { it.write(audio, 0, 50_000) }
        var asked: String? = null
        val transfer = AudioTransfer(client { range ->
            asked = range
            HttpStatusCode.PartialContent to audio.copyOfRange(50_000, audio.size)
        })
        transfer.fetch("https://x/b.mp3", part.toString()) { _, total -> assertEquals(audio.size.toLong(), total) }
        assertEquals("bytes=50000-", asked)
        assertContentEquals(audio, fs.read(part) { readByteArray() })
    }

    @Test
    fun aServerThatIgnoresTheRangeStartsAgain() = runTest {
        val part = dir / "c.mp3.part"
        fs.createDirectories(dir)
        fs.sink(part).buffer().use { it.write(ByteArray(10)) }
        AudioTransfer(client { HttpStatusCode.OK to audio }).fetch("https://x/c.mp3", part.toString()) { _, _ -> }
        assertContentEquals(audio, fs.read(part) { readByteArray() })
    }

    @Test
    fun errorsFail() = runTest {
        val failure = assertFailsWith<TransferFailed> {
            AudioTransfer(client { HttpStatusCode.NotFound to ByteArray(0) })
                .fetch("https://x/d.mp3", (dir / "d.part").toString()) { _, _ -> }
        }
        assertEquals(404, failure.status)
    }

    @Test
    fun aRedirectLeftUnfollowedFails() = runTest {
        val failure = assertFailsWith<TransferFailed> {
            AudioTransfer(client { HttpStatusCode.Found to ByteArray(0) })
                .fetch("https://x/e.mp3", (dir / "e.part").toString()) { _, _ -> }
        }
        assertEquals(302, failure.status)
    }

    @Test
    fun nothingSentFails() = runTest {
        assertFailsWith<TransferFailed> {
            AudioTransfer(client { HttpStatusCode.OK to ByteArray(0) })
                .fetch("https://x/f.mp3", (dir / "f.part").toString()) { _, _ -> }
        }
    }

    @Test
    fun filesAreNamedByEpisodeAndStraysFound() {
        val files = DownloadFiles(dir.toString())
        val key = EpisodeKey(ShowId("show-1"), "https://host/ep?id=7")
        val file = files.fileFor(key, "https://cdn/x/ep.MP3?token=abc")
        assertTrue(file.endsWith(".mp3"), file)
        assertEquals(file, files.fileFor(key, "https://cdn/x/ep.MP3?token=abc"))
        fs.createDirectories(dir)
        fs.write(file.toPath()) { writeUtf8("x") }
        fs.write(dir / "old.mp3") { writeUtf8("x") }
        assertEquals(listOf((dir / "old.mp3").toString()), files.strays(setOf(file)))
    }
}
