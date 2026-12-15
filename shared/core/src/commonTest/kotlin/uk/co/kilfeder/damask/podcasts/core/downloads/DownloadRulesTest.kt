package uk.co.kilfeder.damask.podcasts.core.downloads

import uk.co.kilfeder.damask.podcasts.core.NOW_MS
import uk.co.kilfeder.damask.podcasts.core.category
import uk.co.kilfeder.damask.podcasts.core.daysAgo
import uk.co.kilfeder.damask.podcasts.core.episode
import uk.co.kilfeder.damask.podcasts.core.finished
import uk.co.kilfeder.damask.podcasts.core.at
import uk.co.kilfeder.damask.podcasts.core.show
import uk.co.kilfeder.damask.podcasts.core.model.DAY_MS
import uk.co.kilfeder.damask.podcasts.core.model.DownloadOrigin
import uk.co.kilfeder.damask.podcasts.core.model.Episode
import uk.co.kilfeder.damask.podcasts.core.model.MINUTE_MS
import uk.co.kilfeder.damask.podcasts.core.model.ShowType
import uk.co.kilfeder.damask.podcasts.core.rotation.Library
import uk.co.kilfeder.damask.podcasts.core.rules.ListeningRules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DownloadRulesTest {
    private val mb = 1024L * 1024

    private fun record(
        e: Episode,
        origin: DownloadOrigin = DownloadOrigin.AUTO,
        state: DownloadState = DownloadState.DONE,
        bytes: Long? = 50 * mb,
        completedDaysAgo: Long = 1,
    ) = DownloadRecord(e.key, origin, state, completedAtMs = NOW_MS - completedDaysAgo * DAY_MS, bytes = bytes)

    private fun sized(show: String, guid: String, mbytes: Long, daysAgo: Long = 1) =
        episode(show, guid, publishedDaysAgo = daysAgo).copy(enclosureBytes = mbytes * mb)

    private fun library(
        vararg episodes: Episode,
        serial: Set<String> = emptySet(),
        unsubscribed: Set<String> = emptySet(),
    ) = Library(
        listOf(category("c")),
        episodes.map { it.key.showId.value }.distinct().map { id ->
            show(id, "c", if (id in serial) ShowType.SERIAL else ShowType.EPISODIC)
                .copy(subscribed = id !in unsubscribed)
        },
        episodes.toList(),
    )

    @Test
    fun sizeIsTheFeedsElseTheLengthAt128k() {
        assertEquals(7L, DownloadRules.estimateBytes(episode("s", "a").copy(enclosureBytes = 7)))
        assertEquals(60L * 16_000, DownloadRules.estimateBytes(episode("s", "a", durationMs = MINUTE_MS)))
    }

    @Test
    fun networks() {
        val policy = DownloadPolicy()
        val roaming = Connection(NetworkKind.ROAMING)
        val stingy = Connection(NetworkKind.MOBILE, dataSaver = true)
        val chosen = record(episode("s", "a"), DownloadOrigin.CHOSEN, DownloadState.QUEUED)
        val auto = record(episode("s", "a"), DownloadOrigin.AUTO, DownloadState.QUEUED)
        assertNull(DownloadRules.hold(chosen, Connection(NetworkKind.WIFI), policy))
        assertEquals(Hold.OFFLINE, DownloadRules.hold(chosen, Connection(NetworkKind.NONE), policy))
        assertEquals(Hold.WIFI, DownloadRules.hold(chosen, Connection(NetworkKind.MOBILE), policy))
        assertNull(DownloadRules.hold(chosen.copy(mobileOk = true), Connection(NetworkKind.MOBILE), policy))
        assertNull(DownloadRules.hold(chosen, Connection(NetworkKind.MOBILE), policy.copy(askBeforeMobile = false)))
        assertEquals(Hold.WIFI, DownloadRules.hold(chosen.copy(mobileOk = true), roaming, policy))
        assertNull(DownloadRules.hold(chosen.copy(mobileOk = true), roaming, policy.copy(allowRoaming = true)))
        assertEquals(Hold.WIFI, DownloadRules.hold(auto, Connection(NetworkKind.MOBILE), policy))
        assertNull(DownloadRules.hold(auto, Connection(NetworkKind.MOBILE), policy.copy(autoOnMobile = true)))
        assertEquals(Hold.WIFI, DownloadRules.hold(auto, stingy, policy.copy(autoOnMobile = true)))
        assertTrue(DownloadRules.asksAboutMobile(Connection(NetworkKind.MOBILE), policy))
        assertTrue(!DownloadRules.asksAboutMobile(Connection(NetworkKind.ROAMING), policy))
    }

    @Test
    fun yoursRunFirstThenTheOldestRequestAndTheRunningOneCarriesOn() {
        val wifi = Connection(NetworkKind.WIFI)
        val policy = DownloadPolicy()
        val oldAuto = record(episode("s", "a"), DownloadOrigin.AUTO, DownloadState.QUEUED).copy(requestedAtMs = 1)
        val newChosen = record(episode("s", "b"), DownloadOrigin.CHOSEN, DownloadState.QUEUED).copy(requestedAtMs = 3)
        val oldChosen = record(episode("s", "c"), DownloadOrigin.CHOSEN, DownloadState.QUEUED).copy(requestedAtMs = 2)
        val records = listOf(oldAuto, newChosen, oldChosen).associateBy { it.key }
        assertEquals(oldChosen, DownloadRules.next(records, null, wifi, policy))
        assertEquals(oldAuto, DownloadRules.next(records, oldAuto.key, wifi, policy))
        assertNull(DownloadRules.next(records, null, Connection(NetworkKind.NONE), policy))
        assertTrue(DownloadRules.failsOn(wifi))
        assertTrue(!DownloadRules.failsOn(Connection(NetworkKind.NONE)))
    }

    @Test
    fun autoDownloadTakesTheFirstFewWithinTheLimit() {
        val upNext = listOf(sized("a", "1", 400), sized("b", "2", 400), sized("c", "3", 400), sized("d", "4", 10))
        val policy = DownloadPolicy(autoDownload = true, autoCount = 3)
        val plan = DownloadRules.autoPlan(upNext.asSequence(), emptyMap(), library(*upNext.toTypedArray()), policy)
        assertEquals(listOf("1", "2"), plan.fetch.map { it.guid }, "the third would pass 1 GB")
    }

    @Test
    fun offStartsNothingAndCancelsWhatItHasntFetched() {
        val a = sized("a", "1", 10)
        val b = sized("b", "2", 10)
        val records = listOf(record(a), record(b, state = DownloadState.QUEUED)).associateBy { it.key }
        val plan = DownloadRules.autoPlan(sequenceOf(a, b), records, library(a, b), DownloadPolicy())
        assertEquals(emptyList(), plan.fetch)
        assertEquals(listOf("2"), plan.drop.map { it.guid })
    }

    @Test
    fun chosenDownloadsDontCount() {
        val a = sized("a", "1", 900)
        val b = sized("b", "2", 900)
        val records = mapOf(a.key to record(a, DownloadOrigin.CHOSEN, bytes = 900 * mb))
        val plan = DownloadRules.autoPlan(sequenceOf(a, b), records, library(a, b), DownloadPolicy(autoDownload = true))
        assertEquals(listOf("2"), plan.fetch.map { it.guid })
    }

    @Test
    fun aNewerEpisodeOfAnEpisodicShowReplacesTheOlderOne() {
        val old = sized("news", "old", 10, daysAgo = 3)
        val new = sized("news", "new", 10, daysAgo = 1)
        val oldPart = sized("serial", "p1", 10, daysAgo = 3)
        val newPart = sized("serial", "p2", 10, daysAgo = 1)
        val records = listOf(record(old), record(oldPart)).associateBy { it.key }
        val plan = DownloadRules.autoPlan(
            sequenceOf(new, newPart), records, library(old, new, oldPart, newPart, serial = setOf("serial")),
            DownloadPolicy(autoDownload = true),
        )
        assertEquals(setOf("new", "p2"), plan.fetch.map { it.guid }.toSet())
        assertEquals(listOf("old"), plan.drop.map { it.guid }, "serial shows are left alone")
    }

    @Test
    fun whenFullTheOneFurthestBackMakesRoomEpisodicFirst() {
        val first = sized("a", "1", 300)
        val slipped = sized("b", "2", 300)
        val serial = sized("s", "3", 300)
        val gone = sized("e", "4", 300)
        val records = listOf(slipped, serial, gone).map { record(it, bytes = 300 * mb) }.associateBy { it.key }
        val plan = DownloadRules.autoPlan(
            sequenceOf(first, serial, slipped), records, library(first, slipped, serial, gone, serial = setOf("s")),
            DownloadPolicy(autoDownload = true, autoCount = 1),
        )
        assertEquals(listOf("1"), plan.fetch.map { it.guid })
        assertEquals(listOf("4"), plan.drop.map { it.guid }, "not in Up Next = furthest back; then the limit fits")
    }

    @Test
    fun autoDelete() {
        val rules = ListeningRules()
        val playedLongAgo = episode("s", "played").finished(daysAgo(2))
        val playedToday = episode("s", "today").finished(daysAgo(0))
        val unplayedOld = episode("s", "old")
        val unplayedNew = episode("s", "new")
        val expired = episode("s", "expired").at(10 * MINUTE_MS, daysAgo(200))
        val gone = episode("gone", "x")
        val lib = library(playedLongAgo, playedToday, unplayedOld, unplayedNew, expired)
        val records = listOf(
            record(playedLongAgo, DownloadOrigin.CHOSEN),
            record(playedToday),
            record(unplayedOld, completedDaysAgo = 200),
            record(unplayedNew),
            record(expired, DownloadOrigin.AUTO),
            record(gone),
        )
        assertEquals(
            setOf("played", "old", "expired", "x"),
            DownloadRules.toDelete(records, lib, rules, DownloadPolicy(), NOW_MS).map { it.guid }.toSet(),
        )
        val never = DownloadPolicy(deleteAfterPlayedDays = null, deleteUnplayedAfterDays = null)
        val kept = DownloadRules.toDelete(records, lib, rules, never, NOW_MS)
        assertEquals(setOf("expired", "x"), kept.map { it.guid }.toSet())
    }

    @Test
    fun keepingOneYouveHeardCountsFromTheKeep() {
        val heard = episode("s", "heard").finished(daysAgo(30))
        val records = listOf(record(heard, DownloadOrigin.CHOSEN, completedDaysAgo = 0))
        val deleted = DownloadRules.toDelete(records, library(heard), ListeningRules(), DownloadPolicy(), NOW_MS)
        assertEquals(emptyList(), deleted)
    }

    @Test
    fun leavingAShowDeletesItsAutoDownloadsOnly() {
        val auto = episode("s", "auto")
        val mine = episode("s", "mine")
        val lib = library(auto, mine, unsubscribed = setOf("s"))
        val records = listOf(record(auto), record(mine, DownloadOrigin.CHOSEN))
        val never = DownloadPolicy(deleteAfterPlayedDays = null, deleteUnplayedAfterDays = null)
        val deleted = DownloadRules.toDelete(records, lib, ListeningRules(), never, NOW_MS)
        assertEquals(listOf("auto"), deleted.map { it.guid })
    }
}
