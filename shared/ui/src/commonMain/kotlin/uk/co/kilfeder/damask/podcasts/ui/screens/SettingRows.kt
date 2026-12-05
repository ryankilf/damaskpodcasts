package uk.co.kilfeder.damask.podcasts.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import uk.co.kilfeder.damask.podcasts.ui.theme.DamaskTextStyles
import uk.co.kilfeder.damask.podcasts.ui.theme.Sizes
import uk.co.kilfeder.damask.podcasts.ui.theme.Spacing

// Settings' rows (design hand-off › Settings), shared by Settings and Download settings.

/** A group's label, in primary (design hand-off › Settings). */
@Composable
internal fun GroupHeading(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = DamaskTextStyles.Label,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .padding(start = Spacing.Space4, end = Spacing.Space4, top = Spacing.Space4, bottom = Spacing.Space1)
            .semantics { heading() },
    )
}

/** A row that opens something: icon, title, a line under it, and a chevron. */
@Composable
internal fun LinkRow(
    icon: ImageVector?,
    title: String,
    body: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingRow(icon, title, body, modifier.clickable(role = Role.Button, onClick = onClick)) {
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun SwitchRow(
    icon: ImageVector?,
    title: String,
    body: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val toggle = modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
    SettingRow(icon, title, body, toggle) {
        // The row handles the toggle, so the switch itself doesn't take clicks.
        Switch(checked = checked, onCheckedChange = null)
    }
}

/**
 * Settings' row: [icon] (or a space the icon's size, so the text lines up; none at all where
 * no row has one: [iconSpace] false), the title, a line under it, then [end].
 */
@Composable
internal fun SettingRow(
    icon: ImageVector?,
    title: String,
    body: String?,
    modifier: Modifier = Modifier,
    iconSpace: Boolean = true,
    end: @Composable () -> Unit = {},
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Space4),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.RowMinHeight)
            .padding(horizontal = Spacing.Space4, vertical = Spacing.Space2),
    ) {
        // Without an icon, the text still lines up with the rows that have one.
        if (icon == null) {
            if (iconSpace) Spacer(Modifier.size(Sizes.Icon))
        } else {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.Space1 / 2)) {
            Text(title, style = DamaskTextStyles.Body, color = MaterialTheme.colorScheme.onSurface)
            body?.let {
                Text(it, style = DamaskTextStyles.BodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        end()
    }
}
