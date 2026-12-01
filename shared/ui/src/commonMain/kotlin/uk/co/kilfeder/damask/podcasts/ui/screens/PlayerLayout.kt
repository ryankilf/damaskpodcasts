package uk.co.kilfeder.damask.podcasts.ui.screens

import androidx.compose.ui.unit.Dp
import uk.co.kilfeder.damask.podcasts.ui.theme.Sizes

/**
 * How Now Playing arranges its pieces (artwork, details, position bar, controls, notes), decided
 * once from the space it has. The pieces never ask which layout they're in; layouts only place them.
 */
internal enum class PlayerLayout {
    /** Artwork above the details and controls, the notes peek at the foot (phones). */
    STACKED,

    /** As [STACKED], with the show notes beside it instead of behind the peek (wide panes). */
    NOTES_BESIDE,

    /** The show notes view (compact header over the notes), for short spaces (a phone on its side). */
    LANDSCAPE,
}

internal fun playerLayout(width: Dp, height: Dp): PlayerLayout = when {
    height < Sizes.PlayerStackMinHeight -> PlayerLayout.LANDSCAPE
    width >= Sizes.NotesBesideMinWidth -> PlayerLayout.NOTES_BESIDE
    else -> PlayerLayout.STACKED
}
