package uk.co.kilfeder.damask.podcasts.ui

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import uk.co.kilfeder.damask.podcasts.ui.components.PaneHeader
import uk.co.kilfeder.damask.podcasts.ui.theme.Sizes
import uk.co.kilfeder.damask.podcasts.ui.theme.Spacing

/** Material's window size classes, by width. */
internal enum class WidthClass { COMPACT, MEDIUM, EXPANDED }

/**
 * The window's width class. A short window (a phone on its side, under Material's 480dp compact
 * height) is never expanded: two panes that short leave the detail card too small to use.
 */
internal fun widthClassOf(width: Dp, height: Dp): WidthClass = when {
    width >= Sizes.ExpandedWidth && height >= Sizes.CompactHeight -> WidthClass.EXPANDED
    width >= Sizes.MediumWidth -> WidthClass.MEDIUM
    else -> WidthClass.COMPACT
}

/**
 * The list pane beside the detail pane, which sits on a rounded, lightly tinted card inset from the
 * window's edges (TabletHome, TabletGenres artboards). The list is [Sizes.ListPaneWidth] unless that
 * would squeeze the card under [Sizes.DetailPaneMinWidth] (an open foldable); then the list gives
 * way, as lists work at phone widths and the player's controls don't fit any narrower.
 */
@Composable
internal fun TwoPanes(
    left: @Composable (Modifier) -> Unit,
    right: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier) {
        val listWidth = minOf(Sizes.ListPaneWidth, maxWidth - Sizes.DetailPaneMinWidth - CardInset)
        Row(Modifier.fillMaxSize()) {
            left(Modifier.width(listWidth).fillMaxHeight())
            DetailCard(right)
        }
    }
}

/** The card's gaps beside it: to the list, and to the window's edge. */
private val CardInset = Spacing.Space2 + Spacing.Space4

@Composable
private fun RowScope.DetailCard(content: @Composable (Modifier) -> Unit) {
    Box(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .padding(start = Spacing.Space2, top = Spacing.Space4, end = Spacing.Space4, bottom = Spacing.Space4)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerLow),
    ) { content(Modifier.fillMaxSize()) }
}

/** A list pane with its own heading, as wide layouts have no app bar. */
@Composable
internal fun ListPane(
    title: String,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (Modifier) -> Unit,
) {
    Column(modifier) {
        PaneHeader(title, actions = actions)
        content(Modifier.weight(1f).fillMaxWidth())
    }
}

