package com.tileshell.feature.livetiles.health

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ReminderLogicTest {
    private val z = ZoneId.of("UTC")
    private val day = 20_000L
    private fun at(d: Long, h: Int, m: Int = 0) = LocalDate.ofEpochDay(d).atTime(h, m).atZone(z).toInstant().toEpochMilli()

    @Test fun activeHours() {
        assertTrue(inActiveHours(8 * 60, 8 * 60, 22 * 60))
        assertFalse(inActiveHours(22 * 60, 8 * 60, 22 * 60))
        assertTrue(inActiveHours(23 * 60, 22 * 60, 6 * 60))
        assertTrue(inActiveHours(60, 22 * 60, 6 * 60))
        assertFalse(inActiveHours(12 * 60, 22 * 60, 6 * 60))
    }

    @Test fun nextWaterIsTheNextSlotOrTomorrowsStart() {
        assertEquals(at(day, 8), nextWaterTime(at(day, 6), 480, 1320, 120, z))
        assertEquals(at(day, 10), nextWaterTime(at(day, 8), 480, 1320, 120, z))
        assertEquals(at(day, 12), nextWaterTime(at(day, 10, 1), 480, 1320, 120, z))
        assertEquals(at(day + 1, 8), nextWaterTime(at(day, 20, 30), 480, 1320, 120, z))
        assertEquals(at(day + 1, 8), nextWaterTime(at(day, 23), 480, 1320, 120, z))
    }

    @Test fun waterSkippedAtGoalOutsideHoursAndWhenOffForTheDay() {
        assertTrue(waterDue(at(day, 12), 480, 1320, 3, 8, -1, z))
        assertFalse(waterDue(at(day, 12), 480, 1320, 8, 8, -1, z))
        assertFalse(waterDue(at(day, 23), 480, 1320, 3, 8, -1, z))
        assertFalse(waterDue(at(day, 12), 480, 1320, 3, 8, day, z))
        assertTrue(waterDue(at(day, 12), 480, 1320, 3, 8, day - 1, z))
    }

    @Test fun motionClockRunsFromTheLastGrowth() {
        var m = updateMotion(Motion(), 100, 1000, day)
        assertEquals(1000L, m.changedAt)
        m = updateMotion(m, 100, 5000, day)
        assertEquals(1000L, m.changedAt)
        m = updateMotion(m, 150, 6000, day)
        assertEquals(6000L, m.changedAt)
        m = updateMotion(m, 10, 7000, day) // counter reset: no growth
        assertEquals(6000L, m.changedAt)
        m = updateMotion(m, 5, 8000, day + 1)
        assertEquals(8000L, m.changedAt)
    }

    @Test fun moveNudgeRules() {
        val now = at(day, 14)
        val still = Motion(500, now - 61 * 60_000L, day)
        fun due(m: Motion = still, walk: Boolean = false, snooze: Long = 0, off: Long = -1, nudge: Long = 0, t: Long = now) =
            moveDue(t, m, 60, 480, 1320, walk, snooze, off, nudge, z)
        assertTrue(due())
        assertFalse(due(m = Motion(500, now - 30 * 60_000L, day)))
        assertFalse(due(walk = true))
        assertFalse(due(snooze = now + 1))
        assertFalse(due(off = day))
        assertFalse(due(nudge = now - 10 * 60_000L))
        assertTrue(due(nudge = now - 61 * 60_000L))
        assertFalse(due(t = at(day, 23)))
        assertFalse(due(m = Motion()))
    }

    @Test fun waterLineAndGlassCount() {
        assertEquals("5 of 8 glasses · 1.25 l", waterLine(5, 8, 250))
        assertEquals("4 of 8 glasses · 1 l", waterLine(4, 8, 250))
        assertEquals(0, addGlass(0, -1))
        assertEquals(4, addGlass(3, 1))
    }
}
