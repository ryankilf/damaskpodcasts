package uk.co.kilfeder.damask.podcasts.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyShortcut
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.MenuBar
import org.jetbrains.compose.resources.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph
import uk.co.kilfeder.damask.podcasts.presentation.app.AppViewModel
import uk.co.kilfeder.damask.podcasts.ui.resources.Res
import uk.co.kilfeder.damask.podcasts.ui.resources.menu_check_for_new_episodes
import uk.co.kilfeder.damask.podcasts.ui.resources.menu_library

/** Command on a Mac, Ctrl elsewhere: each system's own key for shortcuts. */
private val onMac = System.getProperty("os.name").orEmpty().startsWith("Mac")

/**
 * The desktop window's menus. Library › Check for new episodes (⌘R, or Ctrl+R) is the desktop's
 * pull down on Home, which a mouse can't do: the same refresh, and Home's spinner shows for it.
 * It asks the app's [AppViewModel], the same one the window's [App] uses.
 */
@Composable
fun FrameWindowScope.DesktopMenuBar(
    graph: AppGraph,
    viewModel: AppViewModel = viewModel { graph.appViewModel() },
) = MenuBar {
    Menu(stringResource(Res.string.menu_library)) {
        Item(
            text = stringResource(Res.string.menu_check_for_new_episodes),
            shortcut = KeyShortcut(Key.R, meta = onMac, ctrl = !onMac),
            onClick = viewModel::onRefresh,
        )
    }
}
