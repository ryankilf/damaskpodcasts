package uk.co.kilfeder.damask.podcasts.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.MaterialTheme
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
import uk.co.kilfeder.damask.podcasts.presentation.settings.LicenceUi
import uk.co.kilfeder.damask.podcasts.presentation.settings.LicencesViewModel
import uk.co.kilfeder.damask.podcasts.ui.components.rememberSafeIntent
import uk.co.kilfeder.damask.podcasts.ui.resources.Res
import uk.co.kilfeder.damask.podcasts.ui.resources.licences_intro
import uk.co.kilfeder.damask.podcasts.ui.resources.licences_none_body
import uk.co.kilfeder.damask.podcasts.ui.resources.licences_none_title
import uk.co.kilfeder.damask.podcasts.ui.resources.licences_open
import uk.co.kilfeder.damask.podcasts.ui.resources.row_meta
import uk.co.kilfeder.damask.podcasts.ui.theme.DamaskTextStyles
import uk.co.kilfeder.damask.podcasts.ui.theme.Sizes
import uk.co.kilfeder.damask.podcasts.ui.theme.Spacing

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
                    Text(
                        text = stringResource(Res.string.licences_intro),
                        style = DamaskTextStyles.Body,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(Spacing.Space4),
                    )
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
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Space1 / 2, Alignment.CenterVertically),
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = url != null, onClickLabel = label, role = Role.Button) { url?.let(open) }
            .heightIn(min = Sizes.RowMinHeight)
            .padding(horizontal = Spacing.Space4, vertical = Spacing.Space2),
    ) {
        Text(library.name, style = DamaskTextStyles.Body, color = MaterialTheme.colorScheme.onSurface)
        Text(
            text = stringResource(Res.string.row_meta, library.version, library.licence),
            style = DamaskTextStyles.BodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
