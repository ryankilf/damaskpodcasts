package uk.co.kilfeder.damask.podcasts.playback

import uk.co.kilfeder.damask.podcasts.presentation.playback.MediaKey
import uk.co.kilfeder.damask.podcasts.presentation.playback.onMediaKey
import kotlinx.coroutines.FlowPreview
import android.content.pm.PackageManager
import uk.co.kilfeder.damask.podcasts.presentation.playback.PlaybackController
import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.cast.CastPlayer
import androidx.media3.cast.RemoteCastPlayer
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import uk.co.kilfeder.damask.podcasts.DamaskApplication
import uk.co.kilfeder.damask.podcasts.car.CarCommands
import uk.co.kilfeder.damask.podcasts.car.CarSessionCallback
import uk.co.kilfeder.damask.podcasts.MainActivity


/** How long the library must be quiet before the car's lists refresh. */
private const val LIST_REFRESH_MS = 1_000L

/**
 * Background playback: ExoPlayer in a media library session, so playback carries on with the app
 * closed and the notification, lock screen, headphones, Bluetooth and Android Auto can control
 * it. The controls show back 10 s / play-pause / forward 30 s, then Speed and Mark played (the
 * car shows those too). Speech audio attributes; pauses on another app's audio or when
 * headphones are unplugged. Speed changes keep the pitch. The app's [Media3Engine] drives it
 * through a MediaController; the car browses and plays through [CarSessionCallback].
 */
@OptIn(UnstableApi::class, FlowPreview::class)
class PlaybackService : MediaLibraryService() {
    private var session: MediaLibrarySession? = null
    private val scope = MainScope()

    override fun onCreate() {
        super.onCreate()
        val attributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
            .build()
        val local = ExoPlayer.Builder(this)
            .setMediaSourceFactory(VideoStreams(this, (application as DamaskApplication).graph.audioStreams))
            .setAudioAttributes(attributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setSeekBackIncrementMs(PlaybackController.SKIP_BACK_MS)
            .setSeekForwardIncrementMs(PlaybackController.SKIP_FORWARD_MS)
            .build()
        // Plays here, or on a Chromecast while one is connected; Media3 moves the episode between them.
        val remote = RemoteCastPlayer.Builder(this)
            .setMediaItemConverter(CastMediaItems(this))
            .setSeekBackIncrementMs(PlaybackController.SKIP_BACK_MS)
            .setSeekForwardIncrementMs(PlaybackController.SKIP_FORWARD_MS)
            .build()
        val player = CastPlayer.Builder(this)
            .setLocalPlayer(local)
            .setRemotePlayer(remote)
            .setTransferCallback(PausesWhenCastingEnds(local))
            .build()
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val graph = (application as DamaskApplication).graph
        val callback = CarSessionCallback(this, graph.carLibrary, graph.carControls, graph.playback, scope)
        val car = packageManager.hasSystemFeature(PackageManager.FEATURE_AUTOMOTIVE)
        val keys = MediaKeys(player) { graph.playback.onMediaKey(it, carSystem = car) }
        val built = MediaLibrarySession.Builder(this, keys, callback)
            .setSessionActivity(openApp)
            .setMediaButtonPreferences(CarCommands.buttons(this, speed = 1f))
            .build()
        session = built
        // The car's lists follow the library (batched: positions save every 30 s while playing).
        graph.carLibrary.changes.debounce(LIST_REFRESH_MS).onEach { callback.refreshShownLists(built) }.launchIn(scope)
        // The Speed button shows the current speed, however it was changed (phone or car).
        graph.playback.state.map { it?.speed ?: 1f }.distinctUntilChanged()
            .onEach { built.setMediaButtonPreferences(CarCommands.buttons(this, it)) }
            .launchIn(scope)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = session

    /** Swiping the app away stops the service unless something is playing. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }
}

/**
 * When casting ends (the speaker dropped off, or it was stopped), the episode comes back here
 * paused at its place: never suddenly out loud on the phone, which may be in another room.
 */
@OptIn(UnstableApi::class)
private class PausesWhenCastingEnds(private val local: Player) : CastPlayer.TransferCallback {
    override fun transferState(sourcePlayer: Player, targetPlayer: Player) {
        CastPlayer.TransferCallback.DEFAULT.transferState(sourcePlayer, targetPlayer)
        if (targetPlayer === local) targetPlayer.playWhenReady = false
    }
}

/**
 * Headphones and Bluetooth send "next" and "previous", which mean nothing for one episode: they
 * skip forward 30 s and back 10 s instead, like the buttons. In a car, "next" is the next episode
 * ([nextEpisode], set on Android Automotive, where the steering wheel's keys arrive as ordinary
 * media buttons; Android Auto's own controller is caught by CarSessionCallback).
 */
@OptIn(UnstableApi::class)
/** Next and Previous from the system's controls go to the app's one rule ([onMediaKey]). */
private class MediaKeys(player: Player, private val onKey: (MediaKey) -> Unit) : ForwardingPlayer(player) {
    override fun seekToNext() = onKey(MediaKey.NEXT)

    override fun seekToNextMediaItem() = onKey(MediaKey.NEXT)

    override fun seekToPrevious() = onKey(MediaKey.PREVIOUS)

    override fun seekToPreviousMediaItem() = onKey(MediaKey.PREVIOUS)

    override fun getAvailableCommands(): Player.Commands = super.getAvailableCommands().buildUpon()
        .addAll(Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_PREVIOUS)
        .build()

    override fun isCommandAvailable(command: Int): Boolean =
        command == Player.COMMAND_SEEK_TO_NEXT || command == Player.COMMAND_SEEK_TO_PREVIOUS ||
            super.isCommandAvailable(command)
}
