package com.tileshell.feature.applist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class HubPlateGlyphTest {
    @Test
    fun homeSettingsKeepsItsStartGlyphAndQuickSettingsDiffers() {
        assertEquals("settings", hubPlateGlyph("settings"))
        assertEquals("toggles", hubPlateGlyph("brightness"))
        assertNotEquals(hubPlateGlyph("settings"), hubPlateGlyph("brightness"))
        assertEquals("weather", hubPlateGlyph("weather"))
    }
}
