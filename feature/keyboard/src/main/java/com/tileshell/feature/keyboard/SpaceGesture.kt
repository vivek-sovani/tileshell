package com.tileshell.feature.keyboard

import kotlin.math.abs

/**
 * What a finger lifted off the space bar meant, when it never became a cursor
 * drag: a quick flick switches language, a shorter or slower slide moves the
 * cursor, anything else is a space.
 */
object SpaceGesture {
    /** A slide this long (dp) starts to mean something other than a space. */
    const val SLIDE_DP = 12f

    /** A flick travels at least this far (dp)… */
    const val FLICK_DP = 40f

    /** …and is over within this time. A longer touch is a cursor drag. */
    const val FLICK_MS = 250L

    enum class Result { SPACE, NEXT_LANGUAGE, PREVIOUS_LANGUAGE, CURSOR }

    fun released(dxDp: Float, heldMs: Long, canSwitch: Boolean): Result = when {
        abs(dxDp) <= SLIDE_DP -> Result.SPACE
        canSwitch && heldMs < FLICK_MS && abs(dxDp) >= FLICK_DP ->
            if (dxDp > 0) Result.NEXT_LANGUAGE else Result.PREVIOUS_LANGUAGE
        else -> Result.CURSOR
    }
}
