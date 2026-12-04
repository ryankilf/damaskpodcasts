package uk.co.kilfeder.damask.podcasts.presentation.downloads

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import uk.co.kilfeder.damask.podcasts.core.downloads.DownloadRules
import uk.co.kilfeder.damask.podcasts.core.model.Episode
import uk.co.kilfeder.damask.podcasts.core.model.EpisodeKey
import uk.co.kilfeder.damask.podcasts.core.model.HOUR_MS
import uk.co.kilfeder.damask.podcasts.presentation.episodes.EpisodeId
import uk.co.kilfeder.damask.podcasts.presentation.episodes.EpisodeRowUi
import uk.co.kilfeder.damask.podcasts.presentation.episodes.toKey
import uk.co.kilfeder.damask.podcasts.presentation.format.Sizes

/** "Next n episodes" or "Next n hours". */
enum class NextUnit { EPISODES, HOURS }

/** A row in Download episodes: a checkbox, or the greyed mark of one already downloaded. */
enum class RowSelection { UNTICKED, TICKED, DOWNLOADED, UNAVAILABLE }

/**
 * Download episodes (spec › Storage › Downloading): the bar at the top and the button at the
 * bottom. [count] episodes to download, about [size], against [free] on the phone.
 */
data class DownloadSelectionUi(
    val next: Int,
    val unit: NextUnit,
    /** The stepper's ceiling: what's loaded in the list (episodes, or whole hours). */
    val max: Int,
    val count: Int,
    val size: String,
    val free: String,
)

/** What a list that can enter Download episodes forwards from its screen. */
interface DownloadSelecting {
    /** "Download episodes…" in the list's menu. */
    fun onStartSelecting()

    /** The close button, or back. */
    fun onStopSelecting()

    /** Tapping a row while selecting ticks or unticks it. */
    fun onToggleSelected(id: EpisodeId)

    /** "Next [− n +] episodes | hours". */
    fun onNextChange(next: Int, unit: NextUnit)

    /** "Download 4 episodes". */
    fun onDownloadSelected()
}

/**
 * The selection mode a list enters from its menu ("Download episodes…"). It counts only the
 * episodes already loaded in the list ([loaded], set by the list's ViewModel): it never fetches
 * more, and loading more raises the cap.
 */
internal class DownloadSelection(private val requests: DownloadRequests) : DownloadSelecting {
    /** The list's rows as it last showed them, in order. */
    var loaded: List<Episode> = emptyList()

    private data class State(val ticked: Set<EpisodeKey>, val next: Int, val unit: NextUnit, val fresh: Boolean)

    private val state = MutableStateFlow<State?>(null)
    val active: StateFlow<*> = state.asStateFlow()

    override fun onStartSelecting() {
        state.value = State(emptySet(), DEFAULT_NEXT, NextUnit.EPISODES, fresh = true)
    }

    override fun onStopSelecting() {
        state.value = null
    }

    override fun onToggleSelected(id: EpisodeId) = state.update { s ->
        val key = id.toKey()
        s?.copy(ticked = if (key in s.ticked) s.ticked - key else s.ticked + key, fresh = false)
    }

    /** The stepper or the unit: ticks the first [next] episodes (or hours) again. */
    override fun onNextChange(next: Int, unit: NextUnit) =
        state.update { it?.copy(next = next.coerceAtLeast(1), unit = unit, fresh = true) }

    /**
     * The bar's state for [loaded] (the list's rows, in order), applying a fresh "Next n" first.
     * null when the list isn't selecting.
     */
    fun ui(loaded: List<Episode>, downloads: DownloadsView): DownloadSelectionUi? {
        this.loaded = loaded
        val s = state.value ?: return null
        val selectable = loaded.filter { canTick(it, downloads) }
        val max = when (s.unit) {
            NextUnit.EPISODES -> loaded.size
            NextUnit.HOURS -> (loaded.sumOf { it.durationMs ?: 0 } / HOUR_MS).toInt().coerceAtLeast(1)
        }
        val ticked = if (s.fresh) {
            firstOf(loaded, s.next.coerceAtMost(max), s.unit).filter { it in selectable }
        } else {
            selectable.filter { it.key in s.ticked }
        }
        if (s.fresh) state.value = s.copy(ticked = ticked.map { it.key }.toSet(), fresh = false)
        return DownloadSelectionUi(
            next = s.next.coerceAtMost(max),
            unit = s.unit,
            max = max,
            count = ticked.size,
            size = Sizes.bytes(ticked.sumOf(DownloadRules::estimateBytes)),
            free = Sizes.bytes(downloads.freeBytes),
        )
    }

    /** How [row] shows while selecting; null when the list isn't. */
    fun rowSelection(episode: Episode, downloads: DownloadsView): RowSelection? {
        val s = state.value ?: return null
        val kind = downloads.status(episode).kind
        return when {
            kind == DownloadKind.DOWNLOADED -> RowSelection.DOWNLOADED
            !canTick(episode, downloads) -> RowSelection.UNAVAILABLE
            episode.key in s.ticked -> RowSelection.TICKED
            else -> RowSelection.UNTICKED
        }
    }

    /** "Download 4 episodes": asks for them (the mobile-data question may come first) and ends. */
    override fun onDownloadSelected() {
        val ticked = state.value?.ticked ?: return
        val chosen = loaded.filter { it.key in ticked }
        requests.ask(chosen.map { it.key }, chosen.sumOf(DownloadRules::estimateBytes))
        onStopSelecting()
    }

    private fun canTick(episode: Episode, downloads: DownloadsView) =
        downloads.status(episode).kind in TICKABLE

    private fun firstOf(loaded: List<Episode>, next: Int, unit: NextUnit): List<Episode> = when (unit) {
        NextUnit.EPISODES -> loaded.take(next)
        NextUnit.HOURS -> {
            var total = 0L
            loaded.takeWhile {
                total += it.durationMs ?: 0
                total <= next * HOUR_MS
            }.ifEmpty { loaded.take(1) }
        }
    }

    private companion object {
        const val DEFAULT_NEXT = 5
        val TICKABLE = setOf(DownloadKind.NONE, DownloadKind.FAILED, DownloadKind.TEMPORARY)
    }
}

/** A row with its checkbox while its list is selecting. */
internal fun EpisodeRowUi.selecting(selection: RowSelection?) =
    if (selection == null) this else copy(selection = selection)
