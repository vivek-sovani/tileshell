package com.tileshell.feature.personalize

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonalizeSearchTest {

    private fun titles(query: String, availability: SettingsAvailability = SettingsAvailability()) =
        searchSettings(query, availability).map { it.title }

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
        // The guide, about, folders, hidden apps and news region are reached through their row on the panorama.
        val viaRows = setOf(
            SettingScreen.GUIDE, SettingScreen.ABOUT, SettingScreen.FOLDERS,
            SettingScreen.HIDDEN_APPS, SettingScreen.NEWS_REGION,
        )
        assertEquals(SettingScreen.entries.toSet() - viaRows, screens)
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
        assertEquals("colours", searchSettings("theme").first().path)
    }
}
