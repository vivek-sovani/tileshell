package com.tileshell.feature.applist

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tileshell.core.data.AppCatalogRepository
import com.tileshell.core.data.AppEntry
import com.tileshell.core.data.HiddenApps
import com.tileshell.core.data.HubEntries
import com.tileshell.core.data.LayoutRepository
import com.tileshell.core.data.PinResult
import com.tileshell.core.data.RecentApps
import com.tileshell.core.data.RecentlyAddedPrefs
import com.tileshell.core.data.TileModel
import com.tileshell.core.data.TileSize
import com.tileshell.core.data.hasPersonalizeTile
import com.tileshell.core.data.settings.HomeStyle
import com.tileshell.core.data.settings.LauncherSettings
import com.tileshell.core.data.settings.SettingsRepository
import com.tileshell.feature.livetiles.NotificationCenter
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A completed pin, surfaced once for the UI to toast / navigate on. */
/** [pageSectionId]/[pageLabel]: for [PinResult.ALREADY_ON_START], which Start
 * page the existing tile is on (null section = main). */
data class PinOutcome(
    val result: PinResult,
    val label: String,
    val pageSectionId: String? = null,
    val pageLabel: String? = null,
)

/**
 * A synthetic, non-installed "app" entry for this launcher's own Personalize
 * sheet — blank package/activity (like the weather/calendar liveOnly Start
 * tiles), so it's discoverable and searchable in the App List the same way a
 * real app is, per explicit user request. [AppListScreen] special-cases the
 * blank package to open Personalize instead of launching, and skips the
 * pin/hide/uninstall menu for it entirely — none of those map cleanly onto a
 * non-installed entry (pin's dedup counts *all* blank-package tiles together,
 * and uninstall has no package to act on).
 */
internal val PERSONALIZE_APP_ENTRY = AppEntry(packageName = "", activityName = "personalize", label = "home settings")

/**
 * Exposes the live app catalogue plus a search query, surfacing the filtered
 * list for the UI. Backed by [AppCatalogRepository], so install/uninstall flow
 * through automatically. Also handles pinning an app to Start (FR-5) via
 * [LayoutRepository], emitting a [PinOutcome] for the toast.
 */
class AppListViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AppCatalogRepository(application)
    private val layout = LayoutRepository.create(application)
    private val settingsRepository = SettingsRepository.create(application)

    /** For [AppListScreen] to mask row icons to `iconShape` in ICONS home style,
     *  matching Start's own icon rendering (see [AppListIcon]). */
    val settings: StateFlow<LauncherSettings> = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LauncherSettings(),
    )

    private val apps: StateFlow<List<AppEntry>> = repository.apps.map { if (HubEntries.ENABLED) HubEntries.withHubs(it) else it + PERSONALIZE_APP_ENTRY }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val hiddenPackages: StateFlow<Set<String>> =
        HiddenApps.hidden(application).stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptySet(),
        )

    /**
     * The catalogue filtered by the current query (case-insensitive substring),
     * with hidden apps excluded.
     */
    val filteredApps: StateFlow<List<AppEntry>> =
        combine(apps, _query, hiddenPackages) { list, q, hidden ->
            AppListFilter.filter(list.filterNot { it.packageName in hidden }, q)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    private val recentKeys: StateFlow<List<String>> =
        RecentApps.recent(application).stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    /** Packages currently pinned to Start, top-level or inside a folder — these already show a badge on their own tile. */
    private val pinnedPackages: StateFlow<Set<String>> =
        layout.tiles.map { tiles ->
            buildSet {
                tiles.forEach { tile ->
                    when (tile) {
                        is TileModel.App -> add(tile.packageName)
                        is TileModel.Folder -> tile.children.mapTo(this) { it.packageName }
                    }
                }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptySet(),
        )

    /**
     * `"package/activity"` keys currently pinned to Start (top-level or inside a
     * folder) — finer-grained than [pinnedPackages], since a package can expose
     * several independently-pinnable launcher activities (e.g. Amazon's Fresh/
     * Now/Pay). Drives the "more from this app" submenu's per-entry checkmark.
     */
    val pinnedActivityKeys: StateFlow<Set<String>> =
        layout.tiles.map { tiles ->
            buildSet {
                tiles.forEach { tile ->
                    when (tile) {
                        is TileModel.App -> add("${tile.packageName}/${tile.activityName}")
                        is TileModel.Folder -> tile.children.mapTo(this) { "${it.packageName}/${it.activityName}" }
                    }
                }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptySet(),
        )

    /**
     * Every launcher activity in the app catalogue, grouped by package — a
     * package with more than one entry (e.g. Amazon bundles Fresh/Now/Pay as
     * separate launcher activities) can pin each one independently via the
     * app list row's "more from this app" submenu, alongside its own row.
     */
    val siblingsByPackage: StateFlow<Map<String, List<AppEntry>>> =
        apps.map { list ->
            list.filter { it.packageName.isNotBlank() }.groupBy { it.packageName }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyMap(),
        )

    /**
     * Packages with a pending notification that aren't pinned to Start, so they
     * have no tile to badge — these get surfaced in the "recent" section instead.
     */
    private val notifiedPackages: StateFlow<Set<String>> =
        combine(NotificationCenter.snapshot, pinnedPackages) { snapshot, pinned ->
            snapshot.badges.keys - pinned
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptySet(),
        )

    private val addedClosedAt = MutableStateFlow(RecentlyAddedPrefs.closedAt(application))

    /** The "recently added" block above the alphabetical list; empty while searching. */
    val recentlyAdded: StateFlow<List<AppEntry>> =
        combine(apps, _query, hiddenPackages, addedClosedAt) { list, q, hidden, closedAt ->
            if (q.isNotBlank()) emptyList()
            else AppListFilter.recentlyAdded(list.filterNot { it.packageName in hidden }, System.currentTimeMillis(), closedAt)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    fun closeRecentlyAdded() {
        val now = System.currentTimeMillis()
        RecentlyAddedPrefs.close(getApplication(), now)
        addedClosedAt.value = now
    }

    /**
     * The "recent" section (recently-launched + newly-installed + apps with a
     * pending notification that aren't pinned to Start) shown above the
     * alphabetical list when the search box is empty. Empty while searching, and
     * hidden apps are excluded here too.
     */
    val topApps: StateFlow<List<AppEntry>> =
        combine(apps, recentKeys, _query, hiddenPackages, notifiedPackages) { list, keys, q, hidden, notified ->
            if (q.isNotBlank()) emptyList()
            else AppListFilter.topApps(
                list.filterNot { it.packageName in hidden },
                keys,
                System.currentTimeMillis(),
                notified,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    private val _pinned = MutableSharedFlow<PinOutcome>(extraBufferCapacity = 4)
    val pinned: SharedFlow<PinOutcome> = _pinned.asSharedFlow()

    private val _hidden = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val hidden: SharedFlow<String> = _hidden.asSharedFlow()

    fun setQuery(value: String) {
        _query.value = value
    }

    /** Clears the search query — called on launching an app or leaving the list. */
    fun resetQuery() {
        _query.value = ""
    }

    /**
     * Pin [app] to Start, then emit the outcome for the UI to toast on. In the
     * ICONS home style a freshly pinned app lands at SMALL (renders as a
     * plain shaped icon) rather than the WP-style MEDIUM default — the user
     * can still grow it into a live tile via resize. [sectionId] is always
     * whichever section tab is currently active on Start (or null,
     * unsectioned) — [AppListScreen] passes it in directly, with no picker
     * of its own; pinning silently lands wherever you're already looking,
     * matching how a live tile added from Start's own edit-mode toolbar
     * lands in the active tab.
     */
    fun pin(app: AppEntry, sectionId: String? = null) {
        viewModelScope.launch {
            val defaultSize = if (settingsRepository.settings.first().homeStyle == HomeStyle.ICONS) {
                TileSize.SMALL
            } else {
                TileSize.MEDIUM
            }
            val result = layout.pinApp(app, defaultSize, sectionId)
            if (result == PinResult.ALREADY_ON_START) {
                val (pageSectionId, pageLabel) = layout.pinnedPageOf(app)
                _pinned.emit(PinOutcome(result, app.label, pageSectionId, pageLabel))
            } else {
                _pinned.emit(PinOutcome(result, app.label))
            }
        }
    }

    /**
     * "Pin to start" for the synthetic [PERSONALIZE_APP_ENTRY] — in case the
     * user accidentally removed the real personalize Start tile, this brings
     * it back. Can't reuse [pin]/[LayoutRepository.pinApp]: that dedups by
     * `appTileCount(packageName)`, and every liveOnly tile (weather, calendar,
     * personalize, …) shares the same blank package, so it would misfire
     * against whichever of those happens to still be pinned. Checks for the
     * personalize tile specifically instead ([hasPersonalizeTile]) and reuses
     * the same backfill [LayoutRepository.addDefaultTile] the migration path
     * already uses for existing installs.
     */
    fun pinPersonalize() {
        viewModelScope.launch {
            val result = if (layout.tiles.first().hasPersonalizeTile()) {
                PinResult.ALREADY_ON_START
            } else {
                layout.addDefaultTile("personalize")
                PinResult.PINNED
            }
            _pinned.emit(PinOutcome(result, "home settings"))
        }
    }

    /** Hide [app] from the app list; emits its label for the UI to toast on. */
    /** Moves [app] to pivot category [categoryId] (null = automatic again). */
    fun setCategory(app: AppEntry, categoryId: String?) {
        viewModelScope.launch { settingsRepository.setAppCategory(app.key, categoryId) }
    }

    /** Adds a custom pivot category named [name] and moves [app] into it. */
    fun moveToNewCategory(app: AppEntry, name: String) {
        viewModelScope.launch {
            settingsRepository.addCustomCategory(name)?.let { settingsRepository.setAppCategory(app.key, it) }
        }
    }

    /** Adds an empty custom pivot category named [name]; [onCreated] gets its page id (null when the name was refused). */
    fun addCategory(name: String, onCreated: (String?) -> Unit) {
        viewModelScope.launch { onCreated(settingsRepository.addCustomCategory(name)) }
    }

    fun renameCategory(name: String, newName: String) {
        viewModelScope.launch { settingsRepository.renameCustomCategory(name, newName) }
    }

    fun deleteCategory(name: String) {
        viewModelScope.launch { settingsRepository.deleteCustomCategory(name) }
    }

    fun hide(app: AppEntry) {
        viewModelScope.launch {
            HiddenApps.hide(getApplication(), app.packageName)
            _hidden.emit(app.label)
        }
    }

    /**
     * [packageName]'s app shortcuts (e.g. a camera app's "selfie"/"video"
     * quick actions) — queried lazily, per package, only when a row's "more
     * from this app" submenu actually opens (see [AppCatalogRepository.
     * shortcutsFor]'s doc comment for why this isn't part of the eager,
     * always-loaded [apps] catalogue: it's a real system call per package,
     * wasteful to run for every row up front).
     */
    suspend fun shortcutsFor(packageName: String): List<AppEntry> =
        withContext(Dispatchers.IO) { repository.shortcutsFor(packageName) }

    /**
     * [packageName]'s home-screen widgets — queried lazily per package, same
     * reasoning as [shortcutsFor]. Feeds the app list row's "widgets" submenu;
     * picking one bubbles up through [AppListScreen]'s `onAddWidget` callback
     * to `StartScreen`, which pins it to the glance page's own hosted-widget
     * machinery (`:feature:applist` has no dependency path to reach that code
     * directly — the module graph runs the other way).
     */
    suspend fun widgetsFor(packageName: String): List<android.appwidget.AppWidgetProviderInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val manager = android.appwidget.AppWidgetManager.getInstance(getApplication())
                manager.getInstalledProvidersForPackage(packageName, null)
            }.getOrDefault(emptyList())
        }
}
