package uk.co.kilfeder.damask.podcasts.presentation.downloads

import uk.co.kilfeder.damask.podcasts.core.model.MEBIBYTE
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import uk.co.kilfeder.damask.podcasts.core.downloads.DownloadPolicy
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph
import uk.co.kilfeder.damask.podcasts.presentation.app.stateInUi
import uk.co.kilfeder.damask.podcasts.presentation.format.Period
import uk.co.kilfeder.damask.podcasts.presentation.format.Sizes

/** The pickers' choices (null = Never), in the order they're listed. */
private val AUTO_COUNT_CHOICES = listOf(1, 3, 5, 10, 20)
private val AUTO_LIMIT_CHOICES = listOf(250, 500, 1024, 2048, 5120).map { it * MEBIBYTE }
private val AFTER_PLAYED_CHOICES = listOf(null, 1, 3, 7)
private val UNPLAYED_CHOICES = listOf(null, 7, 30, 91, DownloadPolicy.DEFAULT_DELETE_UNPLAYED_DAYS, 365)

/** A picker's choice: the value to send back, and its size label where it has one ("1 GB"). */
data class SizeChoice(val bytes: Long, val label: String)

/** An auto delete choice: [days] to send back (null = Never), and how to say it. */
data class DaysChoice(val days: Int?) {
    val period: Period? get() = days?.let(Period::of)
}

/** Download settings (spec › Storage › Download settings). */
data class DownloadSettingsUiState(
    val autoDownload: Boolean = false,
    val autoCount: Int = DownloadPolicy.DEFAULT_AUTO_COUNT,
    val autoCountChoices: List<Int> = AUTO_COUNT_CHOICES,
    val autoLimit: SizeChoice = SizeChoice(DownloadPolicy.DEFAULT_AUTO_LIMIT_BYTES, ""),
    val autoLimitChoices: List<SizeChoice> = emptyList(),
    val autoOnMobile: Boolean = false,
    val afterPlayed: DaysChoice = DaysChoice(DownloadPolicy.DEFAULT_DELETE_AFTER_PLAYED_DAYS),
    val afterPlayedChoices: List<DaysChoice> = AFTER_PLAYED_CHOICES.map(::DaysChoice),
    val unplayed: DaysChoice = DaysChoice(DownloadPolicy.DEFAULT_DELETE_UNPLAYED_DAYS),
    val unplayedChoices: List<DaysChoice> = UNPLAYED_CHOICES.map(::DaysChoice),
    val askBeforeMobile: Boolean = true,
    val allowRoaming: Boolean = false,
    val hideUnplayable: Boolean = false,
)

/** What Download settings' rows change. */
interface DownloadSettingsIntents {
    fun onAutoDownloadChange(on: Boolean)
    fun onAutoCountChange(count: Int)
    fun onAutoLimitChange(bytes: Long)
    fun onAutoOnMobileChange(on: Boolean)
    fun onDeleteAfterPlayedChange(days: Int?)
    fun onDeleteUnplayedChange(days: Int?)
    fun onAskBeforeMobileChange(on: Boolean)
    fun onAllowRoamingChange(on: Boolean)
    fun onHideUnplayableChange(on: Boolean)
}

class DownloadSettingsViewModel internal constructor(private val graph: AppGraph) :
    ViewModel(),
    DownloadSettingsIntents {

    val uiState: StateFlow<DownloadSettingsUiState> = graph.downloads.settings.map { s ->
        val p = s.policy
        DownloadSettingsUiState(
            autoDownload = p.autoDownload,
            autoCount = p.autoCount,
            autoLimit = SizeChoice(p.autoLimitBytes, Sizes.bytes(p.autoLimitBytes)),
            autoLimitChoices = AUTO_LIMIT_CHOICES.map { SizeChoice(it, Sizes.bytes(it)) },
            autoOnMobile = p.autoOnMobile,
            afterPlayed = DaysChoice(p.deleteAfterPlayedDays),
            unplayed = DaysChoice(p.deleteUnplayedAfterDays),
            askBeforeMobile = p.askBeforeMobile,
            allowRoaming = p.allowRoaming,
            hideUnplayable = s.hideUnplayable,
        )
    }.stateInUi(viewModelScope, DownloadSettingsUiState())

    override fun onAutoDownloadChange(on: Boolean) = policy { copy(autoDownload = on) }

    override fun onAutoCountChange(count: Int) = policy { copy(autoCount = count) }

    override fun onAutoLimitChange(bytes: Long) = policy { copy(autoLimitBytes = bytes) }

    override fun onAutoOnMobileChange(on: Boolean) = policy { copy(autoOnMobile = on) }

    override fun onDeleteAfterPlayedChange(days: Int?) = policy { copy(deleteAfterPlayedDays = days) }

    override fun onDeleteUnplayedChange(days: Int?) = policy { copy(deleteUnplayedAfterDays = days) }

    override fun onAskBeforeMobileChange(on: Boolean) = policy { copy(askBeforeMobile = on) }

    override fun onAllowRoamingChange(on: Boolean) = policy { copy(allowRoaming = on) }

    override fun onHideUnplayableChange(on: Boolean) = update { copy(hideUnplayable = on) }

    private fun policy(change: DownloadPolicy.() -> DownloadPolicy) = update { copy(policy = policy.change()) }

    private fun update(change: DownloadSettings.() -> DownloadSettings) {
        viewModelScope.launch { graph.downloads.setSettings(graph.downloads.settings.value.change()) }
    }
}
