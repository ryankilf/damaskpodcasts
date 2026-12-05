package uk.co.kilfeder.damask.podcasts.presentation.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uk.co.kilfeder.damask.podcasts.presentation.episodes.EpisodeId
import uk.co.kilfeder.damask.podcasts.presentation.episodes.markPlayed

/** What a paged queue of episodes offers (Up Next, a genre's queue): more rows, and swipe to mark played. */
interface QueueIntents {
    /** The list's end came into view: load another page. */
    fun onLoadMore()

    /** Swipe to mark played: the episode leaves every queue; undo from Played. */
    fun onMarkPlayed(id: EpisodeId)
}

/** [QueueIntents] for a ViewModel to delegate to, with [size]: how many rows to show so far. */
internal class QueuePaging(private val graph: AppGraph) : QueueIntents {
    private val shown = MutableStateFlow(PAGE_SIZE)
    val size: StateFlow<Int> = shown.asStateFlow()

    override fun onLoadMore() = shown.update { it + PAGE_SIZE }

    // The process scope: marking played is quick, and shouldn't be lost if the screen goes.
    override fun onMarkPlayed(id: EpisodeId) {
        graph.scope.launch { graph.markPlayed(id) }
    }
}

/** A write on the database thread, launched in [scope] (a ViewModel's): settings, subscribing, orders. */
internal fun AppGraph.write(scope: CoroutineScope, block: () -> Unit) {
    scope.launch { onDb(block) }
}
