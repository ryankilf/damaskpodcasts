package uk.co.kilfeder.damask.podcasts.core.data

import uk.co.kilfeder.damask.podcasts.core.downloads.DownloadState
import uk.co.kilfeder.damask.podcasts.core.model.SavedAudio
import uk.co.kilfeder.damask.podcasts.core.model.DownloadOrigin
import uk.co.kilfeder.damask.podcasts.core.model.HOUR_MS
import uk.co.kilfeder.damask.podcasts.core.NOW_MS
import uk.co.kilfeder.damask.podcasts.core.db.DamaskDatabase
import uk.co.kilfeder.damask.podcasts.core.guids
import uk.co.kilfeder.damask.podcasts.core.model.CategoryId
import uk.co.kilfeder.damask.podcasts.core.model.EpisodeKey
import uk.co.kilfeder.damask.podcasts.core.model.PlayContext
import uk.co.kilfeder.damask.podcasts.core.model.PlayedBy
import uk.co.kilfeder.damask.podcasts.core.model.ShowId
import uk.co.kilfeder.damask.podcasts.core.model.ShowType
import uk.co.kilfeder.damask.podcasts.core.rotation.Rotation
import uk.co.kilfeder.damask.podcasts.core.model.DAY_MS
import uk.co.kilfeder.damask.podcasts.core.rules.ListeningRules
import uk.co.kilfeder.damask.podcasts.core.model.MINUTE_MS
import kotlinx.datetime.TimeZone
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class DatabaseTest {
    private val driver = inMemoryDriver()
    private val db = DamaskDatabase(driver)
    private var now = NOW_MS
    private val clock = DeviceClock(db) { now }
    private val store = ListeningRepository(db, clock)
    private val repository = LibraryRepository(db)

    @AfterTest
    fun close() = driver.close()

    private fun category(id: String) = db.categoryQueries.upsert(id, id, is_system = 0, deleted = 0, hlc = 1)

    private fun show(id: String, category: String, feedUrl: String = "https://$id.example.com/feed", hlc: Long = 1) {
        db.showQueries.upsert(
            id = id,
            feed_url = feedUrl,
            feed_url_norm = feedUrl,
            category_id = category,
            episode_order = null,
            subscribed = 1,
            hlc = hlc,
        )
    }

    private fun feedEpisode(show: String, guid: String, publishedDaysAgo: Long = 1) {
        db.feedQueries.upsertEpisode(
            show_id = show,
            guid = guid,
            title = "Episode $guid",
            published_at = NOW_MS - publishedDaysAgo * DAY_MS,
            enclosure_url = "https://cdn.example.com/$guid.mp3",
            image_url = null,
            duration_ms = HOUR_MS,
            notes_html = "<p>Notes for $guid</p>",
            video_url = null,
            enclosure_length = 52_000_000,
            enclosure_type = "audio/mpeg",
        )
    }

    private fun key(show: String, guid: String) = EpisodeKey(ShowId(show), guid)

    // --- Schema --------------------------------------------------------------------------------

    @Test
    fun uncategorisedIsSeededWithAFixedId() {
        val system = db.categoryQueries.selectLive().executeAsList().single()
        assertEquals("uncategorised", system.id)
        assertEquals(1, system.is_system)
    }

    @Test
    fun upsertsAreLastWriteWins() {
        db.episodeStateQueries.upsertPosition("s", "e", 5_000, null, null, hlc = 10)
        db.episodeStateQueries.upsertPosition("s", "e", 1_000, null, null, hlc = 5) // older: ignored
        assertEquals(5_000, db.episodeStateQueries.selectPosition("s", "e").executeAsOne().position_ms)
        db.episodeStateQueries.upsertPosition("s", "e", 9_000, null, null, hlc = 11)
        assertEquals(9_000, db.episodeStateQueries.selectPosition("s", "e").executeAsOne().position_ms)
    }

    @Test
    fun applePrefillPrefersTheSubcategoryRow() {
        category("news")
        category("politics")
        db.appleCategoryMapQueries.upsert("News", "", "news", 0, 1)
        db.appleCategoryMapQueries.upsert("News", "Politics", "politics", 0, 1)
        assertEquals("politics", db.appleCategoryMapQueries.selectPrefill("News", "Politics").executeAsOne())
        assertEquals("news", db.appleCategoryMapQueries.selectPrefill("News", "Daily").executeAsOne())
        assertNull(db.appleCategoryMapQueries.selectPrefill("Comedy", "").executeAsOneOrNull())
    }

    @Test
    fun listenStatsAccumulateLocally() {
        db.listenStatsQueries.addLocal("d", "2026-11-27", "news", wall_ms = 60_000, content_ms = 90_000, hlc = 1)
        db.listenStatsQueries.addLocal("d", "2026-11-27", "news", wall_ms = 30_000, content_ms = 60_000, hlc = 2)
        val row = db.listenStatsQueries.selectByDevice("d").executeAsOne()
        assertEquals(90_000, row.wall_ms)
        assertEquals(150_000, row.content_ms)
    }

    @Test
    fun notesAndMediaAreReadOneEpisodeAtATime() {
        show("s", "uncategorised")
        feedEpisode("s", "e")
        val lookup = EpisodeRepository(db)
        assertEquals("<p>Notes for e</p>", lookup.notes(key("s", "e")))
        assertNull(lookup.notes(key("s", "missing")))
        assertEquals(EpisodeMedia("https://cdn.example.com/e.mp3", null), lookup.media(key("s", "e")))
        assertNull(lookup.media(key("s", "missing")))
    }

    // --- User state ----------------------------------------------------------------------------

    @Test
    fun listenTimeAddsUpPerDayAndCategory() {
        store.addListenTime(CategoryId("news"), "2026-11-27", wallMs = 60_000, contentMs = 90_000)
        store.addListenTime(CategoryId("news"), "2026-11-27", wallMs = 30_000, contentMs = 30_000)
        store.addListenTime(CategoryId("news"), "2026-11-27", wallMs = 0, contentMs = 0)
        val row = db.listenStatsQueries.selectByDevice(clock.deviceId).executeAsList().single()
        assertEquals(90_000, row.wall_ms)
        assertEquals(120_000, row.content_ms)
    }

    @Test
    fun recordingListeningBucketsByLocalDayAndSkipsThePlaceOnceMarkedPlayed() {
        show("s", "uncategorised")
        feedEpisode("s", "e")
        val listened = Listened(
            key = key("s", "e"), context = PlayContext.UpNext, categoryId = CategoryId("news"),
            positionMs = 10 * MINUTE_MS, durationMs = HOUR_MS, wallMs = MINUTE_MS, contentMs = MINUTE_MS,
            finished = false, markedPlayed = true,
        )
        // 23:30 UTC on 27 November is already the 28th in Auckland.
        val lateEvening = Instant.parse("2026-11-27T23:30:00Z").toEpochMilliseconds()
        store.recordListening(listened, lateEvening, TimeZone.of("Pacific/Auckland"))
        assertEquals("2026-11-28", db.listenStatsQueries.selectByDevice(clock.deviceId).executeAsList().single().day)
        assertNull(db.episodeStateQueries.selectPosition("s", "e").executeAsOneOrNull())

        store.recordListening(listened.copy(markedPlayed = false), lateEvening, TimeZone.UTC)
        assertEquals(10 * MINUTE_MS, db.episodeStateQueries.selectPosition("s", "e").executeAsOne().position_ms)
    }

    @Test
    fun savingPositionCreatesTheMinimalRecordForPlayed() {
        show("s", "uncategorised")
        feedEpisode("s", "e")
        store.savePosition(key("s", "e"), 10 * MINUTE_MS, HOUR_MS, PlayContext.UpNext)
        val meta = assertNotNull(db.episodeMetaQueries.selectByKey("s", "e").executeAsOneOrNull())
        assertEquals("Episode e", meta.title)
        assertEquals("UP_NEXT", db.episodeStateQueries.selectPosition("s", "e").executeAsOne().play_context)
    }

    @Test
    fun markUnplayedResetsThePosition() {
        show("s", "uncategorised")
        feedEpisode("s", "e")
        store.savePosition(key("s", "e"), 40 * MINUTE_MS, HOUR_MS, PlayContext.UpNext)
        store.markPlayed(key("s", "e"), PlayedBy.FINISHED)
        store.markUnplayed(key("s", "e"))
        assertEquals(0, db.episodeStateQueries.selectPlayed("s", "e").executeAsOne().played)
        assertEquals(0, db.episodeStateQueries.selectPosition("s", "e").executeAsOne().position_ms)
    }

    @Test
    fun clockKeepsIncreasingAcrossRestartsEvenIfTheWallClockGoesBack() {
        show("s", "uncategorised")
        feedEpisode("s", "e")
        store.savePosition(key("s", "e"), MINUTE_MS, null, PlayContext.None)
        val first = db.episodeStateQueries.selectPosition("s", "e").executeAsOne().hlc

        now -= DAY_MS // the device clock is wound back a day, then the app restarts
        val restartedClock = DeviceClock(db) { now }
        val restarted = ListeningRepository(db, restartedClock)
        restarted.savePosition(key("s", "e"), 2 * MINUTE_MS, null, PlayContext.None)
        val second = db.episodeStateQueries.selectPosition("s", "e").executeAsOne()

        assertEquals(clock.deviceId, restartedClock.deviceId)
        assertTrue(second.hlc > first, "the newer write must win")
        assertEquals(2 * MINUTE_MS, second.position_ms)
    }

    @Test
    fun playerDurationReplacesTheFeedDuration() {
        show("s", "uncategorised")
        feedEpisode("s", "e")
        store.reportPlayerDuration(key("s", "e"), 2 * HOUR_MS)
        val episode = repository.load().episodes.single()
        assertEquals(2 * HOUR_MS, episode.durationMs)
    }

    // --- Library -------------------------------------------------------------------------------

    @Test
    fun playedOutlivesTheFeed() {
        show("s", "uncategorised")
        feedEpisode("s", "old", publishedDaysAgo = 30)
        store.markPlayed(key("s", "old"), PlayedBy.FINISHED)
        db.feedQueries.deleteEpisode("s", "old") // pruned by retention

        val library = repository.load()
        val rotation = Rotation(library, ListeningRules(), now)
        assertEquals(listOf("old"), rotation.played().guids)
        assertEquals(NOW_MS - 30 * DAY_MS, library.episodes.single().publishedAt)
    }

    @Test
    fun loadsShowsWithSettingsAndFeedType() {
        category("drama")
        show("saga", "drama")
        db.feedQueries.upsertShowFeed("saga", "Saga", null, itunes_type = "serial", author = null, description = null)
        val show = repository.load().showsById.getValue(ShowId("saga"))
        assertEquals(ShowType.SERIAL, show.type)
        assertEquals(CategoryId("drama"), show.categoryId)
    }

    @Test
    fun endToEndTheRotationRunsOverTheDatabase() {
        category("history")
        category("tech")
        show("hist", "history")
        show("tech", "tech")
        feedEpisode("hist", "h-old", publishedDaysAgo = 9)
        feedEpisode("hist", "h-new")
        feedEpisode("tech", "t-old", publishedDaysAgo = 9)
        feedEpisode("tech", "t-new")
        store.markPlayed(key("tech", "t-old"), PlayedBy.FINISHED) // Tech listened just now

        val rotation = Rotation(repository.load(), ListeningRules(), now)
        // History (never listened) leads; one episode per category per round.
        assertEquals(listOf("h-new", "t-new", "h-old"), rotation.upNext().guids)
        assertEquals(listOf("history", "Uncategorised", "tech"), rotation.genres().map { it.name })
    }

    // --- Downloads -----------------------------------------------------------------------------

    @Test
    fun downloadsReachTheLibraryAndPlayback() {
        category("c")
        show("s", "c")
        feedEpisode("s", "e")
        val downloads = DownloadRepository(db)
        downloads.request(key("s", "e"), DownloadOrigin.AUTO, mobileOk = false, nowMs = NOW_MS)
        val queued = LibraryRepository(db).load().episode(key("s", "e"))!!
        assertEquals(SavedAudio(DownloadOrigin.AUTO, done = false), queued.download)
        assertEquals(52_000_000L, queued.enclosureBytes)
        assertNull(EpisodeRepository(db).media(key("s", "e"))!!.localPath, "not until it's done")

        downloads.request(key("s", "e"), DownloadOrigin.CHOSEN, mobileOk = true, nowMs = NOW_MS)
        downloads.markDone(key("s", "e"), DownloadOrigin.AUTO, "/d/e.mp3", 51_000_000, NOW_MS)
        val record = downloads.all().single()
        assertEquals(DownloadOrigin.CHOSEN, record.origin, "asking for it makes it yours; done keeps that")
        assertEquals(true, record.mobileOk)
        assertEquals("/d/e.mp3", EpisodeRepository(db).media(key("s", "e"))!!.localPath)
        assertEquals(true, LibraryRepository(db).load().episode(key("s", "e"))!!.isDownloaded)

        downloads.delete(key("s", "e"))
        assertEquals(emptyList(), downloads.all())
    }

    @Test
    fun aFailedDownloadAskedForAgainIsQueued() {
        val downloads = DownloadRepository(db)
        downloads.request(key("s", "e"), DownloadOrigin.CHOSEN, mobileOk = false, nowMs = NOW_MS)
        downloads.markFailed(key("s", "e"))
        assertEquals(DownloadState.FAILED, downloads.all().single().state)
        downloads.request(key("s", "e"), DownloadOrigin.AUTO, mobileOk = false, nowMs = NOW_MS)
        assertEquals(DownloadState.QUEUED, downloads.all().single().state)
        assertEquals(DownloadOrigin.CHOSEN, downloads.all().single().origin)
    }
}
