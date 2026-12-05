package uk.co.kilfeder.damask.podcasts.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

/** A menu's items: each closes the menu, then does its thing. */
internal class MenuScope(private val close: () -> Unit) {
    @Composable
    fun Item(
        text: String,
        onClick: () -> Unit,
        modifier: Modifier = Modifier,
        leadingIcon: ImageVector? = null,
        trailingIcon: ImageVector? = null,
        color: Color = Color.Unspecified,
    ) {
        DropdownMenuItem(
            text = { Text(text, color = color) },
            leadingIcon = leadingIcon?.let { { Icon(it, contentDescription = null) } },
            trailingIcon = trailingIcon?.let { { Icon(it, contentDescription = null) } },
            onClick = {
                close()
                onClick()
            },
            modifier = modifier,
        )
    }
}

/**
 * A menu opened from [anchor] (a ⋮, a chip, the downloaded tick), dropping down from it. [anchor]
 * gets the function that opens it. Every dropdown in the app is one of these.
 */
@Composable
internal fun AnchoredMenu(
    anchor: @Composable (open: () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    items: @Composable MenuScope.() -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val scope = remember { MenuScope { open = false } }
    Box(modifier) {
        anchor { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) { scope.items() }
    }
}
