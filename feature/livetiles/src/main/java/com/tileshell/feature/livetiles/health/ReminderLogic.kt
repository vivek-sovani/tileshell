package com.tileshell.feature.livetiles.health

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Water and movement reminders, the pure part (design: docs/DECISIONS.md "Water and movement reminders").
 * Times are minutes after local midnight; everything here is unit-tested.
 */

const val DEFAULT_ACTIVE_START = 8 * 60
const val DEFAULT_ACTIVE_END = 22 * 60
const val DEFAULT_WATER_INTERVAL_MIN = 120
const val DEFAULT_GLASSES_GOAL = 8
const val DEFAULT_GLASS_ML = 250
const val DEFAULT_IDLE_MIN = 60
const val SNOOZE_MIN = 30

val WATER_INTERVAL_CHOICES = listOf(60, 90, 120, 180)
val IDLE_CHOICES = listOf(30, 45, 60, 90)
val GLASS_GOAL_CHOICES = listOf(6, 8, 10, 12)
val GLASS_ML_CHOICES = listOf(200, 250, 330, 500)

/** Whether [minuteOfDay] is inside the active hours (start inclusive, end exclusive). A window past midnight wraps. */
fun inActiveHours(minuteOfDay: Int, startMin: Int, endMin: Int): Boolean =
    if (startMin <= endMin) minuteOfDay in startMin until endMin else minuteOfDay >= startMin || minuteOfDay < endMin

fun minuteOfDay(ms: Long, zone: ZoneId = ZoneId.systemDefault()): Int {
    val t = Instant.ofEpochMilli(ms).atZone(zone)
    return t.hour * 60 + t.minute
}

/**
 * The next water reminder strictly after [nowMs]: slots start at the active start and repeat every [intervalMin] up
 * to (not including) the end. After the last slot of the day it is the next day's start. A start equal to the end
 * (a window past midnight is not supported for slots) is treated as the default window.
 */
fun nextWaterTime(nowMs: Long, startMin: Int, endMin: Int, intervalMin: Int, zone: ZoneId = ZoneId.systemDefault()): Long {
    val (s, e) = if (startMin < endMin) startMin to endMin else DEFAULT_ACTIVE_START to DEFAULT_ACTIVE_END
    val step = intervalMin.coerceAtLeast(15)
    val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
    fun at(day: LocalDate, minute: Int) = day.atStartOfDay(zone).plusMinutes(minute.toLong()).toInstant().toEpochMilli()
    var m = s
    while (m < e) {
        val t = at(today, m)
        if (t > nowMs) return t
        m += step
    }
    return at(today.plusDays(1), s)
}

/** A water reminder is worth showing while inside active hours, under the goal, not switched off for the day. */
fun waterDue(nowMs: Long, startMin: Int, endMin: Int, glasses: Int, goal: Int, offDay: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean =
    glasses < goal &&
        offDay != Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate().toEpochDay() &&
        inActiveHours(minuteOfDay(nowMs, zone), startMin, endMin)

/** The last step total seen and when it last grew; the idle clock runs from [changedAt]. */
data class Motion(val total: Int = -1, val changedAt: Long = 0L, val day: Long = -1L)

/**
 * Notes a reading. A higher total (or the first of a day) moves the clock to [nowMs]; the same or lower one leaves it.
 * A new day starts again from the first reading (the count restarts at midnight).
 */
fun updateMotion(prev: Motion, total: Int, nowMs: Long, epochDay: Long): Motion = when {
    prev.day != epochDay || prev.total < 0 -> Motion(total, nowMs, epochDay)
    total > prev.total -> Motion(total, nowMs, epochDay)
    total < prev.total -> Motion(total, prev.changedAt, epochDay)
    else -> prev
}

/**
 * Whether to nudge now: inside active hours, no step for [idleMin] minutes, no walk running, not snoozed or switched
 * off for the day, and not nudged already within the last [idleMin] minutes.
 */
fun moveDue(
    nowMs: Long, motion: Motion, idleMin: Int, startMin: Int, endMin: Int, walkRunning: Boolean,
    snoozedUntil: Long, offDay: Long, lastNudgeMs: Long, zone: ZoneId = ZoneId.systemDefault(),
): Boolean {
    if (walkRunning || motion.total < 0) return false
    if (nowMs < snoozedUntil) return false
    if (offDay == Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate().toEpochDay()) return false
    if (!inActiveHours(minuteOfDay(nowMs, zone), startMin, endMin)) return false
    val idleMs = idleMin * 60_000L
    // Overnight stillness does not count: the clock starts when the active hours do.
    val dayStart = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate().atStartOfDay(zone).plusMinutes(startMin.toLong()).toInstant().toEpochMilli()
    val since = if (startMin <= endMin) maxOf(motion.changedAt, dayStart) else motion.changedAt
    return nowMs - since >= idleMs && nowMs - lastNudgeMs >= idleMs
}

/** "5 of 8 glasses · 1.25 l" style line. [ml] per glass. */
fun waterLine(glasses: Int, goal: Int, ml: Int): String {
    val litres = String.format(java.util.Locale.US, "%.2f", glasses * ml / 1000.0).trimEnd('0').trimEnd('.')
    return "$glasses of $goal glasses · ${litres.ifEmpty { "0" }} l"
}

/** The glass count after adding [delta], never below zero. */
fun addGlass(current: Int, delta: Int): Int = (current + delta).coerceIn(0, 99)
