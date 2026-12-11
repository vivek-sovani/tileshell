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

    @Test
    fun `grid cuts apps into lines of four with a header per letter`() {
        val many = ('a'..'e').map { app("A$it") } + app("Bee")
        val items = AppListGrid.layout(many, withHeaders = true)
        assertEquals(
            listOf("A", "cells4", "cells1", "B", "cells1"),
            items.map {
                when (it) {
                    is AppListGrid.Item.Header -> it.letter
                    is AppListGrid.Item.Cells -> "cells${it.apps.size}"
                }
            },
        )
        assertEquals(1, items.indexOfFirst { it is AppListGrid.Item.Cells })
        assertEquals(listOf(4, 2), AppListGrid.layout(many, withHeaders = false).map { (it as AppListGrid.Item.Cells).apps.size })
    }

    @Test
    fun `two column layout cuts lines of two`() {
        val many = ('a'..'e').map { app("A$it") }
        assertEquals(
            listOf(2, 2, 1),
            AppListGrid.layout(many, withHeaders = false, columns = 2).map { (it as AppListGrid.Item.Cells).apps.size },
        )
        assertEquals(2, AppListGrid.columnsFor(com.tileshell.core.data.settings.AppListStyle.TWO_COLUMNS))
        assertEquals(4, AppListGrid.columnsFor(com.tileshell.core.data.settings.AppListStyle.GRID))
    }

    @Test
    fun `a moved app goes to its new category, custom ones get a page, bad choices fall back`() {
        val moved = mapOf(plain.key to "c:work", mail.key to "other", music.key to "c:gone")
        val custom = listOf("work")
        assertEquals(
            listOf("all", "entertainment", "c:work", "other"),
            AppListPivot.pages(apps, hasRecent = false, overrides = moved, custom = custom).map { it.id },
        )
        assertEquals(listOf(plain), AppListPivot.appsFor("c:work", apps, emptyList(), moved, custom))
        assertEquals(listOf(mail), AppListPivot.appsFor(AppListPivot.OTHER, apps, emptyList(), moved, custom))
        // "c:gone" no longer exists, so the music app is back in its automatic category.
        assertEquals(listOf(music), AppListPivot.appsFor("entertainment", apps, emptyList(), moved, custom))
    }

    @Test
    fun `an empty custom category still has a page`() {
        assertEquals(
            listOf("all", "communication", "entertainment", "c:work", "other"),
            AppListPivot.pages(apps, hasRecent = false, custom = listOf("work")).map { it.id },
        )
    }

    @Test
    fun `long category pages get letter headers, short and recent ones do not`() {
        assertEquals(true, AppListPivot.showsLetters(AppListPivot.ALL, 3))
        assertEquals(true, AppListPivot.showsLetters("communication", AppListPivot.LETTERS_MIN_APPS + 1))
        assertEquals(false, AppListPivot.showsLetters("communication", AppListPivot.LETTERS_MIN_APPS))
        assertEquals(false, AppListPivot.showsLetters(AppListPivot.RECENT, 50))
    }

    @Test
    fun `move targets list built-in, custom, then other`() {
        val ids = AppListPivot.moveTargets(listOf("work")).map { it.id }
        assertEquals("communication", ids.first())
        assertEquals(listOf("c:work", "other"), ids.takeLast(2))
    }
}
