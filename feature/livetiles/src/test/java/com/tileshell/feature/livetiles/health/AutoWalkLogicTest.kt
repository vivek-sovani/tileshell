package com.tileshell.feature.livetiles.health

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AutoWalkLogicTest {
    private val m = 60_000L
    private val now = 100 * m

    /** One-minute spans ending at [now]; the last number is the minute just before. */
    private fun spans(vararg steps: Int) = steps.mapIndexed { i, s ->
        val start = now - (steps.size - i) * m
        StepSpan(start, start + m, s)
    }

    @Test fun `takes the walking leading up to the start`() {
        val e = walkedBefore(spans(0, 0, 100, 110, 100), now)!!
        assertEquals(310, e.steps)
        assertEquals(180_000L, e.activeMs)
        assertEquals(now - 3 * m, e.startMs)
    }

    @Test fun `a short stop stays in the walk and counts no time`() {
        val e = walkedBefore(spans(100, 0, 0, 100), now)!!
        assertEquals(200, e.steps)
        assertEquals(120_000L, e.activeMs)
    }

    @Test fun `three quiet minutes separate an earlier walk`() {
        assertEquals(100, walkedBefore(spans(100, 100, 0, 0, 0, 100), now)!!.steps)
    }

    @Test fun `a stop of two minutes is still the same walk`() {
        assertEquals(200, walkedBefore(spans(100, 0, 0, 100), now)!!.steps)
    }

    @Test fun `while watching, a walk ended a while ago does not count`() {
        assertNull(walkedBefore(spans(100, 100, 0, 0, 0, 0), now, latestQuietMs = WALK_BREAK_MS))
    }

    @Test fun `asks only after the chosen walking time`() {
        assertEquals(AskStep.WAIT, askStep(2 * m, 0, 3 * m, 2 * m))
        assertEquals(AskStep.ASK, askStep(3 * m, 0, 3 * m, 4 * m))
        assertEquals(AskStep.WAIT, askStep(4 * m, 0, 5 * m, 6 * m))
    }

    @Test fun `a stop up to two minutes is waited through, a longer one gives up`() {
        assertEquals(AskStep.WAIT, askStep(2 * m, 2 * m, 3 * m, 4 * m))
        assertEquals(AskStep.GIVE_UP, askStep(2 * m, 2 * m + 1, 3 * m, 5 * m))
        assertEquals(AskStep.GIVE_UP, askStep(1 * m, 0, 3 * m, WATCH_MAX_MS + 1))
    }

    @Test fun `a tap some minutes after stopping still counts it`() {
        assertEquals(200, walkedBefore(spans(100, 100, 0, 0, 0, 0, 0), now)!!.steps)
    }

    @Test fun `walking long past is not taken`() {
        assertNull(walkedBefore(spans(100, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0), now))
        assertNull(walkedBefore(spans(10, 5, 0), now))
        assertNull(walkedBefore(emptyList(), now))
    }

    @Test fun `nothing before the last saved walk`() {
        assertEquals(100, walkedBefore(spans(100, 100, 100), now, now - m)!!.steps)
    }

    @Test fun `the walk starts where the first minute's steps would`() {
        assertEquals(now - m - 30_000L, walkedBefore(spans(50, 100), now)!!.startMs)
    }

    @Test fun `split times are spread evenly over what was walked`() {
        assertEquals(listOf(600_000L, 1_200_000L), earlierSplits(2500.0, 1_500_000L, 1000.0))
        assertEquals(emptyList<Long>(), earlierSplits(400.0, 300_000L, 1000.0))
    }
}
