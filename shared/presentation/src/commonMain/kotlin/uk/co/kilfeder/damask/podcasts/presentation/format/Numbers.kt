package uk.co.kilfeder.damask.podcasts.presentation.format

import kotlin.math.roundToLong

/** Numbers as people read them, for every screen and platform surface (the car included). */
object Numbers {
    private const val TENTHS = 10

    /** One decimal place, dropped when it's zero: 1.1, 2. */
    fun tenths(value: Double): String {
        val t = (value * TENTHS).roundToLong()
        return if (t % TENTHS == 0L) "${t / TENTHS}" else "${t / TENTHS}.${t % TENTHS}"
    }

    /** A playback speed: "1×", "1.5×". */
    fun speed(speed: Float): String = "${tenths(speed.toDouble())}×"
}
