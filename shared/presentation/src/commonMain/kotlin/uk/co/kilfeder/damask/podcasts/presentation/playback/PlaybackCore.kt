package uk.co.kilfeder.damask.podcasts.presentation.playback

import uk.co.kilfeder.damask.podcasts.presentation.episodes.toId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import uk.co.kilfeder.damask.podcasts.core.model.EpisodeKey
import uk.co.kilfeder.damask.podcasts.core.model.PlayContext
import uk.co.kilfeder.damask.podcasts.core.playback.Autoplay
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph
import uk.co.kilfeder.damask.podcasts.presentation.app.freshRotation

/** How often the position on screen moves on while playing. */
private const val TICK_MS = 500L

/**
 * The playback rules (spec › Finishing and autoplay, Sync › Write triggers): resume where you left
 * off, save on the write triggers, finish on stop in the last couple of minutes or at the true
 * end, then autoplay what the episode's context says comes next. Engine events are handled the
 * same whoever caused them: the app, the notification, headphones or the car.
 *
 * Everything runs under one lock on the main thread, where the engine must be called.
 */
internal class PlaybackCore(
    val graph: AppGraph,
    private val engine: AudioEngine,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow<NowPlaying?>(null)
    val state: StateFlow<NowPlaying?> = _state.asStateFlow()

    private val mutex = Mutex()
    /** The episode being played; read inside [locked]. */
    var session: ListeningSession? = null
        private set
    private val ticker = Ticker(scope, TICK_MS) { locked { tick() } }
    private val _castEnded = MutableSharedFlow<Long>(extraBufferCapacity = 1)

    /** Casting ended with an episode loaded: it's paused here, at this position (ms). */
    val castEnded: SharedFlow<Long> = _castEnded.asSharedFlow()
    private val _movedOn = MutableSharedFlow<MovedOn>(extraBufferCapacity = 1)
    val movedOn: SharedFlow<MovedOn> = _movedOn.asSharedFlow()

    init {
        engine.setListener { event -> scope.launch { locked { onEvent(event) } } }
        scope.launch {
            var before: CastTarget? = null
            engine.castTarget.collect { now ->
                val ended = before?.connecting == false && now == null
                before = now
                if (ended) locked { if (session != null) _castEnded.tryEmit(engine.positionMs) }
            }
        }
    }

    suspend fun locked(block: suspend PlaybackCore.() -> Unit) = mutex.withLock { block() }

    /** Sets the speed, and remembers it on this device for every episode after (spec › Playback speed). */
    suspend fun setSpeed(value: Float) {
        engine.setSpeed(value)
        _state.update { it?.copy(speed = value) }
        graph.onDb { graph.preferences.setSpeed(value) }
    }

    suspend fun start(key: EpisodeKey, requested: PlayContext?) {
        if (session?.key == key) {
            engine.play()
            return
        }
        saveAsStop()
        val library = graph.library.first()
        val speed = graph.preferences.values.first().speed
        val plan = PlaybackPlan.of(graph, library, key, requested, speed)
        if (plan == null) {
            stopWithoutSaving()
            return
        }
        session = ListeningSession(graph, key, plan.context, plan.categoryId).also {
            it.durationMs = plan.durationMs
            it.resumed = plan.resumed
        }
        engine.load(plan.request, playWhenReady = true)
        _state.value = NowPlaying(
            id = key.toId(),
            title = plan.request.title,
            showTitle = plan.request.showTitle,
            artworkUrl = plan.request.artworkUrl,
            isPlaying = false,
            buffering = true,
            positionMs = plan.request.startMs,
            durationMs = plan.durationMs,
            speed = speed,
            canWatch = plan.request.videoUri != null && engine.playsVideo,
        )
    }

    fun setWatching(video: Boolean) {
        val now = _state.value ?: return
        if (!now.canWatch || now.watching == video) return
        engine.watch(video)
        _state.value = now.copy(watching = video)
    }

    /**
     * Saves where the loaded episode got to as a stop, if it's playing: it stays In Progress there,
     * or counts as finished in its last stretch. Paused, its place was saved when it paused.
     */
    suspend fun saveAsStop() {
        if (_state.value?.isPlaying == true) session?.save(engine.positionMs, stopped = true)
    }

    fun stopWithoutSaving() {
        stopTicker()
        session = null
        engine.clear()
        _state.value = null
    }

    private suspend fun onEvent(event: EngineEvent) {
        val current = session ?: return
        when (event) {
            is EngineEvent.Prepared -> event.durationMs?.takeIf { it > 0 }?.let { duration ->
                current.durationMs = duration
                graph.onDb { graph.listening.reportPlayerDuration(current.key, duration) }
                _state.update { it?.copy(durationMs = duration) }
                current.adRewind(duration)?.let(engine::seekTo)
            }
            is EngineEvent.PlayingChanged -> onPlayingChanged(current, event.playing)
            is EngineEvent.BufferingChanged -> _state.update { it?.copy(buffering = event.buffering) }
            is EngineEvent.Seeked -> {
                current.seeked(event.fromMs, event.toMs, playing = _state.value?.isPlaying == true)
                _state.update { it?.copy(positionMs = event.toMs) }
            }
            // Only reaching the end is autoplay, so only it heeds the setting: marking played and
            // the car's Next are asked for, and move on regardless.
            EngineEvent.Ended -> moveOn(autoplay = graph.preferences.values.first().autoplay) { ended ->
                ended.finish(ended.durationMs ?: engine.positionMs)
                graph.downloads.onPlayedThrough()
            }
            is EngineEvent.Failed -> {
                stopTicker()
                _state.update { it?.copy(isPlaying = false, buffering = false, error = event.reason) }
            }
        }
    }

    private suspend fun onPlayingChanged(current: ListeningSession, playing: Boolean) {
        // Engines may repeat a state (Media3 after a load); only real changes start or end a stretch.
        if (_state.value?.isPlaying == playing && (playing || current.hasStarted)) return
        current.hasStarted = true
        _state.update { it?.copy(isPlaying = playing, buffering = false, error = null) }
        if (playing) {
            current.startStretch(engine.positionMs)
            ticker.start()
        } else {
            stopTicker()
            current.save(engine.positionMs, stopped = true)
        }
    }

    /**
     * Puts the loaded episode down and plays what follows it in its context, as autoplay picks it
     * ([Autoplay.next], from a rotation read after [finish] has been written). [finish] is how it
     * ended (reached the end, or marked played): it's no longer the session first, so nothing can
     * save a position over it, and if nothing follows, playback stops. With no [finish] (the
     * car's Next) it's paused where it is and stays In Progress, and with nothing next it plays on.
     */
    suspend fun moveOn(
        autoplay: Boolean = true,
        finish: (suspend (ListeningSession) -> Unit)? = null,
    ) {
        val current = session ?: return
        if (finish != null) {
            stopTicker()
            session = null
            finish(current)
        }
        val playable = graph.downloads.view.value::playable
        val next = Autoplay.next(graph.freshRotation(), current.context, current.key, autoplay, playable)
        when {
            next != null -> {
                start(next.key, current.context)
                _movedOn.tryEmit(MovedOn(current.key.toId(), next.key.toId()))
            }
            finish != null -> stopWithoutSaving()
        }
    }

    private suspend fun tick() {
        val position = engine.positionMs
        _state.update { it?.copy(positionMs = position) }
        val current = session ?: return
        if (current.isSaveDue()) current.save(position, stopped = false, continueFromMs = position)
    }

    private fun stopTicker() {
        ticker.stop()
        _state.update { it?.copy(positionMs = engine.positionMs) }
    }
}

/** Runs [onTick] every [periodMs] between [start] and [stop]. */
private class Ticker(
    private val scope: CoroutineScope,
    private val periodMs: Long,
    private val onTick: suspend () -> Unit,
) {
    private var job: Job? = null

    fun start() {
        stop()
        job = scope.launch {
            while (isActive) {
                delay(periodMs)
                onTick()
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }
}
