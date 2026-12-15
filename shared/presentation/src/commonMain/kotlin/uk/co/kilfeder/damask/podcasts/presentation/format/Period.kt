package uk.co.kilfeder.damask.podcasts.presentation.format

import uk.co.kilfeder.damask.podcasts.core.model.MONTH_DAYS
import uk.co.kilfeder.damask.podcasts.core.model.WEEK_DAYS
import uk.co.kilfeder.damask.podcasts.core.model.YEAR_DAYS
import kotlin.math.roundToInt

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
