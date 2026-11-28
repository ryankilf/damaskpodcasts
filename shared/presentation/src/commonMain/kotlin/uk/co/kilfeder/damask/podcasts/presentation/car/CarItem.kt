package uk.co.kilfeder.damask.podcasts.presentation.car

import uk.co.kilfeder.damask.podcasts.presentation.format.ArtworkFallback

/**
 * A row's second line in the car (design: Row text). The car shows a title and one subtitle and
 * nothing else; these are the phone's summarised words, since there's no long press in a car.
 * The Android side words them with its string resources.
 */
sealed interface CarSubtitle {
    data object None : CarSubtitle

    /** Up Next: "History · Ledger & Ink" (the genre's colour can't show, so its name does). */
    data class GenreAndShow(val genre: String?, val show: String) : CarSubtitle

    /** In progress and a genre's queue: "Ledger & Ink · 32 min left" (or the length). */
    data class ShowAndLength(val show: String, val length: String?) : CarSubtitle

    /** Genres and Shows: "Last played 3 days ago"; null: never played. */
    data class LastPlayed(val summary: String?) : CarSubtitle

    /** A show's episodes: "Yesterday · 47 min", or the time left once started. */
    data class DateAndLength(val date: String, val length: String?) : CarSubtitle
}

/** One row in the car: a tab, a genre or show to open, or an episode to play. */
data class CarItem(
    val mediaId: String,
    val title: String,
    val subtitle: CarSubtitle,
    /** Opens a list (tabs, genres, shows) rather than playing. */
    val browsable: Boolean,
    /** Where the car fetches its picture (see [CarLibrary.artwork]); null: a tab, with an icon. */
    val artworkPath: String?,
    /** 0..1 for a started episode, so the car can draw its progress bar. */
    val progress: Float? = null,
    val tab: CarTab? = null,
)

/** A row's picture: the image's address, else the initials tile. */
data class CarArtwork(val url: String?, val fallback: ArtworkFallback)
