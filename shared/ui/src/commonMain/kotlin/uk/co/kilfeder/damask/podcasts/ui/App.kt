package uk.co.kilfeder.damask.podcasts.ui

import uk.co.kilfeder.damask.podcasts.presentation.settings.AutoplayIntents
import uk.co.kilfeder.damask.podcasts.presentation.navigation.Tab
import uk.co.kilfeder.damask.podcasts.presentation.app.AppIntents
import uk.co.kilfeder.damask.podcasts.presentation.app.AppNavigation
import uk.co.kilfeder.damask.podcasts.ui.components.appIntents
import uk.co.kilfeder.damask.podcasts.ui.components.MobileDataDialog
import uk.co.kilfeder.damask.podcasts.ui.components.DamaskImageLoader
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import uk.co.kilfeder.damask.podcasts.ui.components.LocalVideoSurface
import uk.co.kilfeder.damask.podcasts.ui.components.VideoSurface
import androidx.compose.runtime.CompositionLocalProvider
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
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph
import uk.co.kilfeder.damask.podcasts.presentation.app.AppUiState
import uk.co.kilfeder.damask.podcasts.presentation.app.AppViewModel
import uk.co.kilfeder.damask.podcasts.presentation.app.Stage
import uk.co.kilfeder.damask.podcasts.presentation.navigation.Destination
import uk.co.kilfeder.damask.podcasts.ui.screens.Loading
import uk.co.kilfeder.damask.podcasts.ui.theme.DamaskTheme

/**
 * The whole app. Each platform entry point creates one [AppGraph] and passes it here. [onReady]
 * fires once the first real frame is ready (Android holds its splash screen until then).
 * [videoSurface] is the platform's video picture, where it can show video podcasts.
 */
@Composable
fun App(
    graph: AppGraph,
    modifier: Modifier = Modifier,
    onReady: () -> Unit = {},
    videoSurface: VideoSurface? = null,
    viewModel: AppViewModel = viewModel { graph.appViewModel() },
    miniPlayerViewModel: MiniPlayerViewModel = viewModel { graph.miniPlayerViewModel() },
) {
    DamaskImageLoader(graph.imageHttpClient)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Not read here: only the mini-player redraws as the episode plays.
    val miniPlayerState = miniPlayerViewModel.uiState.collectAsStateWithLifecycle()
    val miniPlayer = remember(miniPlayerState, miniPlayerViewModel) {
        MiniPlayerSlot({ miniPlayerState.value.player }, miniPlayerViewModel::onPlayPause)
    }
    DamaskTheme(state.themeMode, useWallpaperColours = state.useWallpaperColours) {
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
    CompositionLocalProvider(LocalShowMessage provides rememberShowMessage(snackbars)) {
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
            rowPlayer = RowPlayer(state.playing, state.playingNow, intents::onRowPlayPause, state.nav.openedEpisode),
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

