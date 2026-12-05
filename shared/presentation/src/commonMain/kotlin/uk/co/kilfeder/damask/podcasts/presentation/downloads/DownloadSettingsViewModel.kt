package uk.co.kilfeder.damask.podcasts.presentation.downloads

import uk.co.kilfeder.damask.podcasts.core.model.WEEK_DAYS
import uk.co.kilfeder.damask.podcasts.core.model.MONTH_DAYS
import uk.co.kilfeder.damask.podcasts.core.model.YEAR_DAYS
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import uk.co.kilfeder.damask.podcasts.core.downloads.DownloadPolicy
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph
import uk.co.kilfeder.damask.podcasts.presentation.app.stateInUi
import uk.co.kilfeder.damask.podcasts.presentation.format.Sizes

/** A picker's choice: the value to send back, and its size label where it has one ("1 GB"). */
data class SizeChoice(val bytes: Long, val label: String)

enum class PeriodUnit { DAYS, WEEKS, MONTHS, YEARS }

/** A whole number of days, read the way people say it: 7 → 1 week, 183 → 6 months. */
data class Period(val count: Int, val unit: PeriodUnit) {
    companion object {
        private const val SHORTEST_MONTH = 28

        fun of(days: Int): Period = when {
            days >= YEAR_DAYS && days % YEAR_DAYS == 0 -> Period(days / YEAR_DAYS, PeriodUnit.YEARS)
            days >= SHORTEST_MONTH -> Period((days / MONTH_DAYS).roundToInt(), PeriodUnit.MONTHS)
            days >= WEEK_DAYS && days % WEEK_DAYS == 0 -> Period(days / WEEK_DAYS, PeriodUnit.WEEKS)
            else -> Period(days, PeriodUnit.DAYS)
        }
    }
}

/** An auto delete choice: [days] to send back (null = Never), and how to say it. */
data class DaysChoice(val days: Int?) {
    val period: Period? get() = days?.let(Period::of)
}

/** Download settings (spec › Storage › Download settings). */
data class DownloadSettingsUiState(
    val autoDownload: Boolean = false,
    val autoCount: Int = DownloadPolicy.DEFAULT_AUTO_COUNT,
    val autoCountChoices: List<Int> = DownloadPolicy.AUTO_COUNT_CHOICES,
    val autoLimit: SizeChoice = SizeChoice(DownloadPolicy.DEFAULT_AUTO_LIMIT_BYTES, ""),
    val autoLimitChoices: List<SizeChoice> = emptyList(),
    val autoOnMobile: Boolean = false,
    val afterPlayed: DaysChoice = DaysChoice(DownloadPolicy.DEFAULT_DELETE_AFTER_PLAYED_DAYS),
    val afterPlayedChoices: List<DaysChoice> = DownloadPolicy.AFTER_PLAYED_CHOICES.map(::DaysChoice),
    val unplayed: DaysChoice = DaysChoice(DownloadPolicy.DEFAULT_DELETE_UNPLAYED_DAYS),
    val unplayedChoices: List<DaysChoice> = DownloadPolicy.UNPLAYED_CHOICES.map(::DaysChoice),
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
            autoLimitChoices = DownloadPolicy.AUTO_LIMIT_CHOICES.map { SizeChoice(it, Sizes.bytes(it)) },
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
