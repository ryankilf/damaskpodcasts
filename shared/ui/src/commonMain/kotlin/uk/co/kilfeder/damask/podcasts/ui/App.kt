package uk.co.kilfeder.damask.podcasts.ui

import uk.co.kilfeder.damask.podcasts.presentation.settings.AutoplayIntents
import uk.co.kilfeder.damask.podcasts.presentation.navigation.Tab
import uk.co.kilfeder.damask.podcasts.presentation.app.AppIntents
import uk.co.kilfeder.damask.podcasts.presentation.app.AppNavigation
import uk.co.kilfeder.damask.podcasts.ui.components.appIntents
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_deleted
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_stopped_asking
import uk.co.kilfeder.damask.podcasts.ui.components.MobileDataDialog
import uk.co.kilfeder.damask.podcasts.ui.components.ArtworkKeyInterceptor
import coil3.network.DeDupeConcurrentRequestStrategy
import coil3.annotation.ExperimentalCoilApi
import uk.co.kilfeder.damask.podcasts.presentation.app.ThemeMode
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import uk.co.kilfeder.damask.podcasts.ui.components.LocalVideoSurface
import uk.co.kilfeder.damask.podcasts.ui.components.VideoSurface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import uk.co.kilfeder.damask.podcasts.ui.components.LocalShowMessage
import uk.co.kilfeder.damask.podcasts.ui.components.RowPlayer
import uk.co.kilfeder.damask.podcasts.ui.components.MiniPlayerSlot
import uk.co.kilfeder.damask.podcasts.presentation.playback.MiniPlayerViewModel
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.crossfade
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import uk.co.kilfeder.damask.podcasts.ui.resources.show_unsubscribed
import uk.co.kilfeder.damask.podcasts.ui.resources.show_unsubscribed_untitled
import uk.co.kilfeder.damask.podcasts.ui.resources.undo
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph
import uk.co.kilfeder.damask.podcasts.presentation.app.AppMessage
import uk.co.kilfeder.damask.podcasts.ui.resources.cast_resume_here
import uk.co.kilfeder.damask.podcasts.ui.resources.cast_stopped
import uk.co.kilfeder.damask.podcasts.presentation.app.AppUiState
import uk.co.kilfeder.damask.podcasts.presentation.app.AppViewModel
import uk.co.kilfeder.damask.podcasts.presentation.app.Stage
import uk.co.kilfeder.damask.podcasts.presentation.episodes.EpisodeId
import uk.co.kilfeder.damask.podcasts.presentation.navigation.Destination
import uk.co.kilfeder.damask.podcasts.ui.resources.Res
import uk.co.kilfeder.damask.podcasts.ui.resources.shows_added
import uk.co.kilfeder.damask.podcasts.ui.screens.Loading
import uk.co.kilfeder.damask.podcasts.ui.theme.DamaskTheme

/**
 * The whole app. Each platform entry point creates one [AppGraph] and passes it here. [onReady]
 * fires once the first real frame is ready (Android holds its splash screen until then).
 * [videoSurface] is the platform's video picture, where it can show video podcasts.
 */
@OptIn(ExperimentalCoilApi::class)
@Composable
fun App(
    graph: AppGraph,
    modifier: Modifier = Modifier,
    onReady: () -> Unit = {},
    videoSurface: VideoSurface? = null,
    viewModel: AppViewModel = viewModel { graph.appViewModel() },
    miniPlayerViewModel: MiniPlayerViewModel = viewModel { graph.miniPlayerViewModel() },
) {
    setSingletonImageLoaderFactory { context ->
        ImageLoader.Builder(context)
            // One network request per image, however many rows ask for it at once: the rest wait,
            // then read it from the disk cache. (A show's cover sits behind every episode row on its
            // page while their own art loads, and they all ask at the same moment.)
            // And one download per picture, however many addresses a host publishes it at.
            .components {
                add(ArtworkKeyInterceptor)
                add(KtorNetworkFetcherFactory(graph.imageHttpClient, DeDupeConcurrentRequestStrategy()))
            }
            // Artwork fades in everywhere once it arrives (not for memory-cache hits, which are instant).
            .crossfade(true)
            .build()
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Not read here: only the mini-player redraws as the episode plays.
    val miniPlayerState = miniPlayerViewModel.uiState.collectAsStateWithLifecycle()
    val miniPlayer = remember(miniPlayerState, miniPlayerViewModel) {
        MiniPlayerSlot({ miniPlayerState.value.player }, miniPlayerViewModel::onPlayPause)
    }
    val dark = when (state.themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.AUTOMATIC -> isSystemInDarkTheme()
    }
    DamaskTheme(darkTheme = dark, useWallpaperColours = state.useWallpaperColours) {
        CompositionLocalProvider(LocalVideoSurface provides videoSurface) {
        Surface(modifier.fillMaxSize()) {
            val ready by rememberUpdatedState(onReady)
            // The platform splash (Android) waits for this: the first frame with the app's state.
            LaunchedEffect(state.stage) { if (state.stage == Stage.MAIN) ready() }
            when (state.stage) {
                Stage.LOADING -> Loading()
                Stage.MAIN -> Shell(
                    state = state,
                    graph = graph,
                    intents = appIntents(viewModel),
                    miniPlayer = miniPlayer,
                )
            }
        }
        }
    }
}

/**
 * Navigation and panes for every window width (spec › Tablets and window sizes): bottom tabs on
 * phones, a rail from [WidthClass.MEDIUM], and two panes from [WidthClass.EXPANDED].
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
private fun Shell(
    state: AppUiState,
    graph: AppGraph,
    intents: AppIntents,
    miniPlayer: MiniPlayerSlot,
    modifier: Modifier = Modifier,
) {
    val top = state.nav.top
    val snackbars = remember { SnackbarHostState() }
    ShowMessages(state.message, snackbars, intents)
    state.mobileDataPrompt?.let { MobileDataDialog(it, intents) }
    BackHandler(enabled = top != null) { intents.onBack() }
    val scope = rememberCoroutineScope()
    val showMessage: (String) -> Unit = remember(snackbars, scope) {
        { text -> scope.launch { snackbars.showSnackbar(text) } }
    }
    CompositionLocalProvider(LocalShowMessage provides showMessage) {
        ShellLayout(state, graph, intents, miniPlayer, snackbars, modifier)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShellLayout(
    state: AppUiState,
    graph: AppGraph,
    intents: AppIntents,
    miniPlayer: MiniPlayerSlot,
    snackbars: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val top = state.nav.top
    BoxWithConstraints(modifier.fillMaxSize()) {
        val width = widthClassOf(maxWidth, maxHeight)
        val actions = ShellActions(
            navigation = intents,
            autoplay = intents,
            rowPlayer = RowPlayer(state.playing, state.playingNow, intents::onRowPlayPause, openedEpisode(state)),
            miniPlayer = miniPlayer,
        )
        Row(Modifier.fillMaxSize()) {
            val compact = width == WidthClass.COMPACT
            val onSettings = { intents.onNavigate(Destination.Settings) }
            if (!compact) TabRail(state.nav.tab, intents::onSelectTab, onSettings)
            // Two-pane layouts have no app bar: each pane has its own heading (TabletGenres artboard).
            val panes = isTwoPaneLayout(state, width)
            Scaffold(
                bottomBar = {
                    if (!panes) {
                        BottomBars(
                            miniPlayer = miniPlayer,
                            tab = state.nav.tab,
                            showTabs = compact,
                            playingShown = playingIsOnScreen(state, width),
                            onSelectTab = intents::onSelectTab,
                            onNavigate = intents::onNavigate,
                        )
                    }
                },
                snackbarHost = { SnackbarHost(snackbars) },
            ) { padding -> ShellContent(state, graph, width, actions, padding) }
        }
    }
}

@Composable
private fun ShowMessages(
    message: AppMessage?,
    snackbars: SnackbarHostState,
    intents: AppIntents,
) {
    val messageShown by rememberUpdatedState(intents::onMessageShown)
    val messageClosed by rememberUpdatedState(intents::onMessageClosed)
    // Above the return: it must stay when the message clears.
    val scope = rememberCoroutineScope()
    message ?: return
    val text = when (message) {
        is AppMessage.ShowsAdded -> pluralStringResource(Res.plurals.shows_added, message.count, message.count)
        is AppMessage.Unsubscribed -> if (message.title.isBlank()) {
            stringResource(Res.string.show_unsubscribed_untitled)
        } else {
            stringResource(Res.string.show_unsubscribed, message.title)
        }
        is AppMessage.CastStopped -> stringResource(Res.string.cast_stopped, message.at)
        is AppMessage.StoppedAskingAboutMobileData -> stringResource(Res.string.dl_stopped_asking)
        is AppMessage.DownloadsDeleted -> pluralStringResource(Res.plurals.dl_deleted, message.count, message.count)
    }
    val action = when (message) {
        is AppMessage.ShowsAdded -> null
        is AppMessage.Unsubscribed, is AppMessage.StoppedAskingAboutMobileData, is AppMessage.DownloadsDeleted ->
            stringResource(Res.string.undo)
        is AppMessage.CastStopped -> stringResource(Res.string.cast_resume_here)
    }
    LaunchedEffect(message) {
        // Shown in the shell's scope: marking it shown clears it, which ends this effect, and
        // the snackbar (with its Undo) must outlive that.
        scope.launch {
            // A message with a button stays long enough to use it.
            val duration = if (action == null) SnackbarDuration.Short else SnackbarDuration.Long
            // The snackbar's outcome is the only clock: Undo works while it shows, and anything
            // else (timed out, swiped away, or never finished) lets the change go ahead.
            var result = SnackbarResult.Dismissed
            try {
                result = snackbars.showSnackbar(text, actionLabel = action, duration = duration)
            } finally {
                messageClosed(message, result == SnackbarResult.ActionPerformed)
            }
        }
        messageShown()
    }
}

/** What the shell's screens can ask for. */
internal class ShellActions(
    navigation: AppNavigation,
    autoplay: AutoplayIntents,
    val rowPlayer: RowPlayer,
    val miniPlayer: MiniPlayerSlot,
) : AppNavigation by navigation, AutoplayIntents by autoplay {
    /** Replaces the screen on top with [destination] (a form with its result): Back skips the form. */
    fun onReplace(destination: Destination) {
        // Back then on, in one go: the screen it replaces never shows in between.
        onBack()
        onNavigate(destination)
    }

    /** Search: Discover's tab, searching for [query] if given ("Find more comedy"). */
    fun onSearch(query: String? = null) = onSelectTab(Tab.SEARCH, query)

    fun onImport() = onNavigate(Destination.Import)

    /** Storage full's Manage, wherever it shows: the Downloads list. */
    fun onManageDownloads() = onNavigate(Destination.Downloads)
}

/** The episode whose screen (or show notes) is open, for highlighting it in lists. */
private fun openedEpisode(state: AppUiState): EpisodeId? = when (val top = state.nav.top) {
    is Destination.Episode -> top.id
    is Destination.ShowNotes -> top.id
    else -> null
}
