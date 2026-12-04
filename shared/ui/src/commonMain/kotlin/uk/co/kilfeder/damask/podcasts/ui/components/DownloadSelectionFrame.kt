package uk.co.kilfeder.damask.podcasts.ui.components

import uk.co.kilfeder.damask.podcasts.presentation.downloads.DownloadBanner
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import uk.co.kilfeder.damask.podcasts.presentation.downloads.DownloadSelecting
import uk.co.kilfeder.damask.podcasts.presentation.downloads.DownloadSelectionUi
import uk.co.kilfeder.damask.podcasts.presentation.downloads.NextUnit
import uk.co.kilfeder.damask.podcasts.presentation.episodes.EpisodeId
import uk.co.kilfeder.damask.podcasts.ui.resources.Res
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_fewer
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_menu_download_episodes
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_more
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_next
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_select_close
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_select_confirm
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_select_summary
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_select_title
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_unit_episodes
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_unit_hours
import uk.co.kilfeder.damask.podcasts.ui.theme.DamaskTextStyles
import uk.co.kilfeder.damask.podcasts.ui.theme.Spacing

/** "Download episodes…" beside a list's heading: starts choosing episodes to download. */
@Composable
internal fun DownloadEpisodesButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(Icons.Rounded.Download, contentDescription = stringResource(Res.string.dl_menu_download_episodes))
    }
}

/**
 * A list, with the offline or storage-full banner over it ([banner]); in Download episodes
 * (spec › Storage › Downloading), above it close, the title and
 * "Next [− n +] episodes | hours"; below it, how much that is against what's free, and the button.
 * Back leaves it. With [selecting] null, just the list.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun DownloadSelectionFrame(
    selecting: DownloadSelectionUi?,
    actions: DownloadSelecting,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    banner: DownloadBanner? = null,
    onManageDownloads: () -> Unit = {},
    list: @Composable ColumnScope.(Modifier) -> Unit,
) {
    BackHandler(enabled = selecting != null) { actions.onStopSelecting() }
    Column(modifier) {
        // Above the list, not in it: a list keeps its place when an item appears above it.
        DownloadBannerBar(banner, onManageDownloads)
        selecting?.let { SelectionHeader(it, actions, subtitle) }
        list(Modifier.weight(1f))
        selecting?.let { SelectionFooter(it, actions::onDownloadSelected) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectionHeader(selecting: DownloadSelectionUi, actions: DownloadSelecting, subtitle: String?) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(bottom = Spacing.Space2)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = actions::onStopSelecting) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(Res.string.dl_select_close))
                }
                Column {
                    Text(
                        text = stringResource(Res.string.dl_select_title),
                        style = DamaskTextStyles.Title,
                        modifier = Modifier.semantics { heading() },
                    )
                    subtitle?.let {
                        Text(it, style = DamaskTextStyles.BodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.Space1),
                modifier = Modifier.padding(horizontal = Spacing.Space4),
            ) {
                Text(stringResource(Res.string.dl_next), style = DamaskTextStyles.Body)
                IconButton(
                    onClick = { actions.onNextChange(selecting.next - 1, selecting.unit) },
                    enabled = selecting.next > 1,
                ) { Icon(Icons.Rounded.Remove, contentDescription = stringResource(Res.string.dl_fewer)) }
                Text(selecting.next.toString(), style = DamaskTextStyles.Title)
                IconButton(
                    onClick = { actions.onNextChange(selecting.next + 1, selecting.unit) },
                    enabled = selecting.next < selecting.max,
                ) { Icon(Icons.Rounded.Add, contentDescription = stringResource(Res.string.dl_more)) }
                SingleChoiceSegmentedButtonRow(Modifier.weight(1f)) {
                    NextUnit.entries.forEachIndexed { i, unit ->
                        SegmentedButton(
                            selected = unit == selecting.unit,
                            onClick = { actions.onNextChange(selecting.next, unit) },
                            shape = SegmentedButtonDefaults.itemShape(i, NextUnit.entries.size),
                            icon = {},
                        ) {
                            Text(stringResource(unit.label))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectionFooter(selecting: DownloadSelectionUi, onConfirm: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Space3),
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Space4, vertical = Spacing.Space2),
        ) {
            Text(
                text = stringResource(Res.string.dl_select_summary, selecting.count, selecting.size, selecting.free),
                style = DamaskTextStyles.BodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Button(onClick = onConfirm, enabled = selecting.count > 0) {
                Text(pluralStringResource(Res.plurals.dl_select_confirm, selecting.count, selecting.count))
            }
        }
    }
}

/** A row's tap: while choosing episodes, ticks it; otherwise [open]. */
internal fun DownloadSelecting.tapOr(selecting: Boolean, id: EpisodeId, open: () -> Unit): () -> Unit =
    if (selecting) {
        { onToggleSelected(id) }
    } else {
        open
    }

/** The heading's Download episodes… button, where the list [offers] it and isn't already choosing. */
internal fun DownloadSelecting.headingButton(offers: Boolean, selecting: Boolean): (@Composable () -> Unit)? =
    if (offers && !selecting) {
        { DownloadEpisodesButton(::onStartSelecting) }
    } else {
        null
    }

private val NextUnit.label
    get() = when (this) {
        NextUnit.EPISODES -> Res.string.dl_unit_episodes
        NextUnit.HOURS -> Res.string.dl_unit_hours
    }

/** A list's Download episodes intents on their own, to hand down (the ViewModel stays with the screen). */
internal fun downloadSelecting(viewModel: DownloadSelecting): DownloadSelecting =
    object : DownloadSelecting by viewModel {}
