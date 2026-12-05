package uk.co.kilfeder.damask.podcasts.ui.screens

import uk.co.kilfeder.damask.podcasts.ui.resources.mark_played_and_next
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.draw.clip
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material3.Text
import androidx.compose.material3.FilterChip
import uk.co.kilfeder.damask.podcasts.presentation.downloads.EpisodeDownloadActions
import uk.co.kilfeder.damask.podcasts.presentation.playback.PlaySource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Videocam
import uk.co.kilfeder.damask.podcasts.ui.components.LocalVideoSurface
import uk.co.kilfeder.damask.podcasts.ui.resources.listen_audio_label
import uk.co.kilfeder.damask.podcasts.ui.resources.watch_video_label
import androidx.compose.material3.Icon
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import uk.co.kilfeder.damask.podcasts.ui.theme.Motion
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import org.jetbrains.compose.resources.stringResource
import uk.co.kilfeder.damask.podcasts.presentation.episodes.EpisodeUiState
import uk.co.kilfeder.damask.podcasts.presentation.episodes.EpisodeViewModel
import uk.co.kilfeder.damask.podcasts.ui.components.PlayButton
import uk.co.kilfeder.damask.podcasts.ui.components.SkipButton
import uk.co.kilfeder.damask.podcasts.ui.components.SpeedButton
import uk.co.kilfeder.damask.podcasts.ui.resources.Res
import uk.co.kilfeder.damask.podcasts.ui.resources.mark_played
import uk.co.kilfeder.damask.podcasts.ui.resources.mark_unplayed
import uk.co.kilfeder.damask.podcasts.ui.resources.playback_speed
import uk.co.kilfeder.damask.podcasts.ui.resources.skip_back
import uk.co.kilfeder.damask.podcasts.ui.resources.skip_forward
import uk.co.kilfeder.damask.podcasts.ui.theme.Sizes

/** What the player's controls do. */
internal class PlayerActions(
    val onPlayPause: () -> Unit,
    val onSkipBack: () -> Unit,
    val onSkipForward: () -> Unit,
    val onCycleSpeed: () -> Unit,
    val onSeek: (Float) -> Unit,
    val onPlayedChange: (Boolean) -> Unit,
    /** Holding the Played tick: marked played, and on to the next in its queue. */
    val onPlayedHold: () -> Unit,
    /** Watch the video (true) or back to audio (false). */
    val onWatchChange: (Boolean) -> Unit,
    /** The download button. */
    val download: EpisodeDownloadActions,
)

/**
 * The controls' actions on an episode's ViewModel (the player and its show notes share them).
 * Play starts it from [source], where the episode was opened from.
 */
internal fun playerActions(viewModel: EpisodeViewModel, source: PlaySource? = null) = PlayerActions(
    onPlayPause = { viewModel.onPlayPause(source) },
    onSkipBack = viewModel::onSkipBack,
    onSkipForward = viewModel::onSkipForward,
    onCycleSpeed = viewModel::onCycleSpeed,
    onSeek = viewModel::onSeek,
    onPlayedChange = viewModel::onPlayedChange,
    onPlayedHold = viewModel::onPlayedAndNext,
    onWatchChange = { viewModel.onWatchChange(it, source) },
    download = viewModel,
)

/**
 * Speed, back 10, play/pause, forward 30, and the Played tick. Full size on the player; [compact]
 * (48dp buttons, evenly spaced) under the show notes.
 */
@Composable
internal fun TransportRow(
    state: EpisodeUiState,
    actions: PlayerActions,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val live = state.playbackAvailable && state.isCurrent
    val sizes = if (compact) TransportSizes.Compact else TransportSizes.Full
    val skipSize = sizes.skip
    val skipIcon = sizes.skipIcon
    Row(
        horizontalArrangement = if (compact) Arrangement.SpaceEvenly else Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth(),
    ) {
        SpeedButton(state.speed, stringResource(Res.string.playback_speed, state.speed), live, actions.onCycleSpeed)
        val back = stringResource(Res.string.skip_back)
        SkipButton(Icons.Rounded.Replay10, back, live, actions.onSkipBack, size = skipSize, iconSize = skipIcon)
        PlayButton(
            size = sizes.play,
            iconSize = sizes.playIcon,
            pitch = sizes.pitch,
            playing = state.isPlaying,
            enabled = state.playbackAvailable,
            onClick = actions.onPlayPause,
        )
        val forward = stringResource(Res.string.skip_forward)
        SkipButton(Icons.Rounded.Forward30, forward, live, actions.onSkipForward, size = skipSize, iconSize = skipIcon)
        PlayedToggle(state.isPlayed, actions.onPlayedChange, onHold = actions.onPlayedHold.takeIf { live })
    }
}

/** The transport row's button sizes: full on the player, compact under the show notes. */
private enum class TransportSizes(val skip: Dp, val skipIcon: Dp, val play: Dp, val playIcon: Dp, val pitch: Dp) {
    Full(
        skip = Sizes.NowPlayingSkipButton,
        skipIcon = Sizes.NowPlayingSkipIcon,
        play = Sizes.NowPlayingPlayButton,
        playIcon = Sizes.NowPlayingPlayIcon,
        pitch = Sizes.DamaskPitchLarge,
    ),
    Compact(Sizes.MinTouchTarget, Sizes.Icon, Sizes.MinTouchTarget, Sizes.Icon, Sizes.DamaskPitchSmall),
}

/**
 * Mark played (an outlined tick), or Mark unplayed once played (a filled one). Marking the episode
 * that's playing leaves it playing. With [onHold] (only while it's the one loaded), holding it
 * marks it played and moves on to the next in its queue, with a buzz to say so.
 */
@Composable
internal fun PlayedToggle(
    isPlayed: Boolean,
    onPlayedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onHold: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val holdLabel = stringResource(Res.string.mark_played_and_next)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .combinedClickable(
                role = Role.Button,
                onClick = { onPlayedChange(!isPlayed) },
                onLongClickLabel = holdLabel.takeIf { onHold != null },
                onLongClick = onHold?.let { hold ->
                    {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        hold()
                    }
                },
            ),
    ) {
        Icon(
            imageVector = if (isPlayed) Icons.Rounded.CheckCircle else Icons.Outlined.CheckCircle,
            contentDescription = stringResource(if (isPlayed) Res.string.mark_unplayed else Res.string.mark_played),
            tint = if (isPlayed) colors.primary else colors.onSurfaceVariant,
        )
    }
}

/**
 * A round toggle for watching the episode's video or only listening, on the picture's corner: a
 * camera while listening, headphones while watching. It fades in and out over the picture and
 * never takes its space. Hidden where the platform can't show video.
 */
@Composable
internal fun WatchToggle(
    visible: Boolean,
    watching: Boolean,
    onWatchChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (LocalVideoSurface.current == null) return
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut(), modifier = modifier) {
        val label = stringResource(if (watching) Res.string.listen_audio_label else Res.string.watch_video_label)
        FilledTonalIconToggleButton(
            checked = watching,
            onCheckedChange = onWatchChange,
            modifier = Modifier.semantics { contentDescription = label },
        ) {
            Crossfade(targetState = watching, animationSpec = tween(Motion.PICTURE_FLIP_MS)) { showing ->
                Icon(
                    imageVector = if (showing) Icons.Rounded.Headphones else Icons.Rounded.Videocam,
                    contentDescription = null,
                )
            }
        }
    }
}
