package com.tileshell.feature.livetiles.health

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WalkClockTest {
    private fun clock() = WalkClock().apply { resume(0L) }

    /** One step report a second from [from] (exclusive) to [to] (inclusive), in seconds. */
    private fun WalkClock.walk(from: Int, to: Int) {
        for (s in from + 1..to) step(s * 1_000L, 2)
    }

    @Test fun `steady walking counts all of it`() {
        val c = clock()
        c.walk(0, 600)
        assertEquals(600_000L, c.walkedMs)
        assertEquals(601_000L, c.live(601_000L))
    }

    @Test fun `a break counts only for the few seconds before it is seen`() {
        val c = clock()
        c.walk(0, 60)
        // stands from 1:00 to 3:00
        assertEquals(65_000L, c.live(120_000L))
        assertEquals(65_000L, c.live(180_000L))
        c.step(181_000L, 2)
        assertEquals(65_000L, c.walkedMs)
        c.walk(181, 241)
        assertEquals(125_000L, c.walkedMs)
    }

    @Test fun `a late report of many steps is credited in full`() {
        val c = clock()
        c.step(30_000L, 55)
        assertEquals(30_000L, c.walkedMs)
    }

    @Test fun `a few steps after a long gap are not credited with the gap`() {
        val c = clock()
        c.step(120_000L, 8)
        assertEquals(8_000L, c.walkedMs)
    }

    @Test fun `the timer never goes back when steps arrive late`() {
        val c = clock()
        c.walk(0, 10)
        var last = c.live(30_000L)
        for (s in 11..30) {
            c.step(s * 1_000L, 2)
            val now = c.live(30_000L)
            assertTrue(now >= last)
            last = now
        }
        assertEquals(30_000L, last)
    }

    @Test fun `old or repeated reports add nothing`() {
        val c = clock()
        c.walk(0, 10)
        c.step(10_000L, 2)
        c.step(4_000L, 2)
        assertEquals(10_000L, c.walkedMs)
    }

    @Test fun `a pause is not walking and the walk carries on after it`() {
        val c = clock()
        c.walk(0, 60)
        c.pause(62_000L)
        assertEquals(62_000L, c.walkedMs)
        c.resume(600_000L)
        c.step(601_000L, 2)
        assertEquals(63_000L, c.walkedMs)
    }

    @Test fun `a pause after standing keeps the break out`() {
        val c = clock()
        c.walk(0, 60)
        c.pause(300_000L)
        assertEquals(65_000L, c.walkedMs)
    }

    @Test fun `standing with no steps at all counts for almost nothing`() {
        assertEquals(BREAK_AFTER_MS, clock().live(600_000L))
    }
}
