package uk.co.kilfeder.damask.podcasts.ui.screens

import uk.co.kilfeder.damask.podcasts.ui.components.downloadSelecting
import uk.co.kilfeder.damask.podcasts.ui.components.headingButton
import uk.co.kilfeder.damask.podcasts.ui.components.tapOr
import uk.co.kilfeder.damask.podcasts.ui.components.DownloadEpisodesButton
import uk.co.kilfeder.damask.podcasts.ui.components.DownloadBannerBar
import uk.co.kilfeder.damask.podcasts.ui.components.DownloadSelectionFrame
import uk.co.kilfeder.damask.podcasts.presentation.downloads.DownloadSelecting
import uk.co.kilfeder.damask.podcasts.ui.resources.genre_queue_find_more
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.fillMaxSize
import uk.co.kilfeder.damask.podcasts.presentation.genres.ManagedGenreUi
import uk.co.kilfeder.damask.podcasts.ui.components.rememberGenreEditState
import uk.co.kilfeder.damask.podcasts.ui.components.GenreMenu
import uk.co.kilfeder.damask.podcasts.ui.components.GenreEditState
import uk.co.kilfeder.damask.podcasts.ui.components.GenreEditDialogs
import uk.co.kilfeder.damask.podcasts.ui.components.GenreEditIntents
import uk.co.kilfeder.damask.podcasts.ui.theme.genreTones
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import uk.co.kilfeder.damask.podcasts.ui.components.BarPlayButton
import uk.co.kilfeder.damask.podcasts.ui.components.BarArtwork
import uk.co.kilfeder.damask.podcasts.ui.components.collapsingTitle
import uk.co.kilfeder.damask.podcasts.ui.components.collapsingListTop
import uk.co.kilfeder.damask.podcasts.ui.components.rememberCollapsingTitleState
import uk.co.kilfeder.damask.podcasts.ui.components.CollapsingTopBar
import uk.co.kilfeder.damask.podcasts.ui.components.CollapsingTitleState
import uk.co.kilfeder.damask.podcasts.ui.components.panelColor
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import uk.co.kilfeder.damask.podcasts.ui.theme.Sizes
import uk.co.kilfeder.damask.podcasts.ui.components.PlayNextButton
import uk.co.kilfeder.damask.podcasts.ui.components.CoverStack
import uk.co.kilfeder.damask.podcasts.presentation.genres.COVER_COUNT
import uk.co.kilfeder.damask.podcasts.presentation.episodes.ListOrder
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph
import uk.co.kilfeder.damask.podcasts.presentation.episodes.key
import uk.co.kilfeder.damask.podcasts.presentation.episodes.EpisodeId
import uk.co.kilfeder.damask.podcasts.presentation.playback.PlaySource
import uk.co.kilfeder.damask.podcasts.ui.components.RowPlayer
import uk.co.kilfeder.damask.podcasts.presentation.genres.GenreQueueUiState
import uk.co.kilfeder.damask.podcasts.presentation.genres.GenreQueueViewModel
import uk.co.kilfeder.damask.podcasts.presentation.episodes.EpisodeRowUi
import uk.co.kilfeder.damask.podcasts.ui.components.EpisodeRow
import uk.co.kilfeder.damask.podcasts.ui.components.PrimaryPanel
import uk.co.kilfeder.damask.podcasts.ui.components.LastPlayedText
import uk.co.kilfeder.damask.podcasts.ui.resources.Res
import uk.co.kilfeder.damask.podcasts.ui.resources.genre_queue_empty_body
import uk.co.kilfeder.damask.podcasts.ui.resources.genre_queue_empty_title
import uk.co.kilfeder.damask.podcasts.ui.resources.genres_shows
import uk.co.kilfeder.damask.podcasts.ui.resources.home_in_progress
import uk.co.kilfeder.damask.podcasts.ui.resources.home_up_next
import uk.co.kilfeder.damask.podcasts.ui.theme.DamaskTextStyles
import uk.co.kilfeder.damask.podcasts.ui.theme.Spacing
import uk.co.kilfeder.damask.podcasts.ui.resources.mark_played

@Composable
internal fun GenreQueueScreen(
    graph: AppGraph,
    categoryId: String,
    onOpenEpisode: (EpisodeId) -> Unit,
    rowPlayer: RowPlayer,
    modifier: Modifier = Modifier,
    showHeader: Boolean = false,
    onBack: (() -> Unit)? = null,
    onLeave: () -> Unit = {},
    onFindShows: () -> Unit = {},
    onManageDownloads: () -> Unit = {},
    viewModel: GenreQueueViewModel = viewModel(key = "genre-$categoryId") { graph.genreQueueViewModel(categoryId) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // The page's ⋮ (Change colour, Rename, Delete) works as on Manage genres; deleting leaves it.
    val editing = rememberGenreEditState()
    GenreEditDialogs(
        state = editing,
        editor = GenreEditIntents(
            onColourChange = viewModel::onColourChange,
            onRename = viewModel::onRename,
            onDelete = viewModel::onDelete,
            onCreate = viewModel::onCreate,
            onLeave = onLeave,
        ),
    )
    GenreQueueContent(
        state = state,
        onDismissEpisode = viewModel::onMarkPlayed,
        onLoadMore = viewModel::onLoadMore,
        onOrderChange = viewModel::onOrderChange,
        onOpenEpisode = onOpenEpisode,
        rowPlayer = rowPlayer,
        categoryId = categoryId,
        showHeader = showHeader,
        onBack = onBack,
        editing = editing,
        // "Find more comedy": Discover, searching for this genre's name.
        onFindMore = {
            viewModel.onFindMore()
            onFindShows()
        },
        selection = downloadSelecting(viewModel),
        onManageDownloads = onManageDownloads,
        modifier = modifier,
    )
}

/**
 * A genre's page: a small bar that stays put (back, and the name once the big one has scrolled
 * under it), then the header, the button and the queue.
 */
@Composable
private fun GenreQueueContent(
    state: GenreQueueUiState,
    onDismissEpisode: (EpisodeId) -> Unit,
    onLoadMore: () -> Unit,
    onOrderChange: (ListOrder) -> Unit,
    onOpenEpisode: (EpisodeId) -> Unit,
    rowPlayer: RowPlayer,
    categoryId: String,
    showHeader: Boolean,
    onBack: (() -> Unit)?,
    editing: GenreEditState,
    onFindMore: () -> Unit,
    selection: DownloadSelecting,
    onManageDownloads: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Loadable(state.loading, modifier) {
        // On wide layouts the queue sits on the tinted detail card (no back); rows and bar match it.
        val colors = MaterialTheme.colorScheme
        val listBackground = if (showHeader && onBack == null) colors.surfaceContainerLow else colors.surface
        val titleState = rememberCollapsingTitleState()
        Column(Modifier.fillMaxSize()) {
            if (showHeader) {
                GenreTopBar(
                    state = state,
                    titleState = titleState,
                    background = listBackground,
                    onBack = onBack,
                    rowPlayer = rowPlayer,
                    source = PlaySource.Genre(categoryId),
                    menu = if (state.isSystem) {
                        null
                    } else {
                        {
                            val genre = ManagedGenreUi(categoryId, state.name, state.hue, state.showCount, false)
                            GenreMenu(genre, editing)
                        }
                    },
                )
            }
            DownloadSelectionFrame(state.selecting, selection, Modifier.weight(1f), subtitle = state.name) {
                GenreQueueList(
                    state = state,
                    onDismissEpisode = onDismissEpisode,
                    onLoadMore = onLoadMore,
                    onOrderChange = onOrderChange,
                    onOpenEpisode = onOpenEpisode,
                    rowPlayer = rowPlayer,
                    categoryId = categoryId,
                    showHeader = showHeader,
                    titleState = titleState,
                    listBackground = listBackground,
                    onFindMore = onFindMore,
                    selection = selection,
                    onManageDownloads = onManageDownloads,
                    modifier = it.collapsingListTop(titleState),
                )
            }
        }
    }
}

@Composable
private fun GenreQueueList(
    state: GenreQueueUiState,
    onDismissEpisode: (EpisodeId) -> Unit,
    onLoadMore: () -> Unit,
    onOrderChange: (ListOrder) -> Unit,
    onOpenEpisode: (EpisodeId) -> Unit,
    rowPlayer: RowPlayer,
    categoryId: String,
    showHeader: Boolean,
    titleState: CollapsingTitleState,
    listBackground: Color,
    onFindMore: () -> Unit,
    selection: DownloadSelecting,
    onManageDownloads: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val markPlayed = stringResource(Res.string.mark_played)
    val selecting = state.selecting != null
    val source = PlaySource.Genre(categoryId)
    // Marks what the Resume / Play button will play, so you can see it before pressing.
    val nextId = state.nextUp?.id
    val row: @Composable (EpisodeRowUi, Color) -> Unit = { episode, background ->
        EpisodeRow(
            row = episode,
            player = rowPlayer,
            source = source,
            onClick = selection.tapOr(selecting, episode.id) { onOpenEpisode(episode.id) },
            swipeLabel = markPlayed.takeIf { !selecting },
            onSwipe = { onDismissEpisode(episode.id) },
            background = background,
            playsNext = episode.id == nextId,
            stripe = true,
        )
    }
    LazyColumn(modifier) {
        if (showHeader && !selecting) genreHeader(state, titleState, rowPlayer, source)
        item(key = "banner") { DownloadBannerBar(state.banner, onManageDownloads) }
        if (state.inProgress.isNotEmpty() && !selecting) {
            item(key = "in-progress") {
                PrimaryPanel(stringResource(Res.string.home_in_progress), Modifier.padding(top = Spacing.Space2)) {
                    val panel = panelColor()
                    state.inProgress.forEach { row(it, panel) }
                }
            }
        }
        if (state.upNext.isEmpty() && state.inProgress.isEmpty()) {
            item(key = "empty") { EmptyQueue(state, onFindMore, Modifier.fillParentMaxHeight(EMPTY_HEIGHT_SHARE)) }
        }
        if (state.upNext.isNotEmpty()) {
            item(key = "up-next") {
                OrderedHeading(
                    title = stringResource(Res.string.home_up_next),
                    order = state.order,
                    options = ListOrder.entries,
                    onOrderChange = onOrderChange,
                    modifier = Modifier.padding(top = Spacing.Space4, bottom = Spacing.Space1),
                    action = selection.headingButton(state.canDownload, selecting),
                )
            }
        }
        items(state.upNext, key = { it.id.key }) { row(it, listBackground) }
        loadMore(state.canLoadMore, onLoadMore)
    }
}

/** What part of the screen an empty queue's message fills, below the header. */
private const val EMPTY_HEIGHT_SHARE = 0.8f

/** Nothing left to play in this genre (design hand-off › Empty · genre queue). */
@Composable
private fun EmptyQueue(state: GenreQueueUiState, onFindMore: () -> Unit, modifier: Modifier = Modifier) {
    val last = state.lastListened
    EmptyState(
        icon = Icons.Rounded.Category,
        title = stringResource(Res.string.genre_queue_empty_title, state.name),
        body = stringResource(Res.string.genre_queue_empty_body, state.name),
        modifier = modifier,
        meta = last?.let { { LastPlayedText(it) } },
    ) {
        TextButton(onClick = onFindMore) { Text(stringResource(Res.string.genre_queue_find_more, state.name)) }
    }
}

/** Back; once scrolled, the genre's front cover, its name and a round play button join it. */
@Composable
private fun GenreTopBar(
    state: GenreQueueUiState,
    titleState: CollapsingTitleState,
    background: Color,
    onBack: (() -> Unit)?,
    rowPlayer: RowPlayer,
    source: PlaySource,
    modifier: Modifier = Modifier,
    menu: (@Composable () -> Unit)? = null,
) {
    val cover = state.covers.firstOrNull()
    val next = state.nextUp
    CollapsingTopBar(
        state = titleState,
        title = state.name,
        modifier = modifier,
        background = background,
        onBack = onBack,
        art = cover?.let { { BarArtwork(it.url, it.fallback) } },
        collapsedAction = next?.let { { BarPlayButton(it, rowPlayer, source) } },
    ) { menu?.invoke() }
}

/** The header, with the button that plays through the genre from the start of its queue. */
private fun LazyListScope.genreHeader(
    state: GenreQueueUiState,
    titleState: CollapsingTitleState,
    rowPlayer: RowPlayer,
    source: PlaySource,
) {
    item(key = "header") {
        GenreHeader(
            state = state,
            play = state.nextUp?.let { next ->
                {
                    PlayNextButton(
                        next = next,
                        playing = rowPlayer.isPlaying(next.id),
                        onPlayPause = { rowPlayer.playPause(it, source) },
                        showTime = false,
                    )
                }
            },
            titleModifier = Modifier.collapsingTitle(titleState),
        )
    }
}

/**
 * The genre's page header (like a show's, but compact: GenreQueuePane): its next shows' covers
 * stacked, and beside them its name, "Last played today · 4 shows" and, at the foot of the
 * covers, [play] (Resume or Play). Back is in the bar above ([CollapsingTopBar]).
 */
@Composable
private fun GenreHeader(
    state: GenreQueueUiState,
    play: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
    titleModifier: Modifier = Modifier,
) {
    val shows = pluralStringResource(Res.plurals.genres_shows, state.showCount, state.showCount)
    Column(modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.Space4),
            verticalAlignment = Alignment.Top,
            // As tall as the covers, or the text and button if they need more.
            modifier = Modifier.height(IntrinsicSize.Min).padding(horizontal = Spacing.Space4),
        ) {
            CoverStack(state.covers, COVER_COUNT, size = Sizes.ShowHeaderArtwork, shape = MaterialTheme.shapes.medium)
            // Without a button, the name and line sit in the middle of the covers, as before.
            val textAlignment = if (play == null) Alignment.CenterVertically else Alignment.Top
            Column(
                verticalArrangement = Arrangement.spacedBy(Spacing.Space1, textAlignment),
                modifier = Modifier.weight(1f).fillMaxHeight(),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Space2),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // The genre's colour beside its name (design hand-off › GenreQueuePane).
                    Box(
                        Modifier
                            .size(Sizes.GenreStripeWidth, Sizes.GenreTitleBarHeight)
                            .background(genreTones(state.hue).stripe, MaterialTheme.shapes.extraSmall),
                    )
                    Text(
                        text = state.name,
                        style = DamaskTextStyles.TitleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = titleModifier.semantics { heading() },
                    )
                }
                LastPlayedText(state.lastListened, after = shows)
                if (play != null) {
                    Spacer(Modifier.weight(1f))
                    play()
                }
            }
        }
    }
}
