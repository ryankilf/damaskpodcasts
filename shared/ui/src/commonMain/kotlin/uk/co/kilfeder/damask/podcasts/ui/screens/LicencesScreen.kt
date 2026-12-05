package uk.co.kilfeder.damask.podcasts.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import org.jetbrains.compose.resources.stringResource
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph
import uk.co.kilfeder.damask.podcasts.presentation.settings.LicenceUi
import uk.co.kilfeder.damask.podcasts.presentation.settings.LicencesViewModel
import uk.co.kilfeder.damask.podcasts.ui.components.rememberSafeIntent
import uk.co.kilfeder.damask.podcasts.ui.resources.Res
import uk.co.kilfeder.damask.podcasts.ui.resources.licences_intro
import uk.co.kilfeder.damask.podcasts.ui.resources.licences_none_body
import uk.co.kilfeder.damask.podcasts.ui.resources.licences_none_title
import uk.co.kilfeder.damask.podcasts.ui.resources.licences_open
import uk.co.kilfeder.damask.podcasts.ui.resources.row_meta

/**
 * Open-source licences, from Settings: every library this build ships, with its version and
 * licence, as Licensee checked them when it was built. Tapping one opens its licence.
 */
@Composable
internal fun LicencesScreen(
    graph: AppGraph,
    modifier: Modifier = Modifier,
    viewModel: LicencesViewModel = viewModel { graph.licencesViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val open = rememberSafeIntent()
    Loadable(state.loading, modifier) {
        if (state.libraries.isEmpty()) {
            EmptyState(
                icon = Icons.Rounded.Info,
                title = stringResource(Res.string.licences_none_title),
                body = stringResource(Res.string.licences_none_body),
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                item {
                    EmptyMessage(stringResource(Res.string.licences_intro))
                }
                items(state.libraries, key = { "${it.name}:${it.version}" }) { LicenceRow(it, open) }
            }
        }
    }
}

@Composable
private fun LicenceRow(library: LicenceUi, open: (String) -> Unit, modifier: Modifier = Modifier) {
    val url = library.url
    val label = stringResource(Res.string.licences_open, library.name)
    SettingRow(
        icon = null,
        title = library.name,
        body = stringResource(Res.string.row_meta, library.version, library.licence),
        modifier = modifier.clickable(enabled = url != null, onClickLabel = label, role = Role.Button) {
            url?.let(open)
        },
        iconSpace = false,
    )
}
