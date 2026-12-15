package uk.co.kilfeder.damask.podcasts.core.data

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToOneOrNull
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.withContext
import kotlin.coroutines.CoroutineContext
import uk.co.kilfeder.damask.podcasts.core.model.GenreColour
import uk.co.kilfeder.damask.podcasts.core.db.DamaskDatabase
import uk.co.kilfeder.damask.podcasts.core.model.Category
import uk.co.kilfeder.damask.podcasts.core.model.CategoryId
import uk.co.kilfeder.damask.podcasts.core.model.ShowType
import uk.co.kilfeder.damask.podcasts.core.rotation.Library
import uk.co.kilfeder.damask.podcasts.core.db.Category as CategoryRow

/** Builds the rotation's [Library] snapshot from the database, and says when it changes. */
class LibraryRepository(private val db: DamaskDatabase) {

    /** A fresh snapshot whenever any table [load] reads changes, each read on [reads]. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observe(reads: CoroutineContext): Flow<Library> = combine(
        db.libraryQueries.selectEpisodes().asFlow(),
        db.showQueries.selectAll().asFlow(),
        db.categoryQueries.selectLive().asFlow(),
        db.feedQueries.selectShowFeeds().asFlow(),
    ) { _, _, _, _ -> }
        .mapLatest { withContext(reads) { load() } }

    /**
     * When the app last checked feeds for new episodes (null: never), read on [reads]. Here rather
     * than on `FeedRepository`, which only writes feeds and is at its size limit.
     */
    fun observeLastChecked(reads: CoroutineContext): Flow<Long?> =
        db.feedFetchStateQueries.selectLastChecked().asFlow().mapToOneOrNull(reads).map { it?.last_checked }

    fun load(): Library {
        val feeds = db.feedQueries.selectShowFeeds().executeAsList().associateBy { it.show_id }
        val shows = db.showQueries.selectAll().executeAsList()
            .map { row ->
                val feed = feeds[row.id]
                row.toModel(ShowType.fromItunesType(feed?.itunes_type))
                    .copy(
                        title = feed?.title.orEmpty(),
                        imageUrl = feed?.image_url,
                        author = feed?.author.orEmpty(),
                        description = feed?.description.orEmpty(),
                        wholeFeed = feed?.whole_feed?.let(Columns::bool) == true,
                        hasMore = feed?.has_more?.let(Columns::bool) == true,
                    )
            }
        val episodes = db.libraryQueries.selectEpisodes(::episodeRow).executeAsList()
        val categories = db.categoryQueries.selectLive().executeAsList().map { it.toModel() }
        return Library(categories, shows, episodes)
    }

    private fun CategoryRow.toModel() =
        Category(
            id = CategoryId(id),
            name = name,
            isSystem = Columns.bool(is_system),
            order = Columns.genreOrder(episode_order),
            colour = GenreColour.fromStored(colour),
        )
}
