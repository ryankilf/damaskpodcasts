package uk.co.kilfeder.damask.podcasts.presentation.playback

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** One episode for the platform engine to play. */
data class MediaRequest(
    /** Stable per episode ("showId/guid"); the engine echoes it in the media session. */
    val mediaId: String,
    /** A local file path (downloaded) or the feed's enclosure URL. */
    val uri: String,
    val startMs: Long,
    val title: String,
    val showTitle: String,
    val artworkUrl: String?,
    val speed: Float,
    /** Its video version, streamed only when watching ([AudioEngine.watch]); null = audio only. */
    val videoUri: String? = null,
)

/** A device the audio is going to instead of this one: a Chromecast, a speaker or a group. */
data class CastTarget(
    /** Its name, as its owner set it ("Living room"). */
    val device: String,
    /** Still connecting: the audio hasn't moved yet. */
    val connecting: Boolean,
)

/** Where casting isn't supported: never anywhere but here. */
private val NotCasting: StateFlow<CastTarget?> = MutableStateFlow(null)

/** What the engine reports, whoever caused it (the app, a notification, headphones, the car). */
sealed interface EngineEvent {
    /** The media is ready; [durationMs] is null when the stream doesn't say. */
    data class Prepared(val durationMs: Long?) : EngineEvent

    data class PlayingChanged(val playing: Boolean) : EngineEvent

    data class BufferingChanged(val buffering: Boolean) : EngineEvent

    /** The position jumped from [fromMs] to [toMs] (a seek, from anywhere). */
    data class Seeked(val fromMs: Long, val toMs: Long) : EngineEvent

    /** Played to the true end of the stream. */
    data object Ended : EngineEvent

    /** Couldn't play, and roughly why: the engine classifies, the UI words it (one copy for every platform). */
    data class Failed(val reason: PlaybackFailure) : EngineEvent
}

/** Why an episode couldn't play, as far as the listener needs to know. */
enum class PlaybackFailure {
    /** The network: offline, timed out, or the connection failed. */
    NETWORK,

    /** The host answered but sent no audio: moved, taken down, or an error status. */
    MISSING,

    /** Only offered over plain HTTP, which the platform blocks. */
    INSECURE,

    /** Anything else (a file it can't decode, say). */
    OTHER,
}

/**
 * The platform's audio player: Media3 on Android, FFmpeg on desktop (to come), AVPlayer on iOS
 * (to come). It only plays; every rule (positions, finishing, autoplay, stats) lives in
 * [PlaybackController]. Called on the main thread only.
 */
interface AudioEngine {
    /** false where there's no engine yet: the UI shows playback controls disabled. */
    val available: Boolean

    val positionMs: Long

    /** null until known. */
    val durationMs: Long?

    /**
     * Where the audio is going when it isn't this device; null = here. When casting ends, the
     * engine carries on here paused, never out loud (the listener may be in another room).
     */
    val castTarget: StateFlow<CastTarget?> get() = NotCasting

    /** It can show video (Android). Where it can't, episodes with video play as audio only. */
    val playsVideo: Boolean get() = false

    fun setListener(listener: (EngineEvent) -> Unit)

    /** Loads [request]. Must then report [EngineEvent.PlayingChanged], even if nothing changed. */
    fun load(request: MediaRequest, playWhenReady: Boolean)

    fun play()

    fun pause()

    fun seekTo(positionMs: Long)

    fun setSpeed(speed: Float)

    /**
     * Switches the loaded episode to its video stream ([MediaRequest.videoUri]) or back to its
     * audio, at the same position, playing or paused as it was. Video is streamed, never cached.
     */
    fun watch(video: Boolean) = Unit

    /** Stops and forgets the current media. */
    fun clear()
}

/** No playback on this platform yet. */
object NoAudioEngine : AudioEngine {
    override val available = false
    override val positionMs = 0L
    override val durationMs: Long? = null

    override fun setListener(listener: (EngineEvent) -> Unit) = Unit

    override fun load(request: MediaRequest, playWhenReady: Boolean) = Unit

    override fun play() = Unit

    override fun pause() = Unit

    override fun seekTo(positionMs: Long) = Unit

    override fun setSpeed(speed: Float) = Unit

    override fun clear() = Unit
}
