package uk.co.kilfeder.damask.podcasts.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import uk.co.kilfeder.damask.podcasts.presentation.playback.CastTarget

/**
 * The actions at the top of Now Playing, on a phone's heading or the wide layout's player pane:
 * Autoplay, then Cast (which hides itself when there's nothing to cast to).
 */
@Composable
internal fun PlayerBarActions(
    cast: CastTarget?,
    autoplay: Boolean,
    onAutoplayChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        AutoplayButton(autoplay, onAutoplayChange)
        CastButton(cast)
    }
}
