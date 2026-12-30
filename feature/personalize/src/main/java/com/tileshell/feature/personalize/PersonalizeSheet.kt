package com.tileshell.feature.personalize

import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import com.tileshell.core.design.HubFilter
import com.tileshell.core.design.hubBackground
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.tileshell.core.design.HubAppBarAction
import com.tileshell.core.design.ColorTokens
import com.tileshell.feature.system.QuickSettingsTile
import com.tileshell.core.design.HubAppBar
import android.content.ComponentName
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import com.tileshell.core.design.Glass
import com.tileshell.core.design.SquircleShape
import com.tileshell.core.design.isLightBackground
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.tileshell.core.data.settings.FontStyle
import com.tileshell.core.data.settings.LiveRefreshRate
import com.tileshell.core.data.settings.resolveMs
import com.tileshell.core.data.settings.TileColorSource
import com.tileshell.core.data.settings.TileFill
import com.tileshell.core.data.settings.AppListStyle
import com.tileshell.core.data.settings.HomeStyle
import com.tileshell.core.data.settings.IconShape
import com.tileshell.core.data.settings.MonochromeIconTint
import com.tileshell.core.data.settings.TilePackMode
import com.tileshell.core.design.SheetStage
import com.tileshell.core.design.TileAccents
import com.tileshell.core.design.TileIcons
import com.tileshell.core.design.WallpaperGradient
import com.tileshell.core.design.Wallpapers
import com.tileshell.core.design.Wallpapers.NONE_ID
import com.tileshell.core.design.colorTokens
import com.tileshell.core.design.wallpaperBackground
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * The personalize bottom sheet (FR-7): a slide-up panel over a fading scrim with
 * a grip, a lowercase "personalize" title and the full prototype `buildSettings`
 * groups — dark/light/auto segmented toggle, 14 accent swatches, transparent-tiles +
 * blur-wallpaper toggles, a tile-transparency slider, the wallpaper row (custom
 * photo + 6 bundled gradients) and a reset-start-layout action. Stateless — it
 * renders the passed values and reports changes via the callbacks, so the host
 * persists them and feeds the new values straight back, re-skinning live.
 */
/**
 * One of the device's own settings in the "device" group of the system list; [onClick] opens or
 * switches it, [onHold] (a long press) opens its Android screen. With [on] the
 * row has an on / off switch; with [level] (0..1) it is a slider that calls [onLevel];
 * with [choices] it is a list box of them, [value] the current one, that calls [onChoose].
 */
class PhoneSetting(
    val id: String,
    val title: String,
    val value: String,
    val level: Float? = null,
    val onLevel: (Float) -> Unit = {},
    val on: Boolean? = null,
    val onHold: (() -> Unit)? = null,
    val choices: List<String> = emptyList(),
    val onChoose: (Int) -> Unit = {},
    val onClick: () -> Unit = {},
)

/** A subscribed news feed shown in the feeds-management list (framework-free). */
data class FeedSourceItem(val url: String, val name: String, val category: String, val enabled: Boolean)

/** The five mutually-exclusive kinds of Start wallpaper, for the type selector below. */
private enum class WallpaperType { NONE, PHOTO, SLIDESHOW, BING, STOCK }

/**
 * Which [WallpaperType] is currently active, derived from the existing persisted
 * flags (there's no separate stored "type" — it's implied by which of these is
 * set, same priority order the data layer already enforces as mutually exclusive).
 */
private fun currentWallpaperType(
    wallpaperId: String,
    customWallpaper: Boolean,
    bingWallpaper: Boolean,
    wallpaperSlideshowEnabled: Boolean,
): WallpaperType = when {
    bingWallpaper -> WallpaperType.BING
    wallpaperSlideshowEnabled -> WallpaperType.SLIDESHOW
    customWallpaper -> WallpaperType.PHOTO
    wallpaperId != NONE_ID -> WallpaperType.STOCK
    else -> WallpaperType.NONE
}

/**
 * The three mutually-exclusive tile-background styles, selected the same way as
 * [WallpaperType] above — a segmented row, picking one applies it immediately.
 */
/** Swatches per row in the stock-wallpaper picker grid. */
private const val WALLPAPER_GRID_COLUMNS = 3

private enum class TileBackgroundStyle { NONE, TRANSPARENT, BEHIND_TILES, BORDERLESS, TINTED }

/** Which [TileBackgroundStyle] is active, derived from the same three mutually exclusive flags. */
private fun currentTileBackgroundStyle(
    glass: Boolean,
    tiledWallpaper: Boolean,
    borderlessTiles: Boolean,
    tintedTiles: Boolean = false,
): TileBackgroundStyle = when {
    tintedTiles -> TileBackgroundStyle.TINTED
    tiledWallpaper -> TileBackgroundStyle.BEHIND_TILES
    glass -> TileBackgroundStyle.TRANSPARENT
    borderlessTiles -> TileBackgroundStyle.BORDERLESS
    else -> TileBackgroundStyle.NONE
}

@Composable
fun PersonalizeSheet(
    visible: Boolean,
    // True from opening personalize until it is closed, including while one
    // of its sub-screens (backup, about…) hides it; while true the panorama
    // comes back on the section it was left on.
    sessionOpen: Boolean = visible,
    dark: Boolean,
    accentId: String,
    glass: Boolean,
    transparency: Float,
    blur: Boolean,
    wallpaperId: String,
    customWallpaper: Boolean,
    bingWallpaper: Boolean,
    onBingWallpaperChange: (Boolean) -> Unit,
    onBingHistory: () -> Unit,
    // The custom wallpaper is a Bing image someone picked (not daily mode).
    bingPicked: Boolean = false,
    // The recent Bing images, inline, for bing's "select" choice.
    bingRecentImages: @Composable () -> Unit = {},
    // Fetches today's Bing image again (bing "daily").
    onRefreshBing: () -> Unit = {},
    // The wallpaper is a photo picked as "photo" (not a slide or Bing image).
    photoWallpaper: Boolean? = null,
    // Choosing "photo": brings back the last photo set, else opens the picker.
    onSelectPhotoType: (() -> Unit)? = null,
    /** "bing" tapped: brings back the day picked before, else turns daily on. */
    onSelectBingType: (() -> Unit)? = null,
    // The current photo wallpaper, previewed under "photo", and its framing.
    customWallpaperUri: String? = null,
    wallpaperAlignX: Float = 0.5f,
    wallpaperAlignY: Float = 0.5f,
    onAdjustWallpaper: () -> Unit,
    wallpaperSlideshowEnabled: Boolean,
    onWallpaperSlideshowChange: (Boolean) -> Unit,
    wallpaperSlideshowIntervalMin: Int,
    onWallpaperSlideshowIntervalChange: (Int) -> Unit,
    wallpaperSyncTarget: com.tileshell.core.data.settings.WallpaperSyncTarget =
        com.tileshell.core.data.settings.WallpaperSyncTarget.NONE,
    onWallpaperSyncTargetChange: (com.tileshell.core.data.settings.WallpaperSyncTarget) -> Unit = {},
    wallpaperSlideshowUris: List<String>,
    onPickWallpaperSlideshowPhotos: () -> Unit,
    onClearWallpaperSlideshowPhotos: () -> Unit,
    onRemoveWallpaperSlideshowPhoto: (String) -> Unit,
    tiledWallpaper: Boolean,
    onTiledWallpaperChange: (Boolean) -> Unit,
    borderlessTiles: Boolean,
    onBorderlessTilesChange: (Boolean) -> Unit,
    tintedTiles: Boolean = false,
    onTintedTilesChange: (Boolean) -> Unit = {},
    tintStrength: Float = 0.5f,
    onTintStrengthChange: (Float) -> Unit = {},
    glassColor: com.tileshell.core.data.settings.GlassColor = com.tileshell.core.data.settings.GlassColor.TILE,
    onGlassColorChange: (com.tileshell.core.data.settings.GlassColor) -> Unit = {},
    tileOutline: Boolean,
    onTileOutlineChange: (Boolean) -> Unit,
    feedEnabled: Boolean,
    onFeedEnabledChange: (Boolean) -> Unit,
    feedNoBackground: Boolean,
    onFeedNoBackgroundChange: (Boolean) -> Unit,
    userName: String,
    onUserNameChange: (String) -> Unit,
    onSystemSettings: () -> Unit,
    followSystemTheme: Boolean,
    onFollowSystemThemeChange: (Boolean) -> Unit,
    onThemeChange: (dark: Boolean) -> Unit,
    onAccentChange: (id: String) -> Unit,
    onGlassChange: (Boolean) -> Unit,
    onTransparencyChange: (Float) -> Unit,
    onBlurChange: (Boolean) -> Unit,
    onWallpaperChange: (id: String) -> Unit,
    // Switching to the "stock" type tab defaults to the first gradient just
    // so the section isn't blank — a plain apply, never the "which real
    // screen(s) should this go to" chooser [onWallpaperChange] triggers,
    // since the user hasn't deliberately picked a specific wallpaper yet.
    onSelectStockWallpaperType: () -> Unit,
    onPickCustomWallpaper: () -> Unit,
    onClearWallpaper: () -> Unit,
    onResetTileStyle: () -> Unit,
    photoUris: List<String>,
    onPickPhotos: () -> Unit,
    /** "pin a photos tile": the slideshow of these photos as a Start tile. */
    onPinPhotosTile: () -> Unit = {},
    isDefaultLauncher: Boolean,
    onSetDefaultLauncher: () -> Unit,
    cornerRadius: Float,
    onCornerRadiusChange: (Float) -> Unit,
    tileGap: Float,
    onTileGapChange: (Float) -> Unit,
    tileColorSource: TileColorSource,
    onTileColorSourceChange: (TileColorSource) -> Unit,
    // Live preview swatch for the "wallpaper" tile-colour-source pill — the same
    // wallpaper-derived accent the feed/glance page and Quick Panel already show,
    // so the user can see the actual colour before switching to it.
    wallpaperAccentPreview: Color,
    tileFill: TileFill,
    onTileFillChange: (TileFill) -> Unit,
    fontStyle: FontStyle,
    onFontStyleChange: (FontStyle) -> Unit,
    columns: Int,
    onColumnsChange: (Int) -> Unit,
    tilePackMode: TilePackMode,
    onTilePackModeChange: (TilePackMode) -> Unit,
    homeStyle: HomeStyle,
    onHomeStyleChange: (HomeStyle) -> Unit,
    iconShape: IconShape,
    onIconShapeChange: (IconShape) -> Unit,
    themedIcons: Boolean,
    onThemedIconsChange: (Boolean) -> Unit,
    iconStyle: com.tileshell.core.data.settings.IconStyle = com.tileshell.core.data.settings.IconStyle.SOLID,
    onIconStyleChange: (com.tileshell.core.data.settings.IconStyle) -> Unit = {},
    monochromeIconTint: MonochromeIconTint,
    onMonochromeIconTintChange: (MonochromeIconTint) -> Unit,
    appListStyle: AppListStyle,
    onAppListStyleChange: (AppListStyle) -> Unit,
    appListPivot: Boolean = false,
    onAppListPivotChange: (Boolean) -> Unit = {},
    lockLayout: Boolean,
    onLockLayoutChange: (Boolean) -> Unit,
    onEditStart: () -> Unit,
    hideStatusBar: Boolean,
    onHideStatusBarChange: (Boolean) -> Unit,
    doubleTapLock: Boolean = false,
    onDoubleTapLockChange: (Boolean) -> Unit = {},
    tileDepth: com.tileshell.core.data.settings.TileDepth = com.tileshell.core.data.settings.TileDepth.TILT,
    onTileDepthChange: (com.tileshell.core.data.settings.TileDepth) -> Unit = {},
    peoplePhotoFlip: Boolean = true,
    onPeoplePhotoFlipChange: (Boolean) -> Unit = {},
    unitSystem: com.tileshell.core.data.settings.UnitSystem = com.tileshell.core.data.settings.UnitSystem.AUTO,
    onUnitSystemChange: (com.tileshell.core.data.settings.UnitSystem) -> Unit = {},
    hubsFollowTiles: Boolean = true,
    hubBackground: com.tileshell.core.data.settings.HubBackground = com.tileshell.core.data.settings.HubBackground.PLAIN,
    onHubBackgroundChange: (com.tileshell.core.data.settings.HubBackground) -> Unit = {},
    hubBlur: Boolean = false,
    onHubBlurChange: (Boolean) -> Unit = {},
    onHubsFollowTilesChange: (Boolean) -> Unit = {},
    /** How many Start pages there are; the photo's landscape / portrait choice shows with 2 or more. */
    startPageCount: Int = 1,
    wallpaperSpanPages: Boolean = false,
    onWallpaperSpanPagesChange: (Boolean) -> Unit = {},
    onClearPhotos: () -> Unit,
    onRemovePhoto: (String) -> Unit,
    /** Master on/off switch for live-tile flipping/updates. */
    liveTilesEnabled: Boolean,
    onLiveTilesEnabledChange: (Boolean) -> Unit,
    /** How often stock/commodity/sports tiles re-poll — a battery/data tradeoff, default matches the original hardcoded cadence. */
    weatherRefreshRate: LiveRefreshRate,
    onWeatherRefreshRateChange: (LiveRefreshRate) -> Unit,
    newsRefreshRate: LiveRefreshRate,
    onNewsRefreshRateChange: (LiveRefreshRate) -> Unit,
    stockRefreshRate: LiveRefreshRate,
    onStockRefreshRateChange: (LiveRefreshRate) -> Unit,
    commodityRefreshRate: LiveRefreshRate,
    onCommodityRefreshRateChange: (LiveRefreshRate) -> Unit,
    sportsRefreshRate: LiveRefreshRate,
    onSportsRefreshRateChange: (LiveRefreshRate) -> Unit,
    /** Badges & live mail — grouped with live tiles, since it feeds their content. */
    notificationsEnabled: Boolean,
    onNotificationAccess: () -> Unit,
    batteryOptimizationExempt: Boolean,
    batteryGuidanceNote: String,
    onBatteryExemption: () -> Unit,
    onAbout: () -> Unit,
    onPersonalizeGuide: () -> Unit,
    // The first time this sheet is opened: the guide button in the bottom bar is highlighted instead of the guide opening by itself.
    highlightGuide: Boolean = false,
    onFolders: () -> Unit,
    onHiddenApps: () -> Unit,
    edgeStripEnabled: Boolean,
    onEdgeStrip: () -> Unit,
    onOpenBackup: (BackupSection) -> Unit,
    /** Opens the contacts/calendar/location/physical-activity permissions sub-sheet. */
    onPermissions: () -> Unit,
    /** Opens the news-region picker sub-sheet. */
    onNewsRegion: () -> Unit,
    /** Total selectable news regions (static descriptive count, not a live selection count). */
    newsRegionCount: Int,
    onDismiss: () -> Unit,
    // The device's own settings, read by the host (they need the quick panel's readers).
    phoneSettings: @Composable () -> List<PhoneSetting> = { emptyList() },
    // In landscape the launcher splits into a feed (left) + Start (right) panel;
    // the sheet then docks to the right half over Start instead of full width.
    rightHalf: Boolean = false,
    modifier: Modifier = Modifier,
) {
    // Slide/fade progress (prototype .sheet transition: .3s cubic-bezier).
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(300, easing = CubicBezierEasing(0.22f, 0.61f, 0.36f, 1f)),
        label = "sheetProgress",
    )
    if (!sessionOpen) {
        PersonalizeSectionMemory.open = null
    }
    if (!visible && progress == 0f) return

    val tokens = colorTokens(dark)
    // The sheet's own chrome (selected pills, sliders, highlights) must match
    // whichever accent tiles themselves are actually using — when the user has
    // picked "wallpaper" as the tile colour source, that's the wallpaper-
    // derived colour (wallpaperAccentPreview, already resolved with the same
    // no-wallpaper fallback Start/feed/Quick Panel use), not the plain global
    // accentId. Real bug, user-reported: "wallpaper based accent color not
    // used in personalisation screen."
    val accent = if (tileColorSource == TileColorSource.WALLPAPER_ACCENT) {
        wallpaperAccentPreview
    } else {
        TileAccents.forId(accentId)
    }
    var showResetTileStyleConfirm by remember { mutableStateOf(false) }
    var showLiveTilesPermissionPrompt by remember { mutableStateOf(false) }
    // "live data refresh" opens as its own screen on top of the sheet.
    var liveRefreshOpen by remember { mutableStateOf(false) }
    // Settings search: its own screen on top of the sheet.
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    // A result on the panorama, waiting to be scrolled to and lit.
    var searchTarget by remember { mutableStateOf<SettingDestination.Page?>(null) }
    val spotlight = remember { SettingSpotlight() }
    var openPage by remember { mutableStateOf(PersonalizeSectionMemory.open) }
    var tilesLayout by remember { mutableStateOf(false) }
    fun show(page: SettingsPage?) {
        openPage = page
        PersonalizeSectionMemory.open = page
    }
    if (!sessionOpen) searchOpen = false

    // Android back / back-gesture closes the sheet. When a sub-sheet (about,
    // folders, bing history) is open on top, its own handler — registered later —
    // takes the back press first, so this closes personalize only once they're gone.
    BackHandler(enabled = visible) { onDismiss() }
    // Back leaves an open page for the list.
    fun backFromPage() = show(openPage?.parent())
    BackHandler(enabled = visible && openPage != null) { backFromPage() }
    // Registered after the sheet's own handler, so it takes back first.
    BackHandler(enabled = visible && liveRefreshOpen) { liveRefreshOpen = false }
    // Back clears the search first, then closes it.
    BackHandler(enabled = visible && searchOpen) {
        if (searchQuery.isNotEmpty()) searchQuery = "" else searchOpen = false
    }

    if (showResetTileStyleConfirm) {
        AlertDialog(
            onDismissRequest = { showResetTileStyleConfirm = false },
            title = { Text("reset tile style?") },
            text = { Text("this resets corners, spacing, columns, fill, colour & font to their defaults.") },
            confirmButton = {
                TextButton(onClick = {
                    onResetTileStyle()
                    showResetTileStyleConfirm = false
                }) { Text("reset") }
            },
            dismissButton = {
                TextButton(onClick = { showResetTileStyleConfirm = false }) { Text("cancel") }
            },
        )
    }

    if (showLiveTilesPermissionPrompt) {
        AlertDialog(
            onDismissRequest = { showLiveTilesPermissionPrompt = false },
            title = { Text("allow live tile updates?") },
            text = {
                Text(
                    "live tiles show badges and mail/message previews using two permissions:\n\n" +
                        "• notification access — reads which apps have pending notifications\n" +
                        "• background activity — keeps updates flowing when the screen is off\n\n" +
                        "you can grant these now, or skip and enable them later from personalize.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showLiveTilesPermissionPrompt = false
                    onNotificationAccess()
                }) { Text("continue") }
            },
            dismissButton = {
                TextButton(onClick = { showLiveTilesPermissionPrompt = false }) { Text("not now") }
            },
        )
    }

    LaunchedEffect(searchTarget) {
        val target = searchTarget ?: return@LaunchedEffect
        if (target.page == SettingsPage.TILES) tilesLayout = tilesShowsLayout(target.row ?: target.group)
        show(target.page)
        spotlight.reveal(target)
        searchTarget = null
    }
    // Read only while personalize is up: each reader keeps a system listener.
    val phone = if (sessionOpen) phoneSettings() else emptyList()
    val context = LocalContext.current
    val deviceRows = phone.map { SettingsRow(it.title, it.value, it.level, it.onLevel, it.on, it.onHold, it.choices, it.onChoose, onClick = it.onClick) }
    val openSearch = {
        searchQuery = ""
        searchOpen = true
    }
    fun openResult(entry: SettingEntry) {
        searchOpen = false
        when (val d = entry.destination) {
            is SettingDestination.Page -> searchTarget = d
            is SettingDestination.Device -> searchTarget =
                SettingDestination.Page(SettingsPage.DEVICE, phone.firstOrNull { it.id == d.id }?.title ?: "device")
            is SettingDestination.Screen -> when (d.screen) {
                SettingScreen.REFRESH_RATES -> liveRefreshOpen = true
                SettingScreen.FOLDERS -> onFolders()
                SettingScreen.DOCK -> onEdgeStrip()
                SettingScreen.NEWS_REGION -> onNewsRegion()
                SettingScreen.PERMISSIONS -> onPermissions()
                SettingScreen.HIDDEN_APPS -> onHiddenApps()
                SettingScreen.SNAPSHOTS -> onOpenBackup(BackupSection.SNAPSHOTS)
                SettingScreen.BACKUP_FILE -> onOpenBackup(BackupSection.FILE)
                SettingScreen.RESET -> onOpenBackup(BackupSection.RESET)
                SettingScreen.GUIDE -> onPersonalizeGuide()
                SettingScreen.ABOUT -> onAbout()
            }
        }
    }

    fun row(title: String, value: String, page: SettingsPage) = SettingsRow(title, value) { show(page) }
    val wallpaperSummary = when (currentWallpaperType(wallpaperId, photoWallpaper ?: customWallpaper, bingWallpaper, wallpaperSlideshowEnabled)) {
        WallpaperType.NONE -> if (bingPicked) "bing" else "none"
        WallpaperType.PHOTO -> if (bingPicked) "bing" else "photo"
        WallpaperType.SLIDESHOW -> "slideshow"
        WallpaperType.BING -> "bing daily"
        WallpaperType.STOCK -> "stock"
    }
    fun applicationRows() = listOfNotNull(
        row("live tiles", if (liveTilesEnabled) "on" else "off", SettingsPage.LIVE_TILES),
        SettingsRow("refresh rates", "weather, news, stocks, sports") { liveRefreshOpen = true },
        row("glance & news", if (feedEnabled) "feed page on" else "feed page off", SettingsPage.GLANCE),
        row("live photos", photosSummary(photoUris.size), SettingsPage.LIVE_PHOTOS),
        SettingsRow("permissions", "what tileshell can use", onPermissions),
        if (com.tileshell.core.data.KeyboardFeature.ENABLED) row("keyboard", "tileshell keyboard (beta)", SettingsPage.KEYBOARD) else null,
        if (!isDefaultLauncher || QuickSettingsTile.showInPersonalize(context)) {
            row("home app & quick tile", if (isDefaultLauncher) "add to quick settings" else "tileshell is not your home app yet", SettingsPage.ANDROID)
        } else {
            null
        },
    )
    fun topRows() = listOf(
        row("device", "wi-fi, bluetooth, sound, display, android settings", SettingsPage.DEVICE),
        row("theme", "${themeSummary(followSystemTheme, dark)}, colours, wallpaper", SettingsPage.THEME),
        row("start", "tiles, app list, dock, folders, lock & status bar", SettingsPage.START_GROUP),
    ) + applicationRows() + listOf(
        row("backups & reset", "snapshots, backup file, reset", SettingsPage.BACKUP),
        row("help & about", "guide, features & info", SettingsPage.HELP),
    )
    fun startRows() = listOf(
        row("home & icons", startSummary(homeStyle == HomeStyle.ICONS, lockLayout), SettingsPage.START),
        row(
            "tiles",
            tilesSummary(
                when (currentTileBackgroundStyle(glass, tiledWallpaper, borderlessTiles, tintedTiles)) {
                    TileBackgroundStyle.NONE -> "solid"
                    TileBackgroundStyle.TRANSPARENT -> "transparent"
                    TileBackgroundStyle.BEHIND_TILES -> "behind tiles"
                    TileBackgroundStyle.BORDERLESS -> "widget cards"
                    TileBackgroundStyle.TINTED -> "tinted glass"
                },
                columns,
                tilePackMode.name.lowercase(),
            ),
            SettingsPage.TILES,
        ),
        row("app list", appListSummary(appListStyle.name, appListPivot), SettingsPage.APP_LIST),
        SettingsRow("dock", if (edgeStripEnabled) "on" else "off", onEdgeStrip),
        SettingsRow("category folders", "group apps by what they do", onFolders),
        row("lock & status bar", lockSummary(hideStatusBar, doubleTapLock), SettingsPage.LOCK),
    )

    SheetStage(rightHalf = rightHalf, backdrop = true, modifier = modifier) {
        // Scrim (prototype rgba(0,0,0,.5)); tap to dismiss.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (com.tileshell.core.design.LocalHubBackdrop.current != null) 0f else 0.5f * progress))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        )

        // A Windows Phone settings screen (user-requested, in place of the panorama):
        // "system | applications" lists, each row opening its own page.
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxSize()
                .graphicsLayer { translationY = size.height * (1f - progress) }
                .hubBackground(tokens.bg)
                // Swallow taps so they don't fall through to the scrim.
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            val page = openPage
            if (page == null) {
                SettingsList(
                    rows = topRows(),
                    accent = accent,
                    tokens = tokens,
                    onSearch = openSearch,
                    modifier = Modifier.weight(1f),
                )
            } else {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalSettingSpotlight provides spotlight,
                    LocalSettingSection provides page.ordinal,
                    LocalSettingStyle provides SettingStyle(accent, tokens),
                ) {
                    SettingsCaption(tokens)
                    SettingsPageTitle(page.title, tokens)
                    androidx.compose.runtime.key(page) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(bottom = 24.dp),
                        ) {
                            when (page) {
                                SettingsPage.THEME -> {
                                    SettingLink("wallpaper", wallpaperSummary, anchor = null) { show(SettingsPage.WALLPAPER) }
                                    SettingBlock("theme") {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            ThemeTile(
                                                ThemePreview.DARK, "dark", selected = !followSystemTheme && dark,
                                                accent = accent, tokens = tokens, modifier = Modifier.weight(1f),
                                            ) {
                                                onFollowSystemThemeChange(false)
                                                onThemeChange(true)
                                            }
                                            ThemeTile(
                                                ThemePreview.LIGHT, "light", selected = !followSystemTheme && !dark,
                                                accent = accent, tokens = tokens, modifier = Modifier.weight(1f),
                                            ) {
                                                onFollowSystemThemeChange(false)
                                                onThemeChange(false)
                                            }
                                            ThemeTile(
                                                ThemePreview.AUTO, "auto", selected = followSystemTheme,
                                                accent = accent, tokens = tokens, modifier = Modifier.weight(1f),
                                            ) {
                                                onFollowSystemThemeChange(true)
                                            }
                                        }
                                    }
                                    SettingBlock("accent colour") {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            TileAccents.swatches.chunked(7).forEach { row ->
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    row.forEach { (id, color) ->
                                                        Swatch(
                                                            color = color,
                                                            selected = id == accentId,
                                                            ring = tokens.fg,
                                                            modifier = Modifier.weight(1f),
                                                            onClick = { onAccentChange(id) },
                                                        )
                                                    }
                                                    repeat(7 - row.size) { Spacer(Modifier.weight(1f)) }
                                                }
                                            }
                                        }
                                    }
                                    PreviewChoice(
                                        "tile color source",
                                        listOf(
                                            TileColorSource.GLOBAL_ACCENT to "accent",
                                            TileColorSource.MULTICOLOR to "multicolour",
                                            TileColorSource.APP_ICON to "app icon",
                                            TileColorSource.WALLPAPER_ACCENT to "wallpaper",
                                        ),
                                        tileColorSource,
                                        onPick = onTileColorSourceChange,
                                    ) { tileColourSample(it, TileAccents.forId(accentId), wallpaperAccentPreview) }
                                    // Only when tiles take the wallpaper's colour: otherwise hubs have one colour to use anyway.
                                    if (tileColorSource == TileColorSource.WALLPAPER_ACCENT) {
                                        SettingChoice(
                                            "hub colour",
                                            listOf(true to "same as tiles", false to "accent"),
                                            hubsFollowTiles,
                                            onPick = onHubsFollowTilesChange,
                                        )
                                    }
                                    PreviewChoice(
                                        "hub background",
                                        listOf(
                                            com.tileshell.core.data.settings.HubBackground.PLAIN to "plain",
                                            com.tileshell.core.data.settings.HubBackground.WALLPAPER to "wallpaper",
                                            com.tileshell.core.data.settings.HubBackground.GLASS to "tinted glass",
                                        ),
                                        hubBackground,
                                        hint = "what is behind hubs and settings",
                                        onPick = onHubBackgroundChange,
                                    ) { hubBackgroundSample(it, accent, tokens) }
                                    if (hubBackground != com.tileshell.core.data.settings.HubBackground.PLAIN) {
                                        SettingSwitch("blur wallpaper", on = hubBlur, onChange = onHubBlurChange)
                                    }
                                    SettingChoice(
                                        "typography",
                                        listOf(FontStyle.SYSTEM to "system", FontStyle.OUTFIT to "outfit", FontStyle.NUNITO to "nunito"),
                                        fontStyle,
                                        onPick = onFontStyleChange,
                                    )
                                }
                                SettingsPage.WALLPAPER -> {
                                    val current =
                                        if (bingPicked && !wallpaperSlideshowEnabled) WallpaperType.BING
                                        else currentWallpaperType(wallpaperId, photoWallpaper ?: customWallpaper, bingWallpaper, wallpaperSlideshowEnabled)
                                    SettingChoice(
                                        "wallpaper",
                                        listOf(
                                            WallpaperType.NONE to "none",
                                            WallpaperType.PHOTO to "photo",
                                            WallpaperType.SLIDESHOW to "slides",
                                            WallpaperType.BING to "bing",
                                            WallpaperType.STOCK to "stock",
                                        ),
                                        current,
                                    ) { type ->
                                        // A type applies a sensible default at once; the settings below ask for the rest.
                                        when (type) {
                                            WallpaperType.NONE -> onClearWallpaper()
                                            WallpaperType.PHOTO -> (onSelectPhotoType ?: onPickCustomWallpaper)()
                                            WallpaperType.SLIDESHOW -> onWallpaperSlideshowChange(true)
                                            WallpaperType.BING -> onSelectBingType?.invoke() ?: onBingWallpaperChange(true)
                                            WallpaperType.STOCK -> onSelectStockWallpaperType()
                                        }
                                    }
                                    when (current) {
                                        WallpaperType.NONE -> SettingBlock(null) { SettingHint("a flat theme background") }
                                        WallpaperType.PHOTO -> {
                                            val isPhoto = photoWallpaper ?: customWallpaper
                                            if (isPhoto && customWallpaperUri != null) {
                                                SettingBlock(null) {
                                                    WallpaperPreview(customWallpaperUri, wallpaperAlignX, wallpaperAlignY, tokens, onAdjustWallpaper)
                                                }
                                            }
                                            SettingButton(if (isPhoto) "change photo" else "choose photo", anchor = null, onClick = onPickCustomWallpaper)
                                            if (isPhoto) SettingButton("adjust position", anchor = null, onClick = onAdjustWallpaper)
                                            if (isPhoto && startPageCount > 1) {
                                                SettingChoice(
                                                    "across start pages",
                                                    listOf(true to "landscape, scrolls", false to "portrait, stays"),
                                                    wallpaperSpanPages,
                                                    onPick = onWallpaperSpanPagesChange,
                                                )
                                            }
                                        }
                                        WallpaperType.SLIDESHOW -> {
                                            SettingChoice(
                                                "change every",
                                                listOf(15 to "15 minutes", 30 to "30 minutes", 60 to "1 hour", 180 to "3 hours"),
                                                wallpaperSlideshowIntervalMin,
                                                onPick = onWallpaperSlideshowIntervalChange,
                                            )
                                            val targets = com.tileshell.core.data.settings.WallpaperSyncTarget.entries
                                            SettingChoice(
                                                "set on",
                                                listOf(targets[1] to "home screen", targets[2] to "lock screen", targets[3] to "both"),
                                                wallpaperSyncTarget.takeIf { it != com.tileshell.core.data.settings.WallpaperSyncTarget.NONE } ?: targets[3],
                                                onPick = onWallpaperSyncTargetChange,
                                            )
                                            SettingBlock("slideshow photos") {
                                                PhotoGrid(
                                                    uris = wallpaperSlideshowUris,
                                                    accent = accent,
                                                    tokens = tokens,
                                                    onAdd = onPickWallpaperSlideshowPhotos,
                                                    onRemove = onRemoveWallpaperSlideshowPhoto,
                                                    onRemoveAll = onClearWallpaperSlideshowPhotos,
                                                )
                                            }
                                        }
                                        WallpaperType.BING -> {
                                            // "daily" follows Bing's image of the day; "select" shows the recent ones to pick from.
                                            var selecting by remember { mutableStateOf(!bingWallpaper) }
                                            val showSelect = selecting || !bingWallpaper
                                            SettingChoice(
                                                "bing picture",
                                                listOf(false to "a new one every day", true to "pick one"),
                                                showSelect,
                                            ) { pick ->
                                                selecting = pick
                                                if (!pick && !bingWallpaper) onBingWallpaperChange(true)
                                            }
                                            if (customWallpaper && customWallpaperUri != null) {
                                                SettingBlock(null) {
                                                    WallpaperPreview(customWallpaperUri, wallpaperAlignX, wallpaperAlignY, tokens, onAdjustWallpaper)
                                                }
                                                SettingButton("adjust position", anchor = null, onClick = onAdjustWallpaper)
                                            }
                                            if (showSelect) {
                                                SettingBlock("tap one to use it") { bingRecentImages() }
                                            } else {
                                                SettingButton("refresh daily wallpaper", anchor = null, onClick = onRefreshBing)
                                            }
                                        }
                                        WallpaperType.STOCK -> SettingBlock("pattern") {
                                            // Chunked, a short last row padded, so every swatch is the same size.
                                            Wallpapers.all.chunked(WALLPAPER_GRID_COLUMNS).forEachIndexed { index, row ->
                                                if (index > 0) Spacer(Modifier.height(10.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                    row.forEach { wp ->
                                                        WallpaperCell(
                                                            wallpaper = wp,
                                                            selected = wp.id == wallpaperId,
                                                            ring = tokens.fg,
                                                            modifier = Modifier.weight(1f),
                                                            onClick = { onWallpaperChange(wp.id) },
                                                        )
                                                    }
                                                    repeat(WALLPAPER_GRID_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
                                                }
                                            }
                                        }
                                    }
                                }
                                SettingsPage.TILES -> {
                                    SettingPivot(listOf("look", "layout"), if (tilesLayout) 1 else 0) { tilesLayout = it == 1 }
                                    val style = currentTileBackgroundStyle(glass, tiledWallpaper, borderlessTiles, tintedTiles)
                                    if (!tilesLayout) {
                                        PreviewChoice(
                                            "tile style",
                                            listOf(
                                                TileBackgroundStyle.NONE to "none",
                                                TileBackgroundStyle.TRANSPARENT to "transparent",
                                                TileBackgroundStyle.BEHIND_TILES to "behind tiles",
                                                TileBackgroundStyle.BORDERLESS to "widget cards",
                                                TileBackgroundStyle.TINTED to "tinted glass",
                                            ),
                                            style, onPick = { picked ->
                                            when (picked) {
                                                TileBackgroundStyle.NONE -> {
                                                    onGlassChange(false)
                                                    onTiledWallpaperChange(false)
                                                    onBorderlessTilesChange(false)
                                                    onTintedTilesChange(false)
                                                }
                                                TileBackgroundStyle.TRANSPARENT -> onGlassChange(true)
                                                TileBackgroundStyle.BEHIND_TILES -> onTiledWallpaperChange(true)
                                                TileBackgroundStyle.BORDERLESS -> onBorderlessTilesChange(true)
                                                TileBackgroundStyle.TINTED -> onTintedTilesChange(true)
                                            }
                                        }) { tileStyleSample(
                                                when (it) {
                                                    TileBackgroundStyle.NONE -> TileStyleSample.SOLID
                                                    TileBackgroundStyle.TRANSPARENT -> TileStyleSample.TRANSPARENT
                                                    TileBackgroundStyle.BEHIND_TILES -> TileStyleSample.BEHIND
                                                    TileBackgroundStyle.BORDERLESS -> TileStyleSample.CARDS
                                                    TileBackgroundStyle.TINTED -> TileStyleSample.TINTED
                                                },
                                                accent,
                                                tokens,
                                            ) }
                                        if (style == TileBackgroundStyle.TINTED) {
                                            PreviewChoice(
                                                "glass colour",
                                                listOf(
                                                    com.tileshell.core.data.settings.GlassColor.TILE to "tile colour",
                                                    com.tileshell.core.data.settings.GlassColor.SMOKE to "smoke",
                                                    com.tileshell.core.data.settings.GlassColor.WALLPAPER to "wallpaper",
                                                    com.tileshell.core.data.settings.GlassColor.ACCENT to "accent",
                                                    com.tileshell.core.data.settings.GlassColor.FROST to "frost",
                                                ),
                                                glassColor,
                                                hint = when (glassColor) {
                                                    com.tileshell.core.data.settings.GlassColor.TILE -> "each tile is a wash of its own colour"
                                                    com.tileshell.core.data.settings.GlassColor.SMOKE -> "a grey veil, readable on any wallpaper"
                                                    com.tileshell.core.data.settings.GlassColor.WALLPAPER -> "the wallpaper's main colour"
                                                    com.tileshell.core.data.settings.GlassColor.ACCENT -> "a wash of your accent colour"
                                                    com.tileshell.core.data.settings.GlassColor.FROST -> "softens the wallpaper behind each tile (photos)"
                                                },
                                                onPick = onGlassColorChange,
                                            ) { glassColourSample(it, tileColorSource, accent, wallpaperAccentPreview, tintStrength, tokens) }
                                            SettingSlider("tint strength", tintStrength, 0f..1f, { "${(it * 100).roundToInt()}%" }, onTintStrengthChange)
                                        }
                                        if (style == TileBackgroundStyle.TRANSPARENT || style == TileBackgroundStyle.BORDERLESS) {
                                            SettingSlider("tile transparency", transparency, 0f..1f, { "${(it * 100).roundToInt()}%" }, onTransparencyChange)
                                        }
                                        // Only the styles that show the wallpaper through draw an edge line.
                                        if (style == TileBackgroundStyle.TRANSPARENT || style == TileBackgroundStyle.BEHIND_TILES ||
                                            style == TileBackgroundStyle.TINTED
                                        ) {
                                            SettingSwitch("tile outline", on = tileOutline, onChange = onTileOutlineChange)
                                        }
                                        // Widget cards have their own corners, gap and fill.
                                        if (style != TileBackgroundStyle.BORDERLESS) {
                                            SettingSlider("corner radius", cornerRadius, 0f..20f, { "${it.roundToInt()}" }, onCornerRadiusChange)
                                            if (!tiledWallpaper) {
                                                SettingSlider("tile spacing", tileGap, 0f..16f, { "${it.roundToInt()}" }, onTileGapChange)
                                                SettingSwitch("gradient fill", on = tileFill == TileFill.GRADIENT) { on ->
                                                    onTileFillChange(if (on) TileFill.GRADIENT else TileFill.FLAT)
                                                }
                                            }
                                        }
                                        // "behind tiles" has no single picture to blur.
                                        if (style != TileBackgroundStyle.BEHIND_TILES) {
                                            SettingSwitch("blur wallpaper", on = blur, onChange = onBlurChange)
                                        }
                                    } else {
                                        PreviewChoice(
                                            "grid columns",
                                            listOf(4, 5, 6).map { it to it.toString() },
                                            columns,
                                            hint = "small tiles across a row",
                                            onPick = onColumnsChange,
                                        ) { columnsSample(it, accent) }
                                        PreviewChoice(
                                            "arrangement",
                                            listOf(TilePackMode.STICKY to "sticky", TilePackMode.FREE to "free", TilePackMode.DENSE to "dense"),
                                            tilePackMode,
                                            hint = if (tilePackMode == TilePackMode.FREE) {
                                                "nothing moves unless you move it"
                                            } else {
                                                "how gaps close when a tile is removed or resized"
                                            },
                                            onPick = onTilePackModeChange,
                                        ) { arrangementSample(it, accent, tokens) }
                                        SettingChoice(
                                            "tile depth",
                                            listOf(
                                                com.tileshell.core.data.settings.TileDepth.OFF to "off",
                                                com.tileshell.core.data.settings.TileDepth.TILT to "tilt",
                                                com.tileshell.core.data.settings.TileDepth.LIGHTING to "lighting",
                                            ),
                                            tileDepth,
                                            hint = "how a tile reacts when pressed",
                                            onPick = onTileDepthChange,
                                        )
                                        SettingChoice(
                                            "units",
                                            listOf(
                                                com.tileshell.core.data.settings.UnitSystem.AUTO to "auto",
                                                com.tileshell.core.data.settings.UnitSystem.METRIC to "°C · km",
                                                com.tileshell.core.data.settings.UnitSystem.IMPERIAL to "°F · miles",
                                            ),
                                            unitSystem,
                                            hint = "weather, battery and health. auto follows your region",
                                            onPick = onUnitSystemChange,
                                        )
                                        SettingButton("reset tile style", anchor = "reset", hint = "corners, spacing, columns, fill, colour and font") {
                                            showResetTileStyleConfirm = true
                                        }
                                    }
                                }
                                SettingsPage.START -> {
                                    PreviewChoice(
                                        "home style",
                                        listOf(HomeStyle.TILES to "tiles", HomeStyle.ICONS to "icons"),
                                        homeStyle,
                                        hint = "how apps look at the smallest size",
                                        onPick = onHomeStyleChange,
                                    ) { homeStyleSample(it, accent, tokens) }
                                    if (homeStyle == HomeStyle.ICONS) {
                                        SettingBlock("icon shape") {
                                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                IconShape.entries.forEach { candidate ->
                                                    Column(
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(40.dp)
                                                                .clip(candidate.previewShape())
                                                                // ORIGINAL (unmasked) is an outline, to tell it from SQUARE.
                                                                .then(
                                                                    if (candidate == IconShape.ORIGINAL) {
                                                                        Modifier.border(1.dp, tokens.tileLine, candidate.previewShape())
                                                                    } else {
                                                                        Modifier.background(accent)
                                                                    },
                                                                )
                                                                .then(
                                                                    if (iconShape == candidate) {
                                                                        Modifier.border(2.dp, tokens.fg, candidate.previewShape())
                                                                    } else {
                                                                        Modifier
                                                                    },
                                                                )
                                                                .clickable { onIconShapeChange(candidate) },
                                                        )
                                                        Text(
                                                            candidate.name.lowercase(),
                                                            color = if (iconShape == candidate) tokens.fg else tokens.fgDim,
                                                            fontSize = 11.sp,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    PreviewChoice(
                                        "icon style",
                                        listOf(
                                            com.tileshell.core.data.settings.IconStyle.MATCH_TILES to "match tiles",
                                            com.tileshell.core.data.settings.IconStyle.SOLID to "solid",
                                            com.tileshell.core.data.settings.IconStyle.TINTED_GLASS to "tinted glass",
                                            com.tileshell.core.data.settings.IconStyle.MONOCHROME to "monochrome",
                                        ),
                                        iconStyle,
                                        onPick = onIconStyleChange,
                                    ) {
                                        iconStyleSample(
                                            it,
                                            tintedTiles,
                                            accent,
                                            if (monochromeIconTint == MonochromeIconTint.NEUTRAL) tokens.fg else accent,
                                            tokens,
                                        )
                                    }
                                    if (themedIcons) {
                                        SettingChoice(
                                            "monochrome colour",
                                            listOf(MonochromeIconTint.ACCENT to "accent", MonochromeIconTint.NEUTRAL to "black or white"),
                                            monochromeIconTint,
                                            onPick = onMonochromeIconTintChange,
                                        )
                                    }
                                    SettingSwitch(
                                        "lock layout",
                                        on = lockLayout,
                                        hint = "stops tiles being moved or removed by accident",
                                        onChange = onLockLayoutChange,
                                    )
                                    if (!lockLayout) SettingButton("edit start", onClick = onEditStart)
                                }
                                SettingsPage.LOCK -> {
                                    SettingSwitch(
                                        "hide status bar",
                                        on = hideStatusBar,
                                        hint = "swipe down from the top edge to see it",
                                        onChange = onHideStatusBarChange,
                                    )
                                    SettingSwitch(
                                        "double tap to lock",
                                        on = doubleTapLock,
                                        hint = "double tap empty space on start. asks for the accessibility lock once",
                                        onChange = onDoubleTapLockChange,
                                    )
                                }
                                SettingsPage.KEYBOARD -> {
                                    SettingBlock(null, anchor = "tileshell keyboard") { KeyboardRow(accent, tokens) }
                                }
                                SettingsPage.DEVICE -> SettingsRows(deviceRows, accent, tokens)
                                SettingsPage.START_GROUP -> SettingsRows(startRows(), accent, tokens)
                                SettingsPage.ANDROID -> {
                                    SettingBlock(null, anchor = "add to quick settings") { QuickSettingsTileRow(tokens, accent) }
                                    if (!isDefaultLauncher) {
                                        SettingLink("default launcher", "make tileshell your home screen", onClick = onSetDefaultLauncher)
                                    }
                                }
                                SettingsPage.BACKUP -> {
                                    SettingLink("snapshots", "restore points of your layout, kept on this phone", anchor = null) {
                                        onOpenBackup(BackupSection.SNAPSHOTS)
                                    }
                                    SettingLink("backup file", "everything in one file, for a new phone or a safety copy", anchor = null) {
                                        onOpenBackup(BackupSection.FILE)
                                    }
                                    SettingLink("reset start layout", "set start up again from the first step", anchor = null) {
                                        onOpenBackup(BackupSection.RESET)
                                    }
                                }
                                SettingsPage.HELP -> {
                                    SettingLink("how to personalize", "a short guide", anchor = null, onClick = onPersonalizeGuide)
                                    SettingLink("features & info", "everything tileshell does", anchor = null, onClick = onAbout)
                                }
                                SettingsPage.LIVE_TILES -> {
                                    SettingSwitch(
                                        "live tile updates",
                                        on = liveTilesEnabled,
                                        hint = "off stops tiles flipping; badges keep updating",
                                        onChange = onLiveTilesEnabledChange,
                                    )
                                    SettingSwitch(
                                        "flip people photos",
                                        on = peoplePhotoFlip,
                                        hint = "off changes photos with a plain cut",
                                        onChange = onPeoplePhotoFlipChange,
                                    )
                                    SettingLink(
                                        "badges & live mail",
                                        if (notificationsEnabled) "on" else "tap to allow notification access",
                                    ) {
                                        if (notificationsEnabled) onNotificationAccess() else showLiveTilesPermissionPrompt = true
                                    }
                                    if (notificationsEnabled && !batteryOptimizationExempt) {
                                        SettingLink(
                                            "background activity",
                                            batteryGuidanceNote.ifEmpty { "exempt from battery optimisation for reliable badges" },
                                            onClick = onBatteryExemption,
                                        )
                                    }
                                }
                                SettingsPage.LIVE_PHOTOS -> {
                                    SettingBlock(null, anchor = null) {
                                        SettingHint(
                                            "these pictures show on the photos tile on start, one after another. " +
                                                "they are not the wallpaper: that is theme, then wallpaper.",
                                        )
                                    }
                                    SettingBlock(null, anchor = "live photos") {
                                        PhotoGrid(
                                            uris = photoUris,
                                            accent = accent,
                                            tokens = tokens,
                                            onAdd = onPickPhotos,
                                            onRemove = onRemovePhoto,
                                            onRemoveAll = onClearPhotos,
                                        )
                                    }
                                    SettingButton("pin a photos tile to start", anchor = null, onClick = onPinPhotosTile)
                                }
                                SettingsPage.GLANCE -> {
                                    SettingSwitch("show feed page", on = feedEnabled, onChange = onFeedEnabledChange)
                                    SettingSwitch(
                                        "no background",
                                        on = feedNoBackground,
                                        hint = "keeps the glance screen flat",
                                        onChange = onFeedNoBackgroundChange,
                                    )
                                    SettingBlock("your name") {
                                        BasicTextField(
                                            value = userName,
                                            onValueChange = onUserNameChange,
                                            singleLine = true,
                                            textStyle = TextStyle(color = tokens.fg, fontSize = 18.sp),
                                            cursorBrush = SolidColor(accent),
                                            keyboardOptions = KeyboardOptions(
                                                capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words,
                                                imeAction = ImeAction.Done,
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .border(2.dp, tokens.fgDim)
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            decorationBox = { inner ->
                                                Box {
                                                    if (userName.isEmpty()) Text("shown in the greeting", color = tokens.fgDim, fontSize = 18.sp)
                                                    inner()
                                                }
                                            },
                                        )
                                    }
                                    SettingLink("news region", "$newsRegionCount countries and languages", onClick = onNewsRegion)
                                }
                                SettingsPage.APP_LIST -> {
                                    PreviewChoice(
                                        "app list style",
                                        listOf(
                                            AppListStyle.ICONS to "icons",
                                            AppListStyle.TILES to "tiles",
                                            AppListStyle.GRID to "grid",
                                            AppListStyle.TWO_COLUMNS to "2 columns",
                                        ),
                                        appListStyle,
                                        hint = when (appListStyle) {
                                            AppListStyle.ICONS -> "each app's own icon"
                                            AppListStyle.TILES -> "square tiles, like windows phone"
                                            AppListStyle.GRID -> "square tiles four to a line"
                                            AppListStyle.TWO_COLUMNS -> "square tiles two to a line"
                                        },
                                        onPick = onAppListStyleChange,
                                    ) { appListSample(it, accent, tokens) }
                                    SettingSwitch(
                                        "category pivot",
                                        on = appListPivot,
                                        hint = "puts headers across the top of the app list: all, recent, then " +
                                            "each category that has apps, such as social or tools, and other. " +
                                            "swipe sideways or tap a header to see one category at a time; tap " +
                                            "the header you are on to list them all. long press an app to move " +
                                            "it to another category, or to one of your own.",
                                        onChange = onAppListPivotChange,
                                    )
                                    SettingLink("hidden apps", "bring back apps you hid from the list", onClick = onHiddenApps)
                                }
                            }
                        }
                    }
                }
            }
            // The device's own Settings icon, as on the sheet's "android settings" row (the gear glyph until it loads).
            val settingsAppIcon = rememberAndroidSettingsIcon()
            HubAppBar(
                tokens = tokens,
                actions = listOf(
                    HubAppBarAction("back", "back", "back") { if (openPage != null) backFromPage() else onDismiss() },
                    HubAppBarAction("search", "search settings", "search", openSearch),
                    HubAppBarAction("help", "how to personalize", "guide", onPersonalizeGuide).highlighted(if (highlightGuide) accent else null),
                    HubAppBarAction("settings", "android settings", "android settings", onSystemSettings).withIcon(settingsAppIcon),
                ),
            )
        }

        if (searchOpen) {
            val context = LocalContext.current
            SettingSearchScreen(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                availability = remember(isDefaultLauncher, phone.size) {
                    SettingsAvailability(
                        keyboard = com.tileshell.core.data.KeyboardFeature.ENABLED,
                        isDefaultLauncher = isDefaultLauncher,
                        quickSettingsOffer = QuickSettingsTile.showInPersonalize(context),
                        phoneIds = phone.map { it.id }.toSet(),
                    )
                },
                accent = accent,
                tokens = tokens,
                onClose = { searchOpen = false },
                onPick = ::openResult,
                modifier = Modifier.graphicsLayer { translationY = size.height * (1f - progress) },
            )
        }

        if (liveRefreshOpen) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { translationY = size.height * (1f - progress) }
                    .background(tokens.sheet)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "‹ personalize",
                    color = accent,
                    fontSize = 14.sp,
                    modifier = Modifier.clickable { liveRefreshOpen = false }.padding(horizontal = 20.dp, vertical = 6.dp),
                )
                SettingsPageTitle("live data refresh", tokens)
                Text(
                    "slower saves battery and data. stock and commodity tiles also slow down outside market hours on their own.",
                    color = tokens.fgDim,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
                androidx.compose.runtime.CompositionLocalProvider(LocalSettingStyle provides SettingStyle(accent, tokens)) {
                    Column {
                        RefreshRateRow("weather", weatherRefreshRate, WEATHER_RATE_OPTIONS, 30 * 60_000L, onWeatherRefreshRateChange)
                        RefreshRateRow("news", newsRefreshRate, WEATHER_RATE_OPTIONS, 30 * 60_000L, onNewsRefreshRateChange)
                        RefreshRateRow("stocks", stockRefreshRate, MARKET_RATE_OPTIONS, 60_000L, onStockRefreshRateChange)
                        RefreshRateRow("commodities", commodityRefreshRate, MARKET_RATE_OPTIONS, 60_000L, onCommodityRefreshRateChange)
                        RefreshRateRow("sports", sportsRefreshRate, SPORTS_RATE_OPTIONS, 90_000L, onSportsRefreshRateChange)
                    }
                }
                Text(
                    "home-screen widgets follow these too, but android refreshes them at most every 15 minutes " +
                        "(every few minutes while a market is open or a match is live).",
                    color = tokens.fgDim,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        }
    }
}

/** The page personalize was last on, so returning from a sub-screen (backup,
 * about…) lands back there. Reset when personalize is closed. */
private object PersonalizeSectionMemory {
    var open: SettingsPage? = null
}

/**
 * Chosen photos as square thumbnails (user-requested), each with a × to remove
 * it, then a "+" square that picks more and adds them. "remove all" below when
 * there are any.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun PhotoGrid(
    uris: List<String>,
    accent: Color,
    tokens: com.tileshell.core.design.ColorTokens,
    onAdd: () -> Unit,
    onRemove: (String) -> Unit,
    onRemoveAll: () -> Unit,
) {
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        uris.forEach { uri ->
            androidx.compose.runtime.key(uri) {
                Box(modifier = Modifier.size(PHOTO_THUMB)) {
                    val bitmap = rememberPhotoThumbnail(uri)
                    Box(Modifier.fillMaxSize().background(tokens.chip)) {
                        if (bitmap != null) {
                            androidx.compose.foundation.Image(
                                bitmap = bitmap,
                                contentDescription = null,
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(26.dp)
                            .background(Color.Black.copy(alpha = 0.6f))
                            .clickable(onClickLabel = "remove photo") { onRemove(uri) },
                    ) {
                        Icon(TileIcons["close"], contentDescription = "remove photo", tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(PHOTO_THUMB)
                .border(2.dp, tokens.fgDim)
                .clickable(onClickLabel = "add photos", onClick = onAdd),
        ) {
            Icon(TileIcons["plus"], contentDescription = "add photos", tint = accent, modifier = Modifier.size(28.dp))
        }
    }
    if (uris.isNotEmpty()) {
        Text(
            "${uris.size} photo${if (uris.size == 1) "" else "s"} · remove all",
            color = tokens.fgDim,
            fontSize = 13.sp,
            modifier = Modifier
                .clickable(onClick = onRemoveAll)
                .padding(top = 8.dp, bottom = 4.dp),
        )
    }
}

private val PHOTO_THUMB = 72.dp

/** The wallpaper in use, phone-shaped and framed as on Start; tap to reframe.
 * Keyed on [uri], whose `?v=` changes with each new Bing download. */
@Composable
private fun WallpaperPreview(
    uri: String,
    alignX: Float,
    alignY: Float,
    tokens: com.tileshell.core.design.ColorTokens,
    onReframe: () -> Unit,
) {
    val preview = rememberPhotoThumbnail(uri, minSidePx = 480)
    Box(
        modifier = Modifier
            .padding(vertical = 8.dp)
            .width(130.dp)
            .aspectRatio(9f / 19.5f)
            .background(tokens.chip)
            .border(1.dp, tokens.fgDim)
            .clickable(onClickLabel = "reframe", onClick = onReframe),
    ) {
        if (preview != null) {
            androidx.compose.foundation.Image(
                bitmap = preview,
                contentDescription = "your wallpaper",
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                alignment = androidx.compose.ui.BiasAlignment(alignX * 2f - 1f, alignY * 2f - 1f),
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** A small thumbnail of an imported photo, decoded off the main thread. */
@Composable
private fun rememberPhotoThumbnail(uri: String, minSidePx: Int = 200): ImageBitmap? {
    val context = LocalContext.current
    return produceState<ImageBitmap?>(null, uri) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val parsed = android.net.Uri.parse(uri)
                val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(parsed)?.use { android.graphics.BitmapFactory.decodeStream(it, null, bounds) }
                var sample = 1
                while (bounds.outWidth / (sample * 2) >= minSidePx && bounds.outHeight / (sample * 2) >= minSidePx) sample *= 2
                val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
                context.contentResolver.openInputStream(parsed)?.use { android.graphics.BitmapFactory.decodeStream(it, null, opts) }
                    ?.asImageBitmap()
            }.getOrNull()
        }
    }.value
}

/** A compact tappable navigation row: dim label on the left, accent action on the right. */
@Composable
internal fun WallpaperNavRow(
    label: String,
    action: String,
    accent: Color,
    tokens: com.tileshell.core.design.ColorTokens,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, color = tokens.fgDim, fontSize = 13.sp)
        Spacer(Modifier.weight(1f))
        Text(text = action, color = accent, fontSize = 13.sp)
    }
}

/** One bundled-wallpaper preview cell (prototype `.wallrow .w`). */
@Composable
internal fun WallpaperCell(
    wallpaper: WallpaperGradient,
    selected: Boolean,
    ring: Color,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .then(if (selected) Modifier.border(2.5.dp, ring).padding(4.dp) else Modifier)
            .clip(RoundedCornerShape(4.dp))
            .wallpaperBackground(wallpaper)
            .clickable(onClick = onClick),
    )
}

/**
 * A small square theme-choice tile — icon + label, accent fill when selected
 * else a neutral chip fill — same on/off contract as the Quick Panel's own
 * tile grid (`QuickPanelTile`), reused here per user request instead of the
 * plain segmented row every other selector on this sheet still uses.
 */
@Composable
private fun rememberAndroidSettingsIcon(): ImageBitmap? {
    val context = LocalContext.current
    return produceState<ImageBitmap?>(null) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val resolved = context.packageManager.resolveActivity(Intent(Settings.ACTION_SETTINGS), 0)
                    ?: return@runCatching null
                val info = resolved.activityInfo
                context.packageManager
                    .getActivityIcon(ComponentName(info.packageName, info.name))
                    .toBitmap(width = 96, height = 96)
                    .asImageBitmap()
            }.getOrNull()
        }
    }.value
}

/**
 * "add to quick settings": asks the system to put TileShell's personalize button on the swipe-down panel (Android 13+,
 * the user answers the system's dialog). Shown only where that can be asked and the button is not already there.
 */
@Composable
private fun QuickSettingsTileRow(tokens: ColorTokens, accent: Color) {
    val context = LocalContext.current
    var offer by remember { mutableStateOf(QuickSettingsTile.showInPersonalize(context)) }
    if (!offer) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { QuickSettingsTile.request(context) { added -> if (added) offer = false } }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = "add to quick settings", color = tokens.fg, fontSize = 22.sp, fontWeight = FontWeight.Light)
            Text(
                text = "a personalize button in the swipe-down panel",
                color = tokens.fgDim,
                fontSize = 13.sp,
            )
        }
        Text(text = "add ›", color = accent, fontSize = 13.sp)
    }
}

/** Which Start-screen preview a [ThemeTile] draws. */
private enum class ThemePreview { DARK, LIGHT, AUTO }

/**
 * One theme choice: a small preview of the Start screen in that theme (dark and light backgrounds, a diagonal
 * split for auto, with a few tiles in the current [accent]) over its label, so the choice can be seen, not just
 * read. The selected one is ringed in the accent and its label takes the accent.
 */
@Composable
private fun ThemeTile(
    preview: ThemePreview,
    label: String,
    selected: Boolean,
    accent: Color,
    tokens: com.tileshell.core.design.ColorTokens,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val dark = com.tileshell.core.design.DarkColorTokens
    val light = com.tileshell.core.design.LightColorTokens
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .semantics { this.selected = selected }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.72f)
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) accent else tokens.fgDim.copy(alpha = 0.45f),
                ),
        ) {
            val w = size.width
            val h = size.height
            // Background: dark, light, or auto's diagonal split (dark top-left, light bottom-right).
            when (preview) {
                ThemePreview.DARK -> drawRect(dark.bg)
                ThemePreview.LIGHT -> drawRect(light.bg)
                ThemePreview.AUTO -> {
                    drawRect(dark.bg)
                    val lightHalf = androidx.compose.ui.graphics.Path().apply {
                        moveTo(w, 0f)
                        lineTo(w, h)
                        lineTo(0f, h)
                        close()
                    }
                    drawPath(lightHalf, light.bg)
                }
            }
            // A few Windows Phone tiles in the accent: one wide, two medium, two small.
            val pad = w * 0.09f
            val gap = w * 0.045f
            val inner = w - 2 * pad
            val top = h * 0.12f
            val wideH = h * 0.16f
            drawRect(accent, androidx.compose.ui.geometry.Offset(pad, top), androidx.compose.ui.geometry.Size(inner, wideH))
            val medium = (inner - gap) / 2f
            val row2 = top + wideH + gap
            drawRect(accent, androidx.compose.ui.geometry.Offset(pad, row2), androidx.compose.ui.geometry.Size(medium, medium))
            drawRect(accent, androidx.compose.ui.geometry.Offset(pad + medium + gap, row2), androidx.compose.ui.geometry.Size(medium, medium))
            val small = (medium - gap) / 2f
            val row3 = row2 + medium + gap
            drawRect(accent, androidx.compose.ui.geometry.Offset(pad, row3), androidx.compose.ui.geometry.Size(small, small))
            drawRect(accent, androidx.compose.ui.geometry.Offset(pad + small + gap, row3), androidx.compose.ui.geometry.Size(small, small))
            drawRect(accent, androidx.compose.ui.geometry.Offset(pad + medium + gap, row3), androidx.compose.ui.geometry.Size(medium, small))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            label,
            color = if (selected) accent else tokens.fgDim,
            fontSize = 15.sp,
            fontWeight = FontWeight.Light,
        )
    }
}

/** Weather and news: the default (30m) sits second, between 15m and 1h. */
private val WEATHER_RATE_OPTIONS = listOf(
    LiveRefreshRate.EVERY_15_MIN to "15m",
    LiveRefreshRate.DEFAULT to "30m",
    LiveRefreshRate.EVERY_1_HOUR to "1h",
    LiveRefreshRate.EVERY_3_HOURS to "3h",
)

/** Stocks and commodities: the default is 1 minute, so it's the first pill. */
private val MARKET_RATE_OPTIONS = listOf(
    LiveRefreshRate.DEFAULT to "1m",
    LiveRefreshRate.EVERY_5_MIN to "5m",
    LiveRefreshRate.EVERY_15_MIN to "15m",
    LiveRefreshRate.EVERY_30_MIN to "30m",
    LiveRefreshRate.EVERY_1_HOUR to "1h",
)

/** Sports: the default is 90 seconds. */
private val SPORTS_RATE_OPTIONS = listOf(
    LiveRefreshRate.DEFAULT to "90s",
    LiveRefreshRate.EVERY_5_MIN to "5m",
    LiveRefreshRate.EVERY_15_MIN to "15m",
    LiveRefreshRate.EVERY_30_MIN to "30m",
    LiveRefreshRate.EVERY_1_HOUR to "1h",
)

/** One category's refresh rate. An old stored value still selects the choice with the same interval. */
@Composable
private fun RefreshRateRow(
    label: String,
    rate: LiveRefreshRate,
    options: List<Pair<LiveRefreshRate, String>>,
    defaultMs: Long,
    onChange: (LiveRefreshRate) -> Unit,
) {
    val selected = options.firstOrNull { it.first.resolveMs(defaultMs) == rate.resolveMs(defaultMs) }?.first
        ?: LiveRefreshRate.DEFAULT
    SettingChoice(label, options, selected, onPick = onChange)
}

/**
 * Text/icon colour for content sitting directly on an [accent] fill whose
 * own brightness isn't known ahead of time — e.g. every selected segmented-
 * toggle cell below, which is filled with the sheet's own `accent` local,
 * itself the wallpaper-derived colour whenever "tile colour source" is set
 * to wallpaper (see [PersonalizeSheet]'s own `accent` resolution). A plain
 * hardcoded white read fine against the app's own accent swatches, which are
 * always mid-to-dark, but not against an arbitrary light wallpaper accent
 * (user-reported: "accent bar... text color not adjusted based on light and
 * dark wallpaper") — picks dark or light text by the fill's actual luminance
 * instead, matching how the app list/Quick Panel already do this for an
 * arbitrary accent-filled surface.
 */
private fun accentOnColor(accent: Color): Color = Glass.faceTextColor(isLightBackground(accent))

/**
 * The [Shape] each [IconShape] previews as in the icon-shape swatch row.
 * [IconShape.SQUARE] and [IconShape.ORIGINAL] both preview as a plain
 * rectangle (real icon-cell rendering skips masking entirely for ORIGINAL,
 * which reads the same for a small square preview swatch as an actual square
 * mask) — the call site distinguishes them by fill instead: SQUARE renders
 * solid (a real colour-filled mask), ORIGINAL renders outline-only (no
 * masking/fill at all). A small local duplicate of `:feature:start`'s
 * `IconCellView.kt#toComposeShape` rather than a shared one: `IconShape`
 * lives in `:core:data` and `SquircleShape` in `:core:design`, and neither
 * core module depends on the other, so each consuming feature module (this
 * one, and `:feature:start`) maps the enum to a real `Shape` locally — the
 * same split already used for `TileFill`/`FontStyle`.
 */
private fun IconShape.previewShape(): Shape = when (this) {
    IconShape.CIRCLE -> CircleShape
    IconShape.SQUIRCLE -> SquircleShape()
    IconShape.ROUNDED -> RoundedCornerShape(percent = 30)
    IconShape.SQUARE -> RectangleShape
    IconShape.ORIGINAL -> RectangleShape
}

/** One accent swatch (prototype .swatches i / .swatches i.sel). */
@Composable
internal fun Swatch(
    color: Color,
    selected: Boolean,
    ring: Color,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .then(if (selected) Modifier.border(2.5.dp, ring).padding(4.dp) else Modifier)
            .background(color)
            .border(1.dp, Color.White.copy(alpha = 0.18f))
            .clickable(onClick = onClick),
    )
}
