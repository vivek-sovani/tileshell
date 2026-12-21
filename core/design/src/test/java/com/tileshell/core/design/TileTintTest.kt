package com.tileshell.core.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

class TileTintTest {
    private val accents = listOf(0xFF2B78E4, 0xFF1452CC, 0xFF6B3FD4, 0xFFC4287E, 0xFFD6262B, 0xFFE5641E, 0xFFE2A200, 0xFF7CB518, 0xFF1F9E57, 0xFF0F9B9B, 0xFF1399C6, 0xFF5A6B7B, 0xFF9B6A8F, 0xFF3A4554)
        .map { Color(it.toInt()) }

    @Test
    fun faceReadsOnEveryAccentInBothThemes() {
        for (a in accents) for (dark in listOf(true, false)) {
            val c = TileTint.contrast(TileTint.face(a, dark), TileTint.fill(a, dark))
            assertTrue("accent $a dark=$dark contrast $c", c >= TileTint.MIN_CONTRAST - 0.01f)
        }
    }

    @Test
    fun fillStaysDarkInDarkAndPaleInLight() {
        for (a in accents) {
            assertTrue(TileTint.fill(a, true).luminance() < 0.25f)
            assertTrue(TileTint.fill(a, false).luminance() > 0.2f)
        }
    }

    @Test
    fun strongerStrengthGivesMoreColourAndTextStillReads() {
        for (a in accents) for (dark in listOf(true, false)) for (st in listOf(0f, 0.5f, 1f)) {
            val c = TileTint.contrast(TileTint.face(a, dark, st), TileTint.fill(a, dark, st))
            assertTrue("accent $a dark=$dark strength=$st contrast $c", c >= TileTint.MIN_CONTRAST - 0.01f)
        }
        val a = accents.first()
        assertTrue(TileTint.fill(a, false, 1f).luminance() < TileTint.fill(a, false, 0f).luminance())
    }

    @Test
    fun glassColoursIgnoreTheTileColourAndStillRead() {
        val looks = listOf(
            GlassLook(GlassTone.SMOKE),
            GlassLook(GlassTone.FROST),
            GlassLook(GlassTone.FIXED, accents[2]),
        )
        try {
            for (look in looks) {
                TileTint.look = look
                for (dark in listOf(true, false)) {
                    assertTrue("$look dark=$dark", TileTint.fill(accents[0], dark) == TileTint.fill(accents[4], dark))
                    for (s in listOf(0f, 0.5f, 1f)) {
                        val c = TileTint.contrast(TileTint.face(accents[0], dark, s), TileTint.fill(accents[0], dark, s))
                        assertTrue("$look dark=$dark strength=$s contrast $c", c >= TileTint.MIN_CONTRAST - 0.01f)
                    }
                }
            }
        } finally {
            TileTint.look = GlassLook()
        }
    }

    @Test
    fun smokeIsDarkInBothThemesAndFrostIsMoreSeeThroughThanTheTileColourGlass() {
        try {
            TileTint.look = GlassLook(GlassTone.SMOKE)
            for (dark in listOf(true, false)) assertTrue(TileTint.fill(accents[0], dark).luminance() < 0.2f)
            TileTint.look = GlassLook()
            val normal = TileTint.glassFill(accents[0], true).alpha
            TileTint.look = GlassLook(GlassTone.FROST)
            assertTrue(TileTint.glassFill(accents[0], true).alpha < normal)
        } finally {
            TileTint.look = GlassLook()
        }
    }
}
