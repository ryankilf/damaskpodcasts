package uk.co.kilfeder.damask.podcasts.ui

import androidx.compose.ui.unit.Dp
import uk.co.kilfeder.damask.podcasts.ui.theme.Sizes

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
