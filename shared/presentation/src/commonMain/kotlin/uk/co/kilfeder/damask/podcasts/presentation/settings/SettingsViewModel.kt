package uk.co.kilfeder.damask.podcasts.presentation.settings

import uk.co.kilfeder.damask.podcasts.presentation.app.write
import uk.co.kilfeder.damask.podcasts.presentation.app.ThemeMode
import uk.co.kilfeder.damask.podcasts.presentation.app.stateInUi
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph

data class SettingsUiState(
    val hideExplicit: Boolean = false,
    val useWallpaperColours: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.AUTOMATIC,
    val autoplay: Boolean = true,
)

class SettingsViewModel internal constructor(private val graph: AppGraph) : ViewModel() {
    val uiState: StateFlow<SettingsUiState> = graph.preferences.values
        .map { SettingsUiState(it.hideExplicit, it.useWallpaperColours, it.themeMode, it.autoplay) }
        .stateInUi(viewModelScope, SettingsUiState())

    fun onHideExplicitChanged(value: Boolean) {
        graph.write(viewModelScope) { graph.preferences.setHideExplicit(value) }
    }

    fun onAutoplayChanged(value: Boolean) {
        graph.write(viewModelScope) { graph.preferences.setAutoplay(value) }
    }

    fun onThemeModeChanged(value: ThemeMode) {
        graph.write(viewModelScope) { graph.preferences.setThemeMode(value) }
    }

    fun onUseWallpaperColoursChanged(value: Boolean) {
        graph.write(viewModelScope) { graph.preferences.setUseWallpaperColours(value) }
    }
}
