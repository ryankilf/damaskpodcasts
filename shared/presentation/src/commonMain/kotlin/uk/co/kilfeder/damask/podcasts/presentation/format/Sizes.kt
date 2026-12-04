package uk.co.kilfeder.damask.podcasts.presentation.format

import kotlin.math.roundToLong

/** File sizes as people read them: "640 MB", "1.1 GB" (binary units, as phones' storage screens use). */
object Sizes {
    private const val KB = 1024.0
    private const val MB = KB * 1024
    private const val GB = MB * 1024
    private const val TENTHS = 10

    fun bytes(bytes: Long): String = when {
        bytes >= GB -> "${tenths(bytes / GB)} GB"
        bytes >= MB -> "${(bytes / MB).roundToLong()} MB"
        // Nothing reads as "0 MB", as a storage screen says it.
        bytes <= 0 -> "0 MB"
        else -> "${(bytes / KB).roundToLong().coerceAtLeast(1)} KB"
    }

    /** One decimal place, dropped when it's zero: 1.1, 2. */
    private fun tenths(value: Double): String {
        val t = (value * TENTHS).roundToLong()
        return if (t % TENTHS == 0L) "${t / TENTHS}" else "${t / TENTHS}.${t % TENTHS}"
    }
}
