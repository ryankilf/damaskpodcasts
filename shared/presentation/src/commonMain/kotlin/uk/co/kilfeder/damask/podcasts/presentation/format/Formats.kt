package uk.co.kilfeder.damask.podcasts.presentation.format

import uk.co.kilfeder.damask.podcasts.core.model.MINUTE_MS
import uk.co.kilfeder.damask.podcasts.core.model.SECOND_MS
import uk.co.kilfeder.damask.podcasts.core.model.MINUTES_PER_HOUR
import uk.co.kilfeder.damask.podcasts.core.model.MINUTES_PER_DAY
import uk.co.kilfeder.damask.podcasts.core.model.SECONDS_PER_MINUTE
import uk.co.kilfeder.damask.podcasts.core.model.WEEK_DAYS
import uk.co.kilfeder.damask.podcasts.core.model.MONTH_DAYS
import uk.co.kilfeder.damask.podcasts.core.model.YEAR_DAYS
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * A summarised value and the exact one behind it (spec › Decisions › Summarised values): the UI
 * shows [summary] and reveals [exact] on long press, hover or focus, and uses it as the
 * accessible label. No summary ships without it.
 */
data class Summarised(val summary: String, val exact: String)

/**
 * Every user-visible date, duration and progress string, formatted here so the Compose UI and a
 * future SwiftUI UI show the same text. English only for now.
 */
object Formats {
    private const val PERCENT = 100
    private const val TWO_DIGITS = 2
    private val WEEKDAYS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    private val WEEKDAYS_PLURAL =
        listOf("Mondays", "Tuesdays", "Wednesdays", "Thursdays", "Fridays", "Saturdays", "Sundays")
    private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

    /** "Thursdays", for "Usually publishes Thursdays". */
    fun weekdays(day: kotlinx.datetime.DayOfWeek): String = WEEKDAYS_PLURAL[day.ordinal]

    /** "Today", "Yesterday", "3 days ago", "2 weeks ago", "5 months ago", "2 years ago". */
    fun relativeDate(epochMs: Long, nowMs: Long, zone: TimeZone = TimeZone.currentSystemDefault()): String {
        val then = Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(zone).date
        val today = Instant.fromEpochMilliseconds(nowMs).toLocalDateTime(zone).date
        val days = then.daysUntil(today)
        return when {
            days <= 0 -> "Today"
            days == 1 -> "Yesterday"
            days < WEEK_DAYS -> "$days days ago"
            days < MONTH_DAYS -> plural(days / WEEK_DAYS, "week") + " ago"
            days < YEAR_DAYS -> plural((days / MONTH_DAYS).toInt(), "month") + " ago"
            else -> plural(days / YEAR_DAYS, "year") + " ago"
        }
    }

    /**
     * For "Last played …": [date] with "today" and "yesterday" in lower case, as they sit
     * mid-sentence ("Last played yesterday", "Last played 3 days ago").
     */
    fun lastPlayed(epochMs: Long, nowMs: Long, zone: TimeZone = TimeZone.currentSystemDefault()): Summarised {
        val date = date(epochMs, nowMs, zone)
        return date.copy(summary = date.summary.replaceFirstChar { it.lowercase() })
    }

    /**
     * How long ago, to the minute when it's recent ("just now", "12 minutes ago", "3 hours ago"),
     * else as [relativeDate] mid-sentence ("yesterday", "2 weeks ago"). For "Checked …".
     */
    fun ago(epochMs: Long, nowMs: Long, zone: TimeZone = TimeZone.currentSystemDefault()): Summarised {
        val minutes = (nowMs - epochMs) / MINUTE_MS
        val summary = when {
            minutes < 1 -> "just now"
            minutes < MINUTES_PER_HOUR -> plural(minutes.toInt(), "minute") + " ago"
            minutes < MINUTES_PER_DAY -> plural((minutes / MINUTES_PER_HOUR).toInt(), "hour") + " ago"
            else -> relativeDate(epochMs, nowMs, zone).replaceFirstChar { it.lowercase() }
        }
        return Summarised(summary, exactDateTime(epochMs, zone))
    }

    /** "Thu 6 Nov 2026, 21:14". */
    fun exactDateTime(epochMs: Long, zone: TimeZone = TimeZone.currentSystemDefault()): String {
        val t = Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(zone)
        return "${WEEKDAYS[t.dayOfWeek.ordinal]} ${t.day} ${MONTHS[t.month.ordinal]} ${t.year}, " +
            "${pad(t.hour.toLong())}:${pad(t.minute.toLong())}"
    }

    fun date(epochMs: Long, nowMs: Long, zone: TimeZone = TimeZone.currentSystemDefault()) =
        Summarised(relativeDate(epochMs, nowMs, zone), exactDateTime(epochMs, zone))

    /** "54 min", "1 h 12 min", "under 1 min". */
    fun duration(ms: Long): String {
        val minutes = ms / MINUTE_MS
        val hours = minutes / MINUTES_PER_HOUR
        val rest = minutes % MINUTES_PER_HOUR
        return when {
            minutes < 1 -> "under 1 min"
            hours == 0L -> "$minutes min"
            rest == 0L -> "$hours h"
            else -> "$hours h $rest min"
        }
    }

    /** "54:10", "1:02:03". */
    fun clock(ms: Long): String {
        val totalSeconds = ms.coerceAtLeast(0) / SECOND_MS
        val hours = totalSeconds / (MINUTES_PER_HOUR * SECONDS_PER_MINUTE)
        val minutes = totalSeconds / SECONDS_PER_MINUTE % MINUTES_PER_HOUR
        val seconds = totalSeconds % SECONDS_PER_MINUTE
        return if (hours > 0) "$hours:${pad(minutes)}:${pad(seconds)}" else "$minutes:${pad(seconds)}"
    }

    /** The episode's length, or what's left of it once started. */
    fun length(durationMs: Long?, positionMs: Long?): Summarised? {
        val total = durationMs ?: return null
        if (positionMs == null || positionMs <= 0) return Summarised(duration(total), clock(total))
        val left = (total - positionMs).coerceAtLeast(0)
        val percent = (positionMs * PERCENT / total).coerceIn(0, PERCENT.toLong())
        return Summarised("${duration(left)} left", "${clock(left)} left of ${clock(total)} ($percent%)")
    }

    private fun plural(n: Int, unit: String) = if (n == 1) "1 $unit" else "$n ${unit}s"

    private fun pad(n: Long) = n.toString().padStart(TWO_DIGITS, '0')
}
