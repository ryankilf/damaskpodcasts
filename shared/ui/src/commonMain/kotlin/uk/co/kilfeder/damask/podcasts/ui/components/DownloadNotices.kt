package uk.co.kilfeder.damask.podcasts.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import uk.co.kilfeder.damask.podcasts.presentation.downloads.DownloadBanner
import uk.co.kilfeder.damask.podcasts.presentation.downloads.MobileDataAnswers
import uk.co.kilfeder.damask.podcasts.presentation.downloads.MobileDataPromptUi
import uk.co.kilfeder.damask.podcasts.ui.resources.Res
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_banner_full
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_banner_offline
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_dont_ask
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_manage
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_mobile_body
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_mobile_now
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_mobile_title
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_mobile_wait
import uk.co.kilfeder.damask.podcasts.ui.theme.DamaskTextStyles
import uk.co.kilfeder.damask.podcasts.ui.theme.Sizes
import uk.co.kilfeder.damask.podcasts.ui.theme.Spacing

/**
 * "You're on mobile data" (spec › Storage › Mobile data): asked before a download you chose
 * uses it. Dismissing it waits for Wi-Fi, so nothing is lost by tapping outside.
 */
@Composable
internal fun MobileDataDialog(prompt: MobileDataPromptUi, answers: MobileDataAnswers, modifier: Modifier = Modifier) {
    var dontAsk by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = answers::onMobileDataWait,
        icon = { Icon(Icons.Rounded.SignalCellularAlt, contentDescription = null) },
        title = { Text(stringResource(Res.string.dl_mobile_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.Space2)) {
                Text(pluralStringResource(Res.plurals.dl_mobile_body, prompt.count, prompt.count, prompt.size))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Sizes.MinTouchTarget)
                        .toggleable(value = dontAsk, role = Role.Checkbox, onValueChange = { dontAsk = it }),
                ) {
                    Checkbox(checked = dontAsk, onCheckedChange = null)
                    Text(stringResource(Res.string.dl_dont_ask), modifier = Modifier.padding(start = Spacing.Space3))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { answers.onMobileDataDownloadNow(dontAsk) }) {
                Text(stringResource(Res.string.dl_mobile_now))
            }
        },
        dismissButton = {
            TextButton(onClick = answers::onMobileDataWait) { Text(stringResource(Res.string.dl_mobile_wait)) }
        },
        modifier = modifier,
    )
}

/**
 * The one banner over a list (spec › Storage › Offline): offline, or storage full with Manage
 * (the Downloads list). Nothing when [banner] is null.
 */
@Composable
internal fun DownloadBannerBar(banner: DownloadBanner?, onManage: () -> Unit, modifier: Modifier = Modifier) {
    banner ?: return
    val full = banner == DownloadBanner.STORAGE_FULL
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.Space4, vertical = Spacing.Space2)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Space3),
            modifier = Modifier
                .heightIn(min = Sizes.MinTouchTarget)
                .padding(start = Spacing.Space4, end = Spacing.Space2),
        ) {
            Icon(
                imageVector = if (full) Icons.Rounded.Storage else Icons.Rounded.CloudOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(if (full) Res.string.dl_banner_full else Res.string.dl_banner_offline),
                style = DamaskTextStyles.BodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).padding(vertical = Spacing.Space2),
            )
            if (full) TextButton(onClick = onManage) { Text(stringResource(Res.string.dl_manage)) }
        }
    }
}

/** The shell's ViewModel's mobile-data answers on their own, to hand down. */
internal fun mobileDataAnswers(viewModel: MobileDataAnswers): MobileDataAnswers =
    object : MobileDataAnswers by viewModel {}
