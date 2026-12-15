package uk.co.kilfeder.damask.podcasts.ui.theme

/**
 * Timings for moving between screens: Material's "fade through". The old screen fades out
 * quickly, then the new one fades in, so the two never sit visibly on top of each other.
 */
object Motion {
    /** A skeleton row's damask drifting one repeat sideways (design: 2.4 s, linear, forever). */
    const val SKELETON_DRIFT_MS = 2400

    /** The old screen fading out, in milliseconds. */
    const val FADE_OUT_MS = 90

    /** The new screen fading in, after the old one has gone. */
    const val FADE_IN_MS = 210

    /** Play ↔ pause on every play button: the old icon fades out first… */
    const val PLAY_PAUSE_OUT_MS = 60

    /** …then the new one fades and grows in, so the two never overlap. */
    const val PLAY_PAUSE_IN_MS = 120

    /** Where the new play/pause icon grows from. */
    const val PLAY_PAUSE_START_SCALE = 0.85f

    /** The cast icon pulsing while it connects (design: 1.2 s a cycle, down to [Alphas.CastPulseMin]). */
    const val CAST_PULSE_MS = 1200

    /**
     * Now Playing's picture turns over, like a card, between the cover and the video: half a turn,
     * the other side showing from the halfway point. The watch toggle's icon crossfades alongside.
     */
    const val PICTURE_FLIP_MS = 500
    const val PICTURE_FLIP_DEGREES = 180f
    const val PICTURE_FLIP_HALFWAY = 90f

    /** How far away the flip is seen from, in multiples of the screen density: less makes it bulge. */
    const val PICTURE_FLIP_CAMERA_DISTANCE = 12f

    /** How long a video's controls stay after a tap (or after watching starts) before fading. */
    const val VIDEO_CONTROLS_SHOWN_MS = 3_000L

    /**
     * Import's latest show: from one cover starting to slide in to the next (the slide always
     * gets to finish first).
     */
    const val LATEST_SHOW_CYCLE_MS = 2_500L
}
