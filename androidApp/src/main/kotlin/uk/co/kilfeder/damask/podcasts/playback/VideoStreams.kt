package uk.co.kilfeder.damask.podcasts.playback

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy

/** An episode's video version, as Media3 needs to know it: HLS by its playlist, else MP4. */
internal fun videoMimeType(url: String): String {
    val hls = url.substringBefore('?').endsWith(".m3u8", ignoreCase = true)
    return if (hls) MimeTypes.APPLICATION_M3U8 else MimeTypes.VIDEO_MP4
}

@OptIn(UnstableApi::class)
private fun MediaItem.isVideo(): Boolean {
    val type = localConfiguration?.mimeType ?: return false
    return MimeTypes.isVideo(type) || type == MimeTypes.APPLICATION_M3U8
}

/**
 * Audio through [AudioCache], video straight from the web: video is only ever streamed (spec ›
 * Video), so it never fills the audio's cache or pushes episodes out of it.
 */
@OptIn(UnstableApi::class)
internal class VideoStreams(context: Context) : MediaSource.Factory {
    private val audio = DefaultMediaSourceFactory(AudioCache.dataSourceFactory(context))
    private val video = DefaultMediaSourceFactory(
        DefaultDataSource.Factory(
            context,
            DefaultHttpDataSource.Factory().setUserAgent(USER_AGENT).setAllowCrossProtocolRedirects(true),
        ),
    )

    override fun setDrmSessionManagerProvider(provider: DrmSessionManagerProvider): MediaSource.Factory = apply {
        audio.setDrmSessionManagerProvider(provider)
        video.setDrmSessionManagerProvider(provider)
    }

    override fun setLoadErrorHandlingPolicy(policy: LoadErrorHandlingPolicy): MediaSource.Factory = apply {
        audio.setLoadErrorHandlingPolicy(policy)
        video.setLoadErrorHandlingPolicy(policy)
    }

    override fun getSupportedTypes(): IntArray = video.supportedTypes

    override fun createMediaSource(mediaItem: MediaItem): MediaSource =
        (if (mediaItem.isVideo()) video else audio).createMediaSource(mediaItem)
}
