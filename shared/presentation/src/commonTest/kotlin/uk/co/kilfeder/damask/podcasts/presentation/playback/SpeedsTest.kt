package uk.co.kilfeder.damask.podcasts.presentation.playback

import kotlin.test.Test
import kotlin.test.assertEquals

class SpeedsTest {
    @Test
    fun stepsUpThenWraps() {
        assertEquals(1.2f, Speeds.CAR.next(1f))
        assertEquals(1f, Speeds.CAR.next(1.5f))
        assertEquals(0.8f, Speeds.PLAYER.next(2f))
    }

    @Test
    fun aSpeedOffTheCarsStepsMovesToTheNextOne() {
        // Set to 1.8× on the phone: the car's next press goes back round to 1×.
        assertEquals(1f, Speeds.CAR.next(1.8f))
        // A float that's nearly a step counts as that step.
        assertEquals(1.5f, Speeds.CAR.next(1.2000001f))
    }

    @Test
    fun theStepOfASpeedIsTheHighestAtOrBelowIt() {
        assertEquals(0, Speeds.CAR.stepOf(0.8f))
        assertEquals(1, Speeds.CAR.stepOf(1.19999f))
        assertEquals(2, Speeds.CAR.stepOf(2f))
    }
}
