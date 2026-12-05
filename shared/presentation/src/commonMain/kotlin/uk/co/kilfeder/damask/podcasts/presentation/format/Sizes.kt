package uk.co.kilfeder.damask.podcasts.presentation.format

import uk.co.kilfeder.damask.podcasts.core.model.KIBIBYTE
import uk.co.kilfeder.damask.podcasts.core.model.MEBIBYTE
import uk.co.kilfeder.damask.podcasts.core.model.GIBIBYTE
import kotlin.math.roundToLong

/** File sizes as people read them: "640 MB", "1.1 GB" (binary units, as phones' storage screens use). */
object Sizes {
    private val KB = KIBIBYTE.toDouble()
    private val MB = MEBIBYTE.toDouble()
    private val GB = GIBIBYTE.toDouble()

    fun bytes(bytes: Long): String = when {
        bytes >= GB -> "${Numbers.tenths(bytes / GB)} GB"
        bytes >= MB -> "${(bytes / MB).roundToLong()} MB"
        // Nothing reads as "0 MB", as a storage screen says it.
        bytes <= 0 -> "0 MB"
        else -> "${(bytes / KB).roundToLong().coerceAtLeast(1)} KB"
    }
}
