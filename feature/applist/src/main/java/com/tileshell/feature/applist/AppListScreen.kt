package com.tileshell.feature.applist

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tileshell.core.data.AppCategories
import com.tileshell.core.data.AppEntry
import com.tileshell.core.data.AppLauncher
import com.tileshell.core.data.HubEntries
import com.tileshell.core.data.PinResult
import com.tileshell.core.data.settings.AppListStyle
import com.tileshell.core.data.settings.HomeStyle
import com.tileshell.core.data.settings.IconShape
import com.tileshell.core.data.settings.MonochromeIconTint
import com.tileshell.core.design.Glass
import com.tileshell.core.design.LocalAccent
import com.tileshell.core.design.LocalColorTokens
import com.tileshell.core.design.TileIcons
import com.tileshell.core.design.isLightBackground
import com.tileshell.feature.livetiles.NotificationCenter
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Jump-grid cells: "#" bucket then a–z, matching the prototype's order. */
private val JUMP_LETTERS: List<String> = listOf("#") + ('a'..'z').map(Char::toString)

/**
 * The alphabetical app list (FR-5): a lazy list of every launchable app, with
 * lowercase letter section headers, an accent-backed icon and the app name per
 * row. Fed by [AppListViewModel] / AppCatalogRepository, so it updates live on
 * install/uninstall. Tapping a row launches the app.
 *
 * Search (S10) filters live as you type; tapping a section header opens the
 * jump grid — a 4-column board of "#" + a–z where present letters are accent
 * tiles that scroll to their section (prototype `screens.js` buildJump/jumpTo).
 *
 * Rows show the app's real icon (no backing square) rather than the prototype's
 * monoline glyph, since arbitrary installed apps have no TileShell glyph (see
 * docs/DECISIONS.md S9); apps with no resolvable icon fall back to the monoline
 * "app" glyph on the list background.
 */
@Composable
fun AppListScreen(
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    // The left arrow above the search button: back to Start.
    onBack: () -> Unit = {},
    onPinned: () -> Unit = {},
    // An app that's already pinned: Start switches to the page its tile is on
    // (null = main), so "already on start" never leaves the tile unfindable.
    onAlreadyOnStart: (pageSectionId: String?) -> Unit = {},
    onOpenPersonalize: () -> Unit = {},
    // A hub entry (HubEntries, behind the tileshell.hubEntries switch) was tapped: opens that hub. Passed in,
    // since :feature:applist cannot reach the hubs (the module graph runs the other way).
    onOpenHub: (hubId: String) -> Unit = {},
    // "pin to start" on a hub entry: pins that hub's own tile.
    onPinHub: (hubId: String) -> Unit = {},
    // A pin offered under a hub's long-press menu (HubEntries.pinsFor), by its pin id.
    onPinHubItem: (pinId: String) -> Unit = {},
    // "pin photo slideshow" on the gallery app's menu: the photos live tile (the photos themselves are chosen in personalize).
    onPinPhotos: () -> Unit = {},
    onAddWidget: (android.appwidget.AppWidgetProviderInfo) -> Unit = {},
    // Whichever section tab is currently active on Start (null =
    // unsectioned, or sections are off) — a plain "pin to start" and a
    // "more from this app" pin (shortcuts/sibling activities) both land
    // there directly, with no chooser, mirroring how a live tile added
    // from Start's own edit-mode toolbar lands in the active tab. There is
    // no separate "pick a section" menu (removed) — this is the only way a
    // pinned app's section is decided.
    activeSectionId: String? = null,
    viewModel: AppListViewModel = viewModel(),
) {
    val apps by viewModel.filteredApps.collectAsStateWithLifecycle()
    val topApps by viewModel.topApps.collectAsStateWithLifecycle()
    val recentlyAdded by viewModel.recentlyAdded.collectAsStateWithLifecycle()
    var addedExpanded by remember { mutableStateOf(false) }
    // How many lazy items sit above the alphabetical list, for the jump grid.
    val leadItems = remember { mutableStateOf(0) }
    val query by viewModel.query.collectAsStateWithLifecycle()
    val notifications by NotificationCenter.snapshot.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val siblingsByPackage by viewModel.siblingsByPackage.collectAsStateWithLifecycle()
    val pinnedActivityKeys by viewModel.pinnedActivityKeys.collectAsStateWithLifecycle()
    val accent = LocalAccent.current // global accent (FR-7, S17)
    val context = LocalContext.current

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var jumpOpen by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    // The list opens on "recent" (the first page) when there is one, else on "all".
    var pivotPage by remember { mutableStateOf(AppListPivot.RECENT) }
    // The apps the jump grid is for right now (the list, or a long pivot page); empty when not lettered.
    val jumpApps = remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var categoryPickerOpen by remember { mutableStateOf(false) }
    val pickerEntries = remember { mutableStateOf<List<Pair<AppListPivot.Page, Int>>>(emptyList()) }
    var renameCategoryFor by remember { mutableStateOf<String?>(null) }
    var newCategoryFor by remember { mutableStateOf<AppEntry?>(null) }
    // The "+" at the end of the pivot header: a new, empty category.
    var addCategoryOpen by remember { mutableStateOf(false) }
    val pivotIdsState = remember { mutableStateOf(listOf(AppListPivot.ALL)) }

    // Clear the search whenever the list is left (back press, swipe back to
    // Start, home) so the next time it opens it starts fresh — the screen is
    // never disposed (just translated off-screen), so nothing else would reset it.
    LaunchedEffect(visible) {
        if (!visible) {
            viewModel.resetQuery()
            searchOpen = false
            pivotPage = AppListPivot.RECENT
            categoryPickerOpen = false
            // Dialogs are their own windows: left open they would float over Start.
            renameCategoryFor = null
            newCategoryFor = null
            addCategoryOpen = false
        }
    }

    // Pinning a row toasts and, on success, returns to Start (FR-5).
    val onPinnedState = rememberUpdatedState(onPinned)
    val onAlreadyOnStartState = rememberUpdatedState(onAlreadyOnStart)
    LaunchedEffect(viewModel) {
        viewModel.pinned.collect { outcome ->
            val message = when (outcome.result) {
                PinResult.PINNED -> "pinned ${outcome.label}"
                PinResult.ALREADY_ON_START ->
                    outcome.pageLabel?.let { "already on start · on the ${it.lowercase()} page" } ?: "already on start"
            }
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            if (outcome.result == PinResult.PINNED) onPinnedState.value()
            if (outcome.result == PinResult.ALREADY_ON_START && outcome.pageLabel != null) {
                onAlreadyOnStartState.value(outcome.pageSectionId)
            }
        }
    }

    // Hiding a row toasts, pointing at where to undo it.
    LaunchedEffect(viewModel) {
        viewModel.hidden.collect { label ->
            Toast.makeText(
                context,
                "hid $label — unhide it from personalize · hidden apps",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxSize().statusBarsPadding().displayCutoutPadding(),
        ) {
        // Windows Phone all-apps: a fixed left rail (back arrow over the search
        // button) that stays put while the list scrolls beside it.
        SearchRail(
            searchActive = searchOpen || query.isNotBlank(),
            onBack = onBack,
            onSearch = {
                if (searchOpen || query.isNotBlank()) {
                    searchOpen = false
                    viewModel.resetQuery()
                } else {
                    searchOpen = true
                }
            },
        )
        val veto = com.tileshell.core.design.LocalGestureVeto.current
        val pivotActive = settings.appListPivot && query.isBlank() && visible
        val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
        androidx.compose.runtime.DisposableEffect(veto) { onDispose { veto?.set("applist-pivot", null) } }
        LaunchedEffect(pivotActive) { if (!pivotActive) veto?.set("applist-pivot", null) }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .onGloballyPositioned { if (pivotActive) veto?.set("applist-pivot", it.boundsInRoot()) }
                .pointerInput(pivotActive, pivotPage, rtl) {
                    if (!pivotActive) return@pointerInput
                    // Sideways swipe over the list moves between pivot pages; off the first page's left
                    // end it goes back to Start. (The pager is vetoed over this area, see GestureVeto.)
                    var total = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { total = 0f },
                        onDragEnd = {
                            val ids = pivotIdsState.value
                            val i = ids.indexOf(pivotPage).coerceAtLeast(0)
                            val threshold = 56.dp.toPx()
                            // Toward the next header: left in left-to-right, right in right-to-left.
                            val toward = if (rtl) -total else total
                            if (toward < -threshold && i < ids.lastIndex) pivotPage = ids[i + 1]
                            else if (toward > threshold) { if (i > 0) pivotPage = ids[i - 1] else onBack() }
                        },
                        onHorizontalDrag = { change, amount -> change.consume(); total += amount },
                    )
                },
        ) {
            val overrides = settings.appCategoryOverrides
            val customCats = settings.appListCustomCategories
            // "move to category" in an app's long-press menu (only with the pivot on).
            val categoryMenuFor: (AppEntry) -> CategoryMenu? = { app ->
                if (!settings.appListPivot || app.packageName.isBlank()) null
                else CategoryMenu(
                    targets = AppListPivot.moveTargets(customCats),
                    currentId = AppListPivot.categoryOf(app, overrides, customCats) ?: AppListPivot.OTHER,
                    moved = app.key in overrides,
                    onPick = { viewModel.setCategory(app, it) },
                    onNew = { newCategoryFor = app },
                )
            }
            // One launchable row, shared by the alphabetical list and the pivot pages.
            val appRowFor: @Composable (AppEntry) -> Unit = { app ->
                    AppRow(
                app = app,
                onTap = {
                    viewModel.resetQuery()
                    val hubId = HubEntries.idOf(app)
                    // A hub entry opens that hub and counts as a launch for "recent".
                    if (hubId != null) {
                        HubEntries.recordOpen(context, hubId)
                        onOpenHub(hubId)
                    // The synthetic "personalize" entry has no real package to
                    // launch — opens this app's own Personalize sheet instead.
                    } else if (app.packageName.isBlank()) {
                        onOpenPersonalize()
                    } else {
                        run {
                            NotificationCenter.clearPackage(app.packageName)
                            AppLauncher.launch(context, app.packageName, app.activityName)
                        }
                    }
                },
                onPin = {
                    val hubId = HubEntries.idOf(app)
                    // The synthetic "personalize" entry can't go through the
                    // generic pin flow — see pinPersonalize's own doc comment.
                    if (hubId != null) {
                        onPinHub(hubId)
                    } else if (app.packageName.isBlank()) {
                        viewModel.pinPersonalize()
                    } else {
                        viewModel.pin(app, activeSectionId)
                    }
                },
                onUninstall = { uninstallApp(context, app.packageName) },
                homeStyle = settings.homeStyle,
                iconShape = settings.iconShape,
                themedIcons = settings.themedIcons,
                appListStyle = settings.appListStyle,
                monochromeIconTint = settings.monochromeIconTint,
                onHide = { viewModel.hide(app) },
                siblings = siblingsByPackage[app.packageName].orEmpty(),
                pinnedActivityKeys = pinnedActivityKeys,
                onPinSibling = { sibling -> viewModel.pin(sibling, activeSectionId) },
                loadShortcuts = viewModel::shortcutsFor,
                loadWidgets = viewModel::widgetsFor,
                onPinWidget = onAddWidget,
                onPinSlideshow = if (app.role == AppCategories.ROLE_GALLERY) onPinPhotos else null,
                categoryMenu = categoryMenuFor(app),
                hubPins = HubEntries.idOf(app)?.let(HubEntries::mainMenuPinsFor).orEmpty(),
                hubMorePins = HubEntries.idOf(app)?.let(HubEntries::morePinsFor).orEmpty(),
                onPinHubItem = onPinHubItem,
                    )
            }
            // One row of the "recent" section: opens a pending notification first, like a Start tile.
            val recentRowFor: @Composable (AppEntry) -> Unit = { app ->
                    AppRow(
                        app = app,
                        onTap = {
                            viewModel.resetQuery()
                            val hubId = HubEntries.idOf(app)
                            // A hub entry opens that hub and counts as a launch for "recent".
                            if (hubId != null) {
                                HubEntries.recordOpen(context, hubId)
                                onOpenHub(hubId)
                            // A pending notification takes tap priority — opens it inside
                            // the app (and clears it), matching Start tile taps. Falls
                            // back to a plain launch when nothing is pending.
                            } else if (!NotificationCenter.openAndClear(context, app.packageName)) {
                                run {
                                NotificationCenter.clearPackage(app.packageName)
                                AppLauncher.launch(context, app.packageName, app.activityName)
                            }
                            }
                        },
                        onPin = {
                            val hubId = HubEntries.idOf(app)
                            if (hubId != null) onPinHub(hubId) else viewModel.pin(app, activeSectionId)
                        },
                        onUninstall = { uninstallApp(context, app.packageName) },
                        onHide = { viewModel.hide(app) },
                        badgeCount = notifications.badgeFor(app.packageName),
                        homeStyle = settings.homeStyle,
                        iconShape = settings.iconShape,
                        themedIcons = settings.themedIcons,
                        appListStyle = settings.appListStyle,
                        monochromeIconTint = settings.monochromeIconTint,
                        siblings = siblingsByPackage[app.packageName].orEmpty(),
                        pinnedActivityKeys = pinnedActivityKeys,
                        onPinSibling = { sibling -> viewModel.pin(sibling, activeSectionId) },
                        loadShortcuts = viewModel::shortcutsFor,
                        loadWidgets = viewModel::widgetsFor,
                        onPinWidget = onAddWidget,
                        onPinSlideshow = if (app.role == AppCategories.ROLE_GALLERY) onPinPhotos else null,
                        categoryMenu = categoryMenuFor(app),
                        hubPins = HubEntries.idOf(app)?.let(HubEntries::mainMenuPinsFor).orEmpty(),
                hubMorePins = HubEntries.idOf(app)?.let(HubEntries::morePinsFor).orEmpty(),
                        onPinHubItem = onPinHubItem,
                    )
            }

            // Category pivot (a setting): header row of pages, one shown at a time. A search
            // always shows the flat results instead.
            val pivotOn = settings.appListPivot && query.isBlank()
            val pivotPages = remember(apps, topApps, overrides, customCats) {
                AppListPivot.pages(apps, topApps.isNotEmpty(), overrides, customCats)
            }
            pivotIdsState.value = pivotPages.map { it.id }
            val pivotCurrent = pivotPages.firstOrNull { it.id == pivotPage }?.id ?: AppListPivot.ALL
            val pivotApps = remember(apps, topApps, pivotCurrent, overrides, customCats) {
                AppListPivot.appsFor(pivotCurrent, apps, topApps, overrides, customCats)
            }
            LaunchedEffect(pivotCurrent, pivotOn) { listState.scrollToItem(0) }
            // The pivot's "recent" page is the recent list: its rows keep the badge and open the notification.
            val pageRowFor: @Composable (AppEntry) -> Unit = if (pivotOn && pivotCurrent == AppListPivot.RECENT) recentRowFor else appRowFor
            val isGrid = settings.appListStyle == AppListStyle.GRID || settings.appListStyle == AppListStyle.TWO_COLUMNS
            val gridCols = AppListGrid.columnsFor(settings.appListStyle)
            // What the list below shows, and whether it has letter headers (the "all" page and any long
            // category page do, so the jump grid works there too; a short page is flat).
            val onCategoryPage = pivotOn && pivotCurrent != AppListPivot.ALL
            val listApps = if (onCategoryPage) pivotApps else apps
            val lettered = !onCategoryPage || AppListPivot.showsLetters(pivotCurrent, pivotApps.size)
            jumpApps.value = if (lettered) listApps else emptyList()
            // Grid: the list (with letter headers when lettered) cut into rows of cells.
            val gridItems = remember(listApps, lettered, isGrid, gridCols) {
                if (!isGrid) emptyList() else AppListGrid.layout(listApps, withHeaders = lettered, columns = gridCols)
            }
            if (pivotOn) {
                PivotHeader(
                    pivotPages, pivotCurrent, accent, visible,
                    onRename = { page -> renameCategoryFor = page.label },
                    onAdd = { addCategoryOpen = true },
                    onDelete = { page ->
                        viewModel.deleteCategory(page.label)
                        if (pivotPage == page.id) pivotPage = AppListPivot.ALL
                    },
                ) {
                    // Tapping the header you are already on opens the list of every category.
                    if (it == pivotCurrent) categoryPickerOpen = true else pivotPage = it
                }
                if (categoryPickerOpen) {
                    pickerEntries.value = pivotPages.map { page ->
                        page to AppListPivot.appsFor(page.id, apps, topApps, overrides, customCats).size
                    }
                }
            }
            if (searchOpen || query.isNotBlank()) {
                SearchBar(query = query, onQueryChange = viewModel::setQuery)
            }

            if (apps.isEmpty() && query.isNotBlank()) {
                Text(
                    "no apps found",
                    color = LocalColorTokens.current.fgDim,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(start = 18.dp, top = 30.dp),
                )
            } else {
                // "recently added" heads the alphabetical list; "recent" (below it)
                // then leaves those apps out, and is its own page under the pivot.
                val added = if (pivotCurrent == AppListPivot.ALL || !pivotOn) recentlyAdded else emptyList()
                val addedShown = if (addedExpanded) added else added.take(AppListFilter.ADDED_COLLAPSED)
                val addedMore = added.size > AppListFilter.ADDED_COLLAPSED
                val recentOnly = if (settings.appListPivot) {
                    emptyList()
                } else {
                    val keys = added.mapTo(mutableSetOf()) { it.key }
                    topApps.filterNot { it.key in keys }
                }
                fun sectionItems(apps: List<AppEntry>) =
                    if (isGrid) AppListGrid.rows(apps, gridCols).size else apps.size
                // header + rows + (expand) + line, then header + rows + line.
                leadItems.value =
                    (if (added.isEmpty()) 0 else 2 + sectionItems(addedShown) + (if (addedMore) 1 else 0)) +
                    (if (recentOnly.isEmpty()) 0 else 2 + sectionItems(recentOnly))
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().navigationBarsPadding(),
                    contentPadding = PaddingValues(bottom = 24.dp + com.tileshell.core.design.LocalDockInset.current),
                ) {
                    if (added.isNotEmpty()) {
                        item(key = "added-header") {
                            RecentlyAddedHeader(accent) { viewModel.closeRecentlyAdded() }
                        }
                        if (isGrid) {
                            items(AppListGrid.rows(addedShown, gridCols), key = { "added-row/${it.first().key}" }) { row ->
                                GridRow(row, gridCols) { recentRowFor(it) }
                            }
                        } else {
                            items(addedShown, key = { "added/${it.key}" }) { app -> recentRowFor(app) }
                        }
                        if (addedMore) {
                            item(key = "added-expand") {
                                ExpandRow(addedExpanded) { addedExpanded = !addedExpanded }
                            }
                        }
                        item(key = "added-line") { SectionLine() }
                    }
                    // "recent": recently opened apps and ones with a pending notification.
                    if (recentOnly.isNotEmpty()) {
                        item(key = "recent-header") { SectionHeader("recent", accent) }
                        if (isGrid) {
                            items(AppListGrid.rows(recentOnly, gridCols), key = { "recent-row/${it.first().key}" }) { row ->
                                GridRow(row, gridCols) { recentRowFor(it) }
                            }
                        } else {
                            items(recentOnly, key = { "recent/${it.key}" }) { app -> recentRowFor(app) }
                        }
                        item(key = "recent-line") { SectionLine() }
                    }
                    if (isGrid) {
                        items(gridItems, key = { it.key }) { entry ->
                            when (entry) {
                                is AppListGrid.Item.Header ->
                                    LetterHeader(entry.letter, accent, AppListStyle.TILES) { jumpOpen = true }
                                is AppListGrid.Item.Cells -> GridRow(entry.apps, gridCols) { pageRowFor(it) }
                            }
                        }
                    } else {
                    itemsIndexed(
                        items = listApps,
                        key = { _, app -> app.key },
                    ) { index, app ->
                        val newSection = lettered && (index == 0 || listApps[index - 1].letter != app.letter)
                        if (newSection) LetterHeader(app.letter, accent, settings.appListStyle) { jumpOpen = true }
                        pageRowFor(app)
                    }
                    }
                }
            }
        }
        }

        renameCategoryFor?.let { name ->
            NewCategoryDialog(
                title = "rename category",
                placeholder = "new name",
                initial = name,
                confirmLabel = "rename",
                taken = settings.appListCustomCategories.toSet() - name,
                onCreate = {
                    viewModel.renameCategory(name, it)
                    // Stay on the page being renamed (its id is the new name).
                    if (pivotPage == com.tileshell.core.data.settings.LauncherSettings.customCategoryId(name)) {
                        pivotPage = com.tileshell.core.data.settings.LauncherSettings.customCategoryId(com.tileshell.core.data.settings.LauncherSettings.cleanCategoryName(it))
                    }
                    renameCategoryFor = null
                },
                onDismiss = { renameCategoryFor = null },
            )
        }
        if (addCategoryOpen) {
            NewCategoryDialog(
                title = "new category",
                placeholder = "category name",
                confirmLabel = "add",
                taken = settings.appListCustomCategories.toSet(),
                onCreate = { name -> viewModel.addCategory(name) { id -> if (id != null) pivotPage = id }; addCategoryOpen = false },
                onDismiss = { addCategoryOpen = false },
            )
        }
        newCategoryFor?.let { app ->
            NewCategoryDialog(
                title = "new category",
                placeholder = "name for ${app.label}'s category",
                confirmLabel = "move here",
                taken = emptySet(),
                onCreate = { viewModel.moveToNewCategory(app, it); newCategoryFor = null },
                onDismiss = { newCategoryFor = null },
            )
        }

        AnimatedVisibility(visible = categoryPickerOpen && pivotActiveNow(settings.appListPivot, query), enter = fadeIn(), exit = fadeOut()) {
            CategoryPicker(
                entries = pickerEntries.value,
                current = pivotPage,
                accent = accent,
                onPick = { pivotPage = it; categoryPickerOpen = false },
                onDismiss = { categoryPickerOpen = false },
            )
        }

        AnimatedVisibility(visible = jumpOpen, enter = fadeIn(), exit = fadeOut()) {
            JumpGrid(
                present = AppListFilter.availableLetters(jumpApps.value),
                accent = accent,
                onPick = { letter ->
                    jumpOpen = false
                    val grid = settings.appListStyle == AppListStyle.GRID || settings.appListStyle == AppListStyle.TWO_COLUMNS
                    val cols = AppListGrid.columnsFor(settings.appListStyle)
                    val target = if (grid) {
                        AppListGrid.layout(jumpApps.value, withHeaders = true, columns = cols).indexOfFirst {
                            it is AppListGrid.Item.Header && it.letter == letter
                        }
                    } else {
                        jumpApps.value.indexOfFirst { it.letter == letter }
                    }
                    // Leading lazy items before the alphabetical list.
                    val lead = leadItems.value
                    if (target >= 0) scope.launch { listState.scrollToItem(lead + target) }
                },
                onDismiss = { jumpOpen = false },
            )
        }
    }
}

@Composable
private fun SearchRail(searchActive: Boolean, onBack: () -> Unit, onSearch: () -> Unit) {
    val tokens = LocalColorTokens.current
    val accent = LocalAccent.current
    Column(
        modifier = Modifier.width(56.dp).fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(0.16f))
        Box(
            modifier = Modifier.size(48.dp).clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(TileIcons["back"], "back to start", tint = tokens.fg, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .size(42.dp)
                .border(2.dp, if (searchActive) accent else tokens.fg, CircleShape)
                .clickable(onClick = onSearch),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                TileIcons["search"],
                if (searchActive) "close search" else "search apps",
                tint = if (searchActive) accent else tokens.fg,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.weight(0.84f))
    }
}

@Composable
private fun SearchBar(query: String, onQueryChange: (String) -> Unit) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        focus.requestFocus()
        keyboard?.show()
    }
    Row(
        modifier = Modifier
            .padding(start = 18.dp, end = 16.dp, top = 12.dp, bottom = 8.dp)
            .fillMaxWidth()
            .height(38.dp)
            .background(LocalColorTokens.current.chip)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text("search apps", color = LocalColorTokens.current.fgDim, fontSize = 14.sp)
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(color = LocalColorTokens.current.fg, fontSize = 14.sp),
                cursorBrush = SolidColor(LocalColorTokens.current.fg),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        }
    }
}

/** What an app's "move to category" menu needs: where it can go, where it is, and what to do. */
internal class CategoryMenu(
    val targets: List<AppListPivot.Page>,
    val currentId: String,
    // True when the user moved this app (so "automatic" is offered).
    val moved: Boolean,
    val onPick: (String?) -> Unit,
    val onNew: () -> Unit,
)

/** Asks for a category name: a new one ("move here" creates it and moves the app in) or a rename. */
@Composable
private fun NewCategoryDialog(
    title: String,
    placeholder: String,
    confirmLabel: String,
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit,
    initial: String = "",
    /** Names of your other categories: a name already used cannot be taken again. */
    taken: Set<String> = emptySet(),
) {
    var name by remember { mutableStateOf(initial) }
    val cleaned = com.tileshell.core.data.settings.LauncherSettings.cleanCategoryName(name)
    val clash = cleaned in taken
    val valid = cleaned.isNotEmpty() && !clash
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            androidx.compose.material3.OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(com.tileshell.core.data.settings.LauncherSettings.MAX_CATEGORY_NAME) },
                singleLine = true,
                placeholder = { Text(placeholder) },
                isError = clash,
                supportingText = if (clash) ({ Text("you already have a category with this name") }) else null,
            )
        },
        confirmButton = {
            androidx.compose.material3.TextButton(
                enabled = valid,
                onClick = { if (valid) onCreate(name) },
            ) { Text(confirmLabel) }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("cancel") } },
    )
}

/** One line of the tile grid: [columns] equal cells, short last lines padded. */
@Composable
private fun GridRow(apps: List<AppEntry>, columns: Int, cell: @Composable (AppEntry) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
        apps.forEach { Box(modifier = Modifier.weight(1f)) { cell(it) } }
        repeat(columns - apps.size) { Spacer(Modifier.weight(1f)) }
    }
}

private fun pivotActiveNow(pivot: Boolean, query: String) = pivot && query.isBlank()

/** Every pivot category with its app count on one screen, for going straight to one. */
@Composable
private fun CategoryPicker(
    entries: List<Pair<AppListPivot.Page, Int>>,
    current: String,
    accent: Color,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val tokens = LocalColorTokens.current
    androidx.activity.compose.BackHandler(onBack = onDismiss)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.bg)
            .clickable(onClick = onDismiss)
            .statusBarsPadding()
            .navigationBarsPadding()
            .displayCutoutPadding(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(start = 18.dp),
            contentPadding = PaddingValues(top = 24.dp, bottom = 24.dp),
        ) {
            items(entries, key = { it.first.id }) { (page, count) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPick(page.id) }
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        text = page.label,
                        color = if (page.id == current) accent else tokens.fg,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.ExtraLight,
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = count.toString(),
                        color = tokens.fgDim,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
            }
        }
    }
}

/**
 * The Lumia-style pivot header: page names in big light type, the current one in the
 * foreground colour, the others dim; tap one to switch. Scrolls sideways when the names
 * do not fit, and keeps the current one in view.
 */
@Composable
private fun PivotHeader(
    pages: List<AppListPivot.Page>,
    current: String,
    accent: Color,
    visible: Boolean,
    onRename: (AppListPivot.Page) -> Unit,
    onDelete: (AppListPivot.Page) -> Unit,
    onAdd: () -> Unit,
    onPick: (String) -> Unit,
) {
    val tokens = LocalColorTokens.current
    var menuFor by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(visible) { if (!visible) menuFor = null }
    val state = rememberLazyListState()
    val index = pages.indexOfFirst { it.id == current }.coerceAtLeast(0)
    LaunchedEffect(index) { state.animateScrollToItem(index) }
    androidx.compose.foundation.lazy.LazyRow(
        state = state,
        modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 4.dp),
        contentPadding = PaddingValues(start = 18.dp, end = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        items(pages, key = { it.id }) { page ->
            val on = page.id == current
            val custom = page.id.startsWith(AppListPivot.CUSTOM_PREFIX)
            Box {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .tapOrLongPress(
                            onTap = { onPick(page.id) },
                            // Hold one of your own categories to rename or delete it.
                            onLongPress = { if (custom) menuFor = page.id },
                        )
                        .semantics {
                            role = Role.Tab
                            selected = on
                            // TalkBack's double tap: go to the page (the one you are on opens the list of categories).
                            onClick(label = if (on) "open all categories" else "open ${page.label}") { onPick(page.id); true }
                            if (custom) {
                                customActions = listOf(
                                    CustomAccessibilityAction("rename") { onRename(page); true },
                                    CustomAccessibilityAction("delete") { onDelete(page); true },
                                )
                            }
                        },
                ) {
                    Text(
                        text = page.label,
                        color = if (on) tokens.fg else tokens.fgDim,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.ExtraLight,
                        maxLines = 1,
                    )
                    if (on) {
                        // Marks the header you are on as tappable: it opens the list of every category.
                        Icon(
                            TileIcons["chevron"], "all categories",
                            tint = accent,
                            modifier = Modifier.padding(start = 2.dp).size(20.dp).rotate(90f),
                        )
                    }
                }
                DropdownMenu(expanded = menuFor == page.id, onDismissRequest = { menuFor = null }) {
                    DropdownMenuItem(text = { Text("rename") }, onClick = { menuFor = null; onRename(page) })
                    DropdownMenuItem(text = { Text("delete") }, onClick = { menuFor = null; onDelete(page) })
                }
            }
        }
        // A last "+": a way to add your own category without first moving an app.
        item(key = "__add_category") {
            Text(
                text = "+",
                color = accent,
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraLight,
                modifier = Modifier
                    .clickable(onClick = onAdd)
                    .padding(horizontal = 6.dp)
                    .semantics { role = Role.Button; contentDescription = "new category" },
            )
        }
    }
}

/** "recently added", with the × that closes the block until something new is installed. */
@Composable
private fun RecentlyAddedHeader(accent: Color, onClose: () -> Unit) {
    val tokens = LocalColorTokens.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.weight(1f)) { SectionHeader("recently added", accent) }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(end = 8.dp).size(48.dp).clickable(onClick = onClose),
        ) {
            Icon(TileIcons["close"], "close recently added", tint = tokens.fg, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun ExpandRow(expanded: Boolean, onClick: () -> Unit) {
    val tokens = LocalColorTokens.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        Text(if (expanded) "collapse" else "expand", color = tokens.fg, fontSize = 15.sp)
        Spacer(Modifier.width(6.dp))
        Icon(
            TileIcons["chevron"],
            contentDescription = null,
            tint = tokens.fg,
            modifier = Modifier.size(14.dp).rotate(if (expanded) 270f else 90f),
        )
    }
}

/** The line under "recently added" and "recent". */
@Composable
private fun SectionLine() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 8.dp)
            .height(1.dp)
            .background(LocalColorTokens.current.fgDim),
    )
}

/** A non-clickable section label (e.g. "recent"), styled like a letter header. */
@Composable
private fun SectionHeader(text: String, accent: Color) {
    Text(
        text = text.lowercase(),
        color = accent,
        fontSize = 30.sp,
        fontWeight = FontWeight.ExtraLight,
        modifier = Modifier.padding(start = 18.dp, top = 14.dp, bottom = 4.dp),
    )
}

@Composable
private fun LetterHeader(
    letter: String,
    accent: Color,
    style: AppListStyle = AppListStyle.ICONS,
    onClick: () -> Unit,
) {
    if (style == AppListStyle.TILES) {
        // Windows Phone all-apps look: the letter sits in an outlined accent
        // square the same size as the app tiles below it.
        Box(
            modifier = Modifier
                .padding(start = 18.dp, top = 12.dp, bottom = 6.dp)
                .size(44.dp)
                .border(2.dp, accent)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = letter.lowercase(),
                color = accent,
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraLight,
            )
        }
        return
    }
    Text(
        text = letter.lowercase(),
        color = accent,
        fontSize = 30.sp,
        fontWeight = FontWeight.ExtraLight,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(start = 18.dp, top = 14.dp, bottom = 4.dp),
    )
}

@Composable
private fun AppRow(
    app: AppEntry,
    onTap: () -> Unit,
    onPin: () -> Unit,
    onUninstall: () -> Unit,
    onHide: () -> Unit,
    badgeCount: Int = 0,
    homeStyle: HomeStyle = HomeStyle.TILES,
    iconShape: IconShape = IconShape.ORIGINAL,
    themedIcons: Boolean = false,
    monochromeIconTint: MonochromeIconTint = MonochromeIconTint.ACCENT,
    appListStyle: AppListStyle = AppListStyle.ICONS,
    siblings: List<AppEntry> = emptyList(),
    pinnedActivityKeys: Set<String> = emptySet(),
    onPinSibling: (AppEntry) -> Unit = {},
    loadShortcuts: suspend (String) -> List<AppEntry> = { emptyList() },
    loadWidgets: suspend (String) -> List<android.appwidget.AppWidgetProviderInfo> = { emptyList() },
    onPinWidget: (android.appwidget.AppWidgetProviderInfo) -> Unit = {},
    // The gallery app's own menu offers the photo slideshow tile too (null = not offered).
    onPinSlideshow: (() -> Unit)? = null,
    // "move to category" (the category pivot): null = not offered.
    categoryMenu: CategoryMenu? = null,
    // A hub entry's other pins ("moon phase", "stocks"…), one "pin …" row each in the main menu.
    hubPins: List<HubEntries.HubPin> = emptyList(),
    // The rest of the hub's pins, under "more pins ›".
    hubMorePins: List<HubEntries.HubPin> = emptyList(),
    onPinHubItem: (String) -> Unit = {},
) {
    // Long-press opens a WP-style context menu: pin the app to Start, hide it
    // from the list, or uninstall it (the system uninstall dialog). A quick tap
    // still launches. The synthetic "personalize" entry only offers "pin to
    // start" (in case the user accidentally removed the real tile and wants it
    // back) — hide/uninstall don't map onto a non-installed entry.
    val isPseudo = app.packageName.isBlank()
    val grid = appListStyle == AppListStyle.GRID
    val twoCol = appListStyle == AppListStyle.TWO_COLUMNS
    // The grid shares the tiles style's square icons.
    val squareIcons = appListStyle != AppListStyle.ICONS
    val iconSize = if (grid) 52.dp else if (twoCol) 38.dp else 44.dp
    var menuOpen by remember { mutableStateOf(false) }
    var siblingsMenuOpen by remember { mutableStateOf(false) }
    var categoryMenuOpen by remember { mutableStateOf(false) }
    var widgetsMenuOpen by remember { mutableStateOf(false) }
    var hubPinsMenuOpen by remember { mutableStateOf(false) }
    // App shortcuts (e.g. a camera app's "selfie"/"video" quick actions) and
    // home-screen widgets are both real system calls per package, so unlike
    // [siblings] (already loaded for free from the in-memory catalogue) they're
    // only fetched lazily, once, on this row's own long-press — see
    // [AppListViewModel.shortcutsFor] / [AppListViewModel.widgetsFor].
    var shortcuts by remember(app.key) { mutableStateOf<List<AppEntry>>(emptyList()) }
    var widgets by remember(app.key) { mutableStateOf<List<android.appwidget.AppWidgetProviderInfo>>(emptyList()) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    // A package can expose more than one launcher activity (e.g. Amazon bundles
    // Fresh/Now/Pay as separate activities under one package) and/or app
    // shortcuts — combined here (itself included), so >1 means there's
    // genuinely something else to offer in the "more from this app" submenu.
    // [shortcuts] resolves asynchronously, so this can go from false to true a
    // beat after the menu opens — the menu item just fades in, not jarring.
    val allSiblings = remember(siblings, shortcuts) { (siblings + shortcuts).distinctBy { it.key } }
    val hasSiblings = allSiblings.size > 1
    // The icon's window bounds (kept off state: it changes on every scroll frame), so a launched app grows from it.
    val iconBounds = remember { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1) }
    val rowColor = LocalColorTokens.current.bg.toArgb()
    val launchTap = {
        iconBounds[0]?.takeIf { it.isAttached }?.boundsInRoot()?.let {
            com.tileshell.core.data.LaunchOrigin.set(it.left, it.top, it.right, it.bottom, rowColor, 8f)
        }
        onTap()
    }
    Box {
        val cellModifier = Modifier
                .fillMaxWidth()
                .tapOrLongPress(
                    onTap = launchTap,
                    onLongPress = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        menuOpen = true
                        if (!isPseudo) {
                            scope.launch { shortcuts = loadShortcuts(app.packageName) }
                            scope.launch { widgets = loadWidgets(app.packageName) }
                        } else {
                            // A hub entry: TileShell's own widgets that belong to this hub.
                            val classes = HubEntries.idOf(app)?.let(HubEntries::widgetClassesFor).orEmpty()
                            if (classes.isNotEmpty()) {
                                scope.launch {
                                    widgets = loadWidgets(context.packageName).filter { p ->
                                        classes.any { p.provider.className.endsWith(".$it") }
                                    }.sortedBy { p -> classes.indexOfFirst { p.provider.className.endsWith(".$it") } }
                                }
                            }
                        }
                    },
                )
                // TalkBack: launch on activate, with pin / hide / uninstall as
                // custom actions (the sighted long-press menu isn't reachable
                // otherwise).
                .clearAndSetSemantics {
                    contentDescription = if (badgeCount > 0) {
                        "${app.label}, $badgeCount notifications"
                    } else {
                        app.label
                    }
                    role = Role.Button
                    onClick(label = "launch") { launchTap(); true }
                    customActions = if (isPseudo) {
                        listOf(CustomAccessibilityAction("pin to start") { onPin(); true })
                    } else {
                        listOfNotNull(
                            CustomAccessibilityAction("pin to start") { onPin(); true },
                            if (categoryMenu != null) CustomAccessibilityAction("move to category") { categoryMenuOpen = true; true } else null,
                            CustomAccessibilityAction("hide") { onHide(); true },
                            CustomAccessibilityAction("uninstall") { onUninstall(); true },
                        )
                    }
                }
        val iconBox: @Composable () -> Unit = {
            Box(
                modifier = Modifier.size(iconSize).onGloballyPositioned { iconBounds[0] = it },
                contentAlignment = Alignment.Center,
            ) {
                val icon = if (isPseudo) null else rememberMaskableAppIcon(app.packageName, app.activityName)
                val hubGlyph = HubEntries.iconKeyOf(app)
                val hubColor = HubEntries.colorIdOf(app)
                if (hubGlyph != null && hubColor != null) {
                    // A hub: its glyph on a plate in its Start tile's colour (square in the tiles style).
                    HubPlate(
                        glyphKey = hubGlyph,
                        colorId = hubColor,
                        size = if (squareIcons) iconSize else 40.dp,
                        square = squareIcons,
                        homeStyle = homeStyle,
                        shape = iconShape,
                    )
                } else if (isPseudo) {
                    Icon(
                        TileIcons[HubEntries.iconKeyOf(app) ?: "settings"], null,
                        tint = LocalColorTokens.current.fg,
                        modifier = Modifier.size(28.dp),
                    )
                } else if (icon != null) {
                    if (squareIcons) {
                        // The prototype's `.app-tile` as a square 44dp tile: the app's own icon, uncut and in its own
                        // colours, on a plate of the colour around its picture (white for most of Google's) — not a
                        // monochrome or accent-coloured glyph.
                        SquareOriginalIcon(loaded = icon, size = iconSize)
                    } else {
                        MaskedAppIcon(
                            loaded = icon,
                            homeStyle = homeStyle,
                            shape = iconShape,
                            size = 40.dp,
                            themedIcons = themedIcons,
                            monochromeIconTint = monochromeIconTint,
                        )
                    }
                } else {
                    // No real icon: the monoline glyph on the list background (no square).
                    Icon(
                        TileIcons["app"], null,
                        tint = LocalColorTokens.current.fg,
                        modifier = Modifier.size(28.dp),
                    )
                }
                if (badgeCount > 0) {
                    // A pending notification on an app not pinned to Start has no
                    // tile to badge, so it gets one here instead (mirrors the Start
                    // tile's NotificationBadge).
                    val tokens = LocalColorTokens.current
                    val look = com.tileshell.core.design.countBadgeLook(tokens.bg, tokens.fg, 2.dp)
                    // Windows Phone badge, in both list styles: an outlined circle straddling the icon's
                    // top-right corner, number in the foreground colour (tinted glass with the tinted tile style).
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 9.dp, y = (-9).dp)
                            .size(22.dp)
                            .then(look.surface),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (badgeCount > 9) "9+" else badgeCount.toString(),
                            color = look.fg,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
        if (grid) {
            Column(
                modifier = cellModifier.padding(horizontal = 2.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                iconBox()
                Spacer(Modifier.height(5.dp))
                Text(
                    app.label.lowercase(),
                    color = LocalColorTokens.current.fg,
                    fontSize = 11.sp,
                    maxLines = 2,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    lineHeight = 13.sp,
                )
            }
        } else if (twoCol) {
            Row(
                // GridRow adds 6dp on each side; 12dp more at the start puts the first column's icon
                // at the same 18dp as the letter header's square.
                modifier = cellModifier.padding(start = 12.dp, end = 6.dp, top = 3.dp, bottom = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                iconBox()
                Spacer(Modifier.width(9.dp))
                Text(
                    app.label.lowercase(),
                    color = LocalColorTokens.current.fg,
                    fontSize = 14.sp,
                    maxLines = 2,
                    lineHeight = 16.sp,
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            Row(
                modifier = cellModifier.padding(horizontal = 18.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                iconBox()
                Spacer(Modifier.width(14.dp))
                Text(app.label, color = LocalColorTokens.current.fg, fontSize = 17.sp)
            }
        }

        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text("pin to start") },
                onClick = { menuOpen = false; onPin() },
            )
            // The hub's other pins sit in this menu itself, one row each (no submenu).
            hubPins.forEach { pin ->
                DropdownMenuItem(
                    text = { Text("pin ${pin.label}") },
                    onClick = { menuOpen = false; onPinHubItem(pin.id) },
                )
            }
            if (hubMorePins.isNotEmpty()) {
                DropdownMenuItem(
                    text = { Text("more pins ›") },
                    onClick = { menuOpen = false; hubPinsMenuOpen = true },
                )
            }
            if (onPinSlideshow != null) {
                DropdownMenuItem(
                    text = { Text("pin photo slideshow") },
                    onClick = { menuOpen = false; onPinSlideshow() },
                )
            }
            if (categoryMenu != null) {
                DropdownMenuItem(
                    text = { Text("move to category") },
                    onClick = { menuOpen = false; categoryMenuOpen = true },
                )
            }
            if (hasSiblings) {
                DropdownMenuItem(
                    text = { Text("more from this app") },
                    onClick = { menuOpen = false; siblingsMenuOpen = true },
                )
            }
            if (widgets.isNotEmpty()) {
                DropdownMenuItem(
                    text = { Text("widgets") },
                    onClick = { menuOpen = false; widgetsMenuOpen = true },
                )
            }
            if (!isPseudo) {
                DropdownMenuItem(
                    text = { Text("hide") },
                    onClick = { menuOpen = false; onHide() },
                )
                DropdownMenuItem(
                    text = { Text("uninstall") },
                    onClick = { menuOpen = false; onUninstall() },
                )
            }
        }

        DropdownMenu(expanded = hubPinsMenuOpen, onDismissRequest = { hubPinsMenuOpen = false }) {
            hubMorePins.forEach { pin ->
                DropdownMenuItem(
                    text = { Text("pin ${pin.label}") },
                    onClick = { hubPinsMenuOpen = false; onPinHubItem(pin.id) },
                )
            }
        }

        if (categoryMenu != null) {
            DropdownMenu(expanded = categoryMenuOpen, onDismissRequest = { categoryMenuOpen = false }) {
                categoryMenu.targets.forEach { target ->
                    DropdownMenuItem(
                        text = { Text(target.label) },
                        trailingIcon = if (target.id == categoryMenu.currentId) {
                            { Icon(TileIcons["check"], null, tint = LocalAccent.current, modifier = Modifier.size(16.dp)) }
                        } else {
                            null
                        },
                        onClick = { categoryMenuOpen = false; categoryMenu.onPick(target.id) },
                    )
                }
                DropdownMenuItem(
                    text = { Text("new category…") },
                    onClick = { categoryMenuOpen = false; categoryMenu.onNew() },
                )
                if (categoryMenu.moved) {
                    DropdownMenuItem(
                        text = { Text("automatic") },
                        onClick = { categoryMenuOpen = false; categoryMenu.onPick(null) },
                    )
                }
            }
        }

        // "more from this app": every launcher activity sharing this row's
        // package (itself included), each independently pinnable — see
        // [hasSiblings]. A checkmark marks whichever are already on Start.
        DropdownMenu(expanded = siblingsMenuOpen, onDismissRequest = { siblingsMenuOpen = false }) {
            allSiblings.forEach { sibling ->
                val pinned = "${sibling.packageName}/${sibling.activityName}" in pinnedActivityKeys
                DropdownMenuItem(
                    text = { Text(sibling.label) },
                    leadingIcon = {
                        val siblingIcon = rememberMaskableAppIcon(sibling.packageName, sibling.activityName)
                        if (siblingIcon != null) {
                            MaskedAppIcon(
                                loaded = siblingIcon,
                                homeStyle = homeStyle,
                                shape = iconShape,
                                size = 24.dp,
                                themedIcons = themedIcons,
                                monochromeIconTint = monochromeIconTint,
                            )
                        } else {
                            Icon(TileIcons["app"], null, tint = LocalColorTokens.current.fg, modifier = Modifier.size(18.dp))
                        }
                    },
                    trailingIcon = if (pinned) {
                        { Icon(TileIcons["check"], null, tint = LocalAccent.current, modifier = Modifier.size(16.dp)) }
                    } else {
                        null
                    },
                    onClick = { siblingsMenuOpen = false; onPinSibling(sibling) },
                )
            }
        }

        // "widgets": every home-screen widget this package provides, picked
        // straight from the row instead of hunting for the app in the glance
        // page's own (system-wide) widget picker — selecting one pins it to
        // glance via [onPinWidget] (handled by StartScreen; see AppListViewModel
        // .widgetsFor's doc comment for why the actual bind happens elsewhere).
        DropdownMenu(expanded = widgetsMenuOpen, onDismissRequest = { widgetsMenuOpen = false }) {
            widgets.forEach { provider ->
                DropdownMenuItem(
                    text = { Text(provider.loadLabel(context.packageManager)) },
                    leadingIcon = {
                        val preview = remember(provider) {
                            runCatching { provider.loadPreviewImage(context, 0) ?: provider.loadIcon(context, 0) }
                                .getOrNull()?.toBitmapOrNull()
                        }
                        Box(modifier = Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                            if (preview != null) {
                                Image(
                                    bitmap = preview.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Icon(TileIcons["app"], null, tint = LocalColorTokens.current.fg, modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    onClick = { widgetsMenuOpen = false; onPinWidget(provider) },
                )
            }
        }
    }
}

/** Renders a [Drawable] (widget preview/icon) to a bitmap for Compose — same
 *  small helper `:feature:start`'s own `WidgetPicker` uses for the identical
 *  purpose (`WidgetSlot.kt`'s private `toBitmapOrNull`), duplicated here since
 *  `:feature:applist` has no dependency path to reach that file. */
private fun Drawable.toBitmapOrNull(): Bitmap? = runCatching {
    if (this is BitmapDrawable && bitmap != null) return bitmap
    val w = intrinsicWidth.coerceIn(1, 1024)
    val h = intrinsicHeight.coerceIn(1, 1024)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    setBounds(0, 0, w, h)
    draw(canvas)
    bmp
}.getOrNull()

/**
 * Launches the system uninstall dialog for [packageName] (the user confirms in the
 * platform UI). Uses `ACTION_DELETE` with a `package:` URI — the canonical, reliably
 * supported way to ask the system PackageInstaller to uninstall; the installer is
 * declared visible in the manifest `<queries>` so it resolves under Android 11+
 * package-visibility. Only on an outright failure does it fall back to the
 * deprecated `ACTION_UNINSTALL_PACKAGE`. The catalog updates live on removal via the
 * existing package-change observer.
 */
private fun uninstallApp(context: Context, packageName: String) {
    val uri = Uri.fromParts("package", packageName, null)
    val delete = Intent(Intent.ACTION_DELETE, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (runCatching { context.startActivity(delete) }.isSuccess) return

    @Suppress("DEPRECATION")
    val uninstall = Intent(Intent.ACTION_UNINSTALL_PACKAGE, uri)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (runCatching { context.startActivity(uninstall) }.isSuccess) return

    Toast.makeText(context, "couldn't open uninstall", Toast.LENGTH_SHORT).show()
}

/**
 * Full-screen jump board: 4 columns of "#" + a–z. Letters present in the list
 * are accent tiles that scroll to their section; absent ones are dimmed and
 * dismiss the grid on tap (prototype `.jt.has` / `.jt.off`).
 */
@Composable
private fun JumpGrid(
    present: Set<String>,
    accent: Color,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val cols = 4
    val rows = (JUMP_LETTERS.size + cols - 1) / cols
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(LocalColorTokens.current.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .displayCutoutPadding(),
        contentAlignment = Alignment.Center,
    ) {
        // On compact screens (small portrait phones, landscape half-panel) shrink the
        // gap and inset so cells don't become so small the minimum font-size clamp
        // causes the letter to overflow its tile.
        val isCompact = minOf(maxWidth, maxHeight) < 320.dp
        val gap = if (isCompact) 4.dp else 8.dp
        val inset = if (isCompact) 8.dp else 18.dp
        // Subtract the inset from both axes before computing cell size; the
        // BoxWithConstraints centring then naturally leaves ~inset on each side.
        val availW = maxWidth - inset * 2
        val availH = maxHeight - inset * 2
        val cellW = (availW - gap * (cols - 1)) / cols
        val cellH = (availH - gap * (rows - 1)) / rows
        val cell = minOf(cellW, cellH).coerceAtLeast(0.dp)
        // Allow font to scale down to 8 sp on tiny cells (12 sp floor could exceed
        // the available text area when cells are ~15 dp on a compact landscape panel).
        val fontSize = (cell.value * 0.42f).coerceIn(8f, 26f).sp
        val pad = (cell.value * 0.16f).coerceIn(2f, 8f).dp
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            JUMP_LETTERS.chunked(cols).forEach { rowLetters ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    rowLetters.forEach { letter ->
                        val key = letter.uppercase() // "#" stays "#"
                        val has = key in present
                        Box(
                            modifier = Modifier
                                .size(cell)
                                .background(if (has) accent else Color.Transparent)
                                .clickable { if (has) onPick(key) else onDismiss() }
                                .padding(pad),
                            contentAlignment = Alignment.BottomStart,
                        ) {
                            Text(
                                text = letter,
                                color = if (has) Glass.faceTextColor(useDarkText = isLightBackground(accent)) else LocalColorTokens.current.fgDim.copy(alpha = 0.3f),
                                fontSize = fontSize,
                                fontWeight = FontWeight.ExtraLight,
                            )
                        }
                    }
                    // Pad the final short row so cells keep their column width.
                    repeat(cols - rowLetters.size) { Spacer(Modifier.size(cell)) }
                }
            }
        }
    }
}

/**
 * How long a press on an app row has to be held before its pin/hide/uninstall menu
 * opens. Deliberately **longer** than the prototype's 450 ms app-list value (and than
 * the 430 ms used for Start tiles): at 450 ms the menu fired too readily on an
 * ordinary tap-and-linger, so a hold that was meant to launch an app opened the menu
 * instead — user-reported on hardware. A tile only has to compete with the grid's own
 * gestures, but an app row is in a long scrolling list that people rest a finger on
 * while reading, so it needs a more deliberate hold. See DECISIONS.
 */
private const val APP_LIST_LONG_PRESS_MS = 700L

/**
 * Tap-to-launch plus an [APP_LIST_LONG_PRESS_MS] long-press that cancels if the
 * finger moves more than 7 px (CLAUDE.md normative; prototype `screens.js` app-list
 * pin). Does not consume the down, so vertical list scrolling still wins on a drag.
 */
private fun Modifier.tapOrLongPress(onTap: () -> Unit, onLongPress: () -> Unit): Modifier =
    pointerInput(onTap, onLongPress) {
        val slop = 7.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            // true = released early (tap), false = moved past slop (cancel),
            // null = the hold elapsed still pressed (long-press fired).
            val outcome = withTimeoutOrNull(APP_LIST_LONG_PRESS_MS) {
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id }
                    if (change == null || !change.pressed) return@withTimeoutOrNull true
                    if ((change.position - down.position).getDistance() > slop) {
                        return@withTimeoutOrNull false
                    }
                }
                @Suppress("UNREACHABLE_CODE") false
            }
            when (outcome) {
                null -> {
                    onLongPress()
                    waitForUpOrCancellation() // swallow the rest of the press
                }
                true -> onTap()
                false -> Unit // dragged → leave it to the scroll container
            }
        }
    }

