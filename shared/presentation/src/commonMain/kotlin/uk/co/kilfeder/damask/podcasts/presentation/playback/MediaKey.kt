package uk.co.kilfeder.damask.podcasts.presentation.playback

/** The Next and Previous media keys: headphones, a keyboard, the system's media controls. */
enum class MediaKey { NEXT, PREVIOUS }

/**
 * What a media key does, on every platform: Next skips forward and Previous skips back, as a
 * podcast's keys should. On a car's own system ([carSystem]) Next is the next episode, as a car's
 * Next button means there.
 */
fun PlaybackController.onMediaKey(key: MediaKey, carSystem: Boolean = false) = when (key) {
    MediaKey.NEXT -> if (carSystem) skipToNext() else skipForward()
    MediaKey.PREVIOUS -> skipBack()
}

/** The skip buttons: back [PlaybackController.SKIP_BACK_MS], forward [PlaybackController.SKIP_FORWARD_MS]. */
fun PlaybackController.skipBack() = skipBy(-PlaybackController.SKIP_BACK_MS)

fun PlaybackController.skipForward() = skipBy(PlaybackController.SKIP_FORWARD_MS)
