package uk.co.kilfeder.damask.podcasts.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import org.jetbrains.compose.resources.stringResource
import uk.co.kilfeder.damask.podcasts.presentation.format.ArtworkUi
import uk.co.kilfeder.damask.podcasts.ui.resources.Res
import uk.co.kilfeder.damask.podcasts.ui.resources.shows_untitled
import uk.co.kilfeder.damask.podcasts.ui.theme.DamaskTextStyles
import uk.co.kilfeder.damask.podcasts.ui.theme.Sizes
import uk.co.kilfeder.damask.podcasts.ui.theme.Spacing

/**
 * A show in a list, yours (Shows) or found (Discover): its cover, its name (or "Untitled show"),
 * then [lines] under it and [end] after. [titleLines]: Discover allows two, as names alone tell
 * results apart.
 */
@Composable
internal fun ShowListRow(
    artwork: ArtworkUi,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    titleLines: Int = 1,
    end: @Composable () -> Unit = {},
    lines: @Composable ColumnScope.() -> Unit,
) {
    SelectableListRow(selected, onClick, Sizes.ShowRowMinHeight, modifier) {
        Artwork(artwork, size = Sizes.ShowRowArtwork)
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.SpaceHalf), modifier = Modifier.weight(1f)) {
            Text(
                text = title.ifBlank { stringResource(Res.string.shows_untitled) },
                style = DamaskTextStyles.Title,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = titleLines,
                overflow = TextOverflow.Ellipsis,
            )
            lines()
        }
        end()
    }
}
