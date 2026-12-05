package uk.co.kilfeder.damask.podcasts.ui.screens

import uk.co.kilfeder.damask.podcasts.ui.resources.settings_autoplay_body
import uk.co.kilfeder.damask.podcasts.ui.resources.settings_autoplay
import uk.co.kilfeder.damask.podcasts.ui.resources.settings_group_listening
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_settings_entry_body
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_title
import androidx.compose.material.icons.rounded.DownloadForOffline
import uk.co.kilfeder.damask.podcasts.ui.resources.row_meta
import uk.co.kilfeder.damask.podcasts.ui.resources.settings_footer_love
import uk.co.kilfeder.damask.podcasts.ui.resources.settings_footer_by
import uk.co.kilfeder.damask.podcasts.ui.resources.settings_footer_built
import uk.co.kilfeder.damask.podcasts.ui.resources.theme_damask
import uk.co.kilfeder.damask.podcasts.ui.resources.theme_your_colours
import uk.co.kilfeder.damask.podcasts.ui.resources.theme_and_colours
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.foundation.layout.BoxWithConstraints
import uk.co.kilfeder.damask.podcasts.ui.resources.settings_import_body
import uk.co.kilfeder.damask.podcasts.ui.resources.settings_group_search
import uk.co.kilfeder.damask.podcasts.ui.resources.settings_group_library
import uk.co.kilfeder.damask.podcasts.ui.resources.settings_group_appearance
import uk.co.kilfeder.damask.podcasts.ui.resources.import_subscriptions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Icon
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Info
import uk.co.kilfeder.damask.podcasts.ui.resources.settings_group_about
import uk.co.kilfeder.damask.podcasts.ui.resources.licences_title
import uk.co.kilfeder.damask.podcasts.ui.resources.settings_licences_body
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Explicit
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import org.jetbrains.compose.resources.stringResource
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph
import uk.co.kilfeder.damask.podcasts.presentation.settings.SettingsUiState
import uk.co.kilfeder.damask.podcasts.presentation.settings.SettingsViewModel
import uk.co.kilfeder.damask.podcasts.ui.resources.Res
import uk.co.kilfeder.damask.podcasts.ui.resources.settings_hide_explicit
import uk.co.kilfeder.damask.podcasts.ui.resources.settings_hide_explicit_body
import uk.co.kilfeder.damask.podcasts.ui.theme.DamaskTextStyles
import uk.co.kilfeder.damask.podcasts.ui.theme.Sizes
import uk.co.kilfeder.damask.podcasts.ui.theme.Spacing
import uk.co.kilfeder.damask.podcasts.ui.theme.supportsWallpaperColours

@Composable
internal fun SettingsScreen(
    graph: AppGraph,
    onImport: () -> Unit,
    onLicences: () -> Unit,
    onDownloads: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = viewModel { graph.settingsViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var themeOpen by remember { mutableStateOf(false) }
    SettingsContent(
        state = state,
        onHideExplicitChange = viewModel::onHideExplicitChanged,
        onAutoplayChange = viewModel::onAutoplayChanged,
        onImport = onImport,
        onLicences = onLicences,
        onDownloads = onDownloads,
        onOpenTheme = { themeOpen = true },
        modifier = modifier,
    )
    if (themeOpen) {
        ThemeSheet(
            mode = state.themeMode,
            yourColours = state.useWallpaperColours,
            onModeChange = viewModel::onThemeModeChanged,
            onYourColoursChange = viewModel::onUseWallpaperColoursChanged,
            onDismiss = { themeOpen = false },
        )
    }
}

/**
 * Settings in groups (design hand-off › Settings): Appearance (Theme and colours, a sheet),
 * Library, Listening (Autoplay), Search, About (open-source licences); then the footer, pinned to the bottom while
 * Settings fits on one screen. Account (sync, subscription) joins when that exists.
 */
@Composable
private fun SettingsContent(
    state: SettingsUiState,
    onHideExplicitChange: (Boolean) -> Unit,
    onAutoplayChange: (Boolean) -> Unit,
    onImport: () -> Unit,
    onLicences: () -> Unit,
    onDownloads: () -> Unit,
    onOpenTheme: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier) {
        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.verticalScroll(rememberScrollState()).heightIn(min = maxHeight),
        ) {
            Column {
                GroupHeading(stringResource(Res.string.settings_group_appearance))
                LinkRow(
                    icon = Icons.Rounded.Palette,
                    title = stringResource(Res.string.theme_and_colours),
                    body = themeSummary(state),
                    onClick = onOpenTheme,
                )
                GroupHeading(stringResource(Res.string.settings_group_library))
                LinkRow(
                    icon = Icons.Rounded.FileUpload,
                    title = stringResource(Res.string.import_subscriptions),
                    body = stringResource(Res.string.settings_import_body),
                    onClick = onImport,
                )
                LinkRow(
                    icon = Icons.Rounded.DownloadForOffline,
                    title = stringResource(Res.string.dl_title),
                    body = stringResource(Res.string.dl_settings_entry_body),
                    onClick = onDownloads,
                )
                GroupHeading(stringResource(Res.string.settings_group_listening))
                SwitchRow(
                    icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                    title = stringResource(Res.string.settings_autoplay),
                    body = stringResource(Res.string.settings_autoplay_body),
                    checked = state.autoplay,
                    onCheckedChange = onAutoplayChange,
                )
                GroupHeading(stringResource(Res.string.settings_group_search))
                SwitchRow(
                    icon = Icons.Rounded.Explicit,
                    title = stringResource(Res.string.settings_hide_explicit),
                    body = stringResource(Res.string.settings_hide_explicit_body),
                    checked = state.hideExplicit,
                    onCheckedChange = onHideExplicitChange,
                )
                GroupHeading(stringResource(Res.string.settings_group_about))
                LinkRow(
                    icon = Icons.Rounded.Info,
                    title = stringResource(Res.string.licences_title),
                    body = stringResource(Res.string.settings_licences_body),
                    onClick = onLicences,
                )
            }
            Footer()
        }
    }
}

/** "Automatic · Your colours" (Your colours only where the device has them). */
@Composable
private fun themeSummary(state: SettingsUiState): String {
    val mode = stringResource(state.themeMode.label)
    if (!supportsWallpaperColours) return mode
    val colours = stringResource(
        if (state.useWallpaperColours) Res.string.theme_your_colours else Res.string.theme_damask,
    )
    return stringResource(Res.string.row_meta, mode, colours)
}

/** "Built with ♥ by Damask Engineering", small, at the foot of Settings. */
@Composable
private fun Footer(modifier: Modifier = Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.Space1, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth().padding(Spacing.Space6),
    ) {
        Text(stringResource(Res.string.settings_footer_built), style = DamaskTextStyles.BodySmall, color = muted)
        Icon(
            Icons.Rounded.Favorite,
            contentDescription = stringResource(Res.string.settings_footer_love),
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(Sizes.FooterHeart),
        )
        Text(stringResource(Res.string.settings_footer_by), style = DamaskTextStyles.BodySmall, color = muted)
    }
}
