package uk.co.kilfeder.damask.podcasts.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.RadioButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import uk.co.kilfeder.damask.podcasts.ui.theme.Sizes
import uk.co.kilfeder.damask.podcasts.ui.theme.Spacing

/**
 * One choice of several, as a row: the whole row is the touch target and the radio button only
 * shows the state. Every radio row in the app is this, so they're spaced alike.
 */
@Composable
internal fun ChoiceRow(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    content: @Composable RowScope.() -> Unit,
) = ControlRow(
    control = { RadioButton(selected = selected, onClick = null) },
    modifier = modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
    contentPadding = contentPadding,
    content = content,
)

/** A row with a checkbox: the whole row toggles it. Every checkbox row in the app is this. */
@Composable
internal fun CheckRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    content: @Composable RowScope.() -> Unit,
) = ControlRow(
    control = { Checkbox(checked = checked, onCheckedChange = null) },
    modifier = modifier.toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange),
    contentPadding = contentPadding,
    content = content,
)

/** [CheckRow] for "all of these": ticked, unticked, or some. */
@Composable
internal fun CheckRow(
    state: ToggleableState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    content: @Composable RowScope.() -> Unit,
) = ControlRow(
    control = { TriStateCheckbox(state = state, onClick = null) },
    modifier = modifier.triStateToggleable(state = state, role = Role.Checkbox, onClick = onClick),
    contentPadding = contentPadding,
    content = content,
)

@Composable
private fun ControlRow(
    control: @Composable () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    // [modifier] carries the row's selection, so the whole row (padding included) is the target.
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.MinTouchTarget)
            .padding(contentPadding),
    ) {
        control()
        Spacer(Modifier.width(Spacing.Space4))
        content()
    }
}
