package com.tileshell.feature.start

import android.Manifest
import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tileshell.core.data.AppCatalogRepository
import com.tileshell.core.data.AppIconCache
import com.tileshell.core.data.AppCategories
import com.tileshell.core.data.AppEntry
import com.tileshell.core.data.HubEntries
import com.tileshell.core.data.HubTasks
import com.tileshell.feature.livetiles.QuickToggleTile
import com.tileshell.core.data.BackupFeedSource
import com.tileshell.core.data.AutoExportPrefs
import com.tileshell.core.data.AutoExportState
import com.tileshell.core.data.BackupManager
import com.tileshell.core.data.BackupWidget
import com.tileshell.core.data.CachedScreenshotPrefs
import com.tileshell.core.data.CountdownTile
import com.tileshell.core.data.FolderChild
import com.tileshell.core.data.HiddenApps
import com.tileshell.core.data.LayoutHistoryRepository
import com.tileshell.core.data.LayoutRepository
import com.tileshell.core.data.LayoutSnapshot
import com.tileshell.core.data.PinResult
import com.tileshell.core.data.hasPersonalizeTile
import com.tileshell.core.data.Section
import com.tileshell.core.data.SettingsAppMigration
import com.tileshell.core.data.CalendarSystemTile
import com.tileshell.core.data.CommodityTile
import com.tileshell.core.data.MarketsTile
import com.tileshell.core.data.SportsTile
import com.tileshell.core.data.StockTile
import com.tileshell.core.data.NoteRepository
import com.tileshell.core.data.StickyNoteTile
import com.tileshell.core.data.TaskListTile
import com.tileshell.core.data.TaskRepository
import com.tileshell.core.data.UserContentBackup
import com.tileshell.core.data.TileModel
import com.tileshell.core.data.hasNotesTile
import com.tileshell.core.data.isPersonalizeTile
import com.tileshell.core.data.TileSize
import com.tileshell.core.data.WeatherTile
import com.tileshell.core.data.settings.AppListStyle
import com.tileshell.core.data.settings.LauncherSettings
import com.tileshell.core.data.settings.SettingsRepository
import com.tileshell.core.data.settings.HomeStyle
import com.tileshell.core.data.settings.IconShape
import com.tileshell.core.data.settings.MonochromeIconTint
import com.tileshell.core.data.settings.TilePackMode
import com.tileshell.core.data.settings.isAnchored
import com.tileshell.feature.livetiles.DEFAULT_FEED_SOURCES
import com.tileshell.feature.livetiles.FeedRefreshWorker
import com.tileshell.feature.livetiles.FeedSource
import com.tileshell.feature.livetiles.FeedStore
import com.tileshell.feature.livetiles.PhotosStore
import com.tileshell.feature.livetiles.BackupExtras
import com.tileshell.feature.livetiles.WallpaperSlideshowStore
import com.tileshell.feature.livetiles.WeatherRefreshWorker
import com.tileshell.feature.livetiles.queryProfileName
import com.tileshell.feature.start.feed.HostedWidget
import com.tileshell.feature.start.feed.WidgetData
import com.tileshell.feature.start.feed.WidgetStore
import com.tileshell.feature.start.feed.clearLoneStacks
import com.tileshell.feature.start.feed.isRestorableWidgetId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Drives the Start screen: exposes the persisted layout as a [StateFlow], seeds
 * the WP default layout on first run, emits "go home" requests, and prunes
 * tiles for uninstalled packages (FR-5).
 */
class StartViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = LayoutRepository.create(application)
    private val catalogRepository = AppCatalogRepository(application)
    private val settingsRepository = SettingsRepository.create(application)
    private val historyRepository = LayoutHistoryRepository(application)
    private val feedStore = FeedStore.create(application)
    private val noteRepository = NoteRepository.create(application)
    private val launcherApps =
        application.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps

    // All layout mutations run on a single-thread context so committed edits are
    // serialized — they apply in call order and never interleave with one
    // another's transaction (S19 persistence hardening). The DAO ops are already
    // each a @Transaction; this guarantees ordering across them.
    @OptIn(ExperimentalCoroutinesApi::class)
    private val writeContext = Dispatchers.IO.limitedParallelism(1)

    val tiles: StateFlow<List<TileModel>> = repository.tiles.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    /** Named, collapsible Start-screen tile groups ("work", "games", ...). */
    val sections: StateFlow<List<Section>> = repository.sections.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    /** Persisted personalization (theme + accent), applied live (FR-7). */
    val settings: StateFlow<LauncherSettings> = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LauncherSettings(),
    )

    /** Live catalogue of installed launchable apps (drives category folders). */
    val apps: StateFlow<List<AppEntry>> = catalogRepository.apps.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    /** Packages hidden from the app list (personalize → hidden apps). */
    val hiddenPackages: StateFlow<Set<String>> = HiddenApps.hidden(application).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptySet(),
    )

    /** The user's subscribed news feeds (left feed discover section). */
    val feedSources: StateFlow<List<FeedSource>> = feedStore.data
        .map { it.sources }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = DEFAULT_FEED_SOURCES,
        )

    /** The active news-region presets (multi-select), for feed settings' region chips. */
    val feedRegions: StateFlow<Set<String>> = feedStore.data
        .map { it.regions }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptySet(),
        )

    /** Emitted when the user presses Home while already on Start. */
    private val _homeRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val homeRequests: SharedFlow<Unit> = _homeRequests

    // Reorder commits are debounced (S19): a flurry of drops coalesces into one
    // transactional write of the latest order. Buffered + DROP_OLDEST so a burst
    // never suspends the caller, and the freshest order always wins.
    private val reorderRequests = MutableSharedFlow<List<String>>(
        extraBufferCapacity = 8,
        onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST,
    )

    /**
     * Drag-driven float settings (tile transparency, corner radius, tile gap)
     * are debounced before they reach DataStore.
     *
     * Their sliders bind to `onValueChange`, not `onValueChangeFinished`, so
     * the tiles behind the sheet preview the change live as the finger moves —
     * which is the point, and worth keeping. But each setter is a bare
     * `updateData`, so an un-debounced drag re-serialized and rewrote the
     * *entire* LauncherSettings blob on every frame of the gesture, dozens of
     * times per second. Debouncing coalesces that into one write once the value
     * settles, exactly as [reorderRequests] already does for layout writes,
     * while the in-memory StateFlow the UI reads still updates immediately.
     */
    // Latest pending write per setting key. Holding them in a map rather than
    // relying on the flow's own conflation means a debounce triggered by one
    // slider can never discard another slider's pending value — the tick just
    // drains whatever is outstanding.
    private val pendingSettingWrites = java.util.concurrent.ConcurrentHashMap<String, suspend () -> Unit>()

    private val settingWrites = MutableSharedFlow<Unit>(
        extraBufferCapacity = 16,
        onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST,
    )

    /** True once the App-list page is the committed page. */
    private val _isAppList = MutableStateFlow(false)
    val isAppList: StateFlow<Boolean> = _isAppList.asStateFlow()

    /**
     * Whether the Start⇄App-list swipe is allowed. Flipped off by edit mode
     * and by open overlays (S16) once those land.
     */
    private val _swipeEnabled = MutableStateFlow(true)
    val swipeEnabled: StateFlow<Boolean> = _swipeEnabled.asStateFlow()

    /** True while the Start grid is in tile-edit mode (FR-3.1). */
    private val _editMode = MutableStateFlow(false)
    val editMode: StateFlow<Boolean> = _editMode.asStateFlow()

    /** The tile currently selected for editing (shows corner controls), if any. */
    private val _selectedTileId = MutableStateFlow<String?>(null)
    val selectedTileId: StateFlow<String?> = _selectedTileId.asStateFlow()

    /**
     * The id of the folder currently expanded inline on Start (FR-4, WP-style:
     * the folder tile becomes an up-arrow placeholder and its children appear
     * as extra rows right below it, pushing everything under it down), or
     * null. Only one at a time — expanding a different folder collapses this
     * one first.
     */
    private val _expandedFolderId = MutableStateFlow<String?>(null)
    val expandedFolderId: StateFlow<String?> = _expandedFolderId.asStateFlow()

    /** True while the personalize sheet is open (edit bar → personalize, FR-7). */
    private val _personalizeOpen = MutableStateFlow(false)
    val personalizeOpen: StateFlow<Boolean> = _personalizeOpen.asStateFlow()

    /** True while the about sheet is open (personalize → about). */
    private val _aboutOpen = MutableStateFlow(false)
    val aboutOpen: StateFlow<Boolean> = _aboutOpen.asStateFlow()

    /** True while the how-to-personalize guide sheet is open (personalize → guide). */
    private val _personalizeGuideOpen = MutableStateFlow(false)
    val personalizeGuideOpen: StateFlow<Boolean> = _personalizeGuideOpen.asStateFlow()

    /** True while the layout history sheet is open (personalize → layout history). */
    private val _historyOpen = MutableStateFlow(false)
    val historyOpen: StateFlow<Boolean> = _historyOpen.asStateFlow()

    /** True while the backup & restore sheet is open (personalize → backups, snapshots & reset). */
    private val _backupOpen = MutableStateFlow(false)
    val backupOpen: StateFlow<Boolean> = _backupOpen.asStateFlow()

    /** Which backup screen is (or was last) open: snapshots, the backup file, or reset. */
    private val _backupSection = MutableStateFlow(com.tileshell.feature.personalize.BackupSection.SNAPSHOTS)
    val backupSection: StateFlow<com.tileshell.feature.personalize.BackupSection> = _backupSection.asStateFlow()

    /**
     * The weather hub full-screen page (Start's weather tile → hub, replacing the
     * old "open a google.com search" fallback). Null = closed; a non-null
     * [WeatherHubTarget] carries the tapped tile's own location (device-follow or
     * a fixed place) so the hub shows that tile's forecast specifically.
     */
    private val _weatherHubTarget = MutableStateFlow<WeatherHubTarget?>(null)
    val weatherHubTarget: StateFlow<WeatherHubTarget?> = _weatherHubTarget.asStateFlow()

    fun openWeatherHub(location: WeatherTile.Location?) {
        recordHubOpen("weather")
        if (routeToTask("weather", location = location)) return
        _weatherHubTarget.value = WeatherHubTarget(location)
    }

    fun closeWeatherHub() {
        closeHubLayer { _weatherHubTarget.value = null }
    }

    /**
     * The music hub full-screen page (Start's music tile → hub). Unlike the
     * weather hub, the music tile carries no per-tile configuration to show —
     * one hub, one now-playing session — so this is a plain flag, not a
     * target holder. [musicHubInitialPage] is separate rather than folded
     * into a combined target type, since it's an optional one-shot "open
     * straight to this page" request (the dedicated music tile's back-face
     * quick-nav menu, via `MusicHubNavigation`) — every other caller keeps
     * passing no page at all, landing wherever the hub was last left.
     */
    private val _musicHubOpen = MutableStateFlow(false)
    val musicHubOpen: StateFlow<Boolean> = _musicHubOpen.asStateFlow()
    private val _musicHubInitialPage = MutableStateFlow<String?>(null)
    val musicHubInitialPage: StateFlow<String?> = _musicHubInitialPage.asStateFlow()

    /**
     * True in the activity that hosts one hub as its own Android task (`HubTaskActivity`, switch
     * `tileshell.hubTasks`): hubs open as layers there, since the task already is that hub. Set before the UI starts.
     */
    var inHubTask = false

    /** Opens hub [id] in its own task when the switch is on (and this is not already a hub task); false = open the layer. */
    private fun routeToTask(id: String, page: String? = null, location: WeatherTile.Location? = null): Boolean =
        !inHubTask && HubTasks.openHub(getApplication(), id, page, location)

    /** Counts opening [id] (from a tile, the app list, a widget...) for the app list's "recent" section, when hub entries are on. */
    private fun recordHubOpen(id: String) {
        if (HubEntries.ENABLED) HubEntries.recordOpen(getApplication(), id)
    }

    /**
     * Run before a hub layer starts closing (its Back, its own back button): a hub task uses it to turn its window
     * transparent so the close animation shows the real Start. Null in the main window.
     */
    var beforeHubClose: (suspend () -> Unit)? = null

    /**
     * Returns once every layout / settings write started so far has finished (they share one ordered context).
     * A hub task calls this before it finishes: its ViewModel is cleared then, which would cancel a save
     * started just before the hub closed (a pin, a wallpaper change, a snapshot).
     */
    suspend fun awaitPendingWrites() {
        // Joins the write jobs themselves: an empty block on [writeContext] only queued behind a write that was
        // occupying the dispatcher, and a DataStore / Room write that had suspended no longer does.
        kotlinx.coroutines.withTimeoutOrNull(3_000L) {
            pendingWrites.toList().joinAll()
            kotlinx.coroutines.withContext(writeContext) { }
        }
    }

    private val pendingWrites = java.util.concurrent.ConcurrentHashMap.newKeySet<kotlinx.coroutines.Job>()

    /** Starts a layout / settings write on [writeContext] and remembers it until it finishes ([awaitPendingWrites]). */
    private fun launchWrite(block: suspend kotlinx.coroutines.CoroutineScope.() -> Unit): kotlinx.coroutines.Job =
        viewModelScope.launch(writeContext, block = block).also { job ->
            pendingWrites.add(job)
            job.invokeOnCompletion { pendingWrites.remove(job) }
        }

    private val _wallpaperFlowActive = MutableStateFlow(false)

    /**
     * True while a wallpaper is picked but not yet applied (crop, landscape/portrait question, "where to apply"
     * chooser). A hub task (personalize) must not finish while this is set: finishing destroys the screen that
     * holds the pick, which is how a chosen photo used to vanish when the chooser appeared.
     */
    val wallpaperFlowActive: StateFlow<Boolean> = _wallpaperFlowActive

    fun setWallpaperFlowActive(active: Boolean) { _wallpaperFlowActive.value = active }

    /** Closes a hub layer through [beforeHubClose]: [setClosed] runs once that has finished. */
    private fun closeHubLayer(setClosed: () -> Unit) {
        val before = beforeHubClose
        if (before == null) setClosed() else viewModelScope.launch { before(); setClosed() }
    }

    /** Whether any hub layer is open (a hub task finishes itself when its last one closes). */
    val anyHubOpen: StateFlow<Boolean> by lazy {
        combine(
            listOf(
                _musicHubOpen, _calendarHubOpen, _peopleHubOpen, _productivityHubOpen, _batteryHubOpen,
                _moneyHubOpen, _marketsHubOpen, _sportsHubOpen, _clockHubOpen, _newsHubOpen,
                _shoppingHubOpen, _healthHubOpen, _panchangOpen, _personalizeOpen, _weatherHubTarget.map { it != null },
            ),
        ) { flags -> flags.any { it } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)
    }

    fun openMusicHub(page: String? = null) {
        recordHubOpen("music")
        // With tileshell.hubTasks on the hub is an activity of its own, in its own task (so it has its own
        // card in Android's recents); the layer below stays as the fallback and as today's behaviour.
        if (HubTasks.openMusic(getApplication(), page)) return
        _musicHubInitialPage.value = page
        _musicHubOpen.value = true
    }

    /** "pin to start" on a hub's entry in the app list: that hub's own tile, once (the same tiles "add live tiles" adds). */
    fun pinHub(id: String) {
        when (id) {
            "money" -> pinMoneyHub()
            "shopping" -> pinShoppingHub()
            "health" -> pinHealthHub()
            "news" -> pinNewsHub()
            "clock" -> pinClockHub()
            "sports" -> pinSportsHub()
            "productivity" -> pinProductivityHub()
            "personalize" -> launchWrite {
                val exists = tiles.value.hasPersonalizeTile()
                val result = if (!exists && repository.addDefaultTile("personalize", activePageSectionId)) PinResult.PINNED else PinResult.ALREADY_ON_START
                _pinMessage.tryEmit(pinOutcomeText(result, "home settings"))
            }
            // The panel itself has no tile: its toggles are pinned one by one from its edit mode.
            "quicksettings" -> _pinMessage.tryEmit("pin a toggle from the quick panel's edit mode")
            "markets" -> pinMarketsTile(MarketsTile.INDICES)
            "music", "people", "weather", "calendar", "battery" -> {
                val label = HubEntries.ALL.firstOrNull { it.id == id }?.label ?: id
                launchWrite {
                    // A people tile pinned to one of its pages ("what's new", favourites) is not the hub tile.
                    val exists = tiles.value.any {
                        it is TileModel.App && it.iconKey == id && it.activityName?.contains("hub:") != true
                    }
                    val result = if (!exists && repository.addDefaultTile(id, activePageSectionId)) PinResult.PINNED else PinResult.ALREADY_ON_START
                    _pinMessage.tryEmit(pinOutcomeText(result, label))
                }
            }
        }
    }

    /** A pin offered under a hub in the app list's long-press menu ([HubEntries.pinsFor]): the same tile the hub's own screens pin. */
    fun pinHubItem(pinId: String) {
        when {
            pinId.startsWith("markets:") -> pinMarketsTile(pinId.removePrefix("markets:"))
            pinId.startsWith("calsys:") -> pinCalendarSystem(pinId.removePrefix("calsys:"))
            pinId.startsWith("people:") -> pinId.removePrefix("people:").let { pinPeopleHubPage(it, it) }
            pinId.startsWith("toggle:") -> pinQuickToggle(pinId.removePrefix("toggle:"))
            pinId == "moonphase" -> pinMoonPhase()
            pinId == "countdown" -> pinCountdown()
            pinId == "mediaapps" -> pinMediaApps()
            pinId == "notepad" -> pinNotepad()
        }
    }

    /**
     * Pins one quick panel toggle to Start (from the panel's edit mode): a [QuickToggleTile] per toggle, or the
     * existing flashlight tile. One of each.
     */
    fun pinQuickToggle(id: String) {
        launchWrite {
            val label = if (id == "flashlight") "flashlight" else QuickToggleTile.defFor(id)?.label ?: return@launchWrite
            val exists = tiles.value.any {
                it is TileModel.App && if (id == "flashlight") it.iconKey == "flashlight" else QuickToggleTile.decode(it.activityName) == id
            }
            val added = !exists && if (id == "flashlight") {
                repository.addDefaultTile("flashlight", activePageSectionId)
            } else {
                repository.addDefaultTile(QuickToggleTile.ICON_KEY, activePageSectionId, QuickToggleTile.encode(id))
            }
            _pinMessage.tryEmit(pinOutcomeText(if (added) PinResult.PINNED else PinResult.ALREADY_ON_START, label))
        }
    }

    /**
     * Personalize's "edit start": edit mode belongs to the main Start screen, so from home settings' own task it
     * brings TileShell's home forward with a request to start editing, instead of editing a hidden copy.
     */
    fun editStartFromPersonalize() {
        closePersonalize()
        if (!inHubTask) {
            enterEdit(null)
            return
        }
        val app = getApplication<Application>()
        app.packageManager.getLaunchIntentForPackage(app.packageName)?.let {
            runCatching { app.startActivity(it.putExtra(EXTRA_ENTER_EDIT, true).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }

    /** Opens the hub with [id] (a [HubEntries] id), as chosen from the app list or quick search. */
    fun openHub(id: String, page: String? = null) {
        when (id) {
            "music" -> openMusicHub(page)
            "people" -> openPeopleHub(page)
            "weather" -> openWeatherHub(null)
            "calendar" -> openCalendarHub()
            "productivity" -> openProductivityHub(page)
            "clock" -> openClockHub()
            "battery" -> openBatteryHub()
            "money" -> openMoneyHub()
            "markets" -> openMarketsHub()
            "sports" -> openSportsHub()
            "news" -> openNewsHub()
            "shopping" -> openShoppingHub()
            "health" -> openHealthHub()
            "panchang" -> openPanchang()
            "personalize" -> openPersonalize()
            "quicksettings" -> openQuickPanel()
        }
    }

    fun closeMusicHub() {
        closeHubLayer { _musicHubOpen.value = false }
    }

    /**
     * The calendar hub full-screen page (Start's calendar tile → hub),
     * replacing the old "open the system calendar app" tap fallback. A plain
     * flag like the music hub's own — the calendar tile carries no
     * per-tile configuration to show.
     */
    private val _calendarHubOpen = MutableStateFlow(false)
    val calendarHubOpen: StateFlow<Boolean> = _calendarHubOpen.asStateFlow()

    fun openCalendarHub() {
        recordHubOpen("calendar")
        if (routeToTask("calendar")) return
        _calendarHubOpen.value = true
    }

    fun closeCalendarHub() {
        closeHubLayer { _calendarHubOpen.value = false }
    }

    /** The people hub full-screen page (Start's people tile → hub). A pinned
     * "what's new"/"recent" page tile (see [PeopleHubTile]) opens straight to
     * that page via [peopleHubInitialPage], same shape as the music hub's own
     * `musicHubInitialPage`. */
    private val _peopleHubOpen = MutableStateFlow(false)
    val peopleHubOpen: StateFlow<Boolean> = _peopleHubOpen.asStateFlow()
    private val _peopleHubInitialPage = MutableStateFlow<String?>(null)
    val peopleHubInitialPage: StateFlow<String?> = _peopleHubInitialPage.asStateFlow()

    fun openPeopleHub(page: String? = null) {
        recordHubOpen("people")
        if (routeToTask("people", page)) return
        _peopleHubInitialPage.value = page
        _peopleHubOpen.value = true
    }

    fun closePeopleHub() {
        closeHubLayer { _peopleHubOpen.value = false }
    }

    /** The battery hub (the battery tile or widget → hub). */
    /** True while the money hub is open. */
    private val _moneyHubOpen = MutableStateFlow(false)
    val moneyHubOpen: StateFlow<Boolean> = _moneyHubOpen.asStateFlow()

    private val _panchangOpen = MutableStateFlow(false)
    /** The Panchang tile's sheet (highlights and festivals). */
    val panchangOpen: StateFlow<Boolean> = _panchangOpen.asStateFlow()

    fun openPanchang() {
        if (routeToTask("panchang")) return
        _panchangOpen.value = true
    }

    fun closePanchang() {
        closeHubLayer { _panchangOpen.value = false }
    }

    fun openMoneyHub() {
        recordHubOpen("money")
        if (routeToTask("money")) return
        _moneyHubOpen.value = true
    }

    fun closeMoneyHub() {
        closeHubLayer { _moneyHubOpen.value = false }
    }

    /** Pin the money hub's own tile. */
    fun pinMoneyHub() {
        launchWrite {
            val exists = tiles.value.any { it is TileModel.App && it.iconKey == "money" }
            val result = if (!exists && repository.addDefaultTile("money", activePageSectionId)) PinResult.PINNED else PinResult.ALREADY_ON_START
            _pinMessage.tryEmit(pinOutcomeText(result, "money"))
        }
    }

    private val _panchangLanguageAsk = MutableStateFlow(false)

    /** True while the "panchang language" question is up (a panchang tile is being added for the first time). */
    val panchangLanguageAsk: StateFlow<Boolean> = _panchangLanguageAsk.asStateFlow()
    private var afterPanchangLanguage: (() -> Unit)? = null

    /** Runs [then] now, or after the user has picked the panchang's language when none has been chosen yet. */
    private fun withPanchangLanguage(then: () -> Unit) {
        if (com.tileshell.feature.livetiles.PanchangPrefs.languageChosen(getApplication())) {
            then()
        } else {
            afterPanchangLanguage = then
            _panchangLanguageAsk.value = true
        }
    }

    /** The answer to the language question; [language] null = leave the default and carry on. */
    fun answerPanchangLanguage(language: com.tileshell.core.data.PanchangLanguage?) {
        com.tileshell.feature.livetiles.PanchangPrefs.setLanguage(getApplication(), language ?: com.tileshell.core.data.PanchangLanguage.DEFAULT)
        _panchangLanguageAsk.value = false
        afterPanchangLanguage?.invoke()
        afterPanchangLanguage = null
    }

    /** Pin the panchang hub's tile: the calendar-systems tile with the Hindu panchang chosen. */
    fun pinPanchangTile(sectionId: String?) = withPanchangLanguage { pinPanchangTileNow(sectionId) }

    private fun pinPanchangTileNow(sectionId: String?) {
        launchWrite {
            val exists = tiles.value.any {
                it is TileModel.App && it.iconKey == "calsys" && com.tileshell.core.data.CalendarSystemTile.decode(it.activityName) == com.tileshell.core.data.HINDU_PANCHANG_ID
            }
            val result = if (!exists && repository.addDefaultTile("calsys", sectionId, com.tileshell.core.data.CalendarSystemTile.encode(com.tileshell.core.data.HINDU_PANCHANG_ID))) PinResult.PINNED else PinResult.ALREADY_ON_START
            _pinMessage.tryEmit(pinOutcomeText(result, "panchang"))
        }
    }

    /**
     * The photos slideshow tile, from personalize › live photos or the gallery app's menu: once only — a second
     * pin says it is already on Start. Needs a gallery app (the tile binds to the default one).
     */
    fun pinPhotosTile() {
        launchWrite {
            val exists = tiles.value.any { it is TileModel.App && it.iconKey == "photos" }
            val message = when {
                exists -> "already on start"
                repository.addDefaultTile("photos", activePageSectionId) -> "pinned photo slideshow to start"
                else -> "no photos app found on this phone"
            }
            _pinMessage.tryEmit(message)
        }
    }

    /** The calendar hub's "systems" page: a calendar-systems tile for [systemId] (the Hindu one asks its language first). */
    fun pinCalendarSystem(systemId: String) {
        if (systemId == com.tileshell.core.data.HINDU_PANCHANG_ID) {
            pinPanchangTile(activePageSectionId)
            return
        }
        launchWrite {
            val exists = tiles.value.any {
                it is TileModel.App && it.iconKey == "calsys" && com.tileshell.core.data.CalendarSystemTile.decode(it.activityName) == systemId
            }
            val label = com.tileshell.core.data.calendarSystemFor(systemId)?.displayName?.lowercase() ?: systemId
            val result = if (!exists && repository.addDefaultTile("calsys", activePageSectionId, com.tileshell.core.data.CalendarSystemTile.encode(systemId))) PinResult.PINNED else PinResult.ALREADY_ON_START
            _pinMessage.tryEmit(pinOutcomeText(result, label))
        }
    }

    /** The calendar hub's moon phase pin: once only. */
    fun pinMoonPhase() = pinOnce("moonphase", "moon phase")

    /** The calendar hub's countdown pin: once only (the countdown's date is asked for as the tile is added). */
    fun pinCountdown() = pinOnce("countdown", "countdown")

    private fun pinOnce(iconKey: String, label: String) {
        launchWrite {
            val exists = tiles.value.any { it is TileModel.App && it.iconKey == iconKey }
            if (exists) {
                _pinMessage.tryEmit("already on start")
            } else {
                addLiveTile(iconKey, activePageSectionId)
                _pinMessage.tryEmit(pinOutcomeText(PinResult.PINNED, label))
            }
        }
    }

    /** Debug builds only (see MainActivity `debug.calsys`): pin a calendar-systems tile for [systemId] and size it. */
    fun debugPinCalendarSystem(systemId: String, size: TileSize) {
        fun find() = tiles.value.filterIsInstance<TileModel.App>().lastOrNull {
            it.iconKey == "calsys" && com.tileshell.core.data.CalendarSystemTile.decode(it.activityName) == systemId
        }
        launchWrite {
            if (find() == null) {
                repository.addDefaultTile("calsys", null, com.tileshell.core.data.CalendarSystemTile.encode(systemId))
                kotlinx.coroutines.delay(1500)
            }
            find()?.let { repository.setTileSize(it.id, size) }
        }
    }

    private val _shoppingHubOpen = MutableStateFlow(false)
    val shoppingHubOpen: StateFlow<Boolean> = _shoppingHubOpen.asStateFlow()

    fun openShoppingHub() {
        recordHubOpen("shopping")
        if (routeToTask("shopping")) return
        _shoppingHubOpen.value = true
    }

    fun closeShoppingHub() {
        closeHubLayer { _shoppingHubOpen.value = false }
    }

    /** Pin the shopping hub's tile. */
    fun pinShoppingHub() {
        launchWrite {
            val exists = tiles.value.any { it is TileModel.App && it.iconKey == "shophub" }
            val result = if (!exists && repository.addDefaultTile("shophub", activePageSectionId)) PinResult.PINNED else PinResult.ALREADY_ON_START
            _pinMessage.tryEmit(pinOutcomeText(result, "shopping"))
        }
    }

    private val _healthHubOpen = MutableStateFlow(false)
    val healthHubOpen: StateFlow<Boolean> = _healthHubOpen.asStateFlow()

    fun openHealthHub() {
        recordHubOpen("health")
        if (routeToTask("health")) return
        _healthHubOpen.value = true
    }

    fun closeHealthHub() {
        closeHubLayer { _healthHubOpen.value = false }
    }

    /** Pin the health hub's tile. */
    fun pinHealthHub() {
        launchWrite {
            val exists = tiles.value.any { it is TileModel.App && it.iconKey == "healthhub" }
            val result = if (!exists && repository.addDefaultTile("healthhub", activePageSectionId)) PinResult.PINNED else PinResult.ALREADY_ON_START
            _pinMessage.tryEmit(pinOutcomeText(result, "health"))
        }
    }

    private val _newsHubOpen = MutableStateFlow(false)
    val newsHubOpen: StateFlow<Boolean> = _newsHubOpen.asStateFlow()

    fun openNewsHub() {
        recordHubOpen("news")
        if (routeToTask("news")) return
        _newsHubOpen.value = true
    }

    fun closeNewsHub() {
        closeHubLayer { _newsHubOpen.value = false }
    }

    /** Pin the news hub's tile. */
    fun pinNewsHub() {
        launchWrite {
            val exists = tiles.value.any { it is TileModel.App && it.iconKey == "newshub" }
            val result = if (!exists && repository.addDefaultTile("newshub", activePageSectionId)) PinResult.PINNED else PinResult.ALREADY_ON_START
            _pinMessage.tryEmit(pinOutcomeText(result, "news"))
        }
    }

    private val _clockHubOpen = MutableStateFlow(false)
    val clockHubOpen: StateFlow<Boolean> = _clockHubOpen.asStateFlow()

    fun openClockHub() {
        recordHubOpen("clock")
        if (routeToTask("clock")) return
        _clockHubOpen.value = true
    }

    fun closeClockHub() {
        closeHubLayer { _clockHubOpen.value = false }
    }

    /** Pin the clock hub's own tile (next alarm / running timer). */
    fun pinClockHub() {
        launchWrite {
            val exists = tiles.value.any { it is TileModel.App && (it.iconKey == "clockhub" || it.iconKey == "clock") }
            val result = if (!exists && repository.addDefaultTile("clock", activePageSectionId)) PinResult.PINNED else PinResult.ALREADY_ON_START
            _pinMessage.tryEmit(pinOutcomeText(result, "clock"))
        }
    }

    /** Pin a tile for one saved timer set: start, pause and stop from Start. One tile per set. */
    fun pinTimerSet(setId: String) {
        launchWrite {
            val exists = tiles.value.any { it is TileModel.App && it.iconKey == "timerset" && com.tileshell.core.data.clock.TimerSetTile.decode(it.activityName) == setId }
            val added = !exists && repository.addDefaultTile("timerset", activePageSectionId, com.tileshell.core.data.clock.TimerSetTile.encode(setId))
            _pinMessage.tryEmit(pinOutcomeText(if (added) PinResult.PINNED else PinResult.ALREADY_ON_START, "timer set"))
        }
    }

    private val _marketsHubOpen = MutableStateFlow(false)
    val marketsHubOpen: StateFlow<Boolean> = _marketsHubOpen.asStateFlow()

    fun openMarketsHub() {
        recordHubOpen("markets")
        if (routeToTask("markets")) return
        _marketsHubOpen.value = true
    }

    fun closeMarketsHub() {
        closeHubLayer { _marketsHubOpen.value = false }
    }

    /**
     * Pin a markets tile: [kind] is "indices" (the hub's own tile, showing the
     * indices marked on tile) or a watchlist kind ("stocks", "commodities",
     * "currencies", "crypto"), each its own tile showing what's marked of it.
     * One of each kind at most.
     */
    fun pinMarketsTile(kind: String) {
        launchWrite {
            val exists = tiles.value.any { it is TileModel.App && it.iconKey == "markets" && MarketsTile.decode(it.activityName) == kind }
            val activity = if (kind == MarketsTile.INDICES) null else MarketsTile.encode(kind)
            val result = if (!exists && repository.addDefaultTile("markets", activePageSectionId, activity)) PinResult.PINNED else PinResult.ALREADY_ON_START
            _pinMessage.tryEmit(pinOutcomeText(result, if (kind == MarketsTile.INDICES) "markets" else kind))
        }
    }

    private val _sportsHubOpen = MutableStateFlow(false)
    val sportsHubOpen: StateFlow<Boolean> = _sportsHubOpen.asStateFlow()

    fun openSportsHub() {
        recordHubOpen("sports")
        if (routeToTask("sports")) return
        _sportsHubOpen.value = true
    }

    fun closeSportsHub() {
        closeHubLayer { _sportsHubOpen.value = false }
    }

    /** Pin the sports hub's own tile. */
    fun pinSportsHub() {
        launchWrite {
            val exists = tiles.value.any { it is TileModel.App && it.iconKey == "sportshub" }
            val result = if (!exists && repository.addDefaultTile("sportshub", activePageSectionId)) PinResult.PINNED else PinResult.ALREADY_ON_START
            _pinMessage.tryEmit(pinOutcomeText(result, "sports"))
        }
    }

    /**
     * A sports tile for a favourite team, from the sports hub: pinned already
     * set to that team (no picking), unless one for it is already on Start.
     */
    fun pinSportsTeamTile(team: SportsTile.Selection) {
        launchWrite {
            val exists = tiles.value.any { tile ->
                when (tile) {
                    is TileModel.App -> tile.iconKey == "sports" && SportsTile.decode(tile.activityName)?.let { it.leagueSlug == team.leagueSlug && it.teamId == team.teamId } == true
                    is TileModel.Folder -> false
                }
            }
            val added = !exists && repository.addDefaultTile("sports", activePageSectionId, SportsTile.encode(team.leagueSlug, team.teamId, team.teamLabel))
            _pinMessage.tryEmit(if (added) "${team.teamLabel} tile added" else "${team.teamLabel} is already on start")
        }
    }

    private val _batteryHubOpen = MutableStateFlow(false)
    val batteryHubOpen: StateFlow<Boolean> = _batteryHubOpen.asStateFlow()

    fun openBatteryHub() {
        recordHubOpen("battery")
        if (routeToTask("battery")) return
        _batteryHubOpen.value = true
    }

    fun closeBatteryHub() {
        closeHubLayer { _batteryHubOpen.value = false }
    }

    /** The productivity hub (its Start tile → hub), same shape as the people hub. */
    private val _productivityHubOpen = MutableStateFlow(false)
    val productivityHubOpen: StateFlow<Boolean> = _productivityHubOpen.asStateFlow()
    private val _productivityHubInitialPage = MutableStateFlow<String?>(null)
    val productivityHubInitialPage: StateFlow<String?> = _productivityHubInitialPage.asStateFlow()

    fun openProductivityHub(page: String? = null) {
        recordHubOpen("productivity")
        if (routeToTask("productivity", page)) return
        _productivityHubInitialPage.value = page
        _productivityHubOpen.value = true
    }

    fun closeProductivityHub() {
        closeHubLayer { _productivityHubOpen.value = false }
    }

    /**
     * An image [Uri] shared into TileShell from another app (e.g. "share" from Gallery/Photos),
     * awaiting import + the crop overlay so the user can position it before it becomes the
     * wallpaper — mirrors the existing wallpaper-picker flow in [StartScreen]. Set by
     * [receiveSharedImage] (called from `MainActivity` when it receives an `ACTION_SEND` intent);
     * cleared once `StartScreen` has copied it into private storage and handed off to its own
     * `pendingWallpaperCropUri` state.
     */
    private val _sharedWallpaperUri = MutableStateFlow<Uri?>(null)
    val sharedWallpaperUri: StateFlow<Uri?> = _sharedWallpaperUri.asStateFlow()

    fun receiveSharedImage(uri: Uri) {
        _sharedWallpaperUri.value = uri
    }

    fun consumeSharedWallpaperUri() {
        _sharedWallpaperUri.value = null
    }

    /** Rolling history of the last 10 layout snapshots (newest first). */
    val layoutHistory: StateFlow<List<LayoutSnapshot>> = historyRepository.snapshots.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    /** True while the category-folders sheet is open (personalize → folders). */
    private val _foldersOpen = MutableStateFlow(false)
    val foldersOpen: StateFlow<Boolean> = _foldersOpen.asStateFlow()

    /** True while the hidden-apps sheet is open (personalize → hidden apps). */
    private val _hiddenAppsOpen = MutableStateFlow(false)
    val hiddenAppsOpen: StateFlow<Boolean> = _hiddenAppsOpen.asStateFlow()

    /** True while the add-widgets sheet is open (edit bar → add widgets). */
    private val _addWidgetsOpen = MutableStateFlow(false)
    val addWidgetsOpen: StateFlow<Boolean> = _addWidgetsOpen.asStateFlow()

    /** True while the tasks sheet is open (tapping the Tasks tile). */
    // Null = closed; otherwise the id of the specific Tasks tile/gadget whose
    // list the sheet should show — each pinned Tasks tile keeps its own
    // independent checklist now, not one list shared by every instance.
    private val _tasksOpen = MutableStateFlow<String?>(null)
    val tasksOpen: StateFlow<String?> = _tasksOpen.asStateFlow()

    /** True while the notes sheet is open (tapping the Notes tile). */
    private val _notesOpen = MutableStateFlow(false)
    val notesOpen: StateFlow<Boolean> = _notesOpen.asStateFlow()

    // Which note the notes sheet opens straight into (the productivity hub
    // opening a specific note); null = the list.
    private val _notesInitialNoteId = MutableStateFlow<Long?>(null)
    val notesInitialNoteId: StateFlow<Long?> = _notesInitialNoteId.asStateFlow()

    /** Id of the Sticky Note tile currently open in its editor, or null when closed. */
    private val _stickyNoteEditTileId = MutableStateFlow<String?>(null)
    val stickyNoteEditTileId: StateFlow<String?> = _stickyNoteEditTileId.asStateFlow()

    // The open sticky note's text, loaded from its linked note before the
    // editor opens (so the editor never seeds from an empty placeholder).
    private val _stickyNoteEditText = MutableStateFlow("")
    val stickyNoteEditText: StateFlow<String> = _stickyNoteEditText.asStateFlow()
    private val _stickyNoteEditTitle = MutableStateFlow("")
    val stickyNoteEditTitle: StateFlow<String> = _stickyNoteEditTitle.asStateFlow()

    // A sticky tile whose note was just created, before the tile row's new
    // link has come back through the tiles flow — so the next keystroke
    // updates that note instead of creating a second one.
    private val pendingStickyLinks = mutableMapOf<String, Long>()

    /** Id of the Countdown tile currently open in its editor, or null when closed. */
    private val _countdownEditTileId = MutableStateFlow<String?>(null)
    val countdownEditTileId: StateFlow<String?> = _countdownEditTileId.asStateFlow()

    /** Id of the Sports tile currently open in its team picker, or null when closed. */
    private val _sportsEditTileId = MutableStateFlow<String?>(null)
    val sportsEditTileId: StateFlow<String?> = _sportsEditTileId.asStateFlow()

    /** Id of the Stock tile currently open in its picker, or null when closed. */
    private val _stockEditTileId = MutableStateFlow<String?>(null)
    val stockEditTileId: StateFlow<String?> = _stockEditTileId.asStateFlow()

    /** Id of the Commodity tile currently open in its picker, or null when closed. */
    private val _commodityEditTileId = MutableStateFlow<String?>(null)
    val commodityEditTileId: StateFlow<String?> = _commodityEditTileId.asStateFlow()

    /** Id of the "calendar systems" tile currently open in its picker, or null when closed. */
    private val _calendarSystemEditTileId = MutableStateFlow<String?>(null)
    val calendarSystemEditTileId: StateFlow<String?> = _calendarSystemEditTileId.asStateFlow()

    /**
     * What the weather-location sheet is currently deciding: a brand new tile
     * ([WeatherLocationTarget.NewTile], not yet inserted — created only once
     * the user answers) or an existing tile being reconfigured
     * ([WeatherLocationTarget.ExistingTile]). Null = sheet closed. Modelled as
     * a sealed target rather than a bare tile id (the shape every other
     * picker above uses) because "add a weather tile" itself now has to ask
     * before there is any tile id to attach the sheet to.
     */
    private val _weatherLocationTarget = MutableStateFlow<WeatherLocationTarget?>(null)
    val weatherLocationTarget: StateFlow<WeatherLocationTarget?> = _weatherLocationTarget.asStateFlow()

    /** True while the permissions sheet is open (personalize → permissions). */
    private val _permissionsOpen = MutableStateFlow(false)
    val permissionsOpen: StateFlow<Boolean> = _permissionsOpen.asStateFlow()

    /** True while the news-region sheet is open (personalize → news region). */
    private val _newsRegionOpen = MutableStateFlow(false)
    val newsRegionOpen: StateFlow<Boolean> = _newsRegionOpen.asStateFlow()

    /** True while quick search is open (two-finger swipe-down on Start). */
    private val _searchOpen = MutableStateFlow(false)
    val searchOpen: StateFlow<Boolean> = _searchOpen.asStateFlow()

    /** True while the edge-strip settings sheet is open (personalize → edge strip). */
    private val _edgeStripOpen = MutableStateFlow(false)
    val edgeStripOpen: StateFlow<Boolean> = _edgeStripOpen.asStateFlow()

    /** True while the quick panel is open (two-finger swipe-up on Start, or its settings-gear-area tap affordance). */
    private val _quickPanelOpen = MutableStateFlow(false)
    val quickPanelOpen: StateFlow<Boolean> = _quickPanelOpen.asStateFlow()

    /**
     * True while the one-shot home-style (tiles vs icons) choice wizard is
     * open — shown once per device: on a genuinely fresh install, and once
     * for an existing install upgrading to the version that introduced ICONS
     * mode (both cases simply have [HomeStyleWizardPrefs.shown] unset, so no
     * version-number check is needed — see its own doc comment). Set in
     * [init], never re-opened once [chooseHomeStyle]/[skipHomeStyleWizard]
     * marks it shown.
     */
    private val _homeStyleWizardOpen = MutableStateFlow(false)
    val homeStyleWizardOpen: StateFlow<Boolean> = _homeStyleWizardOpen.asStateFlow()

    /** True when the setup wizard was opened from "reset start layout"
     *  rather than on first run: it rewrites the layout even for "default",
     *  and cancelling changes nothing. */
    private val _setupReset = MutableStateFlow(false)
    val setupReset: StateFlow<Boolean> = _setupReset.asStateFlow()

    /** Packages of the default layout's ordinary apps, pre-ticked in the
     *  wizard's custom list (see [LayoutRepository.defaultAppPackages]). */
    private val _setupDefaultPackages = MutableStateFlow<Set<String>>(emptySet())
    val setupDefaultPackages: StateFlow<Set<String>> = _setupDefaultPackages.asStateFlow()

    /**
     * The apps already pinned on Start, in Start's order, kept when the hubs
     * update card's "set up start with hubs" lays Start out again (user-requested):
     * pre-ticked in the custom list and added after the default layout. Empty for
     * "reset start layout", which starts over.
     */
    private val _setupPinnedPackages = MutableStateFlow<List<String>>(emptyList())
    val setupPinnedPackages: StateFlow<List<String>> = _setupPinnedPackages.asStateFlow()

    /**
     * True while the one-shot "what's new in this version" card is open — see
     * [WhatsNewSheet] and [WhatsNewPrefs]. Set in [init], only ever for a
     * device that has already run TileShell before (never on a genuinely
     * fresh install, which sees [homeStyleWizardOpen] instead — the two are
     * mutually exclusive by construction, checked in the same `if`/`else`).
     */
    private val _whatsNewOpen = MutableStateFlow(false)
    val whatsNewOpen: StateFlow<Boolean> = _whatsNewOpen.asStateFlow()

    fun dismissWhatsNew() {
        WhatsNewPrefs.markSeen(getApplication(), WHATS_NEW_VERSION_CODE)
        _whatsNewOpen.value = false
    }

    /** The hubs update card's "set up start with hubs": saves the current
     * layout to layout history, then runs the setup wizard from step 1 (its
     * reset path lays Start out with the hubs; cancelling keeps this layout). */
    fun setUpWithHubs() {
        dismissWhatsNew()
        saveLayoutSnapshot(label = "before hubs setup")
        openResetSetup(keepPinned = true)
    }

    fun setAppList(value: Boolean) {
        _isAppList.value = value
    }

    fun setSwipeEnabled(value: Boolean) {
        _swipeEnabled.value = value
    }

    /**
     * Enter edit mode with [tileId] selected (FR-3.1, fired by the 430 ms tile
     * long-press) — or with nothing selected ([tileId] null) when the
     * long-press instead landed on empty grid space, which still opens the
     * same add/add-widgets/personalize/done edit toolbar. Disables the pager
     * swipe and pauses live-tile animations (the latter is a no-op until
     * `:feature:livetiles` is wired into Start). A no-op while
     * [LauncherSettings.lockLayout] is on — this is the single choke point
     * every long-press/edit-mode entry routes through, so gating here blocks
     * all of them at once without touching each call site.
     */
    // ---- tile quick actions (long press on a tile) ----

    private val _tileMenu = MutableStateFlow<TileMenuRequest?>(null)

    /** The tile whose quick-action cluster is open, with its on-screen bounds; null when closed. */
    val tileMenu: StateFlow<TileMenuRequest?> = _tileMenu.asStateFlow()

    private val _tilePicker = MutableStateFlow<TilePickerRequest?>(null)

    /** A tile's colour or size picker asked for from its quick-action cluster; `StartPage` opens it and clears this. */
    val tilePicker: StateFlow<TilePickerRequest?> = _tilePicker.asStateFlow()

    fun requestTilePicker(request: TilePickerRequest) {
        _tilePicker.value = request
    }

    fun clearTilePicker() {
        _tilePicker.value = null
    }

    fun openTileMenu(request: TileMenuRequest) {
        _tileMenu.value = request
    }

    fun closeTileMenu() {
        _tileMenu.value = null
    }

    /** The app's own launcher shortcuts (e.g. compose, search), for the quick-action cluster. */
    suspend fun appShortcuts(packageName: String): List<com.tileshell.core.data.AppEntry> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { catalogRepository.shortcutsFor(packageName) }

    private val _tileOnlyEdit = MutableStateFlow(false)

    /**
     * True while edit mode was opened from a tile's quick actions: only that tile's own controls (move, resize,
     * colour, unpin) show, without the page headers, "add page" or the bottom edit bar.
     */
    val tileOnlyEdit: StateFlow<Boolean> = _tileOnlyEdit.asStateFlow()

    /** Edit mode for one tile only (the quick-action cluster's "edit"). */
    fun enterTileEdit(tileId: String) {
        enterEdit(tileId)
        if (_editMode.value) _tileOnlyEdit.value = true
    }

    private val _armedDrag = MutableStateFlow<ArmedDrag?>(null)

    /** A tile whose long press turned into a drag: the edit-mode grid gesture takes over the finger that is still down. */
    val armedDrag: StateFlow<ArmedDrag?> = _armedDrag.asStateFlow()

    private val _dragEntry = MutableStateFlow(false)

    /** True while move mode was entered by dragging after a long press (no "you can move it" hint then). */
    val dragEntry: StateFlow<Boolean> = _dragEntry.asStateFlow()

    /** Move mode for one tile, entered mid-gesture by dragging after a long press. False when the layout is locked. */
    fun enterTileEditByDrag(tileId: String, grab: androidx.compose.ui.geometry.Offset): Boolean {
        if (settings.value.lockLayout) return false
        closeTileMenu()
        enterTileEdit(tileId)
        if (!_editMode.value) return false
        _armedDrag.value = ArmedDrag(tileId, grab.x, grab.y)
        _dragEntry.value = true
        return true
    }

    fun clearArmedDrag() {
        _armedDrag.value = null
    }

    fun enterEdit(tileId: String?) {
        if (settings.value.lockLayout) return
        // Switching the selection while already editing keeps the mode; a fresh entry is a full edit.
        if (!_editMode.value) _tileOnlyEdit.value = false
        _selectedTileId.value = tileId
        _editMode.value = true
        _swipeEnabled.value = false
    }

    /**
     * Leave edit mode via any exit path (done, empty-space tap, plain tile tap,
     * Home or Back). Re-enables the swipe and resumes live-tile animations
     * (no-op for now). Safe to call when not editing.
     */
    fun exitEdit() {
        if (!_editMode.value) return
        _editMode.value = false
        _tileOnlyEdit.value = false
        _armedDrag.value = null
        _dragEntry.value = false
        _selectedTileId.value = null
        _swipeEnabled.value = true
    }

    /**
     * Removes tiles whose app was genuinely uninstalled while we were running.
     *
     * Two deliberate narrowings, both of which used to cause silent, permanent
     * loss of a user's Start layout:
     *
     * **Only this user's packages.** [user] was previously ignored, so a
     * package event in *another* profile deleted the tile for the same package
     * here. Pausing a work profile ("Pause work apps") or uninstalling an app
     * from it wiped the personal Start tile for, say, Chrome. The app catalogue
     * only ever enumerates [Process.myUserHandle] ([com.tileshell.core.data
     * .AppCatalogRepository]), so a tile can only ever refer to this user's
     * apps and events from any other profile are simply not ours to act on.
     *
     * **Uninstall only, never "unavailable".** [onPackagesUnavailable] does not
     * mean uninstalled — it fires when the apps are temporarily out of reach,
     * most commonly because external/adopted storage was unmounted or a
     * profile was paused. Treating it as an uninstall deleted tiles for apps
     * that were about to come straight back, and nothing restored them: for
     * *tile pruning* purposes [onPackagesAvailable] is a no-op. A real
     * uninstall always arrives via [onPackageRemoved], so nothing is missed
     * by ignoring it here.
     *
     * [onPackagesAvailable] still matters for the icon cache, though — it's
     * the documented signal for "the user just unlocked FBE-protected
     * storage" as well as adopted-storage remount, i.e. exactly the boot-time
     * race where some apps aren't yet resolvable when Start first composes
     * its tiles. Without clearing here, a tile that lost that race stayed on
     * the generic fallback glyph until the process restarted (a second
     * reboot), even though the app became available moments later. See
     * [AppIconCache.clear]'s doc comment.
     */
    private val packageCallback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String?, user: UserHandle?) {
            AppIconCache.clear()
            if (!isCurrentUser(user)) return
            packageName?.let(::prunePackage)
        }

        override fun onPackagesUnavailable(
            packageNames: Array<out String>?,
            user: UserHandle?,
            replacing: Boolean,
        ) = Unit

        override fun onPackageAdded(packageName: String?, user: UserHandle?) = Unit

        // An app update can change its launcher icon, so the process-wide icon
        // cache has to be dropped or a stale bitmap would outlive it. Cleared
        // wholesale rather than per-package: the cache is keyed by
        // component+size and an update can change any of a package's
        // activities, so a targeted eviction would need to enumerate them for
        // no real benefit — a full clear just costs one re-decode per visible
        // icon, and package changes are rare.
        override fun onPackageChanged(packageName: String?, user: UserHandle?) {
            AppIconCache.clear()
        }
        override fun onPackagesAvailable(
            packageNames: Array<out String>?,
            user: UserHandle?,
            replacing: Boolean,
        ) {
            AppIconCache.clear()
        }
    }

    @OptIn(kotlinx.coroutines.FlowPreview::class)
    private val debouncedReorders = reorderRequests.debounce(REORDER_DEBOUNCE_MS)

    @OptIn(kotlinx.coroutines.FlowPreview::class)
    private val debouncedSettingWrites = settingWrites.debounce(SETTING_WRITE_DEBOUNCE_MS)

    init {
        // Re-arm the scheduled auto-export (a no-op unless the user turned it on).
        AutoExportScheduler.sync(application)
        com.tileshell.feature.livetiles.HubAppChoices.ensureLoaded(application)
        // Weather / battery / health labels follow the units setting (auto = the phone's region).
        com.tileshell.feature.livetiles.Units.load(application)
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.settings.map { it.unitSystem }.distinctUntilChangedBy { u -> u }.collect {
                com.tileshell.feature.livetiles.Units.apply(getApplication(), it)
            }
        }
        // Background refreshes follow the "live data refresh" rates.
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.settings
                .map { listOf(it.weatherRefreshRate, it.newsRefreshRate, it.stockRefreshRate, it.commodityRefreshRate, it.sportsRefreshRate) to it }
                .distinctUntilChangedBy { it.first }
                .collect { (_, s) ->
                    com.tileshell.feature.livetiles.widget.RefreshRateScheduler.sync(getApplication(), s)
                }
        }
        // Clear ongoing timer notifications left by a session that ended while
        // the app was updated or killed (they would keep counting down).
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { com.tileshell.core.data.clock.ClockSessions.dropStaleNotifications(getApplication()) }
        }
        launchWrite {
            // A freshly seeded layout starts in multicolour (user-approved
            // default), so its group colours show.
            if (repository.seedIfEmpty()) {
                settingsRepository.setTileColorSource(com.tileshell.core.data.settings.TileColorSource.MULTICOLOR)
            }
            // Sticky mode is the fresh-install default (LauncherSettings), so the
            // very first layout needs its anchors seeded here too — not only on
            // an explicit user toggle (see seedStickySlots). FREE is anchored the
            // same way STICKY is (see TilePackMode.isAnchored) — without this,
            // a FREE-mode install would silently degenerate to append-only
            // auto-arrange, the exact bug already hit for STICKY.
            val initialSettings = settingsRepository.settings.first()
            if (initialSettings.tilePackMode.isAnchored) {
                seedStickySlots(initialSettings.columns)
            }
            migrateSettingsTile()
            migrateMusicTile()
            repository.unbindHubTilesFromApps()
            if (!HomeStyleWizardPrefs.shown(getApplication())) {
                _homeStyleWizardOpen.value = true
                _setupDefaultPackages.value = repository.defaultAppPackages()
            } else if (WhatsNewPrefs.shouldShow(getApplication(), WHATS_NEW_VERSION_CODE)) {
                _whatsNewOpen.value = true
            }
        }
        // Resolve the news-region preset from the device locale before reconciling
        // (order matters: reconcileDefaults reads FeedData.region, so it must run
        // after seedRegionDefaults has had a chance to set it) — then pull in any
        // news feeds/categories added in a newer app version (DataStore keeps the
        // first-seen list, so new defaults like state/entertainment need an explicit
        // reconcile to appear in existing installs).
        viewModelScope.launch(Dispatchers.IO) {
            feedStore.seedRegionDefaults(java.util.Locale.getDefault().country)
            feedStore.reconcileDefaults()
        }
        // Best-effort: seed the feed greeting's name from the device's own
        // contact profile, same shape as seedRegionDefaults above — only
        // while the setting is still blank, so it never overwrites a name the
        // user has since typed in or deliberately cleared from Personalize.
        // Also re-attempted from seedUserNameFromProfileIfBlank() whenever the
        // caller observes READ_CONTACTS transition to granted, since this
        // init-time attempt races the runtime permission dialog (denied here,
        // granted moments later) and the launcher's ViewModel/process is very
        // long-lived, so a one-shot init-only check may never get a second try.
        seedUserNameFromProfileIfBlank()
        // These two collect for the ViewModel's whole life: plain launches, not launchWrite, or awaitPendingWrites
        // (a closing hub task) would wait for them and always run into its timeout.
        viewModelScope.launch(writeContext) {
            debouncedReorders.collect { repository.reorderTiles(it) }
        }
        viewModelScope.launch(writeContext) {
            debouncedSettingWrites.collect {
                // Drain every outstanding key, not just the one that triggered.
                pendingSettingWrites.keys.toList().forEach { key ->
                    pendingSettingWrites.remove(key)?.invoke()
                }
            }
        }
        launcherApps.registerCallback(packageCallback, Handler(Looper.getMainLooper()))
    }

    /**
     * Best-effort seed of the feed greeting's name from the device's own contact
     * profile. Safe to call repeatedly (e.g. on every READ_CONTACTS grant, or from
     * ON_RESUME) — it only writes when [LauncherSettings.userName] is still blank,
     * so it never overwrites a name the user has since typed in or cleared.
     */
    fun seedUserNameFromProfileIfBlank() {
        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            val current = settingsRepository.settings.first()
            if (current.userName.isBlank() &&
                ContextCompat.checkSelfPermission(app, Manifest.permission.READ_CONTACTS) ==
                PackageManager.PERMISSION_GRANTED
            ) {
                queryProfileName(app)?.let { settingsRepository.setUserName(it) }
            }
        }
    }

    /**
     * Toggle a folder's inline expansion (FR-4, WP-style): tapping a collapsed
     * folder expands it (and collapses whatever else was expanded); tapping
     * the expanded placeholder again collapses it. Unlike the previous modal
     * overlay, this doesn't touch the pager swipe — there's no full-screen
     * surface to protect, so only edit mode gates that (as usual).
     */
    fun toggleFolder(id: String) {
        _expandedFolderId.value = if (_expandedFolderId.value == id) null else id
    }

    /** Collapse whichever folder is expanded. Safe when none is. */
    fun collapseFolder() {
        _expandedFolderId.value = null
    }

    /** Open the personalize sheet (FR-7). Reachable from the edit bar. */
    fun openPersonalize() {
        recordHubOpen("personalize")
        // Its own card in Android's recents, like the hubs (tileshell.hubTasks).
        if (routeToTask("personalize")) return
        _personalizeOpen.value = true
    }

    /** Close the personalize sheet. Safe when none is open. */
    fun closePersonalize() {
        closeHubLayer { _personalizeOpen.value = false }
    }

    /** Open the about sheet (personalize → about). */
    fun openAbout() {
        _aboutOpen.value = true
    }

    /** Close the about sheet. */
    fun closeAbout() {
        _aboutOpen.value = false
    }

    /**
     * Re-open the "what's new" card on demand — tapping the version pill in
     * the about sheet (user-requested: "if i tap on that show this
     * whatsnew"). Unlike the one-shot auto-trigger in [init], this always
     * shows regardless of [WhatsNewPrefs]'s own already-seen state; closes
     * about/personalize first since [whatsNewOpen]'s own display condition in
     * `StartScreen.kt` is gated off while either is open (mirrors every other
     * "jump to a different overlay from within this one" action in this file).
     */
    fun reopenWhatsNew() {
        _aboutOpen.value = false
        _personalizeOpen.value = false
        if (inHubTask) {
            // About runs in its own hub task, which closes with it, taking the card along (it flashed and went):
            // ask the main Start to show the card instead.
            val app = getApplication<Application>()
            app.packageManager.getLaunchIntentForPackage(app.packageName)?.let {
                runCatching { app.startActivity(it.putExtra(EXTRA_SHOW_WHATS_NEW, true).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            return
        }
        _whatsNewOpen.value = true
    }

    /** Open the how-to-personalize guide sheet (personalize → guide). */
    fun openPersonalizeGuide() {
        _personalizeGuideOpen.value = true
    }

    /** Close the how-to-personalize guide sheet. */
    fun closePersonalizeGuide() {
        _personalizeGuideOpen.value = false
    }

    /** Open the layout history sheet (personalize → history). */
    fun openHistory() { _historyOpen.value = true }

    /** Close the layout history sheet. */
    fun closeHistory() { _historyOpen.value = false }

    /** Open the backup & restore sheet (personalize → backups, snapshots & reset). */
    fun openBackup(section: com.tileshell.feature.personalize.BackupSection = com.tileshell.feature.personalize.BackupSection.SNAPSHOTS) {
        _backupSection.value = section
        _backupOpen.value = true
    }

    /** Close the backup & restore sheet. */
    fun closeBackup() { _backupOpen.value = false }

    /** Open the category-folders sheet (personalize → folders). */
    fun openFolders() {
        _foldersOpen.value = true
    }

    /** Close the category-folders sheet. */
    fun closeFolders() {
        _foldersOpen.value = false
    }

    /** Open the hidden-apps sheet (personalize → hidden apps). */
    fun openHiddenApps() {
        _hiddenAppsOpen.value = true
    }

    /** Close the hidden-apps sheet. */
    fun closeHiddenApps() {
        _hiddenAppsOpen.value = false
    }

    /** Open the add-widgets sheet (edit bar → add widgets). */
    fun openAddWidgets() {
        _addWidgetsOpen.value = true
    }

    /** Close the add-widgets sheet. */
    fun closeAddWidgets() {
        _addWidgetsOpen.value = false
    }

    /** Open the tasks sheet for one specific pinned Tasks tile's own list. */
    fun openTasks(listId: String) {
        _tasksOpen.value = listId
    }

    /** Close the tasks sheet. */
    fun closeTasks() {
        _tasksOpen.value = null
    }

    /** Open the notes sheet (tapping the Notes tile). */
    fun openNotes(noteId: Long? = null) {
        _notesInitialNoteId.value = noteId
        _notesOpen.value = true
    }

    /** Close the notes sheet. */
    fun closeNotes() {
        _notesOpen.value = false
    }

    /** Open a Sticky Note tile's own dedicated editor (tapping that tile). */
    fun openStickyNoteEditor(id: String) {
        viewModelScope.launch {
            val tile = tiles.value.firstOrNull { it.id == id } as? TileModel.App
            val noteId = StickyNoteTile.decode(tile?.activityName) ?: pendingStickyLinks[id]
            val note = noteId?.let { noteRepository.get(it) }
            _stickyNoteEditText.value = note?.text.orEmpty()
            _stickyNoteEditTitle.value = note?.title.orEmpty()
            _stickyNoteEditTileId.value = id
        }
    }

    /** Close the Sticky Note editor. */
    fun closeStickyNoteEditor() {
        _stickyNoteEditTileId.value = null
    }

    /** Overwrite a Sticky Note tile's text — its linked note's text. A tile
     * with no note yet (freshly added) creates one on the first keystroke and
     * links the tile to it. */
    fun setStickyNoteText(id: String, text: String) {
        launchWrite { noteRepository.updateText(stickyNoteIdFor(id), text) }
    }

    /** The sticky note tile's title — its linked note's title. */
    fun setStickyNoteTitle(id: String, title: String) {
        launchWrite { noteRepository.updateTitle(stickyNoteIdFor(id), title) }
    }

    /** The note a sticky tile is linked to, creating and linking one the first
     * time an unlinked tile is edited. Runs on [writeContext], so edits stay
     * ordered and a second keystroke never creates a second note. */
    private suspend fun stickyNoteIdFor(tileId: String): Long {
        val tile = tiles.value.firstOrNull { it.id == tileId } as? TileModel.App
        StickyNoteTile.decode(tile?.activityName)?.let { return it }
        pendingStickyLinks[tileId]?.let { return it }
        val created = noteRepository.createNote()
        pendingStickyLinks[tileId] = created
        repository.setTileText(tileId, StickyNoteTile.encode(created))
        return created
    }

    /** Open a Countdown tile's own dedicated editor (tapping that tile). */
    fun openCountdownEditor(id: String) {
        _countdownEditTileId.value = id
    }

    /** Close the Countdown editor. */
    fun closeCountdownEditor() {
        _countdownEditTileId.value = null
    }

    /** Overwrite a Countdown tile's own encoded target date + label. */
    fun setCountdownData(id: String, targetIsoDate: String, label: String) {
        launchWrite {
            repository.setTileText(id, CountdownTile.encode(targetIsoDate, label))
        }
    }

    /** Open a Sports tile's own team picker (tapping that tile). */
    fun openSportsEditor(id: String) {
        _sportsEditTileId.value = id
    }

    /** Close the Sports team picker. */
    fun closeSportsEditor() {
        _sportsEditTileId.value = null
    }

    /** Overwrite a Sports tile's own encoded league + team selection. */
    fun setSportsTeam(id: String, leagueSlug: String, teamId: String, teamLabel: String) {
        launchWrite {
            repository.setTileText(id, SportsTile.encode(leagueSlug, teamId, teamLabel))
        }
    }

    /** Open a Stock tile's own picker (tapping that tile). */
    fun openStockEditor(id: String) {
        _stockEditTileId.value = id
    }

    /** Close the Stock picker. */
    fun closeStockEditor() {
        _stockEditTileId.value = null
    }

    /** Overwrite a Stock tile's own encoded single-symbol selection. */
    fun setStockSingle(id: String, symbol: String, displayName: String) {
        launchWrite {
            repository.setTileText(id, StockTile.encodeSingle(symbol, displayName))
        }
    }

    /** Overwrite a Stock tile's own encoded category (sector basket) selection. */
    fun setStockCategory(id: String, categoryId: String, displayName: String) {
        launchWrite {
            repository.setTileText(id, StockTile.encodeCategory(categoryId, displayName))
        }
    }

    /** Overwrite a Stock tile's own encoded custom multi-stock list selection. */
    fun setStockMulti(id: String, symbols: List<Pair<String, String>>, displayName: String) {
        launchWrite {
            repository.setTileText(id, StockTile.encodeMultiStock(symbols, displayName))
        }
    }

    /** Open a Commodity tile's own picker (tapping that tile). */
    fun openCommodityEditor(id: String) {
        _commodityEditTileId.value = id
    }

    /** Close the Commodity picker. */
    fun closeCommodityEditor() {
        _commodityEditTileId.value = null
    }

    /** Overwrite a Commodity tile's own encoded symbol selection. */
    fun setCommodity(id: String, symbol: String, displayName: String) {
        launchWrite {
            repository.setTileText(id, CommodityTile.encode(symbol, displayName))
        }
    }

    /** Open a "calendar systems" tile's own picker (tapping that tile). */
    fun openCalendarSystemEditor(id: String) {
        _calendarSystemEditTileId.value = id
    }

    /** Close the calendar system picker. */
    fun closeCalendarSystemEditor() {
        _calendarSystemEditTileId.value = null
    }

    /** Overwrite a "calendar systems" tile's own encoded system selection. */
    fun setCalendarSystem(id: String, systemId: String) {
        val write = {
            launchWrite {
                repository.setTileText(id, CalendarSystemTile.encode(systemId))
            }
            Unit
        }
        if (systemId == com.tileshell.core.data.HINDU_PANCHANG_ID) withPanchangLanguage(write) else write()
    }

    /**
     * Opens the weather-location sheet for a brand new tile (Start's "add
     * widgets" sheet's weather entry) — user-requested: "when weather tile
     * and widget is added, ask for current location or select location."
     * Nothing is inserted until [setWeatherLocationCurrent]/[setWeatherLocationPlace]
     * answers; backing out via [closeWeatherLocationSheet] adds nothing, same
     * as declining any other picker mid-add. [sectionId] is the currently
     * active section tab (user-requested: a newly pinned live tile should
     * land in whichever section is showing, not always unsectioned/main).
     */
    fun openWeatherLocationForNewTile(sectionId: String? = null) {
        _weatherLocationTarget.value = WeatherLocationTarget.NewTile(sectionId)
    }

    /** Reopens the same sheet to change an already-pinned weather tile's location. */
    fun openWeatherLocationEditor(id: String) {
        _weatherLocationTarget.value = WeatherLocationTarget.ExistingTile(id)
    }

    fun closeWeatherLocationSheet() {
        _weatherLocationTarget.value = null
    }

    /** "Use current location" answer — creates or overwrites, per the open [WeatherLocationTarget]. */
    fun setWeatherLocationCurrent() {
        applyWeatherLocation(WeatherTile.encode(WeatherTile.Location.Current))
    }

    /** "Search a place" answer, once one is tapped in the results list. */
    fun setWeatherLocationPlace(lat: Double, lon: Double, name: String) {
        applyWeatherLocation(WeatherTile.encode(WeatherTile.Location.Fixed(lat, lon, name)))
    }

    private fun applyWeatherLocation(encoded: String) {
        val target = _weatherLocationTarget.value ?: return
        _weatherLocationTarget.value = null
        launchWrite {
            when (target) {
                is WeatherLocationTarget.NewTile -> repository.addWeatherTile(encoded, target.sectionId)
                is WeatherLocationTarget.ExistingTile -> repository.setTileText(target.id, encoded)
            }
        }
        // A newly placed (or just re-pointed) weather tile shouldn't wait out
        // the ~30-min periodic refresh for its first real reading.
        WeatherRefreshWorker.refreshNow(getApplication())
    }

    /** Open the permissions sheet (personalize → permissions). */
    fun openPermissions() {
        _permissionsOpen.value = true
    }

    /** Close the permissions sheet. */
    fun closePermissions() {
        _permissionsOpen.value = false
    }

    /** Open the news-region sheet (personalize → news region). */
    fun openNewsRegion() {
        _newsRegionOpen.value = true
    }

    /** Close the news-region sheet. */
    fun closeNewsRegion() {
        _newsRegionOpen.value = false
    }

    /** Open quick search (two-finger swipe-down on Start). Disables the pager swipe. */
    fun openEdgeStrip() { _edgeStripOpen.value = true }
    fun closeEdgeStrip() { _edgeStripOpen.value = false }

    fun openSearch() {
        _searchOpen.value = true
        _swipeEnabled.value = false
    }

    /** Close quick search and re-enable the swipe. Safe when not open. */
    fun closeSearch() {
        if (!_searchOpen.value) return
        _searchOpen.value = false
        _swipeEnabled.value = true
    }

    /** Open the quick panel (two-finger swipe-up on Start). Doesn't touch the pager swipe — mirrors openBackup/openPersonalize, not openSearch. */
    fun openQuickPanel() {
        recordHubOpen("quicksettings")
        _quickPanelOpen.value = true
    }

    /** Close the quick panel. Safe when not open. */
    fun closeQuickPanel() { _quickPanelOpen.value = false }

    /** Unhide [packageName], returning it to the app list. */
    fun unhide(packageName: String) {
        viewModelScope.launch { HiddenApps.unhide(getApplication(), packageName) }
    }

    /**
     * Create a folder named [name] holding [apps] on the Start grid (category
     * folders). No-op when [apps] is empty. The sheet stays open so the user
     * can create additional category folders without reopening it.
     */
    fun createFolder(name: String, apps: List<AppEntry>) {
        if (apps.isEmpty()) return
        val folderName = name.trim().ifEmpty { "folder" }
        launchWrite {
            repository.createFolder(folderName, apps)
        }
    }


    /** Switch theme (FR-7); persisted and applied live. */
    fun setFollowSystemTheme(follow: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setFollowSystemTheme(follow) }
    }

    fun setTheme(dark: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setDark(dark) }
    }

    /** Set the global accent colour (FR-7); persisted and applied live. */
    fun setAccent(accentId: String) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setAccent(accentId) }
    }

    /** Toggle transparent-tile ("glass") mode (FR-7). */
    fun setGlass(glass: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setGlass(glass) }
    }

    fun setGlassColor(color: com.tileshell.core.data.settings.GlassColor) {
        queueSettingWrite("glassColor") { settingsRepository.setGlassColor(color) }
    }

    fun setTintStrength(strength: Float) {
        queueSettingWrite("tintStrength") { settingsRepository.setTintStrength(strength) }
    }

    /** Set the tile-transparency slider value 0..1 (FR-7). */
    fun setTransparency(transparency: Float) {
        queueSettingWrite("transparency") { settingsRepository.setTransparency(transparency) }
    }

    /** Toggle the blur-wallpaper effect (FR-7). */
    fun setBlur(blur: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setBlur(blur) }
    }

    /** Remove all wallpaper (shows the theme bg colour). */
    fun clearWallpaper() {
        launchWrite { settingsRepository.clearWallpaper() }
    }

    /** Select a bundled gradient wallpaper, clearing any custom photo (FR-7). */
    fun setWallpaper(wallpaperId: String) {
        launchWrite { settingsRepository.setWallpaper(wallpaperId) }
    }

    /** Persist a user-picked custom wallpaper URI and its crop alignment/zoom (FR-7). */
    fun setCustomWallpaper(uri: String, alignX: Float = 0.5f, alignY: Float = 0.5f, zoom: Float = 1f) {
        launchWrite {
            settingsRepository.setCustomWallpaper(uri, alignX, alignY, zoom)
        }
    }

    /**
     * Apply a bundled gradient wallpaper AND push it to [target] (Personalize's
     * "home screen / lock screen / home + lock screen" chooser, shown before
     * anything is set — mirrors the OEM wallpaper-picker flow). Nothing here
     * runs unless the user actually picked a target; there is no bare
     * "just set it for TileShell" path anymore, by design.
     */
    fun setWallpaperWithSync(wallpaperId: String, target: com.tileshell.core.data.settings.WallpaperSyncTarget) {
        val context = getApplication<Application>()
        wallpaperSyncScope.launch {
            settingsRepository.setWallpaper(wallpaperId)
            settingsRepository.setWallpaperSyncTarget(target)
            reportWallpaperSync(context, SystemWallpaperSync.apply(
                context = context, target = target,
                gradientId = wallpaperId, customWallpaperUri = null,
                alignX = 0.5f, alignY = 0.5f, zoom = 1f, dark = settings.value.dark,
            ))
        }
    }

    /** Says why the phone's own wallpaper wasn't changed (null = it was). */
    private suspend fun reportWallpaperSync(context: Application, error: String?) {
        if (error == null) return
        kotlinx.coroutines.withContext(Dispatchers.Main) {
            android.widget.Toast.makeText(context, "couldn't set the phone wallpaper: $error", android.widget.Toast.LENGTH_LONG).show()
        }
    }

    /** Photo counterpart of [setWallpaperWithSync]. */
    fun setCustomWallpaperWithSync(
        uri: String,
        alignX: Float,
        alignY: Float,
        zoom: Float,
        target: com.tileshell.core.data.settings.WallpaperSyncTarget,
    ) {
        val context = getApplication<Application>()
        wallpaperSyncScope.launch {
            settingsRepository.setCustomWallpaper(uri, alignX, alignY, zoom)
            settingsRepository.setWallpaperSyncTarget(target)
            reportWallpaperSync(context, SystemWallpaperSync.apply(
                context = context, target = target,
                gradientId = settings.value.wallpaperId, customWallpaperUri = uri,
                alignX = alignX, alignY = alignY, zoom = zoom, dark = settings.value.dark,
            ))
        }
    }

    /**
     * Bing-history counterpart of [setWallpaperWithSync]. `BingWallpaperWorker
     * .applyImage` downloads asynchronously and only then persists the final
     * local file URI, so — unlike the other two, which know their target
     * bitmap immediately — this waits (bounded, in case the download fails)
     * for that URI to actually land before pushing it to [target].
     */
    fun applyBingImageWithSync(imageUrl: String, target: com.tileshell.core.data.settings.WallpaperSyncTarget) {
        val context = getApplication<Application>()
        wallpaperSyncScope.launch {
            val previousUri = settings.value.customWallpaperUri
            settingsRepository.setWallpaperSyncTarget(target)
            com.tileshell.feature.livetiles.BingWallpaperWorker.applyImage(context, imageUrl)
            val newUri = kotlinx.coroutines.withTimeoutOrNull(20_000L) {
                settings.first { it.customWallpaperUri != null && it.customWallpaperUri != previousUri }
            }?.customWallpaperUri ?: return@launch
            val s = settings.value
            reportWallpaperSync(context, SystemWallpaperSync.apply(
                context = context, target = target,
                gradientId = s.wallpaperId, customWallpaperUri = newUri,
                alignX = s.wallpaperAlignX, alignY = s.wallpaperAlignY, zoom = s.wallpaperZoom, dark = s.dark,
            ))
        }
    }

    /**
     * Turn the Microsoft Bing daily wallpaper on or off. Enabling flips the setting,
     * schedules the daily refresh and kicks an immediate download; disabling clears the
     * image (reverting to the gradient) and cancels the work.
     */
    fun setBingWallpaper(on: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setBingWallpaper(on) }
        val context = getApplication<Application>()
        if (on) {
            com.tileshell.feature.livetiles.BingWallpaperWorker.ensureScheduled(context)
            com.tileshell.feature.livetiles.BingWallpaperWorker.refreshNow(context)
        } else {
            com.tileshell.feature.livetiles.BingWallpaperWorker.cancel(context)
        }
    }

    /** Update only the focal-point alignment/zoom of the active custom/Bing wallpaper. */
    fun setWallpaperAlignment(alignX: Float, alignY: Float, zoom: Float = 1f) {
        launchWrite {
            settingsRepository.setWallpaperAlignment(alignX, alignY, zoom)
        }
    }

    /**
     * Turn the wallpaper slideshow on or off (rotates through `WallpaperSlideshowStore`'s
     * photos on a timer instead of one fixed photo; mutually exclusive with Bing).
     * Enabling schedules the periodic rotation and — if photos are already picked —
     * applies the first one immediately, same "instant feedback" as picking a single
     * custom wallpaper; disabling cancels the rotation and leaves the current photo
     * showing (mirrors [setBingWallpaper]'s own on/off split).
     */
    fun setWallpaperSlideshowEnabled(on: Boolean) {
        val context = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.setWallpaperSlideshowEnabled(on)
            if (on) {
                val uris = com.tileshell.feature.livetiles.WallpaperSlideshowStore.create(context).read().uris
                if (uris.isNotEmpty()) {
                    settingsRepository.setWallpaperSlide(uris.first(), 0)
                    com.tileshell.feature.livetiles.SlideSystemSync.apply(context, settings.value.wallpaperSyncTarget, uris.first())
                }
            }
        }
        if (on) {
            com.tileshell.feature.livetiles.WallpaperSlideshowWorker.ensureScheduled(
                context, settings.value.wallpaperSlideshowIntervalMin,
            )
        } else {
            com.tileshell.feature.livetiles.WallpaperSlideshowWorker.cancel(context)
        }
    }

    /** Where slides are set: the app only, home, lock or both; applies the current slide now. */
    fun setSlideshowSyncTarget(target: com.tileshell.core.data.settings.WallpaperSyncTarget) {
        val context = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.setWallpaperSyncTarget(target)
            val s = settings.value
            val uri = s.customWallpaperUri
            if (s.wallpaperSlideshowEnabled && uri != null) {
                com.tileshell.feature.livetiles.SlideSystemSync.apply(context, target, uri)
            }
        }
    }

    /** Set the slideshow rotation interval in minutes; reschedules immediately if already on. */
    fun setWallpaperSlideshowInterval(minutes: Int) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setWallpaperSlideshowInterval(minutes) }
        if (settings.value.wallpaperSlideshowEnabled) {
            com.tileshell.feature.livetiles.WallpaperSlideshowWorker.ensureScheduled(getApplication(), minutes)
        }
    }

    /** Apply [uri] at [index] as the current slideshow photo (used when photos are (re)picked). */
    fun setWallpaperSlide(uri: String, index: Int) {
        val context = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.setWallpaperSlide(uri, index)
            if (settings.value.wallpaperSlideshowEnabled) {
                com.tileshell.feature.livetiles.SlideSystemSync.apply(context, settings.value.wallpaperSyncTarget, uri)
            }
        }
    }

    /** After slideshow photos were removed: shows the first one left, or no
     * picture when none are, so a removed slide never lingers on screen. */
    fun refreshWallpaperSlide(remaining: List<String>) {
        viewModelScope.launch(Dispatchers.IO) {
            val current = settings.value.customWallpaperUri
            when {
                remaining.isEmpty() -> settingsRepository.clearWallpaperSlide()
                current !in remaining -> {
                    settingsRepository.setWallpaperSlide(remaining.first(), 0)
                    com.tileshell.feature.livetiles.SlideSystemSync.apply(
                        getApplication(), settings.value.wallpaperSyncTarget, remaining.first(),
                    )
                }
            }
        }
    }

    /**
     * Pin a specific Bing image (chosen from the history viewer) as the wallpaper.
     * Downloads it off-thread via the worker; stays in Bing mode (daily auto-refresh
     * keeps running and will replace it on the next scheduled run).
     */
    fun applyBingImage(imageUrl: String) {
        com.tileshell.feature.livetiles.BingWallpaperWorker.applyImage(getApplication(), imageUrl)
    }

    /** Toggle "wallpaper behind tiles" mode (dark screen, show-through tiles). */
    fun setTiledWallpaper(on: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setTiledWallpaper(on) }
    }

    /** Switch tiles to the "borderless" style (no fill, no outline). */
    fun setTintedTiles(on: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setTintedTiles(on) }
    }

    fun setBorderlessTiles(on: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setBorderlessTiles(on) }
    }

    /** Show/hide the 1dp hairline around glass / "behind tiles" tiles. */
    fun setTileOutline(on: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setTileOutline(on) }
    }

    /**
     * Toggle the left "feed" page (the 3rd pager page reached by swiping right).
     *
     * Turning it off also stops the background RSS refresh. That used to be
     * missing entirely: the worker is scheduled the first time the feed page is
     * opened and nothing ever cancelled it, so a user who tried the feed once
     * and then switched it off kept a 30-minute network fetch running for the
     * life of the install. Turning the feed back on re-schedules it — the feed
     * page's own `LaunchedEffect` calls `ensureScheduled` whenever it appears.
     */
    fun setFeedEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.setFeedEnabled(enabled)
            if (!enabled) FeedRefreshWorker.cancel(getApplication())
        }
    }

    /** Set the name shown in the feed's "good morning, `<name>`" greeting. */
    fun setUserName(name: String) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setUserName(name) }
    }

    /** Master on/off switch for live-tile flipping/updates. */
    fun setLiveTilesEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setLiveTilesEnabled(enabled) }
    }

    /** How often stock tiles re-poll (Personalize's "live data refresh"). */
    fun setStockRefreshRate(rate: com.tileshell.core.data.settings.LiveRefreshRate) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setStockRefreshRate(rate) }
    }

    /** How often commodity/currency tiles re-poll. */
    fun setCommodityRefreshRate(rate: com.tileshell.core.data.settings.LiveRefreshRate) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setCommodityRefreshRate(rate) }
    }

    /** How often sports tiles re-poll. */
    fun setSportsRefreshRate(rate: com.tileshell.core.data.settings.LiveRefreshRate) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setSportsRefreshRate(rate) }
    }

    fun setWeatherRefreshRate(rate: com.tileshell.core.data.settings.LiveRefreshRate) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setWeatherRefreshRate(rate) }
    }

    fun setNewsRefreshRate(rate: com.tileshell.core.data.settings.LiveRefreshRate) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setNewsRefreshRate(rate) }
    }

    /** Forces the feed/glance screen to a flat background, independent of Start's wallpaper. */
    fun setFeedNoBackground(noBackground: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setFeedNoBackground(noBackground) }
    }

    /** Auto-clear completed tasks once a day (never touches unchecked tasks). */
    fun setTaskAutoClearDaily(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setTaskAutoClearDaily(enabled) }
    }

    /** Set the tile corner radius 0–12 dp. */
    fun setCornerRadius(radius: Float) {
        queueSettingWrite("cornerRadius") { settingsRepository.setCornerRadius(radius) }
    }

    /** Set the inter-tile gap (0–16 dp). */
    fun setTileGap(gap: Float) {
        queueSettingWrite("tileGap") { settingsRepository.setTileGap(gap) }
    }

    /** Switch the default tile colour source (global accent vs app-icon colour). */
    fun setTileColorSource(source: com.tileshell.core.data.settings.TileColorSource) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setTileColorSource(source) }
    }

    /** Reset the tile-style controls (corners, spacing, columns, fill, colour, font). */
    fun resetTileStyle() {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.resetTileStyle() }
    }

    /** Switch tile fill between flat and gradient. */
    fun setTileFill(fill: com.tileshell.core.data.settings.TileFill) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setTileFill(fill) }
    }

    /** Switch the UI font style. */
    fun setFontStyle(style: com.tileshell.core.data.settings.FontStyle) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setFontStyle(style) }
    }

    /** Set the Start grid column count (4, 5, or 6 small-tile columns). */
    fun setColumns(columns: Int) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setColumns(columns) }
    }

    /**
     * Switch the Start grid's gap-closing behaviour. Turning STICKY on seeds a
     * grid cell only for tiles that have never been anchored (gridSlot == null),
     * placed via [GridPacker.packSticky] around whatever is already anchored —
     * so re-enabling sticky mode after a round-trip through dense mode doesn't
     * discard an arrangement the user already built, and on first-ever use (every
     * tile unanchored) this reduces to the current dense-packed layout, so the
     * switch is visually seamless.
     */
    fun setTilePackMode(mode: TilePackMode) {
        launchWrite {
            if (mode.isAnchored) seedStickySlots(settings.value.columns)
            settingsRepository.setTilePackMode(mode)
        }
    }

    /**
     * Switch the Start grid's cell renderer (WP tiles ↔ Android-style icons).
     * Rewrites nothing in the layout itself — a tile's stored size is simply
     * ignored while the smaller (icon) renderer is active, so switching back
     * restores the tile layout exactly. The one side effect: entering ICONS
     * for the first time seeds [LauncherSettings.cornerRadius] to a subtle
     * 4dp chamfer *if the user has never touched that slider* (still at its
     * 0f default) — icons render with a proportionally rounded mask
     * regardless of this setting, and a dead-flat 0-radius tile grid sitting
     * next to rounded icons read as visibly unfinished when this was tried.
     * A user who already customized the radius keeps their own value.
     */
    fun setHomeStyle(style: HomeStyle) {
        launchWrite {
            if (style == HomeStyle.ICONS && settings.value.cornerRadius == LauncherSettings().cornerRadius) {
                settingsRepository.setCornerRadius(ICONS_MODE_DEFAULT_CORNER_RADIUS)
            }
            settingsRepository.setHomeStyle(style)
        }
    }

    /**
     * The first-run wizard's pick: sets [style] via [setHomeStyle] and marks
     * the one-shot wizard flag so it never shows again. Picking ICONS also
     * shrinks the just-seeded default apps down to SMALL (see
     * [shrinkDefaultAppsToIcons]) — user-reported: picking "icons" still
     * showed a Start screen dominated by big live tiles, confusingly unlike
     * what "icons" implied, since [setHomeStyle] deliberately never resizes
     * anything (it's a pure renderer flag) and [DefaultLayout]'s fixed
     * WP-appropriate seed sizes are written well before this choice is ever
     * made.
     */
    internal fun finishStartSetup(style: HomeStyle, theme: SetupTheme, multicolor: Boolean, custom: Boolean, picked: Set<String>) {
        val reset = _setupReset.value
        val defaults = _setupDefaultPackages.value
        val pinned = _setupPinnedPackages.value
        val installed = apps.value
        HomeStyleWizardPrefs.markShown(getApplication())
        // A new install has nothing to be told is new.
        WhatsNewPrefs.markSeen(getApplication(), WHATS_NEW_VERSION_CODE)
        _homeStyleWizardOpen.value = false
        _setupReset.value = false
        _setupPinnedPackages.value = emptyList()
        launchWrite {
            val rewrite = reset || custom
            if (rewrite) {
                val removed = if (custom) defaults - picked else emptySet()
                val byPackage = installed.associateBy { it.packageName }
                val extras = setupExtraPackages(custom, picked, pinned, defaults).mapNotNull { byPackage[it] }
                repository.resetLayout(removed, extras)
                migrateSettingsTile()
                // The default layout is laid out for the default column count.
                settingsRepository.setColumns(LauncherSettings.DEFAULT_COLUMNS)
            }
            settingsRepository.setFollowSystemTheme(theme == SetupTheme.AUTO)
            if (theme != SetupTheme.AUTO) settingsRepository.setDark(theme == SetupTheme.DARK)
            settingsRepository.setTileColorSource(
                if (multicolor) com.tileshell.core.data.settings.TileColorSource.MULTICOLOR else com.tileshell.core.data.settings.TileColorSource.GLOBAL_ACCENT,
            )
            if (style == HomeStyle.ICONS && settings.value.cornerRadius == LauncherSettings().cornerRadius) {
                settingsRepository.setCornerRadius(ICONS_MODE_DEFAULT_CORNER_RADIUS)
            }
            settingsRepository.setHomeStyle(style)
            if (style == HomeStyle.ICONS) {
                shrinkDefaultAppsToIconsNow()
            } else if (rewrite) {
                val current = settingsRepository.settings.first()
                if (current.tilePackMode.isAnchored) seedStickySlots(current.columns)
            }
        }
    }

    /** The real apps pinned on Start (top-level tiles, then folders' apps), in Start's order. */
    private fun pinnedAppPackages(tiles: List<TileModel>): List<String> = tiles.flatMap { tile ->
        when (tile) {
            is TileModel.App -> listOf(tile.packageName)
            is TileModel.Folder -> tile.children.map { it.packageName }
        }
    }.filter { it.isNotBlank() }.distinct()

    /** Starts the main Start with [extra] set (a hub task's way of asking it to carry on with something). */
    private fun handOffToMainStart(extra: String, keepPinned: Boolean = false) {
        val app = getApplication<Application>()
        val launch = app.packageManager.getLaunchIntentForPackage(app.packageName)
        if (launch == null || runCatching {
                app.startActivity(launch.putExtra(extra, true).putExtra(EXTRA_KEEP_PINNED, keepPinned).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
            }.isFailure
        ) {
            android.widget.Toast.makeText(app, "couldn't open tileshell's start screen", android.widget.Toast.LENGTH_LONG).show()
        }
    }

    private val _snapshotCaptureRequested = MutableStateFlow(false)

    /** Set (by the main Start's intent) when a snapshot with a picture of Start should be taken and saved. */
    val snapshotCaptureRequested: StateFlow<Boolean> = _snapshotCaptureRequested.asStateFlow()

    fun requestSnapshotCapture() { _snapshotCaptureRequested.value = true }

    fun consumeSnapshotCapture() { _snapshotCaptureRequested.value = false }

    /** "save a snapshot now" from a hub task: the main Start takes the picture and saves it. */
    fun handOffSnapshotToMainStart() = handOffToMainStart(EXTRA_SAVE_SNAPSHOT)

    /** "reset start layout": runs the setup wizard again from its first step. */
    fun openResetSetup(keepPinned: Boolean = false) {
        _backupOpen.value = false
        _personalizeOpen.value = false
        if (inHubTask) {
            // Personalize runs in its own hub task, which finishes as it closes and would take the wizard with it:
            // the main Start runs the setup instead.
            handOffToMainStart(EXTRA_OPEN_RESET_SETUP, keepPinned)
            return
        }
        _setupReset.value = true
        launchWrite {
            _setupPinnedPackages.value = if (keepPinned) pinnedAppPackages(repository.tiles.first()) else emptyList()
            _setupDefaultPackages.value = repository.defaultAppPackages()
            _homeStyleWizardOpen.value = true
        }
    }

    /**
     * Shrinks every current top-level app tile with a real, resolvable
     * package down to SMALL, and anchors every top-level tile at an explicit
     * `gridSlot` laying out a **two-lane grid**: clock/calendar/weather
     * occupy a reserved lane along the right edge, and every other tile
     * (icons + folders) dense-packs into the remaining lane on the left —
     * "icons on the left" per explicit user request. Only ever called once,
     * from the one-shot wizard's ICONS pick on a genuinely fresh
     * (never-customized) layout — never from a later Personalize toggle —
     * so it can't clobber anything the user has since arranged.
     *
     * Deliberately leaves blank-package `liveOnly` tiles' *size* untouched
     * (weather never resolves a role, so it stays its declared MEDIUM 2×2 —
     * "these should keep reading as live tiles") and folders (a folder stays
     * a folder-sized tile with its own mini-grid preview, not shrunk to a
     * compact icon); both still get packed into the left icon lane like any
     * other non-reserved tile.
     *
     * The right lane is exactly 2 columns wide, packed via the same dense
     * [GridPacker.pack] the left lane uses (with `columns = 2`) so
     * clock/calendar (each SMALL once their role resolves, as it does on
     * most devices) land side by side on row 0, and weather's 2×2 footprint
     * — the same width as the lane — settles directly below them on row 1:
     * "calendar and clock side by side on top right, and below weather tile
     * (right)". The left lane is the remaining `columns - 2` columns, offset
     * by 0; the right lane's placements are offset by `columns - 2` to sit
     * against the right edge.
     */
    private suspend fun shrinkDefaultAppsToIconsNow() {
        run {
            val current = repository.tiles.first()
            val futureSize = HashMap<String, TileSize>()
            current.forEach { tile ->
                val shrunk = tile is TileModel.App && tile.packageName.isNotBlank() && tile.size != TileSize.SMALL
                val size = if (shrunk) TileSize.SMALL else tile.size
                futureSize[tile.id] = size
                if (shrunk) repository.setTileSize(tile.id, TileSize.SMALL)
            }

            val byIconKey = current.filterIsInstance<TileModel.App>().associateBy { it.iconKey }
            val rightLaneIds = listOf("calendar", "clock", "weather").mapNotNull { byIconKey[it]?.id }
            val leftLaneIds = current.map { it.id }.filterNot { it in rightLaneIds }

            val columns = settingsRepository.settings.first().columns
            if (rightLaneIds.isNotEmpty() && columns >= 3) {
                val laneWidth = 2
                val laneOffset = columns - laneWidth
                val rightPlacements = GridPacker.pack(
                    rightLaneIds.map { TileSpec(it, futureSize.getValue(it)) },
                    laneWidth,
                )
                rightPlacements.forEach { p ->
                    repository.setTileGridSlot(p.id, GridPacker.encodeSlot(p.col + laneOffset, p.row))
                }
                val leftPlacements = GridPacker.pack(
                    leftLaneIds.map { TileSpec(it, futureSize.getValue(it)) },
                    laneOffset,
                )
                leftPlacements.forEach { p ->
                    repository.setTileGridSlot(p.id, GridPacker.encodeSlot(p.col, p.row))
                }
            } else {
                // Too narrow for a separate lane (shouldn't happen at the
                // supported 4/5/6 column counts) — fall back to one plain
                // dense-packed lane spanning the full grid width.
                current.forEach { if (it.gridSlot != null) repository.setTileGridSlot(it.id, null) }
                val placements = GridPacker.pack(current.map { TileSpec(it.id, futureSize.getValue(it.id)) }, columns)
                placements.forEach { p -> repository.setTileGridSlot(p.id, GridPacker.encodeSlot(p.col, p.row)) }
            }
        }
    }

    /** Dismissing the first-run wizard without an explicit pick — leaves
     *  [LauncherSettings.homeStyle] exactly as it already is (TILES on a
     *  fresh install), but still marks the flag so it isn't shown again. */
    fun skipHomeStyleWizard() {
        HomeStyleWizardPrefs.markShown(getApplication())
        WhatsNewPrefs.markSeen(getApplication(), WHATS_NEW_VERSION_CODE)
        _homeStyleWizardOpen.value = false
        _setupReset.value = false
    }

    /** Set the icon mask ICONS home style applies (unused in TILES). */
    fun setIconShape(shape: IconShape) {
        launchWrite { settingsRepository.setIconShape(shape) }
    }

    /** Use each app's themed/monochrome icon in the app list and on live-tile corner badges. */
    fun setIconStyle(style: com.tileshell.core.data.settings.IconStyle) {
        launchWrite { settingsRepository.setIconStyle(style) }
    }

    fun setGlassIcons(enabled: Boolean) {
        launchWrite { settingsRepository.setGlassIcons(enabled) }
    }

    fun setThemedIcons(enabled: Boolean) {
        launchWrite { settingsRepository.setThemedIcons(enabled) }
    }

    /** See [LauncherSettings.monochromeIconTint]'s doc comment. */
    fun setMonochromeIconTint(tint: MonochromeIconTint) {
        launchWrite { settingsRepository.setMonochromeIconTint(tint) }
    }

    /** See [LauncherSettings.appListPivot]. */
    fun setAppListPivot(enabled: Boolean) {
        launchWrite { settingsRepository.setAppListPivot(enabled) }
    }

    /** See [LauncherSettings.appListStyle]'s doc comment. */
    fun setAppListStyle(style: AppListStyle) {
        launchWrite { settingsRepository.setAppListStyle(style) }
    }

    /**
     * Anchor every currently-unslotted tile at its present (dense-packed)
     * cell — called both when the user explicitly switches sticky mode on
     * and once at startup if it's *already* the active mode (the fresh-install
     * default). Without this, a tile that's never been dragged has no gridSlot
     * at all, and an all-unanchored layout has nothing to hold anyone's
     * position in place — every tile "floats," so `packSticky` re-derives
     * everyone's cell fresh via the same append-only fallback dense packing
     * uses, and the grid reads as plain auto-arrange (reported as "first time
     * it behaves like auto-arrange") until something finally gets anchored —
     * which an explicit off-then-on toggle happened to trigger as a side
     * effect, masking the gap in the fresh-install case.
     */
    /**
     * Seeds every currently-unslotted tile's `gridSlot` from its present
     * pack position — but scoped to its own block (a real section, or the
     * unsectioned group), the same grouping the Start screen itself renders
     * per block. Packing the *whole* flat tile list as one grid (the
     * original, pre-sections implementation) computed each tile's *global*
     * row — fine before sections existed, since the whole list really was
     * one grid, but once sections split rendering into several independent
     * local grids, a tile's global row (e.g. 19, being the 19th tile
     * overall) got written back as its `gridSlot` and then reinterpreted as
     * an anchor *within its own much smaller section* — reserving a large
     * empty gap above it to honor a row number that never meant anything in
     * that local context (user-reported: "it created a big space"; this is
     * also why a plain `adb`-level fix to the persisted data alone kept
     * reverting on every relaunch — this function re-seeds from scratch any
     * time it finds an unslotted tile in sticky/anchored mode).
     */
    private suspend fun seedStickySlots(columns: Int) {
        val current = repository.tiles.first()
        val unslotted = current.filter { it.gridSlot == null }.mapTo(HashSet()) { it.id }
        if (unslotted.isEmpty()) return
        val byId = current.associateBy { it.id }
        val validSectionIds = repository.sections.first().mapTo(HashSet()) { it.id }
        val groups = current.groupBy { it.sectionId?.takeIf { id -> id in validSectionIds } }
        groups.values.forEach { group ->
            val specs = group.map { TileSpec(it.id, it.size) }
            val slotOf: (String) -> Int? = { id -> byId[id]?.gridSlot }
            val placements = GridPacker.packSticky(specs, slotOf, columns)
            placements.filter { it.id in unslotted }.forEach { p ->
                repository.setTileGridSlot(p.id, GridPacker.encodeSlot(p.col, p.row))
            }
        }
    }

    /**
     * One-time migration for installs that predate the "personalize" Start
     * tile (the corner gear's replacement). Fresh installs already get it
     * from [LayoutRepository.seedIfEmpty] / [DefaultLayout] directly; this
     * only needs to backfill existing layouts — plus two follow-up icon
     * corrections, since Room never retroactively re-applies a changed
     * `iconFor` mapping to an already-persisted tile:
     *
     * - personalize keeps the shared gear glyph (an earlier version of this
     *   migration gave it its own "palette" glyph instead, since reversed).
     * - the real Android Settings app's own existing Start pin (if the user
     *   has one — a real, ordinary app tile, not part of [DefaultLayout]'s
     *   own seed list) gets its `iconKey` cleared so it falls back to its
     *   *real* device icon instead of the shared gear, reading as visually
     *   distinct from the personalize tile right next to it.
     */
    private suspend fun migrateSettingsTile() {
        val current = repository.tiles.first()
        val personalizeTile = current.filterIsInstance<TileModel.App>()
            .firstOrNull { it.packageName.isBlank() && it.label == "personalize" }
        if (personalizeTile == null) {
            repository.addDefaultTile("personalize")
        } else if (personalizeTile.iconKey != "settings") {
            repository.updateTileIconKey(personalizeTile.id, "settings")
        }

        val context = getApplication<Application>()
        val settingsPkg = repository.resolvedPackageFor("settings")
        if (settingsPkg != null) {
            current.filterIsInstance<TileModel.App>()
                .filter { it.packageName == settingsPkg && it.iconKey == "settings" }
                .forEach { repository.updateTileIconKey(it.id, null) }
        }

        // An earlier version of this migration hid the real Settings app from
        // the App List (to avoid a duplicate pin once Quick Panel got its own
        // "android settings" tile) — reversed per later explicit request, so
        // it stays discoverable/pinnable there. See SettingsAppMigration's own
        // doc comment for why this needs its own one-shot guard.
        if (!SettingsAppMigration.hasUnhideRun(context)) {
            settingsPkg?.let { pkg -> HiddenApps.unhide(context, pkg) }
            SettingsAppMigration.markUnhideRun(context)
        }
    }

    /**
     * One-time backfill for installs that predate the music tile becoming
     * `liveOnly` (user-reported: no music tile at all on a device where no
     * installed app resolves `CATEGORY_APP_MUSIC` — the exact gap this fixes;
     * see DECISIONS.md). Fresh installs already get it from
     * [LayoutRepository.seedIfEmpty] / [DefaultLayout] directly, same as
     * [migrateSettingsTile] for the personalize tile; idempotent, so it's
     * cheap to re-check on every launch rather than needing its own
     * persisted one-shot flag.
     */
    private suspend fun migrateMusicTile() {
        val current = repository.tiles.first()
        val musicTiles = current.filterIsInstance<TileModel.App>().filter { it.iconKey == "music" }
        if (musicTiles.isEmpty()) {
            repository.addDefaultTile("music")
        }
        // The hub is "music + videos" now: an existing hub tile still carrying
        // the old name takes the new one (a tile bound to a real app keeps its
        // own name, and a renamed one is left alone).
        musicTiles.filter { it.packageName.isBlank() && it.label == "music" }
            .forEach { repository.updateTileLabel(it.id, "music + videos") }
    }

    /**
     * Anchor a tile at a grid cell after a drag-drop (FR-3.2 WP variant). In
     * STICKY mode, dropping onto a cell that's already occupied pushes the
     * occupant(s) straight down to make room — the same push-down +
     * empty-row-collapse [stickySlotsForPlacement] already does for a resize
     * — rather than rejecting the drop or leaving two tiles overlapping. In
     * FREE mode, an occupied target never displaces the tile(s) already
     * there — [GridPacker.freePlacement] redirects the dropped tile to the
     * nearest free cell instead, so existing tiles only ever move when the
     * user moves them directly.
     */
    fun setTileGridSlot(id: String, slot: Int?) {
        if (slot == null) return
        val model = tiles.value.firstOrNull { it.id == id } ?: return
        val targetCol = GridPacker.decodeSlotCol(slot)
        val targetRow = GridPacker.decodeSlotRow(slot)
        val finalSlots = if (settings.value.tilePackMode == TilePackMode.FREE) {
            val columns = settings.value.columns
            val anchored = tilesInBlock(model.sectionId, excludeId = id).mapNotNull { t ->
                val s = t.gridSlot ?: return@mapNotNull null
                TilePlacement(t.id, t.size, GridPacker.decodeSlotCol(s), GridPacker.decodeSlotRow(s))
            }
            GridPacker.freePlacement(anchored, id, model.size, targetCol, targetRow, columns)
        } else {
            stickySlotsForPlacement(
                movedId = id, size = model.size, targetCol = targetCol, targetRow = targetRow,
                sectionId = model.sectionId,
            )
        }
        launchWrite {
            finalSlots.forEach { (tid, s) -> repository.setTileGridSlot(tid, s) }
        }
    }

    /**
     * Atomic counterpart to [setTileSection] + [setTileGridSlot] for a
     * cross-page tile drag: calling those two separately raced, every time —
     * [setTileGridSlot] computes its placement *synchronously*, off the
     * cached [tiles] StateFlow, before [setTileSection]'s own write has any
     * chance to land, so it always scoped collision-resolution to the tile's
     * *old* section (via [tilesInBlock]'s `model.sectionId`), not the one it
     * was actually moving to — landing it wherever the old section's own
     * tile layout happened to put that cell, typically nowhere near the new
     * section's own content (user-reported: "tile ... still placed at
     * bottom"). This computes placement against [targetSectionId] directly
     * (the moved tile's *own* current section is never read at all), then
     * writes the section change and the resulting slots in one coroutine on
     * the serialized write dispatcher, so there's no external call in
     * between for anything to race against.
     */
    fun moveTileToSectionAtSlot(tileId: String, targetSectionId: String?, targetSlot: Int) {
        val model = tiles.value.firstOrNull { it.id == tileId } ?: return
        val targetCol = GridPacker.decodeSlotCol(targetSlot)
        val targetRow = GridPacker.decodeSlotRow(targetSlot)
        val finalSlots = if (settings.value.tilePackMode == TilePackMode.FREE) {
            val columns = settings.value.columns
            val anchored = tilesInBlock(targetSectionId, excludeId = tileId).mapNotNull { t ->
                val s = t.gridSlot ?: return@mapNotNull null
                TilePlacement(t.id, t.size, GridPacker.decodeSlotCol(s), GridPacker.decodeSlotRow(s))
            }
            GridPacker.freePlacement(anchored, tileId, model.size, targetCol, targetRow, columns)
        } else {
            stickySlotsForPlacement(
                movedId = tileId, size = model.size, targetCol = targetCol, targetRow = targetRow,
                sectionId = targetSectionId,
            )
        }
        launchWrite {
            repository.setTileSection(tileId, targetSectionId)
            finalSlots.forEach { (tid, s) -> repository.setTileGridSlot(tid, s) }
        }
    }

    /** Subscribe a custom RSS/Atom feed and refresh so its articles appear soon. */
    fun addFeedSource(url: String, name: String) {
        viewModelScope.launch(Dispatchers.IO) {
            feedStore.addSource(url, name)
            FeedRefreshWorker.refreshNow(getApplication())
        }
    }

    /** Remove a subscribed feed. */
    fun removeFeedSource(url: String) {
        viewModelScope.launch(Dispatchers.IO) { feedStore.removeSource(url) }
    }

    /** Enable/disable a subscribed feed; refreshes so the discover list rebuilds. */
    fun setFeedSourceEnabled(url: String, enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            feedStore.setEnabled(url, enabled)
            FeedRefreshWorker.refreshNow(getApplication())
        }
    }

    /** Enable/disable a whole news category; refreshes so the discover list rebuilds. */
    fun setFeedCategoryEnabled(category: String, enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            feedStore.setCategoryEnabled(category, enabled)
            FeedRefreshWorker.refreshNow(getApplication())
        }
    }

    /**
     * Manual multi-select toggle of a news-region preset (feed settings): additively
     * merges/removes [region]'s feeds — several regions can be active at once, the
     * explicit-choice counterpart to the locale-based auto-seed in `StartViewModel.init`.
     */
    fun setFeedRegionEnabled(region: String, enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            feedStore.toggleRegion(region, enabled)
            FeedRefreshWorker.refreshNow(getApplication())
        }
    }

    /**
     * Re-add a deleted default live tile (clock/weather/calendar/people/…) to the
     * grid. [sectionId] is the currently active section tab (user-requested:
     * a newly pinned live tile should land in whichever section is showing,
     * not always unsectioned/main).
     */
    fun addLiveTile(appId: String, sectionId: String? = null) {
        launchWrite {
            // photos/mail/messages need a real app for their role (their live
            // face reads that app's notifications or opens it on tap), so this
            // fails when none is installed. Say so rather than doing nothing.
            if (!repository.addDefaultTile(appId, sectionId)) {
                _pinMessage.tryEmit("no $appId app found on this phone")
            }
        }
    }

    /** Force a manual news refresh (the feed's refresh action). */
    fun refreshFeeds() {
        FeedRefreshWorker.refreshNow(getApplication())
    }

    /** Rename the open folder (FR-4). Blank/whitespace names are ignored. */
    fun renameFolder(id: String, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        launchWrite { repository.renameFolder(id, trimmed) }
    }

    /**
     * Remove one app from a folder (FR-4). The folder dissolves to a plain tile
     * when a single app remains (the overlay then self-closes as the folder model
     * disappears) and vanishes when empty.
     */
    fun removeFolderChild(folderId: String, child: FolderChild) {
        launchWrite { repository.removeFolderChild(folderId, child) }
    }

    /**
     * Drag-pulled a folder child out onto the top-level grid (dense/free
     * arrangement): inserts it as a new top-level tile right where
     * [beforeId] currently sits (or appended at the end when [beforeId] is
     * null/no longer present — an empty-area drop), instead of always
     * appending to the bottom like the tap-× shortcut ([removeFolderChild]).
     * [beforeId]'s position is read fresh from [tiles] rather than trusting
     * the caller's own copy of the order, so it can't have drifted stale.
     */
    fun pullFolderChildToPosition(folderId: String, child: FolderChild, beforeId: String?) {
        val newTileId = "pin-${child.packageName}-${System.currentTimeMillis()}"
        val reorderedIds = insertBeforeTarget(tiles.value.map { it.id }, newTileId, beforeId)
        launchWrite {
            repository.placeFolderChildAtTopLevel(folderId, child, newTileId, reorderedIds = reorderedIds)
        }
    }

    /**
     * Drag-pulled a folder child out onto a sticky/free-arrangement grid cell
     * ([slot], see [GridPacker.encodeSlot]) — mirrors [setTileGridSlot]'s
     * push-down for a tile that doesn't exist yet: [stickySlotsForPlacement]
     * is computed as if a fresh tile were already anchored there, and every
     * tile it displaces is written alongside the new tile's own resolved
     * slot, all in one go.
     */
    fun pullFolderChildToSlot(folderId: String, child: FolderChild, slot: Int) {
        val newTileId = "pin-${child.packageName}-${System.currentTimeMillis()}"
        val targetCol = GridPacker.decodeSlotCol(slot)
        val targetRow = GridPacker.decodeSlotRow(slot)
        // Scoped to the folder's own section/block — the drag happened
        // within that block's own expanded-inline rendering (see
        // tilesInBlock's doc comment), so collisions must only ever be
        // checked against tiles the child could actually be visually
        // colliding with there, never the whole flat tile list.
        val blockSectionId = tiles.value.firstOrNull { it.id == folderId }?.sectionId
        // FREE mode redirects to the nearest free cell instead of pushing an
        // occupant out of the way, same as an ordinary top-level drag-drop
        // (see setTileGridSlot).
        val finalSlots = if (settings.value.tilePackMode == TilePackMode.FREE) {
            val columns = settings.value.columns
            val anchored = tilesInBlock(blockSectionId, excludeId = null).mapNotNull { t ->
                val s = t.gridSlot ?: return@mapNotNull null
                TilePlacement(t.id, t.size, GridPacker.decodeSlotCol(s), GridPacker.decodeSlotRow(s))
            }
            GridPacker.freePlacement(anchored, newTileId, child.size, targetCol, targetRow, columns)
        } else {
            stickySlotsForPlacement(
                movedId = newTileId, size = child.size, targetCol = targetCol, targetRow = targetRow,
                sectionId = blockSectionId,
            )
        }
        launchWrite {
            repository.placeFolderChildAtTopLevel(folderId, child, newTileId, gridSlot = finalSlots[newTileId])
            finalSlots.filterKeys { it != newTileId }.forEach { (id, s) -> repository.setTileGridSlot(id, s) }
        }
    }

    /**
     * Drag-pulled a folder child out onto another top-level tile's merge
     * zone — the drag-out counterpart of [merge]: [child] (still inside
     * [folderId] until this commits) is folded into [targetId] exactly like
     * an ordinary top-level drag-merge would.
     */
    fun pullFolderChildIntoMerge(folderId: String, child: FolderChild, targetId: String) {
        val survivingOrder = tiles.value.map { it.id }
        launchWrite {
            repository.mergeFolderChildIntoTile(folderId, child, targetId, survivingOrder)
        }
    }

    /**
     * Resize a folder child. Cycles the full small→medium→wide→large steps (same
     * as a top-level tile — see [AppCategories.allowsLargeTile]). A LARGE child is
     * a widget-stack member, so resizing it collapses the stack back to a normal
     * folder (handled in the repository).
     */
    fun resizeFolderChild(folderId: String, child: FolderChild) {
        val largeAllowed = AppCategories.allowsLargeTile(
            iconKey = child.iconKey,
            app = apps.value.firstOrNull { it.packageName == child.packageName },
            columns = settings.value.columns,
        )
        val requireTallCycle = AppCategories.requiresTallTile(child.iconKey)
        launchWrite {
            repository.resizeFolderChild(folderId, child, largeAllowed, requireTallCycle)
        }
    }

    /**
     * Set a folder child's size directly to [size] — the write path for
     * gesture-based drag resize, mirroring [resizeTo] for top-level tiles.
     * Can land on any of the eleven [TileSize] presets, unlike
     * [resizeFolderChild]'s fixed tap cycle.
     */
    fun resizeFolderChildTo(folderId: String, child: FolderChild, size: TileSize) {
        launchWrite {
            repository.resizeFolderChildTo(folderId, child, size)
        }
    }

    /**
     * Turn a folder into a widget stack in one shot: every child resized to
     * [size] (any [TileSize.stackable] size, not just WIDE/LARGE), the folder
     * tile matching, and `TileModel.Folder.showAsStack` turned on. In sticky
     * mode this grows the folder tile's own footprint exactly like [resize]
     * does, so it needs the same anchored-slot handling (column shift +
     * push-down + empty-row collapse) — otherwise the folder's stale anchored
     * cell (sized for its old, smaller footprint) no longer fits the new size
     * and [GridPacker.packSticky] silently re-flows it to the bottom of the
     * grid, same "teleports away" bug [stickyResizeSlots] was written to
     * prevent.
     */
    fun convertFolderToStack(folderId: String, size: TileSize) {
        val model = tiles.value.firstOrNull { it.id == folderId }
        val finalSlots = if (model != null) stickyResizeSlots(model, size) else emptyMap()
        launchWrite {
            finalSlots.forEach { (movedId, slot) -> repository.setTileGridSlot(movedId, slot) }
            repository.convertFolderToStack(folderId, size)
        }
    }

    /**
     * The single "show as stack" / "show as folder" toggle offered alongside
     * an expanded folder's children (supersedes the old fixed "make stack ·
     * wide"/"make stack · large" shortcuts, now that any [TileSize.stackable]
     * size can be a stack — see docs/DECISIONS.md).
     *  - Currently a stack → [repository.collapseStack] just turns the toggle
     *    off; children and the tile's own footprint are untouched (see its
     *    doc comment), so no sticky-mode slot handling is needed here, unlike
     *    [convertFolderToStack].
     *  - Currently a plain folder → uniforms every child to a stackable
     *    target size (the tile's own current size if that's itself
     *    stackable, so the footprint doesn't have to change; otherwise
     *    MEDIUM) via [convertFolderToStack].
     */
    fun toggleFolderStack(folderId: String) {
        val model = tiles.value.firstOrNull { it.id == folderId } as? TileModel.Folder ?: return
        if (model.isStack) {
            launchWrite { repository.collapseStack(folderId) }
            collapseFolder()
        } else {
            val target = model.size.takeIf { it.stackable } ?: TileSize.MEDIUM
            convertFolderToStack(folderId, target)
        }
    }

    /**
     * "unfold folder": dissolve a folder, turning every one of its children
     * into their own top-level pinned tile at once — the bulk counterpart to
     * dragging each child out one at a time. Nothing is lost; every child
     * stays on Start, just no longer grouped.
     */
    fun unfoldFolder(folderId: String) {
        val folder = tiles.value.firstOrNull { it.id == folderId } as? TileModel.Folder ?: return
        launchWrite { repository.unfoldFolder(folderId, folder.children) }
    }

    /**
     * "remove folder & tiles": remove the folder and every one of its
     * children from Start in one action. Apps stay installed — like every
     * other removal in this app, this only unpins.
     */
    fun removeFolderAndTiles(folderId: String) {
        launchWrite { repository.removeFolderAndChildren(folderId) }
    }

    /** Set or clear a folder child's own accent override (null = follow global, FR-7). */
    fun setFolderChildAccent(child: FolderChild, colorId: String?) {
        launchWrite { repository.setFolderChildAccent(child.rowId, colorId) }
    }

    /** Persist a new display order for folder children after an in-folder drag. */
    fun reorderFolderChildren(orderedChildren: List<FolderChild>) {
        launchWrite {
            repository.reorderFolderChildren(orderedChildren.map { it.rowId })
        }
    }

    /**
     * Home arrived while TileShell was behind an app: keep the Start page, app list and
     * hubs as they were, closing only what shouldn't wait for the user (the long-press
     * cluster, quick search, the quick panel).
     */
    fun returnFromApp() {
        closeTileMenu()
        closeSearch()
        closeQuickPanel()
    }

    /**
     * Home pressed on Start: collapses any expanded folder (FR-4), leaves edit
     * mode (FR-3.1) and asks the screen to collapse the pager and scroll to
     * the top.
     */
    fun goHome() {
        closeTileMenu()
        com.tileshell.feature.livetiles.PeopleHubNavigation.dismissQuickActions()
        closePersonalize()
        closeAbout()
        closePersonalizeGuide()
        closeFolders()
        closeHiddenApps()
        closeAddWidgets()
        closeTasks()
        closeNotes()
        closeStickyNoteEditor()
        closeCountdownEditor()
        closeSportsEditor()
        closeStockEditor()
        closeCommodityEditor()
        closeCalendarSystemEditor()
        closeBackup()
        closeWeatherHub()
        closeMusicHub()
        closeCalendarHub()
        closePeopleHub()
        closeProductivityHub()
        closeBatteryHub()
        closeMoneyHub()
        closeMarketsHub()
        closeSportsHub()
        closeClockHub()
        closeNewsHub()
        closeShoppingHub()
        closeHealthHub()
        closePanchang()
        closePermissions()
        closeNewsRegion()
        closeEdgeStrip()
        closeQuickPanel()
        collapseFolder()
        closeSearch()
        exitEdit()
        // Home/back out of the first-run wizard without picking counts as a
        // skip (marks it shown) — same "never nags twice" rule every other
        // one-shot flag in this app follows.
        if (_homeStyleWizardOpen.value) skipHomeStyleWizard()
        if (_whatsNewOpen.value) dismissWhatsNew()
        _homeRequests.tryEmit(Unit)
    }

    /**
     * Persist a new tile order after an edit-mode drag-to-reorder (FR-3.2). The
     * write is debounced ([debouncedReorders]) so rapid commits coalesce.
     */
    fun reorder(orderedIds: List<String>) {
        reorderRequests.tryEmit(orderedIds)
    }

    /**
     * Cycle the tile's size (FR-3.4 resize): medium → small → wide → medium. Any
     * app tile, on any grid density, also gets the 3×3 large step
     * ([AppCategories.allowsLargeTile]).
     */
    fun resize(id: String) {
        val model = tiles.value.firstOrNull { it.id == id }
        // A widget stack stays a fixed 3×3 — don't run the folder tile through the
        // resize cycle (that would shrink the stack's footprint). Members are
        // resized individually inside the folder overlay instead.
        if (model is TileModel.Folder && model.isStack) return
        // A plain (non-stack) folder gets the same small→medium→wide→large cycle
        // as an app tile — a bigger mini-grid is useful for a folder holding many
        // apps. This is independent of the widget-stack mechanism: `isStack` only
        // turns true when every *child* is uniformly WIDE/LARGE, so a large
        // folder whose children aren't all large stays a normal (bigger) folder.
        val largeAllowed = when (model) {
            is TileModel.App -> AppCategories.allowsLargeTile(
                iconKey = model.iconKey,
                app = apps.value.firstOrNull { it.packageName == model.packageName },
                columns = settings.value.columns,
            )
            is TileModel.Folder -> true
            null -> false
        }
        val requireTallCycle = (model as? TileModel.App)?.let { AppCategories.requiresTallTile(it.iconKey) } ?: false
        // Sticky mode (FR-3.4 WP variant): an anchored tile stays put, so growing
        // its footprint can collide with a neighbor that dense mode would've just
        // reflowed around. First cut blocked the resize outright on any overlap
        // (failed almost everywhere in a normally tightly-packed layout), then
        // un-anchored the colliding tile entirely (flung it away to the bottom
        // instead of staying nearby). Both reported as wrong — a directly
        // adjacent tile should stay adjacent. Now: any tile(s) the new footprint
        // would overlap are pushed straight down (same column, just below the
        // resized tile's new bottom edge) rather than un-anchored, cascading to
        // whatever they in turn now overlap — the resized tile always succeeds,
        // and neighbors move the minimum needed to stay out of the way while
        // staying right where they were otherwise.
        val nextSize = model?.size?.next(largeAllowed, requireTallCycle)
        val finalSlots = if (model != null && nextSize != null) {
            stickyResizeSlots(model, nextSize)
        } else {
            emptyMap()
        }
        launchWrite {
            finalSlots.forEach { (movedId, slot) -> repository.setTileGridSlot(movedId, slot) }
            repository.cycleTileSize(id, largeAllowed, requireTallCycle)
        }
    }

    /**
     * Set a tile's size directly to [size] — the write path for gesture-based
     * drag resize, which can land on any of the eleven [TileSize] presets
     * rather than stepping through [resize]'s fixed tap cycle. Shares [resize]'s two
     * guards (a widget stack never resizes; sticky/free mode pushes a colliding
     * neighbor down via [stickyResizeSlots] exactly as a tap-resize would) but
     * writes [size] as given instead of computing `size.next(largeAllowed)`.
     */
    fun resizeTo(id: String, size: TileSize) {
        val model = tiles.value.firstOrNull { it.id == id } ?: return
        if (model is TileModel.Folder && model.isStack) return
        val finalSlots = stickyResizeSlots(model, size)
        launchWrite {
            finalSlots.forEach { (movedId, slot) -> repository.setTileGridSlot(movedId, slot) }
            repository.setTileSize(id, size)
        }
    }

    /**
     * All grid-cell writes sticky mode needs for [model] to resize to
     * [nextSize]: the resized tile's own cell (its column shifts left just
     * enough to keep the new, wider footprint inside the grid when it no
     * longer fits starting at its original column — e.g. growing to WIDE from
     * anywhere but column 0 always overflows otherwise; its row never moves
     * for its own sake), every tile the resulting footprint displaces (nudged
     * sideways within its own row if there's a free gap there, else pushed
     * straight down, cascading until nothing overlaps), and any fully-empty
     * row that leaves behind, collapsed. Always empty in dense mode or for a
     * never-anchored tile.
     *
     * Before the column shift: any tile not already at column 0 that grew
     * wider than the room to its right (most commonly resizing up to WIDE)
     * hit an "impossible at this column" bail-out with no fallback other than
     * leaving the DB's position/size alone — [GridPacker.packSticky] then
     * couldn't place it at its stored, now-too-narrow cell and silently
     * re-flowed it to the first free cell after the bottom row instead, which
     * read as "resize teleports the tile away." It only showed up when there
     * was a tile to the left holding this one off column 0 — one already at
     * column 0 never needed the shift, so never hit the bug.
     */
    private fun stickyResizeSlots(model: TileModel, nextSize: TileSize): Map<String, Int> {
        // FREE mode still needs push-down on resize (unlike drag-drop, which
        // swaps): a growing tile must not overlap, and there's no second tile
        // to swap anchors with. This is the one place FREE moves a tile the
        // user didn't touch — see TilePackMode.isAnchored's doc comment.
        if (!settings.value.tilePackMode.isAnchored) return emptyMap()
        val ownSlot = model.gridSlot ?: return emptyMap()
        return stickySlotsForPlacement(
            movedId = model.id,
            size = nextSize,
            targetCol = GridPacker.decodeSlotCol(ownSlot),
            targetRow = GridPacker.decodeSlotRow(ownSlot),
            sectionId = model.sectionId,
        )
    }

    /**
     * Every other tile sharing [sectionId] (null = the unsectioned group) —
     * the correct scope for any sticky-mode collision/push-down/collapse
     * computation. A tile referencing a section that no longer exists is
     * treated as unsectioned, matching [blocksFor]'s own fallback.
     *
     * Without this, [stickySlotsForPlacement]/[collapseEmptyRowsAfterRemoval]
     * computed collisions against the *entire* flat tile list — so resizing
     * or dragging one app within a small section could push down (or
     * collapse rows against) a completely unrelated tile elsewhere in the
     * grid, anchoring it at a row that only made sense globally and creating
     * a large gap once rendered inside its own much smaller section block
     * (user-reported: "adjusting app in section creates gap ... remains even
     * after closing section" — the bad `gridSlot` is a real persisted write,
     * not a rendering artifact, so collapsing the section doesn't undo it).
     */
    private fun tilesInBlock(sectionId: String?, excludeId: String?): List<TileModel> {
        val validSectionIds = sections.value.mapTo(HashSet()) { it.id }
        val normalized = sectionId?.takeIf { it in validSectionIds }
        return tiles.value.filter {
            it.id != excludeId && it.sectionId?.takeIf { s -> s in validSectionIds } == normalized
        }
    }

    /**
     * All grid-cell writes sticky mode needs to place [movedId] (already/about
     * to be sized [size]) at ([targetCol], [targetRow]): the tile's own cell
     * (column clamped so its footprint stays inside the grid), every other
     * anchored tile the resulting footprint displaces — nudged sideways
     * within its own row if there's a free gap there, else pushed straight
     * down, cascading until nothing overlaps — and any fully-empty row that
     * leaves behind, collapsed. Shared by [stickyResizeSlots] (grows a tile
     * in place, so [targetCol]/[targetRow] come from the tile's own current
     * cell) and [setTileGridSlot] (moves a tile to wherever a drag-drop
     * released it, including on top of an already-occupied cell — the
     * occupant gets displaced here exactly like a resize's neighbor would).
     * Delegates to [GridPacker.stickyPlacement], the same pure computation
     * StartScreen's drag gesture calls to render a live preview before the
     * drop actually commits.
     */
    private fun stickySlotsForPlacement(
        movedId: String,
        size: TileSize,
        targetCol: Int,
        targetRow: Int,
        // Which block (section, or null = unsectioned) [movedId] belongs to
        // — collisions/push-down are only ever computed against other tiles
        // in this same block (see [tilesInBlock]'s doc comment).
        sectionId: String?,
    ): Map<String, Int> {
        val columns = settings.value.columns
        val anchored = tilesInBlock(sectionId, excludeId = movedId).mapNotNull { t ->
            val slot = t.gridSlot ?: return@mapNotNull null
            TilePlacement(t.id, t.size, GridPacker.decodeSlotCol(slot), GridPacker.decodeSlotRow(slot))
        }
        return GridPacker.stickyPlacement(anchored, movedId, size, targetCol, targetRow, columns)
    }

    /** Set or clear a tile's per-tile accent override (null = follow global, FR-7). */
    fun setTileColor(id: String, colorId: String?) {
        launchWrite { repository.setTileAccent(id, colorId) }
    }

    /** Set a single app tile's "show as icon"/"show as tile" toggle (ICONS home style only). */
    fun setTileDisplayAsIcon(id: String, displayAsIcon: Boolean) {
        launchWrite { repository.setTileDisplayAsIcon(id, displayAsIcon) }
    }

    /**
     * Unpin (remove) a tile from the Start grid (FR-3.5).
     *
     * The personalize tile is exempt — user-reported feedback was that people
     * using the launcher as-is didn't know a settings/personalization area
     * existed at all; losing the one tile that opens it (a single accidental
     * tap on the unpin control, easy to do since it's SMALL and looks like
     * any other tile) made that strictly worse, with no in-UI way back short
     * of the App List's own recovery action. Every other tile action on it —
     * move, resize, recolor, merge into a folder — is untouched.
     */
    fun unpin(id: String) {
        if (tiles.value.firstOrNull { it.id == id }?.isPersonalizeTile() == true) {
            _pinMessage.tryEmit("can't remove — this opens home settings")
            return
        }
        // A full row gap is never allowed: removing a tile can leave its row
        // fully empty, so close it before the removal lands.
        val collapse = collapseEmptyRowsAfterRemoval(id)
        launchWrite {
            collapse.forEach { (movedId, slot) -> repository.setTileGridSlot(movedId, slot) }
            repository.removeTile(id)
        }
    }

    /**
     * The sticky layout with [removedId] gone, any fully-empty row it leaves
     * behind collapsed. Empty in dense mode.
     */
    private fun collapseEmptyRowsAfterRemoval(removedId: String): Map<String, Int> {
        if (settings.value.tilePackMode != TilePackMode.STICKY) return emptyMap()
        // Scoped to the removed tile's own block: a fully-empty row only
        // ever collapses within that same section/unsectioned group (see
        // tilesInBlock's doc comment) — otherwise removing one tile could
        // shift rows of a completely unrelated section.
        val removedSection = tiles.value.firstOrNull { it.id == removedId }?.sectionId
        val projected = tilesInBlock(removedSection, excludeId = removedId).mapNotNull { t ->
            val slot = t.gridSlot ?: return@mapNotNull null
            TilePlacement(t.id, t.size, GridPacker.decodeSlotCol(slot), GridPacker.decodeSlotRow(slot))
        }
        return GridPacker.collapseEmptyRows(projected)
    }

    /**
     * Merge the dragged tile onto the target, forming/growing a folder (FR-3.3).
     * [survivingOrder] is the working order after the dragged tile is removed, so
     * any reorder incurred during the drag is persisted with the merge.
     */
    fun merge(dragId: String, targetId: String, survivingOrder: List<String>) {
        launchWrite {
            repository.mergeTiles(dragId, targetId, survivingOrder)
        }
    }

    // ---- Start-screen sections -------------------------------------------

    /** Create a new, empty section labeled [label], appended after the last one. */
    fun createSection(label: String) {
        val trimmed = label.trim()
        if (trimmed.isEmpty()) return
        launchWrite { repository.createSection(trimmed) }
    }

    /** Rename a section. Blank names are ignored. */
    fun renameSection(id: String, label: String) {
        val trimmed = label.trim()
        if (trimmed.isEmpty()) return
        launchWrite { repository.renameSection(id, trimmed) }
    }

    /** Toggle a section's collapsed/expanded state (its header chevron). */
    fun toggleSectionCollapsed(id: String) {
        val current = sections.value.firstOrNull { it.id == id }?.collapsed ?: return
        launchWrite { repository.setSectionCollapsed(id, !current) }
    }

    /**
     * Remove a section, merging its member tiles into [targetSectionId]
     * (null = unsectioned/"main", the default; any other id = another
     * existing page the user picked).
     */
    fun mergeSection(id: String, targetSectionId: String? = null) {
        launchWrite { repository.mergeSection(id, targetSectionId) }
    }

    /** Remove a page (section) and delete every tile/folder it contains. */
    fun removeSectionAndTiles(sectionId: String) {
        launchWrite { repository.removeSectionAndTiles(sectionId) }
    }

    /** Move a section up (-1) or down (+1) relative to its neighbors. */
    fun moveSection(id: String, direction: Int) {
        launchWrite { repository.moveSection(id, direction) }
    }

    /** Assign (or clear, with null) a tile's section — the "move to section" picker. */
    fun setTileSection(tileId: String, sectionId: String?) {
        launchWrite { repository.setTileSection(tileId, sectionId) }
    }

    // One-shot toast messages emitted after an export/import completes (or fails).
    private val _backupMessage = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val backupMessage: SharedFlow<String> = _backupMessage.asSharedFlow()

    // One-shot toast messages emitted after a "pin to start" action from quick search.
    private val _pinMessage = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val pinMessage: SharedFlow<String> = _pinMessage.asSharedFlow()

    /** Pin a contact to Start from quick search's "pin to start" action. */
    fun pinContact(contactId: Long, lookupKey: String, name: String) {
        launchWrite {
            val result = repository.pinContact(contactId, lookupKey, name, sectionId = activePageSectionId)
            _pinMessage.tryEmit(
                when (result) {
                    PinResult.PINNED -> "pinned $name to start"
                    PinResult.ALREADY_ON_START -> "already on start"
                },
            )
        }
    }

    /** Pin a People Hub page ("what's new" / "recent") to Start as its own
     * tile, from the hub's own "pin this page" action. */
    // The Start page the user last had open (null = main), kept in sync by
    // StartScreen. Pins made from a hub or quick search land there (user-
    // requested), the same as pins from the app list and "add live tiles".
    @Volatile private var activePageSectionId: String? = null

    fun setActivePage(sectionId: String?) {
        activePageSectionId = sectionId
    }

    /** A new blank note, opened straight in the notes editor (hub "new note"). */
    fun newNote() {
        viewModelScope.launch { openNotes(noteRepository.createNote()) }
    }

    /** Pin a note to Start as a sticky note tile (productivity hub). */
    fun pinNote(noteId: Long) {
        launchWrite {
            _pinMessage.tryEmit(pinOutcomeText(repository.pinNote(noteId, activePageSectionId), "note"))
        }
    }

    /** Pin a task list to Start as a Tasks tile (productivity hub). */
    fun pinTaskList(listId: String) {
        launchWrite {
            _pinMessage.tryEmit(pinOutcomeText(repository.pinTaskList(listId, activePageSectionId), "task list"))
        }
    }

    /**
     * Delete a task list and its tasks (productivity hub, user-requested).
     * Tasks tiles showing that list are unpinned too, since a pinned tile would
     * otherwise bring the list straight back, empty, under a default name.
     */
    fun deleteTaskList(listId: String) {
        tiles.value
            .filter { it is TileModel.App && it.iconKey == "tasks" && TaskListTile.listIdFor(it.id, it.activityName) == listId }
            .forEach { unpin(it.id) }
        launchWrite {
            TaskRepository.create(getApplication()).deleteList(listId)
            _pinMessage.tryEmit("list deleted")
        }
    }

    /** Pin the notepad tile (productivity hub's notes page). Only one exists,
     * since every notepad tile shows the same notes. */
    fun pinNotepad() {
        launchWrite {
            val result = if (tiles.value.hasNotesTile()) {
                PinResult.ALREADY_ON_START
            } else if (repository.addDefaultTile("notepad", activePageSectionId)) {
                PinResult.PINNED
            } else {
                PinResult.ALREADY_ON_START
            }
            _pinMessage.tryEmit(pinOutcomeText(result, "notes"))
        }
    }

    /** Pin the productivity hub's own tile. */
    fun pinProductivityHub() {
        launchWrite {
            val exists = tiles.value.any { it is TileModel.App && it.iconKey == "productivity" }
            val result = if (!exists && repository.addDefaultTile("productivity", activePageSectionId)) PinResult.PINNED else PinResult.ALREADY_ON_START
            _pinMessage.tryEmit(pinOutcomeText(result, "productivity"))
        }
    }

    private fun pinOutcomeText(result: PinResult, what: String): String = when (result) {
        PinResult.PINNED -> "pinned $what to start"
        PinResult.ALREADY_ON_START -> "already on start"
    }

    /** Pin the music + videos hub's "apps" page as a tile: video apps on one face, music apps on the other. */
    fun pinMediaApps() {
        launchWrite {
            val exists = tiles.value.any { it is TileModel.App && it.iconKey == "mediaapps" }
            val result = if (!exists && repository.addDefaultTile("mediaapps", activePageSectionId)) PinResult.PINNED else PinResult.ALREADY_ON_START
            _pinMessage.tryEmit(pinOutcomeText(result, "music + videos apps"))
        }
    }

    fun pinPeopleHubPage(page: String, label: String) {
        launchWrite {
            val result = repository.pinPeopleHubPage(page, label, activePageSectionId)
            _pinMessage.tryEmit(
                when (result) {
                    PinResult.PINNED -> "pinned $label to start"
                    PinResult.ALREADY_ON_START -> "already on start"
                },
            )
        }
    }

    /**
     * Export the current layout + settings to the SAF URI chosen by the user.
     * Also captures hidden apps, feed subscriptions/regions, feed widget layout,
     * the photos-tile selection, and the wallpaper slideshow's photo list —
     * domains added well after the original tiles/folders/settings backup that a
     * completeness audit found were silently never included (user-reported:
     * "restore is not exactly the same as backup").
     */
    fun exportBackup(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val application = getApplication<Application>()
                val json = BackupExporter.buildJson(application)
                application.contentResolver
                    .openOutputStream(uri)?.use { it.write(json.encodeToByteArray()) }
                _backupMessage.tryEmit("backup saved")
            }.onFailure {
                _backupMessage.tryEmit("export failed")
            }
        }
    }

    /**
     * Import a layout + settings backup from the SAF URI chosen by the user, plus
     * the extra domains [exportBackup] now captures. Hosted feed widgets are the
     * one exception restored selectively: a `HostedWidget.widgetId` is bound to
     * this specific `AppWidgetHost` instance, not portable like the rest of a
     * backup, so any id that no longer resolves via `AppWidgetManager` (a
     * cross-device restore, or after a reinstall) is dropped rather than kept as
     * a broken slot.
     */
    fun importBackup(uri: Uri) {
        launchWrite {
            runCatching {
                val application = getApplication<Application>()
                val json = application.contentResolver
                    .openInputStream(uri)?.use { it.readBytes().decodeToString() }
                    ?: error("could not read backup file")
                val backup = BackupManager.parseBackup(json)
                repository.restoreFromBackup(backup.tiles, backup.folders, backup.folderChildren, backup.sections)
                val restoredWallpaper = backup.settings.customWallpaperUri?.let { old ->
                    BackupPhotos.restore(application, BackupPhotos.WALLPAPER, "wp", listOf(old), backup.photoFiles).firstOrNull() ?: old
                }
                settingsRepository.restoreSettings(backup.settings.copy(customWallpaperUri = restoredWallpaper))
                HiddenApps.replaceAll(application, backup.hiddenApps)
                feedStore.replaceSourcesAndRegions(
                    backup.feedSources.map { FeedSource(it.url, it.name, it.category, it.enabled) },
                    backup.feedRegions,
                )
                val widgetManager = AppWidgetManager.getInstance(application)
                val liveWidgets = backup.widgets.filter { w ->
                    isRestorableWidgetId(w.widgetId) { id ->
                        runCatching { widgetManager.getAppWidgetInfo(id) != null }.getOrDefault(false)
                    }
                }
                WidgetStore.create(application).replaceAll(
                    WidgetData(
                        clearLoneStacks(
                            liveWidgets.map { HostedWidget(it.widgetId, it.heightDp, it.widthDp, it.halfWidth, it.stackId) },
                        ),
                    ),
                )
                // The pictures first (a new install has none of the files the paths point at), then the paths.
                val photoUris = BackupPhotos.restore(application, BackupPhotos.LIVE_PHOTOS, "p", backup.photoUris, backup.photoFiles)
                val slideUris = BackupPhotos.restore(application, BackupPhotos.SLIDESHOW, "s", backup.wallpaperSlideshowUris, backup.photoFiles)
                PhotosStore.create(application).setUris(photoUris)
                WallpaperSlideshowStore.create(application).setUris(slideUris)
                UserContentBackup.replace(application, backup.notes, backup.taskLists, backup.tasks)
                BackupExtras.restore(application, backup.extras)
                _backupMessage.tryEmit("layout restored")
            }.onFailure {
                _backupMessage.tryEmit("restore failed")
            }
        }
    }

    /** Manually save the current layout to the rolling history. */
    fun saveLayoutSnapshot(
        id: String = System.currentTimeMillis().toString(),
        screenshotPath: String? = null,
        label: String = "manual",
    ) {
        launchWrite {
            runCatching {
                val (tiles, folders, children, sections) = repository.tilesForBackup()
                val currentSettings = settingsRepository.settings.first()
                val json = BackupManager.buildBackupJson(tiles, folders, children, currentSettings, sections = sections)
                val hash = BackupManager.layoutHash(tiles, folders, children, currentSettings, sections)
                val ts = id.toLongOrNull() ?: System.currentTimeMillis()
                historyRepository.addSnapshot(
                    LayoutSnapshot(
                        id = id,
                        timestamp = ts,
                        label = label,
                        tileCount = tiles.size,
                        folderCount = folders.size,
                        contentHash = hash,
                        json = json,
                        screenshotPath = screenshotPath,
                    )
                )
                _backupMessage.tryEmit("snapshot saved")
            }.onFailure { _backupMessage.tryEmit("save failed") }
        }
    }

    /**
     * Cache a screenshot taken opportunistically while Start was on-screen (e.g. on
     * ON_STOP), keyed to the current layout's content hash, so the headless auto-backup
     * worker — which has no window to PixelCopy from — can reuse it later.
     */
    fun cacheForegroundScreenshot(path: String) {
        launchWrite {
            runCatching {
                val app = getApplication<Application>()
                val (tiles, folders, children, sections) = repository.tilesForBackup()
                val currentSettings = settingsRepository.settings.first()
                val hash = BackupManager.layoutHash(tiles, folders, children, currentSettings, sections)
                val previous = CachedScreenshotPrefs.currentPath(app)
                CachedScreenshotPrefs.save(app, path, hash)
                // Clean up the file we're superseding, unless a saved history entry still
                // points at it (a manual/auto snapshot may have captured it permanently).
                if (previous != null && previous != path) {
                    val stillReferenced = historyRepository.snapshots.first().any { it.screenshotPath == previous }
                    if (!stillReferenced) java.io.File(previous).delete()
                }
            }
        }
    }

    /** Restore a layout snapshot from the history. */
    fun restoreFromSnapshot(snapshot: LayoutSnapshot) {
        launchWrite {
            runCatching {
                val backup = BackupManager.parseBackup(snapshot.json)
                repository.restoreFromBackup(backup.tiles, backup.folders, backup.folderChildren, backup.sections)
                settingsRepository.restoreSettings(backup.settings)
                _backupMessage.tryEmit("layout restored")
            }.onFailure { _backupMessage.tryEmit("restore failed") }
        }
    }

    /** Delete a snapshot from the history by its id; also removes its screenshot file. */
    fun deleteSnapshot(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                java.io.File(getApplication<android.app.Application>().filesDir, "snapshots/snapshot_$id.jpg").delete()
            }
            historyRepository.deleteSnapshot(id)
        }
    }

    /** Persist the auto-backup enabled state and re-schedule (or cancel) the worker. */
    fun setAutoBackupEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.setAutoBackupEnabled(enabled)
        }
    }

    // ---- auto-export to a folder (see AutoExport.kt) ------------------------

    val autoExport: StateFlow<AutoExportState> = AutoExportPrefs.state(application)

    /** The folder the user picked: keep access across restarts, remember it, and turn the schedule on. */
    fun setAutoExportFolder(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            val granted = runCatching {
                app.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }.isSuccess
            if (!granted) {
                _backupMessage.tryEmit("couldn't use that folder")
                return@launch
            }
            AutoExportPrefs.update(app) {
                it.copy(
                    enabled = true,
                    folderUri = uri.toString(),
                    folderName = AutoExportWriter.folderName(app, uri),
                    lastError = null,
                )
            }
            AutoExportScheduler.sync(app)
            AutoExportScheduler.runNow(app)
        }
    }

    fun setAutoExportEnabled(enabled: Boolean) {
        val app = getApplication<Application>()
        AutoExportPrefs.update(app) { it.copy(enabled = enabled) }
        AutoExportScheduler.sync(app)
        if (enabled && AutoExportPrefs.current(app).ready) AutoExportScheduler.runNow(app)
    }

    fun setAutoExportInterval(days: Int) {
        val app = getApplication<Application>()
        AutoExportPrefs.update(app) { it.copy(intervalDays = if (days <= 1) 1 else 7) }
        AutoExportScheduler.sync(app)
    }

    fun runAutoExportNow() {
        AutoExportScheduler.runNow(getApplication())
    }

    fun setEdgeStripEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setEdgeStripEnabled(enabled) }
    }

    fun setEdgeStripPosition(position: String) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setEdgeStripPosition(position) }
    }

    fun setEdgeStripApps(apps: List<String>) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setEdgeStripApps(apps) }
    }

    fun setQuickPanelTileOrder(order: List<String>) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setQuickPanelTileOrder(order) }
    }

    fun setQuickPanelTileSizes(sizes: List<String>) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setQuickPanelTileSizes(sizes) }
    }

    fun setEdgeStripBackground(bgId: String) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setEdgeStripBackground(bgId) }
    }

    fun setDockAutoHide(autoHide: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setDockAutoHide(autoHide) }
    }

    fun setDockOverApps(overApps: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setDockOverApps(overApps) }
    }

    fun setDockStyle(style: com.tileshell.core.data.settings.DockStyle) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setDockStyle(style) }
    }

    fun setEdgeStripHandleSize(size: String) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setEdgeStripHandleSize(size) }
    }

    /** Toggle "lock layout" (Personalize): while on, [enterEdit] is a no-op. */
    fun setLockLayout(locked: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setLockLayout(locked) }
    }

    /** Toggle "hide status bar" (Personalize): hides the system status bar over TileShell. */
    fun setWallpaperSpanPages(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setWallpaperSpanPages(enabled) }
    }

    fun setHubsFollowTiles(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setHubsFollowTiles(enabled) }
    }

    fun setHubBlur(on: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setHubBlur(on) }
    }

    fun setHubBackground(mode: com.tileshell.core.data.settings.HubBackground) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setHubBackground(mode) }
    }

    fun setTileDepth(depth: com.tileshell.core.data.settings.TileDepth) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setTileDepth(depth) }
    }

    /** See [LauncherSettings.unitSystem]. */
    fun setUnitSystem(system: com.tileshell.core.data.settings.UnitSystem) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setUnitSystem(system) }
    }

    /** See [LauncherSettings.peoplePhotoFlip]. */
    fun setPeoplePhotoFlip(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setPeoplePhotoFlip(enabled) }
    }

    fun setDoubleTapLock(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setDoubleTapLock(enabled) }
    }

    fun setHideStatusBar(hidden: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepository.setHideStatusBar(hidden) }
    }

    fun setAutoBackupInterval(hours: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.setAutoBackupIntervalHours(hours)
        }
    }

    /**
     * A null [user] means the platform didn't tell us which profile the event
     * came from; treat that as ours, since that is the pre-existing behaviour
     * and the overwhelmingly common case on a single-profile device.
     */
    private fun isCurrentUser(user: UserHandle?): Boolean =
        user == null || user == Process.myUserHandle()

    /** See [pendingSettingWrites] — coalesces a slider drag into one persisted write. */
    private fun queueSettingWrite(key: String, apply: suspend () -> Unit) {
        pendingSettingWrites[key] = apply
        settingWrites.tryEmit(Unit)
    }

    private fun prunePackage(packageName: String) {
        launchWrite { repository.removeApp(packageName) }
    }

    override fun onCleared() {
        launcherApps.unregisterCallback(packageCallback)
    }

    private companion object {
        /** Coalesce window for reorder commits (small enough to be invisible). */
        const val REORDER_DEBOUNCE_MS = 120L

        /**
         * Slider drags settle fast, so this only needs to outlast the gap
         * between frames of a gesture — long enough to collapse a drag into one
         * write, short enough that letting go feels instantly persisted.
         */
        const val SETTING_WRITE_DEBOUNCE_MS = 150L

        /** See [setHomeStyle]'s doc comment: seeded once, only from the 0f default. */
        const val ICONS_MODE_DEFAULT_CORNER_RADIUS = 4f
    }
}

/** What the weather-location sheet is currently deciding — see [StartViewModel.weatherLocationTarget]. */
sealed interface WeatherLocationTarget {
    /** [sectionId] is whichever section tab was active when the sheet was opened (null = unsectioned/main) — the new tile lands there, not always unsectioned. */
    data class NewTile(val sectionId: String? = null) : WeatherLocationTarget
    data class ExistingTile(val id: String) : WeatherLocationTarget
}

/** Which location the weather hub is showing — see [StartViewModel.weatherHubTarget]. */
data class WeatherHubTarget(val location: WeatherTile.Location?)

/** A tile's quick-action cluster request: which tile, and its bounds in the root coordinate space (px). */
data class TileMenuRequest(val tileId: String, val left: Float, val top: Float, val right: Float, val bottom: Float)

enum class TilePickerKind { COLOR, SIZE }

/** Which picker to open for which tile (see [StartViewModel.tilePicker]). */
data class TilePickerRequest(val tileId: String, val kind: TilePickerKind)

/** A long-press drag waiting to be taken over: the tile, and where the finger first pressed it (px, from its top-left). */
data class ArmedDrag(val tileId: String, val grabX: Float, val grabY: Float)

/** Intent extra: TileShell's home should enter edit mode (sent from home settings' own task). */
const val EXTRA_ENTER_EDIT = "com.tileshell.extra.ENTER_EDIT"

/** Intent extra: TileShell's home should show the "what's new" card (sent from About's own task). */
const val EXTRA_SHOW_WHATS_NEW = "com.tileshell.extra.SHOW_WHATS_NEW"

/** A hub task (personalize) asking the main Start to run the "reset start layout" setup (a hub task closes with its hub, taking the wizard along). */
const val EXTRA_OPEN_RESET_SETUP = "com.tileshell.extra.OPEN_RESET_SETUP"

/** Likewise for "save a snapshot now", which needs the main Start's window for its picture and outlives the hub task. */
/** With [EXTRA_OPEN_RESET_SETUP]: the setup keeps the apps already pinned ("set up start" from the what's-new card). */
const val EXTRA_KEEP_PINNED = "com.tileshell.extra.KEEP_PINNED"
const val EXTRA_SAVE_SNAPSHOT = "com.tileshell.extra.SAVE_SNAPSHOT"

/** Outlives the ViewModel: a hub task finishes right after a wallpaper is chosen, and the push to the system must still complete. */
private val wallpaperSyncScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)
