package uk.co.kilfeder.damask.podcasts.core.importer

import uk.co.kilfeder.damask.podcasts.core.data.CategoryPrefill
import uk.co.kilfeder.damask.podcasts.core.feed.FeedWriter
import uk.co.kilfeder.damask.podcasts.core.model.ShowId

/**
 * One show by its feed (Discover, a pasted link), as [OpmlImporter] does for each feed in a file:
 * [prepare] reads it and prefills its category, then [store] subscribes or previews it.
 */
class SingleShow(
    private val candidates: CandidateReader,
    private val writer: FeedWriter,
    private val categories: CategoryPrefill,
) {
    /**
     * Fetches [feedUrl] and prefills its category, from Apple's [appleGenres] when they map to one,
     * else from the feed's own.
     */
    suspend fun prepare(title: String, feedUrl: String, appleGenres: List<String> = emptyList()): ImportCandidate {
        categories.seedAppleCategories()
        return candidates.read(OpmlEntry(title, feedUrl), categories.categoryForAppleGenres(appleGenres))
    }

    /**
     * Stores [candidate]'s show and episodes in its suggested category: subscribed, or with
     * [subscribe] false as a preview, so its page can open and play.
     */
    fun store(candidate: ImportCandidate, subscribe: Boolean): ShowId =
        writer.subscribe(candidate.entry.feedUrl, candidate.suggestedCategory, candidate.feed, subscribe)
}
