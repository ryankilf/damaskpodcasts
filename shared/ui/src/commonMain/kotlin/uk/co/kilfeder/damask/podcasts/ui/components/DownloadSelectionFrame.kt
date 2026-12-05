package uk.co.kilfeder.damask.podcasts.ui.components

import uk.co.kilfeder.damask.podcasts.presentation.downloads.DownloadListUi
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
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
import uk.co.kilfeder.damask.podcasts.presentation.downloads.PickBy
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
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_by_episodes
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_by_hand
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_by_hand_hint
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_by_hours
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_next_episodes
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_next_hours
import uk.co.kilfeder.damask.podcasts.ui.theme.DamaskTextStyles
import uk.co.kilfeder.damask.podcasts.ui.theme.Sizes
import uk.co.kilfeder.damask.podcasts.ui.theme.Spacing

/** "Download episodes…" beside a list's heading: starts choosing episodes to download. */
@Composable
internal fun DownloadEpisodesButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(Icons.Rounded.Download, contentDescription = stringResource(Res.string.dl_menu_download_episodes))
    }
}

/**
 * A list, with the offline or storage-full banner over it ([DownloadListUi.banner]); in Download episodes
 * (spec › Storage › Downloading), one sheet docked under it: the title and close,
 * "Episodes | Hours | I'll choose", then "Next [− n +] episodes" (or how to pick by hand),
 * then how much that is against what's free, and the button.
 * It isn't modal: the list above stays tappable. Back leaves it. Not selecting, just the list.
 * Every list that offers Download episodes is framed by this.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun DownloadSelectionFrame(
    downloads: DownloadListUi,
    actions: DownloadSelecting,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onManageDownloads: () -> Unit = {},
    list: @Composable ColumnScope.(Modifier) -> Unit,
) {
    BackHandler(enabled = downloads.selecting != null) { actions.onStopSelecting() }
    Column(modifier) {
        // Above the list, not in it: a list keeps its place when an item appears above it.
        DownloadBannerBar(downloads.banner, onManageDownloads)
        list(Modifier.weight(1f))
        downloads.selecting?.let { SelectionSheet(it, actions, subtitle) }
    }
}

@Composable
private fun SelectionSheet(selecting: DownloadSelectionUi, actions: DownloadSelecting, subtitle: String?) {
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Space2),
        modifier = Modifier
            .fillMaxWidth()
            .sheetSurface(MaterialTheme.colorScheme.surfaceContainer)
            .padding(start = Spacing.Space4, end = Spacing.Space2, top = Spacing.Space2, bottom = Spacing.Space3),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(Res.string.dl_select_title),
                    style = DamaskTextStyles.Title,
                    modifier = Modifier.semantics { heading() },
                )
                subtitle?.let {
                    Text(it, style = DamaskTextStyles.BodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(onClick = actions::onStopSelecting) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(Res.string.dl_select_close))
            }
        }
        PickByChooser(selecting, actions, Modifier.padding(end = Spacing.Space2))
        if (selecting.by == PickBy.HAND) {
            Text(
                text = stringResource(Res.string.dl_by_hand_hint),
                style = DamaskTextStyles.Body,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.heightIn(min = Sizes.MinTouchTarget).wrapContentHeight(),
            )
        } else {
            NextStepper(selecting, actions)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Space3),
            modifier = Modifier.padding(end = Spacing.Space2),
        ) {
            Text(
                text = stringResource(Res.string.dl_select_summary, selecting.count, selecting.size, selecting.free),
                style = DamaskTextStyles.BodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Button(onClick = actions::onDownloadSelected, enabled = selecting.count > 0) {
                Text(pluralStringResource(Res.plurals.dl_select_confirm, selecting.count, selecting.count))
            }
        }
    }
}

/** "Episodes | Hours | I'll choose". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickByChooser(selecting: DownloadSelectionUi, actions: DownloadSelecting, modifier: Modifier = Modifier) {
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        PickBy.entries.forEachIndexed { i, by ->
            SegmentedButton(
                selected = by == selecting.by,
                onClick = { actions.onPickChange(selecting.next, by) },
                shape = SegmentedButtonDefaults.itemShape(i, PickBy.entries.size),
                icon = {},
            ) {
                Text(stringResource(by.label), maxLines = 1)
            }
        }
    }
}

/** "Next [− n +] episodes" (or hours): ticks the first n as it changes. */
@Composable
private fun NextStepper(selecting: DownloadSelectionUi, actions: DownloadSelecting) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Space1)) {
        Text(stringResource(Res.string.dl_next), style = DamaskTextStyles.Body)
        IconButton(
            onClick = { actions.onPickChange(selecting.next - 1, selecting.by) },
            enabled = selecting.next > 1,
        ) { Icon(Icons.Rounded.Remove, contentDescription = stringResource(Res.string.dl_fewer)) }
        Text(selecting.next.toString(), style = DamaskTextStyles.Title)
        IconButton(
            onClick = { actions.onPickChange(selecting.next + 1, selecting.by) },
            enabled = selecting.next < selecting.max,
        ) { Icon(Icons.Rounded.Add, contentDescription = stringResource(Res.string.dl_more)) }
        val unit = if (selecting.by == PickBy.HOURS) Res.plurals.dl_next_hours else Res.plurals.dl_next_episodes
        Text(pluralStringResource(unit, selecting.next), style = DamaskTextStyles.Body)
    }
}

/** A row's tap: while choosing episodes, ticks it; otherwise [open]. */
internal fun DownloadSelecting.tapOr(selecting: Boolean, id: EpisodeId, open: () -> Unit): () -> Unit =
    if (selecting) {
        { onToggleSelected(id) }
    } else {
        open
    }

/**
 * The heading's Download episodes… button, where the device can download, the screen [offers] it
 * (a show only once subscribed) and the list isn't already choosing.
 */
internal fun DownloadSelecting.headingButton(
    downloads: DownloadListUi,
    offers: Boolean = true,
): (@Composable () -> Unit)? =
    if (offers && downloads.canDownload && downloads.selecting == null) {
        { DownloadEpisodesButton(::onStartSelecting) }
    } else {
        null
    }

private val PickBy.label
    get() = when (this) {
        PickBy.EPISODES -> Res.string.dl_by_episodes
        PickBy.HOURS -> Res.string.dl_by_hours
        PickBy.HAND -> Res.string.dl_by_hand
    }

/** A list's Download episodes intents on their own, to hand down (the ViewModel stays with the screen). */
internal fun downloadSelecting(viewModel: DownloadSelecting): DownloadSelecting =
    object : DownloadSelecting by viewModel {}
