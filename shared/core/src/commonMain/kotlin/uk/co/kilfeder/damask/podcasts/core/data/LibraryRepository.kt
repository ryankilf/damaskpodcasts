package uk.co.kilfeder.damask.podcasts.core.data

import uk.co.kilfeder.damask.podcasts.core.model.GenreColour
import uk.co.kilfeder.damask.podcasts.core.db.DamaskDatabase
import uk.co.kilfeder.damask.podcasts.core.model.Category
import uk.co.kilfeder.damask.podcasts.core.model.CategoryId
import uk.co.kilfeder.damask.podcasts.core.model.ShowType
import uk.co.kilfeder.damask.podcasts.core.rotation.Library
import uk.co.kilfeder.damask.podcasts.core.db.Category as CategoryRow

/** Builds the rotation's [Library] snapshot from the database. */
class LibraryRepository(private val db: DamaskDatabase) {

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
