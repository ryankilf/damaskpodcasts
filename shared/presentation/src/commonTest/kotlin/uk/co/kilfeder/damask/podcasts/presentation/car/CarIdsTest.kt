package uk.co.kilfeder.damask.podcasts.presentation.car

import uk.co.kilfeder.damask.podcasts.presentation.episodes.EpisodeId
import uk.co.kilfeder.damask.podcasts.presentation.playback.PlaySource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CarIdsTest {
    private fun roundTrip(node: CarNode) = assertEquals(node, CarIds.parse(CarIds.of(node)))

    @Test
    fun everyKindOfRowRoundTrips() {
        roundTrip(CarNode.Root)
        CarTab.entries.forEach { roundTrip(CarNode.Tab(it)) }
        roundTrip(CarNode.Genre("apple:history"))
        roundTrip(CarNode.Show("6b1c-show"))
    }

    @Test
    fun episodesKeepTheirList() {
        val id = EpisodeId("show-1", "guid-1")
        roundTrip(CarNode.Episode(id, PlaySource.UpNext))
        roundTrip(CarNode.Episode(id, PlaySource.Resume))
        roundTrip(CarNode.Episode(id, PlaySource.Genre("apple:comedy")))
        roundTrip(CarNode.Episode(id, PlaySource.Show("show-1")))
    }

    @Test
    fun slashesAndPercentsInGuidsSurvive() {
        roundTrip(CarNode.Episode(EpisodeId("s", "https://example.com/ep/12?x=50%"), PlaySource.UpNext))
    }

    @Test
    fun unknownIdsAreNothing() {
        assertNull(CarIds.parse("tab/played"))
        assertNull(CarIds.parse("ep/x/a/b"))
        assertNull(CarIds.parse(""))
    }
}
