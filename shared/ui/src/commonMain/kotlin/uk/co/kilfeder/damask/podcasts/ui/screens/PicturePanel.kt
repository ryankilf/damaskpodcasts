package uk.co.kilfeder.damask.podcasts.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import uk.co.kilfeder.damask.podcasts.ui.components.PositionBar
import uk.co.kilfeder.damask.podcasts.ui.theme.OverVideo
import uk.co.kilfeder.damask.podcasts.ui.theme.VIDEO_FADE_ALPHA
import androidx.compose.ui.graphics.Brush
import uk.co.kilfeder.damask.podcasts.ui.theme.VIDEO_DIM_ALPHA
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import uk.co.kilfeder.damask.podcasts.presentation.episodes.EpisodeUiState
import uk.co.kilfeder.damask.podcasts.ui.components.EpisodeVideo
import uk.co.kilfeder.damask.podcasts.ui.components.ImmersiveWindow
import uk.co.kilfeder.damask.podcasts.ui.resources.Res
import uk.co.kilfeder.damask.podcasts.ui.resources.video_full_screen
import uk.co.kilfeder.damask.podcasts.ui.resources.video_full_screen_exit
import uk.co.kilfeder.damask.podcasts.ui.resources.video_show_controls
import uk.co.kilfeder.damask.podcasts.ui.theme.Motion
import uk.co.kilfeder.damask.podcasts.ui.theme.Spacing

/**
 * Now Playing's picture: the [cover], turning over like a card to the video while watching (with
 * no cover, just the video: a phone on its side). The watch toggle sits on the top corner. While
 * the video shows, its controls (the toggle, full screen) hide until the video is tapped, then
 * fade after a few seconds. Full screen takes the video over the whole window.
 */
@Composable
internal fun PicturePanel(
    state: EpisodeUiState,
    controls: PlayerActions,
    modifier: Modifier = Modifier,
    cover: (@Composable () -> Unit)? = null,
) {
    // Saved under one name, not by place: a rotation swaps portrait's panel for landscape's, and
    // full screen must carry over between them.
    var fullScreen by rememberSaveable(key = FULL_SCREEN_KEY) { mutableStateOf(false) }
    val reveal = rememberReveal(state.watching)
    // Beside a cover, the video sits a little lower with rounded corners, like the cover's card.
    val inset = if (cover == null) Modifier else Modifier.padding(top = Spacing.Space2)
    Box(modifier) {
        val video = @Composable {
            val shape = if (cover == null) Modifier else Modifier.clip(MaterialTheme.shapes.medium)
            VideoFrame(showing = !fullScreen, reveal = reveal, dimmed = reveal.shown, modifier = inset.then(shape))
        }
        if (cover == null) {
            video()
        } else {
            PictureFlip(showBack = state.watching, front = cover, back = video)
        }
        Box(Modifier.matchParentSize().then(inset)) {
            VideoControls(
                state = state,
                controls = controls,
                shown = !state.watching || reveal.shown,
                screenButton = ScreenButton.ENTER,
                onScreenButton = { fullScreen = true },
            )
        }
    }
    if (fullScreen && state.watching) FullScreenVideo(state, controls, onExit = { fullScreen = false })
}

/** Where full screen is remembered, shared by every layout's picture panel. */
private const val FULL_SCREEN_KEY = "now-playing-video-full-screen"

/** The video over the whole window, edge to edge, its controls hidden until it's tapped. */
@Composable
private fun FullScreenVideo(state: EpisodeUiState, controls: PlayerActions, onExit: () -> Unit) {
    Dialog(onDismissRequest = onExit, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        ImmersiveWindow()
        val reveal = rememberReveal(watching = true)
        // Controls over video look like a video player's whatever the app's colours; they stay while paused.
        OverVideo {
            val shown = reveal.shown || !state.isPlaying
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim)) {
                VideoFrame(showing = true, reveal = reveal, dimmed = shown)
                FullScreenTransport(state, controls, shown, Modifier.align(Alignment.BottomCenter))
                VideoControls(
                    state = state,
                    controls = controls,
                    shown = shown,
                    screenButton = ScreenButton.EXIT,
                    onScreenButton = onExit,
                )
            }
        }
    }
}

/** Full screen's player controls along the bottom, over a fade (and the dimmed picture). */
@Composable
private fun FullScreenTransport(
    state: EpisodeUiState,
    controls: PlayerActions,
    shown: Boolean,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(visible = shown, enter = fadeIn(), exit = fadeOut(), modifier = modifier) {
        val scrim = MaterialTheme.colorScheme.scrim
        val fade = Brush.verticalGradient(listOf(scrim.copy(alpha = 0f), scrim.copy(alpha = VIDEO_FADE_ALPHA)))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(fade)
                .padding(horizontal = Spacing.Space6, vertical = Spacing.Space4),
        ) {
            state.position?.let {
                PositionBar(position = it, showThumb = true, onSeek = controls.onSeek.takeIf { state.isCurrent })
            }
            TransportRow(state, controls, Modifier.padding(top = Spacing.Space2), compact = true)
        }
    }
}

/** The video (or, while it's full screen elsewhere, a black frame); a tap shows or hides its controls. */
@Composable
private fun VideoFrame(showing: Boolean, reveal: Reveal, dimmed: Boolean, modifier: Modifier = Modifier) {
    val label = stringResource(Res.string.video_show_controls)
    val frame = modifier
        .fillMaxSize()
        .clickable(
            interactionSource = null,
            indication = null,
            onClickLabel = label,
            role = Role.Button,
            onClick = reveal::tap,
        )
    Box(frame) {
        if (showing) {
            EpisodeVideo(Modifier.fillMaxSize())
        } else {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim))
        }
        // While the controls show, the picture dims, so they read on any video, light or dark.
        val dim = MaterialTheme.colorScheme.scrim.copy(alpha = VIDEO_DIM_ALPHA)
        AnimatedVisibility(dimmed, Modifier.matchParentSize(), enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize().background(dim))
        }
    }
}

/** Full screen's button: going in, or coming out. */
private enum class ScreenButton(val icon: ImageVector) {
    ENTER(Icons.Rounded.Fullscreen),
    EXIT(Icons.Rounded.FullscreenExit),
}

/** The watch toggle on the top corner, and full screen on the bottom one while watching. */
@Composable
private fun BoxScope.VideoControls(
    state: EpisodeUiState,
    controls: PlayerActions,
    shown: Boolean,
    screenButton: ScreenButton,
    onScreenButton: () -> Unit,
) {
    // Over the video they look like a video player's; over the cover, like the app's.
    OverVideo(enabled = state.watching) {
        WatchToggle(
            visible = state.canWatch && shown,
            watching = state.watching,
            onWatchChange = controls.onWatchChange,
            modifier = Modifier.align(Alignment.TopEnd).padding(Spacing.Space2),
        )
        // Going in sits on the bottom corner; coming out, the top one (full screen's controls are below).
        val corner = if (screenButton == ScreenButton.ENTER) Alignment.BottomEnd else Alignment.TopStart
        AnimatedVisibility(
            visible = state.watching && shown,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(corner).padding(Spacing.Space2),
        ) {
            val label = when (screenButton) {
                ScreenButton.ENTER -> Res.string.video_full_screen
                ScreenButton.EXIT -> Res.string.video_full_screen_exit
            }
            FilledTonalIconButton(onClick = onScreenButton) {
                Icon(screenButton.icon, contentDescription = stringResource(label))
            }
        }
    }
}

/** Whether the video's controls are showing: a tap shows them (or hides them), and they fade by themselves. */
@Stable
private class Reveal {
    var shown by mutableStateOf(false)
    var taps by mutableIntStateOf(0)

    fun tap() {
        shown = !shown
        taps++
    }

    fun show() {
        shown = true
        taps++
    }
}

/** Shows the controls when watching starts, so it's clear how to get back, then lets them fade. */
@Composable
private fun rememberReveal(watching: Boolean): Reveal {
    val reveal = remember { Reveal() }
    LaunchedEffect(watching) { if (watching) reveal.show() }
    LaunchedEffect(reveal.taps) {
        if (reveal.shown) {
            delay(Motion.VIDEO_CONTROLS_SHOWN_MS)
            reveal.shown = false
        }
    }
    return reveal
}

/**
 * The cover turning over, like a card, to show the video on its back ([showBack]), and back again.
 * Past halfway the other side shows, itself turned so it doesn't read mirrored.
 */
@Composable
private fun PictureFlip(
    showBack: Boolean,
    front: @Composable () -> Unit,
    back: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val turn by animateFloatAsState(
        targetValue = if (showBack) Motion.PICTURE_FLIP_DEGREES else 0f,
        animationSpec = tween(Motion.PICTURE_FLIP_MS, easing = FastOutSlowInEasing),
    )
    Box(
        modifier
            .fillMaxSize()
            .graphicsLayer {
                rotationY = turn
                cameraDistance = Motion.PICTURE_FLIP_CAMERA_DISTANCE * density
            },
    ) {
        if (turn > Motion.PICTURE_FLIP_HALFWAY) {
            Box(Modifier.fillMaxSize().graphicsLayer { rotationY = Motion.PICTURE_FLIP_DEGREES }) { back() }
        } else {
            front()
        }
    }
}
