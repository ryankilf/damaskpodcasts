package uk.co.kilfeder.damask.podcasts.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color

/** How far the picture dims while its controls show, so they read on any video. */
internal const val VIDEO_DIM_ALPHA = 0.45f

private val OnVideo = Color(0xFFFFFFFF)
private val VideoInk = Color(0xFF000000)

/** The round buttons' backing over video: translucent black, so the picture shows through. */
private val VideoButtonBacking = Color(0x66000000)

/** The position bar's empty track over video. */
private val VideoTrack = Color(0x4DFFFFFF)

/**
 * Controls over video look the same whatever the app's colours, as in any video player: white
 * icons and text, round buttons on translucent black, a white play button and progress.
 */
internal fun ColorScheme.overVideo(): ColorScheme = copy(
    primary = OnVideo,
    onPrimary = VideoInk,
    onSurface = OnVideo,
    onSurfaceVariant = OnVideo,
    surfaceVariant = VideoButtonBacking,
    // The watch toggle's "on" state.
    secondary = VideoButtonBacking,
    onSecondary = OnVideo,
    secondaryContainer = VideoButtonBacking,
    onSecondaryContainer = OnVideo,
    surfaceContainerHighest = VideoTrack,
)
