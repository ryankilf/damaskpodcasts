package uk.co.kilfeder.damask.podcasts.presentation.playback

/**
 * Playback speeds and how a Speed button steps through them, for the player and the car alike:
 * each press goes to the next step up, then wraps to the first.
 */
@Suppress("MagicNumber") // the steps are the definition
enum class Speeds(val steps: List<Float>) {
    /** The player's Speed button. */
    PLAYER(listOf(0.8f, 1f, 1.2f, 1.5f, 1.8f, 2f)),

    /** The car's: fewer, one for each speed icon the car can show (design: a fixed set). */
    CAR(listOf(1f, 1.2f, 1.5f)),
    ;

    /** The step after [current]. */
    fun next(current: Float): Float = steps.firstOrNull { it > current + EPSILON } ?: steps.first()

    /** Which step [speed] is at (the highest at or below it): for choosing an icon per step. */
    fun stepOf(speed: Float): Int = steps.indexOfLast { it <= speed + EPSILON }.coerceAtLeast(0)

    private companion object {
        /** Allows for float rounding when matching a speed to a step. */
        const val EPSILON = 0.01f
    }
}

/** Steps the playing episode's speed through [speeds]. Returns the new speed. */
internal fun PlaybackController.cycleSpeed(speeds: Speeds): Float {
    val next = speeds.next(state.value?.speed ?: 1f)
    setSpeed(next)
    return next
}
