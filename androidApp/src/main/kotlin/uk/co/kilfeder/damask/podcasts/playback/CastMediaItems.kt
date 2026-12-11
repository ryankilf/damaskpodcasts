package uk.co.kilfeder.damask.podcasts.playback

import android.content.Context
import android.net.Uri
import uk.co.kilfeder.damask.podcasts.car.ArtworkProvider
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.cast.DefaultMediaItemConverter
import androidx.media3.cast.MediaItemConverter
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import com.google.android.gms.cast.MediaQueueItem
import uk.co.kilfeder.damask.podcasts.presentation.playback.AudioStreams

/** Where [Media3Engine] keeps the cover's web address, for a Chromecast to fetch. */
internal const val WEB_ARTWORK_KEY = "web_artwork"

/**
 * An episode as a Chromecast needs it, and back again when casting ends. The device fetches
 * everything itself, so it gets the cover's web address (not the app's provider) and the audio
 * over HTTPS with a content type; back on the phone, the cover goes through the provider again.
 */
@OptIn(UnstableApi::class)
internal class CastMediaItems(private val context: Context) : MediaItemConverter {
    private val default = DefaultMediaItemConverter()

    override fun toMediaQueueItem(mediaItem: MediaItem): MediaQueueItem {
        val local = mediaItem.localConfiguration ?: return default.toMediaQueueItem(mediaItem)
        val web = mediaItem.mediaMetadata.extras?.getString(WEB_ARTWORK_KEY)?.toUri()
        val audio = local.uri.overHttps()
        val forCast = mediaItem.buildUpon()
            .setUri(audio)
            .setMimeType(local.mimeType ?: mimeTypeOf(audio))
            .setMediaMetadata(mediaItem.mediaMetadata.buildUpon().setArtworkUri(web).build())
            .build()
        return default.toMediaQueueItem(forCast)
    }

    override fun toMediaItem(mediaQueueItem: MediaQueueItem): MediaItem {
        val item = default.toMediaItem(mediaQueueItem)
        val artwork = ArtworkProvider.nowPlaying(context, item.mediaId)
        return item.buildUpon()
            .setMediaMetadata(item.mediaMetadata.buildUpon().setArtworkUri(artwork).build())
            .build()
    }

    /** A Chromecast plays from a secure page, so plain `http://` audio is asked for over HTTPS. */
    private fun Uri.overHttps(): Uri = AudioStreams.secure(toString()).toUri()

    /** Feeds rarely say; the file's extension does, and MP3 is by far the commonest. */
    private fun mimeTypeOf(uri: Uri): String = when (uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase()) {
        "m4a", "mp4", "m4b" -> MimeTypes.AUDIO_MP4
        "aac" -> MimeTypes.AUDIO_AAC
        "ogg", "oga", "opus" -> MimeTypes.AUDIO_OGG
        "wav" -> MimeTypes.AUDIO_WAV
        else -> MimeTypes.AUDIO_MPEG
    }
}
