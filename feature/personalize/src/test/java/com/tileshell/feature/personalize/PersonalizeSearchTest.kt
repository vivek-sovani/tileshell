package com.tileshell.feature.personalize

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonalizeSearchTest {

    private fun titles(query: String, availability: SettingsAvailability = SettingsAvailability()) =
        searchSettings(query, availability).map { it.title }

    @Test
    fun rowSummaries() {
        assertEquals("follows the phone", themeSummary(followSystem = true, dark = false))
        assertEquals("tinted glass, 5 columns, sticky", tilesSummary("tinted glass", 5, "sticky"))
        assertEquals("2 col, category pivot", appListSummary("TWO_COLUMNS", pivot = true))
        assertEquals("tiles", appListSummary("TILES", pivot = false))
        assertEquals("none chosen", photosSummary(0))
        assertEquals("1 photo", photosSummary(1))
    }

    @Test
    fun searchOpensTheRightHalfOfTheTilesPage() {
        PERSONALIZE_SETTINGS.mapNotNull { it.destination as? SettingDestination.Page }
            .filter { it.page == SettingsPage.TILES }
            .forEach {
                val label = it.row ?: it.group
                val layout = label in listOf("grid columns", "arrangement", "tile depth", "units", "reset")
                assertEquals(label, layout, tilesShowsLayout(label))
            }
        assertTrue(tilesShowsLayout("grid columns"))
        assertTrue(!tilesShowsLayout("corner radius"))
    }

    @Test
    fun deviceSettingsAreFoundWhenThePhoneHasThem() {
        assertEquals(SettingDestination.Device("wifi"), searchSettings("wifi").first().destination)
        assertEquals("device", searchSettings("bluetooth").first().path)
        assertTrue("ringtone" in titles("ringtone"))
        assertTrue("android settings" in titles("airplane"))
        assertTrue("nfc" !in titles("nfc", SettingsAvailability(phoneIds = setOf("wifi"))))
    }

    @Test
    fun backStepsUpThroughTheGroups() {
        assertEquals(SettingsPage.THEME, SettingsPage.WALLPAPER.parent())
        assertEquals(SettingsPage.START_GROUP, SettingsPage.TILES.parent())
        assertEquals(null, SettingsPage.LIVE_TILES.parent())
        assertEquals(null, SettingsPage.DEVICE.parent())
        // Two steps at most: a parent is always a top row.
        SettingsPage.entries.forEach { assertEquals(null, it.parent()?.parent()) }
    }

    @Test
    fun everySettingsIconExists() {
        SETTINGS_ICONS.values.forEach { assertTrue(it, com.tileshell.core.design.TileIcons.hasIcon(it)) }
    }

    @Test
    fun blankQueryFindsNothing() {
        assertTrue(titles("").isEmpty())
        assertTrue(titles("   ").isEmpty())
    }

    @Test
    fun exactTitleComesFirst() {
        assertEquals("tile style", titles("tile style").first())
        assertEquals("wallpaper", titles("Wallpaper").first())
        assertEquals("dock", titles("dock").first())
    }

    @Test
    fun everydayWordsFindSettings() {
        assertEquals("theme", titles("dark mode").first())
        assertEquals("typography", titles("font").first())
        assertEquals("corner radius", titles("rounded corners").first())
        assertEquals("tile spacing", titles("gap between").first())
        assertEquals("units", titles("fahrenheit").first())
        assertTrue("badges & live mail" in titles("unread count"))
        assertTrue("hidden apps" in titles("unhide"))
        assertTrue("export a backup file" in titles("new phone"))
        assertTrue("double tap to lock" in titles("screen off"))
    }

    @Test
    fun aQuestionWorks() {
        assertTrue("wallpaper" in titles("how do i change the background"))
        assertEquals("typography", titles("change the fonts").first())
    }

    @Test
    fun colorAndColourMatch() {
        assertEquals("accent colour", titles("accent color").first())
        assertEquals("tile color source", titles("tile colour source").first())
    }

    @Test
    fun partWordsAndPluralsMatch() {
        assertEquals("transparency", titles("transp").first().substringAfter("tile "))
        assertTrue("corner radius" in titles("corners"))
        assertTrue("flip people photos" in titles("animations"))
    }

    @Test
    fun everyWordMustMatch() {
        assertTrue(titles("dock zebra").isEmpty())
    }

    @Test
    fun fillerAloneStillSearches() {
        assertTrue("android settings" in titles("settings"))
    }

    @Test
    fun subScreensAreFound() {
        val auto = searchSettings("auto export").first()
        assertEquals(SettingDestination.Screen(SettingScreen.BACKUP_FILE), auto.destination)
        assertEquals("backup file", auto.path)
        assertTrue(
            searchSettings("sunrise").any { it.destination == SettingDestination.Screen(SettingScreen.PERMISSIONS) },
        )
        val screens = PERSONALIZE_SETTINGS.mapNotNull { (it.destination as? SettingDestination.Screen)?.screen }.toSet()
        // News region is reached through its row on the glance page.
        assertEquals(SettingScreen.entries.toSet() - SettingScreen.NEWS_REGION, screens)
    }

    @Test
    fun absentRowsAreLeftOut() {
        val bare = SettingsAvailability(keyboard = false, isDefaultLauncher = true, quickSettingsOffer = false)
        assertTrue("tileshell keyboard" !in titles("keyboard", bare))
        assertTrue("default launcher" !in titles("launcher", bare))
        assertTrue("add to quick settings" !in titles("quick panel", bare))
        assertTrue("tileshell keyboard" in titles("keyboard"))
    }

    @Test
    fun sectionPathsNameWhereTheSettingLives() {
        assertEquals("tiles · tile style", searchSettings("tile spacing").first().path)
        assertEquals("theme", searchSettings("theme").first().path)
        assertEquals("opens its own screen", searchSettings("dock").first().path)
    }
}
