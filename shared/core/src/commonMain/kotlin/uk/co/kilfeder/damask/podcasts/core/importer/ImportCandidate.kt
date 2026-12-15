package uk.co.kilfeder.damask.podcasts.core.importer

import uk.co.kilfeder.damask.podcasts.core.data.CategoryPrefill
import uk.co.kilfeder.damask.podcasts.core.feed.FeedProblem
import uk.co.kilfeder.damask.podcasts.core.feed.FeedRead
import uk.co.kilfeder.damask.podcasts.core.feed.FeedReader
import uk.co.kilfeder.damask.podcasts.core.feed.FetchedFeed
import uk.co.kilfeder.damask.podcasts.core.model.CategoryId

/** One show read and ready to store: a row of the confirm-or-change category list, or one show from Discover. */
data class ImportCandidate(
    val entry: OpmlEntry,
    /** The feed's own title when it could be fetched, else the OPML's. */
    val title: String,
    val imageUrl: String?,
    val suggestedCategory: CategoryId,
    /** null when the feed couldn't be fetched or read; it can still be subscribed and retried later. */
    val feed: FetchedFeed?,
    val problem: FeedProblem?,
)

/** Reads a show's feed for the first time and prefills its category: one [ImportCandidate]. */
class CandidateReader(
    private val reader: FeedReader,
    private val categories: CategoryPrefill,
) {
    /** Reads [entry]'s feed; its category is [category] when given, else prefilled from the feed's own. */
    suspend fun read(entry: OpmlEntry, category: CategoryId? = null): ImportCandidate {
        val read = reader.read(entry.feedUrl)
        val feed = (read as? FeedRead.Read)?.feed
        val document = feed?.document
        return ImportCandidate(
            entry = entry,
            title = document?.title?.takeIf { it.isNotBlank() } ?: entry.title,
            imageUrl = document?.imageUrl,
            suggestedCategory = category ?: categories.prefillCategory(document),
            feed = feed,
            problem = when (read) {
                is FeedRead.Read -> null
                // Never asked for: a first read sends no cache headers.
                FeedRead.NotModified -> FeedProblem.OTHER
                is FeedRead.Unreadable -> read.problem
            },
        )
    }
}
