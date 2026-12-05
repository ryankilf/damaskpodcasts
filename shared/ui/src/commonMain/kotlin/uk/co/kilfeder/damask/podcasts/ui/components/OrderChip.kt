package uk.co.kilfeder.damask.podcasts.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

/**
 * An order chip ("Newest first ▾", "A–Z ▾") and its menu of [options], the current one ticked.
 * Episode lists (via OrderedHeading) and Shows use it. [label] is what screen readers say.
 */
@Composable
internal fun <T> OrderChip(
    selected: T,
    options: List<T>,
    nameOf: @Composable (T) -> String,
    label: String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    AnchoredMenu(
        anchor = { open -> DropdownChip(nameOf(selected), Icons.Rounded.SwapVert, label, onClick = open) },
        modifier = modifier,
    ) {
        options.forEach { option ->
            Item(
                nameOf(option),
                trailingIcon = Icons.Rounded.Check.takeIf { option == selected },
                onClick = { onSelect(option) },
            )
        }
    }
}
