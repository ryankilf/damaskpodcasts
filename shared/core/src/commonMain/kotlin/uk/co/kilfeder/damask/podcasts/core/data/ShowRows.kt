package uk.co.kilfeder.damask.podcasts.core.data

import uk.co.kilfeder.damask.podcasts.core.db.DamaskDatabase
import uk.co.kilfeder.damask.podcasts.core.model.Category
import uk.co.kilfeder.damask.podcasts.core.model.Hlc
import uk.co.kilfeder.damask.podcasts.core.model.ShowId
import uk.co.kilfeder.damask.podcasts.core.sync.FeedUrl
import uk.co.kilfeder.damask.podcasts.core.db.Show as ShowRow

/** The row with [url] as its feed, as written (trimmed) and in the form matched on ([FeedUrl.normalise]). */
internal fun ShowRow.withFeedUrl(url: String): ShowRow =
    copy(feed_url = url.trim(), feed_url_norm = FeedUrl.normalise(url))

/** A show's synced row, or null if there isn't one. */
internal fun DamaskDatabase.showRow(id: ShowId): ShowRow? = showQueries.selectById(id.value).executeAsOneOrNull()

/** Writes a show's synced row with a new stamp; an older stamp than the stored one is ignored. */
internal fun DamaskDatabase.writeShow(row: ShowRow, hlc: Hlc) = showQueries.upsert(
    id = row.id,
    feed_url = row.feed_url,
    feed_url_norm = row.feed_url_norm,
    category_id = row.category_id,
    episode_order = row.episode_order,
    subscribed = row.subscribed,
    hlc = hlc.value,
)

/** A new, subscribed, uncategorised show's row for [feedUrl]. */
internal fun newShowRow(id: ShowId, feedUrl: String) = ShowRow(
    id = id.value,
    feed_url = "",
    feed_url_norm = "",
    category_id = Category.UNCATEGORISED_ID.value,
    episode_order = null,
    subscribed = 1,
    hlc = 0,
).withFeedUrl(feedUrl)
