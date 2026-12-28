package com.tileshell.feature.livetiles.health

/** Pure pieces of "ask to start a walk": what was already walked when the walk is started from the prompt. */

/** Steps the phone recorded between two moments (wall clock), about a minute each. */
data class StepSpan(val startMs: Long, val endMs: Long, val steps: Int)

/** The part of a walk that happened before it was started. */
data class EarlierWalk(val startMs: Long, val steps: Int, val activeMs: Long)

/** A span with at least this many steps a minute is walking. */
const val WALKING_STEPS_PER_MIN = 30
/** A stretch this quiet ends the walk: what came before it was another one. */
const val EARLIER_QUIET_MS = 3 * 60_000L
/** The prompt stays this long, so the walking may have ended this long before the tap. */
const val PROMPT_LIFE_MS = 10 * 60_000L
/** How far back the step history is read. */
const val EARLIER_LOOKBACK_MS = 30 * 60_000L

/**
 * The walking that leads up to [nowMs]: going back from the start, spans belong to it until a quiet stretch of
 * [EARLIER_QUIET_MS] (before the last walking span, the quiet may be as long as the prompt lives). Nothing before
 * [notBeforeMs] (the end of the last saved walk) is taken. Null when nothing was walked.
 */
fun walkedBefore(spans: List<StepSpan>, nowMs: Long, notBeforeMs: Long = 0L): EarlierWalk? {
    val usable = spans.filter { it.startMs >= notBeforeMs && it.startMs < nowMs && it.endMs > it.startMs }.sortedBy { it.startMs }
    var first: StepSpan? = null
    var edge = nowMs
    for (span in usable.asReversed()) {
        if (span.steps * 60_000L < WALKING_STEPS_PER_MIN * (span.endMs - span.startMs)) continue
        if (edge - span.endMs >= if (first == null) PROMPT_LIFE_MS else EARLIER_QUIET_MS) break
        first = span
        edge = span.startMs
    }
    val from = first ?: return null
    val bout = usable.filter { it.startMs >= from.startMs }
    val steps = bout.sumOf { it.steps }
    val active = bout.sumOf { minOf(it.endMs - it.startMs, it.steps * SLOW_STEP_MS) }
    // The first minute is usually only partly walked: the walk starts where its steps would have begun.
    val start = from.endMs - minOf(from.endMs - from.startMs, from.steps * 600L)
    return EarlierWalk(start, steps, active)
}

/** Walking times at the kilometre (mile) marks passed before the start, spread evenly over that stretch. */
fun earlierSplits(meters: Double, activeMs: Long, intervalM: Double): List<Long> =
    (1..(meters / intervalM).toInt()).map { (activeMs * (it * intervalM) / meters).toLong() }
