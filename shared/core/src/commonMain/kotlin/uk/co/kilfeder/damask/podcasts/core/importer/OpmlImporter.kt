package uk.co.kilfeder.damask.podcasts.core.importer

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import uk.co.kilfeder.damask.podcasts.core.data.CategoryPrefill
import uk.co.kilfeder.damask.podcasts.core.feed.FEED_CONCURRENCY
import uk.co.kilfeder.damask.podcasts.core.feed.FeedWriter
import uk.co.kilfeder.damask.podcasts.core.feed.fetchEach
import uk.co.kilfeder.damask.podcasts.core.model.CategoryId
import uk.co.kilfeder.damask.podcasts.core.model.ShowId

/** Progress from [OpmlImporter.prepare]. */
interface ImportListener {
    /** The file was parsed: these feeds will be read, in this order. */
    fun onStarted(entries: List<OpmlEntry>) = Unit

    /** The feed at [index] in the parsed entries has been read (or failed: see [ImportCandidate.problem]). */
    fun onFeedRead(index: Int, candidate: ImportCandidate) = Unit

    companion object {
        val NONE = object : ImportListener {}
    }
}

/**
 * Import: OPML file -> confirm-or-change category list (one row per show, alphabetical) ->
 * subscribe. Nothing is written until [confirm]; the user must confirm or change every category.
 */
class OpmlImporter(
    private val candidates: CandidateReader,
    private val writer: FeedWriter,
    private val categories: CategoryPrefill,
) {
    /**
     * Fetches every feed in [opml] and prefills its category, reporting progress to [listener]:
     * the parsed entries first, then each feed as it's read (in completion order, one at a time).
     */
    suspend fun prepare(
        opml: String,
        concurrency: Int = FEED_CONCURRENCY,
        listener: ImportListener = ImportListener.NONE,
    ): List<ImportCandidate> {
        val entries = Opml.parse(opml)
        categories.seedAppleCategories()
        val reporting = Mutex()
        listener.onStarted(entries)
        val read = entries.withIndex().toList().fetchEach(concurrency) { (index, entry) ->
            candidates.read(entry).also { reporting.withLock { listener.onFeedRead(index, it) } }
        }
        return read.sortedWith(compareBy<ImportCandidate> { it.title.lowercase() }.thenBy { it.entry.feedUrl })
    }

    /**
     * Subscribes each candidate to the category the user confirmed. [onProgress] is called with
     * (shows saved, total) after each one.
     */
    fun confirm(
        choices: List<Pair<ImportCandidate, CategoryId>>,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): List<ShowId> = choices.mapIndexed { index, (candidate, category) ->
        writer.subscribe(candidate.entry.feedUrl, category, candidate.feed)
            .also { onProgress(index + 1, choices.size) }
    }
}
