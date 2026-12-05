package uk.co.kilfeder.damask.podcasts.ui.components

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HistoryToggleOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import org.jetbrains.compose.resources.stringResource
import uk.co.kilfeder.damask.podcasts.ui.resources.Res
import uk.co.kilfeder.damask.podcasts.ui.resources.cancel
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_keep

/** A button's icon then its words, spaced as Material spaces them: every icon-and-label button. */
@Composable
internal fun RowScope.IconLabel(icon: ImageVector, label: String) {
    Icon(icon, contentDescription = null)
    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
    Text(label)
}

/** Keep a temporary copy: the episode's button and the Downloads list's row both use this. */
@Composable
internal fun KeepButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(onClick = onClick, modifier = modifier) {
        IconLabel(Icons.Rounded.HistoryToggleOff, stringResource(Res.string.dl_keep))
    }
}

/** A dialog's Cancel. */
@Composable
internal fun CancelButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(onClick = onClick, modifier = modifier) { Text(stringResource(Res.string.cancel)) }
}
