package uk.co.kilfeder.damask.podcasts.core.data

import kotlin.uuid.Uuid
import kotlin.uuid.ExperimentalUuidApi
import uk.co.kilfeder.damask.podcasts.core.model.GenreColour
import uk.co.kilfeder.damask.podcasts.core.db.DamaskDatabase
import uk.co.kilfeder.damask.podcasts.core.model.CategoryId
import uk.co.kilfeder.damask.podcasts.core.model.GenreOrder

/**
 * Making, renaming, recolouring and deleting genres, and each genre's order. Every change is a
 * synced write with a fresh HLC. Uncategorised can't be renamed or deleted: the queries skip
 * the system genre. Not thread-safe; call on the database dispatcher.
 */
class GenreRepository(private val db: DamaskDatabase, private val clock: DeviceClock) {
    /** A new genre (Manage genres, or the show page's genre sheet), in [colour]. */
    @OptIn(ExperimentalUuidApi::class)
    fun create(name: String, colour: GenreColour): CategoryId = db.transactionWithResult {
        val id = Uuid.random().toString()
        db.categoryQueries.upsert(id = id, name = name.trim(), is_system = 0, deleted = 0, hlc = clock.issue().value)
        db.categoryQueries.setColour(colour.storedName, clock.issue().value, id)
        CategoryId(id)
    }

    fun rename(id: CategoryId, name: String) = db.categoryQueries.rename(name.trim(), clock.issue().value, id.value)

    /** Its shows count as Uncategorised from now on (Library.effectiveCategory). */
    fun delete(id: CategoryId) = db.categoryQueries.markDeleted(clock.issue().value, id.value)

    /** The user picked a colour for a genre (Manage genres, or when creating one). */
    fun setColour(id: CategoryId, colour: GenreColour) =
        db.categoryQueries.setColour(colour.storedName, clock.issue().value, id.value)

    /** At start-up: colours for genres synced in without one (see [DamaskDatabase.assignMissingColours]). */
    fun assignMissingColours() = db.assignMissingColours(clock)

    /**
     * A genre's order, which sets its queue, the episodes it offers Up Next, and what autoplay
     * picks within it. Oldest first needs every episode, so its shows' feeds are marked to
     * download in full on their next refresh (refresh them straight after, to bring the older
     * episodes back).
     */
    fun setOrder(id: CategoryId, order: GenreOrder) = db.transaction {
        db.categoryQueries.setEpisodeOrder(Columns.genreOrder(order), clock.issue().value, id.value)
        if (order == GenreOrder.OLDEST_FIRST) db.feedFetchStateQueries.forgetValidatorsInCategory(id.value)
    }
}
