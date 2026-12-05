package uk.co.kilfeder.damask.podcasts.presentation.playback

import uk.co.kilfeder.damask.podcasts.core.playback.ResumePosition
import uk.co.kilfeder.damask.podcasts.core.model.ShowId
import uk.co.kilfeder.damask.podcasts.core.model.EpisodeKey
import kotlinx.coroutines.flow.first
import uk.co.kilfeder.damask.podcasts.core.model.DAY_MS
import uk.co.kilfeder.damask.podcasts.core.model.HOUR_MS
import uk.co.kilfeder.damask.podcasts.core.model.MINUTE_MS
import uk.co.kilfeder.damask.podcasts.presentation.START_MS
import uk.co.kilfeder.damask.podcasts.presentation.awaitThat
import uk.co.kilfeder.damask.podcasts.presentation.seedShow
import uk.co.kilfeder.damask.podcasts.presentation.tempDatabaseFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import uk.co.kilfeder.damask.podcasts.core.data.desktopDriverFactory
import uk.co.kilfeder.damask.podcasts.core.model.PlayContext
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph
import uk.co.kilfeder.damask.podcasts.presentation.episodes.EpisodeId
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue


/** Plays nothing; tests drive it by setting the position and sending events. */
private class FakeEngine : AudioEngine {
    override val available = true
    override var positionMs = 0L
    override var durationMs: Long? = null
    var emit: (EngineEvent) -> Unit = {}
    val loads = mutableListOf<MediaRequest>()
    var cleared = 0
    override val castTarget = MutableStateFlow<CastTarget?>(null)
    override val playsVideo = true
    val watches = mutableListOf<Boolean>()

    override fun watch(video: Boolean) {
        watches += video
    }

    override fun setListener(listener: (EngineEvent) -> Unit) {
        emit = listener
    }

    override fun load(request: MediaRequest, playWhenReady: Boolean) {
        loads += request
        positionMs = request.startMs
        emit(EngineEvent.PlayingChanged(playWhenReady))
    }

    override fun play() = emit(EngineEvent.PlayingChanged(true))

    override fun pause() = emit(EngineEvent.PlayingChanged(false))

    override fun seekTo(positionMs: Long) {
        val from = this.positionMs
        this.positionMs = positionMs
        emit(EngineEvent.Seeked(from, positionMs))
    }

    override fun setSpeed(speed: Float) = Unit

    override fun clear() {
        cleared++
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class PlaybackControllerTest {
    private val file = tempDatabaseFile("playback")
    private var now = START_MS
    private val engine = FakeEngine()
    private val graph = AppGraph(
        desktopDriverFactory(file),
        wallClockMs = { now },
        autoRefresh = false,
        engineFactory = { engine },
        mainDispatcher = Dispatchers.Default.limitedParallelism(1),
    )
    private val playback = graph.playback

    @AfterTest
    fun cleanUp() {
        file.delete()
    }

    private fun seed() {
        val db = graph.db
        db.seedShow("hist", "history")
        db.seedShow("pol", "news")
        listOf("hist" to "h1", "pol" to "p1").forEach { (show, guid) ->
            val published = START_MS - DAY_MS
            val audio = "https://cdn.example/$guid.mp3"
            // p1 has a video version (podcast:alternateEnclosure); h1 is audio only.
            val video = if (guid == "p1") "https://cdn.example/$guid.m3u8" else null
            db.feedQueries.upsertEpisode(
                show, guid, "Episode $guid", published, audio, null, HOUR_MS, null, video,
                enclosure_length = null, enclosure_type = null,
            )
        }
    }

    private fun position(show: String, guid: String) =
        graph.db.episodeStateQueries.selectPosition(show, guid).executeAsOneOrNull()

    private fun played(show: String, guid: String) =
        graph.db.episodeStateQueries.selectPlayed(show, guid).executeAsOneOrNull()

    private suspend fun startPlaying(id: EpisodeId, context: PlayContext?) {
        playback.play(id, context)
        awaitThat("loaded") { playback.state.value?.id == id }
        engine.emit(EngineEvent.Prepared(HOUR_MS))
        engine.emit(EngineEvent.PlayingChanged(true))
        awaitThat("playing") { playback.state.value?.isPlaying == true }
    }

    @Test
    fun pausingSavesPositionContextAndListeningTime() = runBlocking {
        seed()
        startPlaying(EpisodeId("hist", "h1"), PlayContext.UpNext)
        assertEquals("https://cdn.example/h1.mp3", engine.loads.single().uri)
        now += 10 * MINUTE_MS
        engine.positionMs = 10 * MINUTE_MS
        engine.pause()
        awaitThat("position saved") { position("hist", "h1")?.position_ms == 10 * MINUTE_MS }
        assertEquals("UP_NEXT", position("hist", "h1")?.play_context)
        val stats = graph.db.listenStatsQueries.selectByDevice(graph.db.deviceQueries.selectDevice().executeAsOne().id)
            .executeAsList().single()
        assertEquals("history", stats.category_id)
        assertEquals(10 * MINUTE_MS, stats.wall_ms)
        assertEquals(10 * MINUTE_MS, stats.content_ms)
    }

    @Test
    fun anEpisodeWithVideoCanBeWatchedAndSwitchedBack() = runBlocking {
        seed()
        startPlaying(EpisodeId("pol", "p1"), PlayContext.None)
        assertEquals("https://cdn.example/p1.m3u8", engine.loads.single().videoUri)
        assertTrue(playback.state.value?.canWatch == true)
        playback.watch(true)
        awaitThat("watching") { playback.state.value?.watching == true }
        playback.watch(false)
        awaitThat("listening again") { playback.state.value?.watching == false }
        assertEquals(listOf(true, false), engine.watches)
    }

    @Test
    fun watchingAnEpisodeThatIsntPlayingStartsItOnItsVideo() = runBlocking {
        seed()
        playback.play(EpisodeId("pol", "p1"), PlayContext.None, watch = true)
        awaitThat("playing, watching") { playback.state.value?.let { it.isPlaying && it.watching } == true }
        assertEquals(listOf(true), engine.watches)
    }

    @Test
    fun anAudioOnlyEpisodeCantBeWatched() = runBlocking {
        seed()
        startPlaying(EpisodeId("hist", "h1"), PlayContext.None)
        playback.watch(true)
        playback.togglePlayPause()
        awaitThat("paused") { playback.state.value?.isPlaying == false }
        assertEquals(false, playback.state.value?.canWatch)
        assertEquals(emptyList(), engine.watches)
    }

    @Test
    fun resumingUsesTheSavedPositionAndContext() = runBlocking {
        seed()
        startPlaying(EpisodeId("hist", "h1"), PlayContext.UpNext)
        engine.positionMs = 20 * MINUTE_MS
        engine.pause()
        awaitThat("saved") { position("hist", "h1")?.position_ms == 20 * MINUTE_MS }
        startPlaying(EpisodeId("pol", "p1"), PlayContext.None)
        playback.play(EpisodeId("hist", "h1"), context = null)
        awaitThat("back on h1") { playback.state.value?.id == EpisodeId("hist", "h1") }
        assertEquals(20 * MINUTE_MS, engine.loads.last().startMs)
    }

    /** A place saved on a copy two minutes longer than the feed says (ads), never played here since. */
    private suspend fun savedOnALongerCopy(): EpisodeId {
        val key = EpisodeKey(ShowId("hist"), "h1")
        graph.onDb { graph.listening.savePosition(key, 20 * MINUTE_MS, HOUR_MS + 2 * MINUTE_MS, PlayContext.UpNext) }
        return EpisodeId("hist", "h1")
    }

    @Test
    fun resumingOnTheSameCopyStartsExactlyWhereItWasLeft() = runBlocking {
        seed()
        val h1 = savedOnALongerCopy()
        playback.play(h1, context = null)
        awaitThat("loaded") { playback.state.value?.id == h1 }
        assertEquals(20 * MINUTE_MS, engine.loads.last().startMs, "the feed's length isn't the copy's")
        engine.emit(EngineEvent.Prepared(HOUR_MS + 2 * MINUTE_MS))
        awaitThat("length known") { playback.state.value?.durationMs == HOUR_MS + 2 * MINUTE_MS }
        assertEquals(20 * MINUTE_MS, engine.positionMs, "same copy, so no rewind")
    }

    @Test
    fun resumingOnACopyWithDifferentAdsGoesBackALittle() = runBlocking {
        seed()
        val h1 = savedOnALongerCopy()
        playback.play(h1, context = null)
        awaitThat("loaded") { playback.state.value?.id == h1 }
        engine.emit(EngineEvent.Prepared(HOUR_MS))
        val rewound = 20 * MINUTE_MS - ResumePosition.REWIND_MS
        awaitThat("rewound") { engine.positionMs == rewound }
        engine.positionMs = 25 * MINUTE_MS
        engine.emit(EngineEvent.Prepared(HOUR_MS + MINUTE_MS))
        awaitThat("prepared again") { playback.state.value?.durationMs == HOUR_MS + MINUTE_MS }
        assertEquals(25 * MINUTE_MS, engine.positionMs, "only once")
    }

    @Test
    fun switchingEpisodesWhilePlayingKeepsTheNewOnePlayingAndPausable() = runBlocking {
        seed()
        startPlaying(EpisodeId("hist", "h1"), PlayContext.None)
        playback.play(EpisodeId("pol", "p1"), PlayContext.None)
        val p1 = EpisodeId("pol", "p1")
        awaitThat("p1 playing") { playback.state.value?.let { it.id == p1 && it.isPlaying } == true }
        playback.togglePlayPause()
        awaitThat("paused") { playback.state.value?.isPlaying == false }
    }

    @Test
    fun stoppingInTheLastTwoMinutesFinishesTheEpisode() = runBlocking {
        seed()
        startPlaying(EpisodeId("hist", "h1"), PlayContext.None)
        engine.positionMs = HOUR_MS - MINUTE_MS
        engine.pause()
        awaitThat("finished") { played("hist", "h1")?.played_by == "FINISHED" }
    }

    @Test
    fun reachingTheEndFinishesAndAutoplaysTheNextUpNextEpisode() = runBlocking {
        seed()
        startPlaying(EpisodeId("hist", "h1"), PlayContext.UpNext)
        engine.positionMs = HOUR_MS
        engine.emit(EngineEvent.Ended)
        awaitThat("next loaded") { playback.state.value?.id == EpisodeId("pol", "p1") }
        assertEquals("FINISHED", played("hist", "h1")?.played_by)
        assertEquals("https://cdn.example/p1.mp3", engine.loads.last().uri)
    }

    @Test
    fun withAutoplayOffReachingTheEndStops() = runBlocking {
        seed()
        graph.preferences.setAutoplay(false)
        startPlaying(EpisodeId("hist", "h1"), PlayContext.UpNext)
        engine.emit(EngineEvent.Ended)
        awaitThat("stopped") { playback.state.value == null }
        assertEquals("FINISHED", played("hist", "h1")?.played_by)
        assertEquals(1, engine.loads.size, "nothing else loaded")
    }

    @Test
    fun reachingTheEndWithNoContextStops() = runBlocking {
        seed()
        startPlaying(EpisodeId("hist", "h1"), PlayContext.None)
        engine.emit(EngineEvent.Ended)
        awaitThat("stopped") { playback.state.value == null }
        assertEquals(1, engine.cleared)
    }

    @Test
    fun seekingDoesNotCountSkippedTime() = runBlocking {
        seed()
        startPlaying(EpisodeId("hist", "h1"), PlayContext.None)
        now += MINUTE_MS
        engine.positionMs = MINUTE_MS
        engine.seekTo(30 * MINUTE_MS)
        awaitThat("seek saved") { position("hist", "h1")?.position_ms == 30 * MINUTE_MS }
        now += MINUTE_MS
        engine.positionMs = 31 * MINUTE_MS
        engine.pause()
        awaitThat("pause saved") { position("hist", "h1")?.position_ms == 31 * MINUTE_MS }
        val stats = graph.db.listenStatsQueries.selectByDevice(graph.db.deviceQueries.selectDevice().executeAsOne().id)
            .executeAsList().single()
        assertEquals(2 * MINUTE_MS, stats.content_ms)
    }

    @Test
    fun markingThePlayingEpisodePlayedKeepsItPlayingWithoutSavingOverIt() = runBlocking {
        seed()
        val h1 = EpisodeId("hist", "h1")
        startPlaying(h1, PlayContext.UpNext)
        now += 5 * MINUTE_MS
        engine.positionMs = 5 * MINUTE_MS
        playback.markPlayed(h1)
        assertEquals("MARKED", played("hist", "h1")?.played_by)
        assertEquals(h1, playback.state.value?.id)
        assertEquals(true, playback.state.value?.isPlaying, "still playing")
        // Listening on: the time counts, but no position is saved over the mark.
        now += 5 * MINUTE_MS
        engine.positionMs = 10 * MINUTE_MS
        engine.pause()
        val device = graph.db.deviceQueries.selectDevice().executeAsOne().id
        awaitThat("listening counted") {
            graph.db.listenStatsQueries.selectByDevice(device).executeAsList().sumOf { it.wall_ms } == 10 * MINUTE_MS
        }
        assertNull(position("hist", "h1")?.takeIf { it.position_ms == 10 * MINUTE_MS }, "no place saved after the mark")
        // Unmarked while it's loaded: it's being listened to after all, so its place saves again.
        playback.markUnplayed(h1)
        engine.play()
        now += MINUTE_MS
        engine.positionMs = 11 * MINUTE_MS
        engine.pause()
        awaitThat("place saved again") { position("hist", "h1")?.position_ms == 11 * MINUTE_MS }
        assertEquals(0L, played("hist", "h1")?.played)
    }

    @Test
    fun theSpeedIsRememberedOnThisDeviceForEveryEpisode() = runBlocking {
        seed()
        startPlaying(EpisodeId("hist", "h1"), PlayContext.UpNext)
        playback.setSpeed(1.5f)
        awaitThat("speed set") { playback.state.value?.speed == 1.5f }
        awaitThat("speed saved") { graph.db.appSettingQueries.selectAll().executeAsList().any { it.value_ == "1.5" } }
        // After a restart: a new graph on the same database, and another show's episode.
        val restarted = FakeEngine()
        val again = AppGraph(
            desktopDriverFactory(file),
            wallClockMs = { now },
            autoRefresh = false,
            engineFactory = { restarted },
            mainDispatcher = Dispatchers.Default.limitedParallelism(1),
        )
        again.playback.play(EpisodeId("pol", "p1"), PlayContext.UpNext)
        awaitThat("loaded") { again.playback.state.value?.id == EpisodeId("pol", "p1") }
        assertEquals(1.5f, restarted.loads.single().speed)
        assertEquals(1.5f, again.playback.state.value?.speed)
    }

    @Test
    fun closingTheAppWhilePlayingSavesItsPlace() = runBlocking {
        seed()
        startPlaying(EpisodeId("hist", "h1"), PlayContext.UpNext)
        engine.positionMs = 25 * MINUTE_MS
        playback.stop()
        assertNull(playback.state.value)
        assertEquals(25 * MINUTE_MS, position("hist", "h1")?.position_ms)
        assertNull(played("hist", "h1"), "mid-episode: still in progress")
    }

    @Test
    fun closingTheAppInTheLastStretchCountsAsFinished() = runBlocking {
        seed()
        startPlaying(EpisodeId("hist", "h1"), PlayContext.UpNext)
        engine.positionMs = HOUR_MS - MINUTE_MS
        playback.stop()
        assertEquals("FINISHED", played("hist", "h1")?.played_by)
    }

    @Test
    fun holdingMarkPlayedMovesOnWithoutLeavingItInProgress() = runBlocking {
        seed()
        startPlaying(EpisodeId("hist", "h1"), PlayContext.UpNext)
        engine.positionMs = 20 * MINUTE_MS
        val moved = async(start = CoroutineStart.UNDISPATCHED) { playback.movedOn.first() }
        playback.markPlayed(EpisodeId("hist", "h1"), playNext = true)
        awaitThat("moved on") { playback.state.value?.id == EpisodeId("pol", "p1") }
        assertEquals(MovedOn(EpisodeId("hist", "h1"), EpisodeId("pol", "p1")), moved.await(), "Now Playing is told")
        assertEquals("MARKED", played("hist", "h1")?.played_by)
        // No position was saved on the way out, so nothing can count as listening after the mark.
        assertNull(position("hist", "h1"))
    }

    @Test
    fun castingEndingWithAnEpisodeLoadedOffersResumeHereAtItsPosition() = runBlocking {
        seed()
        startPlaying(EpisodeId("hist", "h1"), PlayContext.None)
        val ended = async(start = CoroutineStart.UNDISPATCHED) { playback.castEnded.first() }
        engine.castTarget.value = CastTarget("Living room", connecting = true)
        engine.castTarget.value = CastTarget("Living room", connecting = false)
        delay(50)
        engine.positionMs = 22 * MINUTE_MS
        engine.castTarget.value = null
        assertEquals(22 * MINUTE_MS, withTimeout(5_000) { ended.await() })
    }

    @Test
    fun aConnectionThatNeverCompletedIsNotAStop() = runBlocking {
        seed()
        startPlaying(EpisodeId("hist", "h1"), PlayContext.None)
        val stops = mutableListOf<Long>()
        val watching = launch(start = CoroutineStart.UNDISPATCHED) { playback.castEnded.collect { stops += it } }
        engine.castTarget.value = CastTarget("Living room", connecting = true)
        delay(50)
        engine.castTarget.value = null
        delay(200)
        watching.cancel()
        assertTrue(stops.isEmpty(), "a failed connection says nothing")
    }
}
