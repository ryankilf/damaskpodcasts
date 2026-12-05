package uk.co.kilfeder.damask.podcasts.core.rotation

import uk.co.kilfeder.damask.podcasts.core.NOW_MS
import uk.co.kilfeder.damask.podcasts.core.category
import uk.co.kilfeder.damask.podcasts.core.daysAgo
import uk.co.kilfeder.damask.podcasts.core.episode
import uk.co.kilfeder.damask.podcasts.core.finished
import uk.co.kilfeder.damask.podcasts.core.guids
import uk.co.kilfeder.damask.podcasts.core.model.CategoryId
import uk.co.kilfeder.damask.podcasts.core.model.Episode
import uk.co.kilfeder.damask.podcasts.core.model.EpisodeOrder
import uk.co.kilfeder.damask.podcasts.core.model.GenreOrder
import uk.co.kilfeder.damask.podcasts.core.model.Show
import uk.co.kilfeder.damask.podcasts.core.model.ShowType
import uk.co.kilfeder.damask.podcasts.core.rules.ListeningRules
import uk.co.kilfeder.damask.podcasts.core.show
import kotlin.test.Test
import kotlin.test.assertEquals

/** Every episode is kept, but queues reach only so far back into a show (spec › Unplayed is not a backlog). */
class QueueReachTest {
    /** e1 is the newest, e12 the oldest. */
    private val feed = (1..12).map { episode("s", "e$it", publishedDaysAgo = it.toLong()) }

    private fun queue(show: Show, order: GenreOrder = GenreOrder.VARIETY, episodes: List<Episode> = feed) =
        Rotation(Library(listOf(category("c").copy(order = order)), listOf(show), episodes), ListeningRules(), NOW_MS)
            .genreQueue(CategoryId("c")).guids

    @Test
    fun anEpisodicShowOffersOnlyItsNewestTen() {
        assertEquals((1..10).map { "e$it" }, queue(show("s", "c")))
    }

    @Test
    fun playingTheNewestDoesNotReachFurtherBack() {
        val played = feed.map { if (it.key.guid == "e1") it.finished(daysAgo(1)) else it }
        assertEquals((2..10).map { "e$it" }, queue(show("s", "c"), episodes = played))
    }

    @Test
    fun serialAndOldestFirstShowsReachEveryEpisode() {
        val oldestFirst = (12 downTo 1).map { "e$it" }
        assertEquals(oldestFirst, queue(show("s", "c", ShowType.SERIAL)))
        assertEquals(oldestFirst, queue(show("s", "c").copy(episodeOrderOverride = EpisodeOrder.OLDEST_FIRST)))
        assertEquals(oldestFirst, queue(show("s", "c"), GenreOrder.OLDEST_FIRST))
    }

    @Test
    fun aNewestFirstGenreStillReachesTenPerShow() {
        assertEquals((1..10).map { "e$it" }, queue(show("s", "c"), GenreOrder.NEWEST_FIRST))
    }
}
