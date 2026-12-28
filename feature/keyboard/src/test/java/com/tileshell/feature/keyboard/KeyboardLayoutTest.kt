package com.tileshell.feature.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardLayoutTest {

    @Test
    fun `letter rows follow the build spec`() {
        val rows = KeyboardLayouts.letters
        assertEquals("qwertyuiop", rows[0].keys.joinToString("") { it.label })
        assertEquals("asdfghjkl", rows[1].keys.joinToString("") { it.label })
        assertTrue(rows[1].inset)
        // Row 3: shift 1.5 · 7 letters · backspace 1.5.
        assertEquals(KeyKind.SHIFT, rows[2].keys.first().kind)
        assertEquals(KeyKind.BACKSPACE, rows[2].keys.last().kind)
        assertEquals(10f, rows[2].units)
        assertEquals("zxcvbnm", rows[2].keys.filter { it.kind == KeyKind.CHAR }.joinToString("") { it.label })
    }

    @Test
    fun `bottom row is &123 1_5, emoji, comma, space 4_5, period, enter 1_5`() {
        val bottom = KeyboardLayouts.letters[3].keys
        assertEquals(listOf("&123", "emoji", ",", "English", ".", "enter"), bottom.map { it.label })
        assertEquals(listOf(1.5f, 1f, 1f, 4.5f, 1f, 1.5f), bottom.map { it.units })
    }

    @Test
    fun `symbol pages switch back with abcd and page with 1-2`() {
        for (page in listOf(KeyboardLayouts.symbols1, KeyboardLayouts.symbols2)) {
            assertEquals("abcd", page[3].keys.first().label)
            assertEquals(KeyKind.PAGE, page[2].keys.first().kind)
            assertEquals(10, page[0].keys.size)
            assertEquals(10, page[1].keys.size)
            assertEquals(10f, page[2].units)
        }
        assertEquals("1234567890", KeyboardLayouts.symbols1[0].keys.joinToString("") { it.label })
        assertEquals("@#\$%&*-+()", KeyboardLayouts.symbols1[1].keys.joinToString("") { it.label })
    }

    @Test
    fun `function keys use the darker colour`() {
        val kinds = KeyboardLayouts.letters.flatMap { it.keys }.filter { it.isFunction }.map { it.kind }.toSet()
        assertEquals(
            setOf(KeyKind.SHIFT, KeyKind.BACKSPACE, KeyKind.LAYER, KeyKind.EMOJI, KeyKind.ENTER),
            kinds,
        )
    }

    @Test
    fun `number pad is four wide with the phone letters and a way to letters`() {
        val pad = KeyboardLayouts.numpad
        assertEquals(listOf(4, 4, 4, 5), pad.map { it.keys.size })
        assertTrue(pad.all { row -> row.keys.sumOf { it.units.toDouble() } == 4.0 })
        assertEquals("ABC", pad[0].keys[1].sub)
        assertEquals("WXYZ", pad[2].keys[2].sub)
        assertEquals(KeyKind.LAYER, pad[3].keys[0].kind)
        assertEquals("abc", pad[3].keys[0].label)
        assertEquals("*#", pad[3].keys[1].display)
        assertEquals(KeyKind.ENTER, pad[3].keys[4].kind)
        assertTrue(pad[0].keys[3].isFunction)
        assertTrue("#" in KeyPopups.options(pad[3].keys[1], upper = false))
        assertEquals(listOf("+"), KeyPopups.options(pad[3].keys[2], upper = false))
    }

    @Test
    fun `with more than one language the globe sits after emoji and space gives it a unit`() {
        val bottom = KeyboardLayouts.rowsFor(KeyboardLayer.LETTERS, languageKey = true).last().keys
        assertEquals(
            listOf(KeyKind.LAYER, KeyKind.EMOJI, KeyKind.LANGUAGE, KeyKind.SYMBOL, KeyKind.SPACE, KeyKind.SYMBOL, KeyKind.ENTER),
            bottom.map { it.kind },
        )
        assertEquals(3.5f, bottom.first { it.kind == KeyKind.SPACE }.units)
        assertEquals(10.5f, bottom.sumOf { it.units.toDouble() }.toFloat())
        assertTrue(bottom.first { it.kind == KeyKind.LANGUAGE }.isFunction)
        // Symbols too; English only has no globe.
        assertTrue(KeyboardLayouts.rowsFor(KeyboardLayer.SYMBOLS_1, true).last().keys.any { it.kind == KeyKind.LANGUAGE })
        assertTrue(KeyboardLayouts.rowsFor(KeyboardLayer.LETTERS).last().keys.none { it.kind == KeyKind.LANGUAGE })
    }

    @Test
    fun `devanagari keys run in varnamala order with every letter on the keys`() {
        val rows = KeyboardLayouts.rowsFor(KeyboardLayer.LETTERS, devanagariKeys = true)
        assertEquals(6, rows.size)
        // The smart vowel row: signs, each with its full vowel.
        assertEquals("ािीुूेैोौं्", rows[0].keys.joinToString("") { it.label })
        assertEquals("आइईउऊएऐओऔअंअ", rows[0].keys.joinToString("") { it.independent ?: "" })
        assertEquals("कखगघङचछजझञट", rows[1].keys.joinToString("") { it.label })
        assertEquals("बभमयरलवशषसह", rows[3].keys.joinToString("") { it.label })
        val all = rows.flatMap { r -> r.keys.map { it.label } }
        for (letter in listOf("क्ष", "ज्ञ", "ऋ", "ळ", "त्र", "श्र", "ण", "ञ", "ङ", "ः", "ँ")) assertTrue(letter, letter in all)
        assertEquals("।", rows[5].keys[4].label)
        // Hold for relatives.
        assertTrue("क्ष" in KeyPopups.options(rows[1].keys[0], upper = false))
        assertTrue("ण" in KeyPopups.options(rows[2].keys[8], upper = false))
        // Shift: digits on top, consonants unchanged.
        val shifted = KeyboardLayouts.rowsFor(KeyboardLayer.LETTERS, devanagariKeys = true, shifted = true)
        assertEquals("०", shifted[0].keys[0].label)
        assertEquals(rows[1], shifted[1])
        // The globe still fits in their bottom row.
        val withGlobe = KeyboardLayouts.rowsFor(KeyboardLayer.LETTERS, languageKey = true, devanagariKeys = true)
        assertTrue(withGlobe.last().keys.any { it.kind == KeyKind.LANGUAGE })
    }

    @Test
    fun `marathi and hindi show devanagari digits, number pads keep 0-9`() {
        assertEquals("१२३ abc ०", KeyboardLayouts.localDigits("123 abc 0", true))
        assertEquals("123", KeyboardLayouts.localDigits("123", false))
        val symbols = KeyboardLayouts.rowsFor(KeyboardLayer.SYMBOLS_1, devanagariDigits = true)
        assertEquals("१२३४५६७८९०", symbols.first().keys.joinToString("") { it.label })
        val pad = KeyboardLayouts.rowsFor(KeyboardLayer.NUMPAD, devanagariDigits = true)
        assertEquals("1", pad.first().keys.first().label)
        assertEquals(
            "1234567890",
            KeyboardLayouts.rowsFor(KeyboardLayer.SYMBOLS_1).first().keys.joinToString("") { it.label },
        )
    }
}
