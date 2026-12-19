package com.tileshell.feature.livetiles.health

import java.time.ZoneId

/**
 * Health Connect data on the existing pages, the pure part: when it replaces the phone's own sensors, how its days
 * and hours overlay the local history (in memory only, nothing is saved), and which sleep session is "last night".
 * Decisions 1, 4, 7, 9 in design/mockups/health-connect/DECISIONS.md.
 */

/** Whether the steps pages read Health Connect (and so skip TileShell's own step sensor). */
fun hcStepsOn(enabled: Boolean, availability: HcAvailability, granted: Set<HcType>, chosen: Set<HcType>): Boolean =
    enabled && availability == HcAvailability.AVAILABLE && HcType.STEPS in granted && HcType.STEPS in chosen

/** Same for sleep: a real session is looked for only when this is on. */
fun hcSleepOn(enabled: Boolean, availability: HcAvailability, granted: Set<HcType>, chosen: Set<HcType>): Boolean =
    enabled && availability == HcAvailability.AVAILABLE && HcType.SLEEP in granted && HcType.SLEEP in chosen

/** Health Connect's days win over the local history for the days it has; other local days stay. Ascending. */
fun overlayDays(local: List<DaySteps>, hc: List<DaySteps>): List<DaySteps> {
    if (hc.isEmpty()) return local
    val days = hc.map { it.epochDay }.toSet()
    return (local.filterNot { it.epochDay in days } + hc).sortedBy { it.epochDay }
}

/** Health Connect's hours replace the local ones for the days they cover. */
fun overlayHourly(local: HourlySteps, hcHours: Map<Long, Int>, hcDays: Set<Long>): HourlySteps {
    if (hcDays.isEmpty()) return local
    val kept = local.hours.filterKeys { Math.floorDiv(it, 24L) !in hcDays }
    return local.copy(hours = kept + hcHours.filterKeys { Math.floorDiv(it, 24L) in hcDays })
}

/** A sleep session from Health Connect: its span, the app that wrote it, and the awake spans inside it. */
data class HcSleep(val start: Long, val end: Long, val awake: List<UseSpan>, val source: String)

/**
 * The session that is the night ending on morning [epochDay]: of the sessions that end in the night window (8 pm
 * before to noon), the longest. Awake spans become the "pick-ups". Naps in the afternoon fall outside the window.
 */
fun hcNight(sessions: List<HcSleep>, epochDay: Long, zone: ZoneId = ZoneId.systemDefault()): SleepEstimate? {
    val (from, to) = nightWindow(epochDay, zone)
    val s = sessions.filter { it.end in from..to && it.end > it.start }.maxByOrNull { it.end - it.start } ?: return null
    return SleepEstimate(
        start = s.start,
        end = s.end,
        pickups = s.awake.filter { it.start >= s.start && it.end <= s.end },
        real = true,
        source = s.source,
    )
}

/** The week's nights, Monday first, a real session where there is one and [fallback] (the estimates) where not. */
fun mergeNights(real: List<SleepEstimate?>, fallback: List<SleepEstimate?>): List<SleepEstimate?> =
    fallback.indices.map { real.getOrNull(it) ?: fallback[it] }

/** Hour index (hours since 1970, local) of an instant given as epoch millis. */
fun hourOfMillis(millis: Long, zone: ZoneId = ZoneId.systemDefault()): Long = hourIndex(millis, zone)
