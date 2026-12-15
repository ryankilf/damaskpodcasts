package uk.co.kilfeder.damask.podcasts.presentation.app

import uk.co.kilfeder.damask.podcasts.presentation.settings.AutoplayIntents
import uk.co.kilfeder.damask.podcasts.presentation.downloads.MobileDataAnswers
import uk.co.kilfeder.damask.podcasts.presentation.episodes.EpisodeId
import uk.co.kilfeder.damask.podcasts.presentation.navigation.Destination
import uk.co.kilfeder.damask.podcasts.presentation.navigation.Tab
import uk.co.kilfeder.damask.podcasts.presentation.playback.PlaySource

/** Moving around the app: what any screen in the shell may ask for. [AppViewModel] answers. */
interface AppNavigation {
    /** Switches tab; [discoverQuery] is the search Discover opens with ("Find more comedy"). */
    fun onSelectTab(tab: Tab, discoverQuery: String? = null)

    fun onNavigate(destination: Destination)

    /** Opens an episode's screen without playing it. */
    fun onOpenEpisode(id: EpisodeId, source: PlaySource?)

    fun onOpenShow(showId: String)

    fun onOpenGenre(categoryId: String)

    fun onUnsubscribe(showId: String, title: String)

    fun onImportFinished(count: Int)

    /** Returns false when there was nothing to go back to, so the platform can handle back. */
    fun onBack(): Boolean
}

/**
 * Everything the shell asks of [AppViewModel]: navigation, rows' play buttons, messages, mobile
 * data, and checking for new episodes.
 */
interface AppIntents : AppNavigation, MobileDataAnswers, AutoplayIntents, RefreshIntents {
    fun onRowPlayPause(id: EpisodeId, source: PlaySource)

    /**
     * A snackbar has gone: [acted] if its button (Undo, Resume here) was pressed. If not, what
     * Undo would have stopped goes ahead.
     */
    fun onMessageClosed(message: AppMessage, acted: Boolean)

    fun onMessageShown()
}
