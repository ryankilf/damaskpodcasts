package uk.co.kilfeder.damask.podcasts.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * What a row sits on, and the colour it takes when highlighted there (the open episode, or the one
 * the page's big button plays): [pageRowColours] on the page, [panelRowColours] on the In progress
 * panel.
 */
@Immutable
internal data class RowColours(val background: Color, val highlight: Color)

/** A row on the page or the detail card ([background]): highlighted in secondary-container (design hand-off). */
@Composable
internal fun pageRowColours(background: Color = MaterialTheme.colorScheme.surface) =
    RowColours(background, MaterialTheme.colorScheme.secondaryContainer)
