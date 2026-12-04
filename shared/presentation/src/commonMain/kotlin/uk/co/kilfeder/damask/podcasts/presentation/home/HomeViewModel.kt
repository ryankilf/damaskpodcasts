package uk.co.kilfeder.damask.podcasts.presentation.home

import uk.co.kilfeder.damask.podcasts.presentation.downloads.selecting
import uk.co.kilfeder.damask.podcasts.presentation.downloads.DownloadSelectionUi
import uk.co.kilfeder.damask.podcasts.presentation.downloads.DownloadSelection
import uk.co.kilfeder.damask.podcasts.presentation.downloads.DownloadSelecting
import uk.co.kilfeder.damask.podcasts.presentation.downloads.banner
import uk.co.kilfeder.damask.podcasts.presentation.downloads.DownloadBanner
import uk.co.kilfeder.damask.podcasts.presentation.format.Summarised
import uk.co.kilfeder.damask.podcasts.presentation.format.Formats
import uk.co.kilfeder.damask.podcasts.presentation.app.PAGE_SIZE
import uk.co.kilfeder.damask.podcasts.presentation.episodes.markPlayed
import uk.co.kilfeder.damask.podcasts.presentation.app.page
import uk.co.kilfeder.damask.podcasts.presentation.app.stateInUi
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph
import uk.co.kilfeder.damask.podcasts.presentation.app.refreshFeeds
import uk.co.kilfeder.damask.podcasts.presentation.episodes.EpisodeId
import uk.co.kilfeder.damask.podcasts.presentation.episodes.EpisodeRowUi
import uk.co.kilfeder.damask.podcasts.presentation.episodes.toRow

data class HomeUiState(
    val loading: Boolean = true,
    /** False until the first subscription: Home shows how to add podcasts instead of empty lists. */
    val hasSubscriptions: Boolean = false,
    val inProgress: List<EpisodeRowUi> = emptyList(),
    val upNext: List<EpisodeRowUi> = emptyList(),
    /** True when Up Next may have more to show. */
    val canLoadMore: Boolean = false,
    val refreshing: Boolean = false,
    /** When feeds were last checked for new episodes ("Checked 12 minutes ago"); null: never. */
    val lastChecked: Summarised? = null,
    /** Offline, or storage full: one banner over the lists. */
    val banner: DownloadBanner? = null,
    /** This device can download (the list offers Download episodes…). */
    val canDownload: Boolean = false,
    /** Download episodes, on Up Next; null when not selecting. */
    val selecting: DownloadSelectionUi? = null,
)

/** Home: In Progress, then Up Next (spec › Screens). */
class HomeViewModel internal constructor(
    private val graph: AppGraph,
    private val selection: DownloadSelection = DownloadSelection(graph.downloadRequests),
) : ViewModel(), DownloadSelecting by selection {
    private val upNextSize = MutableStateFlow(PAGE_SIZE)
    private val refreshing = MutableStateFlow(false)

    val uiState: StateFlow<HomeUiState> = combine(
        graph.rotation,
        upNextSize,
        combine(refreshing, graph.lastChecked, ::Pair),
        graph.downloads.view,
        selection.active,
    ) { rotation, size, (refreshing, checked), downloads, _ ->
        val library = rotation.library
        val now = graph.wallClockMs()
        val (upNext, more) = rotation.upNext().filterNot(downloads::hidden).page(size)
        val selecting = selection.ui(upNext, downloads)
        HomeUiState(
            loading = false,
            hasSubscriptions = library.subscribedShows.isNotEmpty(),
            inProgress = rotation.inProgress().filterNot(downloads::hidden)
                .map { it.toRow(library, rotation, now, downloads) },
            upNext = upNext.map {
                it.toRow(library, rotation, now, downloads).selecting(selection.rowSelection(it, downloads))
            },
            selecting = selecting,
            canDownload = downloads.available,
            banner = downloads.banner(),
            canLoadMore = more,
            refreshing = refreshing,
            lastChecked = checked?.let { Formats.ago(it, now) },
        )
    }.stateInUi(viewModelScope, HomeUiState())

    fun onLoadMore() = upNextSize.update { it + PAGE_SIZE }

    /** Swipe to mark played: the episode leaves every queue; undo from Played. */
    fun onMarkPlayed(id: EpisodeId) {
        viewModelScope.launch { graph.markPlayed(id) }
    }

    fun onRefresh() {
        if (refreshing.value) return
        refreshing.value = true
        viewModelScope.launch {
            try {
                graph.refreshFeeds()
            } finally {
                refreshing.value = false
            }
        }
    }

}
