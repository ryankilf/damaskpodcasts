package uk.co.kilfeder.damask.podcasts.presentation.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import uk.co.kilfeder.damask.podcasts.core.downloads.DownloadState
import uk.co.kilfeder.damask.podcasts.core.model.DownloadOrigin
import uk.co.kilfeder.damask.podcasts.core.model.EpisodeKey
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph
import uk.co.kilfeder.damask.podcasts.presentation.app.stateInUi
import uk.co.kilfeder.damask.podcasts.presentation.episodes.EpisodeId
import uk.co.kilfeder.damask.podcasts.presentation.episodes.EpisodeRowUi
import uk.co.kilfeder.damask.podcasts.presentation.episodes.toKey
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

/** "Delete all downloads?": what Clear all frees. */
data class ClearAllUi(val size: String, val count: Int)

data class DownloadsUiState(
    val loading: Boolean = true,
    val storage: StorageUi? = null,
    /** Downloading or waiting, with the reason on each row. */
    val inProgress: List<EpisodeRowUi> = emptyList(),
    /** Newest first; each row's length is its size. */
    val downloaded: List<EpisodeRowUi> = emptyList(),
    val temporary: List<EpisodeRowUi> = emptyList(),
    /** null when there's nothing to clear. */
    val clearAll: ClearAllUi? = null,
)

/** Settings › Downloads (spec › Storage › The Downloads list). No play buttons: it's for storage. */
class DownloadsViewModel internal constructor(private val graph: AppGraph) : ViewModel() {
    val uiState: StateFlow<DownloadsUiState> = combine(
        graph.rotation,
        graph.downloads.view,
        graph.downloadRequests.deleting,
    ) { rotation, view, deleting ->
        val library = rotation.library
        val now = graph.wallClockMs()
        val records = view.records.values.filter { it.key !in deleting }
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
            clearAll = records.takeIf { it.isNotEmpty() }
                ?.let { ClearAllUi(Sizes.bytes(done.sumOf { r -> r.bytes ?: 0 }), it.size) },
        )
    }.stateInUi(viewModelScope, DownloadsUiState())

    /** A row's ✕ in In progress: cancels at once. */
    fun onCancel(id: EpisodeId) {
        viewModelScope.launch { graph.downloads.remove(listOf(id.toKey())) }
    }

    /** A row's bin in Downloaded: gone at once, with Undo in a snackbar. */
    fun onDelete(id: EpisodeId) = graph.downloadRequests.deleteWithUndo(listOf(id.toKey()))

    /** Keep on a temporary copy. */
    fun onKeep(id: EpisodeId) {
        viewModelScope.launch {
            val key = id.toKey()
            graph.downloads.keep(key, graph.rotation.first().library.episode(key)?.audioUrl)
        }
    }

    /** Clear all, once confirmed: every download. */
    fun onClearAll() {
        viewModelScope.launch { graph.downloads.removeAll() }
    }

    /** The temporary copies' Clear all. */
    fun onClearTemporary() {
        viewModelScope.launch {
            val view = graph.downloads.view.value
            graph.downloads.clearTemporary(view.temporary.keys)
        }
    }
}
