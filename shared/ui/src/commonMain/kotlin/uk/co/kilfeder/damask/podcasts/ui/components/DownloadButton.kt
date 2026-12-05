package uk.co.kilfeder.damask.podcasts.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.HistoryToggleOff
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SyncProblem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import uk.co.kilfeder.damask.podcasts.presentation.downloads.DownloadKind
import uk.co.kilfeder.damask.podcasts.presentation.downloads.DownloadUi
import uk.co.kilfeder.damask.podcasts.presentation.downloads.EpisodeDownloadActions
import uk.co.kilfeder.damask.podcasts.ui.resources.Res
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_cancel
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_download
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_downloaded
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_keep
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_delete
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_retry
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_use_mobile
import uk.co.kilfeder.damask.podcasts.ui.theme.Sizes

/**
 * An episode's download button (spec › Storage › Downloading). What it shows and does follows the
 * state: download; a stop square in a filling ring (cancels); an hourglass (waiting for Wi-Fi: go
 * ahead on mobile data); Keep, labelled, for a temporary copy; the tick (a menu with Remove
 * download); the failed mark (try again). Nothing where the episode can't be downloaded.
 */
@Composable
internal fun DownloadButton(download: DownloadUi, actions: EpisodeDownloadActions, modifier: Modifier = Modifier) {
    when (download.kind) {
        DownloadKind.UNAVAILABLE -> Unit
        DownloadKind.NONE ->
            PlainDownloadButton(Icons.Rounded.Download, Res.string.dl_download, actions::onDownloadButton, modifier)
        DownloadKind.TEMPORARY -> OutlinedButton(onClick = actions::onKeep, modifier = modifier) {
            Icon(Icons.Rounded.HistoryToggleOff, contentDescription = null)
            Text(stringResource(Res.string.dl_keep))
        }
        DownloadKind.DOWNLOADING -> IconButton(onClick = actions::onDownloadButton, modifier = modifier) {
            Box(contentAlignment = Alignment.Center) {
                ProgressRing(download.progress ?: 0f, Sizes.Icon, MaterialTheme.colorScheme.primary)
                Icon(
                    imageVector = Icons.Rounded.Stop,
                    contentDescription = stringResource(Res.string.dl_cancel),
                    modifier = Modifier.size(Sizes.DownloadStopIcon),
                )
            }
        }
        DownloadKind.WAITING_FOR_WIFI -> PlainDownloadButton(
            Icons.Rounded.HourglassEmpty,
            Res.string.dl_use_mobile,
            actions::onDownloadButton,
            modifier,
        )
        DownloadKind.QUEUED, DownloadKind.WAITING_FOR_SPACE ->
            PlainDownloadButton(Icons.Rounded.HourglassEmpty, Res.string.dl_cancel, actions::onDownloadButton, modifier)
        DownloadKind.FAILED ->
            PlainDownloadButton(Icons.Rounded.SyncProblem, Res.string.dl_retry, actions::onDownloadButton, modifier)
        DownloadKind.DOWNLOADED -> DownloadedButton(actions::onRemoveDownload, modifier)
    }
}

@Composable
private fun PlainDownloadButton(
    icon: ImageVector,
    label: StringResource,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(icon, contentDescription = stringResource(label))
    }
}

/** The tick, in primary; tapping it offers Remove download (in red), so it's never one tap. */
@Composable
private fun DownloadedButton(onRemove: () -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        IconButton(onClick = { open = true }) {
            Icon(
                imageVector = Icons.Rounded.DownloadDone,
                contentDescription = stringResource(Res.string.dl_downloaded),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.dl_delete), color = MaterialTheme.colorScheme.error) },
                onClick = {
                    open = false
                    onRemove()
                },
            )
        }
    }
}
