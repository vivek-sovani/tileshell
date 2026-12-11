package com.tileshell.feature.applist

import com.tileshell.core.data.AppCategories
import com.tileshell.core.data.AppEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class AppListPivotTest {

    private fun app(label: String, role: String? = null, pkg: String = "pkg.${label.lowercase()}") =
        AppEntry(packageName = pkg, activityName = ".Main", label = label, role = role)

    private val mail = app("Gmail", role = AppCategories.ROLE_EMAIL)
    private val music = app("Tunes", role = AppCategories.ROLE_MUSIC)
    private val plain = app("Zebra", pkg = "x.zebra")
    private val apps = listOf(mail, music, plain)

    @Test
    fun `pages list all, recent when present, then categories that have apps, then other`() {
        assertEquals(
            listOf("all", "recent", "communication", "entertainment", "other"),
            AppListPivot.pages(apps, hasRecent = true).map { it.id },
        )
        assertEquals(
            listOf("all", "communication", "entertainment", "other"),
            AppListPivot.pages(apps, hasRecent = false).map { it.id },
        )
    }

    @Test
    fun `a phone where nothing classifies has only the all page`() {
        assertEquals(listOf("all"), AppListPivot.pages(listOf(plain), hasRecent = false).map { it.id })
    }

    @Test
    fun `each page shows its own apps`() {
        assertEquals(apps, AppListPivot.appsFor(AppListPivot.ALL, apps, listOf(music)))
        assertEquals(listOf(music), AppListPivot.appsFor(AppListPivot.RECENT, apps, listOf(music)))
        assertEquals(listOf(mail), AppListPivot.appsFor("communication", apps, emptyList()))
        assertEquals(listOf(plain), AppListPivot.appsFor(AppListPivot.OTHER, apps, emptyList()))
        assertEquals(emptyList<AppEntry>(), AppListPivot.appsFor("games", apps, emptyList()))
    }
}
