package uk.co.kilfeder.damask.podcasts.ui.screens

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.Color
import uk.co.kilfeder.damask.podcasts.ui.components.panelRowColours
import uk.co.kilfeder.damask.podcasts.ui.components.pageRowColours
import uk.co.kilfeder.damask.podcasts.ui.components.RowColours
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import org.jetbrains.compose.resources.stringResource
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph
import uk.co.kilfeder.damask.podcasts.presentation.episodes.key
import uk.co.kilfeder.damask.podcasts.presentation.episodes.EpisodeId
import uk.co.kilfeder.damask.podcasts.presentation.episodes.EpisodeRowUi
import uk.co.kilfeder.damask.podcasts.presentation.home.HomeViewModel
import uk.co.kilfeder.damask.podcasts.presentation.playback.PlaySource
import uk.co.kilfeder.damask.podcasts.ui.components.EpisodeRow
import uk.co.kilfeder.damask.podcasts.ui.components.PrimaryPanel
import uk.co.kilfeder.damask.podcasts.ui.components.RowPlayer
import uk.co.kilfeder.damask.podcasts.ui.resources.Res
import uk.co.kilfeder.damask.podcasts.ui.resources.in_progress
import uk.co.kilfeder.damask.podcasts.ui.resources.in_progress_count
import uk.co.kilfeder.damask.podcasts.ui.resources.in_progress_see_all
import uk.co.kilfeder.damask.podcasts.ui.theme.DamaskTextStyles
import uk.co.kilfeder.damask.podcasts.ui.theme.Spacing

/** How many in-progress episodes the Home panel shows before "See all". */
internal const val IN_PROGRESS_PREVIEW = 3

/**
 * The In progress panel (design hand-off › Main, GenreQueuePane): a primary-container card holding
 * unfinished episodes, the count beside the heading. With [onSeeAll], the first few and "See all"
 * when there are more (Home); without, every one (a genre's queue). [row] draws each, on the
 * panel's colour. Home and a genre both use this one panel.
 */
@Composable
internal fun InProgressPanel(
    rows: List<EpisodeRowUi>,
    modifier: Modifier = Modifier,
    onSeeAll: (() -> Unit)? = null,
    row: @Composable (EpisodeRowUi, RowColours) -> Unit,
) {
    val onPanel = MaterialTheme.colorScheme.onPrimaryContainer
    PrimaryPanel(
        title = stringResource(Res.string.in_progress),
        count = stringResource(Res.string.in_progress_count, rows.size),
        modifier = modifier,
    ) {
        val panel = panelRowColours()
        val shown = if (onSeeAll == null) rows else rows.take(IN_PROGRESS_PREVIEW)
        shown.forEach { row(it, panel) }
        if (onSeeAll != null && rows.size > IN_PROGRESS_PREVIEW) {
            TextButton(onClick = onSeeAll, modifier = Modifier.align(Alignment.End).padding(end = Spacing.Space1)) {
                val label = stringResource(Res.string.in_progress_see_all, rows.size)
                Text(label, style = DamaskTextStyles.Label, color = onPanel)
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = onPanel)
            }
        }
    }
}

/** Every in-progress episode, from the panel's "See all". */
@Composable
internal fun InProgressScreen(
    graph: AppGraph,
    onOpenEpisode: (EpisodeId, PlaySource) -> Unit,
    rowPlayer: RowPlayer,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = viewModel { graph.homeViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    Loadable(state.loading, modifier) {
        LazyColumn(Modifier.fillMaxSize()) {
            items(state.inProgress, key = { "p-${it.id.key}" }) { row ->
                ResumeRow(row, onOpenEpisode, rowPlayer)
            }
        }
    }
}

/** An in-progress row: plays with the context saved with it. */
@Composable
internal fun ResumeRow(
    row: EpisodeRowUi,
    onOpenEpisode: (EpisodeId, PlaySource) -> Unit,
    rowPlayer: RowPlayer,
    modifier: Modifier = Modifier,
    colours: RowColours = pageRowColours(),
) {
    EpisodeRow(
        row = row,
        player = rowPlayer,
        source = PlaySource.Resume,
        onClick = { onOpenEpisode(row.id, PlaySource.Resume) },
        modifier = modifier,
        colours = colours,
    )
}
