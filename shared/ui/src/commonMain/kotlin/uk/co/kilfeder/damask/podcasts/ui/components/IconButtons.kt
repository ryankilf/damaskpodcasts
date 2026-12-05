package uk.co.kilfeder.damask.podcasts.ui.components

import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import uk.co.kilfeder.damask.podcasts.ui.resources.settings_autoplay
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import uk.co.kilfeder.damask.podcasts.ui.resources.Res
import uk.co.kilfeder.damask.podcasts.ui.resources.back
import uk.co.kilfeder.damask.podcasts.ui.resources.settings

/** The back arrow in every heading (it mirrors in right-to-left layouts). */
@Composable
internal fun BackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(Res.string.back))
    }
}

/** The cog that opens Settings (Home's heading on phones, the foot of the rail otherwise). */
@Composable
internal fun SettingsButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(Icons.Rounded.Settings, contentDescription = stringResource(Res.string.settings))
    }
}

/**
 * The tune (sliders) icon in a heading, opening that list's own settings: Manage genres on Genres,
 * Download settings on Downloads. [label] says which.
 */
@Composable
internal fun TuneButton(label: StringResource, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(Icons.Rounded.Tune, contentDescription = stringResource(label))
    }
}

/**
 * Autoplay on or off, in Now Playing's heading: the device setting Settings › Listening also
 * switches, with the same icon. On, it sits on a filled circle, the colour a selected tab's
 * pill uses; off, it's a plain icon.
 */
@Composable
internal fun AutoplayButton(on: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val colours = IconButtonDefaults.iconToggleButtonColors(
        checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
        checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    )
    IconToggleButton(checked = on, onCheckedChange = onChange, colors = colours, modifier = modifier) {
        Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, contentDescription = stringResource(Res.string.settings_autoplay))
    }
}
