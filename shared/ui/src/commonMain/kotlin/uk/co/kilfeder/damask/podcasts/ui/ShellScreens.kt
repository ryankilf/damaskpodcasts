package uk.co.kilfeder.damask.podcasts.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph
import uk.co.kilfeder.damask.podcasts.presentation.playback.PlaySource
import uk.co.kilfeder.damask.podcasts.ui.screens.GenreQueueScreen
import uk.co.kilfeder.damask.podcasts.ui.screens.ShowPageActions
import uk.co.kilfeder.damask.podcasts.ui.screens.ShowScreen
import uk.co.kilfeder.damask.podcasts.ui.theme.Sizes

/*
 * Screens the shell opens in more than one place, wired once: on their own (with Back), or in
 * the pane beside their list on wide layouts ([inPane]: no Back, the pane's colour).
 */

/** Full height, and no wider than reads well. */
internal fun Modifier.readableWidth(): Modifier = widthIn(max = Sizes.MaxContentWidth).fillMaxSize()

@Composable
internal fun ShellShowScreen(
    showId: String,
    graph: AppGraph,
    actions: ShellActions,
    modifier: Modifier = Modifier,
    inPane: Boolean = false,
) {
    ShowScreen(
        graph = graph,
        showId = showId,
        actions = ShowPageActions(
            onOpenEpisode = actions::onOpenEpisode,
            onUnsubscribe = actions::onUnsubscribe,
            onBack = if (inPane) null else { { actions.onBack() } },
            onManageDownloads = actions::onManageDownloads,
        ),
        rowPlayer = actions.rowPlayer,
        modifier = modifier,
        background = paneBackground(inPane),
    )
}

@Composable
internal fun ShellGenreScreen(
    categoryId: String,
    graph: AppGraph,
    actions: ShellActions,
    modifier: Modifier = Modifier,
    inPane: Boolean = false,
) {
    GenreQueueScreen(
        graph = graph,
        categoryId = categoryId,
        onOpenEpisode = { actions.onOpenEpisode(it, PlaySource.Genre(categoryId)) },
        rowPlayer = actions.rowPlayer,
        modifier = modifier,
        showHeader = true,
        onBack = if (inPane) null else { { actions.onBack() } },
        onLeave = actions::onBack,
        onFindShows = actions::onSearch,
        onManageDownloads = actions::onManageDownloads,
        background = paneBackground(inPane),
    )
}

/** A page on the tinted detail card ([inPane], wide layouts) or on its own. */
@Composable
private fun paneBackground(inPane: Boolean): Color =
    if (inPane) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surface
