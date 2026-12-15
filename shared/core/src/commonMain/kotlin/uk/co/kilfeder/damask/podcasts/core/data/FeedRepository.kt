package uk.co.kilfeder.damask.podcasts.core.data

import uk.co.kilfeder.damask.podcasts.core.db.DamaskDatabase
import uk.co.kilfeder.damask.podcasts.core.feed.FeedProblem
import uk.co.kilfeder.damask.podcasts.core.feed.FetchedFeed
import uk.co.kilfeder.damask.podcasts.core.model.CategoryId
import uk.co.kilfeder.damask.podcasts.core.model.Episode
import uk.co.kilfeder.damask.podcasts.core.model.EpisodeKey
import uk.co.kilfeder.damask.podcasts.core.model.GenreOrder
import uk.co.kilfeder.damask.podcasts.core.model.Show
import uk.co.kilfeder.damask.podcasts.core.model.ShowId
import uk.co.kilfeder.damask.podcasts.core.model.ShowType
import uk.co.kilfeder.damask.podcasts.core.sync.ShowIds

enum class FeedStatus { OK, UNAVAILABLE, FAILED }

/** Where a show's feed is and what to send when asking for it again. */
data class FeedSource(
    val url: String,
    val subscribed: Boolean,
    /** The cache headers from the last successful fetch, if any. */
    val etag: String?,
    val lastModified: String?,
)

/** A show's cached episodes as stored, with what decides how many to keep. */
data class CachedShow(val show: Show, val episodes: List<Episode>, val genreOrder: GenreOrder)

/**
 * Subscriptions and the local feed cache: reads and writes only (what to keep is `FeedWriter`'s
 * call). Synced writes (the `show` row) get HLCs from the [DeviceClock]; feed data is local-only
 * and simply replaced. Not thread-safe: use from a single database dispatcher.
 */
class FeedRepository(
    private val db: DamaskDatabase,
    private val clock: DeviceClock,
) {
    /** Runs [block] as one transaction, so a fetched feed is stored whole or not at all. */
    fun <T> transaction(block: () -> T): T = db.transactionWithResult { block() }

    /**
     * Stores the show for [feedUrl] in [categoryId], subscribed (or resubscribed).
     *
     * With [subscribe] false it's a preview (Discover: a show you're looking at): a new show is
     * stored unsubscribed in [categoryId], so its page opens and plays, and unsubscribed shows
     * stay out of the rotation, In Progress and feed refresh. A show already stored keeps its
     * genre and subscription.
     */
    fun saveShow(feedUrl: String, categoryId: CategoryId, subscribe: Boolean = true): ShowId {
        val id = ShowIds.fromFeedUrl(feedUrl)
        db.transaction {
            val existing = db.showRow(id)
            val fresh = newShowRow(id, feedUrl)
            val row = when {
                subscribe -> (existing ?: fresh).copy(category_id = categoryId.value, subscribed = 1)
                else -> existing ?: fresh.copy(category_id = categoryId.value, subscribed = 0)
            }
            db.writeShow(row.withFeedUrl(feedUrl), clock.issue())
            db.assignMissingColours(clock)
        }
        return id
    }

    fun subscribedShowIds(): List<ShowId> = db.showQueries.selectSubscribedIds().executeAsList().map(::ShowId)

    fun feedSource(id: ShowId): FeedSource? {
        val row = db.showRow(id) ?: return null
        val cache = db.feedFetchStateQueries.selectByShow(id.value).executeAsOneOrNull()
        return FeedSource(row.feed_url, Columns.bool(row.subscribed), cache?.etag, cache?.last_modified)
    }

    /**
     * Writes a fetched feed: channel data, categories and every episode, and the cache headers to
     * send next time. Downloads live in their own table, so this never touches them.
     */
    fun writeFeed(id: ShowId, fetched: FetchedFeed) = db.transaction {
        val doc = fetched.document
        db.feedQueries.upsertShowFeed(id.value, doc.title, doc.imageUrl, doc.itunesType, doc.author, doc.description)
        db.feedQueries.deleteShowFeedCategories(id.value)
        doc.categories.forEachIndexed { index, category ->
            db.feedQueries.insertShowFeedCategory(id.value, index.toLong(), category.category, category.subcategory)
        }
        doc.episodes.forEach { episode ->
            db.feedQueries.upsertEpisode(
                show_id = id.value,
                guid = episode.guid,
                title = episode.title,
                // An undated item sorts as oldest rather than jumping around on every refresh.
                published_at = episode.publishedAt ?: 0,
                enclosure_url = episode.enclosureUrl,
                image_url = episode.imageUrl,
                duration_ms = episode.durationMs,
                notes_html = episode.notesHtml,
                video_url = episode.videoUrl,
                enclosure_length = episode.enclosureLength,
                enclosure_type = episode.enclosureType,
            )
        }
        db.feedFetchStateQueries.recordSuccess(id.value, fetched.etag, fetched.lastModified, clock.nowMs())
    }

    /**
     * The show as stored, of [type] (its feed's), with whether it's already loaded whole, its
     * cached episodes and its genre's order; null if there's no such show.
     */
    fun cachedShow(id: ShowId, type: ShowType): CachedShow? {
        val row = db.showRow(id) ?: return null
        val wholeFeed = db.feedQueries.selectWholeFeed(id.value).executeAsOneOrNull()?.let(Columns::bool) == true
        val genreOrder = db.categoryQueries.selectEpisodeOrder(row.category_id).executeAsOneOrNull()?.episode_order
        val episodes = db.libraryQueries.selectFeedEpisodesForShow(id.value, ::episodeRow).executeAsList()
        return CachedShow(row.toModel(type).copy(wholeFeed = wholeFeed), episodes, Columns.genreOrder(genreOrder))
    }

    /** Drops [keys] from the feed cache. */
    fun deleteEpisodes(keys: Collection<EpisodeKey>) = db.transaction {
        keys.forEach { key -> db.feedQueries.deleteEpisode(key.showId.value, key.guid) }
    }

    /** Notes whether the whole show is kept, and whether its feed offered more than was kept. */
    fun setReach(id: ShowId, wholeFeed: Boolean, hasMore: Boolean) {
        db.feedQueries.setShowFeedReach(Columns.bool(wholeFeed), Columns.bool(hasMore), id.value)
    }

    fun recordNotModified(id: ShowId) {
        db.feedFetchStateQueries.recordNotModified(fetched_at = clock.nowMs(), show_id = id.value)
    }

    /** Stores why ([problem]'s name), for diagnosis. */
    fun recordProblem(id: ShowId, status: FeedStatus, problem: FeedProblem) {
        db.feedFetchStateQueries.recordProblem(id.value, status.name, clock.nowMs(), problem.name)
    }

    /**
     * Replace feed URL: a host issued a new URL, or the feed moved (permanent redirect or
     * `itunes:new-feed-url`). The show keeps its ID, category, settings and history.
     */
    fun moveFeed(id: ShowId, newUrl: String) = db.transaction {
        val show = db.showRow(id) ?: return@transaction
        // Exactly as written, not FeedUrl.same: callers have already decided it moved, and a move
        // the normalised form hides (http → https) is still worth storing.
        if (show.feed_url == newUrl.trim()) return@transaction
        db.writeShow(show.withFeedUrl(newUrl), clock.issue())
    }
}
