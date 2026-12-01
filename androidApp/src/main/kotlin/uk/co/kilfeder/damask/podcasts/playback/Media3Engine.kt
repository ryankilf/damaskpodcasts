package uk.co.kilfeder.damask.podcasts.playback

import uk.co.kilfeder.damask.podcasts.car.ArtworkProvider
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import uk.co.kilfeder.damask.podcasts.R
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import androidx.core.net.toUri
import uk.co.kilfeder.damask.podcasts.presentation.playback.AudioEngine
import uk.co.kilfeder.damask.podcasts.presentation.playback.CastTarget
import uk.co.kilfeder.damask.podcasts.presentation.playback.EngineEvent
import uk.co.kilfeder.damask.podcasts.presentation.playback.MediaRequest

/**
 * The shared [AudioEngine] on Android: a MediaController connected to [PlaybackService]. Commands
 * issued before the connection is ready are queued. Events come from the session, so a pause
 * from the notification or headphones reaches the shared controller just like one from the app.
 *
 * "Playing" means playWhenReady (the listener's intent), not "producing sound": buffering
 * mid-episode isn't a stop, so it doesn't trigger saves or the finish rule. Every load reports
 * the play state, because the engine contract says so and Media3 only reports changes.
 */
/** The playing episode's cover, in pixels: big enough for a car's or lock screen's player. */
private const val NOW_PLAYING_ART = 512

/**
 * The cover of the show a media ID ("showId/guid") belongs to, through the app's provider: a car
 * can't fetch it from the web, and the lock screen and notification read it the same way.
 */
internal fun nowPlayingArtwork(context: Context, mediaId: String): Uri =
    ArtworkProvider.uriOf(context, "show/${mediaId.substringBefore('/')}", NOW_PLAYING_ART)

class Media3Engine(private val context: Context) : AudioEngine {
    override val available = true

    private var controller: MediaController? = null
    private val _player = MutableStateFlow<Player?>(null)

    /** The session's player, once connected: what the video picture draws from. */
    val player: StateFlow<Player?> = _player.asStateFlow()

    /** The loaded episode, so [watch] can switch it between its audio and its video. */
    private var current: MediaRequest? = null
    private val pending = mutableListOf<(MediaController) -> Unit>()
    private var emit: (EngineEvent) -> Unit = {}
    private var prepared = false
    private val castSessions = CastSessions(context)

    override val castTarget: StateFlow<CastTarget?> get() = castSessions.target

    override val playsVideo = true

    override val positionMs: Long get() = controller?.currentPosition ?: 0

    override val durationMs: Long?
        get() = controller?.duration?.takeIf { it != C.TIME_UNSET && it > 0 }

    init {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener(
            {
                val connected = future.get()
                connected.addListener(Events())
                controller = connected
                _player.value = connected
                pending.forEach { it(connected) }
                pending.clear()
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    override fun setListener(listener: (EngineEvent) -> Unit) {
        emit = listener
    }

    override fun load(request: MediaRequest, playWhenReady: Boolean) {
        prepared = false
        current = request
        val item = itemOf(request, video = false)
        withController {
            it.setMediaItem(item, request.startMs)
            it.setPlaybackSpeed(request.speed)
            it.prepare()
            it.playWhenReady = playWhenReady
            // Starting another episode while one plays leaves playWhenReady unchanged, so Media3
            // sends no event; report it so the shared controller knows this episode is playing.
            emit(EngineEvent.PlayingChanged(playWhenReady))
        }
    }

    override fun watch(video: Boolean) = withController {
        val request = current ?: return@withController
        if (video && request.videoUri == null) return@withController
        // Same episode, same place, playing or paused as it was; only the stream changes.
        val position = it.currentPosition
        val playing = it.playWhenReady
        it.setMediaItem(itemOf(request, video), position)
        it.prepare()
        it.playWhenReady = playing
    }

    /** The episode as a media item: its audio, or ([video]) its video stream, never cached. */
    private fun itemOf(request: MediaRequest, video: Boolean): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(request.title)
            .setArtist(request.showTitle)
            .setArtworkUri(nowPlayingArtwork(context, request.mediaId))
            // A Chromecast fetches the cover itself, from the web (CastMediaItems).
            .setExtras(Bundle().apply { putString(WEB_ARTWORK_KEY, request.artworkUrl) })
            .build()
        val videoUri = request.videoUri?.takeIf { video }
        return MediaItem.Builder()
            .setMediaId(request.mediaId)
            .setUri(videoUri?.toUri() ?: AudioCache.uriOf(request.uri))
            .setMimeType(videoUri?.let(::videoMimeType))
            .setMediaMetadata(metadata)
            .build()
    }

    override fun play() = withController { it.play() }

    override fun pause() = withController { it.pause() }

    override fun seekTo(positionMs: Long) = withController { it.seekTo(positionMs) }

    override fun setSpeed(speed: Float) = withController { it.setPlaybackSpeed(speed) }

    override fun clear() = withController {
        current = null
        it.stop()
        it.clearMediaItems()
    }

    private fun withController(block: (MediaController) -> Unit) {
        controller?.let(block) ?: pending.add(block)
    }

    private inner class Events : Player.Listener {
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) =
            emit(EngineEvent.PlayingChanged(playWhenReady))

        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> emit(EngineEvent.BufferingChanged(true))
                Player.STATE_READY -> {
                    emit(EngineEvent.BufferingChanged(false))
                    if (!prepared) {
                        prepared = true
                        emit(EngineEvent.Prepared(durationMs))
                    }
                }
                Player.STATE_ENDED -> emit(EngineEvent.Ended)
                else -> Unit
            }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            if (reason == Player.DISCONTINUITY_REASON_SEEK && prepared) {
                emit(EngineEvent.Seeked(oldPosition.positionMs, newPosition.positionMs))
            }
        }

        override fun onPlayerError(error: PlaybackException) = emit(EngineEvent.Failed(message(error)))
    }

    private fun message(error: PlaybackException): String = context.getString(
        when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            -> R.string.playback_error_network
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
            -> R.string.playback_error_missing
            PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED -> R.string.playback_error_insecure
            else -> R.string.playback_error_other
        },
    )
}
