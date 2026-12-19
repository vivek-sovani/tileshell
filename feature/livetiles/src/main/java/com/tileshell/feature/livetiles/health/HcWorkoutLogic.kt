package com.tileshell.feature.livetiles.health

import androidx.health.connect.client.records.ExerciseSessionRecord
import java.util.Locale

/**
 * Workouts from Health Connect, the pure part: which exercise types count (walk and run, decision 11), the list filter,
 * splits from distance or route, speed and elevation from the route's altitude. Unit-tested.
 */

enum class HcKind(val label: String) { WALK("walk"), RUN("run") }

/** Walking and running (treadmill too); every other type is left for a later release. */
fun kindOfExerciseType(type: Int): HcKind? = when (type) {
    ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> HcKind.WALK
    ExerciseSessionRecord.EXERCISE_TYPE_RUNNING, ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL -> HcKind.RUN
    else -> null
}

/** One workout in the list. [id] is Health Connect's record id. */
data class HcWorkout(val id: String, val kind: HcKind, val title: String, val startMs: Long, val endMs: Long, val sourcePackage: String, val source: String) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
}

enum class HcWorkoutFilter(val label: String) { ALL("all"), WALKS("walks"), RUNS("runs") }

/** Newest first, narrowed by [filter]. */
fun filterWorkouts(all: List<HcWorkout>, filter: HcWorkoutFilter): List<HcWorkout> =
    all.filter { filter == HcWorkoutFilter.ALL || (filter == HcWorkoutFilter.WALKS && it.kind == HcKind.WALK) || (filter == HcWorkoutFilter.RUNS && it.kind == HcKind.RUN) }
        .sortedByDescending { it.startMs }

/** The name shown: the app's own title for the session, else "walk" / "run". */
fun workoutTitle(kind: HcKind, appTitle: String?): String = appTitle?.trim()?.takeIf { it.isNotEmpty() }?.lowercase() ?: kind.label

/** A point of a route read from another app; altitude when the app wrote it. */
data class HcRoutePoint(val lat: Double, val lon: Double, val altitudeM: Double?, val timeMs: Long)

/** A stretch of distance covered between two instants (a Health Connect distance record). */
data class DistanceSpan(val startMs: Long, val endMs: Long, val meters: Double)

/** A speed sample, metres a second. */
data class SpeedSample(val timeMs: Long, val mps: Double)

/** Cumulative (time, metres) points from distance records, each record spread evenly over its own span. */
fun cumulativeFromSpans(spans: List<DistanceSpan>): List<Pair<Long, Double>> {
    var total = 0.0
    val out = mutableListOf<Pair<Long, Double>>()
    spans.filter { it.meters > 0 }.sortedBy { it.startMs }.forEach { s ->
        if (out.isEmpty()) out += s.startMs to 0.0
        // Nothing is walked between two records: hold the total flat through a gap.
        else if (s.startMs > out.last().first) out += s.startMs to total
        total += s.meters
        out += s.endMs.coerceAtLeast(s.startMs) to total
    }
    return out
}

/**
 * Cumulative (time, metres) points from speed samples (trapezoid). When [totalM] is known the curve is scaled to end
 * there, so it keeps the shape of the speed but the right distance. Gaps over two minutes count as standing still.
 */
fun cumulativeFromSpeed(samples: List<SpeedSample>, totalM: Double? = null): List<Pair<Long, Double>> {
    val s = samples.sortedBy { it.timeMs }
    if (s.size < 2) return emptyList()
    var total = 0.0
    val out = mutableListOf(s.first().timeMs to 0.0)
    for (i in 1 until s.size) {
        val dt = (s[i].timeMs - s[i - 1].timeMs) / 1000.0
        if (dt in 0.0..120.0) total += (s[i].mps + s[i - 1].mps) / 2 * dt
        out += s[i].timeMs to total
    }
    if (total <= 0.0) return emptyList()
    val k = if (totalM != null && totalM > 0) totalM / total else 1.0
    return out.map { it.first to it.second * k }
}

/** Cumulative (time, metres) points along a route. */
fun cumulativeFromRoute(points: List<HcRoutePoint>): List<Pair<Long, Double>> {
    if (points.isEmpty()) return emptyList()
    var total = 0.0
    val out = mutableListOf(points.first().timeMs to 0.0)
    for (i in 1 until points.size) {
        total += distanceMeters(points[i - 1].lat, points[i - 1].lon, points[i].lat, points[i].lon)
        out += points[i].timeMs to total
    }
    return out
}

/**
 * Times, in ms, each whole [intervalM] took, from cumulative (time, metres) points: the instant a split's distance is
 * reached is interpolated between the two points around it. The part after the last full split is left out.
 */
fun splitDurations(cum: List<Pair<Long, Double>>, intervalM: Double): List<Long> {
    if (cum.size < 2 || intervalM <= 0) return emptyList()
    val out = mutableListOf<Long>()
    var next = intervalM
    var lastT = cum.first().first
    for (i in 1 until cum.size) {
        val (t0, d0) = cum[i - 1]
        val (t1, d1) = cum[i]
        while (d1 >= next && d1 > d0) {
            val t = t0 + ((next - d0) / (d1 - d0) * (t1 - t0)).toLong()
            out += t - lastT
            lastT = t
            next += intervalM
        }
    }
    return out
}

/** Climb along a route from its altitudes, with the same smoothing the walk's barometer uses; 0 when there is no altitude. */
fun ascentFromRoute(points: List<HcRoutePoint>): Int {
    val alts = points.mapNotNull { it.altitudeM }
    if (alts.size < 2) return 0
    val t = AscentTracker()
    alts.forEach { t.add(it) }
    return t.ascentMeters.toInt()
}

/** Altitude profile for a chart: (metres along the route, altitude), thinned to at most [max] points. */
fun elevationProfile(points: List<HcRoutePoint>, max: Int = 120): List<Pair<Double, Double>> {
    val cum = cumulativeFromRoute(points)
    val all = points.indices.mapNotNull { i -> points[i].altitudeM?.let { cum[i].second to it } }
    if (all.size <= max) return all
    val step = all.size.toDouble() / max
    return (0 until max).map { all[(it * step).toInt()] } + all.last()
}

/** Average speed in m/s from a distance and a time, or null with no time. */
fun averageMps(meters: Double, durationMs: Long): Double? = if (durationMs <= 0 || meters <= 0) null else meters / (durationMs / 1000.0)

/** "5.4 km/h" or "3.4 mph". */
fun speedText(mps: Double, imperial: Boolean): String =
    if (imperial) String.format(Locale.US, "%.1f mph", mps * 2.236936) else String.format(Locale.US, "%.1f km/h", mps * 3.6)

/** Pace "5:32 /km" (or /mi) from a speed in m/s; null when standing still. */
fun paceFromMps(mps: Double, imperial: Boolean): String? {
    if (mps <= 0.2) return null
    val secondsPer = (if (imperial) 1609.344 else 1000.0) / mps
    val s = secondsPer.toInt()
    return String.format(Locale.US, "%d:%02d %s", s / 60, s % 60, if (imperial) "/mi" else "/km")
}

/** Speed samples averaged into [buckets] equal slices of the workout, for a small bar chart (0 where a slice has none). */
fun speedBuckets(samples: List<SpeedSample>, startMs: Long, endMs: Long, buckets: Int = 24): List<Double> {
    if (endMs <= startMs || buckets <= 0) return emptyList()
    val width = (endMs - startMs).toDouble() / buckets
    val sums = DoubleArray(buckets)
    val counts = IntArray(buckets)
    samples.forEach { s ->
        if (s.timeMs < startMs || s.timeMs > endMs) return@forEach
        val i = ((s.timeMs - startMs) / width).toInt().coerceIn(0, buckets - 1)
        sums[i] += s.mps
        counts[i]++
    }
    return (0 until buckets).map { if (counts[it] == 0) 0.0 else sums[it] / counts[it] }
}

/**
 * Calories shown: the source's figure when it wrote one, else TileShell's estimate, never both (decision 8). Returns
 * the number and whether it is an estimate.
 */
fun workoutKcal(sourceKcal: Double?, estimate: () -> Int): Pair<Int, Boolean> =
    if (sourceKcal != null && sourceKcal > 0) sourceKcal.toInt() to false else estimate() to true


/** A value at a moment, for the overlaid line chart. */
data class TimedValue(val timeMs: Long, val value: Double)

/** Energy spans (start, end, kcal) as a running total: 0 at [startMs], rising to each span's end. */
fun cumulativeKcal(spans: List<Triple<Long, Long, Double>>, startMs: Long): List<TimedValue> {
    if (spans.isEmpty()) return emptyList()
    var total = 0.0
    val out = mutableListOf(TimedValue(startMs, 0.0))
    spans.sortedBy { it.second }.forEach { (_, end, kcal) -> total += kcal; out.add(TimedValue(end.coerceAtLeast(startMs), total)) }
    return out
}

/** Samples averaged into [n] slices of the workout; null where a slice has none (the line skips it). */
fun bucketValues(samples: List<TimedValue>, startMs: Long, endMs: Long, n: Int = 60): List<Double?> {
    if (endMs <= startMs || n <= 0) return emptyList()
    val width = (endMs - startMs).toDouble() / n
    val sums = DoubleArray(n)
    val counts = IntArray(n)
    samples.forEach { s ->
        if (s.timeMs < startMs || s.timeMs > endMs) return@forEach
        val i = ((s.timeMs - startMs) / width).toInt().coerceIn(0, n - 1)
        sums[i] += s.value
        counts[i]++
    }
    return (0 until n).map { if (counts[it] == 0) null else sums[it] / counts[it] }
}


/**
 * Whether distance records are fine enough to time splits from: a record is spread evenly over its span, so a few long
 * records (one for the whole walk, say) would make every split read the same. Each must cover at most [maxMeters].
 */
fun spansFineEnough(spans: List<DistanceSpan>, maxMeters: Double = 500.0): Boolean {
    val real = spans.filter { it.meters > 0 }
    return real.size >= 4 && real.all { it.meters <= maxMeters }
}
