package com.tileshell.core.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import androidx.datastore.dataStore
import com.tileshell.core.data.TileColors
import kotlinx.coroutines.flow.Flow
import java.io.InputStream
import java.io.OutputStream

/**
 * Typed ("Proto"-style) DataStore serializer for [LauncherSettings]. Uses the
 * flat [SettingsCodec] text encoding rather than the protobuf toolchain — see
 * docs/DECISIONS.md (S17) — keeping the schema transactional, Flow-backed and
 * dependency-light. A new/missing store reads as [defaultValue]; a corrupt one
 * decodes tolerantly to the defaults.
 */
object SettingsSerializer : Serializer<LauncherSettings> {
    override val defaultValue = LauncherSettings()

    override suspend fun readFrom(input: InputStream): LauncherSettings =
        SettingsCodec.decode(input.readBytes().decodeToString())

    override suspend fun writeTo(t: LauncherSettings, output: OutputStream) {
        output.write(SettingsCodec.encode(t).encodeToByteArray())
    }
}

private val Context.settingsDataStore: DataStore<LauncherSettings> by dataStore(
    fileName = "launcher_settings.pb",
    serializer = SettingsSerializer,
)

/**
 * Reads and writes the personalization settings (FR-7). All writes are
 * transactional through DataStore; the [settings] flow emits the live value so
 * the UI re-applies theme/accent the instant a setter lands.
 */
class SettingsRepository(private val store: DataStore<LauncherSettings>) {

    val settings: Flow<LauncherSettings> = store.data

    suspend fun setDark(dark: Boolean) {
        store.updateData { it.copy(dark = dark) }
    }

    /** Sets the global accent; ignores ids outside the 14-colour palette. */
    suspend fun setAccent(accentId: String) {
        if (accentId !in TileColors.IDS) return
        store.updateData { it.copy(accentId = accentId) }
    }

    /**
     * Toggle transparent-tile ("glass") mode (FR-7). Mutually exclusive with
     * [tiledWallpaper] — both paint a tile's fill (glass tint vs. a window onto the
     * wallpaper), so enabling one turns the other off rather than leaving a toggle
     * on that silently has no visible effect.
     */
    suspend fun setGlass(glass: Boolean) {
        store.updateData {
            if (glass) {
                it.copy(glass = true, tiledWallpaper = false, borderlessTiles = false, tintedTiles = false)
            } else {
                it.copy(glass = false)
            }
        }
    }

    /**
     * Toggle "borderless" tile mode (no fill, no outline — only the tile's own
     * content over the wallpaper). Mutually exclusive with [glass] and
     * [tiledWallpaper] for the same reason those two are with each other: all
     * three decide what a tile's surface paints, so leaving two on would leave
     * one silently doing nothing.
     */
    suspend fun setBorderlessTiles(on: Boolean) {
        store.updateData {
            if (on) {
                it.copy(borderlessTiles = true, glass = false, tiledWallpaper = false, tintedTiles = false)
            } else {
                it.copy(borderlessTiles = false)
            }
        }
    }

    suspend fun setGlassColor(color: GlassColor) {
        store.updateData { it.copy(glassColor = color) }
    }

    /** Set how strong the "tinted" wash is; clamped to 0..1. */
    suspend fun setTintStrength(strength: Float) {
        store.updateData { it.copy(tintStrength = strength.coerceIn(0f, 1f)) }
    }

    /** Toggle the "tinted" tile style; mutually exclusive with the other tile surface styles. */
    suspend fun setTintedTiles(on: Boolean) {
        store.updateData {
            if (on) {
                it.copy(tintedTiles = true, glass = false, tiledWallpaper = false, borderlessTiles = false)
            } else {
                it.copy(tintedTiles = false)
            }
        }
    }

    /**
     * Toggle the 1dp hairline outline drawn around a glass / "behind tiles"
     * tile. Independent of which background style is active (a solid or
     * borderless tile never draws one either way), so it is remembered across
     * a style switch.
     */
    suspend fun setTileOutline(on: Boolean) {
        store.updateData { it.copy(tileOutline = on) }
    }

    /** Set the tile-transparency slider value; clamped to 0..1. */
    suspend fun setTransparency(transparency: Float) {
        store.updateData { it.copy(transparency = transparency.coerceIn(0f, 1f)) }
    }

    /** Toggle the blur-wallpaper effect (FR-7). */
    suspend fun setBlur(blur: Boolean) {
        store.updateData { it.copy(blur = blur) }
    }

    /** Select a bundled gradient wallpaper, clearing any custom/Bing/slideshow photo and resetting crop. */
    suspend fun setWallpaper(wallpaperId: String) {
        store.updateData {
            it.copy(wallpaperId = wallpaperId, customWallpaperUri = null, bingWallpaper = false,
                lastStockWallpaperId = if (wallpaperId != "none") wallpaperId else it.lastStockWallpaperId,
                wallpaperSlideshowEnabled = false,
                wallpaperAlignX = 0.5f, wallpaperAlignY = 0.5f, wallpaperZoom = 1f)
        }
    }

    /** Set a user-picked custom wallpaper with its focal-point alignment and zoom (FR-7). */
    suspend fun setCustomWallpaper(uri: String, alignX: Float = 0.5f, alignY: Float = 0.5f, zoom: Float = 1f) {
        store.updateData {
            it.copy(customWallpaperUri = uri, bingWallpaper = false, wallpaperSlideshowEnabled = false,
                wallpaperAlignX = alignX.coerceIn(0f, 1f),
                wallpaperAlignY = alignY.coerceIn(0f, 1f),
                wallpaperZoom = zoom.coerceIn(LauncherSettings.MIN_WALLPAPER_ZOOM, LauncherSettings.MAX_WALLPAPER_ZOOM))
        }
    }

    /**
     * Turn the Microsoft Bing image-of-the-day wallpaper on or off. Turning it on
     * only flips the flag (the centred image arrives once `BingWallpaperWorker`
     * downloads it via [setBingImage]) and turns the slideshow off (the two photo
     * sources are mutually exclusive); turning it off clears the downloaded photo
     * so the previously selected gradient ([wallpaperId]) shows again.
     */
    suspend fun setBingWallpaper(on: Boolean) {
        store.updateData {
            if (on) it.copy(bingWallpaper = true, wallpaperSlideshowEnabled = false)
            else it.copy(bingWallpaper = false, customWallpaperUri = null,
                wallpaperAlignX = 0.5f, wallpaperAlignY = 0.5f, wallpaperZoom = 1f)
        }
    }

    /**
     * Remember which real Android surface(s) — [WallpaperSyncTarget.HOME]/[LOCK]/
     * [HOME_AND_LOCK], or [WallpaperSyncTarget.NONE] to stop — TileShell's own
     * wallpaper should also be pushed to. Purely a preference; the actual
     * `WallpaperManager` push happens at the call site (`SystemWallpaperSync`),
     * since that needs a real `Context` this pure repository doesn't have.
     */
    suspend fun setWallpaperSyncTarget(target: WallpaperSyncTarget) {
        store.updateData { it.copy(wallpaperSyncTarget = target) }
    }

    /**
     * Store the freshly downloaded Bing image URI (called by `BingWallpaperWorker`).
     * No-ops if the user has since turned Bing off, so a late download can't
     * resurrect the wallpaper after it was dismissed.
     */
    suspend fun setBingImage(uri: String) {
        store.updateData {
            // Keep the user's chosen framing (alignX/Y/zoom) across daily refreshes.
            if (!it.bingWallpaper) it else it.copy(customWallpaperUri = uri)
        }
    }

    /**
     * Pin a specific image from the Bing history viewer (called by
     * `BingWallpaperWorker`'s "pin this day" path). Unlike [setCustomWallpaper],
     * this *keeps* [LauncherSettings.bingWallpaper] on rather than switching to a
     * plain fixed photo — the user reached this picker from within Bing mode, so
     * the personalize wallpaper-type selector should keep showing "bing", not
     * silently reclassify to "photo". The daily worker will still refresh over it
     * on its next scheduled run, same as any other day's Bing image.
     */
    suspend fun setPinnedBingImage(uri: String) {
        store.updateData {
            it.copy(customWallpaperUri = uri, bingWallpaper = true, wallpaperSlideshowEnabled = false,
                wallpaperAlignX = 0.5f, wallpaperAlignY = 0.5f, wallpaperZoom = 1f)
        }
    }

    /** Update the focal-point alignment and zoom of the current custom wallpaper. */
    suspend fun setWallpaperAlignment(alignX: Float, alignY: Float, zoom: Float = 1f) {
        store.updateData {
            it.copy(wallpaperAlignX = alignX.coerceIn(0f, 1f),
                wallpaperAlignY = alignY.coerceIn(0f, 1f),
                wallpaperZoom = zoom.coerceIn(LauncherSettings.MIN_WALLPAPER_ZOOM, LauncherSettings.MAX_WALLPAPER_ZOOM))
        }
    }

    /**
     * Remove all wallpaper (custom/Bing/slideshow photo + gradient), leaving the theme bg colour.
     * The gradient in use is remembered ([LauncherSettings.lastStockWallpaperId]) so "stock"
     * brings it back; the photo and slides are kept by their own stores.
     */
    suspend fun clearWallpaper() {
        store.updateData {
            it.copy(wallpaperId = "none",
                lastStockWallpaperId = if (it.wallpaperId != "none") it.wallpaperId else it.lastStockWallpaperId, customWallpaperUri = null, bingWallpaper = false,
                wallpaperSlideshowEnabled = false)
        }
    }

    /**
     * Turn the wallpaper slideshow on or off — rotates [LauncherSettings.customWallpaperUri]
     * through `WallpaperSlideshowStore`'s photos on a timer instead of a single fixed
     * photo. Mutually exclusive with [bingWallpaper]. The caller (StartViewModel) is
     * responsible for scheduling/cancelling `WallpaperSlideshowWorker` and for applying
     * the first photo immediately on enable, same division of responsibility as
     * [setBingWallpaper]/`BingWallpaperWorker`.
     */
    suspend fun setWallpaperSlideshowEnabled(enabled: Boolean) {
        store.updateData {
            // Turning slides on drops the photo/Bing image shown before, so the
            // two never mix; the first slide (if any) is set right after.
            if (enabled) it.copy(wallpaperSlideshowEnabled = true, bingWallpaper = false, customWallpaperUri = null)
            else it.copy(wallpaperSlideshowEnabled = false)
        }
    }

    /** Set the slideshow rotation interval in minutes; clamped to WorkManager's periodic floor. */
    suspend fun setWallpaperSlideshowInterval(minutes: Int) {
        store.updateData {
            it.copy(wallpaperSlideshowIntervalMin = minutes.coerceIn(
                LauncherSettings.MIN_SLIDESHOW_INTERVAL_MIN, LauncherSettings.MAX_SLIDESHOW_INTERVAL_MIN))
        }
    }

    /**
     * Advance the slideshow to [uri] at [index] (called by `WallpaperSlideshowWorker`
     * and from the UI when photos are (re)picked while the slideshow is already on).
     * Resets alignment/zoom to centred/1x since the crop of the previous photo rarely
     * suits a different one. No-ops if the slideshow has since been turned off.
     */
    /** Slides are on but none is left to show: no picture until more are added. */
    suspend fun clearWallpaperSlide() {
        store.updateData { if (it.wallpaperSlideshowEnabled) it.copy(customWallpaperUri = null, wallpaperSlideshowIndex = 0) else it }
    }

    suspend fun setWallpaperSlide(uri: String, index: Int) {
        store.updateData {
            if (!it.wallpaperSlideshowEnabled) it
            else it.copy(customWallpaperUri = uri, wallpaperSlideshowIndex = index,
                wallpaperAlignX = 0.5f, wallpaperAlignY = 0.5f, wallpaperZoom = 1f)
        }
    }

    /**
     * Toggle "wallpaper behind tiles" mode (the dark screen + show-through tiles).
     * Mutually exclusive with [glass] — see [setGlass].
     */
    suspend fun setTiledWallpaper(on: Boolean) {
        store.updateData {
            if (on) {
                it.copy(tiledWallpaper = true, glass = false, borderlessTiles = false, tintedTiles = false)
            } else {
                it.copy(tiledWallpaper = false)
            }
        }
    }

    /** Toggle the left "feed" page (the 3rd pager page reached by swiping right). */
    suspend fun setFeedEnabled(enabled: Boolean) {
        store.updateData { it.copy(feedEnabled = enabled) }
    }

    /** Set the name shown in the feed's "good morning, `<name>`" greeting. */
    suspend fun setUserName(name: String) {
        store.updateData { it.copy(userName = name) }
    }

    /** Master on/off switch for live-tile flipping/updates. */
    suspend fun setLiveTilesEnabled(enabled: Boolean) {
        store.updateData { it.copy(liveTilesEnabled = enabled) }
    }

    /** Forces the feed/glance screen to a flat background, independent of Start's wallpaper. */
    suspend fun setFeedNoBackground(noBackground: Boolean) {
        store.updateData { it.copy(feedNoBackground = noBackground) }
    }

    /** Hides the Android system status bar while TileShell is in the foreground. */
    suspend fun setDoubleTapLock(enabled: Boolean) {
        store.updateData { it.copy(doubleTapLock = enabled) }
    }

    /** See [LauncherSettings.wallpaperSpanPages]. */
    suspend fun setWallpaperSpanPages(enabled: Boolean) {
        store.updateData { it.copy(wallpaperSpanPages = enabled) }
    }

    /** See [LauncherSettings.hubsFollowTiles]. */
    suspend fun setHubsFollowTiles(enabled: Boolean) {
        store.updateData { it.copy(hubsFollowTiles = enabled) }
    }

    /** See [LauncherSettings.hubBlur]. */
    suspend fun setHubBlur(on: Boolean) {
        store.updateData { it.copy(hubBlur = on) }
    }

    /** See [LauncherSettings.hubBackground]. */
    suspend fun setHubBackground(mode: HubBackground) {
        store.updateData { it.copy(hubBackground = mode) }
    }

    /** See [LauncherSettings.tileDepth]. */
    suspend fun setTileDepth(depth: TileDepth) {
        store.updateData { it.copy(tileDepth = depth) }
    }

    /** See [LauncherSettings.unitSystem]. */
    suspend fun setUnitSystem(system: UnitSystem) {
        store.updateData { it.copy(unitSystem = system) }
    }

    /** See [LauncherSettings.peoplePhotoFlip]. */
    suspend fun setPeoplePhotoFlip(enabled: Boolean) {
        store.updateData { it.copy(peoplePhotoFlip = enabled) }
    }

    suspend fun setHideStatusBar(hidden: Boolean) {
        store.updateData { it.copy(hideStatusBar = hidden) }
    }

    /** Auto-clear completed tasks once a day (never touches unchecked tasks). */
    suspend fun setTaskAutoClearDaily(enabled: Boolean) {
        store.updateData { it.copy(taskAutoClearDaily = enabled) }
    }

    /** Toggle following the device dark-mode setting (vs. the manual [dark] choice). */
    suspend fun setFollowSystemTheme(follow: Boolean) {
        store.updateData { it.copy(followSystemTheme = follow) }
    }

    /** Set the tile corner radius (0–20 dp; matches the feed widget cards). */
    suspend fun setCornerRadius(radius: Float) {
        store.updateData { it.copy(cornerRadius = radius.coerceIn(0f, 20f)) }
    }

    /** Set the inter-tile gap (0–16 dp). */
    suspend fun setTileGap(gap: Float) {
        store.updateData { it.copy(tileGap = gap.coerceIn(0f, 16f)) }
    }

    /** Switch the default tile colour source (global accent vs app-icon colour). */
    suspend fun setTileColorSource(source: TileColorSource) {
        store.updateData { it.copy(tileColorSource = source) }
    }

    /**
     * Reset the tile-style controls (corner radius, spacing, grid columns, fill,
     * colour source, font) to their defaults, so a user who over-personalised can
     * recover. Theme, accent, glass and wallpaper are deliberate choices and kept.
     */
    suspend fun resetTileStyle() {
        val d = LauncherSettings()
        store.updateData {
            it.copy(
                cornerRadius = d.cornerRadius,
                tileGap = d.tileGap,
                columns = d.columns,
                tileFill = d.tileFill,
                tileColorSource = d.tileColorSource,
                fontStyle = d.fontStyle,
            )
        }
    }

    /** Switch tile fill between flat solid and diagonal gradient. */
    suspend fun setTileFill(fill: TileFill) {
        store.updateData { it.copy(tileFill = fill) }
    }

    /** Switch the UI font (system default, Outfit, or Nunito). */
    suspend fun setFontStyle(style: FontStyle) {
        store.updateData { it.copy(fontStyle = style) }
    }

    /** Set the Start grid column count (small-tile columns per row); clamped to 4..6. */
    suspend fun setColumns(columns: Int) {
        store.updateData {
            it.copy(columns = columns.coerceIn(
                LauncherSettings.MIN_COLUMNS, LauncherSettings.MAX_COLUMNS))
        }
    }

    /** Switch the Start grid's gap-closing behaviour (dense repack vs. WP-style sticky gaps). */
    suspend fun setTilePackMode(mode: TilePackMode) {
        store.updateData { it.copy(tilePackMode = mode) }
    }

    /** Switch the Start grid's cell renderer between WP tiles and Android-style icons. */
    suspend fun setHomeStyle(style: HomeStyle) {
        store.updateData { it.copy(homeStyle = style) }
    }

    /** How often stock tiles re-poll (Personalize's "live data refresh"). */
    suspend fun setStockRefreshRate(rate: LiveRefreshRate) {
        store.updateData { it.copy(stockRefreshRate = rate) }
    }

    /** How often commodity/currency tiles re-poll. */
    suspend fun setCommodityRefreshRate(rate: LiveRefreshRate) {
        store.updateData { it.copy(commodityRefreshRate = rate) }
    }

    /** How often sports tiles re-poll. */
    suspend fun setSportsRefreshRate(rate: LiveRefreshRate) {
        store.updateData { it.copy(sportsRefreshRate = rate) }
    }

    suspend fun setWeatherRefreshRate(rate: LiveRefreshRate) {
        store.updateData { it.copy(weatherRefreshRate = rate) }
    }

    suspend fun setNewsRefreshRate(rate: LiveRefreshRate) {
        store.updateData { it.copy(newsRefreshRate = rate) }
    }

    /** Set the icon mask used in ICONS home style. */
    suspend fun setIconShape(shape: IconShape) {
        store.updateData { it.copy(iconShape = shape) }
    }

    /** Use each app's themed/monochrome icon (tinted to the current accent) in the app list and on live-tile corner badges. */
    suspend fun setIconStyle(style: IconStyle) {
        store.updateData {
            it.copy(
                iconsMatchTiles = style == IconStyle.MATCH_TILES,
                glassIcons = style == IconStyle.TINTED_GLASS,
                themedIcons = style == IconStyle.MONOCHROME,
            )
        }
    }

    suspend fun setGlassIcons(enabled: Boolean) {
        store.updateData { it.copy(glassIcons = enabled) }
    }

    suspend fun setThemedIcons(enabled: Boolean) {
        store.updateData { it.copy(themedIcons = enabled) }
    }

    /** See [LauncherSettings.monochromeIconTint]'s doc comment. */
    suspend fun setMonochromeIconTint(tint: MonochromeIconTint) {
        store.updateData { it.copy(monochromeIconTint = tint) }
    }

    /** See [LauncherSettings.appListStyle]'s doc comment. */
    suspend fun setAppListStyle(style: AppListStyle) {
        store.updateData { it.copy(appListStyle = style) }
    }

    /** See [LauncherSettings.appListPivot]. */
    suspend fun setAppListPivot(enabled: Boolean) {
        store.updateData { it.copy(appListPivot = enabled) }
    }

    /**
     * Moves the app with [appKey] into pivot category [categoryId] (null = back to automatic).
     * See [LauncherSettings.appCategoryOverrides].
     */
    suspend fun setAppCategory(appKey: String, categoryId: String?) {
        store.updateData {
            it.copy(
                appCategoryOverrides = if (categoryId == null) it.appCategoryOverrides - appKey
                else it.appCategoryOverrides + (appKey to categoryId),
            )
        }
    }

    /** Adds a custom pivot category; returns its id, or null when the name is empty or already there. */
    suspend fun addCustomCategory(rawName: String): String? {
        val name = LauncherSettings.cleanCategoryName(rawName)
        if (name.isEmpty()) return null
        var id: String? = null
        store.updateData {
            if (name in it.appListCustomCategories) {
                id = LauncherSettings.customCategoryId(name)
                it
            } else {
                id = LauncherSettings.customCategoryId(name)
                it.copy(appListCustomCategories = it.appListCustomCategories + name)
            }
        }
        return id
    }

    /** Renames custom category [oldName] to [rawName]; its apps follow. Ignored when the new name is empty or taken. */
    suspend fun renameCustomCategory(oldName: String, rawName: String) {
        val name = LauncherSettings.cleanCategoryName(rawName)
        if (name.isEmpty() || name == oldName) return
        store.updateData {
            if (oldName !in it.appListCustomCategories || name in it.appListCustomCategories) it
            else {
                val oldId = LauncherSettings.customCategoryId(oldName)
                val newId = LauncherSettings.customCategoryId(name)
                it.copy(
                    appListCustomCategories = it.appListCustomCategories.map { c -> if (c == oldName) name else c },
                    appCategoryOverrides = it.appCategoryOverrides.mapValues { (_, v) -> if (v == oldId) newId else v },
                )
            }
        }
    }

    /** Deletes custom category [name]; the apps in it go back to their automatic category. */
    suspend fun deleteCustomCategory(name: String) {
        val id = LauncherSettings.customCategoryId(name)
        store.updateData {
            it.copy(
                appListCustomCategories = it.appListCustomCategories - name,
                appCategoryOverrides = it.appCategoryOverrides.filterValues { v -> v != id },
            )
        }
    }

    /** Replace all settings with a restored backup value atomically. */
    suspend fun restoreSettings(settings: LauncherSettings) {
        store.updateData { settings }
    }

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        store.updateData { it.copy(autoBackupEnabled = enabled) }
    }

    suspend fun setAutoBackupIntervalHours(hours: Int) {
        store.updateData { it.copy(autoBackupIntervalHours = hours.coerceIn(1, 24)) }
    }

    suspend fun setEdgeStripEnabled(enabled: Boolean) {
        store.updateData { it.copy(edgeStripEnabled = enabled) }
    }

    suspend fun setEdgeStripPosition(position: String) {
        store.updateData { it.copy(edgeStripPosition = position) }
    }

    suspend fun setEdgeStripApps(apps: List<String>) {
        store.updateData { it.copy(edgeStripApps = apps) }
    }

    /** The user's order of their favourites (lookup keys). */
    suspend fun setFavouritesOrder(order: List<String>) {
        store.updateData { it.copy(favouritesOrder = order) }
    }

    /** Shows [lookupKey] on the favourites tile, or takes it off. */
    suspend fun setFavouriteOnTile(lookupKey: String, onTile: Boolean) {
        store.updateData {
            it.copy(
                favouritesOffTile = if (onTile) it.favouritesOffTile - lookupKey
                else (it.favouritesOffTile + lookupKey).distinct(),
            )
        }
    }

    suspend fun setQuickPanelTileOrder(order: List<String>) {
        store.updateData { it.copy(quickPanelTileOrder = order) }
    }

    suspend fun setQuickPanelTileSizes(sizes: List<String>) {
        store.updateData { it.copy(quickPanelTileSizes = sizes) }
    }

    suspend fun setEdgeStripBackground(bgId: String) {
        store.updateData { it.copy(edgeStripBackgroundId = bgId) }
    }

    suspend fun setDockAutoHide(autoHide: Boolean) {
        store.updateData { it.copy(dockAutoHide = autoHide) }
    }

    suspend fun setDockOverApps(overApps: Boolean) {
        store.updateData { it.copy(dockOverApps = overApps) }
    }

    suspend fun setDockStyle(style: DockStyle) {
        store.updateData { it.copy(dockStyle = style) }
    }

    suspend fun setEdgeStripHandleSize(size: String) {
        if (size !in setOf("thin", "thick")) return
        store.updateData { it.copy(edgeStripHandleSize = size) }
    }

    /** Toggle "lock layout": while on, Start never enters edit mode on a long-press. */
    suspend fun setLockLayout(locked: Boolean) {
        store.updateData { it.copy(lockLayout = locked) }
    }

    companion object {
        fun create(context: Context): SettingsRepository =
            SettingsRepository(context.applicationContext.settingsDataStore)
    }
}
