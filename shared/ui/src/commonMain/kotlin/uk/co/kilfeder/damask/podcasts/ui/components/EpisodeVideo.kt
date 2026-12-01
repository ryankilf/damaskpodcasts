package uk.co.kilfeder.damask.podcasts.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.material3.MaterialTheme

/**
 * The platform's picture of the loaded episode's video, fitted inside the modifier's bounds. Each
 * platform that can show video passes one to `App`; it also switches back to audio when the
 * picture leaves the screen for good (not for a rotation).
 */
typealias VideoSurface = @Composable (Modifier) -> Unit

/** Set by `App` from its `videoSurface`; null where video isn't shown (the Watch button hides). */
internal val LocalVideoSurface = staticCompositionLocalOf<VideoSurface?> { null }

/** The loaded episode's video on black, letterboxed to fit. */
@Composable
internal fun EpisodeVideo(modifier: Modifier = Modifier) {
    val surface = LocalVideoSurface.current ?: return
    // Material's scrim is black in every scheme: letterboxing, as video players show it.
    Box(modifier.background(MaterialTheme.colorScheme.scrim)) { surface(Modifier.fillMaxSize()) }
}

/** While shown, the window goes edge to edge with the system bars hidden (a swipe brings them back). */
@Composable
internal expect fun ImmersiveWindow()
