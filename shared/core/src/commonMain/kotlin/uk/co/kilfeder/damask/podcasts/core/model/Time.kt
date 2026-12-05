package uk.co.kilfeder.damask.podcasts.core.model

/** Time, defined once for the whole app: milliseconds, and the calendar in days. */
const val SECOND_MS: Long = 1_000
const val MINUTE_MS: Long = 60 * SECOND_MS
const val HOUR_MS: Long = 60 * MINUTE_MS
const val DAY_MS: Long = 24 * HOUR_MS

const val SECONDS_PER_MINUTE: Long = MINUTE_MS / SECOND_MS
const val MINUTES_PER_HOUR: Long = HOUR_MS / MINUTE_MS
const val MINUTES_PER_DAY: Long = DAY_MS / MINUTE_MS

const val WEEK_DAYS: Int = 7
const val YEAR_DAYS: Int = 365

/** An average month: a twelfth of a year. "Months ago" and "6 months" both count in these. */
const val MONTH_DAYS: Double = YEAR_DAYS / 12.0

/** "About six months", the default for settings that let things go after half a year. */
const val HALF_YEAR_DAYS: Int = 183
