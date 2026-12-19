package com.tileshell.feature.livetiles.health

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthConnectReadLogicTest {
    private val zone = ZoneId.of("UTC")
    private fun at(day: Long, h: Int, m: Int = 0) = LocalDate.ofEpochDay(day).atTime(h, m).atZone(zone).toInstant().toEpochMilli()

    @Test fun stepsAndSleepNeedAvailabilityGrantAndChoice() {
        val all = HcType.entries.toSet()
        assertTrue(hcStepsOn(true, HcAvailability.AVAILABLE, all, all))
        assertFalse(hcStepsOn(false, HcAvailability.AVAILABLE, all, all))
        assertFalse(hcStepsOn(true, HcAvailability.NOT_INSTALLED, all, all))
        assertFalse(hcStepsOn(true, HcAvailability.AVAILABLE, setOf(HcType.SLEEP), all))
        assertFalse(hcStepsOn(true, HcAvailability.AVAILABLE, all, setOf(HcType.SLEEP)))
        assertTrue(hcSleepOn(true, HcAvailability.AVAILABLE, setOf(HcType.SLEEP), setOf(HcType.SLEEP)))
        assertFalse(hcSleepOn(true, HcAvailability.AVAILABLE, setOf(HcType.STEPS), all))
    }

    @Test fun healthConnectDaysReplaceLocalOnes() {
        val local = listOf(DaySteps(1, 100), DaySteps(2, 200), DaySteps(3, 300))
        val hc = listOf(DaySteps(2, 900), DaySteps(4, 400))
        assertEquals(listOf(DaySteps(1, 100), DaySteps(2, 900), DaySteps(3, 300), DaySteps(4, 400)), overlayDays(local, hc))
        assertEquals(local, overlayDays(local, emptyList()))
    }

    @Test fun healthConnectHoursReplaceOnlyTheirDays() {
        val local = HourlySteps(hours = mapOf(5L to 10, 24L + 3 to 20))
        val out = overlayHourly(local, mapOf(24L + 8 to 99), setOf(1L))
        assertEquals(10, out.hours[5L])
        assertNull(out.hours[27L])
        assertEquals(99, out.hours[32L])
        assertEquals(local, overlayHourly(local, mapOf(32L to 1), emptySet()))
    }

    @Test fun lastNightIsTheLongestSessionEndingInTheWindow() {
        val day = 20_000L
        val night = HcSleep(at(day - 1, 23), at(day, 6, 30), listOf(UseSpan(at(day, 2), at(day, 2, 20)), UseSpan(at(day, 7), at(day, 8))), "Watch")
        val nap = HcSleep(at(day - 1, 15), at(day - 1, 16), emptyList(), "Watch")
        val short = HcSleep(at(day, 4), at(day, 5), emptyList(), "Other")
        val e = hcNight(listOf(nap, short, night), day, zone)!!
        assertTrue(e.real)
        assertEquals("Watch", e.source)
        assertEquals(at(day - 1, 23), e.start)
        assertEquals(1, e.pickups.size)
        assertNull(hcNight(listOf(nap), day, zone))
    }

    @Test fun realNightsWinAndEstimatesFillTheRest() {
        val a = SleepEstimate(1, 2, emptyList())
        val r = SleepEstimate(3, 4, emptyList(), real = true)
        assertEquals(listOf(r, a, null), mergeNights(listOf(r, null, null), listOf(a, a, null)))
    }
}
