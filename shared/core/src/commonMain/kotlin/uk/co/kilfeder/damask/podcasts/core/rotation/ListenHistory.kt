package uk.co.kilfeder.damask.podcasts.core.rotation

import uk.co.kilfeder.damask.podcasts.core.model.CategoryId
import uk.co.kilfeder.damask.podcasts.core.model.Episode
import uk.co.kilfeder.damask.podcasts.core.model.Hlc
import uk.co.kilfeder.damask.podcasts.core.model.ShowId
import uk.co.kilfeder.damask.podcasts.core.rules.ListeningRules

/**
 * The LRP primitive (spec › Core concepts): for any group of episodes, `lastListened(group)` is the
 * latest time any episode in it passed the listen threshold. null = never listened, which sorts first.
 * Beside it, `lastPlayed(group)`: the latest time any of it was played at all, which is what
 * "Last played …" says (spec › Derived values).
 */
class ListenHistory(library: Library, rules: ListeningRules) {
    private val listened = Latest(library, rules::listenedAt)
    private val played = Latest(library, rules::playedAt)

    /** lastListened(category), over its subscribed shows: for ordering. */
    fun lastListened(categoryId: CategoryId): Hlc? = listened.byCategory[categoryId]

    /** lastListened(show): for ordering. */
    fun lastListened(showId: ShowId): Hlc? = listened.byShow[showId]

    /** When any of a genre's subscribed shows was last played at all: for "Last played …". */
    fun lastPlayed(categoryId: CategoryId): Hlc? = played.byCategory[categoryId]

    /** When any of a show's episodes was last played at all: for "Last played …". */
    fun lastPlayed(showId: ShowId): Hlc? = played.byShow[showId]

    /** The latest [at] over each subscribed show's episodes, and over each genre's shows. */
    private class Latest(library: Library, at: (Episode) -> Hlc?) {
        val byShow: Map<ShowId, Hlc?> = library.subscribedShows.associate { show ->
            show.id to library.episodesOf(show.id).mapNotNull(at).maxOrNull()
        }
        val byCategory: Map<CategoryId, Hlc?> = library.showsByCategory.mapValues { (_, shows) ->
            shows.mapNotNull { byShow[it.id] }.maxOrNull()
        }
    }
}
