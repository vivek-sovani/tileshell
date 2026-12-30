package com.tileshell.feature.applist

import com.tileshell.core.data.AppCategories
import com.tileshell.core.data.AppEntry
import com.tileshell.core.data.settings.AppListStyle
import com.tileshell.core.data.HubEntries

/**
 * Pure app-list query logic (FR-5), kept framework-free for unit testing.
 */
object AppListFilter {

    /**
     * Case-insensitive substring match on the app label, matching the
     * prototype's `name.toLowerCase().includes(filter)` (screens.js). A blank
     * query returns everything; the query is trimmed first.
     */
    fun filter(apps: List<AppEntry>, query: String): List<AppEntry> {
        val q = query.trim()
        return if (q.isEmpty()) apps else apps.filter { it.label.contains(q, ignoreCase = true) || HubEntries.matchesKeyword(it, q) }
    }

    /** Section letters present in [apps] (uppercase A–Z, or "#"). */
    fun availableLetters(apps: List<AppEntry>): Set<String> =
        apps.mapTo(mutableSetOf()) { it.letter }

    /** Apps installed within [NEW_WINDOW_MS] of [nowMillis]. */
    private const val NEW_WINDOW_MS = 7L * 24 * 60 * 60 * 1000 // 7 days
    private const val MAX_RECENT = 5
    private const val MAX_NEW = 5

    /** How many "recently added" shows before "expand". */
    const val ADDED_COLLAPSED = 3

    /**
     * The "recently added" block: apps installed in the last week and after the
     * block was last closed ([closedAt]), newest first.
     */
    fun recentlyAdded(apps: List<AppEntry>, nowMillis: Long, closedAt: Long): List<AppEntry> =
        apps
            .filter { it.firstInstallTime > closedAt && nowMillis - it.firstInstallTime <= NEW_WINDOW_MS }
            .filter { it.firstInstallTime > 0 }
            .sortedByDescending { it.firstInstallTime }

    /**
     * The "recent" section shown at the top of the app list when not searching:
     * the up-to-[MAX_RECENT] most-recently-launched apps (ordered by [recentKeys],
     * most-recent first), followed by up-to-[MAX_NEW] newly-installed apps
     * (installed within the last week of [nowMillis], newest first) that aren't
     * already in the recent set, followed by any app in [notifiedPackages] (an
     * app with a pending notification that isn't pinned to Start, so it has no
     * tile to badge) not already covered above. De-duplicated; only apps still
     * in [apps] are kept. Pure, so the ordering/windowing is unit-testable.
     */
    fun topApps(
        apps: List<AppEntry>,
        recentKeys: List<String>,
        nowMillis: Long,
        notifiedPackages: Set<String> = emptySet(),
    ): List<AppEntry> {
        val byKey = apps.associateBy { it.key }
        // Hubs share the recent slots with apps but at most MAX_RECENT_HUBS of them, so opening
        // hubs a lot cannot push every app out of the section.
        var hubs = 0
        val recent = recentKeys.distinct().mapNotNull { byKey[it] }
            .filter { app -> !HubEntries.countsTowardHubCap(app) || ++hubs <= HubEntries.MAX_RECENT_HUBS }
            .take(MAX_RECENT)
        val recentKeySet = recent.mapTo(mutableSetOf()) { it.key }
        val newlyInstalled = apps
            .filter { it.firstInstallTime > 0 && nowMillis - it.firstInstallTime <= NEW_WINDOW_MS }
            .filter { it.key !in recentKeySet }
            .sortedByDescending { it.firstInstallTime }
            .take(MAX_NEW)
        val shown = recent + newlyInstalled
        if (notifiedPackages.isEmpty()) return shown
        val shownKeys = shown.mapTo(mutableSetOf()) { it.key }
        val notified = apps.filter { it.packageName in notifiedPackages && it.key !in shownKeys }
        return shown + notified
    }
}

/**
 * The category pivot's pages (setting `appListPivot`): "recent" (when there is a recent
 * section), "all", then each built-in [AppCategories] category that has an app in the list,
 * then every custom category (even an empty one), then "other" for apps no category claims (shown
 * only when some app is categorised, so a phone where nothing classifies just has "all").
 * The user can move an app to another category ([overrides], see
 * `LauncherSettings.appCategoryOverrides`). Pure, for unit testing.
 */
object AppListPivot {
    const val ALL = "all"
    const val RECENT = "recent"
    const val OTHER = "other"
    const val CUSTOM_PREFIX = "c:"

    data class Page(val id: String, val label: String)

    /**
     * The category id of [app]: the user's choice when it is still valid (a built-in id, a
     * custom id that still exists, or [OTHER]), else the automatic one; null = "other".
     */
    fun categoryOf(
        app: AppEntry,
        overrides: Map<String, String>,
        custom: List<String> = emptyList(),
    ): String? {
        val o = overrides[app.key]
        if (o != null) {
            if (o == OTHER) return null
            if (AppCategories.ALL.any { it.id == o }) return o
            if (o.startsWith(CUSTOM_PREFIX) && o.removePrefix(CUSTOM_PREFIX) in custom) return o
        }
        return AppCategories.classify(app)
    }

    fun pages(
        apps: List<AppEntry>,
        hasRecent: Boolean,
        overrides: Map<String, String> = emptyMap(),
        custom: List<String> = emptyList(),
    ): List<Page> {
        val classified = apps.map { categoryOf(it, overrides, custom) }
        val present = classified.filterNotNull().toSet()
        // "recent" comes first, as the recent apps used to head the list.
        val out = mutableListOf<Page>()
        if (hasRecent) out += Page(RECENT, "recent")
        out += Page(ALL, "all")
        AppCategories.ALL.filter { it.id in present }.forEach { out += Page(it.id, it.label) }
        // Custom categories always have a page, even empty, so they can be renamed or deleted.
        custom.forEach { out += Page(CUSTOM_PREFIX + it, it) }
        if (present.isNotEmpty() && classified.any { it == null }) out += Page(OTHER, "other")
        return out
    }

    /** The apps on page [pageId]; [apps] stays alphabetical, [topApps] is the recent order. */
    fun appsFor(
        pageId: String,
        apps: List<AppEntry>,
        topApps: List<AppEntry>,
        overrides: Map<String, String> = emptyMap(),
        custom: List<String> = emptyList(),
    ): List<AppEntry> = when (pageId) {
        ALL -> apps
        RECENT -> topApps
        OTHER -> apps.filter { categoryOf(it, overrides, custom) == null }
        else -> apps.filter { categoryOf(it, overrides, custom) == pageId }
    }

    /** A page this long gets letter headers (and so the jump grid), like the "all" page. */
    const val LETTERS_MIN_APPS = 12

    /** Whether page [pageId], holding [count] apps, shows letter headers. "recent" is in recency order, so never. */
    fun showsLetters(pageId: String, count: Int): Boolean =
        pageId == ALL || (pageId != RECENT && count > LETTERS_MIN_APPS)

    /** Every category an app can be moved to: built-in, then custom, then "other". */
    fun moveTargets(custom: List<String>): List<Page> =
        AppCategories.ALL.map { Page(it.id, it.label) } +
            custom.map { Page(CUSTOM_PREFIX + it, it) } + Page(OTHER, "other")
}

/**
 * The tile grid app list style: apps cut into lines of [COLUMNS] cells, with an outlined
 * letter header line before each letter when [layout] is asked for headers. Pure, so the
 * line order (and the jump grid's target line) is unit-testable.
 */
object AppListGrid {
    const val COLUMNS = 4

    /** Cells per line: four for the grid style, two for the two-column style. */
    fun columnsFor(style: AppListStyle): Int = if (style == AppListStyle.TWO_COLUMNS) 2 else COLUMNS

    sealed interface Item {
        val key: String

        data class Header(val letter: String) : Item {
            override val key get() = "grid-h/$letter"
        }

        data class Cells(val apps: List<AppEntry>) : Item {
            override val key get() = "grid-c/${apps.first().key}"
        }
    }

    fun rows(apps: List<AppEntry>, columns: Int = COLUMNS): List<List<AppEntry>> = apps.chunked(columns)

    /** [apps] is alphabetical; each new letter starts a header and a fresh line of cells. */
    fun layout(apps: List<AppEntry>, withHeaders: Boolean, columns: Int = COLUMNS): List<Item> {
        if (!withHeaders) return rows(apps, columns).map { Item.Cells(it) }
        val out = mutableListOf<Item>()
        apps.groupBy { it.letter }.forEach { (letter, group) ->
            out += Item.Header(letter)
            rows(group, columns).forEach { out += Item.Cells(it) }
        }
        return out
    }
}
