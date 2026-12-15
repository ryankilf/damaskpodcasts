package uk.co.kilfeder.damask.podcasts.presentation.downloads

import uk.co.kilfeder.damask.podcasts.core.model.HOUR_MS
import uk.co.kilfeder.damask.podcasts.presentation.START_MS
import uk.co.kilfeder.damask.podcasts.presentation.awaitThat
import uk.co.kilfeder.damask.podcasts.presentation.seedShow
import uk.co.kilfeder.damask.podcasts.presentation.tempDatabaseFile
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import uk.co.kilfeder.damask.podcasts.core.data.desktopDriverFactory
import uk.co.kilfeder.damask.podcasts.core.downloads.AudioTransfer
import uk.co.kilfeder.damask.podcasts.presentation.format.Period
import uk.co.kilfeder.damask.podcasts.presentation.format.PeriodUnit
import uk.co.kilfeder.damask.podcasts.core.downloads.DownloadState
import uk.co.kilfeder.damask.podcasts.core.model.DownloadOrigin
import uk.co.kilfeder.damask.podcasts.core.model.EpisodeKey
import uk.co.kilfeder.damask.podcasts.core.model.ShowId
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue


private class FakePlatform(dir: File) : DownloadPlatform {
    override val network = MutableStateFlow(NetworkStatus(NetworkType.WIFI))
    override val directory: String = dir.absolutePath
    var free = Long.MAX_VALUE
    val pending = mutableListOf<Boolean>()

    override fun freeBytes() = free

    override fun onPendingChanged(pending: Boolean) {
        this.pending += pending
    }
}

/** Longer than the old fixed Undo window, shorter than a long snackbar. */
private const val AWAIT_SNACKBAR_MS = 7_000L

class DownloadsTest {
    private val file = tempDatabaseFile("downloads")
    private val dir = createTempDirectory("damask-dl").toFile()
    private val platform = FakePlatform(dir)
    private val audio = ByteArray(100_000) { it.toByte() }
    private var requests = 0
    private val graph = AppGraph(
        desktopDriverFactory(file),
        autoRefresh = false,
        wallClockMs = { START_MS },
        mainDispatcher = Dispatchers.Default.limitedParallelism(1),
        downloadPlatform = platform,
        audioTransfer = {
            AudioTransfer(HttpClient(MockEngine {
                requests++
                respond(audio, HttpStatusCode.OK, headersOf(HttpHeaders.ContentLength, audio.size.toString()))
            }))
        },
    )
    private val key = EpisodeKey(ShowId("hist"), "h1")

    @AfterTest
    fun cleanUp() {
        file.delete()
        dir.deleteRecursively()
    }

    private fun seed() {
        val db = graph.db
        db.seedShow("hist", "history")
        db.feedQueries.upsertShowFeed("hist", "Fieldnotes", null, null, null, null)
        db.feedQueries.upsertEpisode(
            "hist", "h1", "The winter of 1947", START_MS - HOUR_MS, "https://cdn/h1.mp3", null, HOUR_MS, null, null,
            enclosure_length = audio.size.toLong(), enclosure_type = "audio/mpeg",
        )
    }

    @Test
    fun aDownloadYouAskForLandsOnDiskAndPlaysFromThere() = runBlocking {
        seed()
        graph.downloads.request(listOf(key), mobileOk = false)
        awaitThat("done") { graph.downloadRepository.all().singleOrNull()?.state == DownloadState.DONE }
        val record = graph.downloadRepository.all().single()
        assertEquals(DownloadOrigin.CHOSEN, record.origin)
        assertEquals(audio.size.toLong(), File(record.path!!).length())
        assertEquals(record.path, graph.episodes.media(key)?.localPath)
        awaitThat("shown as downloaded") {
            graph.downloads.view.value.records[key]?.state == DownloadState.DONE
        }
        graph.downloads.remove(listOf(key))
        assertTrue(!File(record.path!!).exists(), "removing deletes the file")
    }

    @Test
    fun aDeleteWaitsForTheSnackbarSoUndoWorksAsLongAsItShows() = runBlocking {
        seed()
        graph.downloads.request(listOf(key), mobileOk = false)
        awaitThat("done") { graph.downloadRepository.all().singleOrNull()?.state == DownloadState.DONE }
        val path = graph.downloadRepository.all().single().path!!
        val requests = graph.downloadRequests

        requests.deleteWithUndo(listOf(key))
        awaitThat("hidden everywhere") { key !in graph.downloads.view.value.records }
        // Long after any timer would have fired, the snackbar is still up: nothing is deleted.
        delay(AWAIT_SNACKBAR_MS)
        assertTrue(File(path).exists(), "still on disk while Undo shows")
        requests.undoDelete(DownloadEvent.Deleted(listOf(key)))
        awaitThat("back after Undo") { graph.downloads.view.value.records[key]?.state == DownloadState.DONE }

        val event = DownloadEvent.Deleted(listOf(key))
        requests.deleteWithUndo(event.keys)
        requests.finishDelete(event)
        awaitThat("deleted once the snackbar goes") { graph.downloadRepository.all().isEmpty() }
        awaitThat("nothing left pending") { key !in graph.downloads.deleting.value }
        assertTrue(!File(path).exists(), "file removed")
    }

    @Test
    fun aDownloadWhoseFileIsEmptyIsFetchedAgain() = runBlocking {
        seed()
        graph.downloads.request(listOf(key), mobileOk = false)
        awaitThat("done") { graph.downloadRepository.all().singleOrNull()?.state == DownloadState.DONE }
        val path = graph.downloadRepository.all().single().path!!
        File(path).writeBytes(ByteArray(0))
        graph.sweepDownloads()
        awaitThat("fetched again") { File(path).length() == audio.size.toLong() }
        assertEquals(DownloadOrigin.CHOSEN, graph.downloadRepository.all().single().origin)
    }

    @Test
    fun onMobileDataItWaitsForWifi() = runBlocking {
        seed()
        platform.network.value = NetworkStatus(NetworkType.MOBILE)
        awaitThat("mobile seen") { !graph.downloads.connection.value.kind.name.startsWith("WIFI") }
        graph.downloads.request(listOf(key), mobileOk = false)
        awaitThat("queued") { graph.downloads.records.value[key] != null }
        delay(300)
        assertEquals(0, requests, "nothing fetched on mobile data")
        val episode = graph.libraryRepository.load().episode(key)!!
        assertEquals(DownloadKind.WAITING_FOR_WIFI, graph.downloads.view.value.status(episode).kind)
        platform.network.value = NetworkStatus(NetworkType.WIFI)
        awaitThat("done on Wi-Fi") { graph.downloadRepository.all().singleOrNull()?.state == DownloadState.DONE }
    }

    @Test
    fun autoDownloadFetchesTheTopOfUpNext() = runBlocking {
        seed()
        graph.downloads.setSettings(DownloadSettings(graph.downloads.settings.value.policy.copy(autoDownload = true)))
        awaitThat("auto download done") {
            val record = graph.downloadRepository.all().singleOrNull()
            record?.origin == DownloadOrigin.AUTO && record.state == DownloadState.DONE
        }
    }

    @Test
    fun clearingAutoDownloadsTurnsItOffAndKeepsWhatYouChose() = runBlocking {
        seed()
        graph.downloads.setSettings(DownloadSettings(graph.downloads.settings.value.policy.copy(autoDownload = true)))
        awaitThat("auto download done") {
            graph.downloadRepository.all().singleOrNull()?.state == DownloadState.DONE
        }
        val autoFile = File(graph.downloadRepository.all().single().path!!)
        val chosen = EpisodeKey(ShowId("hist"), "h0")
        graph.db.feedQueries.upsertEpisode(
            "hist", "h0", "The long thaw", START_MS - 2 * HOUR_MS, "https://cdn/h0.mp3", null, HOUR_MS, null, null,
            enclosure_length = audio.size.toLong(), enclosure_type = "audio/mpeg",
        )
        graph.downloads.request(listOf(chosen), mobileOk = false)
        awaitThat("chosen done") {
            graph.downloadRepository.all().any { it.key == chosen && it.state == DownloadState.DONE }
        }
        graph.downloads.stopAuto()
        assertEquals(false, graph.downloads.settings.value.policy.autoDownload, "auto download is off")
        assertEquals(listOf(chosen), graph.downloadRepository.all().map { it.key }, "only yours is left")
        assertTrue(!autoFile.exists(), "the auto download's file is gone")
        graph.downloads.sweepNow()
        val afterSweep = graph.downloadRepository.all().map { it.key }
        assertEquals(listOf(chosen), afterSweep, "and the next sweep fetches nothing")
    }

    @Test
    fun storageFullPausesWithoutDeleting() = runBlocking {
        seed()
        platform.free = 1
        graph.downloads.request(listOf(key), mobileOk = false)
        awaitThat("waiting for space") { graph.downloads.view.value.spaceFull }
        assertEquals(DownloadBanner.STORAGE_FULL, graph.downloads.view.value.banner())
        assertEquals(DownloadState.QUEUED, graph.downloadRepository.all().single().state)
    }
}

class PeriodTest {
    @Test
    fun daysAreSaidTheWayPeopleSayThem() {
        assertEquals(Period(1, PeriodUnit.DAYS), Period.of(1))
        assertEquals(Period(1, PeriodUnit.WEEKS), Period.of(7))
        assertEquals(Period(1, PeriodUnit.MONTHS), Period.of(30))
        assertEquals(Period(3, PeriodUnit.MONTHS), Period.of(91))
        assertEquals(Period(6, PeriodUnit.MONTHS), Period.of(183))
        assertEquals(Period(1, PeriodUnit.YEARS), Period.of(365))
    }
}
