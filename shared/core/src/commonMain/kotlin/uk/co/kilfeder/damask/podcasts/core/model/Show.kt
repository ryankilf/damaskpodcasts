package uk.co.kilfeder.damask.podcasts.core.model

/** From the feed's `itunes:type`. Drives the show's default order and retention. */
enum class ShowType {
    EPISODIC,
    SERIAL,
    ;

    companion object {
        /** Anything other than `serial` (including missing) is episodic, the feed default. */
        fun fromItunesType(raw: String?): ShowType =
            if (raw?.trim().equals("serial", ignoreCase = true)) SERIAL else EPISODIC
    }
}

enum class EpisodeOrder { NEWEST_FIRST, OLDEST_FIRST }

/**
 * A genre's order. [VARIETY] is the rotation: in-progress first, then one episode per show, shows
 * least recently played first. The others list every unplayed episode in the genre by date.
 */
enum class GenreOrder { VARIETY, NEWEST_FIRST, OLDEST_FIRST }

/**
 * A genre's colour (design hand-off › GenrePalette): 16 fixed hues, a hint beside the genre's
 * name, never the information. Stored by [storedName]; Uncategorised and unknown names are grey,
 * which isn't one of these.
 */
enum class GenreColour {
    RED, ORANGE, AMBER, YELLOW, LIME, GREEN, TEAL, CYAN, BLUE, INDIGO, VIOLET, PURPLE, MAGENTA, PINK, BROWN, SLATE;

    val storedName: String get() = name.lowercase()

    companion object {
        fun fromStored(raw: String?): GenreColour? = entries.firstOrNull { it.storedName == raw }

        /** The colour used by fewest genres in [used] (ties in palette order): a new genre's. */
        fun leastUsed(used: Iterable<GenreColour>): GenreColour {
            val counts = used.groupingBy { it }.eachCount()
            return entries.minBy { counts[it] ?: 0 }
        }
    }
}

enum class KeepMode { LATEST, ALL }

data class Show(
    val id: ShowId,
    val categoryId: CategoryId,
    val type: ShowType = ShowType.EPISODIC,
    /** `episode_order`; null = automatic from [type]. */
    val episodeOrderOverride: EpisodeOrder? = null,
    /** `keep_mode`; null = automatic from [type]. */
    val keepModeOverride: KeepMode? = null,
    /** Used when [keepMode] is [KeepMode.LATEST]. */
    val keepCount: Int = DEFAULT_KEEP_COUNT,
    /** false = unsubscribed (tombstone). */
    val subscribed: Boolean = true,
    /** Display only, from the feed cache; empty until the feed has been fetched. */
    val title: String = "",
    val imageUrl: String? = null,
    /** Display only, from the feed cache: `itunes:author`. */
    val author: String = "",
    /** Display only, from the feed cache: the channel description, as the feed wrote it. */
    val description: String = "",
    /** The current feed URL (a secret for private feeds: shown only when asked for). */
    val feedUrl: String = "",
) {
    /** Serial shows play oldest-first; everything else newest-first. */
    val episodeOrder: EpisodeOrder
        get() = episodeOrderOverride
            ?: if (type == ShowType.SERIAL) EpisodeOrder.OLDEST_FIRST else EpisodeOrder.NEWEST_FIRST

    /**
     * Serial shows, and shows listed oldest first (by the show, or by its genre: [genreOrder]),
     * keep every episode the feed has, since oldest first means nothing without the old ones;
     * others keep the latest [keepCount]. A show's own keep setting wins. The one rule for both.
     */
    fun keepMode(genreOrder: GenreOrder = GenreOrder.VARIETY): KeepMode {
        val keepAll = type == ShowType.SERIAL || listsOldestFirst(genreOrder)
        return keepModeOverride ?: if (keepAll) KeepMode.ALL else KeepMode.LATEST
    }

    /**
     * Listed oldest first, by the show or its genre: it needs every episode, so it also forgets
     * the feed's cache headers to download it in full next time (see the repositories).
     */
    private fun listsOldestFirst(genreOrder: GenreOrder): Boolean =
        episodeOrder == EpisodeOrder.OLDEST_FIRST || genreOrder == GenreOrder.OLDEST_FIRST

    companion object {
        const val DEFAULT_KEEP_COUNT = 10
    }
}

data class Category(
    val id: CategoryId,
    val name: String,
    /** The built-in Uncategorised category: can't be renamed or deleted. */
    val isSystem: Boolean = false,
    val order: GenreOrder = GenreOrder.VARIETY,
    /** null = grey: Uncategorised, or a genre with no shows yet. */
    val colour: GenreColour? = null,
) {
    companion object {
        /** Fixed so every device seeds the same row (see Category.sq). */
        val UNCATEGORISED_ID = CategoryId("uncategorised")
    }
}

/** Newest first; ties broken by GUID so the order is stable. */
val newestFirst: Comparator<Episode> = compareByDescending<Episode> { it.publishedAt }.thenBy { it.key.guid }

/** Oldest first; ties broken by GUID. */
val oldestFirst: Comparator<Episode> = compareBy<Episode> { it.publishedAt }.thenBy { it.key.guid }

/** Episodes in this order: the one mapping from an order to a comparator. */
val EpisodeOrder.comparator: Comparator<Episode>
    get() = when (this) {
        EpisodeOrder.NEWEST_FIRST -> newestFirst
        EpisodeOrder.OLDEST_FIRST -> oldestFirst
    }

/** A genre's order by date ([EpisodeOrder]); null for variety, which goes round its shows instead. */
val GenreOrder.byDate: EpisodeOrder?
    get() = when (this) {
        GenreOrder.VARIETY -> null
        GenreOrder.NEWEST_FIRST -> EpisodeOrder.NEWEST_FIRST
        GenreOrder.OLDEST_FIRST -> EpisodeOrder.OLDEST_FIRST
    }

/** Orders a show's episodes in its own order (newest- or oldest-first). */
fun Show.episodeComparator(): Comparator<Episode> = episodeOrder.comparator
