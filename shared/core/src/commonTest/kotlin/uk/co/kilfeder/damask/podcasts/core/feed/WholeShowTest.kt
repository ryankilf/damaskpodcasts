package uk.co.kilfeder.damask.podcasts.core.feed

import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import uk.co.kilfeder.damask.podcasts.core.NOW_MS
import uk.co.kilfeder.damask.podcasts.core.data.DeviceClock
import uk.co.kilfeder.damask.podcasts.core.data.FeedRepository
import uk.co.kilfeder.damask.podcasts.core.data.LibraryRepository
import uk.co.kilfeder.damask.podcasts.core.data.inMemoryDriver
import uk.co.kilfeder.damask.podcasts.core.db.DamaskDatabase
import uk.co.kilfeder.damask.podcasts.core.model.Category
import uk.co.kilfeder.damask.podcasts.core.model.Show
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A refresh keeps what the queues reach; the show page's end loads the whole show, every page of it. */
class WholeShowTest {
    private val driver = inMemoryDriver()
    private val db = DamaskDatabase(driver)
    private val store = FeedRepository(db, DeviceClock(db) { NOW_MS })
    private val writer = FeedWriter(store) { NOW_MS }
    private val web = MockFeeds()
    private val refresher = FeedRefresher(FeedReader(web.fetcher), store, writer)
    private val url = "https://zeta.example.com/feed"
    private val id = writer.subscribe(url, Category.UNCATEGORISED_ID, feed = null)

    @AfterTest
    fun close() = driver.close()

    /** Twelve episodes on the first page, and a relative link to a second page of five older ones. */
    private fun servePages(secondPage: HttpStatusCode = HttpStatusCode.OK) {
        val next = """<channel><atom:link xmlns:atom="http://www.w3.org/2005/Atom" rel="next" href="?page=2"/>"""
        web.feed(url, SampleFeeds.episodic("Zeta", "Technology", count = 12).replace("<channel>", next))
        if (secondPage == HttpStatusCode.OK) {
            web.feed("$url?page=2", SampleFeeds.episodic("Older", "Technology", count = 5))
        } else {
            web.status("$url?page=2", secondPage)
        }
    }

    private fun show(): Show = LibraryRepository(db).load().showsById.getValue(id)

    private fun stored() = LibraryRepository(db).load().episodesOf(id).size

    @Test
    fun aRefreshKeepsTheNewestTenAndNotesThereIsMore() = runTest {
        servePages()
        refresher.refresh(id)
        assertEquals(Show.QUEUE_REACH, stored())
        assertTrue(show().hasMore)
        assertFalse(show().wholeFeed)
    }

    @Test
    fun loadingTheWholeShowFollowsEveryPageAndKeepsIt() = runTest {
        servePages()
        refresher.refresh(id)
        refresher.loadWhole(id)
        assertEquals(17, stored())
        assertTrue(show().wholeFeed)
        assertFalse(show().hasMore)

        refresher.refresh(id)
        assertEquals(17, stored(), "a whole show keeps everything through later refreshes")
    }

    @Test
    fun aPageThatFailsLeavesTheShowToLoadAgain() = runTest {
        servePages(secondPage = HttpStatusCode.ServiceUnavailable)
        refresher.loadWhole(id)
        assertFalse(show().wholeFeed)
        assertTrue(show().hasMore)
        assertEquals(Show.QUEUE_REACH, stored())
    }

    @Test
    fun aFeedWithEverythingInOneFileHasNoMore() = runTest {
        web.feed(url, SampleFeeds.episodic("Zeta", "Technology", count = 4))
        refresher.refresh(id)
        assertEquals(4, stored())
        assertFalse(show().hasMore)
    }
}
