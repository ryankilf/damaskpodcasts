package uk.co.kilfeder.damask.podcasts.presentation.app

import uk.co.kilfeder.damask.podcasts.presentation.settings.AutoplaySetting
import uk.co.kilfeder.damask.podcasts.presentation.settings.AutoplayIntents
import uk.co.kilfeder.damask.podcasts.presentation.downloads.MobileDataAnswers
import uk.co.kilfeder.damask.podcasts.presentation.downloads.MobileDataPromptUi
import uk.co.kilfeder.damask.podcasts.presentation.downloads.DownloadEvent
import uk.co.kilfeder.damask.podcasts.presentation.app.stateInUi
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uk.co.kilfeder.damask.podcasts.core.model.ShowId
import uk.co.kilfeder.damask.podcasts.presentation.format.Formats
import uk.co.kilfeder.damask.podcasts.presentation.playback.CastTarget
import uk.co.kilfeder.damask.podcasts.presentation.episodes.EpisodeId
import uk.co.kilfeder.damask.podcasts.presentation.navigation.Destination
import uk.co.kilfeder.damask.podcasts.presentation.playback.PlaySource
import uk.co.kilfeder.damask.podcasts.presentation.playback.toContext
import uk.co.kilfeder.damask.podcasts.presentation.navigation.NavState
import uk.co.kilfeder.damask.podcasts.presentation.navigation.Tab

/** Which part of the app is showing. */
enum class Stage {
    LOADING,
    MAIN,
}

/** One-off messages the UI shows once (as a snackbar) and then reports shown. */
sealed interface AppMessage {
    data class ShowsAdded(val count: Int) : AppMessage

    /** Offers Undo ([AppViewModel.onMessageClosed]). [title] is blank for a show never read. */
    data class Unsubscribed(val showId: String, val title: String) : AppMessage

    /**
     * Casting ended (the speaker dropped off, or it was stopped): paused here at [at] ("22:06"),
     * never playing out loud. Offers "Resume here" ([AppViewModel.onMessageClosed]).
     */
    data class CastStopped(val at: String) : AppMessage

    /** "We won't ask about mobile data again…", with Undo (asks again, pausing what started). */
    data class StoppedAskingAboutMobileData internal constructor(internal val event: DownloadEvent.StoppedAsking) :
        AppMessage

    /** Downloads deleted from the Downloads list, with Undo. */
    data class DownloadsDeleted internal constructor(val count: Int, internal val event: DownloadEvent.Deleted) :
        AppMessage
}

data class AppUiState(
    val stage: Stage = Stage.LOADING,
    val nav: NavState = NavState(),
    val useWallpaperColours: Boolean = false,
    /** Light, dark, or follow the system. */
    val themeMode: ThemeMode = ThemeMode.AUTOMATIC,
    /** Show once, then call [AppViewModel.onMessageShown]. */
    val message: AppMessage? = null,
    /** The episode loaded in the player, if any (wide layouts show it in a pane). */
    val playing: EpisodeId? = null,
    /** It's playing rather than paused (rows show pause for it). */
    val playingNow: Boolean = false,
    /** Where the audio is going when it isn't this device (a Chromecast), for the cast button. */
    val cast: CastTarget? = null,
    /** The Autoplay setting, for its switch in Now Playing's top bar. */
    val autoplay: Boolean = true,
    /** "You're on mobile data": the dialog, while a download waits on the answer. */
    val mobileDataPrompt: MobileDataPromptUi? = null,
)

/** Top-level state: navigation and appearance. Every launch opens on Home. */
class AppViewModel internal constructor(private val graph: AppGraph) :
    ViewModel(),
    AppIntents,
    MobileDataAnswers by graph.downloadRequests,
    AutoplayIntents by AutoplaySetting(graph),
    RefreshIntents by RefreshIntents(graph.feedRefreshes::refresh) {
    private val nav = MutableStateFlow(NavState())
    private val message = MutableStateFlow<AppMessage?>(null)

    val uiState: StateFlow<AppUiState> = combine(
        graph.preferences.values,
        nav,
        message,
        graph.playback.state.map { it?.id to (it?.isPlaying == true) }.distinctUntilChanged(),
        combine(graph.playback.castTarget, graph.downloadRequests.prompt, ::Pair),
    ) { settings, nav, message, (playing, playingNow), (cast, prompt) ->
        AppUiState(
            stage = Stage.MAIN,
            nav = nav,
            useWallpaperColours = settings.useWallpaperColours,
            themeMode = settings.themeMode,
            message = message,
            playing = playing,
            playingNow = playingNow,
            cast = cast,
            autoplay = settings.autoplay,
            mobileDataPrompt = prompt,
        )
    }.stateInUi(viewModelScope, AppUiState())

    init {
        viewModelScope.launch {
            // Now Playing follows playback when it moves on by itself, if it was showing the one
            // that was playing (keeping where it was opened from, for its Play button).
            graph.playback.movedOn.collect { moved -> nav.update { it.follow(moved.from, moved.to) } }
        }
        viewModelScope.launch {
            graph.playback.castEnded.collect { message.value = AppMessage.CastStopped(Formats.clock(it)) }
        }
        viewModelScope.launch {
            graph.downloadRequests.events.collect { event ->
                message.value = when (event) {
                    is DownloadEvent.StoppedAsking -> AppMessage.StoppedAskingAboutMobileData(event)
                    is DownloadEvent.Deleted -> AppMessage.DownloadsDeleted(event.keys.size, event)
                }
            }
        }
    }

    override fun onSelectTab(tab: Tab, discoverQuery: String?) = nav.update { it.select(tab, discoverQuery) }

    /** An import finished: go to Home, where the new shows are, and say how many were added. */
    override fun onImportFinished(count: Int) {
        nav.value = NavState(tab = Tab.HOME)
        message.value = AppMessage.ShowsAdded(count)
    }

    override fun onMessageShown() {
        message.value = null
    }

    override fun onNavigate(destination: Destination) = nav.update { it.push(destination) }

    /**
     * Tapping an episode opens its screen; it doesn't play (spec › Screens). Play buttons play in
     * place without opening anything ([onRowPlayPause]). Another episode already open is replaced.
     */
    override fun onOpenEpisode(id: EpisodeId, source: PlaySource?) =
        nav.update { it.replaceTop(Destination.Episode(id, source)) }

    /** A row's own play button: pauses or resumes the playing episode, or plays this one, in place. */
    override fun onRowPlayPause(id: EpisodeId, source: PlaySource) {
        graph.playback.playOrToggle(id, source.toContext())
    }

    /**
     * Opens a show's page in Shows, from anywhere (an episode's screen, Discover), so the
     * navigation follows; in Shows, one already open beside the list is replaced.
     */
    override fun onOpenShow(showId: String) = nav.update { it.openIn(Tab.SHOWS, Destination.Show(showId)) }

    /** Opens a genre's queue in Genres, from anywhere; in Genres, one already open is replaced. */
    override fun onOpenGenre(categoryId: String) =
        nav.update { it.openIn(Tab.GENRES, Destination.GenreQueue(categoryId)) }

    /**
     * From the show page's menu: unsubscribes, leaves the page, and offers Undo. The show stays
     * in Played; its episodes leave every queue.
     */
    override fun onUnsubscribe(showId: String, title: String) {
        graph.write(viewModelScope) { graph.shows.setSubscribed(ShowId(showId), false) }
        if (nav.value.top == Destination.Show(showId)) onBack()
        message.value = AppMessage.Unsubscribed(showId, title)
    }

    /**
     * A snackbar closed. Its button: Undo after unsubscribing (subscribes again), after deleting
     * downloads, or after "we won't ask again"; or "Resume here" after casting stopped (plays on
     * this device from where it paused). Closed without it, a delete waiting on Undo goes ahead.
     */
    override fun onMessageClosed(message: AppMessage, acted: Boolean) {
        if (!acted) {
            if (message is AppMessage.DownloadsDeleted) graph.downloadRequests.finishDelete(message.event)
            return
        }
        when (message) {
            is AppMessage.Unsubscribed ->
                graph.write(viewModelScope) { graph.shows.setSubscribed(ShowId(message.showId), true) }
            // "Resume here": playing the loaded episode carries on where it is.
            is AppMessage.CastStopped -> graph.playback.state.value?.let { graph.playback.play(it.id, context = null) }
            is AppMessage.StoppedAskingAboutMobileData -> graph.downloadRequests.undoStoppedAsking(message.event)
            is AppMessage.DownloadsDeleted -> graph.downloadRequests.undoDelete(message.event)
            is AppMessage.ShowsAdded -> Unit
        }
    }

    /** Returns false when there was nothing to go back to, so the platform can handle back. */
    override fun onBack(): Boolean {
        val popped = nav.value.pop() ?: return false
        nav.value = popped
        return true
    }
}
