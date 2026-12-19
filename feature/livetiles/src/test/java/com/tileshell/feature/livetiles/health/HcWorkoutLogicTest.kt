package com.tileshell.feature.livetiles.health

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HcWorkoutLogicTest {
    private fun w(id: String, kind: HcKind, start: Long) = HcWorkout(id, kind, kind.label, start, start + 1000, "p", "App")

    @Test fun onlyWalkingAndRunningCount() {
        assertEquals(HcKind.WALK, kindOfExerciseType(79))
        assertEquals(HcKind.RUN, kindOfExerciseType(56))
        assertEquals(HcKind.RUN, kindOfExerciseType(57))
        assertNull(kindOfExerciseType(8)) // biking
    }

    @Test fun filterKeepsKindAndSortsNewestFirst() {
        val all = listOf(w("a", HcKind.WALK, 1), w("b", HcKind.RUN, 3), w("c", HcKind.WALK, 2))
        assertEquals(listOf("b", "c", "a"), filterWorkouts(all, HcWorkoutFilter.ALL).map { it.id })
        assertEquals(listOf("c", "a"), filterWorkouts(all, HcWorkoutFilter.WALKS).map { it.id })
        assertEquals(listOf("b"), filterWorkouts(all, HcWorkoutFilter.RUNS).map { it.id })
    }

    @Test fun titleFallsBackToKind() {
        assertEquals("morning jog", workoutTitle(HcKind.RUN, " Morning Jog "))
        assertEquals("walk", workoutTitle(HcKind.WALK, " "))
        assertEquals("run", workoutTitle(HcKind.RUN, null))
    }

    @Test fun splitsInterpolateWithinARecord() {
        // 2.5 km in 25 min, even pace: two full 1 km splits of 10 min each.
        val cum = cumulativeFromSpans(listOf(DistanceSpan(0, 25 * 60_000L, 2500.0)))
        assertEquals(listOf(600_000L, 600_000L), splitDurations(cum, 1000.0))
    }

    @Test fun splitsAcrossSeveralRecordsWithChangingPace() {
        val cum = cumulativeFromSpans(listOf(DistanceSpan(0, 300_000, 1000.0), DistanceSpan(300_000, 900_000, 1000.0)))
        assertEquals(listOf(300_000L, 600_000L), splitDurations(cum, 1000.0))
    }

    @Test fun noSplitUnderOneInterval() {
        assertTrue(splitDurations(cumulativeFromSpans(listOf(DistanceSpan(0, 1000, 400.0))), 1000.0).isEmpty())
        assertTrue(splitDurations(emptyList(), 1000.0).isEmpty())
    }

    @Test fun ascentFromAltitudesAndNoneWithout() {
        val up = (0..60).map { HcRoutePoint(0.0, it * 0.0001, 100.0 + it * 0.5, it * 1000L) }
        assertTrue(ascentFromRoute(up) in 20..32)
        assertEquals(0, ascentFromRoute(up.map { it.copy(altitudeM = null) }))
        assertEquals(0, ascentFromRoute(up.take(1)))
    }

    @Test fun profileHasAltitudesOnly() {
        val pts = listOf(HcRoutePoint(0.0, 0.0, 10.0, 0), HcRoutePoint(0.0, 0.001, null, 1), HcRoutePoint(0.0, 0.002, 12.0, 2))
        val p = elevationProfile(pts)
        assertEquals(2, p.size)
        assertEquals(10.0, p[0].second, 0.0)
    }

    @Test fun speedAndPace() {
        assertEquals("10.8 km/h", speedText(3.0, false))
        assertEquals("6.7 mph", speedText(3.0, true))
        assertEquals("5:33 /km", paceFromMps(3.0, false))
        assertNull(paceFromMps(0.0, false))
        assertEquals(2.0, averageMps(1000.0, 500_000)!!, 1e-9)
        assertNull(averageMps(0.0, 1000))
    }

    @Test fun speedBucketsAverageAndZeroFill() {
        val s = listOf(SpeedSample(10, 2.0), SpeedSample(20, 4.0), SpeedSample(90, 5.0))
        val b = speedBuckets(s, 0, 100, 2)
        assertEquals(3.0, b[0], 1e-9)
        assertEquals(5.0, b[1], 1e-9)
        assertEquals(0.0, speedBuckets(s, 0, 100, 4)[1], 1e-9)
    }

    @Test fun sourceCaloriesWinElseEstimate() {
        assertEquals(250 to false, workoutKcal(250.4) { 999 })
        assertEquals(120 to true, workoutKcal(null) { 120 })
        assertEquals(120 to true, workoutKcal(0.0) { 120 })
    }
}

class HcSeriesTest {
    @org.junit.Test fun kcalIsRunningTotal() {
        val c = cumulativeKcal(listOf(Triple(0L, 1000L, 10.0), Triple(1000L, 2000L, 5.0)), 0L)
        org.junit.Assert.assertEquals(listOf(0.0, 10.0, 15.0), c.map { it.value })
    }
    @org.junit.Test fun bucketsSkipGaps() {
        val b = bucketValues(listOf(TimedValue(0, 2.0), TimedValue(10, 4.0), TimedValue(90, 8.0)), 0, 100, 10)
        org.junit.Assert.assertEquals(2.0, b[0]!!, 1e-9)
        org.junit.Assert.assertEquals(4.0, b[1]!!, 1e-9)
        org.junit.Assert.assertNull(b[5])
        org.junit.Assert.assertEquals(8.0, b[9]!!, 1e-9)
    }
}

class HcSplitsSourceTest {
    @org.junit.Test fun coarseRecordsAreNotUsed() {
        org.junit.Assert.assertFalse(spansFineEnough(listOf(DistanceSpan(0, 3_600_000, 5000.0))))
        org.junit.Assert.assertFalse(spansFineEnough((0 until 5).map { DistanceSpan(it * 600_000L, (it + 1) * 600_000L, 1000.0) }))
        org.junit.Assert.assertTrue(spansFineEnough((0 until 20).map { DistanceSpan(it * 60_000L, (it + 1) * 60_000L, 250.0) }))
    }
    @org.junit.Test fun gapsStayFlat() {
        val c = cumulativeFromSpans(listOf(DistanceSpan(0, 1000, 10.0), DistanceSpan(5000, 6000, 10.0)))
        org.junit.Assert.assertEquals(listOf(0.0, 10.0, 10.0, 20.0), c.map { it.second })
    }
}

class HcWalkWriteLogicTest {
    @org.junit.Test fun routeKeepsOnlyPointsInsideTheSession() {
        val pts = listOf(RoutePoint(1.0, 1.0, 50), RoutePoint(1.0, 1.1, 150), RoutePoint(1.0, 1.2, 120), RoutePoint(1.0, 1.3, 400))
        val r = routeForSession(pts, 100, 300)
        org.junit.Assert.assertEquals(listOf(120L, 150L), r.map { it.timeMs })
        org.junit.Assert.assertTrue(routeForSession(pts, 100, 130).isEmpty())
    }
    @org.junit.Test fun idIsStable() { org.junit.Assert.assertEquals("tileshell-walk-5", hcClientId(5)) }
    @org.junit.Test fun emptyWalkNotSent() {
        org.junit.Assert.assertFalse(walkWorthSending(Walk(10, 10, 0, 5, 0)))
        org.junit.Assert.assertTrue(walkWorthSending(Walk(10, 5000, 4000, 0, 0, meters = 20)))
    }

    @org.junit.Test
    fun speedGivesSplitsWhenNothingElse() {
        val samples = (0..600).map { SpeedSample(it * 1000L, if (it < 300) 2.0 else 1.0) }
        val cum = cumulativeFromSpeed(samples, 900.0)
        org.junit.Assert.assertEquals(900.0, cum.last().second, 1.0)
        val t = splitDurations(cum, 300.0)
        org.junit.Assert.assertTrue(t.size == 3 && t[0] < t[2])
    }
}
