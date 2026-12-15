package uk.co.kilfeder.damask.podcasts.ui.screens

import uk.co.kilfeder.damask.podcasts.presentation.downloads.EpisodeDownloadActions
import uk.co.kilfeder.damask.podcasts.presentation.episodes.EpisodeViewModel
import uk.co.kilfeder.damask.podcasts.presentation.playback.PlaySource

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
