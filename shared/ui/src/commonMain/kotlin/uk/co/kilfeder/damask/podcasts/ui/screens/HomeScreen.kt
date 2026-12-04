package uk.co.kilfeder.damask.podcasts.ui.screens

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.lazy.rememberLazyListState
import uk.co.kilfeder.damask.podcasts.ui.components.downloadSelecting
import uk.co.kilfeder.damask.podcasts.presentation.episodes.EpisodeRowUi
import androidx.compose.foundation.lazy.LazyListScope
import uk.co.kilfeder.damask.podcasts.ui.components.headingButton
import uk.co.kilfeder.damask.podcasts.ui.components.tapOr
import uk.co.kilfeder.damask.podcasts.ui.components.DownloadEpisodesButton
import uk.co.kilfeder.damask.podcasts.ui.components.DownloadSelectionFrame
import uk.co.kilfeder.damask.podcasts.presentation.downloads.DownloadSelecting
import uk.co.kilfeder.damask.podcasts.ui.resources.home_checked
import androidx.compose.material3.MaterialTheme
import uk.co.kilfeder.damask.podcasts.ui.theme.DamaskTextStyles
import uk.co.kilfeder.damask.podcasts.ui.components.ExactValueText
import uk.co.kilfeder.damask.podcasts.presentation.format.Summarised
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import org.jetbrains.compose.resources.stringResource
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph
import uk.co.kilfeder.damask.podcasts.presentation.episodes.key
import uk.co.kilfeder.damask.podcasts.presentation.episodes.EpisodeId
import uk.co.kilfeder.damask.podcasts.presentation.playback.PlaySource
import uk.co.kilfeder.damask.podcasts.ui.components.RowPlayer
import uk.co.kilfeder.damask.podcasts.presentation.home.HomeUiState
import uk.co.kilfeder.damask.podcasts.presentation.home.HomeViewModel
import uk.co.kilfeder.damask.podcasts.ui.components.EpisodeRow
import uk.co.kilfeder.damask.podcasts.ui.resources.Res
import uk.co.kilfeder.damask.podcasts.ui.resources.home_empty
import uk.co.kilfeder.damask.podcasts.ui.resources.home_in_progress
import uk.co.kilfeder.damask.podcasts.ui.resources.home_no_shows_body
import uk.co.kilfeder.damask.podcasts.ui.resources.home_no_shows_title
import uk.co.kilfeder.damask.podcasts.ui.resources.home_search
import uk.co.kilfeder.damask.podcasts.ui.resources.home_caught_up_body
import uk.co.kilfeder.damask.podcasts.ui.resources.home_caught_up_title
import uk.co.kilfeder.damask.podcasts.ui.resources.home_check_now
import uk.co.kilfeder.damask.podcasts.ui.resources.import_subscriptions
import uk.co.kilfeder.damask.podcasts.ui.resources.home_up_next
import uk.co.kilfeder.damask.podcasts.ui.resources.mark_played
import uk.co.kilfeder.damask.podcasts.ui.theme.Spacing

@Composable
internal fun HomeScreen(
    graph: AppGraph,
    onSearch: () -> Unit,
    onImport: () -> Unit,
    onOpenEpisode: (EpisodeId, PlaySource) -> Unit,
    onSeeAllInProgress: () -> Unit,
    rowPlayer: RowPlayer,
    onManageDownloads: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = viewModel { graph.homeViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HomeContent(
        state = state,
        onRefresh = viewModel::onRefresh,
        onDismissEpisode = viewModel::onMarkPlayed,
        onLoadMore = viewModel::onLoadMore,
        onSearch = onSearch,
        onImport = onImport,
        onOpenEpisode = onOpenEpisode,
        onSeeAllInProgress = onSeeAllInProgress,
        rowPlayer = rowPlayer,
        selection = downloadSelecting(viewModel),
        onManageDownloads = onManageDownloads,
        modifier = modifier,
    )
}

/**
 * Home with nothing to show (design hand-off › Empty states): no shows yet (search, or import),
 * or every episode played (check for new ones).
 */
@Composable
private fun HomeEmpty(
    hasShows: Boolean,
    lastChecked: Summarised?,
    onSearch: () -> Unit,
    onImport: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (hasShows) {
        EmptyState(
            icon = Icons.Rounded.CheckCircle,
            title = stringResource(Res.string.home_caught_up_title),
            body = stringResource(Res.string.home_caught_up_body),
            modifier = modifier,
            // "Checked 12 minutes ago", the exact time on long press.
            meta = lastChecked?.let { checked ->
                {
                    ExactValueText(
                        value = checked,
                        display = stringResource(Res.string.home_checked, checked.summary),
                        style = DamaskTextStyles.BodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        ) {
            TextButton(onClick = onRefresh) { Text(stringResource(Res.string.home_check_now)) }
        }
    } else {
        EmptyState(
            icon = Icons.Rounded.Podcasts,
            title = stringResource(Res.string.home_no_shows_title),
            body = stringResource(Res.string.home_no_shows_body),
            modifier = modifier,
        ) {
            Button(onClick = onSearch) { Text(stringResource(Res.string.home_search)) }
            TextButton(onClick = onImport) { Text(stringResource(Res.string.import_subscriptions)) }
        }
    }
}

private fun LazyListScope.inProgressPanel(
    rows: List<EpisodeRowUi>,
    onOpenEpisode: (EpisodeId, PlaySource) -> Unit,
    onSeeAll: () -> Unit,
    rowPlayer: RowPlayer,
) {
    if (rows.isEmpty()) return
    item(key = "in-progress") {
        InProgressPanel(
            rows = rows,
            onOpenEpisode = onOpenEpisode,
            onSeeAll = onSeeAll,
            rowPlayer = rowPlayer,
            modifier = Modifier.padding(top = Spacing.Space4),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeContent(
    state: HomeUiState,
    onRefresh: () -> Unit,
    onDismissEpisode: (EpisodeId) -> Unit,
    onLoadMore: () -> Unit,
    onSearch: () -> Unit,
    onImport: () -> Unit,
    onOpenEpisode: (EpisodeId, PlaySource) -> Unit,
    onSeeAllInProgress: () -> Unit,
    rowPlayer: RowPlayer,
    selection: DownloadSelecting,
    onManageDownloads: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Loadable(state.loading, modifier) {
        if (!state.hasSubscriptions || (state.inProgress.isEmpty() && state.upNext.isEmpty())) {
            HomeEmpty(state.hasSubscriptions, state.lastChecked, onSearch, onImport, onRefresh, Modifier.fillMaxSize())
            return@Loadable
        }
        DownloadSelectionFrame(
            state.selecting,
            selection,
            Modifier.fillMaxSize(),
            subtitle = stringResource(Res.string.home_up_next),
            banner = state.banner,
            onManageDownloads = onManageDownloads,
        ) { listModifier ->
            HomeList(
                state = state,
                onRefresh = onRefresh,
                onDismissEpisode = onDismissEpisode,
                onLoadMore = onLoadMore,
                onOpenEpisode = onOpenEpisode,
                onSeeAllInProgress = onSeeAllInProgress,
                rowPlayer = rowPlayer,
                selection = selection,
                modifier = listModifier,
            )
        }
    }
}

/** In Progress and Up Next, pulled to refresh; while choosing downloads, Up Next alone. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeList(
    state: HomeUiState,
    onRefresh: () -> Unit,
    onDismissEpisode: (EpisodeId) -> Unit,
    onLoadMore: () -> Unit,
    onOpenEpisode: (EpisodeId, PlaySource) -> Unit,
    onSeeAllInProgress: () -> Unit,
    rowPlayer: RowPlayer,
    selection: DownloadSelecting,
    modifier: Modifier = Modifier,
) {
    val markPlayed = stringResource(Res.string.mark_played)
    val selecting = state.selecting != null
    val list = rememberLazyListState()
    // Back from choosing downloads, In Progress returns above the top: show it again.
    LaunchedEffect(selecting) { if (!selecting) list.scrollToItem(0) }
    PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = onRefresh, modifier = modifier) {
        LazyColumn(state = list) {
            // While choosing downloads, only Up Next shows: it's the list being counted.
            if (!selecting) inProgressPanel(state.inProgress, onOpenEpisode, onSeeAllInProgress, rowPlayer)
            sectionHeader(
                key = "up-next",
                stringResourceKey = Res.string.home_up_next,
                action = selection.headingButton(state.canDownload, selecting),
            )
            if (state.upNext.isEmpty()) {
                item(key = "empty") { EmptyMessage(stringResource(Res.string.home_empty)) }
            }
            items(state.upNext, key = { "u-${it.id.key}" }) { row ->
                EpisodeRow(
                    row = row,
                    player = rowPlayer,
                    source = PlaySource.UpNext,
                    onClick = selection.tapOr(selecting, row.id) { onOpenEpisode(row.id, PlaySource.UpNext) },
                    swipeLabel = markPlayed.takeIf { !selecting },
                    onSwipe = { onDismissEpisode(row.id) },
                )
            }
            loadMore(state.canLoadMore, onLoadMore)
        }
    }
}
