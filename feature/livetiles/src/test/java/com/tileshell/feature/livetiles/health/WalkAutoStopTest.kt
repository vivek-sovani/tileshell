package com.tileshell.feature.livetiles.health

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WalkAutoStopTest {
    private val m = 60_000L

    @Test fun `event time is used when it is recent`() {
        assertEquals(95_000L, stepEventTimeMs(95_000L * 1_000_000L, 100_000L))
    }

    @Test fun `a future or very old or missing stamp falls back to delivery time`() {
        assertEquals(100_000L, stepEventTimeMs(200_000L * 1_000_000L, 100_000L))
        assertEquals(1_000_000L, stepEventTimeMs(1_000L * 1_000_000L, 1_000_000L))
        assertEquals(100_000L, stepEventTimeMs(0L, 100_000L))
    }

    @Test fun `idle counts from the last step, or from the start when no step yet`() {
        assertEquals(2 * m, walkIdleMs(10 * m, 8 * m, 1 * m))
        assertEquals(4 * m, walkIdleMs(10 * m, 0L, 6 * m))
        // a step before a resume does not make the walk idle since then
        assertEquals(1 * m, walkIdleMs(10 * m, 3 * m, 9 * m))
        assertEquals(0L, walkIdleMs(10 * m, 11 * m, 0L))
    }

    @Test fun `stops at the chosen minutes, never when off`() {
        assertFalse(shouldAutoStop(5 * m - 1, 5))
        assertTrue(shouldAutoStop(5 * m, 5))
        assertTrue(shouldAutoStop(3 * m, 3))
        assertFalse(shouldAutoStop(60 * m, 0))
    }

    @Test fun `warning shows after a minute of standing`() {
        assertNull(idleNote(59_000L, 5))
        assertNull(idleNote(3 * m, 0))
        assertEquals("no steps for 2 min · ends at 5", idleNote(2 * m + 30_000L, 5))
    }

    @Test fun `summary names the minutes and the walk`() {
        val walk = Walk(0L, 0L, 34 * m + 10_000L, 4210, 0, 2900, emptyList(), false, 0)
        val (title, text) = autoStopSummary(walk, 5, "2.9 km")
        assertEquals("walk ended · no steps for 5 min", title)
        assertEquals("34:10 · 4,210 steps · 2.9 km", text)
    }
}
