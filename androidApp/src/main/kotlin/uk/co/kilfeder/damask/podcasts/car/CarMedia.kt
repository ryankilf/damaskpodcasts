package uk.co.kilfeder.damask.podcasts.car

import uk.co.kilfeder.damask.podcasts.presentation.car.CarNode
import uk.co.kilfeder.damask.podcasts.ui.platform.PlatformText
import uk.co.kilfeder.damask.podcasts.ui.platform.textNow
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaConstants
import uk.co.kilfeder.damask.podcasts.R
import uk.co.kilfeder.damask.podcasts.presentation.car.CarIds
import uk.co.kilfeder.damask.podcasts.presentation.car.CarItem
import uk.co.kilfeder.damask.podcasts.presentation.car.CarSubtitle
import uk.co.kilfeder.damask.podcasts.presentation.car.CarTab

/** How the car is asked to lay out every list: lists, not grids (design: Layout and artwork). */
@OptIn(UnstableApi::class)
internal fun carRootExtras(): Bundle = Bundle().apply {
    putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE, MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM)
    putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE, MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM)
}

/** The car's root: never shown itself, it holds the four tabs. */
internal fun carRoot(): MediaItem = MediaItem.Builder()
    .setMediaId(CarIds.ROOT)
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setIsBrowsable(true)
            .setIsPlayable(false)
            .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
            .setExtras(carRootExtras())
            .build(),
    )
    .build()

/**
 * A [CarItem] as Media3 sends it to the car: its title and one subtitle line (worded here, from
 * string resources), artwork from [ArtworkProvider] at [artSize] (null: its default; a tab gets its icon), the
 * progress extras on a started episode.
 */
@OptIn(UnstableApi::class)
internal fun CarItem.toMediaItem(context: Context, artSize: Int?): MediaItem {
    val metadata = MediaMetadata.Builder()
        .setTitle(tab?.label?.textNow() ?: title)
        .setSubtitle(subtitle.words())
        .setIsBrowsable(browsable)
        .setIsPlayable(!browsable)
        .setMediaType(mediaType())
        .setArtworkUri(
            tab?.let { context.drawableUri(it.icon) }
                ?: artworkPath?.let { ArtworkProvider.uriOf(context, it, artSize) },
        )
        .apply { progress?.let { setExtras(progressExtras(it)) } }
        .build()
    return MediaItem.Builder().setMediaId(mediaId).setMediaMetadata(metadata).build()
}

private fun CarItem.mediaType(): Int = when {
    tab == CarTab.SHOWS -> MediaMetadata.MEDIA_TYPE_FOLDER_PODCASTS
    tab == CarTab.GENRES -> MediaMetadata.MEDIA_TYPE_FOLDER_GENRES
    tab != null -> MediaMetadata.MEDIA_TYPE_FOLDER_MIXED
    browsable && CarIds.parse(mediaId) is CarNode.Show -> MediaMetadata.MEDIA_TYPE_PODCAST
    browsable -> MediaMetadata.MEDIA_TYPE_FOLDER_MIXED
    else -> MediaMetadata.MEDIA_TYPE_PODCAST_EPISODE
}

/** The car draws its own progress bar from these, where it supports one. */
@OptIn(UnstableApi::class)
private fun progressExtras(progress: Float) = Bundle().apply {
    putInt(MediaConstants.EXTRAS_KEY_COMPLETION_STATUS, MediaConstants.EXTRAS_VALUE_COMPLETION_STATUS_PARTIALLY_PLAYED)
    putDouble(MediaConstants.EXTRAS_KEY_COMPLETION_PERCENTAGE, progress.toDouble())
}

/** The phone's row wording: the same strings, so the car can't drift from it. */
private fun CarSubtitle.words(): String? = when (this) {
    CarSubtitle.None -> null
    is CarSubtitle.GenreAndShow -> genre?.let { PlatformText.META.textNow(it, show) } ?: show
    is CarSubtitle.ShowAndLength -> length?.let { PlatformText.META.textNow(show, it) } ?: show
    is CarSubtitle.LastPlayed ->
        summary?.let { PlatformText.LAST_PLAYED.textNow(it) } ?: PlatformText.NOT_PLAYED.textNow()
    is CarSubtitle.DateAndLength -> length?.let { PlatformText.META.textNow(date, it) } ?: date
}

/** The car's tabs are the phone's: the same names. */
private val CarTab.label: PlatformText
    get() = when (this) {
        CarTab.UP_NEXT -> PlatformText.UP_NEXT
        CarTab.IN_PROGRESS -> PlatformText.IN_PROGRESS
        CarTab.GENRES -> PlatformText.GENRES
        CarTab.SHOWS -> PlatformText.SHOWS
    }

/** The tab icons, matching the phone's tabs where one exists (design: Tab icons). */
private val CarTab.icon: Int
    get() = when (this) {
        CarTab.UP_NEXT -> R.drawable.ic_car_up_next
        CarTab.IN_PROGRESS -> R.drawable.ic_car_in_progress
        CarTab.GENRES -> R.drawable.ic_car_genres
        CarTab.SHOWS -> R.drawable.ic_car_shows
    }

/** A drawable as an address the car can read (the tab icons). */
private fun Context.drawableUri(id: Int): Uri = Uri.Builder()
    .scheme("android.resource")
    .authority(packageName)
    .appendPath(resources.getResourceTypeName(id))
    .appendPath(resources.getResourceEntryName(id))
    .build()
