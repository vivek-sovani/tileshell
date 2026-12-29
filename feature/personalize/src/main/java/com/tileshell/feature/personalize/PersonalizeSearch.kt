package com.tileshell.feature.personalize

/**
 * The searchable list of personalize settings and the matching behind personalize's
 * search. Pure (no Android or Compose) so it is unit-tested. Every row, including
 * those on sub-screens, has an entry with the everyday words people might type.
 */

/** The screen a setting that isn't on personalize's own panorama lives on. */
internal enum class SettingScreen(val title: String) {
    REFRESH_RATES("refresh rates"),
    FOLDERS("category folders"),
    DOCK("dock"),
    NEWS_REGION("news region"),
    PERMISSIONS("permissions"),
    HIDDEN_APPS("hidden apps"),
    SNAPSHOTS("snapshots"),
    BACKUP_FILE("backup file"),
    RESET("reset start layout"),
    GUIDE("guide"),
    ABOUT("about"),
}

internal sealed interface SettingDestination {
    /**
     * A place on the panorama: [section] (index into [PERSONALIZE_SECTIONS]), scrolled
     * to [row] when that row is showing, else to its [group].
     */
    data class Section(val section: Int, val group: String, val row: String? = null) : SettingDestination

    data class Screen(val screen: SettingScreen) : SettingDestination
}

/** What this phone / build actually shows; entries for absent rows are left out. */
internal data class SettingsAvailability(
    val keyboard: Boolean = true,
    val isDefaultLauncher: Boolean = false,
    val quickSettingsOffer: Boolean = true,
)

internal data class SettingEntry(
    val title: String,
    val destination: SettingDestination,
    /** Extra everyday words, space separated. */
    val keywords: String = "",
    /** Said under a row that only shows in some state. */
    val note: String = "",
    val available: (SettingsAvailability) -> Boolean = { true },
) {
    /** "tiles · tile style", shown under the title in results. */
    val path: String
        get() = when (val d = destination) {
            is SettingDestination.Section -> {
                val section = PERSONALIZE_SECTIONS[d.section]
                if (d.group == title) section else "$section · ${d.group}"
            }
            is SettingDestination.Screen ->
                if (d.screen.title == title) "opens its own screen" else d.screen.title
        }
}

/** The personalize panorama's sections, in swipe order. */
internal val PERSONALIZE_SECTIONS = listOf("colours", "tiles", "wallpaper", "start", "live", "glance", "system")

private const val COLOURS = 0
private const val TILES = 1
private const val WALLPAPER = 2
private const val START = 3
private const val LIVE = 4
private const val GLANCE = 5
private const val SYSTEM = 6

private fun entry(
    title: String,
    section: Int,
    group: String,
    keywords: String = "",
    row: String? = null,
    note: String = "",
    available: (SettingsAvailability) -> Boolean = { true },
) = SettingEntry(title, SettingDestination.Section(section, group, row), keywords, note, available)

private fun screen(title: String, screen: SettingScreen, keywords: String = "") =
    SettingEntry(title, SettingDestination.Screen(screen), keywords)

/** Every searchable setting, in the order they appear on screen. */
internal val PERSONALIZE_SETTINGS: List<SettingEntry> = listOf(
    // colours
    entry("theme", COLOURS, "theme", "dark light auto mode night day black white appearance system"),
    entry("accent colour", COLOURS, "accent colour", "color highlight blue red green orange purple pink shade tile colour"),
    entry("tile color source", COLOURS, "tile color source", "colour multicolour multicolor app icon wallpaper accent rainbow different tiles"),
    entry("hub colour", COLOURS, "hub colour", "color hubs sheets", note = "when tiles take the wallpaper's colour"),
    entry("hub background", COLOURS, "hub background", "plain wallpaper tinted glass behind hubs blur"),
    entry("typography", COLOURS, "typography", "font text typeface letters outfit nunito lettering"),
    // tiles
    entry("tile style", TILES, "tile style", "look appearance background transparent glass behind tiles widget cards tinted see through borderless"),
    entry("tile outline", TILES, "tile style", "border line edge frame", row = "tile outline", note = "transparent, behind tiles and tinted glass styles"),
    entry("tile transparency", TILES, "tile style", "opacity see through alpha faded", row = "tile transparency", note = "transparent and widget cards styles"),
    entry("glass colour", TILES, "tile style", "color tint smoke frost wallpaper accent", row = "glass colour", note = "tinted glass style"),
    entry("tint strength", TILES, "tile style", "how strong tinted glass opacity", row = "tint strength", note = "tinted glass style"),
    entry("blur wallpaper", TILES, "tile style", "blurry frosted soft background", row = "blur wallpaper"),
    entry("corner radius", TILES, "tile style", "rounded corners round square shape edges", row = "corner radius"),
    entry("tile spacing", TILES, "tile style", "gap gaps space between margin padding", row = "tile spacing"),
    entry("gradient fill", TILES, "tile style", "shading shaded fade flat", row = "gradient fill"),
    entry("units", TILES, "units", "celsius fahrenheit temperature degrees km miles metric imperial weather wind distance"),
    entry("tile depth", TILES, "tile depth", "tilt press animation lighting 3d movement effect"),
    entry("grid columns", TILES, "grid columns", "number of tiles across 4 5 6 size smaller bigger density column"),
    entry("arrangement", TILES, "arrangement", "sticky free dense gaps auto arrange move order layout empty space"),
    entry("reset tile style", TILES, "reset", "default restore undo colour font corners"),
    // wallpaper
    entry("wallpaper", WALLPAPER, "wallpaper", "background image picture none stock gradient change"),
    entry("photo wallpaper", WALLPAPER, "wallpaper", "background my own picture gallery image reframe adjust position crop landscape scroll"),
    entry("slideshow wallpaper", WALLPAPER, "wallpaper", "slides rotating changing photos interval home lock screen"),
    entry("bing daily wallpaper", WALLPAPER, "wallpaper", "bing image of the day new every day automatic refresh"),
    // start
    entry("home style", START, "home style", "tiles icons windows phone android launcher look"),
    entry("icon shape", START, "home style", "circle squircle rounded square original icons", row = "icon shape", note = "when home style is icons"),
    entry("icon style", START, "home style", "monochrome tinted glass solid icons colour match tiles", row = "icon style"),
    entry("app list style", START, "app list style", "all apps drawer icons tiles grid two columns list"),
    entry("category pivot", START, "app list style", "app list categories social media tabs headers groups recent", row = "category pivot"),
    entry("category folders", START, "folders & categories", "create folder group apps organise organize"),
    entry("dock", START, "dock", "edge strip quick launch shortcuts bar bottom favourites"),
    entry("lock layout", START, "layout", "freeze prevent moving accidental stop editing", row = "lock layout"),
    entry("edit start", START, "layout", "move resize remove tiles rearrange customise customize unpin", row = "edit start", note = "when the layout is not locked"),
    // live
    entry("live tile updates", LIVE, "live tiles", "flip flipping animation battery stop pause moving tiles", row = "live tile updates"),
    entry("flip people photos", LIVE, "live tiles", "contacts faces pictures animation people tile", row = "flip people photos"),
    entry("badges & live mail", LIVE, "live tiles", "notifications notification access unread count message preview dot", row = "badges & live mail"),
    entry("background activity", LIVE, "live tiles", "battery optimisation optimization exempt badges stopped working", row = "background activity", note = "until battery optimisation is turned off for tileshell"),
    entry("refresh rates", LIVE, "live data refresh", "how often update interval weather news stocks commodities sports battery data"),
    entry("live photos", LIVE, "live photos", "photo tile pictures slideshow gallery pin add remove"),
    // glance
    entry("show feed page", GLANCE, "feed & glance", "news glance page swipe right today turn off hide", row = "show feed page"),
    entry("glance background", GLANCE, "feed & glance", "no background flat feed wallpaper", row = "no background"),
    entry("your name", GLANCE, "feed & glance", "greeting hello good morning name", row = "your name"),
    entry("news region", GLANCE, "news region", "country language india headlines hindi marathi"),
    // system
    entry("permissions", SYSTEM, "permissions", "allow access contacts calendar location steps privacy"),
    entry("hidden apps", SYSTEM, "app visibility", "show unhide missing app not in list"),
    entry("default launcher", SYSTEM, "system", "home app set as home screen", row = "default launcher") { !it.isDefaultLauncher },
    entry("tileshell keyboard", SYSTEM, "system", "typing input keys marathi hindi swipe beta", row = "tileshell keyboard") { it.keyboard },
    entry("hide status bar", SYSTEM, "system", "full screen clock battery signal top notification bar", row = "hide status bar"),
    entry("double tap to lock", SYSTEM, "system", "screen off sleep turn off display", row = "double tap to lock"),
    entry("android settings", SYSTEM, "android settings", "phone device system settings wifi bluetooth"),
    entry("add to quick settings", SYSTEM, "android settings", "quick tile panel personalize button swipe down", row = "add to quick settings") { it.quickSettingsOffer },
    entry("how to personalize", SYSTEM, "help", "guide tutorial instructions manual learn"),
    entry("features & info", SYSTEM, "about", "about version what can it do credits"),
    // sub-screens
    screen("enable dock", SettingScreen.DOCK, "turn on edge strip quick launch"),
    screen("dock background and handle", SettingScreen.DOCK, "colour color handle size thin thick wallpaper"),
    screen("dock apps and order", SettingScreen.DOCK, "choose reorder shortcuts add remove"),
    screen("weather refresh rate", SettingScreen.REFRESH_RATES, "update how often forecast"),
    screen("news refresh rate", SettingScreen.REFRESH_RATES, "update how often headlines feed"),
    screen("stocks and commodities refresh rate", SettingScreen.REFRESH_RATES, "update how often market gold share price"),
    screen("sports refresh rate", SettingScreen.REFRESH_RATES, "update how often score cricket football"),
    screen("contacts permission", SettingScreen.PERMISSIONS, "people quick search allow access"),
    screen("calendar permission", SettingScreen.PERMISSIONS, "events meetings allow access"),
    screen("location permission", SettingScreen.PERMISSIONS, "gps weather sunrise allow access"),
    screen("physical activity permission", SettingScreen.PERMISSIONS, "steps walking health allow access"),
    screen("music & audio permission", SettingScreen.PERMISSIONS, "songs library allow access"),
    screen("notification permission", SettingScreen.PERMISSIONS, "notifications access badges previews music controls allow"),
    screen("usage access", SettingScreen.PERMISSIONS, "most used apps screen time permission"),
    screen("modify system settings", SettingScreen.PERMISSIONS, "brightness timeout quick panel permission"),
    screen("accessibility", SettingScreen.PERMISSIONS, "lock screen recents edge swipe permission"),
    screen("automatic snapshots", SettingScreen.SNAPSHOTS, "auto backup save layout daily frequency"),
    screen("save a snapshot now", SettingScreen.SNAPSHOTS, "backup layout restore point"),
    screen("restore a previous layout", SettingScreen.SNAPSHOTS, "history undo old tiles back recover lost"),
    screen("export a backup file", SettingScreen.BACKUP_FILE, "save transfer new phone google drive copy"),
    screen("restore from a backup file", SettingScreen.BACKUP_FILE, "import open transfer old phone"),
    screen("auto-export to a folder", SettingScreen.BACKUP_FILE, "automatic backup daily weekly drive"),
    screen("reset start layout", SettingScreen.RESET, "start over default wipe setup again first run factory"),
)

/** Words that carry no meaning in a question like "how do i change the font". */
private val FILLER = setOf(
    "a", "an", "the", "to", "of", "my", "i", "do", "how", "can", "is", "in", "on", "for", "and",
    "change", "setting", "settings", "set", "option", "turn",
)

private fun words(text: String): List<String> =
    text.lowercase().split(Regex("[^\\p{L}\\p{M}\\p{N}]+")).filter { it.isNotEmpty() }

/** "colour" and "color" are one word. */
private fun normal(word: String): String = word.replace("colour", "color")

/**
 * The query's words that must be found. Filler is dropped, unless that would
 * drop everything ("settings" alone still finds "android settings").
 */
internal fun searchTerms(query: String): List<String> {
    val all = words(query).map(::normal)
    return all.filterNot { it in FILLER }.ifEmpty { all }
}

/** How well one query word matches an entry: 0 when it doesn't. */
private fun score(term: String, title: List<String>, keywords: List<String>, path: List<String>): Int {
    fun hit(list: List<String>): Int = when {
        list.any { it == term } -> 3
        list.any { it.startsWith(term) } -> 2
        // A plural or longer form of a listed word: "fonts", "corners".
        list.any { it.length >= 4 && term.startsWith(it) && term.length - it.length <= 2 } -> 1
        else -> 0
    }
    val inTitle = hit(title)
    if (inTitle > 0) return 100 + inTitle
    val inKeywords = hit(keywords)
    if (inKeywords > 0) return 10 + inKeywords
    return hit(path)
}

/**
 * The settings matching [query], best first. Every word of the query has to be
 * found in the title, the everyday words or the place it lives; a title match
 * ranks above an everyday-word match, and ties keep the on-screen order.
 */
internal fun searchSettings(
    query: String,
    availability: SettingsAvailability = SettingsAvailability(),
    entries: List<SettingEntry> = PERSONALIZE_SETTINGS,
): List<SettingEntry> {
    val terms = searchTerms(query)
    if (terms.isEmpty()) return emptyList()
    val phrase = words(query).joinToString(" ", transform = ::normal)
    return entries
        .filter { it.available(availability) }
        .mapNotNull { entry ->
            val title = words(entry.title).map(::normal)
            val keywords = words(entry.keywords).map(::normal)
            val path = words(entry.path).map(::normal)
            val scores = terms.map { score(it, title, keywords, path) }
            if (scores.any { it == 0 }) return@mapNotNull null
            val titleText = title.joinToString(" ")
            val bonus = when {
                titleText == phrase -> 1000
                titleText.startsWith(phrase) -> 500
                else -> 0
            }
            entry to (scores.sum() + bonus)
        }
        .sortedByDescending { it.second }
        .map { it.first }
}
