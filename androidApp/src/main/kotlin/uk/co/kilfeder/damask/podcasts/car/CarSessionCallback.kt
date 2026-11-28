package uk.co.kilfeder.damask.podcasts.car

import android.content.Context
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaConstants
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import uk.co.kilfeder.damask.podcasts.presentation.car.CarControls
import uk.co.kilfeder.damask.podcasts.presentation.car.CarLibrary
import uk.co.kilfeder.damask.podcasts.presentation.playback.PlaybackController

/** The artwork size sent when the car doesn't ask (design: the 256 px copy, or more if asked). */
private const val DEFAULT_ART_SIZE = 256

/** Never more than this, whatever the car asks (design: the 1024 px copy at most). */
private const val MAX_ART_SIZE = 1024

/**
 * Damask's media session as the car sees it (design: Damask for Android Auto): [CarLibrary]'s
 * four tabs and their lists; a row the car plays goes through the app's own playback rules
 * (resume point, saving, autoplay), not straight to the player; the car's Next moves to the
 * next episode; Speed and Mark played are custom commands.
 */
@OptIn(UnstableApi::class)
internal class CarSessionCallback(
    private val context: Context,
    private val car: CarLibrary,
    private val controls: CarControls,
    private val playback: PlaybackController,
    private val scope: CoroutineScope,
) : MediaLibrarySession.Callback {
    private var artSize = DEFAULT_ART_SIZE

    /** Every list the car has asked for, so a change to the library can refresh them all. */
    private val shown = mutableSetOf<String>()

    /** The library changed: the car fetches every list it has shown again (Mark played, a new episode). */
    fun refreshShownLists(session: MediaLibrarySession) {
        shown.forEach { session.notifyChildrenChanged(it, Int.MAX_VALUE, null) }
    }

    override fun onConnect(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
    ): MediaSession.ConnectionResult {
        val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS.buildUpon()
            .add(CarCommands.markPlayed)
            .add(CarCommands.speed)
            .build()
        return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
            .setAvailableSessionCommands(commands)
            .build()
    }

    override fun onGetLibraryRoot(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        params: LibraryParams?,
    ): ListenableFuture<LibraryResult<MediaItem>> {
        // The car may ask for an artwork size; serve that, within reason.
        params?.extras?.getInt(MediaConstants.EXTRAS_KEY_MEDIA_ART_SIZE_PIXELS, 0)?.takeIf { it > 0 }
            ?.let { artSize = it.coerceAtMost(MAX_ART_SIZE) }
        val rootParams = LibraryParams.Builder().setExtras(carRootExtras()).build()
        return Futures.immediateFuture(LibraryResult.ofItem(carRoot(), rootParams))
    }

    override fun onGetChildren(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        parentId: String,
        page: Int,
        pageSize: Int,
        params: LibraryParams?,
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = future {
        shown += parentId
        val items = car.children(parentId).map { it.toMediaItem(context, artSize) }
        LibraryResult.ofItemList(items, params)
    }

    override fun onGetItem(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        mediaId: String,
    ): ListenableFuture<LibraryResult<MediaItem>> = future {
        car.item(mediaId)?.let { LibraryResult.ofItem(it.toMediaItem(context, artSize), null) }
            ?: LibraryResult.ofError(SessionError.ERROR_BAD_VALUE)
    }

    /**
     * The app's own controller sends playable items (with an address): those load as usual. A
     * car sends only a media ID: that's played through the app's rules instead, which loads it
     * through the app's controller, and the car's request is declined (Media3 ignores it).
     */
    override fun onSetMediaItems(
        mediaSession: MediaSession,
        controller: MediaSession.ControllerInfo,
        mediaItems: MutableList<MediaItem>,
        startIndex: Int,
        startPositionMs: Long,
    ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
        if (mediaItems.all { it.localConfiguration != null }) {
            val items = MediaSession.MediaItemsWithStartPosition(mediaItems, startIndex, startPositionMs)
            return Futures.immediateFuture(items)
        }
        mediaItems.firstOrNull()?.mediaId?.let(controls::play)
        return Futures.immediateFailedFuture(UnsupportedOperationException("Played through the app's rules"))
    }

    override fun onAddMediaItems(
        mediaSession: MediaSession,
        controller: MediaSession.ControllerInfo,
        mediaItems: MutableList<MediaItem>,
    ): ListenableFuture<MutableList<MediaItem>> =
        if (mediaItems.all { it.localConfiguration != null }) {
            Futures.immediateFuture(mediaItems)
        } else {
            Futures.immediateFailedFuture(UnsupportedOperationException("The car can't queue"))
        }

    /** In the car, Next is the next episode; headphones and Bluetooth keep "forward 30 s". */
    override fun onPlayerCommandRequest(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
        playerCommand: Int,
    ): Int {
        val next = playerCommand == Player.COMMAND_SEEK_TO_NEXT ||
            playerCommand == Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM
        if (next && session.isCar(controller)) {
            playback.skipToNext()
            return SessionError.ERROR_NOT_SUPPORTED
        }
        return SessionResult.RESULT_SUCCESS
    }

    override fun onCustomCommand(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
        customCommand: SessionCommand,
        args: Bundle,
    ): ListenableFuture<SessionResult> {
        when (customCommand.customAction) {
            CarCommands.SPEED -> session.setMediaButtonPreferences(CarCommands.buttons(context, controls.cycleSpeed()))
            CarCommands.MARK_PLAYED -> scope.launch { controls.markPlayed() }
            else -> return Futures.immediateFuture(SessionResult(SessionError.ERROR_NOT_SUPPORTED))
        }
        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
    }

    private fun MediaSession.isCar(controller: MediaSession.ControllerInfo) =
        isAutoCompanionController(controller) || isAutomotiveController(controller)

    /** Runs [block] on the session's scope and hands its result to Media3. */
    private fun <T> future(block: suspend () -> T): ListenableFuture<T> {
        val result = SettableFuture.create<T>()
        scope.launch {
            try {
                result.set(block())
            } catch (e: CancellationException) {
                result.cancel(false)
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                result.setException(e)
            }
        }
        return result
    }
}
