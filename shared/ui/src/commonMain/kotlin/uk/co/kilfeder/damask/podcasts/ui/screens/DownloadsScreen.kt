package uk.co.kilfeder.damask.podcasts.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import org.jetbrains.compose.resources.StringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import uk.co.kilfeder.damask.podcasts.ui.components.ConfirmDialog
import uk.co.kilfeder.damask.podcasts.ui.components.IconLabel
import uk.co.kilfeder.damask.podcasts.ui.components.KeepButton
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph
import uk.co.kilfeder.damask.podcasts.presentation.downloads.DownloadsUiState
import uk.co.kilfeder.damask.podcasts.presentation.downloads.DownloadsViewModel
import uk.co.kilfeder.damask.podcasts.presentation.downloads.StorageUi
import uk.co.kilfeder.damask.podcasts.presentation.episodes.EpisodeId
import uk.co.kilfeder.damask.podcasts.presentation.episodes.EpisodeRowUi
import uk.co.kilfeder.damask.podcasts.presentation.episodes.key
import uk.co.kilfeder.damask.podcasts.ui.components.EpisodeRow
import uk.co.kilfeder.damask.podcasts.ui.resources.Res
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_auto_of
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_auto_used
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_cancel
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_change_limit
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_clear_all
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_clear_auto
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_clear_auto_off
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_clear_auto_off_confirm
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_clear_auto_off_note
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_clear_auto_off_title
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_clear_auto_title
import uk.co.kilfeder.damask.podcasts.ui.resources.manage_delete
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_clear_body
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_clear_title
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_delete
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_delete_all
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_empty
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_downloaded
import uk.co.kilfeder.damask.podcasts.ui.resources.in_progress
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_section_temporary
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_settings
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_storage_chosen
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_storage_free
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_storage_temporary
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_temporary_body
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_title
import uk.co.kilfeder.damask.podcasts.ui.theme.DamaskTextStyles
import uk.co.kilfeder.damask.podcasts.ui.theme.Sizes
import uk.co.kilfeder.damask.podcasts.ui.theme.Spacing

/** What the Downloads list's rows and card do. */
private class DownloadsActions(
    val onCancel: (EpisodeId) -> Unit,
    val onDelete: (EpisodeId) -> Unit,
    val onKeep: (EpisodeId) -> Unit,
    val onClearTemporary: () -> Unit,
    val onDeleteAll: () -> Unit,
    val onClearAuto: () -> Unit,
    val onSettings: () -> Unit,
    val onOpenEpisode: (EpisodeId) -> Unit,
)

/**
 * Settings › Downloads (spec › Storage › The Downloads list): the storage card, then In progress,
 * Downloaded and Temporary copies. It's for managing storage, so rows have no play buttons.
 */
@Composable
internal fun DownloadsScreen(
    graph: AppGraph,
    onSettings: () -> Unit,
    onOpenEpisode: (EpisodeId) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DownloadsViewModel = viewModel { graph.downloadsViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val actions = DownloadsActions(
        onCancel = viewModel::onCancel,
        onDelete = viewModel::onDelete,
        onKeep = viewModel::onKeep,
        onClearTemporary = viewModel::onClearTemporary,
        onDeleteAll = viewModel::onDeleteAll,
        onClearAuto = viewModel::onClearAuto,
        onSettings = onSettings,
        onOpenEpisode = onOpenEpisode,
    )
    Loadable(state.loading, modifier) { DownloadsContent(state, actions) }
}

@Composable
private fun DownloadsContent(state: DownloadsUiState, actions: DownloadsActions, modifier: Modifier = Modifier) {
    var confirming by remember { mutableStateOf<Clearing?>(null) }
    LazyColumn(modifier) {
        state.storage?.let { storage ->
            item(key = "storage") {
                StorageCard(
                    storage = storage,
                    clearTurnsOff = state.clearAuto?.let { state.autoDownloadOn },
                    onSettings = actions.onSettings,
                    onClear = { confirming = Clearing.AUTO },
                )
            }
        }
        rows("progress", Res.string.in_progress, state.inProgress, actions.onOpenEpisode) { row ->
            EndButton(Icons.Rounded.Close, stringResource(Res.string.dl_cancel)) { actions.onCancel(row.id) }
        }
        val deleteAll: @Composable () -> Unit = {
            TextButton(onClick = { confirming = Clearing.ALL }) {
                Text(stringResource(Res.string.dl_delete_all), color = MaterialTheme.colorScheme.error)
            }
        }
        rows("downloaded", Res.string.dl_downloaded, state.downloaded, actions.onOpenEpisode, deleteAll) { row ->
            EndButton(Icons.Rounded.Delete, stringResource(Res.string.dl_delete)) { actions.onDelete(row.id) }
        }
        if (state.temporary.isNotEmpty()) {
            sectionHeader("temporary", Res.string.dl_section_temporary, Res.string.dl_temporary_body) {
                TextButton(onClick = actions.onClearTemporary) { Text(stringResource(Res.string.dl_clear_all)) }
            }
            items(state.temporary, key = { "temporary-${it.id.key}" }) { row ->
                EpisodeRow(row, playing = false, onClick = { actions.onOpenEpisode(row.id) }, onPlayPause = {}, end = {
                    KeepButton(onClick = { actions.onKeep(row.id) })
                })
            }
        }
        if (state.inProgress.isEmpty() && state.downloaded.isEmpty() && state.temporary.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    icon = Icons.Rounded.DownloadForOffline,
                    title = stringResource(Res.string.dl_title),
                    body = stringResource(Res.string.dl_empty),
                )
            }
        }
        item(key = "settings") {
            TextButton(onClick = actions.onSettings, modifier = Modifier.padding(Spacing.Space2)) {
                IconLabel(Icons.Rounded.Tune, stringResource(Res.string.dl_settings))
            }
        }
    }
    confirming?.let { clearing -> ClearDialog(clearing, state, actions, onDone = { confirming = null }) }
}

/** Which clear is asking: Delete all beside Downloaded, or the storage card's auto downloads. */
private enum class Clearing { ALL, AUTO }

private fun LazyListScope.rows(
    key: String,
    title: StringResource,
    rows: List<EpisodeRowUi>,
    onOpen: (EpisodeId) -> Unit,
    action: (@Composable () -> Unit)? = null,
    end: @Composable (EpisodeRowUi) -> Unit,
) {
    if (rows.isEmpty()) return
    sectionHeader(key, title, action = action)
    items(rows, key = { "$key-${it.id.key}" }) { row ->
        EpisodeRow(row, playing = false, onClick = { onOpen(row.id) }, onPlayPause = {}, end = { end(row) })
    }
}

@Composable
private fun EndButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(icon, contentDescription = label) }
}

/**
 * "Auto downloads 640 MB of 1 GB", a bar, and what's outside the allowance: what you chose,
 * temporary copies, and what's free. Change limit opens Download settings. The clear (in red)
 * asks first; [clearTurnsOff] is null when auto download has nothing to clear, and true when
 * clearing also turns it off ("Turn off and clear").
 */
@Composable
private fun StorageCard(
    storage: StorageUi,
    clearTurnsOff: Boolean?,
    onSettings: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = modifier.fillMaxWidth().padding(horizontal = Spacing.Space4, vertical = Spacing.Space2),
    ) {
        Column(Modifier.padding(Spacing.Space4), verticalArrangement = Arrangement.spacedBy(Spacing.Space2)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = stringResource(Res.string.dl_auto_used),
                    style = DamaskTextStyles.Title,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(Res.string.dl_auto_of, storage.autoUsed, storage.autoLimit),
                    style = DamaskTextStyles.BodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            LinearProgressIndicator(
                progress = { storage.autoFraction },
                modifier = Modifier.fillMaxWidth().height(Sizes.StorageBarHeight),
                drawStopIndicator = {},
            )
            Text(
                text = storageLine(storage),
                style = DamaskTextStyles.BodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Space2)) {
                OutlinedButton(onClick = onSettings) { Text(stringResource(Res.string.dl_change_limit)) }
                if (clearTurnsOff != null) {
                    TextButton(onClick = onClear) {
                        val label = if (clearTurnsOff) Res.string.dl_clear_auto_off else Res.string.dl_clear_auto
                        Text(stringResource(label), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

/** "Plus 580 MB you chose. Plus 220 MB of temporary copies. 6.4 GB free on this device." */
@Composable
private fun storageLine(storage: StorageUi): String = listOfNotNull(
    storage.chosen?.let { stringResource(Res.string.dl_storage_chosen, it) },
    storage.temporary?.let { stringResource(Res.string.dl_storage_temporary, it) },
    stringResource(Res.string.dl_storage_free, storage.free),
).joinToString(" ")

/**
 * Asks before a clear: says what it frees and that your place in each is kept, and, when it
 * turns auto download off, that it stays off. [onDone] closes it, either way.
 */
@Composable
private fun ClearDialog(clearing: Clearing, state: DownloadsUiState, actions: DownloadsActions, onDone: () -> Unit) {
    val freed = (if (clearing == Clearing.ALL) state.deleteAll else state.clearAuto) ?: return
    val turnsOff = clearing == Clearing.AUTO && state.autoDownloadOn
    val frees = pluralStringResource(Res.plurals.dl_clear_body, freed.count, freed.count, freed.size)
    val (title, confirm) = when {
        clearing == Clearing.ALL -> Res.string.dl_clear_title to Res.string.dl_delete_all
        turnsOff -> Res.string.dl_clear_auto_off_title to Res.string.dl_clear_auto_off_confirm
        else -> Res.string.dl_clear_auto_title to Res.string.manage_delete
    }
    ConfirmDialog(
        title = stringResource(title),
        body = if (turnsOff) "$frees ${stringResource(Res.string.dl_clear_auto_off_note)}" else frees,
        confirm = stringResource(confirm),
        onConfirm = {
            onDone()
            if (clearing == Clearing.ALL) actions.onDeleteAll() else actions.onClearAuto()
        },
        onDismiss = onDone,
    )
}
