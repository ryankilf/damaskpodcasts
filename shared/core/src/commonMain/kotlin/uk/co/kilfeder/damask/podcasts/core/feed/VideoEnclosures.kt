package uk.co.kilfeder.damask.podcasts.core.feed

/** Tallest MP4 picked for a phone or tablet screen; taller ones cost data no one sees. */
private const val MAX_VIDEO_HEIGHT = 1080

/**
 * An episode's video version, from its `podcast:alternateEnclosure` tags (Podcasting 2.0): HLS
 * first, as it adapts to the connection, else the tallest MP4 up to 1080p (else the shortest
 * taller one). Each enclosure's first web `podcast:source` is its address. Video is only ever
 * streamed, never downloaded.
 */
internal object VideoEnclosures {
    fun pick(enclosures: List<XmlNode>): String? {
        val videos = enclosures.mapNotNull { it.toVideo() }
        return videos.firstOrNull { it.hls }?.url
            ?: videos.filter { it.height <= MAX_VIDEO_HEIGHT }.maxByOrNull { it.height }?.url
            ?: videos.minByOrNull { it.height }?.url
    }

    private class Video(val url: String, val hls: Boolean, val height: Int)

    private fun XmlNode.toVideo(): Video? {
        val type = attr("type")?.lowercase() ?: return null
        val hls = "mpegurl" in type
        if (!hls && !isVideoType(type)) return null
        val url = children("source", Namespace.PODCAST).mapNotNull { it.attr("uri") }
            .firstOrNull { it.startsWith("https://") || it.startsWith("http://") } ?: return null
        return Video(url, hls, attr("height")?.toIntOrNull() ?: 0)
    }
}

/** A video's media type ("video/mp4"), in any case: such an enclosure can't be downloaded as audio. */
internal fun isVideoType(type: String?): Boolean = type?.lowercase()?.startsWith("video/") == true
