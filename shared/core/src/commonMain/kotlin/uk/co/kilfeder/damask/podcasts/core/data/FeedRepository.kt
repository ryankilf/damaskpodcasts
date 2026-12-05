package uk.co.kilfeder.damask.podcasts.core.data

import uk.co.kilfeder.damask.podcasts.core.feed.FeedProblem
import uk.co.kilfeder.damask.podcasts.core.db.DamaskDatabase
import uk.co.kilfeder.damask.podcasts.core.db.Feed_fetch_state
import uk.co.kilfeder.damask.podcasts.core.feed.FeedDocument
import uk.co.kilfeder.damask.podcasts.core.model.Category
import uk.co.kilfeder.damask.podcasts.core.model.CategoryId
import uk.co.kilfeder.damask.podcasts.core.model.ShowId
import uk.co.kilfeder.damask.podcasts.core.model.ShowType
import uk.co.kilfeder.damask.podcasts.core.retention.Retention
import uk.co.kilfeder.damask.podcasts.core.rules.ListeningRules
import uk.co.kilfeder.damask.podcasts.core.sync.FeedUrl
import uk.co.kilfeder.damask.podcasts.core.sync.ShowIds
import uk.co.kilfeder.damask.podcasts.core.db.Show as ShowRow

/** A successfully fetched and parsed feed, with the cache headers to send next time. */
data class FetchedFeed(
    val document: FeedDocument,
    val etag: String? = null,
    val lastModified: String? = null,
)

enum class FeedStatus { OK, UNAVAILABLE, FAILED }

/**
 * Subscriptions and the local feed cache. Synced writes (the `show` row) get HLCs from the
 * [DeviceClock]; feed data is local-only and simply replaced. Not thread-safe: use from a single
 * database dispatcher.
 */
class FeedRepository(
    private val db: DamaskDatabase,
    private val clock: DeviceClock,
    rules: ListeningRules = ListeningRules(),
) {
    private val retention = Retention(rules)

    /**
     * Subscribes (or resubscribes) to [feedUrl] in [categoryId], storing [feed] if already fetched.
     *
     * With [subscribe] false it's a preview (Discover: a show you're looking at): a new show is
     * stored unsubscribed in [categoryId] with its episodes, so its page opens and plays, and
     * unsubscribed shows stay out of the rotation, In Progress and feed refresh. A show already
     * stored keeps its genre and subscription; only its feed is updated.
     */
    fun subscribe(feedUrl: String, categoryId: CategoryId, feed: FetchedFeed?, subscribe: Boolean = true): ShowId {
        val id = ShowIds.fromFeedUrl(feedUrl)
        db.transaction {
            val existing = db.showRow(id)
            val fresh = newShowRow(id, feedUrl)
            val row = when {
                subscribe -> (existing ?: fresh).copy(category_id = categoryId.value, subscribed = 1)
                else -> existing ?: fresh.copy(category_id = categoryId.value, subscribed = 0)
            }
            writeShow(row.withFeedUrl(feedUrl))
            feed?.let { applyFeed(id, it) }
            db.assignMissingColours(clock)
        }
        return id
    }

    fun show(id: ShowId): ShowRow? = db.showRow(id)

    fun subscribedShowIds(): List<ShowId> = db.showQueries.selectSubscribedIds().executeAsList().map(::ShowId)

    fun fetchState(id: ShowId): Feed_fetch_state? = db.feedFetchStateQueries.selectByShow(id.value).executeAsOneOrNull()

    /**
     * Stores a fetched feed: channel data, categories and episodes, then keeps what the show's
     * queues reach (`Retention`), or everything once the whole show is loaded ([whole], or before).
     * Notes whether the feed offered more than was kept, so the show's page can load the rest.
     * Downloads live in their own table, so a refresh never touches them.
     */
    fun applyFeed(id: ShowId, fetched: FetchedFeed, whole: Boolean = false) = db.transaction {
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
        val wasWhole = db.feedQueries.selectWholeFeed(id.value).executeAsOneOrNull()?.let(Columns::bool) == true
        val wholeFeed = whole || wasWhole
        val pruned = prune(id, ShowType.fromItunesType(doc.itunesType), wholeFeed)
        val hasMore = !wholeFeed && (pruned > 0 || doc.nextPageUrl != null)
        db.feedQueries.setShowFeedReach(Columns.bool(wholeFeed), Columns.bool(hasMore), id.value)
        db.feedFetchStateQueries.recordSuccess(id.value, fetched.etag, fetched.lastModified, clock.nowMs())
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
        writeShow(show.withFeedUrl(newUrl))
    }

    /** Drops what [Retention] says to; returns how many. */
    private fun prune(id: ShowId, type: ShowType, wholeFeed: Boolean): Int {
        val row = db.showRow(id) ?: return 0
        val genreOrder = db.categoryQueries.selectEpisodeOrder(row.category_id).executeAsOneOrNull()?.episode_order
        val episodes = db.libraryQueries.selectFeedEpisodesForShow(id.value, ::episodeRow).executeAsList()
        val show = row.toModel(type).copy(wholeFeed = wholeFeed)
        val pruned = retention.episodesToPrune(show, episodes, clock.nowMs(), Columns.genreOrder(genreOrder))
        pruned.forEach { key -> db.feedQueries.deleteEpisode(key.showId.value, key.guid) }
        return pruned.size
    }

    private fun newShowRow(id: ShowId, feedUrl: String) = ShowRow(
        id = id.value,
        feed_url = "",
        feed_url_norm = "",
        category_id = Category.UNCATEGORISED_ID.value,
        episode_order = null,
        subscribed = 1,
        hlc = 0,
    ).withFeedUrl(feedUrl)

    private fun writeShow(row: ShowRow) = db.writeShow(row, clock.issue())}
