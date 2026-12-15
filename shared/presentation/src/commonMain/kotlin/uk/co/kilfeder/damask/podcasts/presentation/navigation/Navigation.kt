package uk.co.kilfeder.damask.podcasts.presentation.navigation

import uk.co.kilfeder.damask.podcasts.presentation.playback.PlaySource
import uk.co.kilfeder.damask.podcasts.presentation.episodes.EpisodeId

/** The five top-level tabs (design hand-off › NavBar). */
enum class Tab { HOME, GENRES, SHOWS, PLAYED, SEARCH }

/** Screens pushed on top of a tab. */
sealed interface Destination {
    data class GenreQueue(val categoryId: String) : Destination

    /**
     * An episode's screen. Opening it doesn't play it; [source] is where it was opened from, so
     * pressing play there carries on the same way (Up Next, its genre, its show). null = the
     * context saved with it (the mini-player, In progress).
     */
    data class Episode(val id: EpisodeId, val source: PlaySource? = null) : Destination

    /** [source]: where the episode was opened from, so Play here starts it in that context too. */
    data class ShowNotes(val id: EpisodeId, val source: PlaySource? = null) : Destination

    data object InProgress : Destination

    /** A show's page: in Shows, or in Discover for a show you haven't subscribed to. */
    data class Show(val showId: String) : Destination

    data object Settings : Destination

    /** Settings › Downloads: what's downloading, every download, and temporary copies. */
    data object Downloads : Destination

    /** Download settings, from the Downloads list. */
    data object DownloadSettings : Destination

    /** Open-source licences, from Settings. */
    data object Licences : Destination

    /** Recolour, rename, delete and add genres (from the Genres header). */
    data object ManageGenres : Destination

    data object Import : Destination

    /** "Add a feed by URL", from Discover. */
    data object AddFeed : Destination
}

/**
 * Search text Discover opens with ("Find more comedy" on an empty genre). Not a data class on
 * purpose: each request is its own, so Discover takes it once however often it's shown again.
 */
class DiscoverQuery(val text: String)

/**
 * Navigation state is shared (spec › Architecture › Thin UI rule): which tab, and what's pushed
 * on top of it. Each UI renders it its own way. Switching tab clears the pushed screens.
 */
data class NavState(
    val tab: Tab = Tab.HOME,
    val stack: List<Destination> = emptyList(),
    /** What Discover should search for when it opens, if something asked. */
    val discoverQuery: DiscoverQuery? = null,
) {
    val top: Destination? get() = stack.lastOrNull()

    /** The episode whose screen (or show notes) is open, for highlighting it in lists. */
    val openedEpisode: EpisodeId?
        get() = when (val shown = top) {
            is Destination.Episode -> shown.id
            is Destination.ShowNotes -> shown.id
            else -> null
        }

    fun push(destination: Destination) = copy(stack = stack + destination)

    /** null when there's nothing to go back to (the platform should handle back itself). */
    fun pop(): NavState? = if (stack.isEmpty()) null else copy(stack = stack.dropLast(1))

    fun select(tab: Tab, discoverQuery: String? = null) =
        NavState(tab, discoverQuery = discoverQuery?.let(::DiscoverQuery))

    /**
     * Opens [destination] in the section it belongs to (a show in Shows, a genre in Genres), so
     * the navigation shows where you are: from elsewhere, that tab with just it open; already in
     * that tab, it replaces what's open (the one beside the list, on wide layouts).
     */
    fun openIn(tab: Tab, destination: Destination): NavState =
        if (this.tab == tab) replaceTop(destination) else NavState(tab = tab, stack = listOf(destination))

    /**
     * Playback moved on by itself from [from] to [to]: if [from]'s screen is open, it becomes
     * [to]'s, keeping where it was opened from (for its Play button). Anything else stays.
     */
    fun follow(from: EpisodeId, to: EpisodeId): NavState {
        val shown = top as? Destination.Episode
        return if (shown?.id == from) replaceTop(shown.copy(id = to)) else this
    }

    /** Pushes [destination], replacing the top one if it's the same kind (another show, say). */
    fun replaceTop(destination: Destination): NavState {
        val current = top
        val sameKind = current != null && current::class == destination::class
        return (if (sameKind) copy(stack = stack.dropLast(1)) else this).push(destination)
    }
}
