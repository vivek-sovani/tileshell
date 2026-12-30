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

/** The pages the settings list opens; [title] is the row and page heading. */
internal enum class SettingsPage(val title: String) {
    THEME("theme"),
    WALLPAPER("wallpaper"),
    TILES("tiles"),
    START("home & icons"),
    LOCK("lock & status bar"),
    KEYBOARD("keyboard"),
    ANDROID("home app & quick tile"),
    DEVICE("device"),
    BACKUP("backups & reset"),
    HELP("help & about"),
    LIVE_TILES("live tiles"),
    LIVE_PHOTOS("live photos"),
    GLANCE("glance & news"),
    APP_LIST("app list"),
    START_GROUP("start"),
}

/** Where back goes from a page; null = the settings list. */
internal fun SettingsPage.parent(): SettingsPage? = when (this) {
    SettingsPage.WALLPAPER -> SettingsPage.THEME
    SettingsPage.START, SettingsPage.TILES, SettingsPage.APP_LIST, SettingsPage.LOCK -> SettingsPage.START_GROUP
    SettingsPage.THEME, SettingsPage.DEVICE, SettingsPage.BACKUP, SettingsPage.HELP,
    SettingsPage.START_GROUP,
    SettingsPage.LIVE_TILES, SettingsPage.LIVE_PHOTOS, SettingsPage.GLANCE,
    SettingsPage.KEYBOARD, SettingsPage.ANDROID,
    -> null
}

/** Whether [label] is on the tiles page's "layout" half rather than "look". */
internal fun tilesShowsLayout(label: String): Boolean =
    label in setOf("grid columns", "arrangement", "tile depth", "units", "reset")

internal sealed interface SettingDestination {
    /** A place on a [page]: scrolled to [row] when that row is showing, else to its [group]. */
    data class Page(val page: SettingsPage, val group: String, val row: String? = null) : SettingDestination

    data class Screen(val screen: SettingScreen) : SettingDestination

    /** One of the device's own settings, on the "device" page. */
    data class Device(val id: String) : SettingDestination
}

/** What this phone / build actually shows; entries for absent rows are left out. */
internal data class SettingsAvailability(
    val keyboard: Boolean = true,
    val isDefaultLauncher: Boolean = false,
    val quickSettingsOffer: Boolean = true,
    /** The "device" page's rows this device has; null = all of them. */
    val phoneIds: Set<String>? = null,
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
            is SettingDestination.Page ->
                if (d.group == d.page.title || d.group == title) d.page.title else "${d.page.title} · ${d.group}"
            is SettingDestination.Screen ->
                if (d.screen.title == title) "opens its own screen" else d.screen.title
            is SettingDestination.Device -> "device"
        }
}

private fun entry(
    title: String,
    page: SettingsPage,
    group: String,
    keywords: String = "",
    row: String? = null,
    note: String = "",
    available: (SettingsAvailability) -> Boolean = { true },
) = SettingEntry(title, SettingDestination.Page(page, group, row), keywords, note, available)

private fun screen(title: String, screen: SettingScreen, keywords: String = "") =
    SettingEntry(title, SettingDestination.Screen(screen), keywords)

private fun device(id: String, title: String, keywords: String) =
    SettingEntry(title, SettingDestination.Device(id), keywords) { it.phoneIds == null || id in it.phoneIds }

/** Every searchable setting, in the order they appear on screen. */
internal val PERSONALIZE_SETTINGS: List<SettingEntry> = listOf(
    // colours
    entry("theme", SettingsPage.THEME, "theme", "dark light auto mode night day black white appearance system"),
    entry("accent colour", SettingsPage.THEME, "accent colour", "color highlight blue red green orange purple pink shade tile colour"),
    entry("tile color source", SettingsPage.THEME, "tile color source", "colour multicolour multicolor app icon wallpaper accent rainbow different tiles"),
    entry("hub colour", SettingsPage.THEME, "hub colour", "color hubs sheets", note = "when tiles take the wallpaper's colour"),
    entry("hub background", SettingsPage.THEME, "hub background", "plain wallpaper tinted glass behind hubs blur"),
    entry("typography", SettingsPage.THEME, "typography", "font text typeface letters outfit nunito lettering"),
    // tiles
    entry("tile style", SettingsPage.TILES, "tile style", "look appearance background transparent glass behind tiles widget cards tinted see through borderless"),
    entry("tile outline", SettingsPage.TILES, "tile style", "border line edge frame", row = "tile outline", note = "transparent, behind tiles and tinted glass styles"),
    entry("tile transparency", SettingsPage.TILES, "tile style", "opacity see through alpha faded", row = "tile transparency", note = "transparent and widget cards styles"),
    entry("glass colour", SettingsPage.TILES, "tile style", "color tint smoke frost wallpaper accent", row = "glass colour", note = "tinted glass style"),
    entry("tint strength", SettingsPage.TILES, "tile style", "how strong tinted glass opacity", row = "tint strength", note = "tinted glass style"),
    entry("blur wallpaper", SettingsPage.TILES, "tile style", "blurry frosted soft background", row = "blur wallpaper"),
    entry("corner radius", SettingsPage.TILES, "tile style", "rounded corners round square shape edges", row = "corner radius"),
    entry("tile spacing", SettingsPage.TILES, "tile style", "gap gaps space between margin padding", row = "tile spacing"),
    entry("gradient fill", SettingsPage.TILES, "tile style", "shading shaded fade flat", row = "gradient fill"),
    entry("units", SettingsPage.TILES, "units", "celsius fahrenheit temperature degrees km miles metric imperial weather wind distance"),
    entry("tile depth", SettingsPage.TILES, "tile depth", "tilt press animation lighting 3d movement effect"),
    entry("grid columns", SettingsPage.TILES, "grid columns", "number of tiles across 4 5 6 size smaller bigger density column"),
    entry("arrangement", SettingsPage.TILES, "arrangement", "sticky free dense gaps auto arrange move order layout empty space"),
    entry("reset tile style", SettingsPage.TILES, "reset", "default restore undo colour font corners"),
    // wallpaper
    entry("wallpaper", SettingsPage.WALLPAPER, "wallpaper", "background image picture none stock gradient change"),
    entry("photo wallpaper", SettingsPage.WALLPAPER, "wallpaper", "background my own picture gallery image reframe adjust position crop landscape scroll"),
    entry("slideshow wallpaper", SettingsPage.WALLPAPER, "wallpaper", "slides rotating changing photos interval home lock screen"),
    entry("bing daily wallpaper", SettingsPage.WALLPAPER, "wallpaper", "bing image of the day new every day automatic refresh"),
    // start
    entry("home style", SettingsPage.START, "home style", "tiles icons windows phone android launcher look"),
    entry("icon shape", SettingsPage.START, "home style", "circle squircle rounded square original icons", row = "icon shape", note = "when home style is icons"),
    entry("icon style", SettingsPage.START, "home style", "monochrome tinted glass solid icons colour match tiles", row = "icon style"),
    entry("app list style", SettingsPage.APP_LIST, "app list style", "all apps drawer icons tiles grid two columns list"),
    entry("category pivot", SettingsPage.APP_LIST, "app list style", "app list categories social media tabs headers groups recent", row = "category pivot"),
    screen("category folders", SettingScreen.FOLDERS, "create folder group apps organise organize"),
    screen("dock", SettingScreen.DOCK, "edge strip quick launch shortcuts bar bottom favourites"),
    entry("lock layout", SettingsPage.START, "layout", "freeze prevent moving accidental stop editing", row = "lock layout"),
    entry("edit start", SettingsPage.START, "layout", "move resize remove tiles rearrange customise customize unpin", row = "edit start", note = "when the layout is not locked"),
    // live
    entry("live tile updates", SettingsPage.LIVE_TILES, "live tiles", "flip flipping animation battery stop pause moving tiles", row = "live tile updates"),
    entry("flip people photos", SettingsPage.LIVE_TILES, "live tiles", "contacts faces pictures animation people tile", row = "flip people photos"),
    entry("badges & live mail", SettingsPage.LIVE_TILES, "live tiles", "notifications notification access unread count message preview dot", row = "badges & live mail"),
    entry("background activity", SettingsPage.LIVE_TILES, "live tiles", "battery optimisation optimization exempt badges stopped working", row = "background activity", note = "until battery optimisation is turned off for tileshell"),
    screen("refresh rates", SettingScreen.REFRESH_RATES, "how often update interval weather news stocks commodities sports battery data"),
    entry("live photos", SettingsPage.LIVE_PHOTOS, "live photos", "photo tile pictures slideshow gallery pin add remove"),
    // glance
    entry("show feed page", SettingsPage.GLANCE, "feed & glance", "news glance page swipe right today turn off hide", row = "show feed page"),
    entry("glance background", SettingsPage.GLANCE, "feed & glance", "no background flat feed wallpaper", row = "no background"),
    entry("your name", SettingsPage.GLANCE, "feed & glance", "greeting hello good morning name", row = "your name"),
    entry("news region", SettingsPage.GLANCE, "news region", "country language india headlines hindi marathi"),
    // system
    screen("permissions", SettingScreen.PERMISSIONS, "allow access contacts calendar location steps privacy"),
    screen("hidden apps", SettingScreen.HIDDEN_APPS, "show unhide missing app not in list visibility"),
    entry("default launcher", SettingsPage.ANDROID, "home app", "home app set as home screen", row = "default launcher") { !it.isDefaultLauncher },
    entry("tileshell keyboard", SettingsPage.KEYBOARD, "keyboard", "typing input keys marathi hindi swipe beta", row = "tileshell keyboard") { it.keyboard },
    entry("hide status bar", SettingsPage.LOCK, "lock & status bar", "full screen clock battery signal top notification bar", row = "hide status bar"),
    entry("double tap to lock", SettingsPage.LOCK, "lock & status bar", "screen off sleep turn off display", row = "double tap to lock"),
    entry("add to quick settings", SettingsPage.ANDROID, "home app & quick tile", "quick tile panel personalize button swipe down", row = "add to quick settings") { it.quickSettingsOffer },
    screen("how to personalize", SettingScreen.GUIDE, "guide tutorial instructions manual learn help"),
    screen("features & info", SettingScreen.ABOUT, "about version what can it do credits"),
    // the device's own settings ("device" pivot)
    device("wifi", "wi-fi", "wifi internet network wireless"),
    device("bluetooth", "bluetooth", "headphones pair car speaker"),
    device("location", "location", "gps position"),
    device("dnd", "do not disturb", "dnd silent mute focus quiet"),
    device("timeout", "screen timeout", "sleep display on timer stays on"),
    device("rotation", "rotation lock", "auto rotate landscape portrait orientation"),
    device("brightness", "brightness", "screen light dim display"),
    device("media", "media volume", "music sound video audio loud"),
    device("ring", "ring volume", "ringer call sound audio loud"),
    device("ringtone", "ringtone", "ringer tone call sound"),
    device(
        "all", "android settings",
        "phone device system mobile data sim airplane hotspot nfc vpn cast battery saver storage apps security language date time accounts",
    ),
    // sub-screens
    screen("enable dock", SettingScreen.DOCK, "turn on edge strip quick launch"),
    screen("dock background and handle", SettingScreen.DOCK, "colour color handle size thin thick wallpaper"),
    screen("dock auto-hide", SettingScreen.DOCK, "always show display stay visible hide"),
    screen("show the dock over apps", SettingScreen.DOCK, "overlay everywhere inside other apps floating navigation"),
    screen("dock type", SettingScreen.DOCK, "windows phone dock app dock back start search buttons"),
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
