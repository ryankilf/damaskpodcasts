package uk.co.kilfeder.damask.podcasts.ui.screens

import uk.co.kilfeder.damask.podcasts.presentation.downloads.DownloadSettingsIntents
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph
import uk.co.kilfeder.damask.podcasts.presentation.downloads.DaysChoice
import uk.co.kilfeder.damask.podcasts.presentation.downloads.DownloadSettingsUiState
import uk.co.kilfeder.damask.podcasts.presentation.downloads.DownloadSettingsViewModel
import uk.co.kilfeder.damask.podcasts.presentation.downloads.PeriodUnit
import uk.co.kilfeder.damask.podcasts.ui.components.ChoiceDialog
import uk.co.kilfeder.damask.podcasts.ui.resources.Res
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_after_played
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_after_played_body
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_after_played_title
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_ask_mobile
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_ask_mobile_body
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_auto
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_auto_body
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_auto_count
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_auto_limit
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_auto_mobile
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_auto_mobile_body
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_count_title
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_days
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_group_auto
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_group_delete
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_group_networks
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_group_offline
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_hide_unplayable
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_hide_unplayable_body
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_limit_title
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_months
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_never
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_never_played
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_never_played_body
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_never_played_title
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_roaming
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_roaming_body
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_weeks
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_years

/** Which picker is open. */
private enum class Picker { COUNT, LIMIT, AFTER_PLAYED, UNPLAYED }

/** Download settings (spec › Storage › Download settings), from the Downloads list. */
@Composable
internal fun DownloadSettingsScreen(
    graph: AppGraph,
    modifier: Modifier = Modifier,
    viewModel: DownloadSettingsViewModel = viewModel { graph.downloadSettingsViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var picker by remember { mutableStateOf<Picker?>(null) }
    DownloadSettingsContent(state, settingsIntents(viewModel), onPick = { picker = it }, modifier)
    val close = { picker = null }
    when (picker) {
        Picker.COUNT -> ChoiceDialog(
            title = stringResource(Res.string.dl_count_title),
            choices = state.autoCountChoices,
            selected = state.autoCount,
            label = { it.toString() },
            onPick = viewModel::onAutoCountChange,
            onDismiss = close,
        )
        Picker.LIMIT -> ChoiceDialog(
            title = stringResource(Res.string.dl_limit_title),
            choices = state.autoLimitChoices,
            selected = state.autoLimit,
            label = { it.label },
            onPick = { viewModel.onAutoLimitChange(it.bytes) },
            onDismiss = close,
        )
        Picker.AFTER_PLAYED -> ChoiceDialog(
            title = stringResource(Res.string.dl_after_played_title),
            choices = state.afterPlayedChoices,
            selected = state.afterPlayed,
            label = { periodLabel(it) },
            onPick = { viewModel.onDeleteAfterPlayedChange(it.days) },
            onDismiss = close,
        )
        Picker.UNPLAYED -> ChoiceDialog(
            title = stringResource(Res.string.dl_never_played_title),
            choices = state.unplayedChoices,
            selected = state.unplayed,
            label = { periodLabel(it) },
            onPick = { viewModel.onDeleteUnplayedChange(it.days) },
            onDismiss = close,
        )
        null -> Unit
    }
}

@Composable
private fun DownloadSettingsContent(
    state: DownloadSettingsUiState,
    viewModel: DownloadSettingsIntents,
    onPick: (Picker) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.verticalScroll(rememberScrollState())) {
        GroupHeading(stringResource(Res.string.dl_group_auto))
        SwitchRow(
            icon = Icons.Rounded.DownloadForOffline,
            title = stringResource(Res.string.dl_auto),
            body = stringResource(Res.string.dl_auto_body),
            checked = state.autoDownload,
            onCheckedChange = viewModel::onAutoDownloadChange,
        )
        if (state.autoDownload) {
            val count = stringResource(Res.string.dl_auto_count)
            LinkRow(null, count, state.autoCount.toString(), { onPick(Picker.COUNT) })
            LinkRow(null, stringResource(Res.string.dl_auto_limit), state.autoLimit.label, { onPick(Picker.LIMIT) })
            SwitchRow(
                icon = null,
                title = stringResource(Res.string.dl_auto_mobile),
                body = stringResource(Res.string.dl_auto_mobile_body),
                checked = state.autoOnMobile,
                onCheckedChange = viewModel::onAutoOnMobileChange,
            )
        }
        GroupHeading(stringResource(Res.string.dl_group_delete))
        LinkRow(
            icon = Icons.Rounded.DeleteSweep,
            title = stringResource(Res.string.dl_after_played),
            body = afterLabel(state.afterPlayed, Res.string.dl_after_played_body),
            onClick = { onPick(Picker.AFTER_PLAYED) },
        )
        LinkRow(
            icon = null,
            title = stringResource(Res.string.dl_never_played),
            body = afterLabel(state.unplayed, Res.string.dl_never_played_body),
            onClick = { onPick(Picker.UNPLAYED) },
        )
        GroupHeading(stringResource(Res.string.dl_group_networks))
        SwitchRow(
            icon = Icons.Rounded.SignalCellularAlt,
            title = stringResource(Res.string.dl_ask_mobile),
            body = stringResource(Res.string.dl_ask_mobile_body),
            checked = state.askBeforeMobile,
            onCheckedChange = viewModel::onAskBeforeMobileChange,
        )
        SwitchRow(
            icon = Icons.Rounded.TravelExplore,
            title = stringResource(Res.string.dl_roaming),
            body = stringResource(Res.string.dl_roaming_body),
            checked = state.allowRoaming,
            onCheckedChange = viewModel::onAllowRoamingChange,
        )
        GroupHeading(stringResource(Res.string.dl_group_offline))
        SwitchRow(
            icon = Icons.Rounded.CloudOff,
            title = stringResource(Res.string.dl_hide_unplayable),
            body = stringResource(Res.string.dl_hide_unplayable_body),
            checked = state.hideUnplayable,
            onCheckedChange = viewModel::onHideUnplayableChange,
        )
    }
}

/** "1 day after you finish", or Never. */
@Composable
private fun afterLabel(choice: DaysChoice, after: StringResource): String =
    if (choice.days == null) stringResource(Res.string.dl_never) else stringResource(after, periodLabel(choice))

/** "Never", "1 week", "6 months". */
@Composable
private fun periodLabel(choice: DaysChoice): String {
    val period = choice.period ?: return stringResource(Res.string.dl_never)
    val plural = when (period.unit) {
        PeriodUnit.DAYS -> Res.plurals.dl_days
        PeriodUnit.WEEKS -> Res.plurals.dl_weeks
        PeriodUnit.MONTHS -> Res.plurals.dl_months
        PeriodUnit.YEARS -> Res.plurals.dl_years
    }
    return pluralStringResource(plural, period.count, period.count)
}

/** The ViewModel's intents on their own, to hand down (the ViewModel stays with the screen). */
private fun settingsIntents(viewModel: DownloadSettingsIntents): DownloadSettingsIntents =
    object : DownloadSettingsIntents by viewModel {}
