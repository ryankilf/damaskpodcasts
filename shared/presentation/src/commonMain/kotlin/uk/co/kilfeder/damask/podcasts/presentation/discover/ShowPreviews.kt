package uk.co.kilfeder.damask.podcasts.presentation.discover

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uk.co.kilfeder.damask.podcasts.core.directory.DirectoryShow
import uk.co.kilfeder.damask.podcasts.core.model.ShowId
import uk.co.kilfeder.damask.podcasts.core.sync.ShowIds
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph

/** What Apple told us about a show: enough for its page's header before its feed is read. */
data class PreviewHeader(val title: String, val author: String, val artworkUrl: String?)

/** A preview's progress, for its show page while the show isn't stored yet. */
sealed interface PreviewState {
    /**
     * Its feed is being read, or it's stored and the library hasn't re-emitted yet (it does a
     * moment after the write): either way the page shows [header] with placeholder episodes.
     * It stays so until the library has the show, so the page never flashes "not found".
     */
    data class Loading(val header: PreviewHeader) : PreviewState

    data class Failed(val reason: FeedProblemUi) : PreviewState
}

/** What reading and storing one show's feed came to ([ShowPreviews.add]). */
internal sealed interface ShowAdded {
    data class Stored(val id: ShowId) : ShowAdded

    data class Unreadable(val reason: FeedProblemUi) : ShowAdded
}

/**
 * Adding one show by its feed ([add]): Discover's Subscribe, a pasted link, and shows opened from
 * Discover that you don't have. Those open at once (a show's ID comes from its feed URL, so it's
 * known before the feed is read), and the feed is read and stored unsubscribed here, on the
 * app's scope, while the page shows a spinner or why it failed.
 */
internal class ShowPreviews(private val graph: AppGraph) {
    private val states = MutableStateFlow<Map<ShowId, PreviewState>>(emptyMap())
    val state: StateFlow<Map<ShowId, PreviewState>> = states.asStateFlow()
    private val reading = mutableSetOf<ShowId>()

    /** Starts reading [show]'s feed (once at a time) and returns the ID its page opens with. */
    fun open(show: DirectoryShow): ShowId {
        val id = ShowIds.fromFeedUrl(show.feedUrl)
        if (!reading.add(id)) return id
        states.update { it + (id to PreviewState.Loading(PreviewHeader(show.title, show.author, show.artworkUrl))) }
        graph.scope.launch {
            // Stored, it's left as Loading: the page switches to the stored show once the library has it.
            val added = add(show.title, show.feedUrl, show.genres, subscribe = false)
            if (added is ShowAdded.Unreadable) states.update { it + (id to PreviewState.Failed(added.reason)) }
            reading.remove(id)
        }
        return id
    }

    /**
     * Reads [feedUrl] and stores its show, subscribed or (with [subscribe] false) as a preview, in
     * Apple's genre for it ([genres]) when that maps to one, else the feed's own.
     */
    suspend fun add(
        title: String,
        feedUrl: String,
        genres: List<String> = emptyList(),
        subscribe: Boolean,
    ): ShowAdded {
        val candidate = graph.onDbSuspend { graph.singleShow.prepare(title, feedUrl, genres) }
        if (candidate.feed == null) return ShowAdded.Unreadable(candidate.problem.toUi())
        // Once read, it's stored even if whoever asked has gone (Subscribe, then leaving Discover).
        val id = withContext(NonCancellable) { graph.onDb { graph.singleShow.store(candidate, subscribe) } }
        return ShowAdded.Stored(id)
    }
}
