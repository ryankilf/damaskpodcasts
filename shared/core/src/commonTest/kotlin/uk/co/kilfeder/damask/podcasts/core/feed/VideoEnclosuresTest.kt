package uk.co.kilfeder.damask.podcasts.core.feed

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class VideoEnclosuresTest {
    private fun video(vararg alternates: String): String? = FeedParser.parse(
        """<rss xmlns:podcast="https://podcastindex.org/namespace/1.0"><channel><title>T</title>
           <item><title>E</title><guid>1</guid><enclosure url="https://a.example/1.mp3" type="audio/mpeg"/>
           ${alternates.joinToString("")}
           </item></channel></rss>""",
    ).episodes.single().videoUrl

    /** One `podcast:alternateEnclosure` with [attributes] and a source per URI. */
    private fun alt(attributes: String, vararg uris: String) =
        "<podcast:alternateEnclosure $attributes>" +
            uris.joinToString("") { "<podcast:source uri=\"$it\"/>" } +
            "</podcast:alternateEnclosure>"

    @Test
    fun hlsWinsOverMp4() = assertEquals(
        "https://v.example/1.m3u8",
        video(
            alt("""type="video/mp4" height="1080"""", "https://v.example/1.mp4"),
            alt("""type="application/x-mpegURL" length="0"""", "https://v.example/1.m3u8"),
        ),
    )

    @Test
    fun aMistypedHlsTypeStillCounts() = assertEquals(
        "https://v.example/1.m3u8",
        video(alt("""type="application.x-mpegURL" height="720"""", "https://v.example/1.m3u8")),
    )

    @Test
    fun theTallestMp4UpTo1080p() = assertEquals(
        "https://v.example/1080.mp4",
        video(
            alt("""type="video/mp4" height="2160"""", "https://v.example/2160.mp4"),
            alt("""type="video/mp4" height="1080"""", "https://v.example/1080.mp4"),
            alt("""type="video/mp4" height="720"""", "https://v.example/720.mp4"),
        ),
    )

    @Test
    fun theFirstWebSourceIsTheAddress() = assertEquals(
        "https://v.example/1.mp4",
        video(alt("""type="video/mp4"""", "ipfs://abc", "https://v.example/1.mp4")),
    )

    @Test
    fun audioAlternatesArentVideo() = assertNull(video(alt("""type="audio/opus"""", "https://a.example/1.opus")))

    @Test
    fun noAlternatesNoVideo() = assertNull(video())
}
