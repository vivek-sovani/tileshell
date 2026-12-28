package com.tileshell.feature.keyboard

import com.tileshell.feature.keyboard.SpaceGesture.Result
import org.junit.Assert.assertEquals
import org.junit.Test

class SpaceGestureTest {

    @Test
    fun `a quick flick switches language in its direction`() {
        assertEquals(Result.NEXT_LANGUAGE, SpaceGesture.released(80f, 120, canSwitch = true))
        assertEquals(Result.PREVIOUS_LANGUAGE, SpaceGesture.released(-80f, 120, canSwitch = true))
    }

    @Test
    fun `short or slow slides move the cursor, a still finger types a space`() {
        assertEquals(Result.CURSOR, SpaceGesture.released(25f, 120, canSwitch = true))
        assertEquals(Result.CURSOR, SpaceGesture.released(80f, 400, canSwitch = true))
        assertEquals(Result.CURSOR, SpaceGesture.released(80f, 120, canSwitch = false))
        assertEquals(Result.SPACE, SpaceGesture.released(6f, 120, canSwitch = true))
    }
}
