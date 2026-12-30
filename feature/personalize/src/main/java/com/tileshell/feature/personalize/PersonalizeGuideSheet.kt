package com.tileshell.feature.personalize

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import com.tileshell.core.design.hubBackground
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.pager.rememberPagerState
import com.tileshell.core.design.HubAppBar
import com.tileshell.core.design.HubAppBarAction
import com.tileshell.core.data.KeyboardFeature
import com.tileshell.core.design.HubPanorama
import com.tileshell.core.design.SheetStage
import com.tileshell.core.design.SquircleShape
import com.tileshell.core.design.TileAccents
import com.tileshell.core.design.TileIcons
import com.tileshell.core.design.Wallpapers
import com.tileshell.core.design.colorTokens
import com.tileshell.core.design.tileGradientBrush

/**
 * A static how-to guide for personalization, opened from a permanent row in
 * [PersonalizeSheet] and auto-shown once the first time that sheet is opened
 * (see [PersonalizeGuidePrefs]) — user feedback was that the settings groups
 * are discoverable but the *how* behind less-obvious interactions (per-tile
 * colour, merging into folders/stacks, wallpaper reframing) wasn't. Reuses
 * [AboutSheet]'s sheet chrome and [FeatureGroup]/[SectionHeader] list style,
 * just with instructional wording instead of a feature inventory.
 */
/** The guide's pages, one per section of the panorama. */
private val GUIDE_PAGES = listOf("look", "layout", "glance", "hubs", "panel", "system")

@Composable
fun PersonalizeGuideSheet(
    visible: Boolean,
    dark: Boolean,
    accentId: String,
    onDismiss: () -> Unit,
    rightHalf: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(300, easing = CubicBezierEasing(0.22f, 0.61f, 0.36f, 1f)),
        label = "personalizeGuideSheetProgress",
    )
    if (!visible && progress == 0f) return

    val tokens = colorTokens(dark)
    val accent = TileAccents.forId(accentId)

    BackHandler(enabled = visible) { onDismiss() }

    val pagerState = rememberPagerState(pageCount = { GUIDE_PAGES.size })

    SheetStage(rightHalf = rightHalf, spanHinge = true, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = size.height * (1f - progress) }
                .hubBackground(tokens.bg)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            HubPanorama(
                title = "guide",
                sections = GUIDE_PAGES,
                pagerState = pagerState,
                tokens = tokens,
                modifier = Modifier.weight(1f),
            ) { page ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp)
                        .padding(bottom = 16.dp),
                ) {
                    when (page) {
                    0 -> {
                        FeatureGroup(
                            title = "find a setting",
                            accent = accent,
                            tokens = tokens,
                            items = listOf(
                                "personalize is a settings list in one list: device, theme (with wallpaper), start (home & icons, tiles, app list with hidden apps, dock, category folders, lock & status bar), the app settings (live tiles with live photos, refresh rates, glance & news), backups & reset, help & about; each row shows what it is set to and opens its own page (tiles has \"look\" and \"layout\"), and back returns to the list",
                                "tap \"search settings\" on the list, or the search button in the bottom bar, and type what you want to change — everyday words work: font, dark mode, gap, backup",
                                "tap a result: personalize goes to that setting and lights it for a moment, or opens its own screen. back clears the search first",
                            ),
                        )
                        FeatureGroup(
                            title = "colours",
                            accent = accent,
                            tokens = tokens,
                            visual = { ColoursVisual(accent, tokens) },
                            items = listOf(
                                "personalize · theme · accent colour sets the colour every tile uses by default",
                                "in edit mode, tap the colour dot on a selected tile to give just that tile its own colour",
                                "turn on \"tile colour from app icon\" (personalize · theme) to auto-pick each app's dominant colour instead",
                                "pick \"multicolour\" as the tile colour source to keep each tile's own colour, grouped by purpose",
                                "pick \"wallpaper\" as the tile colour source to tint every tile with the same wallpaper-derived accent the feed page and quick panel already use",
                                "turn on \"gradient fill\" for a subtle diagonal gradient instead of a flat colour",
                            ),
                        )
                        FeatureGroup(
                            title = "wallpaper",
                            accent = accent,
                            tokens = tokens,
                            visual = { WallpaperVisual(tokens) },
                            items = listOf(
                                "personalize · theme · wallpaper: choose none, a photo, a slideshow, daily bing, or a stock gradient",
                                "with a photo or bing wallpaper set, use \"adjust position · reframe\" to pinch-zoom and drag it into place",
                                "slideshow rotates through photos you pick, every 15 minutes to 3 hours; \"set on\" (home, lock or both) also puts each slide on your phone's real wallpaper",
                                "turn on \"behind tiles\" (tile background) to let the wallpaper show through the grid",
                                "after picking a new wallpaper, choose home screen, lock screen, or both to also set it as your device's real system wallpaper, framed exactly as you positioned it — cancel to skip and keep it just for start",
                            ),
                        )
                        FeatureGroup(
                            title = "tile look",
                            accent = accent,
                            tokens = tokens,
                            visual = { TileLookVisual(accent, tokens) },
                            items = listOf(
                                "personalize · start · tiles · tile style: none, transparent (glass), behind tiles, or widget cards",
                                "with transparent chosen, drag \"tile transparency\" to control how see-through tiles are",
                                "widget cards turns every tile into its own rounded, translucent card floating over the wallpaper, like a home-screen gadget — a fixed corner radius and gap replace the corner-radius/spacing sliders, which have no effect here",
                                "widget cards also carries onto the feed page — weather, today, and now-playing become the same translucent cards there",
                                "and onto quick panel — every toggle shares the same translucent card; an active one shows in accent colour on its icon and label instead of a filled tile",
                                "quick panel's brightness/volume sliders match too — a frosted translucent track instead of a solid bar",
                                "personalize · start · tiles · units: °C · km or °F · mph · miles, or auto by region",
                                "personalize · start · tiles · tile depth: off, tilt (leans when pressed) or lighting (highlight, shading and a floating face)",
                                "personalize · theme · hub colour (with tile colour on \"wallpaper\"): hubs follow the tiles or keep your accent",
                                "\"tile outline\" (transparent, behind tiles and tinted glass) drops the thin edge line around each tile, so neighbours read as one continuous surface",
                                "tile style · tinted glass: every tile is a see-through wash of its own colour with a soft sheen and edge; the tint strength slider sets how strong the wash is, and the text and icons keep a readable contrast",
                                "tinted glass · glass colour: tile colour (each tile's own), smoke (a dark grey veil, reads on any wallpaper), wallpaper (the wallpaper's main colour), accent (your accent colour) or frost (the wallpaper behind each tile softened, with a light veil; photo wallpapers)",
                                "the glass look carries onto the glance and news page (weather, today, now-playing and news cards, the weather picture, transport buttons), count badges, folder cells and app icons; the news page and hub pictures follow the tile corner radius too",
                                "tile style · corner radius slider rounds every tile's corners",
                                "tile style · tile spacing slider sets the gap between tiles — drag it up to spread them out, down to pack them tighter",
                                "typography switches every tile's text between system, outfit, and nunito",
                                "\"reset tile style\" at the bottom of tile style puts corners, spacing, fill, colour & font back to default",
                            ),
                        )
                    }
                    1 -> {
                        FeatureGroup(
                            title = "home style",
                            accent = accent,
                            tokens = tokens,
                            visual = { HomeStyleVisual(accent, tokens) },
                            items = listOf(
                                "shown on first launch as a short setup: tiles or icons (with a live preview), then theme, tile colour, and default or custom apps",
                                "\"custom\" lists your apps with the defaults already ticked — untick or add apps; hubs and live tiles are always kept",
                                "personalize · backups & reset · reset start layout runs the same setup again",
                                "personalize · start · home & icons · home style switches any time between \"tiles\" (the classic windows-phone look) and \"icons\" (a normal android-style grid)",
                                "in icons mode, small tiles render as shaped icons; live tiles, folders, and widget stacks look exactly the same as in tiles mode",
                                "growing an icon past its smallest size turns it into a live tile; shrinking one back down turns it back into an icon",
                                "in icons mode, personalize · start · home & icons · home style also lets you pick an icon shape — circle, squircle, rounded, square, or original (your device's own, unmasked shape)",
                                "icon style (personalize · start · home & icons · home style): \"match tiles\" (the default) gives tinted glass icons when the tile style is tinted glass and solid icons otherwise; \"solid\", \"tinted glass\" and \"monochrome\" override it",
                                "monochrome icons are flat glyphs — nothing-phone style — across start, the app list, quick search and folder mini-grids; choose whether they tint to your accent colour or a fixed black/white; with the tinted glass tile style they sit on a glass plate",
                                "icons mode defaults to \"free\" arrangement (personalize · start · tiles · arrangement) — nothing moves unless you move it, and dropping onto another tile swaps the two instead of pushing everything down",
                            ),
                        )
                        FeatureGroup(
                            title = "organizing tiles",
                            accent = accent,
                            tokens = tokens,
                            visual = { OrganizingVisual(accent, tokens) },
                            items = listOf(
                                "long-press any tile to enter edit mode",
                                "while editing, tap \"add live tiles\" in the bottom bar: hubs (weather, calendar, clock, people, music, productivity, battery, money, markets, sports, news, shopping and panchang — each a tile plus the hub it opens) and widgets (mail, messages, photos, sticky note, countdown, steps, moon phase, flashlight) — each pins to the end of start; a team, stock, commodity, note or task list is pinned from its own hub",
                                "adding a weather tile asks for current location or a picked place — pin more than one, each tracking somewhere different",
                                "drag one tile onto another, centre to centre, to merge them into a folder — merging two large tiles forms a widget stack directly",
                                "any folder with 2 or more children can become a widget stack too — tap its colour dot and use the \"show as stack\" toggle at the bottom of the colour picker; \"show as folder\" reverts it just as easily",
                                "works at any size wider than one column — medium, wide, large, wide small, banner, and the other roomier drag-resize sizes; only single-column presets (tall, column) are too thin and excluded",
                                "use a selected tile's resize handle to cycle its size — medium → small → wide → large",
                                "drag a tile's corner instead of tapping to resize it freely, across 11 sizes in total — from a tiny 1×1 icon up to a full 4×4 tile, including thin banner and column strips along the way",
                                "dragging a stack's corner resizes and homogenizes every member to the new size at once",
                                "tap the folder icon on a selected folder or stack to expand it in place and manage its members",
                                "drag an app out of an open folder to drop it exactly where you release it on start, or onto another tile to merge into it",
                                "tap × on a selected tile to unpin it — inside an open folder or stack, that sends the member to the end of start without needing to drag",
                                "a selected folder's colour picker also offers \"unfold folder\" (dissolves it — every app stays pinned to start, just no longer grouped) and \"remove folder & tiles\" (unpins the folder and everything in it at once, with a confirmation first — apps stay installed)",
                            ),
                        )
                        FeatureGroup(
                            title = "pages",
                            accent = accent,
                            tokens = tokens,
                            items = listOf(
                                "start is organized into pages — swipe left/right to move between them; the first one is always \"main\", for anything you haven't grouped, with your named pages after it",
                                "a small dot row at the top of start shows how many pages there are and which one you're on, whenever there's more than one — hidden in edit mode, since each page's own header shows its name there instead",
                                "in edit mode, tap the \"+\" at the top of start and name it to add a page; each page's own name (hidden the rest of the time) appears there too, with ←/→ to move it earlier/later",
                                "while editing a named page (not main), a \"remove\" control in start's top-right corner offers \"merge with main\" (ungroups its tiles back into main, nothing lost) or \"remove page & tiles\" (unpins the page and everything on it at once, with a confirmation first — apps stay installed)",
                                "pinning an app from the app list — \"pin to start\" or \"more from this app\" (its shortcuts and other activities) — always lands it on whichever page you were last viewing, no picker to answer",
                                "a live tile added from start's own edit-mode \"add live tiles\" lands the same way, on whichever page you were last viewing",
                                "already-pinned tile? select it in edit mode, tap its colour dot, and use \"move to page\" at the bottom of the colour picker to move it somewhere else — or, in edit mode, drag it to the left or right edge of the screen instead: the page shifts there right away, with a floating preview of the tile so you can keep aiming before releasing to drop it in place",
                                "on a page with room to spare below its tiles, drag down from that empty space to pull the tiles closer to your thumb — release to hold them there, tap one to open it (that also lets go), or tap the empty area to let go without doing anything",
                            ),
                        )
                        FeatureGroup(
                            title = "pinning apps",
                            accent = accent,
                            tokens = tokens,
                            visual = { PinningVisual(accent, tokens) },
                            items = listOf(
                                "tap the chevron at the bottom of start (or swipe left) to open the app list",
                                "long-press any app for \"pin to start\", \"hide\", or \"uninstall\" — a light haptic buzz confirms the menu opened",
                                "before the alphabetical list: a \"recent\" section shows your most-used and newly-installed apps, plus any with a pending notification even if it isn't pinned",
                                "tap a letter on the right for the jump grid, to skip straight to that part of the alphabet",
                                "personalize · start · app list: icons, tiles, grid or 2 col; switch on \"category pivot\" to get a header of pages (all, recent, one per category) you tap or swipe between — tap the header you are on to see every category",
                                "long-press an app · \"move to category\" puts it in another category or a new one you name; hold your own category's header to rename or delete it",
                                "hid an app by mistake? personalize · start · app list · hidden apps brings it back with \"show\"",
                            ),
                        )
                    }
                    2 -> {
                        FeatureGroup(
                            title = "feed: glance & news",
                            accent = accent,
                            tokens = tokens,
                            visual = { FeedVisual(tokens) },
                            items = listOf(
                                "swipe right from start (or swipe left from the app list) to open the feed",
                                "one continuous scroll: your greeting, live clock, weather, calendar events, now-playing, widgets, and news",
                                "greeting auto-fills your name from your contact profile if available — edit or clear it any time in personalize · glance & news",
                                "tap the search pill to jump straight into quick search",
                                "tap the weather card for the weather hub, the agenda card for the calendar hub, and the now-playing card for the music hub",
                                "narrow widgets automatically pair up side by side — drag a widget's edge past the midpoint to switch it between side-by-side and full width",
                                "pin any real android widget from the picker — tileshell's own 14 (stock market, commodities & currencies, sports scores, extra calendar systems including hindu panchang, countdown, sticky note, notes, tasks, battery, alarm, moon phase, flashlight, and steps) sit at the top, ahead of every other app",
                                "search the picker by app name or widget name to jump straight to one",
                                "adding a weather widget asks for current location or a picked place — each one you add can track its own location",
                                "stock, sports, and weather widgets have their own refresh button — tap it for a quick flash and pulse confirming the tap, and stock/sports refresh faster on their own while the market's open or a match is live",
                                "weather, agenda, and now-playing share this same system too — tap \"edit\" next to \"widgets\" to turn on move/resize handles for every card at once, hosted widgets included",
                                "drag a card's move handle (top) to reorder it, its edge handle to resize width or height, or its corner to resize both at once",
                                "pick any number of news regions — india plus ~20 other countries, defaulting to your device's own",
                                "tap the ⚙ in the news section to add your own rss/atom feeds and pick categories",
                                "personalize · glance & news · \"no background\" gives the feed its own flat look, independent of start's wallpaper",
                            ),
                        )
                    }
                    3 -> {
                        FeatureGroup(
                            title = "hubs",
                            accent = accent,
                            tokens = tokens,
                            items = listOf(
                                "tap the weather, music, calendar, people, productivity, or battery tile to open its hub; swipe left and right between its pages",
                                "the health hub's walk page counts a walk with the screen off (an ongoing notification shows while it runs) and can end it by itself after minutes without a step (health settings); sleep is an estimate from when the phone was left alone; air and uv come from open-meteo for the weather's place",
                                "people · what's new: tap a message to open its app, tap the arrow to expand and reply, swipe sideways to dismiss; the chips filter by app",
                                "people · apps and productivity · apps put your most-used apps first once usage access is on",
                                "productivity: long-press a note, list, or app to add it to the quick row; long-press a quick shortcut to remove it",
                                "pin a note or task list from productivity to give it its own start tile; pin people's apps page for an apps tile",
                                "money: add it from \"add live tiles\"; transactions start appearing as new bank sms and payment notifications arrive (older messages can't be read)",
                                "money · settings (the gear in its bar): what the tile shows (nothing, your last payment and receipt, or the card bills still to pay), the fingerprint/screen-lock lock, reading bank messages on or off, and clearing the history",
                                "markets and sports hub: add them from \"add live tiles\"; in sports, the + in the bar picks your sports and teams (tap a star); live shows today's matches and results the last week or month, for my teams or my sports, and tapping a match opens its scorecard",
                                "clock hub: add it from \"add live tiles\" — the tile shows the time and flips to your next alarm; tap it for alarms, world clocks, timers, a stopwatch and timer sets (swipe between them, and in sets build a row of timers with the + in the bar); \"pin\" on a set puts it on start as its own tile with start, pause and stop buttons",
                                "weather hub: the globe button in its bar opens google weather for your place in the browser (\"···\" adds accuweather and timeanddate)",
                                "shopping hub: its deals page collects your stores' offers from their apps, store texts and business chats such as amazon india on whatsapp; arriving shows orders on their way",
                                "news tile: tap it to open the story showing, swipe up or down (or tap ▲ ▼) to step through stories, and tap the small list icon to open the news hub",
                                "podcasts and your last song resume where you left them; android auto picks up the same song, episode or station — and a shuffled queue in its shuffled order — after the car reconnects",
                                "people: when a contact has several numbers, call / message / whatsapp ask which to use",
                                "hubs open by growing out of the tile you tapped and close back into it",
                            ),
                        )
                        FeatureGroup(
                            title = "live data refresh",
                            accent = accent,
                            tokens = tokens,
                            items = listOf(
                                "personalize · refresh rates sets how often each kind of live data updates",
                                "weather and news: 15m, 30m (default), 1h, or 3h",
                                "stocks and commodities: 1m (default), 5m, 15m, 30m, or 1h — they also slow down outside market hours by themselves",
                                "sports: 90s (default), 5m, 15m, 30m, or 1h",
                                "slower saves battery and data; home-screen widgets follow too, but android refreshes them at most every 15 minutes",
                            ),
                        )
                    }
                    4 -> {
                        FeatureGroup(
                            title = "quick panel",
                            accent = accent,
                            tokens = tokens,
                            visual = { QuickPanelVisual(accent, tokens) },
                            items = listOf(
                                "swipe down with two fingers anywhere on start to open the quick panel — or swipe down from the right screen edge with one finger",
                                "docks to and slides down from the top of the screen, like a real device's quick settings panel",
                                "background is a colour gradient synthesized from start's own wallpaper, same as the feed page — tile and slider colours switch to match it too",
                                "clock and date sit on the left of the panel's own header; wifi, bluetooth, cellular, and battery status sit on the right, standing in for the status bar you can hide",
                                "wifi and bluetooth icons brighten (dim when off) same as the cellular icon; airplane mode replaces the cellular icon with a plane",
                                "battery icon fills proportionately to the charge level and turns red/amber/green as it gets low",
                                "personalize, android settings, and lock screen icons sit in a second row under the status row",
                                "true square tiles, four across, just like windows phone's action center",
                                "tap a tile to toggle wi-fi, bluetooth, flashlight, dnd, airplane mode, location, or rotation lock",
                                "tap the pencil icon at the top of the panel to edit the grid — every tile shows a move handle (top) and a resize handle (right edge) at once, no long-press needed",
                                "drag a tile's move handle to reorder it, or drag its resize handle to switch it between square and wide",
                                "tap the checkmark where the pencil was to finish editing",
                                "brightness, ring volume, and media volume are real drag sliders below the tile grid",
                                "tap the bell or speaker icon on the ring/media sliders to mute or unmute",
                                "tap the screen-timeout tile to cycle through presets",
                                "one theme tile cycles dark → light → auto, tinted with your accent colour",
                                "drag the handle at the bottom of the panel upward to close it, or tap outside it",
                                "taps and gestures throughout the panel give a light haptic buzz",
                            ),
                        )
                        FeatureGroup(
                            title = "system shortcuts",
                            accent = accent,
                            tokens = tokens,
                            visual = { EdgeSwipeVisual(accent, tokens) },
                            items = listOf(
                                "swipe down from start's left screen edge to pull down the system notification shade",
                                "swipe down from start's right screen edge to open this app's own quick panel",
                                "add the \"personalize\" tile to android's own quick settings panel (edit the panel, find it under tileshell) to open personalize from anywhere",
                                "swipe up from either screen edge to open quick search",
                                "the swipe can start at any height along the edge, not just the very top",
                                "first use asks you to enable tileshell's accessibility service — the same one screen lock uses, a one-time step",
                            ),
                        )
                    }
                    5 -> {
                        if (KeyboardFeature.ENABLED) {
                            FeatureGroup(
                                title = "windows phone-style keyboard (beta)",
                                accent = accent,
                                tokens = tokens,
                                items = listOf(
                                    "to use it: personalize · keyboard · tileshell keyboard — tap \"turn on\", switch it on in android's keyboard list (android shows its own warning for every keyboard), come back and tap \"choose\", then pick tileshell in the keyboard picker",
                                    "wordflow: put a finger on the first letter and glide across the letters of a word without lifting; the word is typed when you lift, and the strip offers other words to swap in. turn it off in keyboard settings if you'd rather tap",
                                    "keyboard settings (open it from the personalize row, the keyboard's tools row or android's keyboard list) has key size, key spacing and \"use the windows phone look\", haptic strength, autocorrect level, theme and accent colour",
                                    "smart touch makes the letters likely to come next a little easier to hit, and touch calibration learns where your thumbs land; both can be switched off, and nothing is kept but a few numbers",
                                    "the tools row (the menu icon at the start of an empty strip) opens clipboard, one-handed mode and settings; the emoji key has search; hold space and slide to move the cursor",
                                    "for मराठी or हिन्दी, turn the language on in keyboard settings and press the globe key or flick along the space bar to step between languages; then either spell words in english letters (\"namaskar\" → नमस्कार) and pick from the strip, or use the devanagari keys",
                                    "learned words, clipboard history and your spellings stay on this phone and can be cleared in keyboard settings; it is a beta, so some words may still come out wrong",
                                ),
                            )
                        }
                        FeatureGroup(
                            title = "permissions",
                            accent = accent,
                            tokens = tokens,
                            visual = { PermissionsVisual(accent, tokens) },
                            items = listOf(
                                "personalize · permissions lists every permission in two groups — data (contacts, calendar, location, physical activity, music & audio, notifications) and special access (notification access, usage access, background battery, modify system settings, accessibility)",
                                "each row says what it's for and whether it's on; tap \"allow\" to grant it, or \"turn on\" to open its android setting — it updates when you come back",
                                "personalize · live tiles has a master on/off switch, plus \"badges & live mail\" to turn on unread badge counts on tiles and live mail/messages tile faces",
                                "turning live tiles on for the first time explains and asks before opening notification access, instead of jumping straight there — you can say not now",
                                "tap the \"lock screen\" icon in the quick panel's header to lock the device",
                                "the first time, this opens android's accessibility settings so you can turn on tileshell's lock service once — it's a one-time manual step, the launcher can't enable it for you",
                                "turning it on preserves biometric unlock (android 9 and up); without it, locking falls back to a plain device-admin lock with no biometrics",
                                "usage access sorts the people and productivity apps pages by most used and shows battery hub screen time",
                            ),
                        )
                        FeatureGroup(
                            title = "backups, snapshots & reset",
                            accent = accent,
                            tokens = tokens,
                            items = listOf(
                                "personalize · backups & reset has three rows, each opening its own screen: snapshots, backup file and reset start layout",
                                "snapshots on this phone: turn on automatic snapshots, save one now, or restore a previous layout — they stay on this phone, so use a backup file for a new one",
                                "backup file: export everything (layout, settings, notes, tasks, music favourites, live photo, slideshow and wallpaper pictures) to one file — save it to google drive for your next phone — or restore from one",
                                "reset start layout, in its own section at the bottom, runs the setup again from the first step",
                            ),
                        )
                    }
                    }
                }
            }
            HubAppBar(tokens = tokens, actions = listOf(HubAppBarAction("back", "back", onDismiss)))
        }
    }
}

/**
 * Shared card chrome for a section's illustration row — reused across every
 * `*Visual` below so they all sit in the same subtle rounded strip (mirrors
 * [DevInfoGroup]'s card look) rather than floating loose above the bullets.
 */
@Composable
private fun GuideVisualCard(
    tokens: com.tileshell.core.design.ColorTokens,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(tokens.tileLine.copy(alpha = 0.3f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

/**
 * A plain tile swatch (the "tiles" look) beside the five selectable [IconShape]
 * outlines (the "icons" look) — mirrors [PersonalizeSheet]'s own icon-shape row
 * without depending on it, since that row is `private` there. The last swatch
 * (original) is deliberately outline-only/unfilled, matching how the real
 * sheet distinguishes it from the solid-filled square swatch beside it.
 */
@Composable
private fun HomeStyleVisual(accent: Color, tokens: com.tileshell.core.design.ColorTokens) {
    GuideVisualCard(tokens) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(accent),
        )
        Text("vs", color = tokens.fgDim, fontSize = 12.sp)
        val filledShapes: List<Shape> = listOf(
            CircleShape,
            SquircleShape(),
            RoundedCornerShape(percent = 30),
            RectangleShape,
        )
        filledShapes.forEach { shape ->
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(shape)
                    .background(accent),
            )
        }
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(RectangleShape)
                .border(1.dp, tokens.tileLine, RectangleShape),
        )
        Spacer(Modifier.weight(1f))
    }
}

/** A few real accent [Swatch]es plus a mock tile with the per-tile colour-dot badge. */
@Composable
private fun ColoursVisual(accent: Color, tokens: com.tileshell.core.design.ColorTokens) {
    GuideVisualCard(tokens) {
        TileAccents.swatches.take(5).forEach { (_, color) ->
            Swatch(
                color = color,
                selected = false,
                ring = tokens.fg,
                modifier = Modifier.size(22.dp),
                onClick = {},
            )
        }
        Spacer(Modifier.weight(1f))
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(accent),
        ) {
            Icon(
                imageVector = TileIcons["palette"],
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier
                    .size(14.dp)
                    .align(Alignment.BottomEnd)
                    .padding(2.dp),
            )
        }
    }
}

/** The real bundled gradients, rendered exactly as [WallpaperCell] draws them on the wallpaper row. */
@Composable
private fun WallpaperVisual(tokens: com.tileshell.core.design.ColorTokens) {
    GuideVisualCard(tokens) {
        Wallpapers.all.take(3).forEach { wp ->
            WallpaperCell(
                wallpaper = wp,
                selected = false,
                ring = tokens.fg,
                modifier = Modifier.size(36.dp),
                onClick = {},
            )
        }
    }
}

/**
 * Flat vs. gradient fill (real [tileGradientBrush]) plus a blur glyph for the
 * background-style bullets, and a tight-vs-loose box pair for the tile-spacing
 * bullet — the same flanking-box idiom the real "tile spacing" slider draws in
 * [PersonalizeSheet], not a new metaphor.
 */
@Composable
private fun TileLookVisual(accent: Color, tokens: com.tileshell.core.design.ColorTokens) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GuideVisualCard(tokens) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(accent),
            )
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(tileGradientBrush(accent)),
            )
            Icon(
                imageVector = TileIcons["blur"],
                contentDescription = null,
                tint = tokens.fgDim,
                modifier = Modifier.size(20.dp),
            )
        }
        GuideVisualCard(tokens) {
            Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                Box(Modifier.size(10.dp, 22.dp).clip(RoundedCornerShape(3.dp)).background(accent))
                Box(Modifier.size(10.dp, 22.dp).clip(RoundedCornerShape(3.dp)).background(accent))
            }
            Text(text = "→", color = tokens.fgDim, fontSize = 14.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(10.dp, 22.dp).clip(RoundedCornerShape(3.dp)).background(accent))
                Box(Modifier.size(10.dp, 22.dp).clip(RoundedCornerShape(3.dp)).background(accent))
            }
        }
    }
}

/** Two tiles merging into a folder, plus the × used to unpin a tile back out. */
@Composable
private fun OrganizingVisual(accent: Color, tokens: com.tileshell.core.design.ColorTokens) {
    GuideVisualCard(tokens) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(accent),
        )
        Icon(
            imageVector = TileIcons["plus"],
            contentDescription = null,
            tint = tokens.fgDim,
            modifier = Modifier.size(16.dp),
        )
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(accent.copy(alpha = 0.55f)),
        )
        Text(text = "→", color = tokens.fgDim, fontSize = 14.sp)
        Icon(
            imageVector = TileIcons["folder"],
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.weight(1f))
        Icon(
            imageVector = TileIcons["close"],
            contentDescription = null,
            tint = tokens.fgDim,
            modifier = Modifier.size(16.dp),
        )
    }
}

/** A mock app row with the pin/recent affordances the app list actually shows. */
@Composable
private fun PinningVisual(accent: Color, tokens: com.tileshell.core.design.ColorTokens) {
    GuideVisualCard(tokens) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(accent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = TileIcons["app"],
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(14.dp),
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(tokens.fgDim.copy(alpha = 0.4f)),
        )
        Icon(
            imageVector = TileIcons["pin"],
            contentDescription = null,
            tint = tokens.fgDim,
            modifier = Modifier.size(18.dp),
        )
        Icon(
            imageVector = TileIcons["recents"],
            contentDescription = null,
            tint = tokens.fgDim,
            modifier = Modifier.size(18.dp),
        )
    }
}

/** The glance widgets plus the news/search glyphs the feed page actually shows. */
@Composable
private fun FeedVisual(tokens: com.tileshell.core.design.ColorTokens) {
    GuideVisualCard(tokens) {
        listOf("clock", "weather", "calendar", "music").forEach { key ->
            Icon(
                imageVector = TileIcons[key],
                contentDescription = null,
                tint = tokens.fg,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        Icon(
            imageVector = TileIcons["search"],
            contentDescription = null,
            tint = tokens.fgDim,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** Notifications/badges + the quick panel's lock-screen tile, alongside the other opt-in permissions. */
@Composable
private fun PermissionsVisual(accent: Color, tokens: com.tileshell.core.design.ColorTokens) {
    GuideVisualCard(tokens) {
        Box {
            Icon(
                imageVector = TileIcons["mail"],
                contentDescription = null,
                tint = tokens.fg,
                modifier = Modifier.size(20.dp),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
        }
        Icon(
            imageVector = TileIcons["settings"],
            contentDescription = null,
            tint = tokens.fg,
            modifier = Modifier.size(20.dp),
        )
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(18.dp)
                .background(tokens.tileLine),
        )
        Icon(
            imageVector = TileIcons["contacts"],
            contentDescription = null,
            tint = tokens.fgDim,
            modifier = Modifier.size(18.dp),
        )
        Icon(
            imageVector = TileIcons["calendar"],
            contentDescription = null,
            tint = tokens.fgDim,
            modifier = Modifier.size(18.dp),
        )
        Icon(
            imageVector = TileIcons["weather"],
            contentDescription = null,
            tint = tokens.fgDim,
            modifier = Modifier.size(18.dp),
        )
    }
}

/**
 * Two square WP-tile-style toggles plus a small slider-bar mockup, mirroring
 * the real quick panel's grid + sliders. The slider mockup replaces an
 * earlier "60%" square-tile mockup — reverted to match brightness/volume
 * becoming real drag sliders again, per explicit user request.
 */
@Composable
private fun QuickPanelVisual(accent: Color, tokens: com.tileshell.core.design.ColorTokens) {
    GuideVisualCard(tokens) {
        Box(
            modifier = Modifier.size(28.dp).clip(RoundedCornerShape(6.dp)).background(accent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(TileIcons["wifi"], contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
            // A tiny resize-handle hint on the corner, showing edit mode's own
            // thin-bar handles — see this group's new "drag its resize handle"
            // bullet.
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .offset(x = 2.dp)
                    .size(width = 3.dp, height = 10.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.85f)),
            )
        }
        Box(
            modifier = Modifier.size(28.dp).clip(RoundedCornerShape(6.dp)).background(tokens.tileLine.copy(alpha = 0.6f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(TileIcons["bluetooth"], contentDescription = null, tint = tokens.fgDim, modifier = Modifier.size(14.dp))
        }
        Spacer(Modifier.weight(1f))
        Icon(TileIcons["brightness"], contentDescription = null, tint = tokens.fgDim, modifier = Modifier.size(14.dp))
        Box(
            modifier = Modifier.width(44.dp).height(6.dp).clip(RoundedCornerShape(3.dp)).background(tokens.tileLine.copy(alpha = 0.6f)),
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(0.6f).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(accent),
            )
        }
    }
}

/** Left edge → bell (system notification shade) and right edge → panel (this app's Quick Panel), each behind a small down-arrow. */
@Composable
private fun EdgeSwipeVisual(accent: Color, tokens: com.tileshell.core.design.ColorTokens) {
    GuideVisualCard(tokens) {
        Icon(
            imageVector = TileIcons["chevron"],
            contentDescription = null,
            tint = tokens.fgDim,
            modifier = Modifier.size(16.dp).graphicsLayer { rotationZ = 90f },
        )
        Box(
            modifier = Modifier.size(28.dp).clip(RoundedCornerShape(6.dp)).background(accent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(TileIcons["bell"], contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
        }
        Spacer(Modifier.weight(1f))
        Box(
            modifier = Modifier.size(28.dp).clip(RoundedCornerShape(6.dp)).background(tokens.tileLine.copy(alpha = 0.6f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(TileIcons["panel"], contentDescription = null, tint = tokens.fg, modifier = Modifier.size(14.dp))
        }
        Icon(
            imageVector = TileIcons["chevron"],
            contentDescription = null,
            tint = tokens.fgDim,
            modifier = Modifier.size(16.dp).graphicsLayer { rotationZ = 90f },
        )
    }
}

/** One-shot "personalize guide seen" flag, kept in the shared launcher prefs. */
object PersonalizeGuidePrefs {
    private const val PREFS = "tileshell.prefs"
    private const val KEY = "personalize_guide_shown"

    fun shown(context: Context): Boolean =
        prefs(context).getBoolean(KEY, false)

    fun markShown(context: Context) {
        prefs(context).edit().putBoolean(KEY, true).apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
