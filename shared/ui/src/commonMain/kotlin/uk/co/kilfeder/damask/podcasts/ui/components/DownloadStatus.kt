package uk.co.kilfeder.damask.podcasts.ui.components

import uk.co.kilfeder.damask.podcasts.ui.theme.Alphas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.HistoryToggleOff
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.SyncProblem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import org.jetbrains.compose.resources.stringResource
import uk.co.kilfeder.damask.podcasts.presentation.downloads.DownloadKind
import uk.co.kilfeder.damask.podcasts.presentation.downloads.DownloadUi
import uk.co.kilfeder.damask.podcasts.ui.resources.Res
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_downloaded
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_meta_downloaded
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_meta_downloading
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_failed
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_meta_queued
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_meta_space
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_meta_temporary
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_meta_wifi
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_row_downloading
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_row_temporary
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_row_waiting
import uk.co.kilfeder.damask.podcasts.ui.theme.Sizes

/**
 * A row's small download mark after its length (spec › Storage › Row states): a temporary copy's
 * clock, an hourglass while waiting, a ring filling while downloading, a tick once downloaded
 * (in primary), and the failed mark. Nothing for an episode that only streams.
 */
@Composable
internal fun DownloadMark(download: DownloadUi, tint: Color, modifier: Modifier = Modifier) {
    val kind = download.kind
    if (kind == DownloadKind.DOWNLOADING) {
        val label = stringResource(Res.string.dl_row_downloading, download.percent ?: 0)
        ProgressRing(
            fraction = download.progress ?: 0f,
            size = Sizes.RowVideoBadge,
            color = tint,
            modifier = modifier.semantics { contentDescription = label },
        )
        return
    }
    val label = when {
        kind == DownloadKind.TEMPORARY -> Res.string.dl_row_temporary
        kind.waiting -> Res.string.dl_row_waiting
        kind == DownloadKind.DOWNLOADED -> Res.string.dl_downloaded
        kind == DownloadKind.FAILED -> Res.string.dl_failed
        else -> return
    }
    Icon(
        imageVector = kind.icon ?: return,
        contentDescription = stringResource(label),
        tint = if (kind == DownloadKind.DOWNLOADED) MaterialTheme.colorScheme.primary else tint,
        modifier = modifier.size(Sizes.RowVideoBadge),
    )
}

/**
 * A download state's icon, the same in a row's mark, the episode's button and a list being
 * chosen from: download, a temporary copy's clock, an hourglass while waiting, the tick, the
 * failed mark. Downloading is a ring ([ProgressRing]); a video-only episode has none.
 */
internal val DownloadKind.icon: ImageVector?
    get() = when (this) {
        DownloadKind.NONE -> Icons.Rounded.Download
        DownloadKind.TEMPORARY -> Icons.Rounded.HistoryToggleOff
        DownloadKind.QUEUED, DownloadKind.WAITING_FOR_WIFI, DownloadKind.WAITING_FOR_SPACE ->
            Icons.Rounded.HourglassEmpty
        DownloadKind.DOWNLOADED -> DownloadedIcon
        DownloadKind.FAILED -> Icons.Rounded.SyncProblem
        DownloadKind.DOWNLOADING, DownloadKind.UNAVAILABLE -> null
    }

/** The tick: downloaded, whether as a row's mark, the button, or a row that needn't be chosen. */
internal val DownloadedIcon: ImageVector get() = Icons.Rounded.DownloadDone

/** A small ring that fills clockwise from the top, for a download's progress. */
@Composable
internal fun ProgressRing(fraction: Float, size: Dp, color: Color, modifier: Modifier = Modifier) {
    Box(contentAlignment = Alignment.Center, modifier = modifier.size(size)) {
        Canvas(Modifier.size(size)) {
            val stroke = Sizes.DownloadRingStroke.toPx()
            val inset = stroke / 2
            val arc = androidx.compose.ui.geometry.Size(this.size.width - stroke, this.size.height - stroke)
            val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
            drawArc(color.copy(alpha = Alphas.RingTrack), 0f, FULL_TURN, false, topLeft, arc, style = Stroke(stroke))
            drawArc(
                color = color,
                startAngle = START_AT_TOP,
                sweepAngle = FULL_TURN * fraction.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = topLeft,
                size = arc,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
    }
}

private const val FULL_TURN = 360f
private const val START_AT_TOP = -90f

/**
 * "Downloading · 42% of 64 MB", "Waiting for Wi-Fi · 64 MB", "Downloaded · 64 MB" and so on;
 * null when there's nothing to say (it only streams).
 */
@Composable
internal fun downloadMeta(download: DownloadUi): String? {
    val size = download.size.orEmpty()
    return when (download.kind) {
        DownloadKind.DOWNLOADING -> stringResource(Res.string.dl_meta_downloading, download.percent ?: 0, size)
        DownloadKind.QUEUED -> stringResource(Res.string.dl_meta_queued, size)
        DownloadKind.WAITING_FOR_WIFI -> stringResource(Res.string.dl_meta_wifi, size)
        DownloadKind.WAITING_FOR_SPACE -> stringResource(Res.string.dl_meta_space, size)
        DownloadKind.TEMPORARY -> stringResource(Res.string.dl_meta_temporary)
        DownloadKind.DOWNLOADED -> stringResource(Res.string.dl_meta_downloaded, size)
        DownloadKind.FAILED -> stringResource(Res.string.dl_failed)
        DownloadKind.NONE, DownloadKind.UNAVAILABLE -> null
    }
}
