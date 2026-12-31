package com.tileshell.feature.livetiles.health

/** Pure pieces of "ask to start a walk": what was already walked when the walk is started from the prompt. */

/** Steps the phone recorded between two moments (wall clock), about a minute each. */
data class StepSpan(val startMs: Long, val endMs: Long, val steps: Int)

/** The part of a walk that happened before it was started. */
data class EarlierWalk(val startMs: Long, val steps: Int, val activeMs: Long)

/** A span with at least this many steps a minute is walking. */
const val WALKING_STEPS_PER_MIN = 30
/** A stop of up to this long is a break within the walk; a longer one ends it. */
const val WALK_BREAK_MS = 2 * 60_000L
/** How long one has to have walked before being asked; 0 = not asked. */
val ASK_AFTER_CHOICES = listOf(0, 3, 5)
/** Watching a noticed walk is given up after this long. */
const val WATCH_MAX_MS = 20 * 60_000L
/** The prompt stays this long, so the walking may have ended this long before the tap. */
const val PROMPT_LIFE_MS = 10 * 60_000L
/** How far back the step history is read. */
const val EARLIER_LOOKBACK_MS = 30 * 60_000L

/**
 * The walking that leads up to [nowMs]: going back from the start, spans belong to it until a quiet stretch of
 * more than [WALK_BREAK_MS] (before the last walking span, the quiet may be as long as the prompt lives). Nothing before
 * [notBeforeMs] (the end of the last saved walk) is taken. While a walk is being watched, [latestQuietMs] is the
 * break limit, so an older walk does not count. Null when nothing was walked.
 */
fun walkedBefore(spans: List<StepSpan>, nowMs: Long, notBeforeMs: Long = 0L, latestQuietMs: Long = PROMPT_LIFE_MS): EarlierWalk? {
    val usable = spans.filter { it.startMs >= notBeforeMs && it.startMs < nowMs && it.endMs > it.startMs }.sortedBy { it.startMs }
    var first: StepSpan? = null
    var edge = nowMs
    for (span in usable.asReversed()) {
        if (span.steps * 60_000L < WALKING_STEPS_PER_MIN * (span.endMs - span.startMs)) continue
        if (edge - span.endMs > if (first == null) latestQuietMs else WALK_BREAK_MS) break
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

enum class AskStep { ASK, WAIT, GIVE_UP }

/**
 * What to do with a walk being watched: ask once [walkedMs] (breaks left out) reaches [afterMs]; give up after a stop
 * longer than [WALK_BREAK_MS] or when the watch has run too long.
 */
fun askStep(walkedMs: Long, sinceStepMs: Long, afterMs: Long, watchedMs: Long): AskStep = when {
    sinceStepMs > WALK_BREAK_MS -> AskStep.GIVE_UP
    walkedMs >= afterMs -> AskStep.ASK
    watchedMs > WATCH_MAX_MS -> AskStep.GIVE_UP
    else -> AskStep.WAIT
}
