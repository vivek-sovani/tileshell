package com.tileshell.core.design

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadableAccentTest {
    private val darkBg = Color(0xFF0A0A0D)
    private val darkFg = Color(0xFFF6F6F8)
    private val lightBg = Color(0xFFECE9E4)
    private val lightFg = Color(0xFF14141A)

    @Test
    fun `every accent stands out on both themes`() {
        listOf(TileAccents.Blue, TileAccents.Cobalt, TileAccents.Purple, TileAccents.Amber).forEach {
            assertTrue(contrastRatio(readableAccent(it, darkBg, darkFg), darkBg) >= 7f)
            assertTrue(contrastRatio(readableAccent(it, lightBg, lightFg), lightBg) >= 7f)
        }
    }

    @Test
    fun `an accent that already stands out is left alone`() {
        assertEquals(Color.Yellow, readableAccent(Color.Yellow, darkBg, darkFg))
    }
}
