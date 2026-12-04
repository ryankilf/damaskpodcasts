package uk.co.kilfeder.damask.podcasts.core.data

import uk.co.kilfeder.damask.podcasts.core.model.GenreOrder
import uk.co.kilfeder.damask.podcasts.core.model.EpisodeOrder
import uk.co.kilfeder.damask.podcasts.core.model.KeepMode
import uk.co.kilfeder.damask.podcasts.core.model.PlayedBy
import uk.co.kilfeder.damask.podcasts.core.model.DownloadOrigin
import uk.co.kilfeder.damask.podcasts.core.model.SavedAudio

/** Encodings of enum-like TEXT/INTEGER columns. Unknown values decode to null ("automatic"). */
internal object Columns {
    fun episodeOrder(raw: String?): EpisodeOrder? = when (raw) {
        "NEWEST" -> EpisodeOrder.NEWEST_FIRST
        "OLDEST" -> EpisodeOrder.OLDEST_FIRST
        else -> null
    }

    fun episodeOrder(value: EpisodeOrder?): String? = when (value) {
        EpisodeOrder.NEWEST_FIRST -> "NEWEST"
        EpisodeOrder.OLDEST_FIRST -> "OLDEST"
        null -> null
    }

    fun genreOrder(raw: String?): GenreOrder = when (raw) {
        "NEWEST" -> GenreOrder.NEWEST_FIRST
        "OLDEST" -> GenreOrder.OLDEST_FIRST
        else -> GenreOrder.VARIETY
    }

    fun genreOrder(value: GenreOrder): String? = when (value) {
        GenreOrder.NEWEST_FIRST -> "NEWEST"
        GenreOrder.OLDEST_FIRST -> "OLDEST"
        GenreOrder.VARIETY -> null
    }

    fun keepMode(raw: String?): KeepMode? = KeepMode.entries.firstOrNull { it.name == raw }

    fun playedBy(raw: String?): PlayedBy? = PlayedBy.entries.firstOrNull { it.name == raw }

    fun downloadOrigin(raw: String?): DownloadOrigin? = DownloadOrigin.entries.firstOrNull { it.name == raw }

    /** The library's view of a `download` row: who asked, and whether the file is there. */
    fun savedAudio(origin: String?, state: String?): SavedAudio? =
        downloadOrigin(origin)?.let { SavedAudio(it, done = state == DONE) }

    const val DONE = "DONE"

    fun bool(raw: Long): Boolean = raw != 0L

    fun bool(value: Boolean): Long = if (value) 1L else 0L
}
