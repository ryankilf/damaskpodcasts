package uk.co.kilfeder.damask.podcasts.core.feed

/** Not a feed (or OPML file) we can read. [message] is for logs; the UI says [FeedProblem.NOT_A_FEED]. */
class FeedParseException(message: String, cause: Throwable? = null) : Exception(message, cause)

private const val NOT_A_FEED = "Not an RSS feed"

/** RSS 2.0 + iTunes podcast tags. Lenient: real-world feeds are messy. */
object FeedParser {
    /** Longer show notes are cut: a few feeds paste whole transcripts into every item. */
    const val MAX_NOTES_CHARS = 100_000

    fun parse(xml: String): FeedDocument {
        val root = try {
            Xml.parse(xml)
        } catch (e: XmlParseException) {
            throw FeedParseException(NOT_A_FEED, e)
        }
        val channel = root.child("channel") ?: throw FeedParseException(NOT_A_FEED)
        return FeedDocument(
            title = channel.childText("title").orEmpty(),
            imageUrl = channel.child("image", Namespace.ITUNES)?.attr("href")
                ?: channel.child("image")?.childText("url"),
            author = channel.childText("author", Namespace.ITUNES),
            description = (channel.childText("description") ?: channel.childText("summary", Namespace.ITUNES))
                ?.take(MAX_NOTES_CHARS),
            itunesType = channel.childText("type", Namespace.ITUNES),
            categories = channel.children("category", Namespace.ITUNES).mapNotNull { it.toCategory() },
            language = channel.childText("language"),
            newFeedUrl = channel.childText("new-feed-url", Namespace.ITUNES),
            episodes = channel.children("item").mapNotNull { it.toEpisode() }.distinctBy { it.guid },
            nextPageUrl = channel.children("link", Namespace.ATOM)
                .firstOrNull { it.attr("rel") == "next" }?.attr("href"),
        )
    }

    private fun XmlNode.toCategory(): FeedCategory? {
        val name = attr("text") ?: return null
        val sub = child("category", Namespace.ITUNES)?.attr("text").orEmpty()
        return FeedCategory(name, sub)
    }

    /** Items without an enclosure aren't episodes (no audio) and are skipped. */
    private fun XmlNode.toEpisode(): FeedEpisode? {
        val enclosureTag = child("enclosure")
        val enclosure = enclosureTag?.attr("url") ?: return null
        val title = childText("title").orEmpty()
        val published = childText("pubDate")?.let(FeedDates::parse)
        // guid is optional in RSS; fall back to the enclosure URL, which is stable for most hosts.
        val guid = childText("guid") ?: enclosure
        return FeedEpisode(
            guid = guid,
            title = title,
            publishedAt = published,
            enclosureUrl = enclosure,
            imageUrl = child("image", Namespace.ITUNES)?.attr("href"),
            durationMs = childText("duration", Namespace.ITUNES)?.let(ItunesDuration::parseMs),
            notesHtml = notes(),
            videoUrl = VideoEnclosures.pick(children("alternateEnclosure", Namespace.PODCAST)),
            enclosureLength = enclosureTag.attr("length")?.toLongOrNull()?.takeIf { it > 0 },
            enclosureType = enclosureTag.attr("type")?.lowercase(),
        )
    }

    /** The richest show notes the item has. */
    private fun XmlNode.notes(): String? =
        (childText("encoded", Namespace.CONTENT) ?: childText("description") ?: childText("summary", Namespace.ITUNES))
            ?.take(MAX_NOTES_CHARS)
}
