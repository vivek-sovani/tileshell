package com.tileshell.core.data.settings

import com.tileshell.core.data.TileColors

enum class TileFill { FLAT, GRADIENT }
enum class FontStyle { SYSTEM, OUTFIT, NUNITO }

/**
 * Which cell renderer the Start grid uses (the "icons mode" arc, for a user
 * who wants a normal Android-style home screen instead of Windows Phone
 * tiles). [TILES] is the original WP tile grid, unchanged. [ICONS] shares the
 * exact same layout engine — persistence, gestures, folders, drawer, backup —
 * and only changes what a SMALL (1×1) cell renders: a shaped app icon with a
 * label beneath instead of a filled tile. A cell at MEDIUM or larger still
 * renders as a live tile/stack/folder exactly as in TILES mode either way —
 * this is derived purely from the tile's own size, not a second stored flag,
 * so live tiles, stacks and folders keep working in ICONS mode with no
 * separate code path, and switching styles rewrites nothing (a tile's stored
 * size is just ignored while the smaller renderer is active).
 */
enum class HomeStyle { TILES, ICONS }

/**
 * The mask applied to an app's own icon in ICONS home style (Personalize's
 * "icon shape" row, shown only while `homeStyle == ICONS`). [ORIGINAL] is
 * the fresh-install default — no masking, so a brand-new ICONS-mode install
 * looks exactly like today's real app icons until the user opts into a
 * shape. Tiles never take this setting — see `:core:design`'s `Squircle.kt`
 * doc comment for why tile corners stay on the existing `RoundedCornerShape`
 * instead of sharing this setting. The mapping from this enum to an actual
 * Compose `Shape` lives in `:feature:start` (the only module that needs both
 * this type and `:core:design`'s masking primitives), not here — this file
 * only ever holds the persisted value, matching [TileFill]/[FontStyle]/
 * [TileColorSource]/[HomeStyle] above.
 */
enum class IconShape { CIRCLE, SQUIRCLE, ROUNDED, SQUARE, ORIGINAL }

/**
 * How the Start grid closes gaps left by a removed/resized tile (user-selectable
 * "tile arrangement"): [DENSE] always repacks every tile toward the top-left on
 * every change (the launcher's original behaviour, matching the HTML prototype's
 * CSS `grid-auto-flow: dense`); [STICKY] mirrors real Windows Phone — a tile
 * stays at its anchored grid cell and a gap it leaves behind stays open until the
 * user drags something into it, except a *fully* empty row (no tile touching any
 * column), which always collapses. [FREE] is stickier still: nothing moves unless
 * the user moves it — no push-down on drop, and even a fully empty row stays open.
 * Dropping onto an occupied cell never displaces the tile(s) already there — the
 * dropped tile is redirected to the nearest free cell instead (see
 * `GridPacker.freePlacement`). [STICKY] and [FREE] are both "anchored" modes
 * for placement purposes (see `GridPacker.packSticky`'s `slotOf`); only [FREE]
 * skips the full-empty-row collapse and the push-down-on-drop/resize behaviour.
 * A new tile always appends after the current bottom row in every mode (never
 * backfills an earlier gap).
 */
enum class TilePackMode { DENSE, STICKY, FREE }

/** True for either mode that renders from a tile's anchored `gridSlot` (i.e. not [TilePackMode.DENSE]). */
val TilePackMode.isAnchored: Boolean get() = this != TilePackMode.DENSE

/**
 * Default colour for a tile that has no explicit per-tile override (FR-7):
 * [GLOBAL_ACCENT] paints every tile the single global accent; [APP_ICON] tints
 * each app tile with the dominant colour of its launcher icon (a freshly pinned
 * app then shows in its own brand colour); [WALLPAPER_ACCENT] tints every tile
 * with the same wallpaper-derived accent colour the feed/glance page and Quick
 * Panel already use (see `rememberFeedPalette`), so tiles, feed, and Quick
 * Panel all read as one coordinated palette. A per-tile override still wins.
 */
/**
 * Where tile colours come from. [MULTICOLOR] (2026-09-27) gives each tile its own
 * stored colour (`TileEntity.colorId`; the default layout's are grouped by kind), and is
 * what a fresh install and "reset start layout" switch on.
 */
enum class TileColorSource { GLOBAL_ACCENT, APP_ICON, WALLPAPER_ACCENT, MULTICOLOR }

/** See [LauncherSettings.monochromeIconTint]'s doc comment. */
enum class MonochromeIconTint { ACCENT, NEUTRAL }

/** See [LauncherSettings.appListStyle]'s doc comment. */
enum class AppListStyle { ICONS, TILES, GRID, TWO_COLUMNS }

/** Measuring units for weather, battery and health labels; AUTO follows the phone's region. */
enum class UnitSystem { AUTO, METRIC, IMPERIAL }

/** The dock's buttons: pinned apps between search and recents, or Windows Phone's back, start and search. */
enum class DockStyle { APPS, WINDOWS }

/** See [LauncherSettings.hubBackground]. */
enum class HubBackground { PLAIN, WALLPAPER, GLASS }

/** See [LauncherSettings.tileDepth]'s doc comment. */
enum class TileDepth { OFF, TILT, LIGHTING }

/**
 * Whether TileShell's own wallpaper (gradient or photo) is also pushed to the
 * real Android [android.app.WallpaperManager] — since this app draws its own
 * wallpaper entirely in-app, the actual system lock screen (drawn by the OS,
 * outside the launcher's control) otherwise never reflects it. [NONE] is the
 * default and matches every prior release's behaviour exactly (a purely
 * in-app wallpaper). Remembered across an automatic refresh (the Bing daily
 * worker, the wallpaper slideshow) so those keep the system wallpaper synced
 * too without asking again each time — only an interactive re-pick prompts.
 */
enum class WallpaperSyncTarget { NONE, HOME, LOCK, HOME_AND_LOCK }

/**
 * How often a live-data tile (stock, commodity, sports) re-polls its network
 * source, user-selectable per category (Personalize's "live data refresh").
 * [DEFAULT] keeps that category's own original interval — see each tile
 * file's own `*_REFRESH_MS` constant ([resolveMs]'s fallback) — the slower
 * fixed options exist purely as a battery/data tradeoff a user can opt into;
 * nothing about correctness depends on which one is picked. Stock/commodity
 * tiles also fold in `effectiveMarketRefreshMs` on top of whichever interval
 * this resolves to, slowing down further outside market hours regardless of
 * the chosen rate.
 */
enum class LiveRefreshRate { DEFAULT, EVERY_1_MIN, EVERY_5_MIN, EVERY_15_MIN, EVERY_30_MIN, EVERY_1_HOUR, EVERY_3_HOURS }

/** The interval, in milliseconds, this rate resolves to — [defaultMs] is the calling tile's own normal-case interval, substituted for [LiveRefreshRate.DEFAULT]. */
fun LiveRefreshRate.resolveMs(defaultMs: Long): Long = when (this) {
    LiveRefreshRate.DEFAULT -> defaultMs
    LiveRefreshRate.EVERY_1_MIN -> 60_000L
    LiveRefreshRate.EVERY_5_MIN -> 5 * 60_000L
    LiveRefreshRate.EVERY_15_MIN -> 15 * 60_000L
    LiveRefreshRate.EVERY_30_MIN -> 30 * 60_000L
    LiveRefreshRate.EVERY_1_HOUR -> 60 * 60_000L
    LiveRefreshRate.EVERY_3_HOURS -> 3 * 60 * 60_000L
}

/**
 * A background job's interval for this rate: the resolved interval, but never
 * below [floorMs] (Android runs periodic work at most every 15 minutes, and a
 * widget chain has its own minimum).
 */
fun LiveRefreshRate.backgroundMs(defaultMs: Long, floorMs: Long): Long = maxOf(floorMs, resolveMs(defaultMs))

/** Normal intervals the refresh settings' "default" stands for. */
const val WEATHER_DEFAULT_REFRESH_MS = 30 * 60_000L
const val NEWS_DEFAULT_REFRESH_MS = 30 * 60_000L
const val BACKGROUND_MIN_MS = 15 * 60_000L

/**
 * Persisted personalization (FR-7). Kept deliberately flat and framework-free so
 * it can be serialized by [SettingsCodec] and unit-tested without Android.
 *
 * @property followSystemTheme when true (default) the active theme follows the
 *   device dark-mode setting and [dark] is ignored for rendering; when false the
 *   manual [dark] choice is used. The manual choice is retained either way.
 * @property dark manual dark theme when true, light when false (prototype
 *   `state.theme`); only applied while [followSystemTheme] is false.
 * @property accentId one of the 14 [TileColors] ids — the single global accent
 *   (`state.accent`) used by app-list/chrome *and* every Start tile (one uniform
 *   tile colour across the Start screen, default blue; per-tile colourId ignored).
 * @property glass transparent-tile ("glass") mode on/off (`state.glass`); default
 *   off so a fresh install shows solid Nokia-blue tiles (the classic WP look)
 *   rather than a translucent glass fill.
 * @property transparency tile-transparency slider 0..1 feeding the alpha formula
 *   (`state.transparency`); only meaningful while [glass] is on.
 * @property blur blur-wallpaper toggle (`state.blur`)
 * @property wallpaperId id of the selected bundled gradient (`state.wall`), or
 *   `"none"` (mirrors `Wallpapers.NONE_ID` in `:core:design`, not imported here to
 *   avoid a cross-module dependency) for a flat theme-background fill — the
 *   default, so a fresh install has no wallpaper. Ignored while
 *   [customWallpaperUri] is set.
 * @property customWallpaperUri persisted content URI of a user-picked photo
 *   (`state.customWall`), or null for a bundled gradient. Also reused to hold the
 *   downloaded Bing image when [bingWallpaper] is on.
 * @property bingWallpaper when true the wallpaper is the Microsoft Bing image of
 *   the day, refreshed daily by `BingWallpaperWorker` into [customWallpaperUri].
 *   Selecting a bundled gradient or the user's own photo clears this flag.
 * @property tiledWallpaper "wallpaper behind tiles" mode: the screen goes dark and
 *   the wallpaper shows only *through* the tiles (each tile a window onto the same
 *   screen-anchored image), so all gaps/borders stay dark. WP photo-background look.
 * @property feedEnabled whether the left "feed" page (the 3rd pager page reached by
 *   swiping right from Start) is present. Default on; when off the pager clamps to
 *   Start⇄app-list and the feed surface is not composed.
 * @property wallpaperAlignX horizontal focal point for the custom wallpaper photo
 *   [0..1]: 0 = left edge visible, 0.5 = centred, 1 = right edge visible. Only
 *   meaningful while [customWallpaperUri] is set; ignored for bundled gradients.
 * @property wallpaperAlignY vertical focal point, same 0..1 scale.
 * @property wallpaperZoom zoom level applied on top of the cover-fit crop
 *   ([MIN_WALLPAPER_ZOOM]..[MAX_WALLPAPER_ZOOM], 1 = no zoom). Set from the crop
 *   overlay's pinch gesture; only meaningful while [customWallpaperUri] is set.
 * @property wallpaperSlideshowEnabled rotates [customWallpaperUri] through the
 *   photos in `WallpaperSlideshowStore` on a timer (`WallpaperSlideshowWorker`)
 *   instead of showing one fixed photo. Mutually exclusive with [bingWallpaper].
 * @property wallpaperSlideshowIntervalMin minutes between rotations
 *   ([MIN_SLIDESHOW_INTERVAL_MIN]..[MAX_SLIDESHOW_INTERVAL_MIN]; WorkManager's
 *   periodic-work floor is 15 min).
 * @property wallpaperSlideshowIndex index of the currently shown photo within
 *   the slideshow list, so the worker knows which one to advance past.
 * @property lockLayout when true, a long-press on Start never enters edit
 *   mode — no jiggle, no drag/resize/unpin/colour-picker — so the layout
 *   can't be changed by accident. Toggled from Personalize; unrelated to the
 *   settings-gear device screen lock.
 * @property userName the name shown in the feed's "good morning, `<name>`"
 *   greeting. Blank by default; best-effort auto-seeded once from the device's
 *   own contact profile (see `StartViewModel.init`), and freely editable from
 *   Personalize afterward. Blank renders the greeting with no name/comma.
 * @property liveTilesEnabled master on/off switch for live-tile flipping/
 *   updates (clock, weather, notifications, etc.). Default on; folded into
 *   the existing `rememberLiveTilesActive` gate alongside battery saver and
 *   system animation settings when off — a purely cosmetic pause, not a data
 *   toggle (badges/counts still update, only the flip animation stops).
 * @property feedNoBackground forces the feed/glance screen to a flat theme
 *   background (and the plain global accent for its cards/chrome) regardless
 *   of Start's own wallpaper choice — an independent opt-out, since the feed
 *   otherwise always shows a colour gradient synthesized from Start's
 *   wallpaper even when that wallpaper is a photo or stock gradient the user
 *   is happy to see behind Start's tiles but not behind the feed's text.
 * @property hideStatusBar hides the Android system status bar (clock/battery/
 *   signal strip) at the top of the screen while TileShell is in the
 *   foreground, like several other launchers offer. Default **on** — per
 *   explicit user request, this is the out-of-the-box look, not something
 *   that needs opting into from Personalize (the toggle there is only for
 *   anyone who wants the bar back). The bar can still be
 *   pulled down temporarily with a swipe from the top edge. Default off.
 */
data class LauncherSettings(
    val followSystemTheme: Boolean = true,
    val dark: Boolean = true,
    val accentId: String = "blue",
    val glass: Boolean = false,
    val transparency: Float = 0.55f,
    val blur: Boolean = false,
    val wallpaperId: String = "none",
    /** The stock gradient last chosen, kept while another wallpaper type is on so
     * picking "stock" again brings it back ("" = none chosen yet). */
    val lastStockWallpaperId: String = "",
    val customWallpaperUri: String? = null,
    val bingWallpaper: Boolean = false,
    val wallpaperSyncTarget: WallpaperSyncTarget = WallpaperSyncTarget.NONE,
    val tiledWallpaper: Boolean = false,
    /**
     * "Borderless" tile style: the tile paints no fill and no outline at all —
     * only its glyph/label/live-face content renders, directly over the
     * wallpaper. Mutually exclusive with [glass] and [tiledWallpaper] (all
     * three decide what a tile's own surface paints), so enabling one clears
     * the others — see `SettingsRepository.setBorderlessTiles`. Distinct from
     * [glass] at transparency 1.0, which still draws the hairline and still
     * tints by the tile's accent.
     */
    val borderlessTiles: Boolean = false,
    /**
     * "tinted" tile style: each tile is a quiet wash of its own colour (not the solid colour), with its glyph and text
     * in a light or deep shade of that colour. Mutually exclusive with [glass], [tiledWallpaper] and [borderlessTiles].
     */
    val tintedTiles: Boolean = false,
    /** How strong the [tintedTiles] wash is, 0..1 (0.5 is the default look). */
    val tintStrength: Float = 0.5f,
    /** Where tinted glass takes its colour from. */
    val glassColor: GlassColor = GlassColor.TILE,
    /**
     * Whether a tile draws its 1dp hairline outline. Only [glass] and
     * [tiledWallpaper] draw one at all (a solid accent tile and a
     * [borderlessTiles] tile never do), so this only has a visible effect in
     * those two styles; turning it off keeps the fill and drops just the edge
     * line, so adjacent tiles read as one continuous surface. Default on —
     * the original behaviour.
     */
    val tileOutline: Boolean = true,
    val feedEnabled: Boolean = true,
    val wallpaperAlignX: Float = 0.5f,
    val wallpaperAlignY: Float = 0.5f,
    val wallpaperZoom: Float = 1f,
    val wallpaperSlideshowEnabled: Boolean = false,
    val wallpaperSlideshowIntervalMin: Int = 30,
    val wallpaperSlideshowIndex: Int = 0,
    val cornerRadius: Float = 0f,
    /**
     * Gap between tiles in dp (FR-7). Default ≈ the prototype's tight WP spacing;
     * raising it gives a spaced "rounded-card" look. Surfaced in Personalize only
     * while tiles are fully rounded. Clamped 0..16 on decode.
     */
    val tileGap: Float = 3f,
    val tileColorSource: TileColorSource = TileColorSource.GLOBAL_ACCENT,
    val tileFill: TileFill = TileFill.FLAT,
    val fontStyle: FontStyle = FontStyle.OUTFIT,
    /**
     * Number of small-tile columns in the Start grid: 4 (default), 5, or 6.
     * Tile footprints stay constant (small 1, medium 2, wide 4 = 2× medium); a
     * larger count simply packs more columns of small tiles into a row. Clamped
     * to 4..6 on decode.
     */
    val columns: Int = DEFAULT_COLUMNS,
    /**
     * Gap-closing behaviour for the Start grid. Defaults to [TilePackMode.STICKY]
     * (windows phone style) per the user's own real-WP-device comparison — a
     * fresh install's default layout has no anchored tiles yet, so it renders
     * identically to dense packing until the user actually unpins/resizes/drags
     * something, at which point gaps start being preserved rather than repacked.
     */
    val tilePackMode: TilePackMode = TilePackMode.STICKY,
    /** Which cell renderer the Start grid uses — WP tiles, or Android-style icons. */
    val homeStyle: HomeStyle = HomeStyle.TILES,
    /** Icon mask applied in ICONS home style; unused in TILES. */
    val iconShape: IconShape = IconShape.ORIGINAL,
    /**
     * "Monochrome icons" (Nothing-OS-style unified icon theme): every app
     * icon renders as a flat glyph tinted to the current accent, instead of
     * its normal full-colour icon — on Start (both TILES and ICONS home
     * style), the app list, folder mini-grids, and live-tile "posted by"
     * corner badges. Prefers an app's own Android 13+ themed-icon layer
     * (`AdaptiveIconDrawable.monochrome`) when it declared one; otherwise a
     * silhouette is synthesized from the icon's own pixels (see
     * `core/design/Monochrome.kt#synthesizeMonochromeMask`), so coverage
     * isn't limited to the minority of apps that ship a real layer — see
     * DECISIONS.md "Themed icons: parked" for why the native-layer-only
     * version shipped once and was turned off, and the later entry that
     * added this synthesized fallback. Independent of [homeStyle]/
     * [iconShape] (a colour choice, not a shape one) and of [accentId]/
     * [tileColorSource] (the tint always follows the resolved accent at each
     * render site). Default off.
     */
    val themedIcons: Boolean = false,
    /** Tinted glass icons: each app's icon is a see-through wash of its own colour with its glyph in a shade of it (like [tintedTiles]). */
    val glassIcons: Boolean = false,
    /** Icons follow the tile style (tinted glass tiles give glass icons). Overrides [glassIcons] while on; chosen by "match tiles". */
    val iconsMatchTiles: Boolean = true,
    /**
     * When [themedIcons] is on, whether the glyph plate tints to the current
     * accent colour ([MonochromeIconTint.ACCENT], the default — matches
     * every other accent-tinted element) or to a fixed neutral black/white
     * that adapts to dark/light theme ([MonochromeIconTint.NEUTRAL]) — a
     * true monochrome, Nothing-OS-glyph look independent of whatever accent
     * colour is chosen elsewhere. User-requested as an explicit alternative
     * to the accent-tinted default. Unused while [themedIcons] is off.
     */
    val monochromeIconTint: MonochromeIconTint = MonochromeIconTint.ACCENT,
    /**
     * How the app list draws each app: [AppListStyle.ICONS] (default, every
     * release so far) shows the app's own icon, shaped by [homeStyle] /
     * [iconShape]; [AppListStyle.TILES] is the prototype's `.app-tile` — a
     * 44dp square accent plate with the app's glyph in a contrasting colour,
     * like a Windows Phone all-apps list; [AppListStyle.GRID] lays those square
     * tiles out four to a line with the name under each; [AppListStyle.TWO_COLUMNS]
     * puts the tiles style two to a line, a smaller square beside the name. Independent of [homeStyle] and of
     * [themedIcons] (which, when on, only decides the glyph's tint here).
     */
    val appListStyle: AppListStyle = AppListStyle.ICONS,
    /**
     * Category pivot: the app list opens as a Lumia-style pivot, with headers
     * "all · recent · <each category with apps>" (see `AppCategories`), and shows
     * one page at a time. Off (default) keeps the single alphabetical list. Works
     * with either [appListStyle].
     */
    val appListPivot: Boolean = false,
    /**
     * The category pivot's own groups, added by the user (lowercase names, in order); an app
     * is moved into one from its long-press menu. Ids are "c:" plus the name.
     */
    val appListCustomCategories: List<String> = emptyList(),
    /**
     * Apps the user moved to another pivot category: app key ("package/activity") to a
     * category id — a built-in [com.tileshell.core.data.AppCategories] id, a custom id
     * ("c:name") or "other" (forced into "other"). An app not in the map is classified
     * automatically.
     */
    val appCategoryOverrides: Map<String, String> = emptyMap(),
    /** Periodic background layout snapshot saves (for LayoutHistorySheet). */
    val autoBackupEnabled: Boolean = true,
    /** Hours between automatic snapshots: 1, 4, 6, 12, or 24. */
    val autoBackupIntervalHours: Int = 6,
    /** Optional edge-strip overlay: a thin row/column of app shortcuts at a screen edge. */
    val edgeStripEnabled: Boolean = false,
    val dockStyle: DockStyle = DockStyle.APPS,
    /** The dock hides itself after a few seconds; off keeps it on screen. */
    val dockAutoHide: Boolean = true,
    /** The dock also opens from a thin tab over other apps (accessibility service). */
    val dockOverApps: Boolean = false,
    /** Edge where the strip appears: "bottom" (horizontal) or "left" (vertical). */
    val edgeStripPosition: String = "bottom",
    /** Ordered package names shown in the edge strip, pipe-separated in the codec. */
    val edgeStripApps: List<String> = emptyList(),
    /** Wallpaper id for the strip background, or "none" for a semi-transparent surface. */
    val edgeStripBackgroundId: String = "none",
    /** Pull-tab handle pill weight: "thin" (subtle bar) or "thick" (bold bar). Panel height is constant. */
    val edgeStripHandleSize: String = "thick",
    val lockLayout: Boolean = false,
    val userName: String = "",
    val liveTilesEnabled: Boolean = true,
    val feedNoBackground: Boolean = false,
    val hideStatusBar: Boolean = true,
    /** A double tap on empty Start space turns the screen off (the same lock the quick panel's lock tile uses). */
    val doubleTapLock: Boolean = false,
    /** The people tile's photos turn over (a quick flip about the bubble's horizontal axis) when they change; off = a plain cut. */
    val peoplePhotoFlip: Boolean = true,
    /**
     * How much a pressed tile reads as a raised object: [TileDepth.OFF] (a plain tap, no movement), [TileDepth.TILT]
     * (the default, the Windows Phone press: the tile leans away from the finger and dips) or [TileDepth.LIGHTING]
     * (the same lean with a light edge, shade and sliding highlight on the plate, and the face floating a few px above it).
     */
    val tileDepth: TileDepth = TileDepth.TILT,
    /**
     * What a hub draws behind its content: [HubBackground.PLAIN] (the theme's flat colour, as always), the wallpaper under
     * a dimming veil, or [HubBackground.GLASS] (the wallpaper under a wash of the accent, with a sheen).
     */
    val hubBackground: HubBackground = HubBackground.PLAIN,
    /** Blur the wallpaper behind a hub (when [hubBackground] is not plain); separate from Start's own "blur wallpaper". */
    val hubBlur: Boolean = false,
    /** °C / km/h / km, or °F / mph / miles; [UnitSystem.AUTO] picks by the phone's region. */
    val unitSystem: UnitSystem = UnitSystem.AUTO,
    /**
     * Hubs and the sheets over Start take the colour the tiles take from the wallpaper (on, the default); off keeps
     * them on the chosen accent. Only matters while the tile colour source is the wallpaper.
     */
    val hubsFollowTiles: Boolean = true,
    /**
     * A photo wallpaper wider than the screen scrolls with the Start pages (the landscape
     * version) instead of sitting at the one portrait crop. Only has an effect with 2+ pages.
     */
    val wallpaperSpanPages: Boolean = false,
    /** Persisted Quick Panel tile order, pipe-separated ids in the codec (`QuickPanelTileSpec.id`). */
    val quickPanelTileOrder: List<String> = emptyList(),
    /** Persisted Quick Panel tile sizes as `"id:cols"` tokens, pipe-separated in the codec. */
    val quickPanelTileSizes: List<String> = emptyList(),
    /** The user's order of their favourites (contact lookup keys), used by
     * the People Hub favourites list and its tile. Starred contacts not in it
     * follow, alphabetically. */
    val favouritesOrder: List<String> = emptyList(),
    /** Favourites the user took off the favourites tile (lookup keys). */
    val favouritesOffTile: List<String> = emptyList(),
    /** Auto-clear completed tasks once a day (never touches unchecked tasks). */
    val taskAutoClearDaily: Boolean = true,
    /** How often stock tiles re-poll — see [LiveRefreshRate]. */
    val stockRefreshRate: LiveRefreshRate = LiveRefreshRate.DEFAULT,
    /** How often commodity/currency tiles re-poll — see [LiveRefreshRate]. */
    val commodityRefreshRate: LiveRefreshRate = LiveRefreshRate.DEFAULT,
    /** How often sports tiles re-poll — see [LiveRefreshRate]. */
    val sportsRefreshRate: LiveRefreshRate = LiveRefreshRate.DEFAULT,
    /** How often the weather forecast is fetched — see [LiveRefreshRate]. */
    val weatherRefreshRate: LiveRefreshRate = LiveRefreshRate.DEFAULT,
    /** How often news feeds are fetched — see [LiveRefreshRate]. */
    val newsRefreshRate: LiveRefreshRate = LiveRefreshRate.DEFAULT,
) {
    companion object {
        const val DEFAULT_COLUMNS = 5
        const val MIN_COLUMNS = 4
        const val MAX_COLUMNS = 6
        const val MIN_WALLPAPER_ZOOM = 1f
        const val MAX_WALLPAPER_ZOOM = 3f
        const val MIN_SLIDESHOW_INTERVAL_MIN = 15
        const val MAX_SLIDESHOW_INTERVAL_MIN = 180
        const val MAX_CATEGORY_NAME = 18

        /** A custom pivot category name: lowercase, trimmed, no separators, at most [MAX_CATEGORY_NAME] chars. */
        fun cleanCategoryName(raw: String): String =
            raw.replace(Regex("[|>=\\r\\n\\t]"), " ").trim().replace(Regex("\\s+"), " ")
                .lowercase().take(MAX_CATEGORY_NAME).trim()

        fun customCategoryId(name: String): String = "c:$name"
    }
}

/**
 * Tiny line-oriented `key=value` codec for [LauncherSettings]. Pure Kotlin (no
 * org.json, no protobuf toolchain) so the round-trip is JVM-unit-testable, and
 * tolerant: unknown keys, malformed lines, and out-of-range values fall back to
 * the defaults rather than throwing (a corrupt store reads as defaults). The
 * value runs to the end of the line, so content URIs (which may contain `=`)
 * round-trip intact.
 */
object SettingsCodec {
    // Contact lookup keys are opaque, so each is URL-encoded to keep "|" and
    // newlines out of the line.
    private fun encodeKeys(keys: List<String>): String =
        keys.joinToString("|") { java.net.URLEncoder.encode(it, "UTF-8") }

    private fun decodeKeys(value: String): List<String> =
        if (value.isEmpty()) emptyList()
        else value.split("|").filter { it.isNotBlank() }.mapNotNull {
            runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrNull()
        }


    fun encode(settings: LauncherSettings): String = buildString {
        append("followSystemTheme=").append(settings.followSystemTheme).append('\n')
        append("dark=").append(settings.dark).append('\n')
        append("accent=").append(settings.accentId).append('\n')
        append("glass=").append(settings.glass).append('\n')
        append("transparency=").append(settings.transparency).append('\n')
        append("blur=").append(settings.blur).append('\n')
        append("wallpaper=").append(settings.wallpaperId).append('\n')
        append("lastStockWallpaper=").append(settings.lastStockWallpaperId).append('\n')
        append("customWallpaper=").append(settings.customWallpaperUri.orEmpty()).append('\n')
        append("bingWallpaper=").append(settings.bingWallpaper).append('\n')
        append("wallpaperSyncTarget=").append(settings.wallpaperSyncTarget.name).append('\n')
        append("tiledWallpaper=").append(settings.tiledWallpaper).append('\n')
        append("borderlessTiles=").append(settings.borderlessTiles).append('\n')
        append("tintedTiles=").append(settings.tintedTiles).append('\n')
        append("tintStrength=").append(settings.tintStrength).append('\n')
        append("glassColor=").append(settings.glassColor.name).append('\n')
        append("tileOutline=").append(settings.tileOutline).append('\n')
        append("feedEnabled=").append(settings.feedEnabled).append('\n')
        append("wallAlignX=").append(settings.wallpaperAlignX).append('\n')
        append("wallAlignY=").append(settings.wallpaperAlignY).append('\n')
        append("wallZoom=").append(settings.wallpaperZoom).append('\n')
        append("slideshowEnabled=").append(settings.wallpaperSlideshowEnabled).append('\n')
        append("slideshowInterval=").append(settings.wallpaperSlideshowIntervalMin).append('\n')
        append("slideshowIndex=").append(settings.wallpaperSlideshowIndex).append('\n')
        append("cornerRadius=").append(settings.cornerRadius).append('\n')
        append("tileGap=").append(settings.tileGap).append('\n')
        append("tileColorSource=").append(settings.tileColorSource.name).append('\n')
        append("tileFill=").append(settings.tileFill.name).append('\n')
        append("fontStyle=").append(settings.fontStyle.name).append('\n')
        append("columns=").append(settings.columns).append('\n')
        append("tilePackMode=").append(settings.tilePackMode.name).append('\n')
        append("homeStyle=").append(settings.homeStyle.name).append('\n')
        append("iconShape=").append(settings.iconShape.name).append('\n')
        append("themedIcons=").append(settings.themedIcons).append('\n')
        append("glassIcons=").append(settings.glassIcons).append('\n')
        append("iconsMatchTiles=").append(settings.iconsMatchTiles).append('\n')
        append("monochromeIconTint=").append(settings.monochromeIconTint.name).append('\n')
        append("appListStyle=").append(settings.appListStyle.name).append('\n')
        append("appListPivot=").append(settings.appListPivot).append('\n')
        append("appListCustomCategories=").append(settings.appListCustomCategories.joinToString("|")).append('\n')
        append("appCategoryOverrides=")
            .append(settings.appCategoryOverrides.entries.joinToString("|") { it.key + ">" + it.value }).append('\n')
        append("autoBackup=").append(settings.autoBackupEnabled).append('\n')
        append("autoBackupInterval=").append(settings.autoBackupIntervalHours).append('\n')
        append("edgeStripEnabled=").append(settings.edgeStripEnabled).append('\n')
        append("dockStyle=").append(settings.dockStyle.name).append('\n')
        append("dockAutoHide=").append(settings.dockAutoHide).append('\n')
        append("dockOverApps=").append(settings.dockOverApps).append('\n')
        append("edgeStripPosition=").append(settings.edgeStripPosition).append('\n')
        append("edgeStripApps=").append(settings.edgeStripApps.joinToString("|")).append('\n')
        append("edgeStripBg=").append(settings.edgeStripBackgroundId).append('\n')
        append("edgeStripHandleSize=").append(settings.edgeStripHandleSize).append('\n')
        append("lockLayout=").append(settings.lockLayout).append('\n')
        append("userName=").append(settings.userName).append('\n')
        append("liveTiles=").append(settings.liveTilesEnabled).append('\n')
        append("feedNoBg=").append(settings.feedNoBackground).append('\n')
        append("hideStatusBar=").append(settings.hideStatusBar).append('\n')
        append("doubleTapLock=").append(settings.doubleTapLock).append('\n')
        append("peoplePhotoFlip=").append(settings.peoplePhotoFlip).append('\n')
        append("tileDepth=").append(settings.tileDepth.name).append('\n')
        append("hubBackground=").append(settings.hubBackground.name).append('\n')
        append("hubBlur=").append(settings.hubBlur).append('\n')
        append("unitSystem=").append(settings.unitSystem.name).append('\n')
        append("hubsFollowTiles=").append(settings.hubsFollowTiles).append('\n')
        append("wallpaperSpanPages=").append(settings.wallpaperSpanPages).append('\n')
        append("quickPanelOrder=").append(settings.quickPanelTileOrder.joinToString("|")).append('\n')
        append("quickPanelSizes=").append(settings.quickPanelTileSizes.joinToString("|")).append('\n')
        append("favOrder=").append(encodeKeys(settings.favouritesOrder)).append('\n')
        append("favOffTile=").append(encodeKeys(settings.favouritesOffTile)).append('\n')
        append("taskAutoClearDaily=").append(settings.taskAutoClearDaily).append('\n')
        append("stockRefreshRate=").append(settings.stockRefreshRate.name).append('\n')
        append("commodityRefreshRate=").append(settings.commodityRefreshRate.name).append('\n')
        append("sportsRefreshRate=").append(settings.sportsRefreshRate.name).append('\n')
        append("weatherRefreshRate=").append(settings.weatherRefreshRate.name).append('\n')
        append("newsRefreshRate=").append(settings.newsRefreshRate.name)
    }

    fun decode(text: String): LauncherSettings {
        val d = LauncherSettings()
        var followSystemTheme = d.followSystemTheme
        var dark = d.dark
        var accentId = d.accentId
        var glass = d.glass
        var transparency = d.transparency
        var blur = d.blur
        var wallpaperId = d.wallpaperId
        var lastStockWallpaperId = d.lastStockWallpaperId
        var customWallpaperUri = d.customWallpaperUri
        var bingWallpaper = d.bingWallpaper
        var wallpaperSyncTarget = d.wallpaperSyncTarget
        var tiledWallpaper = d.tiledWallpaper
        var borderlessTiles = d.borderlessTiles
        var tintedTiles = d.tintedTiles
        var tintStrength = d.tintStrength
        var glassColor = d.glassColor
        var tileOutline = d.tileOutline
        var feedEnabled = d.feedEnabled
        var wallpaperAlignX = d.wallpaperAlignX
        var wallpaperAlignY = d.wallpaperAlignY
        var wallpaperZoom = d.wallpaperZoom
        var wallpaperSlideshowEnabled = d.wallpaperSlideshowEnabled
        var wallpaperSlideshowIntervalMin = d.wallpaperSlideshowIntervalMin
        var wallpaperSlideshowIndex = d.wallpaperSlideshowIndex
        var cornerRadius = d.cornerRadius
        var tileGap = d.tileGap
        var tileColorSource = d.tileColorSource
        var tileFill = d.tileFill
        var fontStyle = d.fontStyle
        var columns = d.columns
        var tilePackMode = d.tilePackMode
        var homeStyle = d.homeStyle
        var iconShape = d.iconShape
        var themedIcons = d.themedIcons
        var glassIcons = d.glassIcons
        var iconsMatchTiles: Boolean? = null
        var monochromeIconTint = d.monochromeIconTint
        var appListStyle = d.appListStyle
        var appListPivot = d.appListPivot
        var appListCustomCategories = d.appListCustomCategories
        var appCategoryOverrides = d.appCategoryOverrides
        var autoBackupEnabled = d.autoBackupEnabled
        var autoBackupIntervalHours = d.autoBackupIntervalHours
        var edgeStripEnabled = d.edgeStripEnabled
        var dockStyle = d.dockStyle
        var dockAutoHide = d.dockAutoHide
        var dockOverApps = d.dockOverApps
        var edgeStripPosition = d.edgeStripPosition
        var edgeStripApps = d.edgeStripApps
        var edgeStripBackgroundId = d.edgeStripBackgroundId
        var edgeStripHandleSize = d.edgeStripHandleSize
        var lockLayout = d.lockLayout
        var userName = d.userName
        var liveTilesEnabled = d.liveTilesEnabled
        var feedNoBackground = d.feedNoBackground
        var hideStatusBar = d.hideStatusBar
        var doubleTapLock = d.doubleTapLock
        var peoplePhotoFlip = d.peoplePhotoFlip
        var tileDepth = d.tileDepth
        var hubBackground = d.hubBackground
        var hubBlur = d.hubBlur
        var unitSystem = d.unitSystem
        var hubsFollowTiles = d.hubsFollowTiles
        var wallpaperSpanPages = d.wallpaperSpanPages
        var quickPanelTileOrder = d.quickPanelTileOrder
        var quickPanelTileSizes = d.quickPanelTileSizes
        var favouritesOrder = d.favouritesOrder
        var favouritesOffTile = d.favouritesOffTile
        var taskAutoClearDaily = d.taskAutoClearDaily
        var stockRefreshRate = d.stockRefreshRate
        var commodityRefreshRate = d.commodityRefreshRate
        var sportsRefreshRate = d.sportsRefreshRate
        var weatherRefreshRate = d.weatherRefreshRate
        var newsRefreshRate = d.newsRefreshRate
        text.lineSequence().forEach { line ->
            val sep = line.indexOf('=')
            if (sep <= 0) return@forEach
            val key = line.substring(0, sep).trim()
            val value = line.substring(sep + 1).trim()
            when (key) {
                "followSystemTheme" -> followSystemTheme = value.toBooleanStrictOrNull() ?: followSystemTheme
                "dark" -> dark = value.toBooleanStrictOrNull() ?: dark
                "accent" -> if (value in TileColors.IDS) accentId = value
                "glass" -> glass = value.toBooleanStrictOrNull() ?: glass
                "transparency" -> value.toFloatOrNull()?.let { transparency = it.coerceIn(0f, 1f) }
                "blur" -> blur = value.toBooleanStrictOrNull() ?: blur
                "wallpaper" -> if (value.isNotEmpty()) wallpaperId = value
                "lastStockWallpaper" -> lastStockWallpaperId = value
                "customWallpaper" -> customWallpaperUri = value.ifEmpty { null }
                "bingWallpaper" -> bingWallpaper = value.toBooleanStrictOrNull() ?: bingWallpaper
                "wallpaperSyncTarget" ->
                    WallpaperSyncTarget.entries.find { it.name == value }?.let { wallpaperSyncTarget = it }
                "tiledWallpaper" -> tiledWallpaper = value.toBooleanStrictOrNull() ?: tiledWallpaper
                "borderlessTiles" -> borderlessTiles = value.toBooleanStrictOrNull() ?: borderlessTiles
                "tintedTiles" -> tintedTiles = value.toBooleanStrictOrNull() ?: tintedTiles
                "tintStrength" -> value.toFloatOrNull()?.let { tintStrength = it.coerceIn(0f, 1f) }
                "glassColor" -> glassColor = GlassColor.entries.firstOrNull { it.name == value } ?: glassColor
                "tileOutline" -> tileOutline = value.toBooleanStrictOrNull() ?: tileOutline
                "feedEnabled" -> feedEnabled = value.toBooleanStrictOrNull() ?: feedEnabled
                "wallAlignX" -> value.toFloatOrNull()?.let { wallpaperAlignX = it.coerceIn(0f, 1f) }
                "wallAlignY" -> value.toFloatOrNull()?.let { wallpaperAlignY = it.coerceIn(0f, 1f) }
                "wallZoom" -> value.toFloatOrNull()?.let {
                    wallpaperZoom = it.coerceIn(LauncherSettings.MIN_WALLPAPER_ZOOM, LauncherSettings.MAX_WALLPAPER_ZOOM)
                }
                "slideshowEnabled" -> wallpaperSlideshowEnabled =
                    value.toBooleanStrictOrNull() ?: wallpaperSlideshowEnabled
                "slideshowInterval" -> value.toIntOrNull()?.let {
                    wallpaperSlideshowIntervalMin = it.coerceIn(
                        LauncherSettings.MIN_SLIDESHOW_INTERVAL_MIN, LauncherSettings.MAX_SLIDESHOW_INTERVAL_MIN)
                }
                "slideshowIndex" -> value.toIntOrNull()?.let { wallpaperSlideshowIndex = it.coerceAtLeast(0) }
                "cornerRadius" -> value.toFloatOrNull()?.let { cornerRadius = it.coerceIn(0f, 20f) }
                "tileGap" -> value.toFloatOrNull()?.let { tileGap = it.coerceIn(0f, 16f) }
                "tileColorSource" ->
                    TileColorSource.entries.find { it.name == value }?.let { tileColorSource = it }
                "tileFill" -> TileFill.entries.find { it.name == value }?.let { tileFill = it }
                "fontStyle" -> FontStyle.entries.find { it.name == value }?.let { fontStyle = it }
                "columns" -> value.toIntOrNull()?.let {
                    columns = it.coerceIn(LauncherSettings.MIN_COLUMNS, LauncherSettings.MAX_COLUMNS)
                }
                "tilePackMode" -> TilePackMode.entries.find { it.name == value }?.let { tilePackMode = it }
                "homeStyle" -> HomeStyle.entries.find { it.name == value }?.let { homeStyle = it }
                "iconShape" -> IconShape.entries.find { it.name == value }?.let { iconShape = it }
                "themedIcons" -> themedIcons = value.toBooleanStrictOrNull() ?: themedIcons
                "glassIcons" -> glassIcons = value.toBooleanStrictOrNull() ?: glassIcons
                "iconsMatchTiles" -> iconsMatchTiles = value.toBooleanStrictOrNull()
                "monochromeIconTint" ->
                    MonochromeIconTint.entries.find { it.name == value }?.let { monochromeIconTint = it }
                "appListCustomCategories" -> appListCustomCategories = if (value.isEmpty()) emptyList()
                    // Cleaned and de-duplicated like the names the app itself makes: a hand-edited or foreign
                    // file with a repeated name would otherwise give two pages with one id (a duplicate lazy key).
                    else value.split("|").map(LauncherSettings::cleanCategoryName).filter { it.isNotEmpty() }.distinct()
                "appCategoryOverrides" -> appCategoryOverrides = if (value.isEmpty()) emptyMap()
                    else value.split("|").mapNotNull { e ->
                        val i = e.lastIndexOf('>')
                        if (i <= 0 || i == e.lastIndex) null else e.substring(0, i) to e.substring(i + 1)
                    }.toMap()
                "appListPivot" -> appListPivot = value.toBooleanStrictOrNull() ?: appListPivot
                "appListStyle" ->
                    AppListStyle.entries.find { it.name == value }?.let { appListStyle = it }
                "autoBackup" -> autoBackupEnabled = value.toBooleanStrictOrNull() ?: autoBackupEnabled
                "autoBackupInterval" -> value.toIntOrNull()?.let {
                    autoBackupIntervalHours = it.coerceIn(1, 24)
                }
                "edgeStripEnabled" -> edgeStripEnabled = value.toBooleanStrictOrNull() ?: edgeStripEnabled
                "dockStyle" -> dockStyle = DockStyle.entries.firstOrNull { it.name == value } ?: dockStyle
                "dockAutoHide" -> dockAutoHide = value.toBooleanStrictOrNull() ?: dockAutoHide
                "dockOverApps" -> dockOverApps = value.toBooleanStrictOrNull() ?: dockOverApps
                "edgeStripPosition" -> if (value == "bottom" || value == "left") edgeStripPosition = value
                "edgeStripApps" -> edgeStripApps = if (value.isEmpty()) emptyList()
                    // Cleaned and de-duplicated like the names the app itself makes: a hand-edited or foreign
                    // file with a repeated name would otherwise give two pages with one id (a duplicate lazy key).
                    else value.split("|").map(LauncherSettings::cleanCategoryName).filter { it.isNotEmpty() }.distinct()
                "edgeStripBg" -> if (value.isNotEmpty()) edgeStripBackgroundId = value
                "edgeStripHandleSize" -> if (value in setOf("thin", "thick")) edgeStripHandleSize = value
                "lockLayout" -> lockLayout = value.toBooleanStrictOrNull() ?: lockLayout
                "userName" -> userName = value
                "liveTiles" -> liveTilesEnabled = value.toBooleanStrictOrNull() ?: liveTilesEnabled
                "feedNoBg" -> feedNoBackground = value.toBooleanStrictOrNull() ?: feedNoBackground
                "hideStatusBar" -> hideStatusBar = value.toBooleanStrictOrNull() ?: hideStatusBar
                "doubleTapLock" -> doubleTapLock = value.toBooleanStrictOrNull() ?: doubleTapLock
                "peoplePhotoFlip" -> peoplePhotoFlip = value.toBooleanStrictOrNull() ?: peoplePhotoFlip
                "unitSystem" -> UnitSystem.entries.find { it.name == value }?.let { unitSystem = it }
                "tileDepth" -> TileDepth.entries.find { it.name == value }?.let { tileDepth = it }
                "hubBackground" -> HubBackground.entries.find { it.name == value }?.let { hubBackground = it }
                "hubBlur" -> hubBlur = value.toBooleanStrictOrNull() ?: hubBlur
                "hubsFollowTiles" -> hubsFollowTiles = value.toBooleanStrictOrNull() ?: hubsFollowTiles
                "wallpaperSpanPages" -> wallpaperSpanPages = value.toBooleanStrictOrNull() ?: wallpaperSpanPages
                "quickPanelOrder" -> quickPanelTileOrder = if (value.isEmpty()) emptyList()
                    // Cleaned and de-duplicated like the names the app itself makes: a hand-edited or foreign
                    // file with a repeated name would otherwise give two pages with one id (a duplicate lazy key).
                    else value.split("|").map(LauncherSettings::cleanCategoryName).filter { it.isNotEmpty() }.distinct()
                "quickPanelSizes" -> quickPanelTileSizes = if (value.isEmpty()) emptyList()
                    // Cleaned and de-duplicated like the names the app itself makes: a hand-edited or foreign
                    // file with a repeated name would otherwise give two pages with one id (a duplicate lazy key).
                    else value.split("|").map(LauncherSettings::cleanCategoryName).filter { it.isNotEmpty() }.distinct()
                "favOrder" -> favouritesOrder = decodeKeys(value)
                "favOffTile" -> favouritesOffTile = decodeKeys(value)
                "taskAutoClearDaily" -> taskAutoClearDaily =
                    value.toBooleanStrictOrNull() ?: taskAutoClearDaily
                "stockRefreshRate" ->
                    LiveRefreshRate.entries.find { it.name == value }?.let { stockRefreshRate = it }
                "commodityRefreshRate" ->
                    LiveRefreshRate.entries.find { it.name == value }?.let { commodityRefreshRate = it }
                "sportsRefreshRate" ->
                    LiveRefreshRate.entries.find { it.name == value }?.let { sportsRefreshRate = it }
                "weatherRefreshRate" ->
                    LiveRefreshRate.entries.find { it.name == value }?.let { weatherRefreshRate = it }
                "newsRefreshRate" ->
                    LiveRefreshRate.entries.find { it.name == value }?.let { newsRefreshRate = it }
            }
        }
        return LauncherSettings(
            followSystemTheme = followSystemTheme,
            dark = dark,
            accentId = accentId,
            glass = glass,
            transparency = transparency,
            blur = blur,
            wallpaperId = wallpaperId,
            lastStockWallpaperId = lastStockWallpaperId,
            customWallpaperUri = customWallpaperUri,
            bingWallpaper = bingWallpaper,
            wallpaperSyncTarget = wallpaperSyncTarget,
            tiledWallpaper = tiledWallpaper,
            borderlessTiles = borderlessTiles,
            tintedTiles = tintedTiles,
            tintStrength = tintStrength,
            glassColor = glassColor,
            tileOutline = tileOutline,
            feedEnabled = feedEnabled,
            wallpaperAlignX = wallpaperAlignX,
            wallpaperAlignY = wallpaperAlignY,
            wallpaperZoom = wallpaperZoom,
            wallpaperSlideshowEnabled = wallpaperSlideshowEnabled,
            wallpaperSlideshowIntervalMin = wallpaperSlideshowIntervalMin,
            wallpaperSlideshowIndex = wallpaperSlideshowIndex,
            cornerRadius = cornerRadius,
            tileGap = tileGap,
            tileColorSource = tileColorSource,
            tileFill = tileFill,
            fontStyle = fontStyle,
            columns = columns,
            tilePackMode = tilePackMode,
            homeStyle = homeStyle,
            iconShape = iconShape,
            themedIcons = themedIcons,
            glassIcons = glassIcons,
            // A file from before the option: an explicit glass / monochrome choice stays as chosen.
            iconsMatchTiles = iconsMatchTiles ?: !(glassIcons || themedIcons),
            monochromeIconTint = monochromeIconTint,
            appListStyle = appListStyle,
            appListPivot = appListPivot,
            appListCustomCategories = appListCustomCategories,
            appCategoryOverrides = appCategoryOverrides,
            autoBackupEnabled = autoBackupEnabled,
            autoBackupIntervalHours = autoBackupIntervalHours,
            edgeStripEnabled = edgeStripEnabled,
            dockStyle = dockStyle,
            dockAutoHide = dockAutoHide,
            dockOverApps = dockOverApps,
            edgeStripPosition = edgeStripPosition,
            edgeStripApps = edgeStripApps,
            edgeStripBackgroundId = edgeStripBackgroundId,
            edgeStripHandleSize = edgeStripHandleSize,
            lockLayout = lockLayout,
            userName = userName,
            liveTilesEnabled = liveTilesEnabled,
            feedNoBackground = feedNoBackground,
            hideStatusBar = hideStatusBar,
            doubleTapLock = doubleTapLock,
            peoplePhotoFlip = peoplePhotoFlip,
            tileDepth = tileDepth,
            hubBackground = hubBackground,
            hubBlur = hubBlur,
            unitSystem = unitSystem,
            hubsFollowTiles = hubsFollowTiles,
            wallpaperSpanPages = wallpaperSpanPages,
            quickPanelTileOrder = quickPanelTileOrder,
            quickPanelTileSizes = quickPanelTileSizes,
            favouritesOrder = favouritesOrder,
            favouritesOffTile = favouritesOffTile,
            taskAutoClearDaily = taskAutoClearDaily,
            stockRefreshRate = stockRefreshRate,
            commodityRefreshRate = commodityRefreshRate,
            sportsRefreshRate = sportsRefreshRate,
            weatherRefreshRate = weatherRefreshRate,
            newsRefreshRate = newsRefreshRate,
        )
    }
}


/** Where tinted glass takes its colour from: each tile's own, a smoky grey, the wallpaper's colour, the accent, or a frosted (blurred) wallpaper. */
enum class GlassColor { TILE, SMOKE, WALLPAPER, ACCENT, FROST }

/** How app icons are drawn: as they are, as tinted glass, or as flat monochrome glyphs. Stored as [LauncherSettings.glassIcons] / [LauncherSettings.themedIcons]. */
enum class IconStyle { MATCH_TILES, SOLID, TINTED_GLASS, MONOCHROME }

/** Whether app icons are drawn as tinted glass: the tile style when matching (or for monochrome icons, which also follow it), else the icon style choice. */
val LauncherSettings.glassIconsEffective: Boolean
    get() = if (iconsMatchTiles || themedIcons) tintedTiles else glassIcons

val LauncherSettings.iconStyle: IconStyle
    get() = when {
        iconsMatchTiles -> IconStyle.MATCH_TILES
        glassIcons -> IconStyle.TINTED_GLASS
        themedIcons -> IconStyle.MONOCHROME
        else -> IconStyle.SOLID
    }
