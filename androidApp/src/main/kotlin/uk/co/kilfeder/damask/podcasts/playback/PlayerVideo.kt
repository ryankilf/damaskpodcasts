package uk.co.kilfeder.damask.podcasts.playback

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

/**
 * The playing episode's video, from the playback session's player, fitted to the space. When the
 * picture leaves the screen for good ([onLeave]), the episode goes back to audio, so video never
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
        onDispose { if (activity?.isChangingConfigurations != true) leave() }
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
