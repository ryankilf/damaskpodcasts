package uk.co.kilfeder.damask.podcasts.presentation.discover

import uk.co.kilfeder.damask.podcasts.core.feed.FeedProblem
import kotlin.test.Test
import kotlin.test.assertEquals

class FeedProblemUiTest {
    @Test
    fun everyProblemCoreNamesHasWordsInTheUi() {
        assertEquals(FeedProblem.entries.map { it.name }, FeedProblemUi.entries.map { it.name })
        FeedProblem.entries.forEach { assertEquals(it.name, it.toUi().name) }
    }

    @Test
    fun noReasonIsOther() {
        assertEquals(FeedProblemUi.OTHER, null.toUi())
    }
}
