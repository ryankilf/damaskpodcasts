package uk.co.kilfeder.damask.podcasts.presentation.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import uk.co.kilfeder.damask.podcasts.core.downloads.DownloadRecord
import uk.co.kilfeder.damask.podcasts.core.downloads.DownloadState
import uk.co.kilfeder.damask.podcasts.core.model.DownloadOrigin
import uk.co.kilfeder.damask.podcasts.core.model.EpisodeKey
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph
import uk.co.kilfeder.damask.podcasts.presentation.app.stateInUi
import uk.co.kilfeder.damask.podcasts.presentation.episodes.EpisodeId
import uk.co.kilfeder.damask.podcasts.presentation.episodes.EpisodeRowUi
import uk.co.kilfeder.damask.podcasts.presentation.episodes.toRow
import uk.co.kilfeder.damask.podcasts.presentation.format.Sizes
import uk.co.kilfeder.damask.podcasts.presentation.format.Summarised

/**
 * The storage card: auto download's allowance ([autoUsed] of [autoLimit]), and what's outside it.
 * Sizes are "640 MB"; [chosen] and [temporary] are null when there's none.
 */
data class StorageUi(
    val autoUsed: String,
    val autoLimit: String,
    /** 0..1 of the allowance. */
    val autoFraction: Float,
    val chosen: String?,
    val temporary: String?,
    val free: String,
)

/**
 * What a clear frees: [size] from [count] finished downloads. [turnsOffAuto]: it also turns auto
 * download off, and says so (clearing auto downloads while auto download is on).
 */
data class ClearUi(val size: String, val count: Int, val turnsOffAuto: Boolean = false)

data class DownloadsUiState(
    val loading: Boolean = true,
    val storage: StorageUi? = null,
    /** Downloading or waiting, with the reason on each row. */
    val inProgress: List<EpisodeRowUi> = emptyList(),
    /** Newest first; each row's length is its size. */
    val downloaded: List<EpisodeRowUi> = emptyList(),
    val temporary: List<EpisodeRowUi> = emptyList(),
    /** Delete all, beside Downloaded: every finished download. null when there's none. */
    val deleteAll: ClearUi? = null,
    /** The storage card's clear: what auto download fetched. null when there's none. */
    val clearAuto: ClearUi? = null,
)

/** Settings › Downloads (spec › Storage › The Downloads list). No play buttons: it's for storage. */
class DownloadsViewModel internal constructor(private val graph: AppGraph) : ViewModel() {
    val uiState: StateFlow<DownloadsUiState> = combine(
        graph.rotation,
        graph.downloads.view,
    ) { rotation, view ->
        val library = rotation.library
        val now = graph.wallClockMs()
        val records = view.records.values
        fun row(key: EpisodeKey) = library.episode(key)?.toRow(library, rotation, now, view)
        val done = records.filter { it.state == DownloadState.DONE }.sortedByDescending { it.completedAtMs }
        val busy = records.filter { it.state != DownloadState.DONE }.sortedBy { it.requestedAtMs }
        val temporary = library.episodes.filter { e ->
            e.audioUrl in view.temporary && view.records[e.key]?.state != DownloadState.DONE
        }
        val autoBytes = done.filter { it.origin == DownloadOrigin.AUTO }.sumOf { it.bytes ?: 0 }
        val chosenBytes = done.filter { it.origin == DownloadOrigin.CHOSEN }.sumOf { it.bytes ?: 0 }
        val tempBytes = temporary.sumOf { view.temporary[it.audioUrl] ?: 0 }
        val limit = view.policy.autoLimitBytes
        DownloadsUiState(
            loading = false,
            storage = StorageUi(
                autoUsed = Sizes.bytes(autoBytes),
                autoLimit = Sizes.bytes(limit),
                autoFraction = (autoBytes.toFloat() / limit).coerceIn(0f, 1f),
                chosen = chosenBytes.takeIf { it > 0 }?.let(Sizes::bytes),
                temporary = tempBytes.takeIf { it > 0 }?.let(Sizes::bytes),
                free = Sizes.bytes(view.freeBytes),
            ),
            inProgress = busy.mapNotNull { row(it.key) },
            downloaded = done.mapNotNull { record ->
                val size = Sizes.bytes(record.bytes ?: 0)
                row(record.key)?.copy(length = Summarised(size, size))
            },
            temporary = temporary.map { e ->
                val size = Sizes.bytes(view.temporary[e.audioUrl] ?: 0)
                e.toRow(library, rotation, now, view).copy(length = Summarised(size, size))
            },
            // What each frees: the finished downloads (both cancel any still in progress too).
            deleteAll = done.freed(),
            clearAuto = done.filter { it.origin == DownloadOrigin.AUTO }.freed()
                ?.copy(turnsOffAuto = view.policy.autoDownload),
        )
    }.stateInUi(viewModelScope, DownloadsUiState())

    /** A row's ✕ in In progress: cancels at once. */
    fun onCancel(id: EpisodeId) = EpisodeDownloads(graph, id).onCancel()

    /** A row's bin in Downloaded: gone at once, with Undo in a snackbar. */
    fun onDelete(id: EpisodeId) = EpisodeDownloads(graph, id).onRemoveDownload()

    /** Keep on a temporary copy. */
    fun onKeep(id: EpisodeId) = EpisodeDownloads(graph, id).onKeep()

    /** Delete all, once confirmed: every download. */
    fun onDeleteAll() {
        viewModelScope.launch { graph.downloads.removeAll() }
    }

    /** The storage card's clear, once confirmed: auto download off, and what it fetched deleted. */
    fun onClearAuto() {
        viewModelScope.launch { graph.downloads.stopAuto() }
    }

    /** The temporary copies' Clear all. */
    fun onClearTemporary() {
        viewModelScope.launch {
            val view = graph.downloads.view.value
            graph.downloads.clearTemporary(view.temporary.keys)
        }
    }
}

private fun List<DownloadRecord>.freed() =
    takeIf { it.isNotEmpty() }?.let { ClearUi(Sizes.bytes(it.sumOf { r -> r.bytes ?: 0 }), it.size) }
