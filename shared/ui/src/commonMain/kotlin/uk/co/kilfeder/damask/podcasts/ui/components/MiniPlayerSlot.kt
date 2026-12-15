package uk.co.kilfeder.damask.podcasts.ui.components

import uk.co.kilfeder.damask.podcasts.presentation.playback.MiniPlayerUi

/**
 * The shell's mini-player, held once by the app: the loaded episode, read only where the bar is
 * drawn (its progress moves as it plays, and nothing else needs to redraw for that), and its button.
 */
internal class MiniPlayerSlot(val player: () -> MiniPlayerUi?, val onPlayPause: () -> Unit)
