package uk.co.kilfeder.damask.podcasts.playback

import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.activity.compose.LocalActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import androidx.media3.ui.compose.modifiers.resizeWithContentScale
import androidx.media3.ui.compose.state.rememberPresentationState

/** How long a picture leaving waits for another to take over (full screen and back) before audio. */
private const val HANDOVER_MS = 300L

/** How many pictures of the video are on screen (main thread only). */
private object OnScreen {
    var count = 0
    val handler = Handler(Looper.getMainLooper())
}

/**
 * The playing episode's video, from the playback session's player, fitted to the space. When the
 * picture leaves the screen for good ([onLeave]: none left on screen), the episode goes back to audio, so video never
 * streams unseen; a rotation, which rebuilds the screen, doesn't count. A TextureView, not a
 * SurfaceView, so the picture can turn over like a card when switching (Now Playing's flip).
 */
@OptIn(UnstableApi::class)
@Composable
internal fun PlayerVideo(engine: Media3Engine, onLeave: () -> Unit, modifier: Modifier = Modifier) {
    val player by engine.player.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    val leave by rememberUpdatedState(onLeave)
    DisposableEffect(Unit) {
        OnScreen.count++
        onDispose {
            OnScreen.count--
            // Going full screen (or back) swaps one picture for another: only leave once none is left.
            if (activity?.isChangingConfigurations != true) {
                OnScreen.handler.postDelayed({ if (OnScreen.count == 0) leave() }, HANDOVER_MS)
            }
        }
    }
    val current = player ?: return
    val presentation = rememberPresentationState(current)
    Box(modifier, contentAlignment = Alignment.Center) {
        PlayerSurface(
            player = current,
            surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
            modifier = Modifier.resizeWithContentScale(ContentScale.Fit, presentation.videoSizeDp),
        )
    }
}
