package uk.co.kilfeder.damask.podcasts.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import uk.co.kilfeder.damask.podcasts.ui.theme.PillShape
import uk.co.kilfeder.damask.podcasts.ui.theme.Sizes
import uk.co.kilfeder.damask.podcasts.ui.theme.Spacing

/**
 * Dragging a sheet by its handle: [up] when dragged up far enough, [down] when dragged down.
 * Screen readers use the matching buttons instead.
 */
internal fun Modifier.sheetDrag(up: (() -> Unit)? = null, down: (() -> Unit)? = null): Modifier =
    pointerInput(up, down) {
        val threshold = Sizes.SheetDragThreshold.toPx()
        var dragged = 0f
        detectVerticalDragGestures(
            onDragStart = { dragged = 0f },
            onDragEnd = {
                when {
                    dragged < -threshold -> up?.invoke()
                    dragged > threshold -> down?.invoke()
                }
            },
        ) { _, amount -> dragged += amount }
    }

/** The small bar at the top of a sheet. Decorative. */
@Composable
internal fun SheetHandle(modifier: Modifier = Modifier) {
    Box(
        modifier
            .padding(bottom = Spacing.Space2)
            .width(Sizes.SheetHandleWidth)
            .heightIn(min = Sizes.ProgressBarHeight)
            .background(MaterialTheme.colorScheme.outlineVariant, PillShape),
    )
}

/**
 * A modal sheet of settings or choices (theme, a genre's colour): always fully open, its
 * [content] spaced by [spacing] inside the same margins. Every such sheet is this. A sheet that
 * is mostly a list (the genre picker) manages its own height instead.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DamaskSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    spacing: Dp = Spacing.Space4,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        modifier = modifier,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing),
            modifier = Modifier.padding(start = Spacing.Space6, end = Spacing.Space6, bottom = Spacing.Space8),
            content = content,
        )
    }
}

/** The top-rounded surface the show-notes peek and sheet sit on. */
internal fun Modifier.sheetSurface(color: Color): Modifier =
    background(color, RoundedCornerShape(topStart = Sizes.SheetCornerRadius, topEnd = Sizes.SheetCornerRadius))
