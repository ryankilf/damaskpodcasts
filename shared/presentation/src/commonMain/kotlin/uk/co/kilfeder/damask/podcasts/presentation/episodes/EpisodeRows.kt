package uk.co.kilfeder.damask.podcasts.presentation.episodes

import uk.co.kilfeder.damask.podcasts.presentation.format.episodeArtwork
import uk.co.kilfeder.damask.podcasts.presentation.downloads.RowSelection
import uk.co.kilfeder.damask.podcasts.presentation.downloads.DownloadUi
import uk.co.kilfeder.damask.podcasts.presentation.downloads.DownloadsView
import uk.co.kilfeder.damask.podcasts.presentation.genres.hueOf
import uk.co.kilfeder.damask.podcasts.presentation.genres.GenreHue
import uk.co.kilfeder.damask.podcasts.presentation.format.fraction
import uk.co.kilfeder.damask.podcasts.core.model.Episode
import uk.co.kilfeder.damask.podcasts.core.model.EpisodeKey
import uk.co.kilfeder.damask.podcasts.core.model.ShowId
import uk.co.kilfeder.damask.podcasts.core.rotation.Library
import uk.co.kilfeder.damask.podcasts.core.rotation.Rotation
import uk.co.kilfeder.damask.podcasts.presentation.format.ArtworkUi
import uk.co.kilfeder.damask.podcasts.presentation.format.Formats
import uk.co.kilfeder.damask.podcasts.presentation.format.Summarised

/** An episode's identity, without exposing core types to the UI. */
data class EpisodeId(val showId: String, val guid: String)

/** One episode row (design hand-off › EpisodeRow). Every summarised value carries its exact one. */
data class EpisodeRowUi(
    val id: EpisodeId,
    val title: String,
    val showTitle: String,
    /** The genre, for the chip above the title; null where every row shares it (a genre's queue). */
    val genre: String?,
    /** The genre's colour: its chip, or the row's stripe in a genre's queue. */
    val genreHue: GenreHue,
    val artwork: ArtworkUi,
    val published: Summarised,
    /** Length, or time left once started; null when unknown. */
    val length: Summarised?,
    /** 0..1 while in progress, else null. */
    val progress: Float?,
    /** Played and not being re-listened: shown dimmed, with a replay button. */
    val played: Boolean = false,
    /** It has a video version: a small badge by its length. */
    val hasVideo: Boolean = false,
    /** Its download: a small icon after the length (and after the video badge). */
    val download: DownloadUi = DownloadUi.None,
    /** Offline with no copy on the device: dimmed, its play button off. */
    val unplayable: Boolean = false,
    /** In Download episodes: its checkbox (or the mark of one already downloaded); null otherwise. */
    val selection: RowSelection? = null,
)

internal fun EpisodeId.toKey() = EpisodeKey(ShowId(showId), guid)

/** The UI's id for an episode: [toKey] the other way. */
internal fun EpisodeKey.toId() = EpisodeId(showId.value, guid)

/** One string per episode: list keys, media IDs. */
val EpisodeId.key: String get() = "$showId/$guid"

internal fun Episode.toRow(library: Library, rotation: Rotation, nowMs: Long, downloads: DownloadsView): EpisodeRowUi {
    val inProgress = rotation.isInProgress(this)
    val position = position?.positionMs?.takeIf { inProgress }
    val total = durationMs
    val show = library.showsById[key.showId]
    val showTitle = show?.title.orEmpty()
    val hue = show?.let(library::hueOf) ?: GenreHue.GREY
    return EpisodeRowUi(
        id = key.toId(),
        title = title,
        showTitle = showTitle,
        genre = show?.let(library::categoryOf)?.name,
        genreHue = hue,
        artwork = library.episodeArtwork(imageUrl, show, showTitle),
        published = Formats.date(publishedAt, nowMs),
        length = Formats.length(total, position),
        progress = fraction(position, total),
        played = isPlayed && !inProgress,
        hasVideo = hasVideo,
        download = downloads.status(this),
        unplayable = !downloads.playable(this),
    )
}

