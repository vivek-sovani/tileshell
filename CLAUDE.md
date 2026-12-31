# TileShell — Windows Mobile 10–style Android Launcher

## What this project is
A production Android launcher (default-HOME replacement) recreating the Windows Phone / Windows Mobile 10 Start screen: live tiles, dense 4-column grid, app list with jump grid, WP-style personalization. The authoritative spec is `docs/TileShell-Feature-Specification.docx`; the visual/behavioural reference is the HTML prototype in `design/windows-mobile-launcher-for-android/project/` (read the relevant JS/CSS file when implementing a feature — do NOT guess values).

## Stack & architecture (do not deviate without asking)
- Kotlin + Jetpack Compose, MVVM, unidirectional flow: Room/DataStore → Repository → ViewModel(StateFlow) → Compose
- Modules: `:app`, `:core:design`, `:core:data`, `:feature:start`, `:feature:livetiles`, `:feature:applist`, `:feature:personalize`, `:feature:system`
- minSdk 26, targetSdk latest stable. No QUERY_ALL_PACKAGES — use `<queries>` with LAUNCHER category. No analytics SDKs.
- Persistence: Room for tiles/folders (v6 schema, `tileshell.db`), flat key=value DataStore for settings (custom `SettingsCodec`, not Proto DataStore). All layout writes debounced + transactional.

## Normative behaviour values (from prototype — treat as constants)
- Grid: 4 columns default (user-selectable 4/5/6 via `columns` setting), dense packing, sizes small 1×1 / medium 2×2 / wide 4×2 / large 3×3 (large is offered for **any** app on **any** column count, including 4 — `AppCategories.allowsLargeTile` now always returns `true`; news app's `NotificationTileFace` gets a full-area hero layout at LARGE; **a folder becomes a widget stack whenever every member is uniformly WIDE or LARGE** — merge two large tiles directly, or use the folder overlay's "make stack · wide/large" shortcut — see status); ref unit 90px, gap 3px, side 9px on 393px width → derive dp proportionally
- Long-press: 430ms (tiles), **700ms (app list pin — deliberate deviation from the prototype's
  450ms, raised after on-device testing; see DECISIONS "App list long-press raised to 700ms")**;
  move-cancel threshold 7px
- Merge zone: inner 22–78% of target tile, both axes
- Pager: app list slides in; Start translates −22% and fades to 0.4; commit at 50%; activate when |dx|>12px and |dx|>1.2|dy|
- Live tiles: random tile flips every ~2.6s; photos cross-fade ~3.0s (never flips); people mosaic cell refresh ~2.1s; all paused in edit mode / off-screen / battery saver
- Glass alpha: a = 0.62·(1−t)+0.05, t = transparency slider 0–1; dark rgb(18,18,24), light rgb(250,250,252)
- Screen tokens (styles.css): dark bg #0a0a0d / fg #f6f6f8; light bg #ece9e4 / fg #14141a
- 14 accents: #2B78E4 #1452CC #6B3FD4 #C4287E #D6262B #E5641E #E2A200 #7CB518 #1F9E57 #0F9B9B #1399C6 #5A6B7B #9B6A8F #3A4554
- Labels lowercase via styling; original monoline icons (port from `design/windows-mobile-launcher-for-android/project/launcher/icons.js`), never Microsoft assets

## Workflow rules (important — Pro plan, limited session budget)
1. One session = one SESSION-PLAN.md item (see `design/SESSION-PLAN.md`). Do not start the next item.
2. Read only the files needed for the current task. Do not explore the whole repo or re-read the spec docx; this file + the named prototype file is enough context.
3. Every session must end with: `./gradlew :app:assembleDebug` passing, relevant unit tests passing, and a git commit (`feat(sN): <summary>`).
4. If something is ambiguous, make the WP-faithful choice, note it in `docs/DECISIONS.md`, and continue — don't stall.
5. Prefer editing existing files over creating parallel ones. No TODO stubs left uncommitted.
6. Tests: pure logic (packer, merge rules, alpha formula, search filter) gets JUnit tests in the same session it's written.

## Commands
- Build: `./gradlew :app:assembleDebug`
- Unit tests: `./gradlew testDebugUnitTest`
- Install: `adb install -r app/build/outputs/apk/debug/app-debug.apk`
- Set as home (test): `adb shell cmd package set-home-activity com.tileshell/.MainActivity`

## Current status
- **`main` — walk prompt after 3 or 5 minutes, voice alert, tappable bars (user-requested).** Health settings "ask to start a walk": off / after 3 min / after 5 min, plus "voice alert" on / off (off by default). `WalkWatchService` waits until that much walking (stops up to 2 min allowed and not counted) before the notification. Sleep week bars and week / month step bars are tappable and show that night's / day's figures. Unit tests and debug build green; **not run on a device** (user checks on the phone): the watch and its notification, the voice line, a 1-2 min break, the bar taps.
- **`main` — Windows Phone dock (user-requested).** Dock sheet › "dock type" (`LauncherSettings.dockStyle`): app dock (default) or back / start / search, same show and hide; hold back for recents. Unit tests and release build green; **not seen on screen**.
- **`main` — "recently added" in the app list and icons on settings rows (user-requested from a WM10 video).** App list: "recently added" (three, expand, × to close; `AppListFilter.recentlyAdded`, `RecentlyAddedPrefs`), line, "recent", line, A to Z. Settings and device rows have accent line icons (`SETTINGS_ICONS`). Unit tests and release build green; **not seen on screen**. Still missing from that video, not asked for: always-visible app list search box, back / Start / search bar, battery and time on Start, loading dots.
- **`main` — personalize is a Windows Phone settings list with search (user-requested; panorama gone, mockup in `design/mockups/personalize-list/` approved).** one list with no pivots: device, theme, start, the application rows, backups & reset, help & about (device = phone settings, `PhoneSettings.kt` in `:feature:start`), each row showing its current value and opening its page or sub-screen (`SettingsPage`, `PersonalizeList.kt`, `SettingsSummary.kt`). Search matches every setting by everyday words (`PersonalizeSearch.kt`, unit-tested: **add an entry there with any new setting**) and jumps to it, lit; back clears the text first. Pages use shared controls (`PersonalizeControls.kt`: list boxes, On / Off switches, square sliders, buttons; user-approved `tidy.html`), tiles split look | layout. Builds and unit tests green; **tidy pages not seen on the phone yet** (check each page, pivot swipe, back, a search jump, light theme). See DECISIONS "Personalize is a settings list".
- **`main` — time standing still no longer counts in a walk (user-reported).** `WalkClock` (`WalkLogic.kt`): walking time stops 5 s after the last step, so km / mile times, pace, steps a minute, calories, tile, notification and history leave breaks out; earlier walks are unchanged. Unit-tested (`WalkClockTest`); debug build and unit tests green; **not tried on a phone** (check a walk with a 1-2 min stop, and one with the screen off: late step reports could make the timer lag, then catch up, and a km time could be off). **Also "ask to start a walk"** (health settings, off by default; user-chosen): walking detected → notification with a sound → tap starts the walk, and what was already walked is counted (Google's on-phone step history; route only from the tap). `AutoWalk` / `AutoWalkLogic` (unit-tested); two new Play services dependencies. Release build green; detection, the backfill and the sound are **not tried on a phone**. See DECISIONS "Ask to start a walk".
- **v6.0.0 (versionCode 620, 2026-12-21, release prepared: signed AAB and APK in `release-out/tileshell-6.0.0-release.*`, not yet uploaded) — everything since 5.7.1, including 5.8.4 (584, uploaded to Play Console but not yet published by Google; 6.0.0 replaces it).** 620, not 600: the owner's phone runs test builds numbered 609 and 610 and Android refuses a lower versionCode. Contents: the tinted glass tile style with five glass colours (tile colour, smoke, wallpaper, accent, frost; `LauncherSettings.glassColor`, `TileTint.look`), the icon style (match tiles default, solid, tinted glass, monochrome; `iconsMatchTiles`, `glassIconsEffective`) carried onto app icons, count badges, folder cells, hub plates, quick search, the glance and news pages (cards, weather picture, transport buttons, hosted widget edge) and the tile corner radius, apps / productivity / what's new tiles flipping every 6 s, the music tile overlap fix, plus everything in 5.8.x (app list layouts, walk auto-stop, water and movement reminders, backups with photos, hub-close and tap fixes, manifest switches fix). What's-new card, About, the guide and `docs/PLAY_STORE.md` "Release notes (v6.0.0)" (468-char blurb, changelog, upload checklist) are updated; privacy policy unchanged (no new permission or data). Unit tests green. **Mostly not seen on the phone**: check each glass colour in light and dark theme, frost on a photo wallpaper, the icon styles, the music tile at 2×2, and the what's-new card; the 5.8.4 guide-button highlight and the water / movement reminders were never tried either.
- **`main` — "tinted" tile style (owner-requested first pass, default off; DECISIONS "Tinted tile style").** Personalize › tiles › tile style › "tinted": every tile is a wash of its own colour with its glyph and text a light / deep shade of it (`TileTint`, `LocalTileTinted`, `tintedTiles` in backups); folder cells and stack members tint by their own colour. Unit-tested (`TileTintTest`, `SettingsCodecTest`); build and tests green; **not seen on the phone**, so check each tile size and face, light and dark theme, folders and stacks. The same session also: app-list pivot opens on "recent" (first page) with a "+" to add a category, glance widgets have half / full buttons in edit mode, hub plates in the app list and quick search are a tinted plate with a coloured glyph (home settings and quick settings have their own glyphs), a hub entry's long-press menu shows 3 pins and "more pins ›", and the water / movement reminders came to main.
- **`main` — water and movement reminders (cherry-picked from the parked Health Connect branch, which stays unmerged) (owner-designed, DECISIONS "Water and movement reminders").** Health hub settings › "water reminder" (every 1 / 1.5 / 2 / 3 h inside active hours, goal 6-12 glasses, glass size) and "movement reminder" (30 / 45 / 60 / 90 min without steps), shared active hours (default 8 am to 10 pm), both off by default. `HealthReminders` (`HealthReminders.kt`): one water alarm (exact when allowed), notification buttons drank a glass / snooze 30 min / not today (`ReminderActionReceiver`), `MoveReminderWorker` every 15 min reading the phone's step counter (Health Connect cannot be read in the background), `ReminderStore` for the day's glasses; hub today page has a water row (+1 glass), the wide / large tile a water line. Pure logic in `ReminderLogic.kt`, unit-tested (`ReminderLogicTest`). About and privacy policy md updated (hosted html, guide and what's-new not). Build 5.9.0 (590) installed on the Samsung; **not tried on the phone**: check the water alarm and buttons, and a movement nudge after sitting still.
- **v5.8.4 (versionCode 584, 2026-12-19, built, installed on the Samsung, not yet uploaded) — the build to upload; it is the former 5.8.1 (581 to 583 were test installs) plus the hub-close fix below.** Also in it: the what's-new card lists everything since 5.7.1, About and the guide describe the app list styles, pivot and categories, walk auto-stop and photo backups, and **home settings no longer opens the guide by itself the first time: the guide button in the bottom bar is highlighted (pulsing, label shown) until it is tapped or the sheet is closed** (`HubAppBarAction.highlighted`, `PersonalizeSheetLayer`). Signed AAB and APK in `release-out/tileshell-5.8.4-release.*` (cert SHA-256 1a904ad5…); notes in `docs/PLAY_STORE.md` "Release notes (v5.8.4)". The first 5.8.4 files in `release-out` were built before a missing import in `HubAppBar.kt` was found (the guide highlight did not compile; the build step had been missed), so they lacked the highlight, final what's-new text and About / guide updates; the files were rebuilt and replaced after the fix (`98e162e0…` APK md5 at that time was the stale one). Unit tests green; the highlight is **not looked at on screen** (reset the "guide seen" flag, or clear data, to see it).
- **`main` — hub close no longer waits 3 s (user-reported on 5.8.1: launcher unresponsive, taps and scrolling dead; 5.7.1 and 5.8.0 smooth, found by installing each).** My 5.8.0 review fix registered every `launchWrite` job for `awaitPendingWrites`, including the two collectors that live as long as the ViewModel (`debouncedReorders`, `debouncedSettingWrites`), so a closing hub task always ran into the 3 s timeout, with its transparent window over Start eating touches. Those two are plain `viewModelScope.launch(writeContext)` again. Rebuilt 5.8.1 (581, never uploaded); the phone has a 584 copy of the same build for the version check. Cause established from the code and the bisect (5.8.0 smooth); confirmed smooth on the phone by the user.
- **`main` — a quick tap that slides a little no longer does nothing (user-reported on 5.8.1: "tile ignores my tap, repeated taps launch").** A tap log on the phone showed the ignored taps ending 38 px (10 dp) from where they started after 36-53 ms. `tileGestureLoop` dropped any tap that moved past 7 dp, but the pager only takes a sideways drag past 12 dp and the list scrolls only past 8 dp vertically, so a 7-12 dp sideways slide did nothing at all. The tap slop is now 12 dp (a vertical drag the list scrolls is still ended by the `isConsumed` check). Cause inferred from the log, not proven for every ignored tap; **not confirmed by the user yet**. Not unit-tested (gesture code); the 5.8.1 AAB and APK were rebuilt with it (versionCode 581, never uploaded).
- **v5.8.1 (versionCode 581, 2026-12-18, built, not yet uploaded) — the build to upload instead of 5.8.0 (580, never uploaded; live on Play is 5.7.1).** 5.8.0 plus: the manifest-switches fix (the Android Auto meta-data and `SCHEDULE_EXACT_ALARM` were missing from 5.6.0 to 5.8.0 builds; now in, checked with aapt2 on the release APK), walk auto-stop, backups that carry photo pictures, and the 5.8.0 review fixes. Health Connect is off (switch false): no health permissions in the APK. Signed AAB and APK in `release-out/tileshell-5.8.1-release.*` (cert SHA-256 1a904ad5…, `apksigner` and `jarsigner` verified); the what's-new card now describes 5.8.1 (it was still the 5.7.1 card in 5.8.0); notes and the upload checklist (check Exact alarms and Android Auto form factor in Play Console) in `docs/PLAY_STORE.md` "Release notes (v5.8.1)". Unit tests green; **not installed or tried on a phone**.
- **`main` — 5.8.0 bug clean-up (user-requested; found by a read-only review of 5.7.1..5.8.0 plus a test check).** Fixed: `SettingsCodecTest` had been emptied by `09455d3f` (restored, 458 lines); `awaitPendingWrites` joins the write jobs (`launchWrite` registers each) instead of queueing an empty block, so a hub task's last save is no longer cancelled by the close; a foreign settings file with repeated or uncleaned custom category names decodes to clean unique names (a duplicate name was a duplicate lazy key crash); the reset hand-off from a hub task keeps `keepPinned` (`EXTRA_KEEP_PINNED`); the pivot's "recent" page keeps badges and opens the notification; the category dialogs and header menu close when the list is left; renaming the category you are on stays on it; the pivot swipe follows RTL; names that are empty or already used cannot be confirmed; TalkBack gets a tap on each pivot header and "move to category" on an app. Unit tests green; **not tried on a phone**. Not fixed: grid labels clip rather than ellipsize at very large fonts (cosmetic); the manifest-switches bug is on branch `claude/gallant-borg-56eec0` (not merged).
- **`main` — build fix: the `:app` manifest switches (`taskReminders`, `androidAuto`, `hubTasks`) now all take effect.** They replaced each other (one srcFile per source set), so the **5.7.1 and 5.8.0 release builds shipped without `SCHEDULE_EXACT_ALARM` and without the Android Auto meta-data** (checked with aapt2 on `release-out`; 5.6.0 lacked the exact-alarm permission too). The enabled fragments are now combined into one generated manifest (`app/build/generated/switchManifest/`); verified all on, each off, all off, with Health Connect on, in merged manifests and the APK. The next release needs a new versionCode; 5.8.0 as built keeps the bug. See DECISIONS "App manifest switches combined".
- **`main` — Health Connect, stage 1 of the health hub (user-requested; owner's decisions and mockups in `design/mockups/health-connect/`).** Behind `tileshell.healthConnect` (default **false**; `-Ptileshell.healthConnect=true` for a phone build; keep false for Play until the Play Console Health Connect declaration, privacy policy and Data safety exist). Built: the dependency, the permissions + package query + rationale activity (manifest in `:feature:livetiles`), availability / permission / source reading (`HealthConnectAccess`), the pure row-state logic and unit tests (`HealthConnectLogicTest`), the "health connect" row in the hub's settings and the explanation, connected and not-available screens (`HealthConnectScreens.kt`), choices in their own prefs file (not in backups). **Not built yet:** reading data into the pages, workouts list and walk / run detail, writing walks, tile lines, the steps-source choice acting on the count. Build and unit tests green; **not tried on a phone** (owner checks). (The `:app` manifest switch clash found here is fixed, see the entry above.)
- **`main` — a walk ends by itself after 3 / 5 / 10 min without a step (user-requested; default 5, "never" to turn off).** Health hub settings › "end a walk by itself" (`HealthSettings.autoStopMin`, in backups). `WalkSession` checks every 15 s, flushes the step counter before deciding (batched steps from a sleeping phone), dates steps by the sensor event time, and saves the walk cut back to its last step (`trimmedWalkEnd`); a notification says it ended, and from one idle minute the walk notification and page warn "no steps for n min · ends at 5". Paused walks are never ended; no auto-pause, no auto-start. Unit-tested (`WalkAutoStopTest`); build and unit tests green; **not tried on a phone** (the emulator has no step counter): check a real walk with a stop, and one with the screen off in a pocket. See DECISIONS "A walk ends by itself".
- **`main` — a backup now carries the pictures behind live photos, slideshow and the photo wallpaper (user-reported: restored backup showed blank slideshow and live photos). NOT in 5.8.0 (580, built before this); goes into the next release.** The backup stored only the paths of private files, which a new install does not have. `BackupPhotos` (`:feature:start`) embeds each picture as base64 JPEG under a new `photoFiles` key (kept as they are up to 1.5 MB, else re-encoded; at most 60), `BackupExporter` adds them (manual export and auto-export; layout snapshots do not), and `importBackup` writes them back as new files and maps the live-photo, slideshow and wallpaper uris. A backup made before this has no pictures: its restore drops the photos whose files are missing (no blank tiles) and they must be picked again. Unit-tested (`BackupManagerTest`: key round trip, older file has none); `:core:data` and `:feature:start` compile; **not tried on a phone**, and the backup file gets larger with many photos. Release notes for it still to write when the next version is cut.
- **v5.8.0 (versionCode 580, 2026-12-15, built, not yet uploaded) — app list layouts + the hub-task bug-class fixes.** Live on Play is 5.7.1 (571). 5.8.0 = app list category pivot, "grid" and "2 col" styles, move apps between categories, your own categories, jump list on long pages (pivot checked on the phone by the user), plus: a picked wallpaper no longer vanishes at the home / lock chooser (personalize is a hub task that finished as the crop was confirmed; `HubTaskActivity` now waits for `wallpaperFlowActive`), "save a snapshot now" and "reset start layout" hand over to the main Start (`EXTRA_SAVE_SNAPSHOT`, `EXTRA_OPEN_RESET_SETUP`), a finishing hub task awaits pending writes (`awaitPendingWrites`), `SystemWallpaperSync.apply` returns the failure reason (toast, `TileShellWallpaper` log tag). `HubTaskSafetyTest` fails the build for the pattern. Notes in `docs/PLAY_STORE.md` "Release notes (v5.8.0)". What's-new card unchanged (570). Not checked on a phone: the wallpaper chooser, snapshot and reset flows after the fix; below Android 13 hub cards are blank (known).
- **`main` — category pivot: move apps between categories, and add your own categories (user-requested).** With the pivot on, an app's long-press menu has "move to category": every built-in category, your custom ones, "other", "new category…" (a name box; the app moves into it) and "automatic" (undo, shown once moved). `LauncherSettings.appCategoryOverrides` (app key to category id; "other" forces "other") and `appListCustomCategories` (lowercase names, ids "c:name", cleaned by `cleanCategoryName`, 18 chars), both in backups; `AppListPivot.categoryOf` applies them (a choice pointing at a vanished custom category falls back to automatic), custom categories get a page only while they hold an app. Unit-tested (`AppListPivotTest`, `SettingsCodecTest`); release build installed on the Samsung; not tried on the phone. **Follow-up:** every custom category has a pivot page even when empty; holding its header (or the TalkBack actions) offers rename (its apps follow, `SettingsRepository.renameCustomCategory`) and delete (its apps go back to automatic, `deleteCustomCategory`). **Jump list on long pages:** a category page with more than 12 apps (`AppListPivot.LETTERS_MIN_APPS`) gets letter headers and the jump grid like "all" (short pages and "recent" stay flat; in the grid styles too). **Go straight to a category:** tapping the pivot header you are already on opens a full-screen list of every category with its app count (`CategoryPicker`; the current one in the accent; back or a tap outside closes it); the selected header has a small accent chevron pointing down to show it is tappable. Not done: reordering pages, moving several apps at once.
- **`main` — app list "2 col" style (user-requested, third of the mocked-up layouts).** Personalize › start › app list style › "2 col" (`AppListStyle.TWO_COLUMNS`): the tiles style two to a line, a 38dp square beside the lowercase name (up to two lines). Shares the grid's line machinery (`AppListGrid`, now with a `columns` parameter), so letter headers, recent, the category pivot and the jump grid all work. Unit-tested; release build green and installed on the Samsung; not looked at on the phone yet. Not built: text only, compact list.
- **`main` — app list "grid" style (user-requested, second of the mocked-up app list layouts).** Personalize › start › app list style gains "grid" (`AppListStyle.GRID`): the tiles style's square icons four to a line with the lowercase name under each, 52dp, letter headers as outlined squares, recent and the category pivot both work, the jump grid targets the right line (`AppListGrid` in `AppListFilter.kt`, rows built inside the one `LazyColumn`). Unit-tested (`AppListPivotTest`, `SettingsCodecTest`); debug and release builds green; release APK installed on the Samsung over the existing install (same key); **not looked at on the phone yet**. Not built yet: text only, two columns, compact list.
- **v5.7.1 (versionCode 571, 2026-12-07, built, not yet uploaded; 570 never uploaded) — health walks, hubs as recents cards.** Live on Play is 5.6.0 (561; 560 was refused for the implied `android.hardware.wifi`, so the manifest now has optional wifi and location `uses-feature`, kept here). 5.7.0 = health hub walks (GPS route on OpenStreetMap tiles, pace bars, elevation gain, MET calories with a weight setting, sleep, air, steps by hour), every hub its own recents card and app-list / quick-search entry (`tileshell.hubTasks` and `tileshell.hubEntries` are true in `gradle.properties`, user-confirmed working), pinnable quick-panel toggles. Notes and upload checklist in `docs/PLAY_STORE.md` "Release notes (v5.7.0)"; what's-new card is 570; hosted privacy policy page (`docs/index.html`) now has precise location, the location foreground service and OpenStreetMap. **Before uploading:** declare the health and location foreground-service types (video), Data safety precise location + OSM, publish the policy page. Unit tests green; release not built.
- **`main` — app list "category pivot" option (user-requested, first of several app list layouts mocked up).** Personalize › start › app list style › "category pivot" (`LauncherSettings.appListPivot`, default off, in backups via the codec; works with icons or tiles). The list gets a Lumia pivot header ("all · recent · each category with apps · other", `AppListPivot` in `AppListFilter.kt`, categories from `AppCategories.classify`), one page at a time; "all" is the alphabetical list with letter headers and the jump grid, the other pages are flat; "recent" moves from the top of the list to its own page; a search shows the flat results. Pages switch by tapping a header or swiping sideways over the list (a swipe right off the first page goes back to Start). Start's pager reads every touch first (Initial pass), so the list registers its area in `GestureVetoZones` (`:core:design`, `LocalGestureVeto`) and the pager skips touches that start there; before this the header could not scroll sideways at all. Unit-tested (`AppListPivotTest`, `SettingsCodecTest`); build and unit tests green; **not seen on screen**. Not built yet from the same mock-up: text only, tile grid, two columns, compact list.
- **v5.7.0 (versionCode 570, 2026-12-07, not yet built or uploaded) — health walks, hubs as recents cards.** Live on Play is 5.6.0 (561; 560 was refused for the implied `android.hardware.wifi`, so the manifest now has optional wifi and location `uses-feature`, kept here). 5.7.0 = health hub walks (GPS route on OpenStreetMap tiles, pace bars, elevation gain, MET calories with a weight setting, sleep, air, steps by hour), every hub its own recents card and app-list / quick-search entry (`tileshell.hubTasks` and `tileshell.hubEntries` are true in `gradle.properties`, user-confirmed working), pinnable quick-panel toggles. Notes and upload checklist in `docs/PLAY_STORE.md` "Release notes (v5.7.0)"; what's-new card is 570; hosted privacy policy page (`docs/index.html`) now has precise location, the location foreground service and OpenStreetMap. **Before uploading:** declare the health and location foreground-service types (video), Data safety precise location + OSM, publish the policy page. Unit tests green; release not built.
- **Hub switches now default `true` (2026-11-24, user-requested):** `tileshell.hubTasks` and `tileshell.hubEntries` are on in `gradle.properties`, so builds from `main` have hub recents cards and app-list hub entries (set to `false` to go back to hubs as layers). versionCode untouched.
- **`claude/nervous-shannon-7b9b4e` branch — health hub: walk, sleep and air pages, steps by hour, tile faces (user-requested, 2026-11-24, in `main`).** Pivots today → walk → sleep → air → week → apps; no new runtime permission (`FOREGROUND_SERVICE_HEALTH` is install-time). Today: busiest hour beside the ring and a 24-bar "steps by hour" chart (`HealthHourly.kt`, `steps_hourly.txt`, 14 days; walk hours green). Walk: start / pause / stop, time, steps, distance, floors (barometer), pace, steps a minute; `WalkSession` + foreground service `WalkService` (type health, ongoing notification), last 50 walks. Sleep: an estimate from the battery log's screen spans (+ usage events), timeline, week chart, next alarm, optional bedtime reminder (`SleepReminder`, off by default). Air: Open-Meteo air quality + UV + best walk hour, fetched only when the page is shown / refreshed (`AirRepository`). Start tile (`HealthTile.kt`, `HealthTileLogic.kt`): ring + hourly strip + round walk button at medium, everything at once with labelled buttons at wide / large, small unchanged; the back takes turns over sleep (until noon), air (AQI 51+ / UV 6+, cache only), last walk and the apps; a walk can be started, paused and stopped from the tile (green plate, "stop this walk?" once, 10 s summary), the quick-actions cluster ("start walk" first) and the notification, all through `WalkSession`. Unit-tested (`HealthPagesLogicTest`); `assembleDebug` and the full unit suite green. **Not seen on screen at all** (owner checks on the Samsung; no emulator): the pages, barometer / floors, a real night's sleep, the foreground service with the screen off, the walk notification, the bedtime alarm, air with real data, the tile faces and the tile's walk buttons. Play Console needs a foreground-service (health) declaration (`docs/PLAY_STORE.md` checklist). Privacy policy (md + hosted html), About, guide and DECISIONS updated.
- **`hub-unify` — blank recents cards fixed (2026-11-24):** a hub closed with Back left its card in recents with a blank picture (a document task with its own launch mode is kept after finishing); Back now removes the card (`finishAndRemoveTask`), and a hub task leaving before its window turned opaque turns opaque in `onPause`. Signed switches-on APK built, not yet installed (phone not reachable). See DECISIONS "Blank cards after Back".
- **`hub-unify` branch (latest `bfd23e5f`; `main` is at `bdf551cd`, so these later changes are not in `main`) — hub tasks, status for the observation period.** Both switches (`tileshell.hubTasks`, `tileshell.hubEntries`) are still `false` in `gradle.properties`; the phone runs a signed build with both on. Since the earlier entries: every hub, home settings and the panchang is its own recents card (`HubTaskActivity` + one `<activity-alias>` per hub for the icon and label; music has `MusicHubActivity`); hub tasks are transparent windows over the real Start (`Theme.TileShell.HubTask`, no second Start drawn), turn opaque 450 ms after a hub has opened and transparent again just before it closes (`HubWindow`, `StartViewModel.beforeHubClose`, Android 13+), so the hub grows out of the tapped tile, shrinks back with no screen swap, and recents gets a picture; the moon phase tile opens nothing; the calendar hub's "systems" page pins once per tile and shows a pin or a check; the photos tile pins once. **Open observation (user, couple of days):** some existing hub recents cards go blank while the current one is fine, possibly old cards stored by earlier builds; if fresh cards go blank too, find out which hub and what was done before leaving it. Fallback already designed: `setRecentsScreenshotEnabled(false)` for a placeholder card (icon on colour). **Known gaps:** below Android 13 the cards are blank; a flash may show at the start of a close if the transparent switch takes over 120 ms; not merged: nothing after `bdf551cd`. See DECISIONS "Every hub as its own task" and the entries after it.
- **`hub-unify` branch (on top of the hub work now in `main`; not merged) — one way to pin: from where a thing belongs (user-requested, behind `tileshell.hubEntries`).** App-list / quick-search entries now also for "home settings" (found by personalize / personalise) and "quick settings"; the panchang is a calendar system, not an entry; quick panel toggles pin to Start by holding them (`QuickToggleTile`); the calendar hub has a "systems" page with chips, region-based first choice, and pins for systems, moon phase and countdown; pinned apps show "n unread" / "n new" on their front (mail and messages tiles are no longer needed); the photos slideshow tile is pinned from personalize › live photos and from the gallery app's menu; the edit bar's "add live tiles" button is hidden with the switch on. Unit-tested (`QuickToggleTileTest`, `CalendarSystemDefaultTest`, `GenericCountWordTest`, `HubEntriesTest`, `AppListFilterTest`); debug build and unit tests green; **not yet seen on a phone**. Not done: the sheet itself is still in the code (shown when the switch is off); theme / lock screen / sliders from the quick panel; WidgetListSheet entries for mail, messages and photos remain for switch-off builds. See DECISIONS "One way to pin".
- **`hub-recents` branch (experiment, not merged, versionCode untouched) — hubs as their own Android task and as searchable entries; two Gradle switches, both default false.** `tileshell.hubTasks` (scheme 1): the music + videos hub runs in `MusicHubActivity` (`:app`, own `taskAffinity` `com.tileshell.musichub`, `singleTask`, `exported=false`, declared only in `app/src/hubTasks/AndroidManifest.xml`, merged only while the switch is on) hosting the unchanged `MusicHubScreen`; `StartViewModel.openMusicHub` tries `HubTasks.openMusic` first (music tile, back-face menu, glance card, app list / quick search), the media notification and `MusicMediaSession` session activity point at it, the old in-MainActivity layer is the fallback. The launch uses the same grow-from-the-tile plate as apps (`LaunchOrigin`); the hub's own `hubReveal` grow is lost (nothing of Start is behind another window). `tileshell.hubEntries` (scheme 2): 14 hubs as blank-package `AppEntry`s (`HubEntries`, activity `hub:<id>`, recent key `/hub:<id>`) in the app list and quick search, opening through callbacks (`onOpenHub` → `StartViewModel.openHub`) and recorded for the "recent" section, at most 2 hubs there (`MAX_RECENT_HUBS`); each row is a coloured plate (`HubPlate`: square in tiles style) and its long-press menu offers "pin to start" (`StartViewModel.pinHub`). Unit-tested (`HubEntriesTest`, `AppListFilterTest`); `assembleDebug` and the full unit suite green with the switches off; manifest checked with aapt both ways (off: no `MusicHubActivity`; on: one non-exported activity, no new permission). **Seen on the emulator (switches on):** the music tile tap and `debug.hub=music` open the hub as its own recents card (`dumpsys activity recents`: task `com.tileshell.musichub` beside `com.tileshell`), it renders, Back returns to TileShell, Home leaves the card. **Not seen:** the app-list / quick-search entries on screen (the 2 GB emulator kept hitting ANRs), the lock-screen control, the notification tap, the media session on a car, anything on the Samsung (it could not be reached over wifi adb; the release-signed switches-on APK is in the session notes folder). **Later, user-requested: every other hub is its own recents card too** (`HubTaskActivity`, a `MainActivity` subclass hosting Start with the hub open, document task per hub; see DECISIONS "Every hub as its own task"); built and installed on the Samsung, not yet confirmed there. See DECISIONS "Hubs as their own Android tasks, and as searchable app-list entries".
- **`main` — units follow the region: °C / km/h / km, or °F / mph / miles (user-requested; folded into 5.6.0, notes in `docs/PLAY_STORE.md`).** Personalize › tiles › "units" (auto | °C · km | °F · miles; `LauncherSettings.unitSystem`, `UnitSystem`, default auto, in backups via the codec). Auto is imperial for the US and a few other regions (`Units.IMPERIAL_REGIONS`), else metric. `Units` (`:feature:livetiles`) holds the choice in snapshot state (so tiles recompose) and mirrors it to prefs for widget workers (`Units.load`); `tempLabel` / `highLowLabel` (weather tile, hub, glance card, widget), the hub's wind line, the battery temperature and the health hub's distance and height go through it. Stored data stays metric. Unit-tested (`UnitsTest`); build and unit tests green; **not seen on screen**. UK (°C but miles / mph) is treated as metric; no separate per-quantity choice.
- **v5.6.0 (versionCode 560, 2026-11-06, not yet uploaded) — the keyboard ships as a beta, in place of the never-released 5.5.0 (user-requested).** 5.5.0 (550) is uploaded to Play but not released, so 5.6.0 replaces it: every 5.5.0 point plus the TileShell keyboard (`tileshell.keyboard=true` in `gradle.properties`; voice stays off, no RECORD_AUDIO). Labelled BETA (personalize › system row, About, what's-new). The typing test and the glide test are debug builds only now (`feature/keyboard/src/debug/AndroidManifest.xml`, the settings rows behind `BuildConfig.DEBUG`), so a release has no testing screens (the old keyboard-test APK flow no longer has the glide test). The what's-new card (versionCode 560) introduces the Windows Phone-style keyboard with a link to Android's keyboard list, then the 5.5.0 / 5.3.0 points; no hubs-setup offer. About and the guide have a keyboard (beta) group (guide: how to turn it on, wordflow, key size / spacing, smart touch, languages). Docs: `docs/PLAY_STORE.md` "Release notes (v5.6.0)" (480-char blurb, changelog, upload-day checklist with the keyboard / Data safety items), full description 3944 / 4000 with a Keyboard (beta) section and keywords, Data safety keyboard note; privacy policy (md + hosted `docs/index.html`, to publish) has the keyboard rows, section and stored-data bullet again. Signed AAB + APK and a debug APK in `release-out/tileshell-5.6.0-*` (cert SHA-256 1a904ad5…, manifest checked: has the input method service and VIBRATE, no test activities, no RECORD_AUDIO); unit tests green; release APK installed on the Samsung. **Before uploading:** discard the 5.5.0 draft in Play Console, publish the privacy policy, update Data safety for the keyboard, re-record the accessibility video. Older entries below still say 5.5.0 for the same work.
- **`main` — launch / return animation: softer version tried and reverted (user-requested).** Tried: a longer shrink with a plate that dissolved near the tile and an icon that faded in late; a plate growing out of the tile at launch (the app's window flashed at the screen's corners over a half-grown plate); the app started 180-240 ms after the tap while the plate grew. The owner preferred the original (plate full-screen at the tap with a 90 ms fade-in, 260 ms shrink back into the tile), restored. The dissolve made the shrink read as a fade, not a travel; growing needs the app to start later, and an app's window can't be clipped like a hub. Not done: scaling Start itself behind the plate.
- **`main` — tile depth setting: off / tilt / lighting (user-requested; the press tilt itself already existed).** Personalize › tiles › "tile depth" (`LauncherSettings.tileDepth`, `TileDepth`, default `TILT`, in backups via the codec). `TILT` is the old `tiltOnPress` (12° lean, dip to 95%); `OFF` removes it; `LIGHTING` adds, while pressed and fading in with the dip, a highlight that slides away from the finger, a light-to-shade slope over the plate and a light / shade rim (`tiltOnPress(lighting = true)`, drawn inside the tile's layer with the tile's corner radius), and the face floats up to 6 dp against the lean (`pressParallax`, placed after the plate's fill and outline so only the face moves; both share a `TilePressState`). Draw-only, so layout, hit-testing and edit mode are untouched, and nothing is applied in edit mode or the read-only previews. Unit-tested (`TileTiltTest`, `SettingsCodecTest`); build and full unit tests green. **Not seen on the phone or emulator**: the browser mock-up was only a sketch, so check the strength of the highlight and rim on a light wallpaper and on glass / widget-card tiles.
- **`main` — keyboard: key haptics are much softer (user-reported: "very strong").** Light / medium / strong now buzz 5 ms at 35, 7 ms at 70 and 12 ms at 150 (were 8/70, 12/150, 18/255); long press and the swipe confirm scale with them. Default stays medium, which is now about what light was; pick "light" for the faintest. Test APK rebuilt and installed; not felt by me.
- **`main` — keyboard: "cha" is चा, not चहा, so पिवळ्याचा can be typed (user-reported).** The reading "consonant + ह" for kh / ch / th / ph / sh… (कहा for kaha) cost only 1.0, so the very common word चहा beat चा for "cha", and the compound fallback then built पिवळ्या + चहा. It now costs 3.2 (`SPLIT_H_COST`): "cha" → चा, "kha" → खा, "sha" → शा, "pivalyacha / chi / che / chya" → पिवळ्याचा / ची / चे / च्या; real words still win where they are the word (kaha → कहा, chaha → चहा, ekhi → एकही, apharan → अपहरण). Left as they were: "dha" still gives the word दहा before धा (ten is far commoner). Applies to Hindi too. Unit-tested; keyboard unit tests green; test APK rebuilt and installed on the Samsung; not typed on the phone yet.
- **`main` — keyboard: Hindi follows the same sound rules as Marathi (user-requested).** The lone-sound rule (kh gh th dh ph bh sh ksh gy dny shr tr dhy tt chh Th Dh → one letter), च्छ after a vowel (achha → अच्छा), श्च, the final dot, ट्ट and English-first for common English words are shared code and already applied to Hindi; probed and now covered by `TransliteratorTest`. New for Hindi: "mein" gives में (as well as मैं). Keyboard unit tests green; test APK rebuilt and installed on the Samsung; not typed on the phone yet.
- **`main` — keyboard: a sound's English letters typed alone give that one letter (user-requested).** kh gh ch chh jh th Th dh Dh ph bh sh Sh ksh gy dny shr tr dhy tt tth sch typed by themselves now put ख घ च छ झ थ ठ ध ढ फ भ श ष क्ष ज्ञ ज्ञ श्र त्र ध्य त्त त्थ श्च first (`LONE_SOUNDS` in `Transliterator`), ahead of the words they also spell (th → थ, not तह; gh / jh / ph no longer lead with the English letters). Longer words are unchanged. Unit-tested; keyboard unit tests green; test APK rebuilt and installed on the Samsung; not typed on the phone yet.
- **`main` — keyboard: छ words (छायागीत) and च्छ / श्च typed with English letters (user-reported on the phone).** "chhayagit" / "chayagit" give छायागीत, "chh" inside a word is also च्छ (achha → अच्छा, ichha → इच्छा, swachh → स्वच्छ, machhar → मच्छर) and "sch" is श्च (paschim → पश्चिम, nischay → निश्चय); at a word's start "chh" stays छ. Probed ~100 multi-letter sounds (kh gh chh jh th dh ph bh sh ksh gy dny shr tr tt dhy …): all reachable; remaining misses are words the list lacks. Unit-tested (`TransliteratorTest`); keyboard unit tests green; test APK rebuilt and installed on the Samsung; not typed on the phone yet.
- **`main` — keyboard: Marathi words with a dot on the last letter, double t (ट्ट), English first for common English words, pooled completions (user-reported on the phone: नट्टापट्टा, जायचं, करायचं, वाटायचं).** `Transliterator`: a final a, or a final n / m after the consonant, can be the dot (jayacha / jaychn → जायचं, asa → असं, hota → होतं); "tt" / "tth" are their own sounds that give त्त and ट्ट (nattapatta → नट्टापट्टा, in the list now with a few like it in `mr_extra.txt`); a common English word of 3–5 letters now leads when it is clearly commoner than the native word it reads as (the, and, had, man, are; पण, हात, तो still win; margin 30, English frequency 100, 150 where a Devanagari loan spelling exists such as the → दि; a longer word like namaskar stays native); completions of a word still being typed are pooled from the six likeliest spellings and ranked by frequency, cost and next-word context instead of only the first spelling's. Unit-tested (`TransliteratorTest`, `LoanWordsTest`); keyboard unit tests green; keyboard test release APK rebuilt in `release-out/tileshell-5.5.0-keyboard-test-release.apk` (not installed: the phone was not connected). **Not tried on the phone.** Not done: English next-word prediction ranking itself is unchanged; unknown Marathi words still come out as the cheapest rule spelling (medial ā is a guess).
- **`main` — first real glide numbers: 53% first, 70% top three on 40 words (the simulation said 95%).** The owner ran the glide test on the Samsung (pasted result; only the first four swipes' paths arrived, the paste was cut off; saved as `feature/keyboard/glide-recordings/real-1-partial.txt`, git-ignored, and `GlideReplayTest` reproduces the recorded answers exactly). What the data shows: real paths are far noisier than the simulated ones (starts and ends 0.5-0.7 key widths off, one swipe ended nowhere near its last letter so the word was not even a candidate: the hard "last letter near the end" filter), candidates' scores sit within 0.01-0.2 of each other, and the right word is often second or third ("people" behind "purple", "little", "another", "reach", "coming", "too", "quick"); rarer or longer words beat common ones ("throughout" over "through", "weekends" over "weekend", "impermanent" over "important"). So the weights (frequency 0.6, end 0.35, radii) were tuned for tidy paths and need retuning on real swipes. **Next:** the glide test now also saves every swipe to `Android/data/com.tileshell/files/glide-last.txt` on the phone (install of this build done, 2026-11-02), pull it with `adb pull /sdcard/Android/data/com.tileshell/files/glide-last.txt feature/keyboard/glide-recordings/` after a full run, replay with `GlideReplayTest`, and tune weights / make the end filter soft on it. One run of 40 is a small sample: a second run (another day, other hand position) before settling the numbers.
- **`main` — glide test, and a release build that includes the keyboard for the owner's own phone (user-requested; not for Play).** Keyboard settings › "start the glide test": 40 words to swipe on our keyboard (English); shows the decoder's answer after each, then the result and "share the result and recordings" (text: layout, each word, the decoder's words, the path in px). `GlideLog` (records only while the screen is open), `GlideTestActivity`, `GlideReplayTest` (put shared text in `feature/keyboard/glide-recordings/`, git-ignored, run with `-i`). **Test build:** `release-out/tileshell-5.5.0-keyboard-test-release.apk` = the 5.5.0 release build made with `-Ptileshell.keyboard=true` (cert SHA-256 1a904ad5…, same as the phone's current build, so `adb install -r` over it keeps data; versionCode 550; VIBRATE, no RECORD_AUDIO; input method service + typing test + glide test inside). `gradle.properties` still says `tileshell.keyboard=false`, so a Play release (the 5.5.0 AAB / APK in `release-out`, untouched) has no keyboard: **never upload the keyboard-test APK**; remake it with `./gradlew :app:assembleRelease -Ptileshell.keyboard=true`, then copy `app/build/outputs/apk/release/app-release.apk` under the "keyboard-test" name (copying it over the plain 5.5.0 names would clobber the upload build). Phone was not connected (only the emulator), so **not installed**: `adb install -r release-out/tileshell-5.5.0-keyboard-test-release.apk`, then turn the keyboard on in Android's keyboard list. Build and keyboard unit tests green; none of K2-K5 or glide seen on the phone yet.
- **`main` — glide typing: measured under harder conditions, two improvements (user-requested after K5).** `SwipeStressTest` (opt-in, `SWIPE_STRESS=1`; simulated paths): top-1 on common words 95% for tidy paths, 93% / 81% for noise 0.10 / 0.20 key widths, 93% for a thumb that lands off, but 59% / 24% when corners are cut hard (letters skipped, the information is gone); corner rounding and looser checks tried and not adopted (+4 points at most, worse on tidy paths). Done: the swipe path is shifted by the learned thumb offset (K3), and the words before the swipe rank its candidates (`SwipeDecoder.decode(likely = …)`, from the next-word model, English only; `SwipeDecoderTest`). Build and keyboard unit tests green; not tried on the phone. Next worth doing, see `docs/KEYBOARD-ACCURACY-PLAN.md` "Glide typing": a **glide test** that records real swipes and replays the decoder (to tune on real thumbs), then speed / turn points as letter evidence.
- **`main` — keyboard accuracy plan K5: key size and key spacing settings, and a "Windows Phone look" (user-requested).** Keyboard settings › "Key size" (small / normal / large / huge) and "Key spacing" (tight / normal / wide: key gap, row gap, side padding), and a one-tap "use the Windows Phone look" (large keys, tight gaps). `KeyMetrics` (`KeyMetricsTest`); `KeyboardScreen` / `KeyArea` take their measurements from it (landscape held to 1.1× , Devanagari's six rows capped at 56 dp). Defaults unchanged. Build and keyboard unit tests green; **not seen on screen**: check the Windows Phone look, Devanagari at "huge" and landscape on the phone. Spacing is cosmetic (a touch between keys always goes to one), key height is what affects accuracy. Next, user-requested: improve glide typing.
- **`main` — keyboard accuracy plan K4: spatial autocorrect (user-requested).** Each English letter typed keeps how well its touch fitted every letter (`TouchModel.evidence`; `KeyArea` → `onKey(key, evidence)` → `KeyboardController.wordTaps`, kept in step with the field by `syncWordTaps`, used only when the touches spell exactly the word). `Suggester` substitution cost is now `4 × (how much better the touch fitted the typed letter than the letter put back)`, 3–50, instead of a flat 15 / 45, so a touch that nearly landed on the neighbouring key is cheap to change and one dead on its key is not; applies to autocorrect, the strip's near words, first-edit candidates only. Simulated fast typist: mistyped common words fixed to the right word 79.0% → 82.0%, correct non-words wrongly changed 25.5% → 22.9% (`NoisyTapEvalTest` asserts it is never worse; `SpatialSuggesterTest`). A modest gain by design. Build and keyboard unit tests green; **not tried on the phone**. Note the 23-25% wrongly-changed figure is high for plain edit distance too (reversed words are one edit from real ones): the autocorrect level may be eager for unknown words, a separate tuning question. Next: K5 (geometry settings) or, if the typing test says so, work on prediction itself. Not in release builds.
- **`main` — keyboard accuracy plan K3: the keyboard learns where your thumbs land (user-requested).** `TouchCalibration` / `TapLearner` / `TouchCalibrationStore` (`TouchCalibration.kt`): eight zones (left / right half × four rows), running mean in dp of where touches land relative to the centre of the key they went to, shrunk towards the old 4 dp-above default, applied to every touch before the smart-touch model. Learned passively (a letter counts once the next key shows it was not deleted at once; a deleted letter followed by a neighbouring key counts triple for that neighbour); only numbers kept on the phone (`keyboard_touch` prefs), nothing in password fields. Keyboard settings › "Touch calibration": switch (default on), the learned offset, reset. Simulated odd grip: learned 3.7 / -8.5 dp against the true 3.7 / -8.6, wrong keys 1.07% → 0.59%; no worse for the other scenarios (`NoisyTapEvalTest`, `TouchCalibrationTest`). Build and keyboard unit tests green. **Not tried on the phone**; note the typing test now adapts as you type, so turn "Adapt to the way I type" off for a like-for-like comparison with smart touch on / off. Not in release builds. Next: K4 (spatial autocorrect).
- **`main` — keyboard accuracy plan K2: smart touch, likely next letters get bigger invisible targets (user-requested, the Windows Phone trick).** `TouchModel` scores each letter near a touch by closeness to its centre plus the log-probability of that letter being next after the typed prefix (`PrefixLetterModel`, from the word list weighted by frequency, cached per prefix; `Lexicon.nextLetterWeights`); guard rails: a touch in a key's central 56% is always that key, the prior is floored (every letter stays typable), function keys are untouched. On in plain text fields (also the "no suggestions" ones), off for passwords, email, web addresses, numbers, the symbol layer and Devanagari keys; in मराठी / हिन्दी letter typing the prefix is the English letters typed. Setting "Smart touch" in keyboard settings (default on). With simulated sloppy taps it cuts wrong keys on real words from 0.56% to 0.20% (normal) and 4.35% to 2.19% (fast), and leaves non-words about the same (`NoisyTapEvalTest`, floors in the test; `TouchModelTest`). Build and keyboard unit tests green. **Not tried on the phone**: run the typing test (keyboard settings) with smart touch on and off and compare; the simulation assumes taps scatter evenly round the key centre, which a real thumb may not. Next: K3 (per-user calibration from the typing test and accepted corrections). Debug builds only; the keyboard is still out of release builds.
- **`main` — keyboard accuracy plan K1: typing test and touch baseline (user-requested; stay on our own keyboard, keep the transliteration).** `docs/KEYBOARD-ACCURACY-PLAN.md` (K1–K5: measure, likely-next-letter touch targets, per-user calibration, spatial autocorrect, geometry settings). K1 adds `TapLog` / `TapReplay` (pure, `TapReplayTest`), taps recorded in `KeyArea` only while `TypingTestActivity` is open, the typing test screen (keyboard settings › "typing test": 8 sentences, no suggestions; speed and deletions for any keyboard, tap offsets, spread and mixed-up keys for ours), and `NoisyTapEvalTest` (baseline wrong-key rate with simulated sloppy taps: 0.00% careful, 0.56% normal, 4.35% fast; floors in the test). Build and keyboard unit tests green. **Not run on the phone**: type the same sentences on Gboard and on TileShell's keyboard and note the numbers; the touch model itself is K2.
- **v5.5.0 (versionCode 550, 2026-11-01, not yet uploaded) — release cut after 5.3.0 (live on Play), with the edge-to-edge Start grid.** Notes in `docs/PLAY_STORE.md` "Release notes (v5.5.0)" carry the additions of both 5.3.0 and 5.5.0 (480-char blurb, changelog in two parts, upload-day checklist). Since 5.3.0: music + videos hub, hubs and launched apps growing out of the tile, podcast / song resume, hub colour choice, people number picker, landscape wallpaper scroll, charging bolt, return-from-app and flip fixes. Same-day correction (user-requested): `GridGeometry.of` now uses the full width with an outer margin (sides and top) equal to the tile gap, so outlines stay visible at the screen corners (was the prototype's 9/393 side and 10/393 top; a 0 margin was tried and rejected because transparent and widget-card tiles touched the corners). Signed AAB + APK and a debug APK in `release-out/tileshell-5.5.0-*` (release cert SHA-256 1a904ad5…; the debug APK predates the grid change). Installed on the Samsung over a fresh install (the Play 5.3.0 copy was uninstalled first, since Play re-signs and the signatures differ), so the phone now has the upload-key build and Play cannot update it. Not checked: 5 / 6 columns, landscape and widget-cards style with the new margin. See DECISIONS "Start tiles use the full screen width (outer margin = tile gap)".
- **`main` — returning from an app lands on the page you left, not the first Start page (user-reported: from the second page or the app list).** `onNewIntent` ran `goHome()` for every Home intent. It now does that only while TileShell is on screen; coming back from an app calls `StartViewModel.returnFromApp()` (keeps page, app list and hubs; closes the long-press cluster, quick search and quick panel). Build and unit tests green; installed on the phone; **not yet confirmed by the user**. See DECISIONS "Returning from an app keeps the Start page and the app list".
- **`main` — apps launched from a tile no longer slide in from the right (user-reported after comparing AIO and Wide launcher).** Recorded the phone: AIO fades the app in place in ~0.1 s, TileShell's app slid in over the plate for ~0.3 s. AIO's home window shows the system wallpaper; TileShell's did not, so the system used the generic task-open slide. `Theme.TileShell` now has `windowShowWallpaper` = true. **Confirmed by the user on the phone.** The plate drawn by `LaunchRevealLayer` is unchanged (the user was asked nothing about it; say if it should go too). See DECISIONS "Apps launched from a tile no longer slide in from the right".
- **`main` — a tile stuck part-way through a flip (user-reported with a screenshot: the whatsapp tile left skewed, "flip stuck issue still exists").** The turn is drawn by the tile's own `TileFlipHost` (`tileFlip`), but driven by the `FlipTile` inside it. When the face is swapped for one that has no `FlipTile` mid-turn (a notification cleared or its count falling to zero, a face with no data, a stack changing member), the turn's coroutine is cancelled with the `FlipTile` and nothing finishes it, yet the tile kept drawing the stale angle. The host now counts the `FlipTile`s composed inside it (`TileFlipHost.drivers`) and `tileFlip` draws the turn only while there is one, so a tile left without a driver draws flat. The earlier safety net (snap on `ON_RESUME`) stays. Build and unit tests green; **cause inferred from the code and the screenshot, not reproduced**: if a tile still stays skewed, say which tile and what it was doing (a notification arriving / cleared, screen off, edit mode).
- **`main` — "hub colour" choice: same as tiles (default) or the chosen accent (user-requested, after the hubs followed the wallpaper colour).** `LauncherSettings.hubsFollowTiles` (default on, in backups via the codec): with the tile colour source on "wallpaper", Personalize › colours shows a "hub colour" row (same as tiles | accent) under the tile colour source; "accent" keeps hubs and sheets on the chosen accent (`uiAccentId` in `StartScreen`); the app list's letters, jump grid and search button (`LocalAccent`) follow the same choice. The row is hidden for the other tile colour sources, where hubs only have the accent. Unit-tested (`SettingsCodecTest`); build green; not seen on screen.
- **`main` — hubs and sheets take the wallpaper's colour when tiles do (user-reported: "if tile colour is picked from wallpaper, the same accent is not used in hubs").** Hubs, About, guide, backups, pickers, quick search, quick actions and the other sheets drawn over Start got `settings.accentId` (the plain accent) whatever the tile colour source. `StartScreen` now builds `uiAccentId`: the wallpaper's colour as a `"#RRGGBB"` id (`TileAccents.idForColor`; `TileAccents.forId` reads such ids, so no hub signature changed) when the tile colour source is "wallpaper", else the chosen accent; `HubScreensLayer`, `TileQuickMenuLayer`, `PanchangLanguageAskLayer` and the sheets below Start's tiles use it (the quick panel and glance page already used the wallpaper palette; Personalize was fixed earlier). Unit-tested (`TileAccentsIdTest`); build green; not seen on screen: switch tile colour to "wallpaper" with a wallpaper set and open a hub (a light wallpaper colour may make some accent text pale, as on the tiles).
- **`main` — a podcast episode that finishes carries on to the next newer episode not yet played (user-requested, "next unplayed, newer first").** `LocalMusicPlayer.onItemFinished` for an episode asks `nextEpisodeIndex` (`PlaybackPositions.kt`, by publish date, skipping episodes marked played, a part-way one counts) and plays it, resuming where it was left; after the newest it stops with the episode still shown. An episode started alone from the recent list gets its show's episodes as the queue once the feed is read (`extendEpisodeQueue`), so it can go on too. Before this the queue just went down the list (to older episodes) and wrapped round at the end, and from the recent list replayed the same episode. The next / previous buttons are unchanged (list order). Songs and radio are unchanged. Unit-tested (`PlaybackPositionsTest`); build and unit tests green; not heard (no podcast finished on the emulator), so check on the phone: let an older episode end and see it go to the next newer unplayed one.
- **`main` — podcast episodes and the last song carry on where they were left, and played episodes say so (user-requested).** `PlaybackPositions` (`:feature:livetiles`, own prefs file `tileshell.playback`, not in backups): every podcast episode keeps its position (newest 200), the local library keeps only the last song played, radio nothing. `LocalMusicPlayer` saves every 10 s while playing and on pause, stop, release, skip and track change; a position in the first 5 s or last 10 s counts as "start over" (`resumeStartMs`). Starting an item from a list, the car, voice or a restart resumes it (`playItems`); next / previous start from the beginning. An episode played to its end (or left in its last 10 s) is marked played: the episodes list and the recent list show "played" (dimmed title), "8:20 left" in the accent for one part-way through, nothing for one not started (`episodeProgressLabel`); playing a played episode again starts it over and it stays "played" until it is part-way through. Unit-tested (`PlaybackPositionsTest`); build and full unit tests green; **not seen on screen / not heard** (no podcast listened through on the emulator), so check on the phone: stop an episode mid-way, play it again, and let one finish.
- **`main` — the people hub's call / message / whatsapp buttons let you pick the number when a contact has several (user-requested); the hub's search box takes focus when opened.** `phoneNumbers` (`ContactsSource.kt`) lists every number with its type, default first, then the one marked primary, then card order, the same line written two ways listed once (`orderPhoneNumbers`, unit-tested in `PhoneNumbersTest`). With one number the buttons act at once; with several they open a menu under the button ("number · mobile · default"). Used by the hub's expanded contact row and the favourites quick sheet (`PhoneNumberAction`); quick search's contact menu still dials the default (`primaryPhoneNumber`, now the first of that list). Search: `PeopleSearchField` requests focus and raises the keyboard when it appears (the app list's search already did). Build and unit tests green; **not seen on screen** (the emulator has no contact with two numbers), so check on the phone. Other hubs' search boxes (music search / browse, markets, news) were not checked for the same focus gap.
- **`main` — hubs and launched apps grow out of the tapped tile (user-requested, iPhone / One UI feel).** Hubs (all 14 `SheetStage` hub screens) open by scaling and clipping out of the tile's rectangle, with a colour plate fading away (the wallpaper's most prominent colour when a wallpaper is set, as for the launch plate, else the tile's colour), and close back into it (`Modifier.hubReveal`, `HubOrigin`, `:core:design`; `HubRevealTest`); widget stacks and folders record their tile too; a hub opened from the quick panel, another hub or an intent still slides up. **Hub motion confirmed on the phone by the user.** App launches: the system ignored every launch-animation option on the Samsung (scale-up, custom; the working task-level one is hidden API), so TileShell draws it: `LaunchRevealLayer` grows the tile's colour plate with the app's icon to fill the screen while the app starts, holds while the app is in front and shrinks back into the tile when you return (`LaunchOrigin.onLaunched` from `AppLauncher`, `LaunchOriginTest`). Build and full unit tests green. The return into the tile was recorded on the emulator (Play Store plate shrinking into its tile); the expand is hidden there because the emulator hard-cuts to the app window. The app starts at once and the plate is full-screen from the tap (90 ms fade-in, with the app's icon), in the wallpaper's most prominent colour when a wallpaper is set (a photo's largest coloured area by Palette, `prominentColor`; a gradient's first layer colour) and the tile's own colour otherwise; on return it shrinks into the tile and takes the tile's colour on the way. The launch also asks for a clip-reveal from the tile (`makeClipRevealAnimation`, may be ignored like scale-up and custom were). **Not seen on the phone yet**; installed on the phone for the user to judge. Not done: Start dimming or zooming behind a hub, the long-press cluster's shortcuts and quick search launches (no origin recorded). See DECISIONS "Hubs and apps grow out of the tapped tile".
- **`main` — the music tile is called "music + videos" and its apps lists are editable (user-requested).** The tile label changed (new installs from the template; an existing hub tile labelled "music" is renamed once by `migrateMusicTile`). The hub's apps page is now the shared `HubAppsPage` (`HubKind.MEDIA`, `hub_apps_media` in backups): "edit apps" in the app bar adds apps from "+", drags them between "music" and "video and ott", or takes them off; the pinned `mediaapps` tile follows the same choices (`mediaSectionsOf`); both order most used first (usage access, with the usual one-line prompt on the page), the tile showing apps with notifications before that. Unit-tested (`MediaAppsTileTest`, `LayoutSeederTest`); build green.
- **`main` — the music hub is "music + videos": videos from chosen folders, a video and ott apps section, and a tile for the apps page (user-requested).** New "videos" page after library (pivots play, library, videos, podcasts, radio, apps, history; hub title "music + videos"). Videos come from folders picked with the system folder picker (`VideoPrefs`, `LocalVideoLibrary`, `VideosPage.kt`), so there is no storage permission (`READ_MEDIA_VIDEO` would need a Play declaration); a tap opens the video in the phone's default player, so there is no resume bar or "continue" tile (TileShell can't know the progress). "recent" = videos opened from the hub, "all" = newest first; thumbnails and lengths cached. The apps page has "music" and "video and ott" sections (`AppCategories.isVideoApp`: video category or a known streaming package); "pin to start" in the hub's app bar on the apps page pins the whole page as a `mediaapps` tile (`MediaAppsTileFace`: video apps on one face, music apps on the other, icons tappable with badges, a tap elsewhere opens the hub on apps; `StartViewModel.pinMediaApps`; also in "add live tiles"); no per-app pin (user-corrected). About, privacy policy (md + hosted) and DECISIONS updated; unit-tested (`VideoRecentsTest`, `AppCategoriesTest`); build green; checked on the emulator: apps page (YT Music under music, YouTube under video and ott), and the choose-folders screen. **Not seen:** the new apps tile on Start (built, unit-tested `MediaAppsTileTest`, not yet seen), the videos grid with real videos (no video file on the emulator), the folder picker, opening a video in a player. **Not done:** the Start tile is still labelled "music" with no "videos" entry on its back menu (five entries are unchecked on one-row sizes), hand-picked single files, editing the apps lists, a video row in history, the news hub's live tv as a hub page.
- **v5.3.0 (versionCode 530, 2026-10-14, live on Play) — the 5.2.0 build renumbered, with the live tv screen-hold fix.** 5.2.0 (520) was uploaded and discarded in Play Console because of the bug (the news hub's live tv player left TileShell's window holding the screen on, so the system screen timeout never fired; fixed in `NewsHubScreen.kt`, confirmed on the Samsung, see DECISIONS "Live tv player left the window holding the screen on"). Same release notes as 5.2.0 apart from the version (`docs/PLAY_STORE.md` "Release notes (v5.3.0)", blurb 'TileShell 5.3.0', checklist retitled). Signed AAB + APK and a debug APK in `release-out/tileshell-5.3.0-*` (release cert SHA-256 1a904ad5…, no RECORD_AUDIO, `jarsigner` verified). The `tileshell-5.2.0-*` and `5.1.0-*` files are stale (510 and 520 are burned in Play): do not upload them. Older entries below still say 5.1.0 / 5.2.0 for the same work. Phone currently runs the 5.2.0 release build plus this fix; 5.3.0 not installed yet.
- **v5.2.0 (versionCode 520, 2026-10-12, not yet uploaded) — the 5.1.0 build renumbered.** Play Console reported versionCode 510 already used, so everything described under 5.1.0 below (and the dual-screen / quick settings tile re-cut of today) ships as 5.2.0 / 520 with nothing else changed. `docs/PLAY_STORE.md` "Release notes (v5.2.0)" and the upload-day checklist are retitled (blurb header "TileShell 5.2.0", still 492 chars). Signed AAB + APK and a debug APK in `release-out/tileshell-5.2.0-*` (release cert SHA-256 1a904ad5…, no RECORD_AUDIO). The old `tileshell-5.1.0-*` files are stale (510 is burned in Play): do not upload them. Older status entries and DECISIONS still say 5.1.0 for the same work.
- **v5.1.0 re-cut again (2026-10-12, still versionCode 510, not yet uploaded) — folds in the dual-screen / foldable layouts and the quick settings tile request.** `docs/PLAY_STORE.md` "Release notes (v5.1.0)": the 492-char Play blurb gains "Dual-screen and foldable layouts (Surface Duo, Galaxy Z Fold)" and "Add personalize to quick settings" (the Chinese stores line moved out of the blurb, it stays in the full changelog), and the full changelog has two new paragraphs. Signed AAB + APK and a debug APK rebuilt in `release-out/tileshell-5.1.0-*` (release cert SHA-256 1a904ad5…, no RECORD_AUDIO; full unit tests green). The in-app what's-new card is unchanged (still the 5.0.0 hubs card). Installed: Samsung has the earlier release build of today, the Duo the debug build; the final AAB / APK are not installed anywhere.
- **`main` — the personalize quick settings tile can be requested from the system (user-requested).** Android cannot add a tile silently; from Android 13 the app can ask and the user answers the system's dialog (`QuickSettingsTile.request`, `:feature:system`). Offered in both places: once on a fresh install when the welcome card is dismissed (`FirstRunHint`), and as an "add to quick settings" row under "android settings" in personalize › system, shown on Android 13+ while the tile is not on the panel. `PersonalizeTileService` records add / remove (`qs_tile_added`). Below Android 13 the user still adds it from the panel's edit mode. Unit-tested (`QuickSettingsTileTest`); full unit tests and the release build green; checked on the emulator (row, system dialog, tile added). Not seen on the Samsung or Duo; the first-run path needs a fresh install to see. See DECISIONS "Asking the system to add the personalize tile to quick settings".
- **`main` — dual-screen and foldable layouts: hubs, Personalize, guide and About use both screens of a split window (user-requested).** A hinge that separates the window (Surface Duo, a Galaxy Z Fold half open; `androidx.window`, `:app`) is passed to the UI as `LocalHinge`; a flat unfolded Fold, tablet or phone has none and looks as before. Windows 600dp wide or more now get the glance page beside Start even when upright (`useTwoPanel`; `StartScreen`'s `isLandscape` means "two panels"); beside a vertical hinge the two panels are one screen each, below a horizontal hinge the glance page is the top screen and Start the bottom. `HubPanorama` sizes its sections so whole sections fill each screen with the spacing equal to the hinge (nothing under it), keeps the title and search on the first screen, and starts the sections below a horizontal hinge; `HubAppBar` centres its buttons on the first screen; every other `SheetStage` sheet keeps to one screen (`spanHinge` is opt-in: the 14 panorama hubs, Personalize, the guide and About). Pure logic unit-tested (`FoldLayoutTest`); full unit tests and the debug build green; checked on the phone emulator at 1800x1350 with the debug hinge `debug.hinge=v|h|fold|off` (people hub, About, Start, vertical and horizontal) and a normal phone unchanged. **Not seen on a real Duo / Fold**; not done: tabletop-posture layouts, overlays that do not use `SheetStage`, unequal screens. See DECISIONS "Dual-screen and foldable devices". **Follow-up (user-reported on the Duo: the startup screen spanned the whole window and the welcome screen's done button was not visible):** the first-run setup wizard, the welcome card and the what's-new card are now kept to one screen by `SingleScreenHost` (`core/design`; the right screen beside a vertical hinge, the bottom one below a horizontal hinge, a centred column of at most 560dp on any other window wider than that, nothing changed on a phone), with an opaque backdrop for the wizard; their centred buttons were landing under the hinge. "got it" on both cards is now a filled accent button. Checked on the emulator with the fake hinge (wizard steps 1 and 2, the reset button in view); the welcome and what's-new cards use the same host but were not seen. **Second follow-up (Duo: no sign the panorama scrolls sideways; bottom bar only on the left screen):** beside a hinge the second screen's bare top now lists the section names (the two on show bright, tappable), and `HubAppBar` gets `rightActions` so the section on the right screen has its own buttons (productivity: notes | tasks shows "+ new note" on the left and "+ new list" on the right); eight hubs now build their bar per page (`barActions(page)`). Checked on the emulator with the fake hinge; not yet looked at on the Duo.
- **`main` — the sports hub tile is live, as a flip tile: score on one face, the players on the other (user-reported: "sports hub is not with live tile", then "one side for score and other side for players; for cricket batters at the crease and bowling figures; text not fitting; space not used").** `SportsHubTileFace` (`SportsHubTile.kt`, `:feature:livetiles`) was only the sports glyph and the word "sports". A first version listed several matches as small rows; it did not fit or use the tile, so it was replaced by the team sports tile's own faces (`SportsFront` / `SportsBack`, now `internal`, already tuned per tile size): the front is one of today's matches (both sides with their scores, then the minute, kick-off time or "final", and "n/m" when several), the back is who is playing — in cricket the batters at the crease and the bowling figures, in other sports the scorers (`fetchMatchDetail` / `fetchCricketMatchDetail`, read for the first four matches on each refresh). `LiveFace.SPORTSHUB` now flips (`flips = true`), so the shared scheduler turns it; each time it returns to the front the next match shows. Matches are those of the teams followed on the hub, else of the followed sports, else every sport, live first, then the next kick-off, then finished (`sportsHubTileMatches`; the side shown is the followed team's, else the home side: `sportsHubTileViewpoint`). ESPN is read only while the live gate is on: every 90s while a match is in play, every 15 min otherwise, slowed by the Personalize sports rate (`loadToday` shared with the hub). The small size and a day with nothing on show the glyph ("sports · nothing on today"); tapping opens the hub. Unit-tested (`SportsHubTileTest`); build and full tests green; installed on the phone; **not seen on screen** (the emulator's debug gallery stays black), so check it on the phone while a match is on: both faces, a cricket match's crease / bowling lines, and the text at your tile size.
- **`main` — Play store listing texts rewritten for 5.1.0, with the two earlier rejections designed out (user-requested).** Short description (65 / 80): "Windows Phone style launcher with live tiles and full screen hubs", words only (no commas, hyphens, dashes, ampersands, symbols or emoji; the 2026-10-08 rejection said Play cannot promote an app whose short description has them). Full description (3909 / 4000), in `docs/PLAY_STORE.md`: plain word headings (no star symbols or ALL CAPS), a line that TileShell is independent of Microsoft, the new hubs (markets, sports, news, clock, shopping, health), news in 13 languages and China / HK / Taiwan, panchang in eight languages, Android Auto, quick actions, and two disclosure sections: "Notification access (optional)" (badges and previews, People, order updates and bank messages for Shopping and Money, on the phone only) and the optional Accessibility Service section naming exactly the three actions it performs (lock screen, recent apps through the dock button, notification shade by a left-edge swipe), which answers the 2026-10-08 rejection that the description must reflect AccessibilityService use. The text must still be pasted into Play Console by hand; keep the in-app disclosure, the service description and the demo video consistent with it.
- **v5.1.0 re-cut (2026-10-11, versionCode 510, not yet uploaded) — everything added after 5.0.0.** `docs/PLAY_STORE.md` "Release notes (v5.1.0)" now has a 421-char Play blurb (new features / bugs fixed) and a full changelog since v5.0.0 (Android Auto, six new hubs, quick actions, the whole-tile flip, app list rail and tiles style, panchang languages, news in 13 languages + China / HK / Taiwan, Chinese stores / couriers / wallets, backup, battery audit, fixes); the Android Auto Play Console checklist is kept. Signed AAB + APK and a debug APK rebuilt in `release-out/tileshell-5.1.0-*` (release cert SHA-256 1a904ad5…, no RECORD_AUDIO; full unit tests green). Not done: the store listing's full description does not yet mention the hubs added since 5.0.0, the news languages or Chinese support (3074 chars, room for ~900 more); the hosted privacy policy still has to be published.
- **`main` — Chinese stores / couriers / wallets, China · Hong Kong · Taiwan news, and Indian regional-language news (user-requested).** (1) **News regions:** China, Hong Kong and Taiwan join the country list with hand-picked outlets (`CURATED_COUNTRY_FEEDS`: CGTN, SCMP, Xinhua, People's Daily, Global Times, Sixth Tone, HKFP, RTHK, Focus Taiwan, Taipei Times) because Google News' English edition answers CN / HK / TW with the US one (checked live). China, Hong Kong and Taiwan also carry Chinese-language feeds (simplified for CN, traditional for HK / TW) beside the English ones, since choosing a country should bring its own language (user-reported: China showed no Chinese feed). A new **languages** group (listed second, right after India and world, so it is not buried under the countries) of 13 (`NEWS_LANGUAGES`, codes `LANG_HI` … `LANG_ZH`: Hindi, Marathi, Gujarati, Bengali, Tamil, Telugu, Kannada, Malayalam, Punjabi, Odia, Urdu, Assamese, Chinese) are regions like any other (several at once, each adds its own feeds: BBC's language services, TV9 / ABP / News18 / Asianet / OneIndia, Mathrubhumi, Dharitri, Prothom Alo, DW / RFI / NYT / FT in Chinese…, plus Google News in the language and its entertainment / sports / tech / business sections where Google serves it; Kannada, Odia, Urdu and Assamese have none, Google falls back to Hindi for them). Every URL was fetched over https and returned items when added; Google News and a few others are text only. The three region pickers (personalize › news region, the feed page's news settings, the news hub's settings) take one shared `NEWS_REGION_GROUPS` and show "india and world / languages / countries" headings (`RegionOption.group`). Live tv follows countries only (a language adds no channels). (2) **Shopping hub:** Taobao, Tmall, JD.com, Pinduoduo, Xianyu, Alibaba, Suning, Vipshop, Dangdang, Dewu, Yanxuan, Mi Store, Lazada, Shopee, Tokopedia, Coupang; Meituan, Ele.me, Hema, Dingdong; SF Express, Cainiao, YTO, ZTO, STO, Yunda, J&T, JD Logistics, China Post… by English and Chinese (simplified and traditional) names and known packages; order wording in Chinese (shipped / out for delivery / signed for / placed / cancelled / returned, offers, order and waybill numbers, "in 25 minutes", today / tomorrow, parcel-locker pickup codes shown like a delivery OTP, the parcel staying open until collected). (3) **Wallets and banks:** Alipay, AlipayHK, UnionPay, JD Finance, Octopus, WeChat Pay HK, LINE Pay Taiwan, JKOPay and Chinese bank apps (ICBC, CCB, CMB, PSBC, anything named 银行 / 銀行) are recognised as payment / bank apps by package or by an English or Chinese label. **Not done:** the money hub reads only rupee amounts, so a Chinese wallet's payments are not captured as transactions (they would need a currency in the log; yuan figures must not be added into rupee totals); WeChat itself stays a chat app (add it to the payment apps by hand for WeChat Pay). Unit-tested (`RssFeedTest`, `ShoppingParserTest`, `MoneyParserTest`); build green; not seen on screen, and no real Chinese notification was tried.
- **`main` — notification and news tiles keep their 2x2 type on bigger tiles, so the room holds more text (user-requested).** Start draws live faces above 2x2 at a larger density (`liveFaceScale`); the notification face (`NotificationFaceContent`: mail, messages, generic app, photos, people "what's new") now undo that with `CancelLiveFaceScale`, so letters stay 2x2-sized and `NotificationLook` gives the extra rows more message lines (up to 14). The news hub tile is deliberately excluded (RSS headlines are only 2-3 lines, so it keeps scaling up its type on bigger tiles; user-requested). Other live tiles (clock, weather, calendar…) still scale. Build and unit tests green; not seen on screen (the emulator's debug gallery didn't open), so check a 3x3 / 4x4 mail and news tile on the phone.
- **`main` — the app list has Windows Phone's fixed left rail: back arrow over a circled search button (user-requested, from a Nokia screenshot).** The 56dp rail (`SearchRail`, `AppListScreen.kt`) stays put while the list scrolls beside it. The arrow (`onBack`, wired in `StartScreen` to `settleTo(lastActiveBlockIndex)`) returns to the Start page you came from. The search button toggles the search box (focused with the keyboard raised, above the list); it is accent-coloured while a search is open or has text, and tapping it again clears and closes the search (the box also closes when the list is left). The old always-visible search bar is gone. Rail sits ~16% down the screen as in the reference. Build and unit tests green; checked on the emulator (rail fixed while scrolling, search 'gm' filters to Gmail, arrow returns to Start); not seen on the phone or in landscape.
- **`main` — the people hub shows each contact's full name (user-requested).** Contact rows (all, favourites, search) and the frequent-contacts avatars no longer cut a name to one line with an ellipsis; a long name wraps onto the next line (`ContactRow`, `FrequentAvatar` in `PeopleHubScreen.kt`). Build green; not seen on screen (check with a long name on the phone).
- **`main` — the app list's "tiles" style shows each app's original icon, uncut and in its own colours (user-requested).** It used to draw a monochrome / accent glyph (scaled 1.35x, so some icons were cut) on a plate of the icon's dominant colour. Now each row is the real icon on a square 44dp plate whose colour is the colour around the icon's picture (`SquareOriginalIcon`, `surroundColor` in `AppListIcon.kt`): an adaptive icon's layers cropped to the window the system mask shows (so nothing inside the safe zone is cut) on the colour of its background at that window's edge — white for most of Google's; a legacy icon drawn whole on its own border colour, or on white / a dark plate when it has no border (a logo on transparency, dark plate when the picture is light). The monochrome-icons setting no longer touches this style. Checked on the emulator (Play Store, Gmail, Chrome, Calendar, Drive on white; Settings, Camera, Voice Access on their own blue). Not checked on the phone's wider range of apps: legacy icons without a border are the likeliest to need a look.
- **`main` — the app list's notification badge is the outlined circle in icons style too (user-requested).** Both app list styles now draw the Windows Phone badge (an outlined circle straddling the icon's top-right corner, number in the foreground colour); icons style still had the small accent pill. Build green; the badge seen on the emulator in tiles style (Gmail with the demo notifications), icons style uses the same code but was not seen.
- **`main` — every tile that shows items one after another uses the same slide-up (user-requested, "for all tiles").** `MessageSlide` (`NotificationTile.kt`: the next item rises from the bottom while the old one leaves through the top, ~450ms, clipped to the tile) now also steps the news tile's stories (was a 500ms cross-fade), the people hub "what's new" tile's entries on its back face (was an instant swap) and the photos tile's slideshow (was an 800ms cross-fade — the prototype's cross-fade is deliberately replaced; tell me if photos should go back). Notification, mail and messages tiles already use it. Widget stacks already slid vertically. Sports, calendar, productivity and the apps tile flip between faces and have no serial items, so are unchanged. Build and unit tests green; not seen running (check the news tile with stored news and a photos tile with several photos).
- **`main` — people-tile photos flip, and notification tiles flip from message to message, like Windows Phone (user-requested, from two videos).** (1) Each bubble of the people tile now turns over about its horizontal axis when its photo changes (old photo edge-on in 150ms, the new one up from the other side in 150ms, one global-style camera distance; the next photo is composed out of sight first so it has decoded). Timing read off the first video (a Lumia people tile: one cell flips at a time, ~0.25s each). Personalize › live tiles › "flip people photos" (`LauncherSettings.peoplePhotoFlip`, default on, in backups) turns it back to the old instant cut; `LocalPeoplePhotoFlip` carries it to the tile. (2) Notification tiles (generic app, mail, messages): the whole tile flips only between its front face (count / glyph) and its back face; the back's messages then step through serially with a slide — the next message rises from the bottom while the old one leaves through the top, ~450ms, clipped to the tile, the colour plate staying put (`MessageSlide`, read off the second video, where both changes slid the same way, upward); after the last message the tile flips back to the front (`NotificationFlipper` / `rememberNotificationFlipper`). Mail and messages tiles run this sequence themselves (3s on the count, 2.6s per message) rather than the shared random flip. (A first version flipped the whole tile for every message; the user corrected it.) Build and unit tests green; the slide's in-between frames and the people bubbles were not seen (emulator has no contacts with photos), so please judge the timing on the phone.
- **`main` — the size panel and tile settings sheet ease in instead of popping up (user-requested).** `rememberPanelAnim` (`StartScreen.kt`): a 260ms ease-out that fades each panel in with 14dp of slide, and fades the tile settings dim up to its 50% (the cut-out around the tile stays). Applies to both `TileSizeCellPicker` and `TileColorPicker`, however they are opened (quick actions, edit mode corner buttons). Build green; the motion itself not seen (adb can't open them reliably), so check by hand. They fade out too (180ms): every closing action of either panel (cancel, apply, a colour pick, the folder / stack / icon toggles, a tapped-outside dismiss) first fades the panel and then runs, through `PanelAnim.wrap` — the panel stays composed until then, and only the first closing action counts. Back / Home still remove them at once.
- **`main` — the panchang speaks eight languages and shows each region's festivals (folded into 5.1.0).** User-requested: English, Hindi, Marathi, Gujarati, Tamil, Malayalam, Kannada, Telugu. One setting for all panchang (`PanchangLanguage`, `ObservanceSettings.language`, pref `panchang_language`, in backups; default Marathi so existing tiles look as before); a language picker is asked once when a panchang tile or widget is first added (`PanchangLanguageDialog`, `StartViewModel.withPanchangLanguage`, `WidgetConfigureActivity`) and changed later on the hub's settings page. Tile (front, back, 1x1, month grid with tithi numbers), widget, and hub follow it: names and numerals from `PanchangNames` (Latin digits for English, Tamil, Malayalam), screen words from `PanchangText`, highlight / ekadashi / grahan names from `PanchangObservanceNames`, shared-word names into other scripts by `IndicTransliterator`. Festivals follow the language's region (`PanchangFestivals`: lunar dates, sun-enters-a-sign days such as Pongal / Vishu / Baisakhi / Chingam 1, and nakshatra-in-a-solar-month days such as Thai Poosam / Onam / Thrissur Pooram; English and Hindi show the pan-India and North India sets, Marathi keeps its old list); "show festivals" still turns them all off. Marathi spellings corrected on the way (मंगळवार, पौर्णिमा, अमावास्या, मंगळ). Unit-tested (`PanchangLanguageTest`, every festival once a year in every language); build green; checked on the emulator in the debug gallery in Tamil. **All translations and festival names were written by me and need a native speaker's review**; not seen: the other seven languages on screen, the widget, the hub, the first-add language question, festival dates against real almanacs (a day's difference is possible), the Tamil / Malayalam solar days near month edges.
- **`tile-quick-actions` branch (not merged) — long-press quick actions on a tile, optional (user-requested from a WP10 screenshot).** Always on — it was behind a Personalize switch (`tileQuickMenu`, off by default) while it was developed, and the switch was removed once the feature settled (an old settings file that still has the key just ignores it). Long-pressing a top-level app tile dims the rest of Start and opens a cluster of small accent squares beside it (`TileQuickMenu.kt`, `TileQuickMenuLayer`; placement is the pure, unit-tested `quickMenuSlots`: a column down the tile's right edge, left when no room, up to 3 as the tile's height allows, the rest in rows below, above when no room below): the app's own launcher shortcuts (up to 2, e.g. compose / search; `AppCatalogRepository.shortcutsFor`, needs TileShell as the default Home app, drawn with each shortcut's own icon), then size and colour (the tile's size picker and colour picker open directly, outside edit mode, through `StartViewModel.tilePicker` → `StartPage`), edit (a tile-only edit mode: just that tile's own controls to move, resize, recolour or unpin it — no page headers, "add page" or bottom edit bar; `StartViewModel.enterTileEdit` / `tileOnlyEdit`, reset when edit mode ends; tapping empty space or the tile exits), app info and unpin; size, colour, edit and unpin are hidden while the layout is locked. There is no "customize" entry: the tile's own customisation (size, colour) is part of the actions. A folder tile gets the cluster too: "open folder" ("close folder" while it is open) first, then size, colour, edit and "ungroup" (its apps go back to Start as their own tiles) in place of unpin; a widget stack gets it too ("open stack" / "close stack" first; the stack's own long-press already routed through the same handler, it was only excluded by the gate — checked on the emulator with the essentials folder turned into a stack through its database); an app inside an expanded folder gets it as well (size, colour, edit, app info and "take out", which sends the app back to Start as its own tile; the synthetic child id is resolved through `parseFolderChildId`, and the size and colour pickers already handled children) — checked on the emulator with youtube in the expanded essentials folder. The placement keeps a shifted-up side column whole near the bottom edge and stops rows short of the side column (found on the emulator, with the folder at the screen's bottom). Edit mode is entered from a long press on empty space (as before), the quick panel's new "edit tiles" tile, or Personalize's new "edit start" row (also shown with the option off). `StartPage` gets `onOpenTileMenu` and each tile reports its bounds (`onGloballyPositioned` after the size modifier, `boundsInRoot`); `StartViewModel.tileMenu` / `openTileMenu` / `closeTileMenu` (closed by Home and Back). Build and unit tests green; checked on the emulator: cluster beside the clock and people tiles (size, colour, edit, unpin; no shortcuts there, the emulator isn't the default Home app), the dim cut-out around the pressed tile, tapping colour and size opening their pickers, and (before the switch was removed) long press entering edit mode with the option off. Not checked: shortcuts in the cluster, app info, the cluster in landscape, near the bottom edge on a real screen, and the "edit tiles" / "edit start" entries.
- **`tile-quick-actions` branch — "open app" in the notification card (user-requested).** Beside reply / mark read / archive the card has an "open app" button that opens that very notification in its app (it reports the card's notification key as the displayed one and calls `NotificationCenter.openAndClear`, the way tapping the tile opens the one it shows — which, as for a tile tap, also clears the app's notifications); if the notification can no longer be opened it launches the app itself, else a toast. The buttons wrap onto a second row when there are four, and the card's height allows for it. Checked on the emulator (demo notification, no intent): the fallback opened Gmail; opening a real notification's own screen was not seen.
- **`tile-quick-actions` branch — a long press on a tile no longer also triggers a link or button on its face (user-reported on the music tile).** Long-pressing the music tile's "radio" / "podcasts" row opened the cluster and also the music hub: after the long press, `tileGesture` waited for the release without consuming it, and the row's own `clickable` read the release as a tap. `tileGesture` now consumes the rest of the gesture in the first pointer pass once its long press has fired (`PointerEventPass.Initial`), so the children never see a release to click on. Audited every tile face with interactive children: the music tile's rows and transport buttons, the people favourites tile (already ignores holds: `personTap` is time-limited), the timer-set, productivity, flashlight, tasks, shopping, money and health tiles all use plain release-based `clickable`s, so one fix covers them; no tile face has its own long-press handler. Checked on the emulator: long press on the music tile's radio row (cluster only, no hub) and on the productivity tile (cluster only, nothing launched); the flashlight, timer set, tasks, shopping, health and money tiles are covered by the same mechanism but were not exercised (not on the emulator's Start). The stack's own gesture and expanded-folder children go through their own paths and were checked earlier.
- **`tile-quick-actions` branch — the size panel sits next to the tile (user-requested).** The size picker (opened from the cluster or the edit-mode size button) used to be a bottom sheet; it now sits right under the tile being resized — under its previewed size, so it follows the tile as the preview grows — or right above it when there is no room below, and falls back to the bottom only when neither side fits (`TileSizeCellPicker`, pure `sizePanelTop`, unit-tested). The page's "scroll the tile above the panel" nudge now runs only in that bottom fallback. The tile settings sheet (colour, folder / stack and page options) is placed the same way (`TileColorPicker(tileRect)`, the tile bounds tracked while either picker is open), and its dim cuts the tile out so the tile stays bright; a tall sheet that fits neither under nor over the tile stays at the bottom. Checked on the emulator: the size panel under the people tile, following it from 2×2 to a 3×3 preview, and the tile settings sheet under it with the tile bright.
- **`tile-quick-actions` branch — the cluster acts on the notification the tile is showing (user-requested).** Long-pressing a tile whose app has notifications pins the cluster to the one the tile is displaying at that moment (`NotificationCenter.displayedKeyFor`, reported by the cycling faces; the newest when the tile shows its count / glyph face and so has no specific message). That notification is shown in a card right next to the tile (`NotificationCard`, placed by the pure, unit-tested `quickMenuPlan`: under the tile when it is in the upper half, above it otherwise, as wide as the screen; the other actions' mini tiles go in rows on the opposite side of the tile, or beyond the card when there is no room): app, sender and the message — the first three lines, with "more ▾" to read all of it (the card grows to the message's height, scrolling if it is very long, and the mini tiles step aside) — and reply / mark read / archive as buttons inside the card, each acting on that notification's key and only offered when it carries the button. Web addresses (http(s):// and www.) and email addresses in the message are underlined and tappable (`findLinks`, `linkifiedMessage`, `MessageLinks.kt`, unit-tested: sentence punctuation stays out, balanced brackets stay in, an email inside a URL is not a second link); a tap opens it (ACTION_VIEW, mailto: for an email) and closes the cluster — checked on the emulator, it opened Chrome. "Reply" opens a text box inside the card under the message ("reply to <sender>", send); the card rides above the keyboard (`imePadding`). The target is fixed when the cluster opens, so the tile cycling behind it can't change it. Checked on the emulator with demo notifications (card, quote); not with a real notification, and the "which message was showing" path only on the code level (the emulator's mail tile is 1x1, which never shows a notification face).
- **`tile-quick-actions` branch — cluster naming and tile-only edit polish (user-requested).** (1) "colour" is now **"tile settings"** (the sheet holds colour plus the folder / stack toggle, page and more), icon `settings`, and the sheet's title says "tile settings"; app info moved to the `help` glyph. (2) "edit" is now **"move"** (`grip` glyph): it enters the tile-only edit mode and plays a hint — the tile lifts and pulses three times while four arrows breathe over it (`Modifier.moveHint`, `MoveHint.kt`, draw-only) — so it is clear the tile can be dragged now. (3) In tile-only edit the selected tile no longer shows the corner indicators (unpin / folder icon, colour dot, size arc: `TileControls` draws nothing under `LocalTileOnlyEdit`) and the corner taps and the corner resize drag are off too (`editDragGesture(cornerButtons = false)`, `resizeHandlesEnabled = !tileOnlyEdit`); the full edit mode still has them. Checked on the emulator (labels, the lift and arrows, no corners once settled).
- **`tile-quick-actions` branch — notification actions in the cluster; notification tile text hierarchy (user-requested).** The cluster adds "reply", "mark read" and "archive" first when the tile's app has a pending notification carrying those buttons (the existing `QuickAction` / `NotificationCenter.performQuickAction`, as in the people hub's what's new); "reply" opens a one-line reply box (`ReplyBar`) over the dimmed Start. They act on the newest notification that offers the action; if the app rejects it a toast says to open the app. Not seen with a real notification (the emulator can't post as an app; the demo `debug.demo_mail=true debug.demo_actions=true` shows the buttons but cannot perform them). Also on this branch: the cluster placement keeps rows short of the side column only when rows sit above the tile and overlap it (a general no-overlap test now covers it). **Notification tile (back face), changed on this branch:** the sender is now a small semi-bold label (12sp, 11sp narrow) and the message is the text that fills the tile (15sp, 13sp narrow, 5–14 lines by size; 1-column tiles get `rows × 2 − 1` lines), like the news tile; user-reported that the big sender name took too much room. Checked in the gallery at all eleven sizes.
- **`main` — long press then drag on a tile starts move mode and carries the tile (user-requested).** The long press still opens the quick actions; if the finger then moves past 10dp before lifting, the cluster closes, tile-only edit starts for that tile (no "you can move it" hint — you already are) and the edit-mode grid gesture takes over the same finger: the tile lifts at once and follows it, with the usual reorder / merge / drop behaviour. Mechanics: `tileGesture` (after its long press it already swallows the rest of the gesture in the first pointer pass) calls `LocalTileDragStart` → `StartViewModel.enterTileEditByDrag` (refused when the layout is locked, so the cluster just stays), which arms `armedDrag`; `editDragGesture` (restarted by the edit-mode change) sees `armedDragId`, takes the already-pressed pointer as its "down" instead of waiting for a new press, treats the tile as already moved and drags that tile (corner buttons off). Checked on the emulator with a scripted press-hold-move-release: the people tile lifted with a shadow, followed the finger and dropped where released; a plain long press still opens the cluster. After the drop move mode stays on (tap empty space to leave), as after the cluster's "move". **Follow-up (user-reported on the phone: normal tiles moved, widget stacks did not — the page scrolled instead):** a widget stack has its own gesture in `StackTileContent` (not `tileGesture`), which after its long press only waited for the release; it now uses the same shared post-long-press helper (`swallowAfterLongPress`: swallow the gesture in the first pass, hand a drag over to move mode), and `tileGesture` itself now reads its callbacks through `rememberUpdatedState` and is keyed on nothing, so a recomposition during the press (opening the cluster recomposes the tile) can no longer restart it and drop the finger. **Second follow-up (phone: "the tile moves but I can't place it where I want"):** the grid gesture took the finger over some tens of ms after the long press and measured the finger's grip on the tile (`grab`) from wherever the finger had got to by then — well outside the tile on a quick drag — so the tile lagged the finger by that gap and, with the drop judged by the tile's own position, landed off target. The handover now carries the point first pressed, tile-local (`LocalTileDragStart(Offset)`, `ArmedDrag(tileId, grabX, grabY)`), and the lift uses it, so the tile is held by that same point and catches up to the finger at once. Checked on the emulator with a jumpy few-step drag: the tile stayed under the finger and dropped in the empty cell it was taken to. Not reproduced exactly as on the phone (the simple adjacent-cell drag landed correctly even before this change), so if placing is still off, the next suspects are auto-scroll for far targets and the sticky "drop on an occupied cell pushes it down" rule. Checked on the emulator, with the essentials folder turned into a stack through its database: the stack lifted and followed the finger and dropped; a normal tile still does; a plain tap still launches (Play Store) and a long press still opens the cluster.
- **`main` — the home-screen panchang widget's banner matches the tile (user-requested).** Same tones as the tile (black with white text for amavasya, white with dark text for purnima and for festivals on those days, amber otherwise; `CalendarSystemWidgetRefreshWorker` computes the strip with `observanceStripTone` and sets the background and text colours on the `RemoteViews`), and no banner on the widget's back face: the strip was a sibling over the widget's auto-flipping `ViewFlipper`, so it showed on both faces; in `widget_calsys_hindu.xml` and `widget_calsys_hindu_compact.xml` it now lives inside a `FrameLayout` wrapping the front face. Checked on the emulator by adding the widget to the glance page (today is an amavasya, with the amavasya highlight switched on in the panchang hub): a black "अमावस्या" strip on the front, none on the back. White (purnima) uses the same path and was not seen; the compact layout was not exercised.
- **`main` — the "edge strip" is called the dock (user-requested).** Every user-visible mention now says "dock" (Personalize › start group and row, the dock settings sheet's title, "enable dock", "dock order" and its description, About's "dock" group and its backup line, the accessibility service description in `strings.xml` and the in-app accessibility disclosure's "recent apps (dock)", and the Play demo script and `docs/PLAY_STORE.md` reviewer steps). Internal names stay `edgeStrip*` (code, `EdgeStrip.kt`, `EdgeStripSheet.kt`, the saved settings keys `edgeStripEnabled` / `edgeStripApps` …), so nothing saved or backed up changes. Older release notes in `docs/PLAY_STORE.md` still say "edge strip" (history). The keyboard's "suggestion strip" and the panchang tile's strip are different things and keep their names.
- **`main` — the panchang tile's banner is black on amavasya, white on purnima, and gone from the back (user-requested).** The day's highlight strip on the Hindu panchang tile (front) was always amber. It is now black with white text for the amavasya highlight and white with dark text for the purnima highlight; ekadashi and every other highlight keep the amber, and a festival falling on the new or full moon (Guru Purnima, Lakshmi Pujan…) takes the black / white too, judged by the day's tithi at 6 am (`observanceStripTone`, `StripTone`, `ObservanceStrip`; unit-tested in `ObservanceStripToneTest`). The back face no longer shows a strip at all (it used to on 4-wide / 3-tall tiles). Checked in the debug gallery (`debug.gallery='calsys|calsys:hindu'`) with each size forced to a different tone, then reverted: black, white and amber strips on the front, none on the back. Not seen on a real purnima / amavasya (the emulator's date can't be set); the purnima and amavasya highlights are off by default (Panchang settings), so they must be switched on to get a banner on those days. The home-screen panchang widget was brought in line in a follow-up (see the next entry).
- **`main` — the theme choice in Personalize shows a preview (user-requested).** Personalize › colours › theme was three text labels ("dark", "light", "auto"); each is now a small preview of the Start screen in that theme (`ThemeTile`, drawn on a `Canvas`: a dark background, a light one, and a diagonal split for auto, with a wide, two medium and three small tiles in the current accent) over its label, ringed in the accent when selected. Checked on the emulator (`debug`: launch with `--es com.tileshell.extra.OPEN_HUB personalize` opens Personalize). The quick panel's single cycling theme tile is unchanged.
- **`main` — the notification card follows the dark / light / auto theme (user-requested).** The card in the long-press quick actions (background, sender / app / message text, links, the inline reply box and its placeholder) was hard-coded dark; it now takes the resolved theme (`dark` passed into `TileQuickMenu`, `colorTokens(dark)`): a light card with dark text and darker-blue links in light mode, the old look in dark mode. The accent buttons and mini tiles keep white text on the accent in both. Checked on the emulator in both modes with the reply box open.
- **`main` — notification tiles are formatted like a Windows Phone flip tile (folded into 5.1.0).** User feedback #2, second half, with a reference mockup. The back face (`NotificationFaceContent`, shared by mail / messages / generic-app / photos tiles) is now: the sender as the title and the message under it at the top, the sender's photo as a faint (38%) circle behind the text, the app's name (lowercase) at the bottom-left and its icon at the bottom-right; a notification with a picture still fills the tile (`NotificationPhotoFace`, text now at the top over a gradient, name and icon at the bottom). One layout for all eleven sizes: type and line counts come from `NotificationLook` (rows divided by Start's live-face enlargement), a one-row tile puts the icon at the left and drops the name, a 1-column tile starts its text below the corner badge (no room beside it) and drops the icon. The generic notification tile's front is now the tile's own glyph and name (the count is the badge; it was a big "n notifications" face); mail and messages keep their "n unread / new" front, with the app icon in its corner now on the front only. Replaces the per-size layouts (`…Medium`, `…Wide`, `…Large`…) and `SenderAvatar`. Unit tests green; checked on the emulator for mail (every size, front and back) and the generic tile, using debug demo notifications — `debug.demo_mail=true` with `debug.gallery='mail||com.google.android.gm'` (quote it: the pipes are eaten by the device shell otherwise). Not seen: the photo variant (no demo picture), a sender-photo watermark (demo mail has no avatars), the phone with a real notification.
- **`main` — live tile flip is a Windows Phone flip: the whole tile turns under one global camera (folded into 5.1.0).** User feedback #2 from a tester ("lacks the authentic flip; should use a global 3D camera perspective rather than just rotating the text"), with two videos (a Lumia 1020-class phone and a W10M screen recording; frames pulled with an AVFoundation script, no ffmpeg here). Before, `FlipTile` turned only the face content inside the tile, so the colour plate stayed flat, and each tile had its own camera. Now `TileView` gives each tile a `TileFlipHost` and `Modifier.tileFlip` (`TileFlip.kt`, `:feature:livetiles`) draws the *whole* tile — plate, outline, face — turned about its own horizontal centre line by a 4x4 matrix whose eye is the middle of the screen (`flipMatrix`, `FLIP_CAMERA_DISTANCE_FACTOR` = 4 screen heights; 2 leaned too much sideways next to the videos). `FlipTile` keeps its signature: inside a `TileView` it drives the host's rotation and swaps faces at 90°; without a host (a preview) it turns its own box with the same camera. Timing from the video: ~0.4 s (was 0.5), easing (0.42, 0, 0.3, 1). Draw-only, so layout, hit-testing and edit mode are untouched. Unit-tested (`TileFlipTest`: rest = identity, centre fixed, far edge narrower, off-centre eye differs); checked on the emulator with the duration stretched to 8 s (whole tiles turn with their plates, perspective shared), then restored; installed on the phone, launches clean. Not seen at real speed on the phone. Not done: notification-tile formatting from the videos (user: later); glance cards (weather / agenda / now playing) don't flip at all today — the gadget cards that did were removed, so there is nothing to carry the new flip to yet; in landscape the camera is the middle of the whole window, not Start's half.
- **`main` — hub tiles and hub apps pages use the outlined-circle badge too (folded into 5.1.0).** User-reported: the earlier badge change reached Start tiles and folder children but not apps shown on a hub tile. The pinned hub tile's app icons (`PeopleAppIcon`, `PeopleHubPageTile.kt`) and the hub apps pages (`HubAppsPage`) now draw `OutlinedCountBadge` (`:feature:livetiles`, same look as Start's `NotificationBadge`). The edge strip's badge (`EdgeStrip.kt`) is still the old pill. Build green, installed on the phone; not seen with a real notification.
- **`main` — app list style: "tiles" (square Windows Phone tiles) as a personalization option (folded into 5.1.0).** User feedback #1 from a tester, with a real WP8 all-apps screenshot as the reference. Personalize › start › "app list style" (icons | tiles; `LauncherSettings.appListStyle`, `AppListStyle`, default icons, in backups via the codec). Tiles: every app sits on a 44dp square accent plate (the prototype's `.app-tile`) carrying its glyph (the monochrome-plate path forced square, glyph scaled 1.35× to fill past adaptive-icon margins), and each letter header is an outlined accent square the same size (`LetterHeader`). The plate follows the accent (wallpaper-aware); "monochrome icons" still decides the glyph tint. Unit-tested (settings codec); checked on the emulator. **Follow-up (same day, user-requested):** the plate takes the app's own colour (always, whatever the tile colour source — changed later the same day) — its most common saturated hue (`mostCommonHueColor`, 24 hue buckets; a plain average turned Gmail brown and Chrome olive), glyph black or white by contrast — and in tiles style the notification badge is the reference's outlined circle straddling the tile's top-right corner. Colours checked on the emulator; the badge was not seen (the emulator can't post a notification as an app in the list), so check it with a real notification. Start tiles' badge (and the folder mini-grid's) got the same outlined-circle look (`NotificationBadge`, `FolderChildBadge`: dark fill + light ring on dark themes, inverted on light), user-requested; it stays inside the tile corner rather than straddling it, since tiles clip.
- **`main` — the panchang tile's month (3x3 and bigger back) keeps its tithi numbers at a large system font (folded into 5.1.0).** User-reported: the calendar showed dates but no tithis. Reproduced on the emulator at font scale 1.5 in the debug gallery (`debug.gallery=calsys|calsys:hindu`): the bigger text pushed each cell's tithi line out of its fixed-height row and it was clipped. The month now lays out at font scale 1 (`PanchangMonthBack`, like the first-run sample previews), so the grid fits whatever the phone's font size. Checked on the emulator at 1.5× (3x3 and 4x4 backs show a tithi under every date); installed on the phone, launches clean. The tile's other faces still follow the system font.
- **`main` — double tap on empty Start space turns the screen off (opt-in) (folded into 5.1.0).** User-requested. Personalize › system › "double tap to lock" (`doubleTapLock`, off by default, in backups/settings). Two quick taps (each under 250ms and not moved, within 300ms and 100dp of each other) on empty space of Start, not on a tile, not in edit mode or with a folder open, call the same lock as the quick panel's lock tile (accessibility service, with its one-time disclosure when not enabled). The gesture only watches and never consumes (`doubleTapOnEmptySpace`), so taps, scrolls, long-press-to-edit and swipes are unchanged. The About text already promised this gesture; it now says where to turn it on. Unit-tested (settings codec); checked on the emulator (double tap raised the lock's accessibility disclosure, since the service isn't enabled there). Installed on the phone, launches clean; the actual lock not seen on the phone, which needs the accessibility service on (the quick panel's lock tile already asks for it).
- **`main` — the shopping hub knows US and European stores, couriers and order wording, and apps by what they are (folded into 5.1.0).** User-requested after the Ajio fix. `KNOWN_STORES` gains about 150 names beyond India's: US and EU shops (Walmart, Best Buy, eBay, Etsy, Zalando, MediaMarkt, Fnac, Tesco…), food and grocery delivery (DoorDash, Uber Eats, Deliveroo, Just Eat, Glovo, Lieferando, Instacart…), couriers (UPS, FedEx, DHL, USPS, Royal Mail, DPD, GLS, PostNL…) and their main packages. A short name must stand alone ("ups" is not found in "groups"). An app is also recognised by what its name says whatever the brand: shopping / shop / mart / marketplace / pharmacy, grocery / supermarket / takeaway, parcel / courier / shipment (also in German, French, Spanish, Italian and Dutch); "store" alone is deliberately left out (Play Store, Galaxy Store). Order and promotion wording gains the usual US phrases ("has shipped", "left at your front door", "your driver is nearby") and German, French, Spanish, Italian and Dutch ones for placed / shipped / out for delivery / delivered / cancelled and offers. An app the user put on the shopping hub's apps page counts through any of its launcher entries (`shoppingKindsOfPackage`), not just its main one. Unit-tested; installed on the phone, launches clean; not seen with real foreign notifications (times and "by 8 pm" arrival text are still read in English only).
- **`main` — the shopping-or-people rule covers every shopping app, not just ones TileShell knows by package (folded into 5.1.0).** User-requested follow-up to the Ajio fix. The rule already took any known store (Amazon, Flipkart, Myntra, Swiggy, couriers…) and any app the user put on the shopping hub's apps page; it now also recognises a shopping app known only by its name (e.g. "… Mart") once one of its notifications has been read (`ShoppingCapture.cachedLabel`). A store the hub has no name for, and an app's notifications that are neither an order nor a deal, still show where they were. Unit tests green; installed on the phone, launches clean.
- **`main` — a store's notification shows in shopping or in people, not both (folded into 5.1.0).** User-reported with Ajio. People's "what's new" (its list, filter chips, counts and the page tile) now leaves out a notification the shopping hub takes: an order update or a deal from a shopping / food / courier app, or from an SMS, email or chat that names a store (`shoppingClaims`, sharing `shoppingSourceOf` with `ShoppingCapture`, so the two can't disagree). A chat with a store that is neither an order nor a deal (or an OTP) stays in people, and nothing is left out when "read order messages" is off. Unit-tested; installed on the phone, launches clean; not seen with a real Ajio notification. The apps tile and badges on Start still count the app's notifications.
- **`main` — the Play Store tile shows its own icon; arriving orders expand and dismiss like deals (folded into 5.1.0).** User-reported: the store tile's category bag glyph looked the same as the shopping hub's. A tile with the `store` key and a real package now shows the installed store's own icon (`StaticTileGlyph`, folder mini-grid `FolderChildIcon`; the blank-package wizard sample keeps the glyph). On the shopping hub's "arriving" page each order (`OrderCard`) now works like a deal: tap opens the store's app, the arrow expands the whole message (`Order.message`) with "open in <store app>" and "dismiss", and a sideways swipe dismisses it (`SwipeToDismissRow`); progress line and the OTP box stay. Build and unit tests green; the debug build launches on the emulator. Not installed on the phone (not connected), and the arriving cards weren't seen with real orders.
- **`main` — the size picker is a cell grid with a live preview (folded into 5.1.0).** User-chosen design ("E with preview"). The bottom-right size button opens a 4×4 grid: tap or drag to where the tile should end and the tile is that size (`sizeForCell`; cells that aren't a size are dimmed, tall-only tiles get no one-row cells), the chosen rectangle is filled, the current size outlined, the label ("2×2 medium") is on the right, and the tile on Start grows live while it is open (the same preview the corner drag uses; there is no dimming scrim, a tap outside cancels). "apply" resizes (stacks and folder children through their own writes), "cancel" puts the preview away. The drag arc around the button still resizes by dragging. Unit-tested (`TileSizeCellsTest`); build, tests and a release launch fine; the picker itself was not exercised (adb can't select a tile in edit mode reliably), so try it by hand. The live preview shows the tile growing over its neighbours (shifted left when it would run off the right edge, as the real resize does); they reflow only on apply. Fixed after the first on-phone report: a tap on a cell left its release unconsumed, so the grid's empty-space handler left edit mode and closed the picker ("can't select"); apply is now a filled button, and on the phone its text was still squeezed out of a narrow side column, so the panel is now compact (34dp cells, a short label beside the grid, cancel / apply in a full-width row under it) and the tile stays on screen above it (the page scrolls so the previewed size is never under the panel, and gets extra bottom room while it is open). After a report that apply didn't always respond: it now always responds (with nothing changed it just closes), the preview is held ~0.5s after apply so the tile doesn't flash back to its old size before the resize lands, and the panel sits 24dp off the bottom edge (clear of the phone's gesture area). The preview now draws the tile AS the chosen size (`TileModel.withSize`), so it shows the face it will really have; before it stretched the old size's face, which didn't match the result. Checked on the emulator end to end (open, choose 4×2, live preview, apply).
- **`main` — a size button and size picker on the selected tile; the "bar above" option is removed (folded into 5.1.0).** User-chosen after trying the bar ("not good"): the existing X (top-left) and colour (bottom-left) buttons stay, and the bottom-right corner is now a size button drawn like the colour dot. Tapping it opens a size picker (`TileSizePicker`: every size as a to-scale shape with its dimensions and name, the current one ringed; tall-only tiles offer 2+ rows; picks go through the same resize writes as the drag, including stacks and folder children); dragging the same corner still resizes, as before. The bar commit was reverted. Build + unit tests green; installed on the phone; the picker itself was not exercised (adb can't select a tile in edit mode reliably), so try it by hand.
- **`main` — shopping hub deals and finished orders show their whole message, with expand and dismiss like people's "what's new" (folded into 5.1.0).** User-reported: deal and delivered messages were cut off. Each row (`MessageRow`) is now two lines collapsed; the arrow expands it to the full text (highlighted, with "open in <store app>" and "dismiss"), a tap opens the store's app, and a sideways swipe dismisses it (`SwipeToDismissRow` / `RowAction` from the people hub, now shared). Orders keep their latest full message (`Order.message`, an optional last column of `shopping_log.txt`, older lines still read; an app's title is part of it, an SMS's or chat's sender is not) and deals keep up to 1000 characters with their line breaks. Unit-tested; checked on the emulator with seeded deals (collapsed and expanded); installed on the phone; the delivered rows share the same component but weren't seen expanded.
- **`main` — setup, reset and welcome screens scroll with a big system font (folded into 5.1.0).** User-reported: with a large phone font the first-run / reset wizard cut off its content with no way to scroll, so setup couldn't be finished. Step 1 (style) and step 2 (set up your start) now scroll, with the button that moves you on (cancel / skip, or start / next / reset and its note) pinned under the scrolling content so it is always reachable (`WizardFrame(bottom = …)`); the apps list step already scrolled; the welcome card scrolls too (`FirstRunHint`); the fixed-size sample previews ignore the font size so their labels don't clip. Checked on the emulator at font scale 2.0 (`debug.hub=setup` opens the reset wizard in debug builds); installed on the phone.
- **`main` — dragging tiles: the last column no longer carries to the next page, and small tiles drag from anywhere (folded into 5.1.0).** User-reported. (1) The cross-page carry fired the instant the dragged tile's *centre* came within 32dp of the screen edge, which a small tile in the last column nearly is, so a little finger drift sent it to the next page. It now follows the *finger*: within 20dp of the edge and resting there 350ms (`edgeDirectionOf`, `carriesToNextPage`). (2) The selected tile's three 30dp corner buttons (unpin, colour, resize) covered most of a small tile, and a press on one never started a drag, so tapping or dragging from the bottom-right corner resized it again and again. Corner zones now shrink on small tiles (27% of the shorter side, `cornerZoneSize`), a corner is a button only for a tap released within 300ms, and moving the finger from a corner picks the tile up and drags it. Unit-tested (`DragEdgeLogicTest`); build green; installed on the phone; the drags themselves not exercised (adb can't synthesize them reliably), so please try it by hand.
- **`main` — personalize's backup group names what it opens (folded into 5.1.0).** User-requested: the single vague "manage backups" row is now the group "backups, snapshots & reset" with three rows, each with a one-line description: "snapshots" (restore points of your layout, kept on this phone), "backup file" (everything in one file, for a new phone or a safety copy) and "reset start layout"; each opens its own screen (`BackupSection`: snapshots = automatic snapshots, save now, restore a previous layout; backup file = export, restore, auto-export to a folder; reset). About and the guide use the new names. Checked on the emulator (`debug.hub=backup|backupfile|backupreset`); installed on the phone.
- **`main` — the backup screen is three clear groups (folded into 5.1.0).** User-reported as confusing ("restore layout" vs "file transfer"). Now: "snapshots on this phone" (automatic snapshots + frequency, save one now, restore a previous layout; layout and settings, kept only on the phone), "backup file" (export / restore a file with everything: layout, settings, notes, tasks, music favourites; plus auto-export to a folder; for a new phone or a safety copy) and "reset" (says it leaves snapshots and files alone). Each group opens with a plain description. About, the guide and the personalize row's subtitle follow the new names. Checked on the emulator (`debug.hub=backup` in debug builds); installed on the phone.
- **`main` — "features & info" (about) and "how to personalize" (guide) are panoramas; the quick settings tile uses the personalize tile's glyph (folded into 5.1.0).** User-requested. Both are now full-screen `HubPanorama`s with a back bar, their sections as pages: about = tileshell (version, accessibility), start, hubs, live tiles, glance, gestures, personalize, backup; guide = look, layout, glance, hubs, panel, system. The text was brought up to date (glance cards open their hubs, weather hub web links, timer set tiles and chime, shopping deals and store chats, photo notification tiles, the quick settings personalize tile, 9 wallpapers, the world clock disc). The quick settings tile's icon is the same circle-with-rays glyph as the personalize tile on Start (set in code too, as the panel caches icons). Debug builds open them with `debug.hub=about|guide`. Checked on the emulator; installed on the phone.
- **`main` — a "personalize" tile for the system's quick settings panel (folded into 5.1.0).** User-requested ("add control in the quick panel"). `PersonalizeTileService` (`:app`, `BIND_QUICK_SETTINGS_TILE`, no new permission): in the panel's edit mode it appears as "personalize" under TileShell; tapping it closes the panel (unlocking first when locked) and opens TileShell's personalize sheet (`EXTRA_OPEN_HUB = "personalize"` through `MainActivity.handleOpenHubIntent`). A button, always off. Checked on the emulator (added to the panel, one tap opened personalize); installed on the phone, where the user adds it from the panel's edit mode.
- **`main` — the glance weather and calendar cards open their hubs; the weather hub links to the web (folded into 5.1.0).** User-requested. Tapping the glance page's weather card opens the weather hub (was a web search) and its agenda card the calendar hub (was the calendar app); `FeedPage` takes `onOpenWeatherHub` / `onOpenCalendarHub`. The weather hub's app bar gets an "on the web" button (opens google weather for the forecast's place in the browser; its "···" menu adds accuweather and timeanddate; `weatherWebUrl`, unit-tested). Checked on the emulator: the hub shows the button and it opens the browser; the glance taps are code-reviewed only. The glance now-playing card also opens the music hub for TileShell's own playback.
- **`main` — a notification with a photo fills the whole tile (folded into 5.1.0).** User-requested: when any app's notification carries a picture, the live notification face (mail, messages, any app, people page tiles) shows the photo across the tile with the sender and text over it on a dark gradient, like the news tile (`NotificationPhotoFace`, every size above 1x1; text is white and fits by size, one-row sizes show "sender: text" on one line). Without a photo the old layouts are unchanged. Build + tests green; installed on the phone; not seen with a real photo notification (the emulator can't post as another app).
- **`main` — shopping hub reads store chats and has a deals page (folded into 5.1.0).** User-reported: an Amazon order showed nothing. A look at the phone's notifications found it arrives as a WhatsApp message from "Amazon India", which the hub ignored; chat apps now count when the chat's own name is a known store. Also wider order-placed wording ("Ordered: …", "Arriving tomorrow", quick-commerce). New "deals" page (arriving, deals, past, apps): a store's promotions from its app (Amazon, Samsung Shop), SMS or business chat, kept 14 days (`dealOf`, `mergeDeal`, `shopping_deals.txt`). Unit-tested; installed on the phone (release build) but not seen with a new notification: the hub reads only what arrives after install. Privacy policy (md + hosted) and DECISIONS updated.
- **`main` — timer sets can be pinned to Start with start / pause / stop; chime and clock-hub fixes (folded into 5.1.0).** User-requested. "pin" beside a saved set on the clock hub's sets page adds a tile for that set (`timerset`, `TimerSetTile`, one per set). Medium and bigger tiles show the set name, the running step's countdown, a progress line and round start / pause and stop buttons (`TimerSetTileFace`); 1x1 is the start / pause button itself; the rest of the tile opens the clock hub. A set run from the hub or the tile is found by its session id (`set-<time>@<setId>`, `sessionForSet`). Same pass: "sound as well" now plays the chime itself on the alarm stream (`ClockChime`) instead of through a notification channel Android could silence; the alarms page puts a rule and a "NEXT ALARM" caption between the dial (the time now) and the alarm's time; world clock rows show a 24-hour day / night disc (`DayDisc`, noon at the top) instead of the strip. Unit-tested (`TimerSetTileTest`); checked on the emulator (pin, start, countdown ticking, pause, stop). Not heard: the chime on a device; not checked: the tile at other sizes, a deleted set's tile.
- **`main` — battery audit of 5.0.0 / 5.1.0 (folded into 5.1.0).** User-requested. Three read-only reviews (background work, on-screen polling, listeners and sensors) found and I fixed: the battery log's whole-file rewrites and 15-minute job, Bing re-downloading on every launch, the health sampler that never stopped, weather forcing a fetch on every composition, the notification listener recomputing for ongoing notifications, per-notification PackageManager and regex work, per-frame people-tile physics and edit-mode jiggle recomposition, uncached tile-back icons, the sports / markets / clock / panchang / music / news / keyboard items listed in DECISIONS. Build and unit tests green; checked on the emulator that Start and the clock, weather and news hubs load without a crash and the battery log still records. Not measured on a phone (no battery-stats run). The lower-value items left alone are listed in DECISIONS.
- **`main` — live tiles fill every size; tile gallery for checking (folded into 5.1.0).** User-requested audit of text fit on all sizes. Tiles whose shorter side is 3+ cells draw at a larger density (`liveFaceScale`), the calendar / productivity gain more info on big sizes, and overflow found in markets, clock, battery, music, moon phase, tasks, countdown, shopping and the panchang back was fixed. Debug-only `debug.gallery=<iconKey>[|activityName]` shows all 11 sizes, front and back. Checked on the emulator in the gallery; tiles that need real data (notifications, photos, stock selections, money, steps) were seen only in their empty states, and the hub screens were not part of this pass. See DECISIONS.
- **`main` — calendar systems back in "add live tiles", enriched; panchang month on the big tile (folded into 5.1.0).** User-reported: the generic
  calendar-systems tile (Islamic, Hebrew, Chinese, Buddhist, Persian, Coptic, Ethiopic) had been dropped as a panchang duplicate. Listed again beside "moon phase";
  "panchang hub" stays separate. Each system now shows a structured date (day, month, year + era, weekday, day x of y), month facts, the next observances with a
  countdown and a month grid on 3x3+; the panchang tile's 3x3+ back is a month calendar with a tithi under every date. Also: the edit bar's four buttons share the width
  (done was cut off). Unit-tested (`CalendarDetailsTest`, `PanchangMonthTest`); checked on the emulator (Islamic 3x3 front, panchang 3x3 back). Not checked: the other systems' faces, Hebrew leap months, the medium/wide sizes on a phone.
- **`main` — health hub (folded into 5.1.0, not uploaded).** User-requested after a design. Steps from the
  phone's step counter, kept as a daily history on the phone (`HealthStore`, sampled every 30 min by
  `HealthSampleWorker`, and whenever the tile, hub or steps widget reads): today (ring toward a goal,
  default 8,000; distance, calories, active minutes as estimates; streak), week (this / last), apps
  (health and fitness apps with on-tile marks; `HubKind.HEALTH`). Tile `healthhub` (ring front, app icons
  back) replaces the steps widget in "add live tiles"; old steps tiles and the steps widget open the hub.
  Unit-tested (`HealthLogicTest`); checked on the emulator (today, week, apps pages). Not checked: real
  steps over several days, the tile's back with apps (the emulator has no health apps), the sampler on a
  phone with the screen off. See DECISIONS.
- **`main` — shopping hub: arriving, past and apps (folded into 5.1.0, not uploaded).** User-requested, designed first
  (trips dropped by the user). Order updates are read from new notifications only (shopping / food / courier apps,
  and SMS / mail that name a known store; no SMS permission), parsed by pure `parseOrderMessage`, merged one card per
  order (`mergeOrder`, only forward), kept in `files/shopping_log.txt` (not in backups). Arriving: progress line,
  arrival time, delivery OTP behind the fingerprint / screen lock. Past: 90 days. Apps: shared `HubAppsPage` (add /
  move / take off). Tile `shophub`: front shows what is arriving, back shows ALL shopping apps as tappable icons
  (pages when many). Unit-tested (`ShoppingParserTest`); checked on the emulator with sent SMS. Privacy policy (md +
  hosted), About and DECISIONS updated. Not seen with real order notifications.
- **`main` — news hub: top stories, topics, saved and live tv by country (folded into 5.1.0, not uploaded).**
  User-requested, designed first. A panorama over the stored feed (`NewsHubScreen`, tile `newshub`): a
  lead story with its picture then headlines, topics (the feed's categories), saved stories (☆, kept on the
  phone, `NewsMarks`) and live tv. Opened stories turn grey. Live tv links out to YouTube
  (`youtube.com/@handle/live`, no player, no permission): the page lists the channels of the countries
  followed in news settings (`LIVE_CHANNELS`, probed 2026-10-07; a country without any starts empty), "+"
  picks channels or adds one by its YouTube name (`news_live_chosen` / `news_live_custom`, in backups),
  and the on-air flag and thumbnail are read from YouTube's page only when the page shows or on refresh.
  The hub reads the stored news and asks the feed worker to refresh on open and on the button; nothing
  polls. Follow-ups: the hub's "settings" button holds the glance feed's choices (countries, topics, feeds, add a
  feed); live channels play in place (YouTube embed in a WebView on the activity window over a reserved slot under the title — inside the layered hub the video stayed black; all 24 probed channels allow embedding; full screen and turning the phone work; the keyboard no longer comes up on Start after the hub); the tile rolls
  the eight newest stories with photos; keyboard no longer covers the add boxes. `rememberRemoteImage` moved to `:feature:livetiles`. Unit-tested (`NewsHubTest`); privacy policy
  (md + hosted), About and DECISIONS updated. Release build compiles; not yet seen on a device.
- **`main` — clock hub (folded into 5.1.0, not uploaded).** User-requested, designed twice. Alarms
  (a dial with the system's next alarm as an arc; the Clock app owns and rings alarms), world clocks with
  day/night strips, timers with a ring, a stopwatch, and timer sets (parts of steps, a "rest" step; a short
  buzz between steps). A running set keeps the screen on, nearly dark, so steps are exact with no
  foreground service; step alarms are exact only with "Alarms & reminders" access (Android 16 refuses even
  `setAlarmClock` without it), else inexact. Tile `clockhub`. Debug-only `debug.clock_steps=10,10,10`
  starts a test set. Unit-tested (`ClockLogicTest`, 39 cases); checked on the emulator (every page, set
  running, dim run screen, inexact alarm and the hub's own tick, ongoing notification). Not checked: the
  exact-alarm path (the emulator would not grant the access), the buzz felt on a phone, a set with the
  screen off on a real device. See DECISIONS.
- **`main` — markets and sports hubs (folded into 5.1.0, not uploaded).** User-requested after
  mockups for markets, sports, news and orders (the last two not built yet). Markets: watchlist
  (own symbols, search to add) -> indices (day line) -> movers (ranked among the sector baskets,
  not the whole market); refreshes while open at the stock rate, resting when markets are shut;
  each watchlist entry and index has an "on tile" mark, and stocks / commodities / currencies / crypto / markets (indices) tiles show just what is marked (`MarketsTile`, kind in `activityName`). Sports (reworked once on request): two pages, live (today's matches,
  with kick-off times) and results (last week / month), each for "my teams" or "my sports";
  the user marks several sports and teams (`SportsFavoritesStore`); tapping a match opens its
  status and scorecard (cricket crease and bowling figures, football events and stats, a box
  score for basketball and the rest) with an espn link; fully on demand, refresh button only
  (the tile refreshes itself). Cricket scorecards exist for few matches (2 of 12 probed). ESPN
  ignores date ranges, so results read a day at a time and cache finished days. Fixed on the way:
  Indian index tickers were judged by New York's hours. Unit-tested (`MarketsHubTest`,
  `SportsHubTest`, `MatchDetailTest` against real captured responses); checked on the emulator
  (live, results, basketball and cricket detail, picker) and the release build launches. Not
  checked: a live football match, a finished cricket scorecard, results month with several sports
  on a slow link. See DECISIONS.
- **`main` — "play X" voice requests reach TileShell (folded into 5.1.0).** User-reported in the car:
  Assistant asked for Spotify / YouTube Music. TileShell now declares the standard voice action
  (`PlayFromSearchActivity`, `android.media.action.MEDIA_PLAY_FROM_SEARCH`, no screen) so it
  counts as a music app the assistant can pick, and the car's `onPlayFromSearch` also uses the
  artist / album / song extras when the spoken query is empty (`MusicMediaSession.voiceQuery`).
  Checked on the emulator: the intent now offers TileShell in the chooser and "salt air" played
  that song. Not tried in a car; the user may still need to choose TileShell as the default music
  service in Google Assistant settings (or say "on TileShell").
- **`main` — opening an app clears its notification count, even from a small tile (folded into 5.1.0).**
  User-reported. A small tile / icon deliberately never opens a specific message, so it only
  launched the app and left the badge. `NotificationCenter.clearPackage` now cancels the app's
  dismissable notifications (no message opened) when a small tile, an icon, a folder child or an
  app-list row launches the app. Not seen on a real notification.
- **`main` — an app can be in several hub sections; sub-apps of one package no longer repeat notifications (folded into 5.1.0).**
  CRED can be both a payment and a card app (`HubAppChoice` added/removed per section; picker
  chips multi-select; ✕ per section; drag moves between sections). Amazon / Amazon Pay / Amazon
  Now (one package, three launcher entries) all showed the same badge and message: only the main
  launcher entry's tile (else the first) now shows them (`notificationMutedTileIds` in
  `NotificationOwnership.kt`, `LocalNotificationMuted` read by the notification faces). Unit-tested;
  not seen on a real Amazon notification. Still open: how money notifications should be grouped
  by transaction / bill due / paid (asked the user).
- **`main` — notification photos: more apps' pictures are found (folded into 5.1.0).** User-reported:
  Pinterest notifications showed no photo. The listener only read `EXTRA_PICTURE`. It now also reads
  `android.pictureIcon` (apps passing an Icon, Android 12+) and treats a photo-sized large icon
  (≥ 400px, `isPhotoSized`) as the picture, keeping small ones as avatars. Unit-tested; not seen
  with a real Pinterest notification (none was active when checked) — if it still shows nothing,
  that notification likely carries the image only in custom RemoteViews, which can't be read.
- **`main` — add / move / drop apps on the People, Money and Productivity apps pages (folded into 5.1.0).**
  User-requested after Pinterest and CRED were missing. An "edit apps" app-bar button on each
  hub's apps page: "+" per section (installed-app picker with search and section chips),
  hold-and-drag between sections (`HubAppsPage`, shared; 4-column grid kept), ✕ to drop,
  "show again" / "reset this page". Choices (`HubAppChoices`, `hub_apps_*` prefs, in backups) feed
  `peopleCategoryFor`, `moneyAppKind` and `productivityApps`, so added apps also count for
  what's new and money capture. Unit-tested (`HubAppChoicesTest`); checked on the emulator for
  People (add two apps, drag Chrome to chat, drop Drive, choices persisted) and Productivity (edit
  mode); Money uses the same page but wasn't opened. Not checked: the pinned apps tiles after a change.
- **`main` — People hub "what's new" lists a chat's messages one by one (folded into 5.1.0).** User-
  reported: a group chat's two messages showed as one consolidated row (one notification holds
  them). The listener now reads the messages inside a notification (`EXTRA_MESSAGES`, else inbox
  `EXTRA_TEXT_LINES`) into `NotificationItem.messages`; `recentActivity` → `rowsFor` splits two or
  more into one row each, newest first, up to 5, sender "person · group" for group chats
  (`messageSenderLabel`). Rows share the notification's key, so reply / mark read / open / swipe
  act on that notification (a swipe clears all its rows); expansion is per row (`ActivityEntry.rowId`).
  Start tiles, badges and counts still use one entry per notification. Unit-tested
  (`SplitMessagesTest`, `MessageSenderLabelTest`); not seen with a real chat notification (the
  emulator can't post as WhatsApp). Group summaries are still dropped — an app that posts only a
  summary shows nothing.
- **`main` — auto-export to a folder (folded into 5.1.0).** User-chosen, off by default: personalize →
  manage backups → "auto-export to a folder" (switch, folder picker, daily/weekly, export now,
  status line). `AutoExportWorker` writes a dated full backup (`BackupExporter`, same file as
  manual export) via the Storage Access Framework and keeps the newest 5 (`AutoExportNaming`,
  tested); settings in `AutoExportPrefs` (tileshell.prefs, not in backups). Sheet moved into
  `BackupSheetLayer` (register limit). Checked on the emulator: folder picked, file written,
  status shown, retention kept 5; release build/R8 launch checked separately.
- **`main` — manual backup now covers notes, tasks, music data and more (folded into 5.1.0).** A
  completeness audit found gaps. Export/restore (`StartViewModel.exportBackup`/`importBackup`,
  `BackupManager`; additive JSON keys, version still 1, older files restore as before) now also
  carry: glance widgets' half-width + stack (`BackupWidget`, lone stacks cleared on restore);
  notes, task lists, tasks with reminders (ids kept so sticky-note tiles and alarms line up;
  `UserContentBackup`, `null` = file predates it → left alone; reminders re-synced);
  `extras` (`BackupExtras`): podcast subscriptions, radio favourites, recents, music history and a
  whitelist of small prefs (Money, Panchang, productivity quick row; Money/Panchang caches
  reloaded). Not included by choice: wallpaper image files; automatic rolling snapshots stay
  layout + settings only. Tests: `BackupManagerTest`, `BackupExtrasTest`, `ClearLoneStacksTest`.
  Checked on the emulator: restored a crafted file (note, tasks, podcast, radio, prefs all in
  place) and exported again (all keys present).
- **`main` — People hub "what's new" shows the whole notification (folded into 5.1.0, versionCode 510).**
  User-reported: long messages were cut. The listener kept only `EXTRA_TEXT` (often a one-line
  preview); `fullNotificationText` (pure, `NotificationTextTest`) now also reads `EXTRA_MESSAGES`
  (chat, newest 5), `EXTRA_BIG_TEXT` and `EXTRA_TEXT_LINES`, capped at 1000 chars, into
  `NotificationItem.fullText` → `ConversationItem` → `ActivityEntry`. Collapsed rows show 2 lines
  (was 1); expanded rows show the full text (up to 20 lines). Live tile faces still use the short
  snippet. A notification's attached photo now shows whole (`ContentScale.Fit`, expanded up to 420dp
  tall, collapsed thumbnail letterboxed), not cropped. Other hubs don't list notifications. Build + tests green; 5.1.0 re-cut (same
  versionCode, never uploaded); not yet seen on a real notification.
- **`main` — Android Auto, sessions 3–5 of 5: v5.1.0 code-complete (versionCode 510, not built for
  release / not uploaded).** Podcasts and Radio tabs (Favorites + Recently played groups, show →
  episodes newest first, "Play latest", 20 per page), voice search (`AutoVoiceSearch`: favourite
  shows → stations → artists → albums → songs; empty query shuffles), heart button on now playing
  for shows/stations, art via `AutoArtProvider` (album + remote), `automotive_app_desc` + car
  meta-data behind `tileshell.androidAuto` (`app/src/androidAuto/`, verified in the merged
  manifest both ways), About + privacy policy (md + hosted `docs/index.html`, to publish) +
  `docs/PLAY_STORE.md` 5.1.0 notes/checklist + DECISIONS. All unit tests green. **Not checked in a
  car or the Desktop Head Unit** (not installed here) — do that before uploading; no queue list or
  episode progress in the car (see DECISIONS).
- **`main` — Android Auto, session 2 of 5.** Browse tree for Library and Playlists:
  `AutoMediaId` (tested id format), `AutoBrowseTree` (pure; four tabs, Artists/Albums/All songs,
  play all / shuffle, 200-row cap, one message row instead of an empty list), `LocalLibrarySource`,
  `AutoMediaItems`, `AutoArtProvider` (album art for the car; callers checked by
  `AutoCallerPolicy`). The session advertises play-from-media-id even when idle and
  `onPlayFromMediaId` queues the container. 22 Auto unit tests green. Podcasts / Radio tabs show
  a placeholder until session 3. Not yet seen in a car / DHU.
- **`main` — Android Auto, session 1 of 5 (5.1.0 work, `docs/ANDROID-AUTO-PLAN.md`).** The music
  hub now has one shared `MediaSessionCompat` (`MusicMediaSession`) that outlives playback, and
  `LocalMusicPlaybackService` uses it instead of creating its own (notification, lock screen and
  Bluetooth controls unchanged). New exported `AutoMediaBrowserService` (empty browse tree for now;
  only Android Auto, the assistant, the system and TileShell may connect — `AutoCallerPolicy`,
  `AutoCallerPolicyTest`). `androidx.media:media` added. Checked on the emulator: a track plays,
  session active/PLAYING with metadata, notification up, media-key stop removes the notification
  and service and deactivates the session. Not yet visible in the car (no browse tree, no
  `automotive_app_desc`) — sessions 2–5.
- **`main` — keyboard: English words in मराठी / हिन्दी spelling.** User-requested. Typing
  "energy" / "positive" / "negative" in transliteration offers एनर्जी / पॉजिटिव (Marathi:
  पॉझिटिव्ह first) / निगेटिव, from `mr_loan.txt` / `hi_loan.txt` built by
  `tools/keyboard/build_loanwords.py` (CMU Pronouncing Dictionary, checked against each
  language's word list; `LoanWords`). An English word with no such spelling stays in English
  letters. Unit-tested (`LoanWordsTest`); typed on the emulator.
- **`main` — sports: every match a team plays today, dated.** India's Asian Games final and
  the senior ODI share one ESPN id; the tile/widget showed only the live one. Now they take
  turns (`relevantMatches`, "1/2"), each labelled ("3rd ODI · West Indies tour of India") with
  its day first ("today · Live · …"); scores stack on narrow tiles. Checked on the emulator.
- **`main` — money cards: spends, bills due, payments.** A card bill payment (bank debit or
  "payment received towards your … card", which was misread as a spend) is never spending.
  A statement and its reminders are one bill (same card + due date, else amount), listed by due
  date (`dueDateOf`) with "in 3 days" / "overdue" / "paid"; the tile can show "bills due".
  `CardBillsTest`. Checked on the emulator with test SMS.
- **`main` — the wallpaper target chooser shows the new wallpaper behind it** (was Start's
  current one). Checked on the emulator.
- **`main` — "set up start with hubs" keeps the apps already pinned.** From the 5.0.0
  what's-new card, the setup adds the apps on Start after the default layout ("default") or
  lists them first and ticked ("custom"); button "set up start", not red "reset". "Reset start
  layout" still starts over. Checked on the emulator (card → setup → Start laid out).
- **`main` — keyboard: Marathi / Hindi spelling fixes and bigger word lists.** दुसऱ्याला
  (Tatoeba's joiner no longer splits ऱ्य words), "shetrafal" → क्षेत्रफळ, लिंगोबा (ं before a
  consonant), दिनचर्या (no junk compound splits). Word lists add Marathi / Hindi Wikipedia
  (CC BY-SA 4.0; 158k / 146k words; swipe uses freq ≥ 40 only). Punctuation goes onto the last
  word, taking out spaces in between. In मराठी / हिन्दी the &123 digits, the top row's corner
  digits and their long-press are ०–९ (number pads, passwords, email, web addresses keep 0–9).
  Checked on the emulator; installed on the phone.
- **`main` — keyboard: emoji in the suggestion strip.** "pizza" → 🍕, "lol" → 😂 in the
  strip's last place (`EmojiWords`, `emoji_words.txt` from Unicode CLDR by
  `tools/keyboard/build_emoji_words.py`); tapping it puts in "pizza 🍕". Emoji search's cursor
  stands before its placeholder. Checked on the emulator.
- **`main` — keyboard: next words from context.** Word pairs / triples from Tatoeba + Common
  Voice (`tools/keyboard/build_ngrams.py` → `en_next.txt`, `mr_next.txt`, `hi_next.txt`,
  `NextWords`), "good" / शुभ → the greeting for the time of day, and the user's own pairs
  (`LearnedPairs`, on the phone only, cleared with learned words). Fills the idle strip, lifts
  the likely word while typing and in transliteration. Space bar reads "abc-मराठी" / "abc-हिंदी".
  Privacy policy (md + hosted `docs/index.html`, still to publish) and About updated. Checked
  on the emulator; not yet on the phone.
- **`main` — wallpaper types keep their own choice.** User-reported: after "none" the photo
  wallpaper could be gone. A new photo pick no longer deletes the current one before the crop
  and "where to apply" steps (`MediaImport.pruneWallpapers` runs only once the new photo is in
  use). "Stock" brings back the last gradient (`lastStockWallpaperId`) instead of the first,
  and "bing" brings back a day picked under "select". Checked on the emulator (none ↔
  photo/stock); build + tests green; not yet on the phone.
- **v5.0.0 release-ready (2026-10-04, versionCode 500, not yet uploaded).** Re-cut with
  everything through the sports fix, keyboard left out. Rejection review: privacy policy (md +
  hosted, pushed) now lists every permission in the APK (music service, wallpaper, uninstall,
  network state, device admin added) and no longer claims SMS isn't accessed; the money row
  covers card bills. Data safety answers declare all on-device data consistently (financial
  info, messages, music, fitness added). Accessibility disclosure and service description
  match what the service does (Quick Panel lock tile). `docs/PLAY_STORE.md` has a Play Console
  checklist (re-record the accessibility video; new foreground-service `mediaPlayback`
  declaration; financial features; exact alarms), release blurb 497 chars, description 3074.
  Signed AAB/APK + debug APK in `release-out/tileshell-5.0.0-*`, key 1a904ad5….
- **v5.0.0 re-cut without the keyboard (2026-10-03, still versionCode 500, not yet
  uploaded).** User's call: the keyboard isn't ready. `tileshell.keyboard=false` — release
  builds leave it out (no IME service, VIBRATE, assets; About / personalize / what's-new
  mentions hidden); debug builds always include it for work on it (`-Ptileshell.keyboard=true`
  for a release-signed test build). Store listing, keywords, release blurb (475 chars), Data
  safety and privacy policy (md + hosted `docs/index.html`, still to publish) have no keyboard.
  Signed AAB/APK + debug APK re-cut in `release-out/tileshell-5.0.0-*`, same key (1a904ad5…);
  includes today's wallpaper, setup and chooser fixes. Not installed on the phone (it would
  remove the keyboard the phone is using).
- **v5.0.0 re-cut again (2026-10-02, still versionCode 500, not yet uploaded)** — now includes
  the TileShell keyboard, labelled **beta** (personalize › system row with a BETA tag; About
  "tileshell keyboard (beta)" group with word-list credits; a keyboard line on the what's-new
  card). Store listing (full description 3362 chars, keywords), release blurb (498 chars),
  Data safety note and privacy policy (md + hosted `docs/index.html`: `BIND_INPUT_METHOD` and
  `VIBRATE` rows, a keyboard section, keyboard storage; still to publish) updated. Signed
  AAB/APK + debug APK rebuilt in `release-out/tileshell-5.0.0-*`, same key (1a904ad5…), no
  RECORD_AUDIO; installed on the phone, no crash.
- **`main` — the Metro keyboard is merged** (all 21 `metro-keyboard` commits, fast-forward,
  2026-10-02; full build + 849 unit tests green on `main`). Release switches in
  `gradle.properties`: `tileshell.keyboard=true` (set false to ship without it),
  `tileshell.keyboardVoice=false` (no microphone). Still needed before shipping the
  keyboard: privacy policy / Data safety (typing on the phone, clipboard and learned
  words kept on the phone), word-list credits in About, a store-listing line. Plan and
  phases: `docs/KEYBOARD-PLAN.md`; decisions: `docs/DECISIONS.md` ("Keyboard …").
- **`main` (merged from `metro-keyboard`) — Devanagari keys and voice typing.** InScript Devanagari
  keyboard for मराठी/हिन्दी (settings switch + अ/abc in the tools row). Voice typing in
  the current language (en-IN/mr-IN/hi-IN) with the canvas's voice panel; RECORD_AUDIO
  asked by `VoicePermissionActivity`; offline first, online fallback. Names/compounds:
  Marathi also loads Hindi's words, a names list, compound fallback (`NamesTest`).
  Accuracy measured by `AccuracyEvalTest` (floors). Privacy policy needs a voice entry.
- **`main` (merged from `metro-keyboard`) — keyboard phase 5: panels.** Tools row (menu icon at the start
  of an idle strip): clipboard, one-handed, settings. Emoji panel with the canvas's tabs,
  recents and name search (Unicode emoji-test.txt). Clipboard: an hour unless pinned,
  sensitive copies skipped, fresh-copy paste chip. Number pad for number/phone/date
  fields. One-handed side panel. Checked on the emulator (tools, clip copy → chip →
  panel → paste, emoji tabs, "mang" → 🥭, one-handed); number pad not yet seen on
  screen. Installed on the phone; Start and the keyboard come up.
- **`main` (merged from `metro-keyboard`) — swipe fixes.** "congrats" (rare in the AOSP list) now
  swipes: no frequency cut-off, a chat-words list, learning from strip picks, scoring
  tuned on sloppy paths (ends, length). Swipe works in मराठी / हिन्दी via romanised word
  lists (`Romanizer`, `RomanizedLexicon`). Seen working on the phone (नमस्कार swiped).
- **`main` (merged from `metro-keyboard`) — on-phone fixes after phase 4.** Release build crashed at
  launch (R8 VerifyError in Start's layout lambda, tipped over by the keyboard module):
  PersonalizeSheet call moved to `PersonalizeSheetLayer`. Letters didn't type on the
  phone (stale key bounds): `KeyGeometry` computes them. Samsung's IME navigation bar
  covered the bottom row: padded by the measured `NavigationBarFrame`. All checked on
  the phone (Samsung SM-S938B).
- **`main` (merged from `metro-keyboard`) — keyboard phase 4: gestures.** One touch handler for the key
  area (`KeyArea`): long press opens the accent bar (top row: digit first, shown in the
  corner); dragging the space bar moves the cursor (labels blank, ‹ ›); swiping across
  letters types a word (accent trail; alternatives in the strip, tap to swap). Letters
  now type on lift. Haptic strength light/medium/strong (VIBRATE permission). Checked
  on the emulator: á from the bar, cursor drag, swiped "home" → swapped to "hone".
- **`main` (merged from `metro-keyboard`) — keyboard phase 3: Marathi and Hindi by transliteration.**
  Type in English letters (composing, underlined); the strip offers Devanagari spellings
  ranked by Tatoeba-derived word lists; space puts in the best; picks are remembered.
  A globe key after emoji switches language (only when more than one is on); settings switch Marathi/Hindi on. Devanagari
  key layout deferred (user's call). Checked on the emulator: namaskar, maza, switch
  back to English, backspace while composing, picking an alternative.
- **`main` (merged from `metro-keyboard`) — keyboard phase 2: suggestions and autocorrect.** Strip
  with the typed word, best guess underlined, completions; autocorrect on space or
  punctuation with backspace / tap-the-original undo; levels; i→I and usual capitals;
  on-device learned words; password fields show "incognito typing"; next words when
  nothing is typed. Bundled AOSP en_GB list (Apache 2.0) + our Indian English list.
  Keyboard settings page (Lumia; `LumiaSwitch` now in `:core:design`). Checked on the
  emulator: teh→the with “teh” undo, backspace undo, "i am at pune" → "I am at Pune",
  light theme, settings. Password field not yet seen on screen.
- **`main` (merged from `metro-keyboard`) — keyboard phase 1 of 7** (`docs/KEYBOARD-PLAN.md`).
  New `:feature:keyboard` input method, behind the `tileshell.keyboard` release switch
  (off = module not in the build). Letters / shift (once, caps lock) / auto-capital per
  field flags / &123 two symbol pages / backspace repeat / double-space period / enter
  follows the field's action / basic emoji grid; TileShell's accent and theme;
  personalize → system "tileshell keyboard" row (turn on → choose). Build + unit tests
  green. Checked on the emulator (release build) in Messages: auto-capital, "Hello. "
  from double space, caps lock, both symbol pages, emoji in / backspace / abcd. The
  emulator reports a hardware keyboard, so it needs `show_ime_with_hard_keyboard=1`
  to show any non-Gboard keyboard.
- **`main` — landscape room for hub lists.** User-requested. Music's podcasts and radio tabs
  fold the search box and category filter rows behind one "search or browse …" row
  (`SearchBrowseToggle`). Tap it to open them; "hide" folds them again but keeps the choice. Folded,
  the row shows the active search or filters with × to clear. In landscape, every hub's big title
  (and people's search under it) folds away while a list scrolls up and returns on a scroll down
  (`HubPanorama`, nested-scroll; portrait keeps the title). Checked on the emulator (release
  build); installed on the phone.
- **`main` — in landscape, hubs fill the whole screen.** User-requested: Start and glance stay
  half and half, but a hub (weather, music, people, calendar, productivity, battery, money,
  Panchang) now covers the full width instead of Start's half (`HubScreensLayer` passes
  `rightHalf = false`; the favourites quick sheet stays on the half). `HubPanorama` caps each
  section at 400dp (`PANORAMA_MAX_SECTION`), so a portrait phone is unchanged while landscape
  shows two sections plus the next one peeking in. Checked on the emulator (release build).
- **`main` — personalize switches look and drag like Windows Phone 8's.** `LumiaSwitch` (user-chosen
  design A): thin outlined track, inner bar filling with the accent when on, a tall thumb standing
  above and below the track. Drag the
  block thumb across (it follows the finger, the track lights up past the middle); released past
  the middle it switches, else it springs back; a tap still toggles, and the thumb slides either
  way. A drag on the switch doesn't move the panorama. Checked on the emulator (on and off by drag).
- **`main` — photo and slides no longer mix.** Turning slides on clears the photo/Bing image (the
  first slide, if any, shows; none = no picture). Removing slides shows the next one left, or no
  picture (`refreshWallpaperSlide`, `SettingsRepository.clearWallpaperSlide`). Personalize treats the
  wallpaper as "photo" only when it's an imported photo (`photoWallpaper` =
  `MediaImport.isImportedWallpaper`, which matches the `wallpaper/` folder exactly — a prefix check
  also matched `wallpaper_slideshow/`, so a slide replaced the remembered photo), never a slide or Bing image. Checked on the emulator.
- **`main` — choosing "photo" again brings back the last photo.** The last imported photo wallpaper
  and its framing are remembered (`tileshell.prefs` `last_photo_wallpaper*`, the file stays in
  `filesDir/wallpaper` until a new pick); "photo" restores it (`restoreLastPhotoWallpaper`), else
  opens the picker; "change" always picks. Start's layout lambda hit R8's VerifyError again — the
  new wallpaper callbacks moved out of it.
- **`main` — personalize: tiles before wallpaper; bing refresh, previews and reframe.** Section order
  colours → tiles → wallpaper → start → live → glance → system. Arrangement lives under tiles, after grid
  columns; lock layout is its own "layout" group at the bottom of start. Gradient fill now also shades
  transparent (glass) tiles (`tileGradientBrush` keeps the colour's alpha) and is hidden for behind
  tiles, where there is no tile colour. Photo and Bing show the wallpaper in
  use (`WallpaperPreview`, phone-shaped, framed as on Start, tap to reframe) with "adjust position";
  in Bing "select" it sits above the recent images. "refresh daily wallpaper" runs a forced fetch
  (`BingWallpaperWorker.refreshFromUser`, turns daily on, toasts new / already set / failed). Picking
  an earlier Bing day downloads it (`downloadBingPick` → `bing_pick_<time>.jpg`) and opens the
  reframe step before "where to apply". Fixed a real race: the daily job's 30s retry and a refresh
  wrote the same temp file at once (`bingDownload` now uses a unique temp name).
- **`main` — chosen photos are shown with add / remove.** User-requested. Slideshow photos and live
  photos in personalize → wallpaper show as 72dp square thumbnails (`PhotoGrid`), each with a × that
  removes that photo (store + its imported file, `MediaImport.deleteImported`, only inside filesDir),
  then a "+" square that picks more and adds them (imports no longer clear the folder; the stores
  append), and "n photos · remove all". The first slideshow photos still show at once. Checked on the
  emulator (add two, remove one).
- **`main` — personalize: glance section, live photos in live, bing daily / select.** Sections are
  now colours → wallpaper → tiles → start → live (now with live photos) → glance (feed & glance,
  news region) → system. Bing has "daily" (image of the day) and "select", which shows the recent
  Bing images inline (`BingImagesGrid`/`BingRecentImages`, shared with `BingHistorySheet`) to tap;
  a picked Bing image keeps "bing" selected (`bingPicked`: custom wallpaper is `bing_wallpaper.jpg`
  and daily is off). Slideshow interval is text choices too.
- **`main` — personalize is a panorama.** User-requested, designed first. Sections: colours
  (theme, accent, tile colour, typography) → wallpaper (wallpaper, live photos) → tiles (tile style,
  sliders, grid columns) → start (home style, arrangement, folders & categories, edge strip) →
  live (live tiles, refresh rates, feed & glance, news region) → system (permissions, hidden apps,
  status bar, android settings, backups, help, about). Every group's code moved over unchanged
  (`PERSONALIZE_SECTIONS`). Lumia controls: `SegCell`/theme choices/columns/typography are plain
  text choices (selected in accent, no bordered rows), `ToggleRow` is a square switch, your-name
  box is square. App bar: back, guide (new `help` glyph), android settings. `HubPanorama`,
  `HubAppBar`/`HubAppBarAction` and `HubFilter` moved from `:feature:livetiles` to `:core:design`
  (now public) so personalize can use them. Sub-screens (backup, permissions, folders, edge strip,
  refresh rates, guide, about) keep their old look. Returning from a sub-screen lands on the section it was opened
  from (`PersonalizeSectionMemory`, reset when personalize closes; `sessionOpen` = personalizeOpen). Checked on the emulator (release build).
- **`main` — hubs restyled flat, Lumia-style; Panchang is a panorama.** User-requested. Shared
  `HubFilter` (`HubText.kt`): plain light text, selected in accent, others grey — replaces every
  pill chip (people what's new/favourites, music radio/podcast categories and overlap, money
  accounts/cards and bank filters, panchang choices). Rounded grey cards became flat text:
  productivity's next meeting (accent bar on the left), latest note and task lists; money's
  totals (30sp extra-light figures). Square instead of rounded: action buttons, reply and search boxes, money's due/undo/details
  boxes and unlock button, productivity's note cards and quick buttons (accent squares), music's
  playlist dialogs, battery's bars. Profile photos, the people list's letters and the jump grid stay as before (user's
  choice). Favourites' "arrange the order ›" sits on its own line under the note (beside the filters
  it squeezed into a column on narrower phones). Panchang:
  "पंचांग" panorama (आज → हा महिना → हे वर्ष), "महत्त्वाचे दिवस" as its own page, and an app bar
  (it had none) with Marathi labels. `HubPanorama` uses the tight −3sp title spacing only for
  Latin titles — on Devanagari it cut the last letter off. Installed on the phone.
- **`main` — every hub is now a panorama.** Weather (today → daily → hourly, place as an accent
  capital caption on "today"), Calendar (this week → next → month, "OCTOBER 2026" caption on
  "month"), Productivity (today → notes → tasks → apps), Battery (today → week → apps → details)
  and Money (transactions → apps; its settings are now their own Lumia-style page: "MONEY"
  caption over a 56sp light "settings" title). All app bar buttons have short labels. Checked
  on the emulator (release build); installed on the phone.
- **`main` — People and Music hubs are Windows Phone panoramas; Music gets a full-screen now
  playing; new Lumia app bar on every hub.** User-requested (all hubs to follow, people and music
  first; designs shown and approved). Shared `HubPanorama` (`:feature:livetiles`): a ~96sp
  extra-light title in the theme foreground that runs off the edge and slides slower than the
  content (parallax), sections side by side 56dp narrower than the screen so the next header
  peeks in, 34sp light tappable headers. People: all → what's new → favourites → apps (search
  under the title). Music: play → library → podcasts → radio → apps → history; "play" is a cover
  card plus large light links, and `NowPlayingScreen` (full screen, "NOW PLAYING" caption, 86%
  cover, light 28sp title, centred controls) opens from the card and by itself when playback
  starts. `HubAppBar` is now a full-width strip with round icons and "···" that shows labels (new
  4-arg `HubAppBarAction(icon, description, label, onClick)`) and optional menu items — all seven
  hubs get it; the other five keep their old headers until converted. **R8 fix:** Start's main
  layout lambda had grown to 257 registers and R8 miscompiled it (VerifyError at launch, release
  only); the hub screens now live in `HubScreensLayer` (own composable). Verified on the
  emulator (release build): both panoramas, parallax, "···", track → full screen → card.
- **`main` — favourites: your own order, an "on tile" choice per person, and a tile with quick
  actions.** User-requested, designed first. The hub's favourites tab has a switch between
  "favourites" and "recently messaged". Favourites show in the user's order (`favouritesOrder`,
  lookup keys; newly starred people follow alphabetically) with an "on tile" / "add to tile" chip
  each (`favouritesOffTile`), explained by a note (a pin means "pin to Start"; a bare checkbox
  didn't say what it checked). "arrange" reorders everyone by drag (TalkBack move up/down) with
  a dashed line after the last on-tile person the pinned tile fits. Both lists live in settings
  (URL-encoded keys), so backups carry them. The tile holds a fixed count per height
  (`favouritesTileCapacity`: 1 row → 1, 2x2 → 4, +2 per extra row; user-chosen), rows share the
  height so names (~18sp on a 2x2) and photos grow with it, shows "+N more" ("+N" on 2 columns)
  in the title row, and tapping a person opens `FavouriteQuickSheet` (call → dialer, message,
  last-used chat app or WhatsApp chat, contact card; "open favourites"). Title/empty space open
  the hub (`claimTouches` stops the short rows' stretched touch area stealing those taps); a
  hold still enters edit. Pure logic in `FavouritesTile.kt` (`FavouritesTileTest`). Verified on
  the emulator end to end; the phone has the earlier version (adb dropped).
- **`main` — a reminder can be set while adding a task** (user-requested): a bell beside "add a
  task" opens the same "remind me" sheet; the pick shows under the field (with "remove") and is
  saved with the task (`TaskRepository.addTask(listId, text, remindAt, repeat)`). 5.0.0 AAB/APK
  rebuilt and installed on the phone. Also confirmed on-device: the Panchang tile's "missing"
  month and paksha were amber text on a yellow wallpaper, not a layout bug (user: fine as is).
- **`main` — People Hub "recent" replaced by "favourites".** User-reported that "recent" never
  filled: it read Android's `LAST_TIME_CONTACTED`, no longer kept up to date on most phones since
  Android 10, and the call log needs a Play-declared permission. "favourites" lists starred
  contacts (`queryFavouriteContacts`), then "recently messaged": TileShell's own log of chat/SMS
  notification senders (`MessagedLog`, `files/messaged_log.txt`, 30 days, 100 people, newest per
  person; mail/social excluded), matched to contacts by name, with "whatsapp · 3h ago". Messages
  only, and it fills from install onward. A pinned "recent" tile decodes as "favourites"
  (`PeopleHubTile.decode`) and shows starred people, else recently messaged, with a heart corner.
  Build + full unit tests green (`MessagedLogTest` new); installed on the phone, no crash; the
  page itself not yet seen on screen.
- **`main` — task reminders (schema v16), behind a one-line kill switch.** User-requested,
  designed first. Tapping the bell on a task in the task list sheet opens "remind me": date
  chips (today / tomorrow / next mon / pick), time chips (9 am / 1 pm / 6 pm / pick) and repeat
  (once, daily, weekly, monthly, yearly, every N days). Ticking a repeating task moves it to its
  next date and keeps it open, never copying it (`TaskRepository.setDone` → `nextReminderAt`).
  Alerts: Android heads-up (done / snooze 10 min / open, which opens the list) over other apps;
  a WP-style accent toast (`TaskReminderToast`) while TileShell is on screen, with the
  notification on a sound-only channel, no heads-up; both channels play TileShell's own chime
  (`res/raw/task_reminder.wav`, so a phone whose default sound is "none" still rings) and vibrate; the tasks tile lists due tasks first with a count badge, and the
  productivity tile says "n tasks due now". `core/data/reminders/`: pure `TaskRepeat.kt`
  (tested), `TaskReminders.sync` (one exact alarm per pending task, called after every task
  write, at boot and on app update), and the receivers. Exact timing uses user-granted
  SCHEDULE_EXACT_ALARM (no Play declaration); without it the task says "reminder off · needs
  alarms & reminders access". **Kill switch:** `tileshell.taskReminders=false` in
  `gradle.properties` hides the UI, schedules nothing, and drops the permission (it lives in
  `app/src/taskReminders/AndroidManifest.xml`, merged only while on; verified with aapt both
  ways). Build + full unit tests green; not yet run on a device.
- **`main` — clock/alarm tiles name the app that set the next alarm.** User-reported: people saw
  an "alarm / bedtime" time they never set, and it kept changing. The time is Android's single
  system-wide `getNextAlarmClock()`, which any app can fill via `setAlarmClock()` (reminder/task
  apps, sleep trackers, Digital Wellbeing); reminder apps re-register after each one fires, hence
  the moving time. `alarmSourceFor` reads the entry's `showIntent.creatorPackage` and
  `alarmCaption` (pure, tested in `AlarmTest`) labels it: calendar reminder title → "alarm" for
  a clock app (any `ACTION_SHOW_ALARMS` handler) → "set by <app>" → the old "alarm / bedtime"
  only when unknown. The alarm tile's back shows "set by <app>" too. Build + tests green; not
  seen on a device (the emulator has the release build, and a debug install would wipe it).
- **`main` — money hub (folded into v5.0.0, not yet uploaded).** User-requested, designed first.
  Transactions are parsed from new bank-SMS and payment-app notifications (`money/MoneyParser.kt`,
  pure + tested; `MoneyCapture` in the listener; SMS app and payment/bank apps only; OTP/due/offer
  rejected; 5-min duplicate window) into `files/money_log.txt` (`MoneyStore`, one year). Hub:
  transactions (monthly totals, account/UPI/card chips, day list, last balance; locked with
  `BiometricPrompt` / screen-lock confirmation, `USE_BIOMETRIC` added) and apps (payment & wallets,
  banking; `moneyAppKind`). Settings in the hub (`MoneyPrefs`): tile shows nothing (default) or last
  payment & receipt; lock; read bank messages; clear history. Tile back shows payment apps. Add from
  "add live tiles". Verified on the emulator end-to-end with real test SMS (debit, credit + balance,
  OTP ignored), the tile's details option, the PIN unlock, and a release-build launch. Privacy
  policy, page, disclosure, about/guide, release notes and what's-new updated.
- **v5.0.0 re-cut again (2026-10-01, still versionCode 500, not yet uploaded)** — adds the
  favourites order / "on tile" / quick-action tile, favourites vs recently messaged switch,
  reminders while adding a task, today's tasks with reminders, and music resuming on Bluetooth
  after a disconnect-pause. Release blurb 473 chars ("People: messages, mail, favourites tile";
  the two Bluetooth fixes merged into one line), full changelog, what's-new card, About and the
  privacy policy's contacts row (favourites order stored as contact identifiers in settings and
  exported backups; md + hosted `docs/index.html`, still to publish) updated. Signed AAB/APK +
  debug APK rebuilt in `release-out/tileshell-5.0.0-*`, same release key (cert SHA-256
  1a904ad5…), installed on the phone, no crash.
- **v5.0.0 re-cut (2026-09-30, still versionCode 500, not yet uploaded)** — now also folds in task
  reminders, the alarm-source label on clock/alarm tiles and People "favourites". Release notes
  (blurb 460 chars), About, what's-new card, privacy policy (md + hosted `docs/index.html`, which
  still has to be published) and the accessibility disclosure updated. Signed AAB/APK + debug APK
  rebuilt in `release-out/tileshell-5.0.0-*` with the same key; installed on the phone.
- **v5.0.0 (versionCode 500) — release cut: the hubs release.** Rolls up everything since
  v4.5.0 (weather, music, calendar, people, productivity and battery hubs; Panchang
  moonrise/moonset; the multicolour default layout and setup wizard; the full permissions sheet;
  refresh rates for weather/news/widgets; 5 columns by default). Privacy policy updated (usage
  access, music library, battery log, Yahoo Finance/ESPN/iTunes/Radio Browser/Bing), and the
  accessibility disclosure lists the same. "What's new" card updated (now scrollable). Signed
  release AAB + APK and a debug APK in `release-out/tileshell-5.0.0-*`, same release key as
  4.5.0; release notes in `docs/PLAY_STORE.md` (blurb 435 chars). The updated policy still has
  to be published to the hosted page before submitting.
- **`main` — permissions and live data refresh reworked; 5 grid columns by
  default.** User-requested, designed first. The permissions sheet is now full
  height with every permission: data (contacts, calendar, location, physical
  activity, music & audio, notifications) and special access (notification
  access, usage access, background battery, modify system settings,
  accessibility — the last via the Play-required disclosure, new StartScreen
  `onEnableAccessibility`). "live data refresh" gains weather and news rows
  and a 1h/3h choice. The duplicate "default" pill is gone: each row's
  default is its own interval ("1m" for markets, "90s" for sports, "30m" for
  weather/news). Background work follows the rates too: `RefreshRatePrefs`
  mirrors them synchronously, and `RefreshRateScheduler.sync` (collected in
  the VM) reschedules the weather/news fetches and placed widgets, floored at
  15 min for periodic work and at each widget's own chain delay while a
  market is open or a match is live. `LauncherSettings.DEFAULT_COLUMNS` is
  now 5, and finishing the setup wizard from reset sets it too. Build and
  full unit tests green; 5-column first run checked on the emulator;
  installed on the phone.
- **`main` — Start setup wizard on first run and on "reset start layout".**
  User-requested, designed first. Step 1 is the existing tiles/icons choice.
  Step 2 picks the tile colour (single colour, which uses the accent, or
  multicolour) and "default" or "custom" apps. Custom opens step 3: a
  searchable checklist with the default layout's ordinary apps pre-ticked
  (`defaultAppChoices`), then every other app alphabetically
  (`setupAppRows`). Hubs and live tiles are always kept. Unticked defaults
  are dropped and extra apps are appended as small real-icon tiles
  (`customizeSeed`; a hub resolving to an app's package, e.g. people →
  contacts, doesn't block adding that app). Reset now runs the same wizard
  (`openResetSetup`), with a cancel option and a red "reset" button, and
  replaces the old confirm dialog. Finishing marks "what's new" seen, so a
  new install doesn't get that card on its second launch. The wizard now
  opens before the default list loads, so the first-run hint no longer
  flashes. Step 2 also picks the theme (dark / light / auto). Follow-ups:
  backups' "reset start layout" sits in its own "reset" section, the
  personalize group is renamed "backup, restore & reset", and "live data
  refresh" is now a row opening its own screen. Verified on the emulator: a first-run custom pass (single
  colour, youtube unticked, contacts added) and a reset pass (multicolour,
  contacts added). Build and full unit tests green.
- **`main` — new first-install default layout, in multicolour.** User-approved
  design. `DefaultLayout.DEFAULT_TILES` rebuilt around the hubs, with colours
  grouped by purpose: clock/weather/calendar/people at the top; phone, messages,
  mail and camera as smalls; then productivity (wide), music, photos, battery and
  the people hub's "what's new" page tile. An "essentials" folder holds
  youtube, google, chrome, calculator and files (only the ones installed; the
  folder is dropped if none are). Settings, store, maps and personalize finish
  it. `RoleQuery.Package` seeds a tile by exact package. A new
  `TileColorSource.MULTICOLOR` paints each tile's own seeded `colorId`, and is
  set on a fresh install and by "reset start layout". That reset row is back,
  in personalize → backup & restore, with a confirm dialog, and it re-anchors
  sticky slots. Personalize's tile-colour row is now 2x2. Icons mode keeps
  every hub live (they're blank-package live tiles, which
  `shrinkDefaultAppsToIcons` skips); only real app tiles become icons. On one
  emulator fresh run the Start screen stayed on the old accent even though the
  stored setting was multicolour; this didn't reproduce and wasn't found. Build
  and tests are green, and it's installed on the physical device.
- **`main` — battery tile, battery hub and widget from TileShell's own battery log.**
  User-requested, designed first. `BatteryLog` records the level, screen state and current
  on each 1% change, screen on/off and plug/unplug, plus every 15 minutes (off the main
  thread, `files/battery_log.txt`, 8 days). The tile shows drain rate, time left and today's
  curve, with the screen split on the back; tapping opens the new battery hub (today / week /
  apps (screen time) / details). The home-screen widget gains the curve and opens the hub.
  Also: cached notification image decoding and an hourly usage recount, from the battery
  diagnosis. Build + full unit tests green; verified on the emulator; installed on the
  phone and recording.
- **`main` — battery audit of the hubs: fixed the productivity tile's calendar
  poll ignoring the live-tile gate.** User-requested. Read every hub-related
  file in `:feature:livetiles` for a loop that doesn't pause under the shared
  `active` gate (edit mode / off-screen / screen off / battery saver); found
  one real gap — `rememberUpcomingMeetings`'s 5-minute calendar re-query never
  took `active`, so the Start-pinned productivity tile polled the calendar
  provider forever regardless of the gate. Added an `active` param (default
  `true`, unchanged for the hub screen's own call) and threaded the tile's
  real `active` through. Everything else already gated correctly (People Hub
  page tiles, the music tile's poll, every one-shot installed-apps/track/
  album load). Not build-verified this session — the sandbox's `dl.google.com`
  block prevents resolving the Android Gradle plugin here; needs a real
  `./gradlew` run + on-device check next session. See DECISIONS.md.
- **`main` — productivity hub follow-ups (schema v15).** Calculator now opens on
  OEMs without the calculator role. The quick row is customisable (long-press a
  note, list or app → "add to quick"; long-press a shortcut to remove; "+"
  restores built-ins). Quick "task" asks which list when there are several.
  Notes have an optional title (`notes.title`, v15). `adjustResize` stops the
  keyboard pushing editors off-screen. Hub/contact pins land on the last open
  Start page. Build + full unit tests green; installed on the phone (DB v15, no
  crash). Titles, quick row and keyboard fix checked on the emulator. Calculator
  on the phone and the list picker weren't seen on screen.
- **`main` — productivity hub (today / notes / tasks / apps) and its Start
  tile, plus schema v14.** User-requested, designed first. Task lists get names
  (`task_lists`). Sticky notes become notes pinned to Start (the migration moved
  their text into `notes` and linked the tiles). Today shows the next meeting
  with a join button when the event has a Meet/Zoom/Teams/Webex link, open
  tasks, the latest note and quick actions. Notes and tasks can be pinned from
  the hub. The apps page lists office/notes/meetings/tools apps, most used first.
  Add it from "add live tiles" → productivity. The notes/tasks tiles still open
  their own sheets. Build + full unit tests green. The migration was verified on
  an emulator copy of the phone's DB, and the phone itself migrated cleanly
  (52 tiles kept). The hub was checked on the emulator; the join button wasn't
  exercised with a real event.
- **`main` — People Hub follow-ups: app-wise filter chips, compact apps grid,
  dismiss, attached photos, and most-used ordering via usage access.**
  User-requested. What's new chips are "all" plus one per app with pending
  notifications (`whatsNewApps`). Expanded rows gain "dismiss" and show the
  notification's attached photo. The apps page is a 4-column grid. The apps
  page and apps tile sort by 30-day open count (`AppOpenCounts`, new
  `PACKAGE_USAGE_STATS` special access, prompted on the apps page; not a Play
  restricted permission). Build + full unit test suite green; installed on the
  physical device. Usage access isn't granted there yet.
- **`main` — People Hub gains mail, filters, inline reply, an apps page and a
  pinnable apps tile (instead of separate mail/messaging hubs).** User-requested,
  designed first with mockups. (1) "what's new" now includes mail apps and has
  all/chat/messages/mail/social chips with counts (`PeopleCategory`,
  `PEOPLE_APP_CATEGORIES`). Tapping a row expands it to reply inline, mark read
  or archive, using the posting app's own notification buttons
  (`classifyQuickActions`, `NotificationCenter.performQuickAction`), or to open
  the app. (2) New "apps" pivot groups installed chat/messages/mail/social apps
  with unread counts. (3) Pinning it gives a tile with inbox apps on the front
  and social apps on the back, sorted by badges; tapping an icon opens the app's
  home screen. Build + full unit test suite green; installed on the physical
  device, but the phone was locked, so none of it has been seen on screen yet.
  Inline reply/mark read haven't been exercised on a real notification.
- **`main` — "add live tiles" restores the built-in people, photos, mail and
  messages tiles after unpinning.** User-requested. They're new `WidgetListSheet`
  rows through the existing `addDefaultTile`. `t-people` is now `liveOnly` (the
  hub needs no contacts app). `addLiveTile` shows a "no <x> app found" message
  when a role doesn't resolve. Build + full unit test suite green; installed on
  the physical device, no crash.
- **`main` — default-role apps (calendar, contacts, music, phone, mail…) can be
  pinned from the app list with their real icon, beside the built-in tile.**
  User-requested. `pinApp` always uses `iconKey = null` (real icon, launches the
  app itself, never the hub), and de-dupes only against other real-icon tiles
  (`LayoutDao.realIconAppTileCount`), so the built-in hub/role tile no longer
  blocks it. `TileMerge.mergeKey` includes `iconKey` so merging the two keeps
  both (`TileMergeTest`). Older hand-pinned role tiles are unchanged. Build + full
  unit test suite green; installed on the physical device, no crash. The pin
  gesture itself still needs a hands-on check.
- **`main` — music hub pauses when Bluetooth/headphones disconnect.**
  User-requested. `LocalMusicPlaybackService` registers for
  `AudioManager.ACTION_AUDIO_BECOMING_NOISY` for its whole lifetime (i.e.
  while anything is loaded; this broadcast can't be declared in the
  manifest) and calls a new `LocalMusicPlayer.pause()`. That only pauses, never
  toggles, so an already-paused player can't be started by it, and it clears
  `resumeOnFocusGain` so a later focus regain doesn't restart through the
  speaker. Paused, not released: the notification stays for a one-tap resume.
  Build + tests green; not yet installed (the wireless adb connection dropped).
- **`main` — Panchang (calendar system) tile + widget: moonrise/moonset and a
  big tithi number.** User-requested. New `core/data/MoonTimes.kt`:
  `nextMoonriseMoonset(now, lat, lon)` samples the Moon's altitude every 10 min
  over 48 h and bisects each crossing of the standard moonrise altitude
  (0.125°, Meeus ch. 15). It uses the existing Meeus longitude series plus a
  new 10-term `HinduPanchang.moonLatitude`, converted to RA/Dec and local
  sidereal time. Unit-tested against the US Naval Observatory's rise/set
  times for Pune on 24/25 Sep and 3 Oct 2026, all within 4 min
  (`MoonTimesTest`). The tile's back face and the widget's back face add
  moonrise/moonset lines under sunrise/sunset, in the same "short weekday +
  Devanagari time" form, with new `moonrise`/`moonset` monoline glyphs on the
  tile and "🌙↑"/"🌙↓" on the widget. The front faces show the tithi as a big
  Devanagari number between vara and the paksha line, like the calendar
  tile's day of month (40sp medium / 56sp large / 30sp narrow; inline in the
  tithi line on the 1-row size). `TithiInfo.displayNumber`: 1-14, 15 for
  purnima, **30 for amavasya**, the usual Marathi panchang numbering;
  `PanchangDevanagari.tithiNumber`/`digits`. Build + full unit test suite
  green; installed on the physical device, no crash. **Follow-up,
  user-requested:** the paksha now sits beside the big number, stacked one
  word per line ("शुक्ल" over "पक्ष"; one line squeezed to nothing on a medium
  tile, seen on-device), so the line below is just "त्रयोदशी · भाद्रपद" and
  fits on one line. Screenshot-verified on the phone. A trial that also shrank
  the number to 36sp and dropped the front's Roman date line was reverted at
  the user's request ("first one was correct").
- **`main` — weather shows a moon at night; the weather hub's "today" tab shows
  max/min.** User-requested. Open-Meteo now also returns `current.is_day`,
  `hourly.is_day` and `daily.sunrise/sunset` (converted to epoch millis using
  the response's own `utc_offset_seconds`, so a fixed city in another zone is
  right). Pure `WeatherSnapshot.isNightAt(now)` prefers the stored
  sunrise/sunset and only falls back to the fetch-time `isDay` flag when those
  don't cover `now`. `rememberWeatherNight` re-checks once a minute, so the
  tile, feed card and hub flip at sunset without waiting for a refetch; the
  home-screen widget picks it up on its next 30-min repaint. `WeatherConditionVisual`/
  `weatherConditionBitmap` gained `night`: in "clear"/"mostly clear" the sun becomes
  a pale-cream crescent with two stars, and in "partly cloudy" a crescent behind
  the cloud. The hub's hourly rows use each hour's own `is_day`, and the daily
  rows always use the daytime icon. The cache codec adds the new fields at the
  end, so older cache files still decode. The today tab gains a "max 31° · min
  22°" line under the condition. **Follow-up, user-requested:** the today
  tab's single "feels like · wind · humidity" line is now a labelled
  two-column grid: feels like, wind speed, humidity, uv index (today's
  `uv_index_max` plus its WHO band, e.g. "7 · high"), sunrise and sunset.
  Sunrise/sunset are shown in the forecast place's own local time, using the
  newly stored `utcOffsetSeconds`, and in the device's zone for an older cache
  file. Pure `weatherHubStats`/`uvIndexCategory`/`sunTimeLabel`. Build + full
  unit test suite green (`WeatherNightTest`, 15 cases). **Second follow-up,
  user-requested ("show moon on the start screen tile too"):** the tile
  already followed day/night, but tonight's drizzle and overcast icons have no
  sun, so nothing changed at night. At night, every sunless condition
  (overcast/rain/drizzle/snow/storm/fog, pure `isCloudCondition`) now gets a
  small crescent peeking out behind the cloud or above the fog, lit edge
  facing up-right. The first try faced down-left, into the cloud, and only its
  tips showed. Shared visual, so the hub, feed card and widget match. Checked
  on the physical device with a temporary always-night build, which was then
  reverted; the real build is now installed with no crash. **Third follow-up,
  user-requested:** (a) the home-screen weather widget now repaints at each
  sunrise/sunset (`WeatherSunAlarm`, `widget/WeatherSunAlarm.kt`): a
  **non-wakeup** `AlarmManager.RTC` `setWindow` alarm (10-min window, no
  exact-alarm permission) for the next transition across every placed widget's
  snapshot (pure, unit-tested `nextSunTransition`). It is re-armed at the end
  of every `pushAll` and cancelled in `onDisabled` or when no widget is placed.
  The `exported="false"` `WeatherSunAlarmReceiver` repaints inside the
  broadcast via `pushDateRollover`. Non-wakeup is deliberate: it never wakes
  the device for an unseen widget, and a transition missed while asleep is
  delivered on the next wake, which is when the widget becomes visible. This
  closes the gap where the 30-min periodic push (also skipped while the
  screen is off) left the sun showing after dark. Not seen on-device: no
  weather widget was placed. (b) Sunrise/sunset on the Start tile's back face,
  as its bottom line, and on the glance weather card, via a shared
  `SunTimesRow` (`SunTimes.kt`): an amber half-sun on a horizon line with an
  up/down arrow, then the time, in the place's own local time
  (`todaySunTimes`). Skipped on the 1-column/1-row tile sizes. (c) The glance
  weather card dropped its 7-day row; the rest is scaled up (temp 34→40sp,
  icon 28→34dp, condition 12→14sp, high/low 11→13sp, sun row 11→12sp — the
  most a half-width card fits on one line) and split into top/bottom blocks
  that spread over the card's height. Then, per a follow-up, the high/low line
  moved up directly under the current temperature, with only the sun times left
  at the bottom; likewise the Start tile's "chance of rain" line moved up
  under its high/low, leaving only the sun times on the bottom line. Glance card
  screenshot-verified on the
  physical device; build + full unit test suite green (`WeatherSunAlarmTest`
  new). Not yet checked on a device, since none was
  connected over adb.
- **`main` — music hub no longer keeps the display on while playing.**
  User-requested: now that all playback runs in `LocalMusicPlaybackService`
  in the background, the hub's `FLAG_KEEP_SCREEN_ON` (added before that, so
  the screen timing out didn't feel like it stopped playback) is no longer
  needed — removed along with its now-unused `anyPlaying`. Screen times out
  normally; audio keeps playing. Build + tests green; installed on the
  physical device, no crash.
- **`main` — playlist "remove track" fixed by rebuilding the playlist.** On
  Android 16 a normal app's delete against `MediaStore.Audio.Playlists.Members`
  (bulk `audio_id = ?` *and* per-row item URI) silently returns 0 even on an
  app-owned playlist — only privileged `adb shell` can do it. `LocalMusicLibrary
  .rebuildPlaylistWithout` deletes + recreates the playlist (same name) and
  re-inserts the remaining tracks; the playlist gets a new id each time, and
  `LibraryPage` re-points its selection at it. Also fixed `addTrackToPlaylist`'s
  off-by-one (`PLAY_ORDER` is 1-based; new tracks landed second-to-last).
  Verified on the physical device (removal + order in MediaStore and the
  `.m3u`); build + tests green. See DECISIONS.
- **`main` — music hub: podcasts/radio tabs show favorites + 10 recents, and
  now playing can favorite the show/station.** User-requested. New
  `MusicRecents.kt` (`:feature:livetiles`): two DataStores
  (`podcast_recents.pb` — episodes, with the show's identity embedded so a
  recent entry replays without re-fetching the feed; `radio_recents.pb` —
  stations, reusing `FavoriteStation`/`FavoriteStationCodec` as-is), capped at
  `MusicRecents.MAX` = 10, one entry per episode guid / station id,
  most-recent first (pure, unit-tested `pushRecent` + `RecentEpisodeCodec`,
  `MusicRecentsTest.kt`). Recorded from `LocalMusicPlayer`'s `onPrepared`, not
  a UI effect, so a podcast episode auto-advanced to in the background still
  lands there and a stream that fails to load never does. Kept separate from
  `MusicHistory` on purpose (that one is "one row per source app," no
  identity for an episode/station). The two tabs' home state (no query, no
  category chip) is now a "favorites" section (subscribed shows / favorited
  stations — unchanged hearts) above a "recent" section; tapping a recent
  episode replays just that episode, a recent station plays with the same
  heart as everywhere else. The empty-state hint only shows when both are
  empty. Now playing gains `NowPlayingFavoriteToggle` in the same spot "add
  to playlist" occupies for a local track: "add show to favorites" (podcast —
  a podcast's favorite is its show, matching the tab) / "add station to
  favorites" (radio), heart accent-filled once favorited; it writes the same
  `PodcastStore`/`RadioFavoritesStore` the tabs' own hearts do, so the two
  always agree. **Follow-ups (user-reported on-device)**: podcast recent rows
  now carry the same heart (favorites the episode's show) — only radio's had
  one; and the "heart" glyph (`TileIcons`) is now solid-filled instead of
  outlined everywhere, favorited vs. not shown by tint alone (accent vs.
  dim). Build + full unit test suite green; installed on the physical device
  (wireless adb), no crash, radio tab screenshot-verified showing favorites
  + recent with solid hearts.
- **`main` — the date-rollover widget fix from the day before didn't work; both
  layers of its design had failed independently.** User-reported the next
  morning ("today also it is showing Shanivar at 5.30 today"), with the key
  narrowing detail that the in-app live tile *was* correct — so, the
  home-screen widget only, again. Diagnosed on the physical device rather than
  from code, by pulling TileShell's own WorkManager DB (`adb shell run-as
  com.tileshell cat .../no_backup/androidx.work.workdb`, `sqlite3` locally —
  there's no `sqlite3` on the device): the last successful
  `CalendarSystemWidgetRefreshWorker` run was 20:51 the *previous evening*, and
  the periodic backstop wasn't due until ~19:26 that night. Two separate bugs,
  which is why fixing one changed nothing. (1) **The push path never did the
  work**: `onReceive` did get the protected `DATE_CHANGED` broadcast, but spent
  that guaranteed wake-up calling `refreshNow` — enqueuing a
  `OneTimeWorkRequest`, handing the repaint straight back to JobScheduler for
  Doze to defer for hours (being on the device-idle whitelist, confirmed via
  `dumpsys deviceidle whitelist`, doesn't change that; the jobs sat `Ready:
  false` on `TIMING_DELAY`). Now repaints directly inside the broadcast window
  via a new shared `pushDateRollover` (`WidgetWork.kt`): `goAsync()` + a
  coroutine calling the worker's own `pushAll`. These three widgets are pure
  local date math with no network, so they finish well inside the ~10s the
  platform allows. (2) **`ExistingPeriodicWorkPolicy.UPDATE` silently discarded
  the midnight alignment**: applied to periodic work that already started its
  cadence (`period_count` was 7), UPDATE keeps the existing cadence and ignores
  the newly computed initial delay — so the daily run had drifted to 19:26,
  ~19h from the midnight it was supposed to track. Changed to
  `CANCEL_AND_REENQUEUE`, which still satisfies why `KEEP` was rejected
  originally *and* actually re-anchors; safe on every `onUpdate` since
  `updatePeriodMillis` is 0 for these three (so it fires only on placement,
  reboot and app update) and each re-enqueue targets the next midnight anyway.
  Applied to all three widgets sharing this design (calendar system, moon
  phase, countdown), same as the previous round. **Everything is device-local
  time** (verified after a follow-up question): `millisUntilNextMidnight` uses
  `ZoneId.systemDefault()`, `HinduPanchang.panchangFor`/`varaFor` default to
  `TimeZone.getDefault()`, no `ZoneOffset.UTC`/fixed zone anywhere in that
  path, and `TIMEZONE_CHANGED` is already one of the handled actions so the
  widget repaints on travel. Build + full unit test suite green; installed on
  the physical device, no crash in `adb logcat`; re-reading the WorkManager DB
  after install confirmed the periodic job came back with `period_count=0` and
  a next run of `2026-09-21 00:01:00` **IST** (one minute past device-local
  midnight, as always intended — versus 19:26 before), and the `onUpdate`
  repaint ran and succeeded. As with the previous round, the real end-to-end
  midnight repaint can't be forced from here: the broadcast is protected (even
  `adb shell`, uid 2000, is refused when sending it) and faking tomorrow's date
  means changing a system setting on the user's own phone. The difference is
  the repaint no longer depends on a second, deferrable scheduling hop. See
  DECISIONS.md.
- **`main` — monochrome icons (Nothing-OS-style unified icon theme), revisiting the parked
  `themedIcons` feature, plus two rounds of real on-device bug fixes.** User asked directly for
  "monolithic icons for all available apps... like nothing phone does"; scoped via `AskUserQuestion` to
  accent-tinted silhouettes. This is exactly the synthesized-fallback path floated but never built when
  `themedIcons` was parked (see DECISIONS.md "Themed icons: parked") — that version only themed the
  minority of apps with a real Android 13+ monochrome adaptive-icon layer and was turned off for the
  resulting uneven mix. New `core/design/Monochrome.kt#synthesizeMonochromeMask` (pure, unit-tested,
  no `android.graphics`/Compose imports so it's plain-JVM-testable) derives an equivalent silhouette
  from any icon's own pixels when no native layer exists, via `otsuThreshold` + minority-luminance-
  cluster selection (whichever of two Otsu-split clusters is smaller by pixel count is "ink" — a logo/
  wordmark is nearly always minority-area content on a majority-area fill, regardless of which side is
  lighter) with contrast stretched within that cluster. `monochromeIconBitmap()` in all three existing
  duplicate-masking files (`IconCellView.kt`, `AppListIcon.kt`, `feature/livetiles/AppIcon.kt`) now
  always returns a non-null mask; re-wired the two `themedIcons`-parked call sites (`StartScreen.kt`'s
  `StartPage(...)`, `AppListScreen.kt`'s two `AppRow(...)`) plus newly threaded it into folder mini-grids
  (`IconFolderCell`/`IconFolderChildGlyph`, `FolderChildIcon`) which never had it before; new "monochrome
  icons" Personalize toggle in the "home style" group, in the old row's spot. **Two real bugs found via
  on-device testing** (user flagged specific apps by name both times): round 1 fixed synthesizing from
  an isolated foreground layer (lost content on icons like HP/Sadhguru that bake their whole design into
  one layer) and a whole-image-average polarity rule (inverted on a moderately-bright coloured fill with
  a white wordmark, e.g. "HP"/"Kissan Connect" — the fill's brightness pulled the average toward "light,"
  wrongly picking the fill as ink) — switched to the full composited icon + Otsu minority-cluster
  selection. Round 2, found via temporary `adb logcat` instrumentation after Sadhguru/Kissan Connect
  still rendered blank: both are plain rounded *legacy* icons, ~80-95% opaque with transparent corner
  rounding only — `hasMeaningfulTransparency` wrongly treated that as "use raw alpha as the final
  silhouette," discarding all internal colour detail for a flat blob. Fixed by requiring transparent
  pixels to be the strict majority, not merely present. Every one of HP/HP Pay/Sadhguru/Kissan Connect/
  the Amazon family confirmed showing a legible glyph post-fix, screenshotted on the physical device
  before/after each round. **Round 3**, after "bob card, drive, whiteboard" reported still broken:
  Google Drive uses its own declared native monochrome layer, which itself renders as a uniformly
  opaque solid plate with zero shape variation (a bug in that specific Drawable, confirmed via the same
  logging technique) — added `isUniformAlpha()` to sanity-check a native layer before trusting it,
  falling back to synthesis when it's degenerate. BOBCARD (wrongly assumed in round 2 to be a genuine
  "no detail to extract" case) turned out close to a 50/50 transparent/opaque split — folding the
  transparent pixels' meaningless (black) RGB into the same Otsu histogram as the real opaque content
  let the padding win minority-cluster selection, zeroing out the real content too. Fixed by restricting
  the luminance split to only substantially-opaque pixels. All three (BOBCARD/Drive/Whiteboard)
  confirmed fixed. **Round 4**, after "dji memo, flow launcher, microsoft 365 admin, subway surf, tata
  cliq fashion, tata play" reported still not rendering well (Flow Launcher turned out fine — a
  genuinely minimal logo, not a bug): zoomed into the actual rendered pixels and found each of the other
  five showed a real accent plate with a solid-white square inset — a small legacy icon correctly
  detected as inset on a transparent-majority canvas, but whose opaque content is itself a coloured logo
  on a differently-coloured fill, which the "transparent-majority → trust raw alpha" shortcut was
  solid-filling instead of colour-splitting. Fixed by gating that shortcut on the opaque region also
  having no real internal luminance contrast — only a genuinely single-colour glyph still uses raw
  alpha; anything with real contrast now runs the same opaque-subset Otsu split as the fully-opaque
  case. All five confirmed showing their real logo post-fix. Build + full unit test suite green
  throughout (`MonochromeTest.kt` new); installed and verified on the physical device with no crash
  after every round. **Follow-up, user-requested**: "keep option for monochrome icons instead of
  accent based icons" — new `LauncherSettings.monochromeIconTint {ACCENT, NEUTRAL}`, a second
  segmented row in Personalize below the toggle. `NEUTRAL` tints to `colorTokens(darkTheme).fg` (the
  same dark/light-adaptive neutral already used elsewhere, not a new hardcoded colour) instead of the
  current accent — a true black/white glyph look. Scoped to just the two render sites that draw a
  separate accent-filled plate (`IconCellView.kt#maskedOrGlyphIcon`, `AppListIcon.kt#MaskedAppIcon`);
  the other three `themedIcons` sites tint straight to `LocalTileFaceColor` with no plate, so were
  confirmed unaffected. Verified on-device (a white-plate/black-glyph app list rendered correctly).
  Also fixed the "Build APK" GitHub Actions workflow, which had been failing on every push for
  several days (unrelated to any app change — `android-actions/setup-android@v3` unconditionally ran
  `sdkmanager tools`, a package Google removed from the SDK repo years ago); two attempts (deleting
  the step outright first broke the *next* step, since that action was also this workflow's only
  PATH-export source) before landing on exporting the preinstalled SDK's cmdline-tools bin/ directly.
- **`start-sections` branch (not merged) — six on-device-reported bug fixes
  after the sessions 2-5 combined pass below, the most important being the
  real root cause of a recurring "big empty gap under a section" report.**
  In order: (1) creating a section created two with the same name —
  `SectionNameEditor` committed from three independent triggers (IME Done,
  focus-loss, the new checkmark) with no guard against firing twice for one
  tap; added a single-fire guard and dropped the focus-loss auto-commit
  entirely. (2)/(3)/(6) three rounds chasing the same symptom
  ("adjusting a tile inside a section creates a gap that survives collapsing
  the section") before finding the real cause: sticky-mode's placement
  engine (`StartViewModel.stickySlotsForPlacement`/
  `collapseEmptyRowsAfterRemoval`, shared by resize/drag-drop/unpin) computed
  collisions against the *entire* flat tile list, so moving or resizing one
  tile inside a small section could anchor it (or a neighbor) at a row
  number that only made sense globally — e.g. row 19, its position among
  ~20 pinned tiles overall — reserving a huge empty gap once rendered inside
  its own 2-4-tile section. Same root issue independently in three places
  that all needed the fix: `StartViewModel.seedStickySlots` (runs on every
  launch, re-anchors any never-slotted tile), the live sticky-drop cell
  computation in `editDragGesture` (uncapped once a per-block drag can
  travel far past its own small block's tiny rendered area), and — the
  deepest one — `stickySlotsForPlacement`/`collapseEmptyRowsAfterRemoval`
  themselves. Fixed with one shared `tilesInBlock(sectionId, excludeId)`
  scoping helper threaded through all of them, mirroring `blocksFor`'s own
  section/unsectioned grouping — a change to one section's tiles can no
  longer touch a tile in a different section or the unsectioned group.
  Also merging a tile into a folder that already belonged to a section reset
  it to unsectioned — `LayoutRepository.mergeTiles`/`mergeFolderChildIntoTile`
  rebuild the target's `TileEntity` without carrying over `sectionId`, and
  `insertTiles`'s replace-on-conflict silently wiped it; both now preserve
  `target.sectionId`. Per direct user requests along the way: section names
  are now bold/18sp/full-opacity (were the same small muted style as the
  chevron/reorder controls), a collapsed section shows a summed notification
  badge on its header (mirrors a folder's own aggregate badge, since
  collapsing hides the individual tiles carrying those counts), and the
  "+ add section" affordance moved from small text at the bottom of the grid
  to a prominent circular "+" button at the top (edit mode only). Every fix
  build + full-unit-test-suite verified; the placement-engine and merge
  fixes additionally verified against the physical device's own real,
  previously-corrupted data (hand-repaired via a pulled/patched/pushed
  database — including replaying the WAL, since a raw file swap doesn't
  invalidate Room's already-open in-memory Flow state, confirmed the hard
  way when an initial fix appeared to revert on every relaunch) — confirmed
  the "social" section's tiles now re-seed at row 0 instead of row 19+, and
  screenshot-verified live on the phone. See DECISIONS.md for the specific
  reasoning trail on the "why did the same bug keep reappearing" debugging
  arc.
- **`start-sections` branch (not merged) — Start screen "sections" feature,
  sessions 2-5 combined: per-section rendering/gestures, section management
  UI, "move to section" picker.** Direct continuation of session 1 below,
  done as one combined pass rather than four separate sessions — reading the
  real code revealed `StartPage`'s single tile grid, its `editDragGesture`,
  and its two empty-space gestures (`folderCollapseOnEmptyTap`/
  `emptySpaceEnterEdit`) are tightly coupled around one shared coordinate
  space, so a "render-only" first pass would have left drag/tap genuinely
  broken until a following session finished the gesture half — see
  DECISIONS.md for the full reasoning trail (including two rounds of
  re-scoping with the user before writing any of this). Landed on: every
  block (a real section, or one implicit trailing "unsectioned" block with
  no header) gets its own independent `DenseTileGrid` + `editDragGesture`
  instance, fed only that block's own tile ids — cross-block drag becomes
  impossible *by construction* (each instance's `placementsNow`/
  `othersPacked` only ever sees its own ids), which is exactly the "drag
  stays within a section" rule decided with the user, for free, with no
  extra clamping code. New `SectionBlocks.kt`: pure `blocksFor` (groups the
  working order into blocks, unit-tested), `spliceBlockOrder` (rewrites just
  one block's own ids within the shared order list, keeping every other id's
  position untouched — the actual mechanism that makes cross-block reorder
  impossible; unit-tested), and `BlockRender` (each block's own packed
  placements + its cumulative pixel offset within the scrolling page).
  `editDragGesture` gained one new parameter, `blockTopOffsetPx` (defaults to
  0 — byte-identical behaviour for the existing single-grid case), added to
  its auto-scroll edge-detection formula so a block below the first still
  auto-scrolls correctly near the viewport edge. `folderCollapseOnEmptyTap`/
  `emptySpaceEnterEdit` were simplified to take a precomputed, already
  block-offset flat list of every visible tile's absolute rect instead of
  re-deriving one flat pack internally — a plain single pack across every
  block's tiles would have put a later block's tiles at the wrong on-screen
  row the moment a header/gap was involved. New `SectionHeader` composable:
  collapse chevron (works in or out of edit mode), tap-to-rename (reuses the
  existing `FolderNameEditor`, edit mode only), ↑/↓ reorder and a "✕" remove
  button (ungroups the section's tiles, never deletes them) — both edit-mode
  only, per the earlier design decision to keep section reordering/removal
  off drag-and-drop entirely (no autoscroll-while-dragging-a-header
  mechanism needed). A "+ add section" row appends after every block in edit
  mode. "Move to section" landed in the *existing* tile corner-control
  colour-picker sheet (`TileColorPicker`) as a new chip row below the
  existing stack/icon toggles, rather than a new corner-tap zone (there
  wasn't room for a 4th one) — reuses the sheet's own dismiss/state handling.
  Build + full unit test suite green throughout. **On-device**: installed on
  the emulator, launched with zero crashes across a full cold JIT warm-up of
  the freshly-recompiled `StartPage`/`TileView` (confirmed via `adb logcat`,
  no `FATAL`/`AndroidRuntime` entries); the existing (zero-sections) default
  layout renders pixel-identical to before the change (screenshot-verified);
  a plain tap still correctly launches an app (phone tile → Calling Card),
  confirming the touch pipeline as a whole — including the two rewritten
  empty-space gestures — still works for the ordinary case. **Not verified
  this session**: long-press-to-edit, drag-to-reorder within/across a
  section, and the new section-header/"+ add section"/"move to section" UI
  interactions — every attempt to synthesize a long-press via `adb shell
  input swipe <same x y> <duration>` either fell short of the 600ms
  threshold or read as a plain tap through to the underlying app (once
  launching Phone's Calling Card settings), consistent with this project's
  own long-documented conclusion that ADB can't reliably synthesize
  long-press/drag for this codebase. These need the user's own hands-on
  pass before this branch is considered done; nothing about the failed ADB
  attempts indicates a real bug (the unrelated, unmodified `tileGesture`
  tap-to-launch path is what actually fired).
- **`start-sections` branch (not merged) — Start screen "sections" feature,
  session 1 of ~6: schema, migration, repository CRUD.** User asked to
  implement a "desktop 1 / desktop 2" concept on Start; researched effort for
  a literal Android-style multi-page implementation vs. named/collapsible
  sections within the existing single scroll, showed both visually, and
  landed on **sections** (cheaper, no fidelity deviation from WP's one-
  continuous-scroll Start) — full rationale and mechanics in DECISIONS.md
  "Start screen 'sections' — named/collapsible groups, not multi-page
  desktops." Built on a dedicated `start-sections` branch so the whole
  feature can be dropped cleanly if it doesn't land well. This session (1 of
  a ~6-session plan): new `SectionEntity` (id/label/sortOrder/collapsed,
  `core/data/db/LayoutEntities.kt`), `TileEntity.sectionId: String? = null`,
  `MIGRATION_12_13` (schema v12→v13 — a fresh `sections` table + the nullable
  column, nothing to backfill, so an existing install's every tile decodes to
  unsectioned and Start renders identically until a section is created),
  `LayoutDao`/`LayoutRepository` CRUD (`createSection`/`renameSection`/
  `setSectionCollapsed`/`deleteSection` — ungroups member tiles rather than
  deleting them/`moveSection`/`setTileSection`), and a new `Section` domain
  model + `sectionId` on `TileModel.App`/`Folder`. The section-header ↑/↓
  reorder control's swap logic is a pure, unit-tested function
  (`swapSectionOrder`, `SectionTest.kt`, 6 cases) rather than embedded in the
  DAO transaction, per this project's "pure logic gets a JUnit test" rule —
  matches the project's established practice of not building Room-instrumented
  test infrastructure (no `room-testing`/Robolectric dependency exists; DB
  correctness is verified by build + manual on-device testing, same as every
  prior schema migration in this log). Build + full unit test suite green;
  Room's exported `13.json` schema confirmed generated. **Not yet touched**:
  Start's rendering (still a single flat tile column — sections aren't visible
  yet), `editDragGesture`, or `StartViewModel`'s write paths — those are
  sessions 2–3 of the plan. No on-device verification yet since there's
  nothing user-visible to check at this stage.
- **`main` — FREE-mode drag-drop follow-up: the *live* push-down preview
  during the drag was still using STICKY's push-down solver, so the visible
  bug wasn't actually fixed by the previous entry.** User re-reported after
  installing: "it is not happening. check on physical device. dragging down
  the bottom tile is not happening." Root cause: `GridPacker.freePlacement`
  (previous entry) is only ever consulted at *release*, inside
  `StartViewModel.setTileGridSlot`'s FREE branch — but `editDragGesture`'s
  live drag preview (`onStickyPreview`, which feeds `stickyPreview` and
  drives every non-dragged tile's on-screen position while a drag is in
  progress) was wired purely off `slotOf != null`, which is true for *both*
  STICKY and FREE (`TilePackMode.isAnchored` covers both) — so it
  unconditionally called `GridPacker.stickyPlacement` (the push-down solver)
  regardless of which mode was active. The user's finger genuinely did see
  the old occupant get pushed down and slide back afterwards, since the
  *visual* feedback during the drag was never touched — only the eventually-
  persisted result was. Fixed by threading a new `freeMode: Boolean` param
  through `StartPage`/`editDragGesture` (`settings.tilePackMode ==
  TilePackMode.FREE`, alongside the existing `sticky =
  tilePackMode.isAnchored` which can't tell the two modes apart on its own):
  both places `editDragGesture` computed a live push-down preview
  (the ordinary top-level drag, and a folder child dragged out onto the
  top-level grid) now call `onStickyPreview(emptyMap())` in FREE mode instead
  of `GridPacker.stickyPlacement` — no other tile's on-screen position ever
  changes during a FREE-mode drag, matching what actually gets persisted at
  release. Also found and fixed the same gap in the **write path** for the
  folder-child-pulled-out-onto-the-grid case specifically:
  `StartViewModel.pullFolderChildToSlot` had never been given a FREE branch
  at all (unlike `setTileGridSlot`) — it always called `stickySlotsForPlacement`,
  so pulling a folder child out onto the grid in FREE mode would have
  genuinely pushed an occupant down even after the preview fix, a real
  discrepancy between preview and result if left alone. Given the same
  `GridPacker.freePlacement` branch `setTileGridSlot` already uses. Build +
  full unit test suite green; installed on both the physical device and the
  emulator, launched with no crash in `adb logcat`. The actual drag gesture
  itself still needs the user's own hands-on confirmation on the physical
  device — this codebase's ADB-synthesized drags aren't reliable enough to
  self-verify a live-preview visual fix like this one.
- **`main` — FREE-mode drag-drop no longer displaces the existing tile when
  room exists elsewhere.** User-reported: "in free mode, when i push tile
  downwards and tile exists there the existing tile show inward movement...
  if there is enough space there should not be any existing tile movement.
  unless there is space creation requirement." FREE mode's whole premise is
  that nothing moves unless the user moves it, but its drag-drop-onto-an-
  occupied-cell path (`GridPacker.swapPlacement`) always **swapped** the
  dropped tile with whatever single tile occupied the target cell — moving
  that occupant to the dragged tile's old cell, visible as exactly the
  "inward movement" reported, even when plenty of free cells sat elsewhere
  on the grid. Replaced with `GridPacker.freePlacement`: an occupied target
  no longer displaces anyone — the dropped tile is redirected to the
  **nearest free cell** of its own footprint instead (Manhattan distance to
  the drop point, ties broken toward the lowest row then lowest column for
  determinism). Since a row past every other tile's bottom edge is always
  free across every column (nothing else extends that far), a free cell is
  provably always found without needing a genuine "no space anywhere" push-
  down fallback — the old single-occupant swap and the sticky-solver
  fallback for mismatched/multi-occupant drops are both gone as dead code
  now that this holds unconditionally; existing tiles genuinely never move
  from a FREE-mode drag-drop. `StartViewModel.setTileGridSlot`'s FREE branch
  simplified to match (no longer needs the dragged tile's own prior cell).
  `TilePackMode`'s doc comment (`LauncherSettings.kt`) updated to describe
  redirect-to-nearest-free-cell instead of swap. See DECISIONS "FREE-mode
  drag-drop redirects to the nearest free cell instead of displacing the
  existing tile." Build + full unit test suite green (`GridPackerTest`'s
  swap-placement cases rewritten for the new behaviour — no other tile ever
  appears in the returned write set); installed on both the physical device
  and the emulator, launched with no crash in `adb logcat`. The actual drag
  gesture still needs the user's own hands-on confirmation, per this
  codebase's own established ADB-synthetic-drag limitation.
- **`main` — tiles without borders: a "borderless" tile style, a "tile outline"
  toggle, and a new bundled "nebula" wallpaper.** User asked "can there be
  another option for tiles without borders" — ambiguous between two features,
  so both were mocked up visually (at the user's request: "show visually both
  option") before any code, and the user picked **both**. (1) **Borderless** is
  a 4th mutually exclusive tile background style (`LauncherSettings
  .borderlessTiles`) in Personalize → tile style, alongside none / transparent
  / behind tiles: the tile paints no fill *and* no outline, so only its glyph,
  label and live-face content render straight over the wallpaper. Not the same
  as glass at transparency 1.0 (which still draws the hairline and still tints
  by the tile's accent). Mutually exclusive with `glass`/`tiledWallpaper` at
  the repository layer, the same way those two already were with each other.
  Face-text contrast came free: every live face reads `LocalTileFaceColor`,
  which Start already resolves as `Glass.faceTextColor((glass || tiledWallpaper)
  && chosenWallpaperIsLight)`, so a borderless tile only needed `||
  settings.borderlessTiles` added to that one condition. **A folder's mini-grid
  cells and a stack's members needed their own borderless branch** — both paint
  per-child plates independently of the outer tile's background, so without it
  a "borderless" folder would still show a grid of tinted squares floating over
  the wallpaper (`tiledWallpaper` already had that branch in the folder path
  for the same reason). (2) **"tile outline"** (`LauncherSettings.tileOutline`,
  default on) drops just the 1dp hairline while keeping the fill — surfaced
  only for transparent and behind-tiles (the only two styles that draw one;
  it would be inert for solid/borderless) but stored independently of the
  active style so it survives a style switch. (3) **"nebula" wallpaper** —
  the user liked the mockup's backdrop ("this wallpaper you have shown is nice.
  create this full wallpaper") so it's now a real bundled `WallpaperGradient`
  (base `#0A0A0D`, a blue disc off the top-left corner and a plum one off the
  bottom-right), the first one not ported from the HTML prototype —
  `Wallpapers.all` is 7 entries now. Being a normal gradient it inherits
  light-theme `themedBase` lifting, "behind tiles" windowing and
  wallpaper-accent extraction with no new code. **A first pass got this wrong**
  — it shipped as two soft radial glows, and the user corrected it ("the visual
  design you showed has some design having circles"): the mockup's shapes are
  flat discs with *crisp edges*, which `WallpaperLayer` couldn't express at all
  (every layer's alpha decays from the centre — right for the six soft mesh
  gradients ported from the prototype, a different wallpaper entirely here,
  since the hard geometry is the whole look). Added
  `WallpaperLayer.core` — the fraction of `fade` out to which the colour holds
  full alpha before falling off; `0` is the default and leaves every existing
  gradient byte-for-byte unchanged, `0.97` gives a flat disc with a 3%
  antialiasing feather. The duplicated colour-stop array in
  `wallpaperBackground`/`wallpaperWindow` was factored into one shared
  `layerStops` at the same time, so a wallpaper can't render differently
  behind the screen than windowed into a tile. **Then extended to a row of
  three** on request ("create a row of such wallpapers (3) with varying color
  combinations. so that symmetry can be maintained") — `Ember` (orange+wine)
  and `Reef` (teal+moss) join `Nebula` (blue+plum) with *identical geometry*,
  only the colours differing, so they read as one family. The symmetry half of
  that request was a real layout bug: `PersonalizeSheet`'s stock swatch grid
  was a hardcoded `take(3)`/`drop(3)` — "three, then everything else" — so
  adding a 7th wallpaper had produced a second row of four narrower cells.
  Now `chunked(3)` with weighted-spacer padding for a short final row, and
  `Wallpapers.all` is 9 (three rows of three, discs last). Same change
  surfaced a **latent overflow in `EdgeStripSheet`**: a plain `Row` of fixed
  44dp swatches that already exceeded the sheet width at 7 gradients and
  silently clipped — now a `FlowRow`.
  **(4) Borderless went through four real design iterations, plus a rename,
  before landing on the shipped widget-card look.** User follow-up after using the first
  version ("borderless should have raised tile surface to clear show
  distinction with outer surfcace"): a tile painting literally nothing left
  no way to see where one ended, so the grid read as loose floating icons.
  **Round 1**: flat white wash (`Glass.raisedFill`) plus a hand-drawn
  elevation shadow (`drawBehind` + `clipPath`/`ClipOp.Difference`, to dodge
  `Modifier.shadow` showing through the translucent fill). **User caught a
  real regression**: "borderless view tile borders are visible. can it be
  just raised tiles" — at the default 3dp tile gap, neighbouring tiles'
  shadow rings met in the gap and drew a continuous border line, recreating
  exactly what borderless exists to remove. **Round 2**: dropped the shadow
  entirely for a top-to-bottom light gradient (`Glass.raisedGradient`) — no
  border line, but then "there is no difference visually for borderless and
  behind tiles," and once shown mockups: "actually i wanted effect like when
  gadget is placed on launcher screen." **Round 3, the actual fix**: a real
  Android-widget-card look — confirmed via two direct questions first, given
  this was the third iteration. Borderless now enforces its own minimums,
  regardless of Personalize's own sliders (`BORDERLESS_MIN_CORNER_RADIUS_DP`
  = 20f, `BORDERLESS_MIN_TILE_GAP_DP` = 12f, each a floor via `maxOf` so a
  larger user setting still wins), paints a considerably more opaque neutral
  card (`Glass.raisedCardFill`, flipping light/dark by theme like a real
  widget surface rather than staying white in both), and drops a genuine
  `Modifier.shadow(elevation, shape, clip = false)` — safe this time because
  the forced wider gap gives the blur room to fall off before it reaches the
  next tile, so no hand-rolled shadow geometry was needed at all. Folder
  children and stack members pick up both floors for free, since they render
  through the same `TileView`/grid-gap mechanism as top-level tiles. Build + full unit test suite green throughout;
  installed on both the physical device (over the existing install — no
  signature mismatch, no data loss) and the emulator, launched with no crash
  in `adb logcat` after every round. **Round 4, same session, three more
  direct follow-ups**: (a) "looks very dark. allow to adjust transparency
  levels or suggest a method" — root cause wasn't missing adjustability, it
  was round 3's dark neutral card tint compositing to something just as dark
  as the near-black wallpaper beneath it; reverted to a white overlay in both
  themes (Material's dark-theme elevation convention: an elevated surface
  gets *lighter*, not darker) and wired it to the existing "tile
  transparency" slider — the same one glass already uses — instead of adding
  a new setting, since both are "how much the tile's translucent surface
  shows through," just a different base colour. (b) "there is a big border
  for inside square in each tile. is such design necessary?" — a zoomed
  screenshot showed `Modifier.shadow` rendering as a hard second rounded
  rectangle rather than a soft blur (likely a software-renderer artifact);
  given this is the *second* shadow implementation on this style to produce
  an unwanted border, the shadow was removed outright rather than tuned a
  third time — the card fill + forced gap + rounded corners already read as
  "raised" without it. (c) "if tile spacing and corner has no relevance in
  borderless dont display those settings" — they had *zero* effect, not
  reduced effect (`maxOf(slider, floor)` silently clamped anything below the
  floor), so `BORDERLESS_CORNER_RADIUS_DP`/`_TILE_GAP_DP` are now fixed
  constants decoupled from Personalize's sliders entirely, and Personalize
  hides the corner-radius/tile-spacing/gradient-fill rows outright for this
  style (gradient fill was already dead code here — `useTileGradient` was
  never read in the `borderless` branch). Also renamed the user-facing label
  from "borderless" to **widget cards** per the user's own request — a
  display-string-only change (Kotlin symbol names, the persisted settings
  key, and `TileBackgroundStyle.BORDERLESS` are unchanged, so no migration).
  Visually confirmed on the emulator after round 4: the inner-border artifact
  is gone (zoomed screenshot shows one clean rounded card, no second
  rectangle), the dark-theme card reads noticeably lighter and the
  transparency slider visibly changes it, and Personalize's tile-style
  section shows "widget cards" with corner-radius/tile-spacing/gradient-fill
  hidden and only "tile transparency"/"blur wallpaper" shown. Installed and
  re-launched on both the emulator and the physical device with no crash. **Same-session follow-up**:
  "tile style menu is too crowded now in horizontal space" — two of the four
  cells are now two words ("behind tiles", "widget cards"), squeezed badly at
  quarter-width in one row. Wrapped into a 2×2 grid (`labels.chunked(2)`, the
  same trick already used for the stock-wallpaper swatch grid), each cell
  getting roughly double the room. Build + tests green; visually confirmed
  on the emulator, installed and launched on the physical device with no
  crash. **Same-session follow-up**: "if widget card is selected can the same
  effect be carried on glance and quick settings" — scoped to glance only
  after confirming (Quick Panel's accent fill means "this toggle is on";
  erasing that with no replacement wasn't worth the consistency). `AccentCard`/
  `WeatherCard`/`AgendaCard`/`NowPlayingCard` gained `borderless`/
  `transparency`/`dark` params (default off — unaffected by default) that
  switch the fill to the exact same `Glass.raisedCardFill` Start's own
  widget-card tiles use, with a matching text-colour fix (each card's
  `onAccent`/`onAccentDim` now default to the old accent-derived formula but
  can be overridden — the three call sites in `WidgetSlot.kt` override them
  to the feed page's own already-brightness-matched `feedFg`/`feedFgDim`
  whenever borderless is on, via two new pure helpers). Verified on the
  emulator by comparing "none" (flat opaque accent regardless of wallpaper)
  against "widget cards" (the same two cards visibly shift shade as the
  wallpaper disc passes behind them — genuinely translucent, not just a
  similarly-toned opaque fill). Build + full unit test suite green; installed
  and launched on both the emulator and the physical device with no crash.
  **Same-session follow-up**: "show visual if i ask to do it for quick panel
  also" — mocked up two renderings (tinted icon glyph vs. a checkmark badge)
  since Quick Panel's accent fill isn't decorative like the glance cards'
  was; it's the only current signal that a toggle is on. User picked the
  tinted-glyph option. Every `QuickPanelTile` now shares one neutral
  translucent card (`Glass.raisedCardFill`) regardless of on/off state under
  "widget cards"; the on/off signal moves from the tile's background to its
  icon/label colour (accent when active, the panel's own `panelFgDim` — the
  same brightness-matched value already used elsewhere on the panel — when
  not). Verified in both themes on the emulator: active and inactive tiles
  share the identical card fill, distinguished only by glyph colour. Build +
  full unit test suite green; installed and launched on both the emulator
  and the physical device with no crash.
  **Two same-session follow-ups**: (1) "accent color needs to be little
  darker on light background" — the tinted glyph used plain `accent` with no
  theme adjustment, washed-out against `raisedCardFill`'s pale light-theme
  card. New `Glass.accentOnCard(dark, accent)` blends 18% toward black in
  light theme only (dark theme untouched); applied to `QuickPanelTile`'s
  active-glyph branch. (2) "also suggest slide bar matching style" — the
  notification/volume sliders were still a hard opaque bar. Mocked up two
  options; the first mockup's alpha differences were too subtle to read
  ("visually all 3 look same. recheck") — redone with exaggerated, unambiguous
  differences on one shared backdrop. User picked **option B: frosted track**,
  no new pill container. The real `Slider` composable is left completely
  unchanged for gesture handling and accurate internal positioning — no
  hand-computed overlay, so no risk of drifting out of sync with the real
  thumb. A purely decorative capsule glow (`QUICK_PANEL_SLIDER_CAPSULE_HEIGHT_DP`
  = 14dp, several times Material3's own ~4dp track) sits behind it at a fixed
  `Glass.raisedCardFill(dark, 1f)`, and the Slider's own `inactiveTrackColor`
  goes fully transparent while `activeTrackColor` becomes `accent` at 55%
  alpha instead of solid — the fill reads as tinted glass over the glow
  rather than a painted bar. Verified in both themes on the emulator: darker,
  legible glyphs in light theme; a visibly thicker, translucent slider
  capsule with an accent-tinted (not solid) fill. Build + full unit test
  suite green; installed and launched on both the emulator and the physical
  device with no crash. **Third same-session follow-up**: "in light mode
  when widget look is on tiles on the start screen transperency level not
  comparable to dark mode. dark mode has right levels. also the light mode
  tiles are too white" — `raisedCardFill` had given light theme a much
  stronger alpha range (0.34–0.78) than dark (0.12–0.30), on a since-disproven
  theory that light theme needed more white to register; collapsed to one
  shared range (dark's own numbers) for both themes, since a single formula
  is comparable by construction and dark theme was already confirmed
  correct. Visually confirmed on the emulator: light-theme Start tiles now
  read as muted gray cards with the wallpaper showing through at a strength
  comparable to dark theme, not a stark white square. Build + full unit test
  suite green; installed and launched on both the emulator and the physical
  device with no crash.
<!-- Update this block at the end of every session -->
- **`main` — glance widgets: real stack-collapse bug fix, header-text contrast
  fix (with a same-session inverted-logic correction), Panchang/Tasks visual
  follow-ups.** Continuing the same glance-widgets facility as the entries
  below. (1) **"if widget is on right side and left side is emty it cant be
  movd on left side"** — took real back-and-forth to pin down (a lone
  half-width card centers, so this wasn't the orphan-solo case it first
  sounded like); the user eventually confirmed it was reproducible on their
  *physical* device specifically and pointed at "check task widget," and a raw
  `feed_widget.pb` pull off that device (`adb shell run-as com.tileshell cat
  files/datastore/feed_widget.pb`) found the real cause: a widget **stack**
  whose members had never been manually resized (`heightDp = 0`, the value
  every custom card starts at — `WidgetStore.addCustomCard`) rendered at
  **zero height** — `stackHeightDp(members) = members.maxOf { it.heightDp }`
  had no fallback for that, unlike a lone card's own `BuiltinCardView`, which
  already falls back to `customCardDefaultHeightDp(kind)` when `heightDp <=
  0`. A stack that collapses to nothing still reserves its full share of its
  *row's* width (Row weighting only affects width) — so its `Pair` partner
  card, sized normally, was left looking like it was alone on "the right"
  with a genuinely blank "left" where the invisible stack sat. Fixed by giving
  `stackHeightDp` the same per-kind default fallback via a new
  `effectiveMemberHeightDp`, unit-tested; reproduced the *exact* failing
  layout on the emulator (pushed the physical device's own `stickynote`+
  `notepad` stack rows via `adb push` + `run-as ... cat > feed_widget.pb`) and
  confirmed both members now render at a real height, side by side with their
  pair partner, no blank space. (2) **"observe the add edit buttons for
  widgets not visible. it gets merged with background"** — `SectionHeader`'s
  "edit"/"add"/"refresh" actions used the raw `feedAccent` (the wallpaper's
  own extracted dominant colour, deliberately close in hue to the page
  background by design, for tinting *cards*) directly as text colour sitting
  *on* that same background with no card behind it — so by construction the
  two could read as nearly the same colour. First attempt added a same-
  brightness check against `labelColor` (already the correct, guaranteed-
  readable colour for text in this exact spot) to fall back away from accent
  when needed — but shipped with the comparison **inverted** (a *match* in
  lightness between accent and labelColor is the GOOD-contrast case, since
  labelColor's own lightness is deliberately the opposite of the true
  background's; a *mismatch* means accent is pulling toward the background's
  own brightness, which is the bad one) — verified wrong the moment the user
  re-tested on the physical device's dark wallpaper ("add edit buttob
  visisbility not solved"), root-caused by hand-checking the luminance of the
  default blue accent (`#2B78E4` ≈ 0.43, classified "dark") against a dark
  background (needs light/white text) — the old code's match/mismatch
  branches were swapped. Fixed by swapping them; user confirmed fixed on their
  physical device ("done ok") after reinstall. (3) **"moon phase should be
  shown on both side with big size"** — `PanchangFace` redesigned around a
  big [MoonPhaseVisual] (52-72dp depending on tile size, matching
  `MoonPhaseTile`'s own front-face sizing convention) beside a text column, on
  *both* the Devanagari and English faces, not just the back. (4) **"this
  gadget card should be by default shown full width"** — `addCustomCard`
  defaults `CALENDAR_SYSTEM` to full width now (every other kind stays half);
  only affects newly-added cards, not ones already pinned. (5) **"two column
  tasks doesnt show full task text"** — `TaskPreviewRow` gained a `maxLines`
  param (1 in the normal single-column list, 2 in the two-column layout,
  top-aligning the checkbox instead of centering it once text can wrap).
  (6) **"use accent color to show tithi and month"**, clarified via
  AskUserQuestion to mean a fixed, always-readable highlight tint rather than
  the tile's own (potentially same-as-background) accent — tithi+month now
  renders in `TileAccents.Amber`, distinct from the plain white/dark
  face-text used everywhere else on the tile. (7) **"task tile on start should
  also show one face" / "only task list should be shown"** — already covered
  by the same-session `TasksTileFace` flip removal below (one shared
  composable for both surfaces); reconfirmed by pinning a fresh Tasks tile on
  Start and watching it hold the same face across several seconds with no
  flip. Build + full unit test suite green throughout (new `stackHeightDp`
  fallback case, `WidgetSlotTest`); installed on both the physical device and
  the emulator every round, launched with no crash in `adb logcat`.
- **`main` — glance widgets facility: seven more follow-up fixes (per-instance
  task lists, colour, dedup, Tasks/Panchang face changes, cursor focus).**
  Direct user follow-ups on the same glance-widgets facility as the entry
  below. (1) **"each task addition (tile/glance gadget) should open a new
  task list. currently it add a new tile or gadget but the same task list"**
  — Tasks was a single global checklist shared by every pinned tile/gadget
  (deliberately, mirroring weather/calendar); the user wants each pinned
  instance independent instead. `tasks` table gained a `listId` column
  (v10→v11 migration, `TileShellDatabase.MIGRATION_10_11` — existing rows
  default to `"default"`, then get reassigned to whichever Tasks tile already
  exists on Start, oldest by position, so an upgrading install's real tasks
  stay visible instead of orphaned); `TaskRepository`/`TaskDao` every method
  now takes/filters by `listId` (a new `clearCompletedEverywhere()` covers the
  daily auto-clear worker, which still applies globally since the toggle
  itself is one global setting). `listId` is just the owning tile's own
  already-unique `TileModel.App.id` (Start) or `HostedWidget.widgetId`
  (glance) — both were already fresh-generated per pin, so no new identity
  scheme was needed, just threading the existing one through
  `TasksTileFace`/`TaskListSheet`/`StartViewModel.tasksOpen` (now
  `StateFlow<String?>`, null=closed). (2) **"tasks will have only one face.
  no back face. only task list should be shown"** — `LiveFace.TASKS` flipped
  to `flips = false` (matching `PEOPLE`/`STICKYNOTE`/`STEPS`) and
  `TasksTileFace`/`TasksFront` dropped the `FlipTile` wrapper and the
  `flipped`/`TasksBack` back-face composable entirely — always renders the
  checklist now. (3) **"gadgest addition is alphabetical order of app names.
  can we keep tileshell gadgets on top"** — `WidgetPicker`'s app-group list no
  longer sorts the synthetic "tileshell" group in with real apps
  alphabetically; it's now unconditionally first, every real app group
  alphabetical after it. (4) **"add widgets on start screen shows colourful
  widget icons while as on glance add widgets show monochrome. change it to
  colourful"** — `CustomCardKind` gained a `colorId` (a `TileAccents` id,
  copied 1:1 from `WidgetListSheet`'s own `WIDGET_CATALOG` per kind, so the
  same kind reads as the same colour on both surfaces) and glance's
  `CustomCardPickerRow` now fills its icon plate with that accent + a white
  glyph instead of a flat monochrome tile-foreground plate. (5) **"notes can
  be added only once just like done on start screen"** — glance's picker had
  no dedup gate at all (Start's `WidgetListSheet` already greys Notes out
  once pinned, since it's one shared notepad); `WidgetPicker` gained the same
  `notesAlreadyPinned` check + greyed "already added to glance" row.
  (6) **"text color on gadget card should follow the glance screen norm...
  currently sometimes other text color is white and added gadget is black or
  vice a versa"** — every live-tile face reads `LocalTileFaceColor`, which on
  *Start* is provided once globally (WP tiles are always white-on-accent,
  deliberately accent-independent) but which glance's own cards
  (Weather/Agenda/NowPlaying) do NOT use that way — each instead picks
  black-or-white per its own accent's brightness via
  `Glass.faceTextColor(isLightBackground(accent))`, since glance mixes far
  more varied (including light, wallpaper-derived) accents. A custom card had
  no override at all, so it silently inherited plain white regardless of its
  own accent. Fixed by wrapping `CustomCardBody`'s content in
  `CompositionLocalProvider(LocalTileFaceColor provides Glass.faceTextColor
  (isLightBackground(accent)))` — matches glance's own norm, not Start's.
  (7) **"in notes (sticky or normal). cursor should blick in text area"** — a
  `BasicTextField` with nothing focused shows no cursor at all; none of
  `NotesSheet`'s per-note editor, `StickyNoteEditorSheet`, or (once the user
  asked for the same fix there too) `TaskListSheet`'s "add a task" field ever
  claimed focus, so opening any of them showed no cursor until a manual tap.
  All three now claim focus + raise the keyboard the moment their editor
  appears (`FocusRequester` + `LocalSoftwareKeyboardController`), mirroring
  each other. **Also user-requested, unrelated to the facility itself**: the
  Hindu Panchang calendar tile's *back* (English) face now shows a small
  moon-phase crescent (`MoonPhaseTile.kt`'s `MoonPhaseVisual`, widened to
  `internal` for reuse) beside its tithi+month line — tithi is fundamentally a
  lunar-phase measure (each of the 30 tithis is a fixed 12° band of the
  Moon-Sun elongation, the same angle a phase fraction is measured from), so
  a new pure `tithiMoonFraction(paksha, tithiInPaksha)` inverts that mapping
  exactly (unit-tested) rather than reusing the generic epoch-day
  approximation, which could disagree with the displayed tithi by up to half
  a tithi near a cycle boundary; front (Devanagari) face is unchanged, no
  glyph. All seven fixes plus the Panchang moon glyph: build + full unit test
  suite green throughout (new `isStackMergeEligible`-style pure-function
  coverage, `CalendarSystemTileTest` new); installed on both the physical
  device and the emulator, launched with no crash in `adb logcat`, and each
  fix visually confirmed on the emulator (colour-coded picker icons, Notes
  greyed out with "already added to glance," Panchang crescent rendering
  beside "krishna paksha · tritiya · shravana," a Tasks card showing only its
  checklist, and two independently-pinned Tasks gadgets holding two separate
  lists — one stayed "no tasks yet" while a task was added to the other).
- **`main` — glance widgets facility: three follow-up fixes (tasks/notes add,
  picker ordering, custom-card stacking).** Direct user follow-ups on the same-
  session "add TileShell's own live tiles as glance widgets" facility (`feed/
  WidgetStore.kt`/`WidgetSlot.kt`/`FeedPage.kt`, see the entries below this one
  for the facility itself). (1) **"note and task taps not working on glance for
  adding tasks/notes"** — `TasksTileFace`/`NotesTileFace` are preview/toggle-only
  (no "add new item" affordance of their own); `CustomCardKind.TASKS`/`NOTEPAD`
  were wrongly classified `needsConfig = false` ("no tap handler needed"), so
  tapping did nothing. Reclassified both `needsConfig = true` and routed their
  tap through new `tasksSheetOpen`/`notesSheetOpen` state in `FeedPage.kt` that
  opens the real `TaskListSheet`/`NotesSheet` — the exact same shared management
  sheets tapping the Tasks/Notes tile opens on Start — instead of the per-card
  picker flow every other `needsConfig` kind uses (there's nothing per-card to
  pick; the list is shared across every pinned instance). `taskAutoClearDaily`/
  `onTaskAutoClearDailyChange` threaded from `StartScreen.kt`'s real setting.
  Verified on-device: tapping "notes" opens the sheet with its own "＋ new note"
  action, which opens a real blank note editor. (2) **"can we keep tileshell
  gadgets on top of this list"** — the widget picker's app groups were all
  sorted alphabetically together, so "tileshell" landed wherever "t" fell
  amongst installed apps. `WidgetPicker`'s group list now pins the synthetic
  TileShell group first, unconditionally, with every real app group still
  alphabetical after it. Verified on-device. (3) **"can atleast tileshell
  created gadgets can merge within each other?"** — the stack-merge guard
  (`WidgetSection`'s drag hit-test) excluded every negative-sentinel-id card
  outright, which correctly kept the three fixed builtins (weather/agenda/
  now-playing — no carousel-able content) out of stacking but also blocked two
  TileShell custom cards from merging with EACH OTHER, since a custom card's id
  is also a negative sentinel. Extracted the eligibility check into a pure,
  unit-tested `isStackMergeEligible(dragged, target)` (`WidgetSlotTest.kt`): a
  built-in (negative id, blank `customKind`) still can't merge on either side,
  and a custom card still can't mix with a real hosted widget (whose stack
  rendering path resolves a live `AppWidgetProviderInfo`), but two custom cards
  now can merge with each other — their content is our own Compose face, not a
  real `AppWidgetHostView`, so `WidgetStackMemberView` gained a `customKind`
  branch (rendering via new shared `CustomCardBody`, factored out of the lone-
  card `customCardView` so both paths stay identical) that skips
  `rememberWidgetInfo` entirely for a custom member — resolving one for a
  negative id would have spent its 15s "missing" grace period polling an id
  `AppWidgetManager` was never going to know about, then deleted the card
  outright as if its provider had been uninstalled. `WidgetEditOverlay`'s
  existing `info: AppWidgetProviderInfo? = null` path (already used by the three
  fixed builtins) covers a custom stack member's edit overlay too. On-device: a
  drag between two custom cards was confirmed to at least reorder correctly
  (proving the guard no longer blocks them); actually landing inside the merge
  zone to confirm the visual carousel itself needs a real finger, per this
  codebase's own established ADB-synthetic-drag limitation (single `input
  swipe`/`motionevent` calls deliver too few motion samples for
  `detectDragGestures` to track precisely) — same caveat as every other
  drag-to-merge feature in this log. Build + full unit test suite green
  throughout (5 new `isStackMergeEligible` cases); installed on both the
  physical device and the emulator, launched with no crash in `adb logcat`.
- **`main` — folded the Personalize accent fix into the same v3.2.0 (not a new
  version bump).** User: "include this change in the same 3.2.0. i have yet
  not uploaded it to play console" — since nothing had shipped yet, this is a
  same-versionCode re-cut rather than a v3.2.1. Updated `versionCode = 320`'s
  changelog comment in `app/build.gradle.kts` and both the Play-facing blurb
  and full changelog in `docs/PLAY_STORE.md`'s "Release notes (v3.2.0)" to
  mention the fix (blurb re-trimmed to merge the two "Fixed" lines and stay
  under Play's 500-char limit — 424 chars). Rebuilt the signed release APK +
  AAB — same `versionCode`/`versionName` (320/3.2.0), confirmed via
  `apksigner verify` that the signing identity still matches every prior
  release exactly, and confirmed via MD5 that the APK's actual content
  changed (the fix is really in there, not a no-op rebuild). Overwrote
  `release-out/tileshell-3.2.0-release.{apk,aab}` in place — these were only
  ever local artifacts, never uploaded, so overwriting is the correct move
  here rather than cutting a new version. Installed the new release APK on
  the emulator, launched with no crash in `adb logcat`.
- **`main` — the Personalize sheet itself didn't pick up the wallpaper-derived
  accent colour.** User-reported: "wallpaper based accent color not used in
  personalisation screen." Same class of bug as the app-list fix a few
  entries below, different location: `PersonalizeSheet.kt` always resolved
  its own chrome colour (selected pills, sliders, highlights) as `TileAccents
  .forId(accentId)` — the plain global accent — regardless of `tileColorSource`,
  even though the sheet already receives both `tileColorSource` and
  `wallpaperAccentPreview` (the wallpaper-derived colour, already correctly
  falling back to the plain accent when there's no wallpaper — same value
  Start/feed/Quick Panel/app list use). Fixed by resolving the sheet's local
  `accent` val as `wallpaperAccentPreview` when `tileColorSource ==
  WALLPAPER_ACCENT`, else the plain accent — a one-line fix that propagates
  everywhere, since every other spot in the file (20 call sites, including
  every sub-sheet it opens) already consumes this same local `accent` rather
  than re-resolving from `accentId` independently. Build + full unit test
  suite green; installed on the physical device (debug build, same signature,
  no data loss) and the emulator, launched with no crash in `adb logcat`.
- **`main` — actually bumped the app's version to 3.2.0.** Direct correction,
  user-flagged: "version no is not changed to 3.2.0." The previous entry below
  drafted a v3.2.0 release-notes section in `docs/PLAY_STORE.md` but
  deliberately left `app/build.gradle.kts`'s real `versionCode`/`versionName`
  at 310/3.1.0, reasoning that cutting/signing an actual release is normally
  its own separate session in this project. The user wanted the real app
  version updated too (so e.g. the About sheet's "v3.1.0" — read live from
  `PackageManager.getPackageInfo`, not the doc — would actually say 3.2.0),
  so `versionCode = 320` / `versionName = "3.2.0"` now, with the same
  changelog-comment convention every prior bump uses. Still just a debug
  build, not a signed release artifact — that's unchanged and wasn't asked
  for. Build + full unit test suite green; installed on both the physical
  device and the `Medium_Phone_API_36.1` emulator, confirmed `versionName=
  3.2.0` via `dumpsys package`, launched on both with no crash in `adb
  logcat`.
- **`main` — documented the Quick Panel/glance resize+reorder feature: release
  notes, About sheet, and the Personalize guide.** User asked to "update
  release & info and guide" once the feature itself (and its five on-device
  follow-up fixes above) was done. Added a new **v3.2.0** entry at the top of
  `docs/PLAY_STORE.md`'s release notes (Play-facing blurb + full changelog) —
  a draft only, app `versionCode`/`versionName` in `app/build.gradle.kts`
  deliberately left at 310/3.1.0 (unchanged), since bumping/signing an actual
  release build is its own separate, deliberate session in this project's
  convention, not implied by "update the release notes." **About sheet**
  (`AboutSheet.kt`, "features & info"): the "quick panel" group gained the
  edit-icon → move/resize-handle → checkmark flow; the "widgets" group was
  rewritten to describe the single edit toggle now covering weather/agenda/
  now-playing alongside hosted widgets, replacing the stale "tap 'edit' on a
  widget" per-card description. **Guide sheet** (`PersonalizeGuideSheet.kt`,
  "how to personalize"): matching updates to its own "quick panel" and "feed:
  glance & news" groups; `QuickPanelVisual`'s small illustration gained a tiny
  resize-handle indicator on its wifi tile so the mockup itself hints at the
  new capability, not just the bullet text. Build + full unit test suite
  green; installed on the physical device, launched with no crash in `adb
  logcat`.
- **`main` — resize/reorder follow-up #5: fixed a stale-closure bug where a
  SECOND resize/reorder on the same tile/card silently did nothing.**
  User-reported: "within a single edit session suppose I resize a tile from
  small to long and again I want to resize the same tile to small it doesn't
  happen" — then, unprompted, confirmed it's symmetric ("and a vice a
  versa"), which was the key clue pointing away from any square↔wide-specific
  math bug and toward a general "second gesture on the same handle" bug.
  Root cause, present in every drag handle built/touched this session
  (`QuickPanelMoveHandle`/`QuickPanelWidthHandle` in `QuickPanelOverlay.kt`;
  `DragHandlePill`/`ResizeHandle`/`CornerArcHandle` in `feed/WidgetSlot.kt`):
  each wraps `detectDragGestures` inside `pointerInput(Unit)` or
  `pointerInput(widgetId)` — for a *given* tile/card, that key never changes
  across repeated gestures in one edit session, so the gesture coroutine
  launches exactly once and never restarts. `detectDragGestures`'s own
  `onDragStart`/`onDrag`/`onDragEnd` callback closures — plain `{
  onDragStart() }`-style wrappers around the handle's function parameters —
  are therefore captured **once, at that first launch**, and never updated on
  later recompositions even though fresh callback lambdas are passed in every
  time (this is the standard, documented Compose `pointerInput` gotcha).
  The very first drag on a given handle instance works correctly (it
  genuinely *is* the fresh state); every subsequent drag on that *same*
  instance still invokes the **original, frozen** closure — which itself
  closed over whatever `sizesMap`/`sizeOf`/`commitResize` (Quick Panel) or
  `WidgetSection`'s equivalent state existed back at that first drag. In
  `commitResize`'s case specifically, the frozen closure's `sizeOf(id).cols`
  read the tile's *pre-first-resize* size forever after, so the size-vs-
  settled comparison silently concluded "no change needed" on every later
  attempt — nothing ever got persisted again, for either direction. Fixed
  with `rememberUpdatedState` (the standard fix for exactly this class of
  bug) on every drag callback in all five handle composables — the gesture
  coroutine still never restarts, but each callback invocation now reads
  through to the *current* reference instead of the one frozen at first
  launch. This is a foundational fix underneath the whole session's resize/
  reorder work — every earlier follow-up in this log was layered on top of
  code that could only ever reliably handle *one* gesture per tile/card per
  edit session; this is what makes repeated use actually work. Build + full
  unit test suite green; installed on the physical device, launched with no
  crash in `adb logcat` — the actual "resize back and forth repeatedly" check
  still needs the user's own hands-on confirmation.
- **`main` — resize/reorder follow-up #4: fixed Quick Panel resizing the
  wrong (usually adjacent) tile.** User-reported: "when I try to resize
  certain tile another tile is resized some times. mostly adjacent." Real
  bug, not a hit-testing/positioning issue this time: the `QuickPanelTile(...)`
  calls in the row-packing loop (`QuickPanelOverlay.kt`) were never wrapped in
  `key(tile.id)`, so Compose identified each tile instance — and the
  `pointerInput(Unit)` gesture coroutines inside its move/width handles, which
  never restart since their key is a constant `Unit` — by *position* in the
  loop, not by the tile's own stable id. A resize or reorder commit reflows
  which tile occupies which row/slot on the very next recomposition (that's
  the whole point of `packQuickPanelRows`); without a data-identity key, a
  tile that shifts into a position a neighbour used to occupy could inherit
  that neighbour's still-running gesture coroutine — and its stale captured
  `tile.id` closures — misattributing a drag on "whatever's now at this
  position" to the tile that used to be there. `feed/WidgetSlot.kt`'s
  `WidgetView`/`WidgetStackView` already key by `widgetId`/`stackId` for
  exactly this reason (a pattern from earlier in the project's history); this
  was a real gap in the Quick Panel tile grid added this session that never
  got the same treatment. Fixed with `key(tile.id) { QuickPanelTile(...) }`.
  Build + full unit test suite green; installed on the physical device,
  launched with no crash in `adb logcat` — the actual "does it now always
  resize the tile I meant" check still needs the user's own hands-on
  confirmation.
- **`main` — resize/reorder follow-up #3: redesigned horizontal resize as a
  scale-preview during drag, commit-on-release, for both Quick Panel and
  glance.** Direct same-day follow-up after follow-up #2's fix still wasn't
  "smooth and visually improved" enough on either surface. Root causes this
  time were structural, not just tuning: **Quick Panel had NO live resize
  preview at all** — `QuickPanelTile`'s real layout only ever read the
  *committed* `sizesMap`, so `resizeDeltaPx` was tracked but never fed back
  into anything visible; the tile just sat still for the whole drag and hard-
  snapped to its new size only once released. **Glance cards had a live
  preview, but it drove a real relayout every drag frame** (`.width(liveWidth
  .dp)` directly) — for a *paired* half-width card that's still wrapped in
  `Modifier.weight(1f)` (put back after follow-up #2 tried removing it), a
  real relayout to a wider value just gets silently coerced back to the fixed
  weighted share every frame; for a *real hosted widget*, a live relayout also
  meant calling `AppWidgetHostView.updateAppWidgetSize` — a real IPC call to
  the widget's own process — on every single pixel of drag. Both explain "not
  smooth" precisely. Fixed with the standard live-resize-preview technique
  instead: the REAL layout (`WidgetView`/`BuiltinCardView`'s outer `.width()`/
  `.height()`, and Quick Panel's `.weight(cols)`/`.aspectRatio(cols)`) now
  stays pinned at the last-*committed* size for the entire drag — nothing
  reflows, no real-widget IPC, no `weight(1f)` capping, because it's the
  same value that constraint would produce anyway. The live drag feedback is
  a `graphicsLayer { scaleX = live/committed }` (Quick Panel: `scaleX` only —
  height is provably unchanged, since a WIDE tile is exactly a SQUARE tile at
  2× width and the same one-row height, so a pure horizontal scale is exact,
  not an approximation; glance cards: `scaleX` **and** `scaleY`, since a real
  widget's height genuinely does change) with `transformOrigin = (0,0)`
  (glance) `/ (0, 0.5)` (Quick Panel, matching its centre-anchored width
  handle) and a `zIndex` bump while resizing, so the growing tile/card paints
  above its neighbour instead of composition order arbitrarily deciding which
  one's on top. This is pure paint-layer scaling — cheap, GPU-composited, immune
  to layout constraints, and exactly the same class of fix as the graphicsLayer
  translation the MOVE/reorder drag already used for its own smoothness. On
  release, the existing `settleWidth()`/`settleQuickPanelTileSize()` commit
  logic is unchanged — it reads the (always-correctly-tracked, never actually
  broken) live delta and persists the real size, which repacks the row/grid
  exactly once instead of every frame. Build + full unit test suite green;
  installed on the physical device, launched with no crash in `adb logcat` —
  the actual drag *feel* (the whole point of this round) still needs the
  user's own on-device confirmation.
- **`main` — resize/reorder follow-up #2: fixed a real "paired half-width
  resize isn't smooth" bug, and matched the glance move handle to Quick
  Panel's exactly.** Direct same-day follow-up. (1) **"horizontal resizing is
  not yet smooth on app widgets, like calendar, weather, and now playing"** —
  root-caused as a genuine bug, not just a feel/polish issue: the two-card
  `WidgetRow.Pair` `Row` in `WidgetSection` (`feed/WidgetSlot.kt`) gave each
  card `Modifier.weight(1f)` (default `fill = true`), which hands the card
  *fixed* (min=max) width constraints equal to its 50% share — a
  `SizeModifier` from `.width(liveWidth.dp)` deeper inside (`WidgetView`/
  `BuiltinCardView`) coerces its requested width into whatever constraints it's
  given, so the live drag's `liveWidth` state kept updating correctly (the
  gesture wasn't literally broken) but the card's actual on-screen width was
  pinned at exactly 50% no matter how far past that the finger dragged; only
  on release did `settleWidth()` read the (correctly, silently, uncapped)
  tracked state and snap straight to full width — reading as an unresponsive,
  discontinuous jump rather than a smooth resize. Fixed by dropping
  `Modifier.weight(1f)` for both cards in a `Pair` row in favour of each
  card's own unconstrained `.width(liveWidth.dp)` — an un-weighted `Row` gives
  each child its own requested size instead of an equal fixed share, so a
  growing card now smoothly pushes its (un-shrinking) neighbour along via
  `Arrangement.spacedBy`'s sequential placement, tracking the finger in real
  time; the commit-and-repack behaviour on release is unchanged. Applies to
  real hosted widgets too, sharing the same `Pair`-row code path. (2) **"the
  glance movement handle should use the same handle type and position as Quick
  Panel's (already good)"** — `WidgetEditOverlay`'s drag handle used to share a
  cramped top-left corner `Row` with the edit/remove/unstack action pills
  (`SpaceBetween`); it's now a self-positioned `BoxScope.DragHandlePill`
  (`.align(Alignment.TopCenter).offset(y = -5.dp)`, 22×12dp grip-dot pill) —
  same shape, size, and border-straddling position as
  `QuickPanelOverlay.kt`'s `QuickPanelMoveHandle`, byte-for-byte matched per
  explicit request rather than just "similar." The action pills now sit alone
  in their own top-right row. Build + full unit test suite green; installed on
  the physical device, launched with no crash in `adb logcat` — the actual
  smoothness/positioning still needs the user's own on-device confirmation
  (this is exactly the kind of live-drag feel that's hard to fully verify
  without a real finger).
- **`main` — resize/reorder follow-up: seven on-device-reported fixes to the
  Quick Panel/glance handle work below.** Direct same-day follow-up after the
  user tried the feature on their physical device. Reported, and fixed:
  (1) **glance width-handle "not working properly" + handles sitting inside the
  card instead of at the border** — root-caused as the same issue: Part C's
  restyle had enlarged every `ResizeHandle`'s touch target to a flat `maxOf(dim,
  40dp)` on its thin axis (a 4dp-thick bar got a 40dp hit box) while ALSO moving
  from inward `padding` to (in this same follow-up) an outward border offset —
  combined, the oversized hit box reached well into a paired half-width
  neighbour's own content/bounds, competing for the touch. Fixed by switching to
  an *additive* `dimension + 16.dp` hit enlargement (not a flat 40dp minimum)
  plus a modest 4dp outward offset (not 8dp inward) — comfortably bigger than
  the visible bar without reaching into a neighbour. (2) **corner handle
  "slightly bigger"** — `CornerArcHandle`'s visual arc grew 18dp→24dp, stroke
  2.5dp→3dp, hit box 40dp→44dp. (3) **the move handle "should visually look
  different, otherwise it looks like a resize handle"** (both surfaces) — was a
  real design gap: the move handle and the resize bars were both plain thin
  straight bars, differing only by position. Both `feed/WidgetSlot.kt`'s
  `DragHandlePill` and `QuickPanelOverlay.kt`'s `QuickPanelMoveHandle` now
  render a small 3×2 grip-dot pattern (`GripDots`, drawn with `Canvas`/
  `drawCircle`) inside a pill instead of a straight bar — a different *shape*,
  not just a different colour. (4) **vertical resize for the built-in glance
  cards** (weather/agenda/now-playing — user: "if I have a big set of
  appointments") — `WidgetEditOverlay`'s `resizableHeight = false` restriction
  for built-ins was lifted (now defaults `true`, matching real hosted widgets);
  `BuiltinCardView` gained a real `heightDp`/`defaultHeightDp` (three new
  per-card-type starting-height constants, since a built-in has no provider to
  size from the way a real widget does) and switched its outer sizing from an
  unbounded-parent-incompatible `heightIn(min=)` to a bounded `.height()`,
  matching `WidgetView`'s own established pattern exactly; `AccentCard`
  (`FeedPage.kt`, shared by all three built-in cards) gained an optional
  `modifier` param + centred content alignment so a taller card's accent fill
  actually covers the resized area instead of leaving blank space below a
  natural-height card. **Explicitly out of scope, noted for the user**: making
  `AgendaCard` show *more* appointments when taller — `CalendarFace`/
  `queryUpcomingEvents` (`:feature:livetiles`) are hardcoded to the next 2
  events and also back the Start-screen calendar live tile, so widening that
  shape is a real, separate follow-up, not attempted here to avoid an
  unreviewed change to an already-shipped live tile. (5) **Quick Panel: a
  separate "done" button at the edit icon's position while editing** — was
  already the same tap target/position, but only recoloured the pencil icon;
  now swaps to the existing "check" glyph (`TileIcons`) so "tap here to finish"
  reads as a distinct action, not just a tint change. (6) **Quick Panel handle
  position** — user confirmed already correct, no change needed there.
  (7) **vertical/horizontal-resizable sliders (brightness/ring/media)** —
  explicitly deferred again, unchanged from the original plan's scoping
  (`QuickPanelSliders` are still three separate fixed-orientation Material3
  `Slider` rows below the tile grid); genuinely new, larger work (no vertical-
  slider precedent anywhere in this codebase — would need the Compose rotated-
  slider trick, plus folding sliders into the same order/size grid system as
  the toggle tiles) — flagged to the user as a distinct next step rather than
  attempted in this same pass. Build + full unit test suite green; installed on
  the physical device, launched without crash (confirmed via `adb logcat`), but
  the specific gesture fixes (handle position/hit-testing, height-resize visual
  result) are **not yet visually re-confirmed on-device** — the user had asked
  to check manually rather than continue iterating via ADB-synthesized swipes/
  screenshots this session.
- **`main` — Quick Panel tiles and glance cards get One-UI-inspired resize +
  reorder, via a single global edit toggle.** New ask, not in the WP prototype/
  spec — user drew an explicit parallel to One UI's resizable quick-settings
  tiles and orientation-flexible sliders (sliders themselves stayed out of scope
  this session — separate future work). Planned in Plan Mode after two rounds of
  code-level research + a design pass; visual language (thin bars for move/
  height/width, a quarter-circle arc for the corner both-axes handle, no per-tile
  labels) was iterated live with the user via the visualize tool before
  implementation, including one correction ("it is round not a line in corner")
  and one proportions fix ("handle width is just like horizontal and vertical
  handle. it is shown thin"). Three parts:
  **(A) Quick Panel** (`QuickPanelOverlay.kt`) — toggle tiles resize square↔wide
  and drag-reorder via a new header "edit" toggle (new pencil glyph in
  `TileIcons`) instead of per-tile long-press; every tile shows its handles at
  once when editing. `QuickPanelTileSpec` gained a stable `id` (independent of a
  tile's conditional presence, e.g. "allow access" only exists pre-grant). New
  `QuickPanelLayout.kt`: pure, unit-tested `applyQuickPanelOrder`/
  `reorderQuickPanelTiles`/`settleQuickPanelTileSize`/`packQuickPanelRows`/
  `encode·decodeQuickPanelSizes`, mirroring `feed/WidgetSlot.kt`'s
  `reorderWidgets`/`packWidgetRows` shape; a local `QuickPanelTileSize` enum
  (`SQUARE`/`WIDE`) deliberately doesn't reuse Start's `core/data/TileSize` (an
  11-preset, Room-coupled, two-axis enum — massive overkill for a one-row-tall,
  two-state panel tile). Height/corner handles were deliberately dropped for
  Quick Panel specifically: its tiles are laid out in `Row`s with forced
  `aspectRatio`, so height is derived from width, not an independent draggable
  axis — only move (top) + width (right edge) handles apply. Persisted via two
  new `LauncherSettings` fields (`quickPanelTileOrder`, `quickPanelTileSizes`),
  following the existing `edgeStripApps` pipe-joined `List<String>` codec idiom.
  Edit-mode state is local `remember` (not a `StartViewModel` `StateFlow` like
  Start's own `editMode`) since it only affects rendering inside the panel
  composable, which fully unmounts on close.
  **(B) Shared handle restyle** (`feed/WidgetSlot.kt`) — the existing generic
  `ResizeHandle`/`DragHandlePill` (used by the feed's real hosted Android
  widgets) were restyled to the approved thin-bar design (replacing a "≡" text
  pill and a rounded-square/dot corner handle) — a new `CornerArcHandle` draws
  the corner as a `Canvas`-drawn quarter-circle stroke arc instead. Deliberately
  upgrades already-shipped hosted-widget resize/move handles too, since they're
  small, self-contained, provider-agnostic composables reused by (C) below — one
  visual language across the whole app instead of two. Every handle's real
  `pointerInput` hit area stays padded to a comfortable ≥40dp regardless of how
  thin the visible bar/arc is, so the touch target didn't shrink along with the
  visuals.
  **(C) Glance page built-in cards** (`WeatherCard`/`AgendaCard`/`NowPlayingCard`,
  `feed/FeedPage.kt`) — folded into the feed's *existing* hosted-widget sizing/
  packing/persistence/edit-overlay system (`feed/WidgetSlot.kt`,
  `feed/WidgetStore.kt`) rather than a parallel one, via three reserved negative
  sentinel `widgetId`s (`BUILTIN_WEATHER_WIDGET_ID` -1 / `BUILTIN_AGENDA_WIDGET_ID`
  -2 / `BUILTIN_NOWPLAYING_WIDGET_ID` -3, `WidgetStore.kt`) — nothing in
  `WidgetCodec`/`packWidgetRows`/`reorderWidgets`/persistence actually requires a
  `widgetId` to resolve to a real `AppWidgetHost` widget, only to be a stable
  unique `Int`, so reuse needed zero schema changes and no duplicated packing/
  reorder logic. `WidgetStore.seedBuiltinsIfAbsent()` (pure core factored out as
  `seedMissingBuiltinWidgets`, unit-tested) is a one-time migration inserting any
  missing built-in ahead of existing hosted widgets, preserving an upgrading
  install's current visual order. New `BuiltinCardView` mirrors `WidgetView`'s
  shape minus everything `AppWidgetHost`-specific (no real provider to resolve,
  so `WidgetEditOverlay`'s `info` param is now nullable, gating only the
  "edit"/reconfigure pill and the width-drag provider-minimum floor) — built-ins
  never join a stack (new `dragged.widgetId < 0 || target.widgetId < 0 -> false`
  merge-candidate guard in `WidgetSection`) and never resize height (new
  `WidgetEditOverlay` params `resizableHeight`/`removable`, both false for a
  built-in — fixed content-sized height, and reorderable/resizable but never
  removable). The **global edit toggle also replaces hosted widgets' old
  per-card "edit" tap-in pill** (`WidgetEditPill`, deleted — dead code once every
  card is globally driven) — one `editMode`/`onEditModeChange` pair, threaded
  from a new "edit"/"done" action in `WidgetSection`'s own header (`SectionHeader`
  gained an optional `secondaryActionText`/`onSecondaryAction`), now drives every
  card (built-in and real) simultaneously — the "single button, no per-tile
  entry point" design applies to the whole glance section, not just the three
  new cards. Now-playing's card keeps its reserved slot in the *persisted* order
  even while nothing's playing — only the render pass filters the sentinel out
  when `nowPlaying == null`, so it reappears in the same relative position once
  playback resumes rather than losing its place; an orphaned half-width neighbor
  just gets its own solo row for that pass, reusing `packWidgetRows`'s existing
  orphan handling. `WeatherCard`/`AgendaCard`/`NowPlayingCard` widened from
  `private` to `internal` so `WidgetSlot.kt` can render them.
  Build + full unit test suite green throughout (new `QuickPanelLayoutTest.kt`;
  `WidgetSlotTest.kt`/`SettingsCodecTest.kt` extended, including sentinel-id
  packing/reordering cases); installed on the physical device with no crash —
  Start screen (icons mode, live weather/music/calendar tiles) verified working
  post-install, but swiping to the glance/feed page to visually confirm the new
  edit-mode UI there wasn't completed this session (adb-synthesized swipes
  weren't registering as a page change — a known class of issue in this
  codebase's own history with ADB-driven drag gestures near screen edges/on the
  pager axis; needs a real finger or further investigation, not yet a confirmed
  app bug). **Manual on-device verification of the actual resize/reorder/handle
  gestures is still pending** — build/tests passing is not itself proof the
  gestures feel right; treat this entry as implementation-complete but
  gesture-unverified until confirmed by hand.
- **`main` — app list didn't pick up the wallpaper-derived accent colour.** User-reported: "when
  accent color is picked up from wallpaper same is not applied to app list screen." Root cause:
  `StartScreen.kt`'s `CompositionLocalProvider` fed `LocalAccent` (consumed by the app list's section
  headers, letter headers, and jump grid for their accent tint — `AppListScreen.kt`'s
  `LocalAccent.current`) the plain global `accent` unconditionally, never the `wallpaperAccent`
  computed a few lines above for `TileColorSource.WALLPAPER_ACCENT` — so switching tile colour source
  to "wallpaper" recoloured Start's own tiles (which read `wallpaperAccent ?: accent` directly) but
  left the app list (and any other `LocalAccent` consumer) on the old accent. One-line fix:
  `LocalAccent provides (wallpaperAccent ?: accent)`, matching the same fallback tiles already use.
  Build + full unit test suite green; installed on the user's physical device and confirmed the app
  list's letters/headers now pick up the same wallpaper-derived tan/gold accent as Start. **Same-day
  follow-up, user-spotted while verifying on-device**: with that light wallpaper accent now correctly
  reaching the app list's jump grid (`AppListScreen.kt`'s `JumpGrid`), its "present" letter tiles were
  still hardcoded to `Color.White` text — fine against the old fixed dark-blue accent, unreadable
  against a light accent colour. Fixed the same way `QuickPanelOverlay.kt`/`FeedPage.kt` already
  pick text colour for an arbitrary accent-filled surface: `Glass.faceTextColor(useDarkText =
  isLightBackground(accent))` instead of a fixed white. Build + tests green; installed on-device.
- **`android-home-style` branch — notification tile content was top-aligned instead of centred.**
  Direct same-day follow-up, user-reported: "though full space is utilised now displayed on top. top
  aligned. it should be centrally aligned." The previous session's fix made bigger notification tiles
  actually use their real height, but several no-picture layouts (`NotificationFaceContentLarge`/
  `XLarge`/`TallMedium`, `feature/livetiles/ConversationTile.kt`) anchored their header+snippet block
  to the top via a trailing `Spacer(Modifier.weight(1f))`, so a short snippet on a tall tile left
  visible empty space below the text instead of centering it; `NotificationFaceContentWide` (now also
  serving `WIDE_MEDIUM`) had the same problem via a fixed `top=28.dp` padding. Fixed by removing the
  trailing spacers and switching to `Arrangement.Center` for the no-picture case (a picture's own
  `weight(1f)` already fills all remaining space regardless of arrangement, so picture-present
  behaviour is unaffected); `Wide` swapped its asymmetric top/bottom padding for symmetric padding +
  `Center`. `Banner`/`WideSmall`/`Medium` were already correctly centred and needed no change. See
  DECISIONS "Notification tile content was top-aligned instead of centred...". Build + full unit test
  suite green; installed on both the emulator and the physical device — same caveat as the prior
  session, no real pending notification was available in the sandbox to visually confirm centring.
- **`android-home-style` branch — non-standard notification tile sizes now use their full available
  space.** User-requested: mail/messages/generic-notification live tiles at sizes other than MEDIUM/
  WIDE/LARGE (the 6 drag-resize-only presets `WIDE_SMALL`/`WIDE_MEDIUM`/`TALL_MEDIUM`/`XLARGE`/
  `BANNER`, plus TALL/COLUMN already handled) all silently fell into `NotificationFaceContent`'s
  `else` catch-all (`feature/livetiles/ConversationTile.kt`), rendering the same fixed cramped
  MEDIUM-sized text regardless of how much bigger/differently-shaped the actual tile was — e.g.
  `XLARGE` (4×4, the biggest tile) showed identical text to `MEDIUM` (2×2). Gave every size its own
  tuned branch: `WIDE_MEDIUM` reuses `WIDE`'s layout (same shape, narrower); new
  `NotificationFaceContentTallMedium`/`Banner`/`WideSmall`/`XLarge` composables scale avatar size,
  font size, and snippet `maxLines` to each shape (up to 18 lines on `XLARGE` vs `LARGE`'s 10; a
  combined "sender: snippet" single line on the too-small-for-two-lines `WIDE_SMALL`). Both
  `ConversationTileFace` (mail/messages) and `NotificationTileFace` (any other app) share this one
  dispatcher, so the fix covers every live notification tile at once. `SMALL` was confirmed to never
  reach this code at all (`LiveFace.forIconKey` returns `null` for `TileSize.SMALL`), so it needed no
  branch. See DECISIONS "Non-standard notification tile sizes now use their full available space."
  Build + full unit test suite green; installed on both the emulator and the physical device — no
  real pending notification was available in the sandbox to resize through and visually verify each
  new size, so this is a code-review-level check against this file's own already-verified MEDIUM/
  WIDE/LARGE patterns, not an on-device visual pass.
- **`android-home-style` branch — real "square" icon shape added; fixed a regression the previous
  masking fix introduced in "original."** Same-day follow-up, user-requested: "last shape is square
  but showing as original... also need option for original icon." Added a genuine 5th `IconShape.
  SQUARE` (`core/data/settings/LauncherSettings.kt`) mapping to `RectangleShape`, keeping `ORIGINAL`
  as its own distinct 5th option — the Personalize swatch row (both preview as a plain rectangle)
  distinguishes them by fill: `SQUARE` solid/accent-filled, `ORIGINAL` outline-only/unfilled. **Caught
  a real regression while verifying "original" on-device**: the prior session's adaptive-icon masking
  fix (below) had made *every* consumer use the raw, un-OS-masked bitmap, including the `ORIGINAL`/
  `HomeStyle.TILES` branch — so "original" no longer showed each icon's true device shape. Fixed by
  giving `MaskableIcon`/`MaskableAppIcon` two bitmaps (`bitmap` = OS-accurate, for ORIGINAL/TILES and
  legacy icons; `unmaskedBitmap` = raw layer composite, only for our own shape-clip branch). See
  DECISIONS "Real 'square' option added; fixed a regression...". Verified on an emulator: all 5 shapes
  (circle/squircle/rounded/square/original) render distinctly correct; original restores true device
  icon appearance. Build + tests green; installed on both the emulator and the physical device.
- **`android-home-style` branch — icon shape row was unlabeled + adaptive icons weren't actually
  masked to the chosen shape.** User-reported with screenshots: home style "icons," icon shape set to
  what looked like "square," but icons kept their native app shapes (WhatsApp circle, Maps teardrop).
  Two bugs, one UX and one real: (1) `IconShape`'s 4th/last value is `ORIGINAL` (deliberately
  unmasked/native-shape), not "square" — no such value exists — but the Personalize swatch row had
  **no text labels**, and `ORIGINAL`'s swatch previews as a flat rectangle, reading exactly like
  "pick this for square." Fixed by labeling each swatch (`circle`/`squircle`/`rounded`/`original`).
  (2) Verifying the fix on-device surfaced a real masking bug: selecting an actual shape (e.g.
  squircle) still rendered adaptive icons fully circular, because `IconCellView.kt`
  (`:feature:start`) and its duplicate `AppListIcon.kt` (`:feature:applist`) called
  `drawable.toBitmap()` directly on the `AdaptiveIconDrawable`, which always clips itself to the OS's
  own device-wide icon mask (a circle on stock AOSP) before our own `IconShape` clip ever runs — so
  re-clipping to a squircle just trimmed an already-circular bitmap. Fixed with the standard
  adaptive-icon re-masking technique: new `unmaskedIconBitmap()` (duplicated in both files) draws the
  icon's raw background/foreground layers directly with no OS mask applied, then our own shape clips
  that genuinely-square bitmap. See DECISIONS "Icon shape row was unlabeled...; adaptive-icon masking
  was silently a no-op." Verified on an emulator: labels render correctly, and selecting "squircle"
  now visibly re-masks adaptive icons (camera/contacts/files/personalize) into soft-rounded squares;
  legacy icons (Chrome/YouTube Music) unaffected, still shown on a shaped tinted plate. Build + tests
  green.
- **Post-v2.5.1 — picking "icons" in the wizard now actually shrinks the default apps to icons.**
  User-reported: picking "icons" still showed a Start screen dominated by big live tiles — 61% of
  `DefaultLayout.DEFAULT_TILES`' ~18 seeded tiles are MEDIUM/WIDE, seeded before the wizard even
  opens, and `setHomeStyle` deliberately never resizes anything (a pure renderer flag). New
  `StartViewModel.shrinkDefaultAppsToIcons()`, called only from `chooseHomeStyle(ICONS)`: resizes
  every top-level app tile with a real package down to SMALL and clears every tile's `gridSlot` so
  the grid re-flows compact instead of leaving holes from STICKY's already-anchored larger
  footprints. `liveOnly` tiles (clock/weather/calendar/personalize) and folders are left untouched.
  Scoped to the one-shot wizard only — a later Personalize toggle is completely unaffected, so it can
  never clobber a customized layout. Verified end-to-end on a fresh emulator install: mostly icons,
  clock/weather stayed live, and — a nice emergent result from composing with the earlier "live icons
  at 1×1" fix, not separately coded — calendar (whose role resolved to a real app on that emulator)
  automatically became a compact live "day of month" mini tile. See DECISIONS "Picking 'icons' in the
  wizard now actually shrinks the default apps to icons." Build + tests green.
- **Post-v2.5.1 — closed folder's mini-grid shows the real app icon in ICONS mode too.** User-reported
  with a real-launcher screenshot: a folder's default apps (contacts/mail/messages) showed the
  generic WP glyph in the closed mini-grid instead of each app's real icon — `FolderChildIcon` had
  never picked up the earlier "icon mode shows the real app icon" fix, since it lives on a separate
  code path (`FolderTileContent`'s mini-grid, not the top-level `IconCellView`). Threaded a
  `homeStyle: HomeStyle = HomeStyle.TILES` param down `TileView` → `FolderTileContent` →
  `FolderChildIcon`; ICONS mode now prefers the real icon whenever the child has a real package,
  matching `IconCellView`'s own rule, while TILES mode's WP-authentic glyph-first look is untouched.
  See DECISIONS "Closed folder's mini-grid shows the real app icon in ICONS mode too." Build + tests
  green. **Two same-day follow-ups on the same screenshot thread**: (1) each mini-grid cell's tinted
  background plate (`FolderTileContent`'s `cellFill`) is now skipped entirely in ICONS mode too
  ("only icon should be shown - dont show inside square") — TILES mode's tinted-square look is
  unchanged, and `IconFolderCell` never had a plate to begin with; (2) the mini-grid icon itself grew
  from 18dp to 26dp in ICONS mode to fill the space the plate used to occupy ("icon size should be
  bigger... as there is no square around") — TILES mode keeps 18dp. See DECISIONS' two follow-up
  entries. Build + tests green.
- **Post-v2.5.1 — first-run home-style (tiles vs icons) choice wizard, real live preview.**
  User-requested, scoped down via `AskUserQuestion` to a single choice screen (no bundled
  restore-backup step, no multi-step flow) — see DECISIONS "First-run home-style (tiles vs icons)
  choice wizard, with a real live preview". Shown once, ever, per device: on a fresh install, and
  once for an existing install upgrading to the version that introduced `HomeStyle` at all, since the
  new one-shot flag (`HomeStyleWizardPrefs`, `tileshell.prefs`, following the exact shape of
  `FirstRunHintPrefs`/`SettingsAppMigration`) is unset in both cases — no versionCode check needed.
  `StartViewModel` gained a `homeStyleWizardOpen` sheet-gate StateFlow (same shape as `aboutOpen`
  etc.), checked in `init{}`, wired into `goHome()`'s close-every-sheet chain. The two option cards in
  new `HomeStyleWizardScreen` (`:feature:start`) are a **real live preview**, not a drawn mockup — per
  explicit user choice, built from fabricated sample `TileModel.App`s rendered through the actual
  `TileView`/`IconCellView` composables (`TileView` widened private→internal for this), restricted to
  iconKeys with zero `LiveFace` mapping so a blank/fake package always takes the safe static-glyph
  path. Drawn last in the overlay stack, suppressing the existing `FirstRunHint` while open so a fresh
  install never sees both at once. Build + tests green; installed on the physical device (no crash in
  logcat), full on-screen verification pending since the device's lock screen blocked a screenshot
  check this session.
- **Post-v2.5.1 — weather/calendar/clock icons stay live at 1×1 in ICONS mode, rendered exactly like
  a tile-mode SMALL tile.** User-requested, a real Android launcher's dynamic calendar/weather icons
  were the explicit precedent — see DECISIONS "Weather/calendar/clock icons stay live at 1×1 in ICONS
  mode — rendered exactly like a tile-mode SMALL tile" for the two-round on-device correction trail
  (a smaller purpose-built first pass was tried and replaced after user feedback). `IconCellView`
  (`:feature:start`) branches on `tile.iconKey` in place of always calling the generic masked icon:
  weather/calendar/clock render as a genuine `accent`-filled, rounded mini tile (new `LiveIconTile`)
  filling the *entire* cell — no label underneath, matching tile mode's own SMALL tile exactly —
  holding the real `WeatherSmallFace`/`CalendarSmallFace`/`ClockSmallFace` composables (`:feature:
  livetiles`) verbatim, same data plumbing and font sizes tile mode already uses. Every other app
  still falls back to the ordinary icon+label ICONS-mode layout at 1×1. `IconCellView` gained an
  `accent: Color` param (wired from the same `tileAccent` already computed for `TileView`) alongside
  `liveActive: Boolean`. Build + tests green.
- **Post-v2.5.1 — icon shape masking extended to the App List.** User-requested: the `IconShape`
  setting (circle/squircle/rounded/original) only masked Start-screen icons (ICONS home style), not
  the App List. `:feature:applist` can't depend on `:feature:start` (dependency graph runs the other
  way), so rather than giving `:core:design` a dependency on `:core:data` to share code (reversing an
  earlier deliberate decision), the masking logic is duplicated in a new `AppListIcon.kt` — gated on
  `homeStyle == HomeStyle.ICONS`, plain unmasked in TILES mode. `AppListViewModel` gained a
  `settings: StateFlow<LauncherSettings>` (mirrors `StartViewModel`). **Caught a real perf bug before
  shipping**: the first pass's plate-colour scan (per-pixel, 96×96 bitmap) ran synchronously on the
  main thread per row — fine on Start's couple-dozen on-screen tiles, not fine on the App List's
  `LazyColumn` of potentially hundreds of apps. Fixed by computing it once in the background icon-load
  coroutine and caching it, never touching the UI thread. Build + tests green.
- **Post-v2.5.1 — widget stacks: any stackable size + explicit "show as stack"/"show as folder"
  toggle.** Direct follow-up on the icons-mode arc, user-requested — see DECISIONS "Widget stacks:
  any stackable size, explicit 'show as stack'/'show as folder' toggle" for the full mechanism.
  `TileSize.stackable` widens stack eligibility from "uniform WIDE or LARGE" to every size except the
  four smallest/thinnest (SMALL/WIDE_SMALL/TALL/COLUMN). Since MEDIUM (the default pinned size) is now
  stackable, `TileModel.Folder.isStack` could no longer stay purely derived from children uniformity
  (an ordinary never-customized folder would auto-become a stack) — `FolderEntity` gained a real
  persisted `showAsStack: Boolean` (schema v6→v7 migration, backfilled `true` for any folder that's
  currently a uniform WIDE/LARGE stack), with `isStack = showAsStack && stackSize != null`. The
  folder-overlay's two fixed "make stack · wide"/"make stack · large" action tiles are now one
  contextual toggle ("show as stack" / "show as folder"), applying identically in TILES and ICONS home
  style. Drag-merge (the default folder-creation gesture) deliberately stays LARGE-only/unchanged, so
  merging two ordinary MEDIUM tiles still forms a plain folder, not a stack. Build + full unit test
  suite green; installed on the physical device over its existing v6 database — migration verified
  clean against real, non-empty data. **Three same-day on-device refinements** (see DECISIONS "Widget
  stacks: three on-device refinements"): `TileSize.stackable` tightened to `cols > 1 && rows > 1`
  (also excludes `BANNER` now, not just the original four); a widget stack's corner controls are now
  identical to a plain folder's (resize icon + colour dot always shown, `StackEditControls` deleted;
  dragging a stack's corner resizes the whole thing via a new `onResizeStack` → `convertFolderToStack`,
  homogenizing every member); and the "show as stack"/"show as folder" toggle moved from a standalone
  action tile next to the expanded folder's children into the per-tile colour picker sheet
  (`TileColorPicker` gained `stackToggleLabel`/`onToggleStack`), with the whole `FolderAction`/
  `FolderActionTile`/`expandedFolderActions` mechanism deleted. Build + tests green.
- **Post-v2.5.1 — Android-style icons home style (`android-home-style` branch, 5-stage arc, not yet
  merged to main).** New user ask, not in the WP prototype/spec: let someone who doesn't want the
  Windows Phone interface turn TileShell into a normal Android-style launcher — shaped app icons,
  folders, free placement — while keeping live tiles and widget stacks on the same screen. Full
  design and rationale in DECISIONS.md ("Android-style icons home style" and its five supporting
  entries); summarized here. New `LauncherSettings.homeStyle: HomeStyle { TILES, ICONS }` is the only
  new top-level flag — layout, persistence, gestures, folders, the app drawer and backup are all
  shared unmodified between the two styles. Icon vs. live tile is derived purely from a tile's own
  `size`: SMALL renders as a shaped icon (`IconCellView`/`IconFolderCell`, new in `:feature:start`);
  MEDIUM+ (live tiles, folders, widget stacks) renders exactly as in TILES mode with zero new code,
  since the whole mixed-content mechanism is one condition at the single `TileView` call site.
  Growing/shrinking a tile across the SMALL boundary is therefore the icon↔live-tile conversion
  gesture — which is why this arc also shipped **gesture-based drag resize** and **eleven total
  `TileSize` presets** (seven drag-only: `WIDE_SMALL`/`TALL`/`WIDE_MEDIUM`/`TALL_MEDIUM`/`XLARGE`/
  `BANNER`/`COLUMN`; the tap-cycle stays on the original four). A new **`FREE` tile arrangement
  mode** (alongside `DENSE`/`STICKY`) is the placement engine ICONS mode defaults to — nothing moves
  unless the user moves it; dropping onto an occupied cell swaps the two tiles rather than pushing
  anything down — and does not reverse `STICKY`'s own "never leave a fully empty row" invariant,
  which stays exactly as it was. Icon masking (`IconShape`: circle/squircle/rounded/original) uses a
  real superellipse (`core/design/Squircle.kt`), not a `RoundedCornerShape` approximation, with a
  genuine adaptive-icon vs. legacy-icon rendering split. Verified on both an emulator (home-style/
  icon-shape rows, real device icons rendering unfilled with wallpaper showing through, and — the
  load-bearing behaviour — a SMALL icon correctly converting to a filled live tile when grown past
  SMALL, persisted after exiting edit mode) and a physical device (Samsung SM-S938B; fresh install,
  edit mode, resize handles and Personalize all confirmed working). **Three on-device follow-up
  fixes after physical-device testing** (see DECISIONS "Icons-mode resize: three on-device fixes
  after real-hardware testing"): (1) the resize gesture — which had grown a two-finger-stretch
  alternative alongside the corner-drag during on-device gesture debugging — was simplified back to
  **corner-drag only** ("corner stetch work well," the two-finger path added nothing); (2) a folder's
  **closed mini-grid children now always render `IconShape.ORIGINAL`**, never the ambient icon shape,
  fixing a "square border around icon in collapsed folder" report traced to a legacy-icon colour
  plate that reads as clutter at 18dp (top-level icons and expanded children are unaffected); (3) the
  two newest presets, **`BANNER` (4×1) and `COLUMN` (1×4), are reachable by drag from both app tiles
  and folder children** — folder children previously had no drag-resize at all
  (`resizeHandlesEnabled` was gated off for them), now removed in favour of a new
  `resizeFolderChildTo` (ViewModel/repository) direct-set write path sharing the existing tap cycle's
  stack-collapse/-promote bookkeeping. Build + full unit test suite green throughout every stage and
  every follow-up fix; new tests: `ResizeSnapTest`, `SquircleTest`, `IconCellShapeTest`, plus
  `GridPackerTest` and `SettingsCodecTest` extensions. **Not yet merged to `main`** — this status
  entry documents the branch's state for continuity, not a shipped release.
- **`android-home-style` branch — narrow live tiles (TALL/COLUMN, 1 column wide) show their data
  stacked vertically instead of clipping.** Direct on-device follow-up, user-reported: drag-resizing
  a clock/weather tile down to 1 column wide (`TALL`/`COLUMN`) clipped their text, since
  `ClockFront`/`WeatherFront`/`CalendarDateColumn`/the shared `ConversationCountFace`/
  `NotificationFaceContent` (mail/messages/generic-notification tiles) only ever branched font size
  on height, never width — only true `SMALL` short-circuited to a compact face. New
  `TileSize.narrowLive` (`cols == 1 && this != SMALL`) is checked inside each face composable (not
  routed to the `SMALL` path — the user wants the full data, just reflowed): centered text,
  width-safe font sizes reused from the existing `*SmallFace` composables, 3-letter weekday/month
  abbreviations, ellipsis safety nets, and `Arrangement.SpaceEvenly` (replacing `Center` + manual
  `Spacer`s) so the lines spread across whatever height the tile has — `TALL`'s 2 rows or `COLUMN`'s
  4 — instead of bunching in the middle. All changes are additive; MEDIUM/WIDE/LARGE rendering is
  unchanged. See DECISIONS "Narrow live tiles (TALL/COLUMN, 1 column wide) show their data stacked
  vertically." Verified on an emulator: drag-resized a weather tile and a clock tile to COLUMN,
  both show every field fully readable and evenly spaced, in and out of edit mode. Build + tests
  green.
- **`android-home-style` branch — tile colour source gains a "wallpaper" option, matching the feed/
  Quick Panel's own wallpaper-derived accent.** User-requested, drawing an explicit parallel: "glance
  and quick settings use their background and gadget/tile from accent picked up from wallpaper.
  similarly keep another color option for tiles to pickup from wallpaper, make provision in
  personalisation with added color tile." `TileColorSource` (`core/data/settings/LauncherSettings.kt`)
  gained `WALLPAPER_ACCENT` alongside `GLOBAL_ACCENT`/`APP_ICON` (codec round-trips it for free by
  name, no migration). Reuses the feed page's existing `rememberFeedPalette` (already called
  cross-package by `QuickPanelOverlay.kt`, so no new dependency) — computed once in `StartScreen.kt`,
  gated by the same `noWallpaper` fallback-to-accent guard the feed/Quick Panel use (`Wallpapers.
  forId("none")` otherwise falls back to the bundled Aurora gradient, which would wrongly tint tiles
  when no wallpaper is actually set), and threaded into the existing per-tile colour priority chain
  (`tileOverride → iconColor → wallpaperAccent → accent`) at `StartPage`'s `tileAccent` and
  `FolderTileContent`'s per-child `cellBg` — `StackTileContent` needed no new param since its own
  fallback chain already ends at the already-wallpaper-aware `accent`. Personalize's "tile color
  source" row gained a third pill with a live swatch dot sampled from the wallpaper (the "added color
  tile"), filling the whole pill when selected like "accent" already does. See DECISIONS "Tile colour
  source: 'wallpaper' option, tiles read the same accent as the feed/Quick Panel." Verified on an
  emulator (via `uiautomator dump` for exact tap coordinates): swatch/tiles show the plain accent with
  no wallpaper set, and all switch together to a picked stock gradient's sampled colour once selected.
  Build + tests green.
- **`android-home-style` branch — tile colour source row: fixed a real bug where the "wallpaper" cell
  wrapped its label vertically, one letter per line.** User-reported with a screenshot. The row was a
  bespoke same-line label+3-pills layout, different from every other selector on this sheet (home
  style, arrangement, wallpaper type) — once "wallpaper" grew a leading swatch dot, its unweighted
  `Text` no longer reliably had enough leftover width and wrapped character-by-character instead of
  overflowing, reading as a tall vertical strip. Rebuilt to match the shared `SettingGroup` + `SegCell`
  convention every other selector already uses (label above, bordered `Row` of equal-`weight(1f)`
  cells below); `SegCell` gained an optional `swatch: Color?` param (the wallpaper preview dot) plus
  an explicit `maxLines = 1` backstop. See DECISIONS "Tile colour source row: real bug — 'wallpaper'
  pill wrapped its label vertically, one letter per line." Verified on an emulator: three equal cells,
  no wrapping in either state. Build + tests green.
- **`android-home-style` branch — the guide and about sheets now describe home style, icon shapes,
  and the drag-resize tile sizes.** User asked directly whether these had been documented — they
  hadn't. `PersonalizeGuideSheet.kt` ("how to personalize") gained a new "home style" `FeatureGroup`
  (with a matching visual: a plain tile swatch next to the four `IconShape` outlines, reusing
  `SquircleShape` from `:core:design`) covering the first-run wizard, the tiles↔icons switch, icon
  shapes, the icon↔live-tile size-boundary conversion, and icons mode's "free" arrangement default;
  "organizing tiles" gained the drag-corner/11-size detail. `AboutSheet.kt`'s "start screen" group got
  the same content in its plain-text convention, plus a "sticky/free/dense" arrangement bullet (a
  pre-existing, also-undocumented setting). Both sheets' duplicate one-line subject summaries (the
  guide's own header, and a second copy in `PersonalizeSheet.kt`'s "how to personalize" nav-row
  subtitle) were updated to mention "home style" too. See DECISIONS "Guide and about sheets never
  mentioned home style, icon shapes, or the drag-resize tile sizes." Verified on an emulator: both new
  sections render correctly (visual + all bullets). Build + tests green.
- **`android-home-style` branch — guide/about docs still described the old "make stack ·
  wide/large" widget-stack mechanism.** Direct follow-up, user-flagged: the "show as stack"/"show as
  folder" toggle moved into the per-tile colour picker sheet, and stack eligibility widened from
  "uniform WIDE or LARGE" to any `TileSize.stackable` size (all but five 1-dimensional presets) —
  neither doc had been updated for that rework. Rewrote `PersonalizeGuideSheet.kt`'s "organizing
  tiles" and `AboutSheet.kt`'s "widget stacks" groups: merging two large tiles still forms a stack
  directly, but any folder with 2+ children at a stackable size can now become one via the colour
  picker's toggle; named exactly which five presets are excluded; added the drag-corner-homogenizes-
  every-member detail; removed the stale "wide ↔ large"/"back to folder" text (that whole mechanism,
  `StackEditControls`, was deleted in an earlier session). See DECISIONS "Guide and about sheets
  still described the old 'make stack · wide/large' widget-stack mechanism." Verified on an emulator.
  Build + tests green.
- **Post-v2.5.0 — feed widget stacks: four fixes from on-device testing.** User-reported after real
  hardware use as two symptoms ("stack position can't be changed", "another widget can not be placed
  next to the stack"), which were four separate defects — see DECISIONS "Feed widget stacks — four
  fixes from on-device testing". (1) **The drag handle was hidden under the action pills**: the
  overlay aligned the handle `TopStart` and the actions `TopEnd` as independent Box children with
  nothing reserving space between them, so once a stack added a third pill ("unstack") on top of
  edit + remove they covered the handle outright on a narrow card and the stack literally could not
  be dragged ("no handle to move on stack"). Now one `Row(SpaceBetween)` with the actions in a
  `FlowRow`, so they wrap instead of encroaching — the same collision the old ↑/↓ reorder buttons
  had with the edit/remove pills on half-width widgets. (2) **Dragging a stack destroyed it**:
  `reorderWidgets` was block-aware but `mergeIntoStack` never was (`out.removeAt(di)` removes one
  widget), so a drop in the wide 22–78% zone ripped the anchor member out, dissolved the rest, and
  merged that member into the target; merging is inherently per-widget, so **a drag starting on a
  stacked widget now never merges, only reorders** (stack+stack stays unsupported). (3) **A widget
  dropped near a stack was absorbed instead of placed beside it**: `isInMergeZone` now takes the
  band as params and the call site tightens it to the centre third (`STACK_MERGE_ZONE_MIN/MAX`,
  0.34–0.66) when the target is already a stack — joining is the rarer intent, so it's the one that
  must be aimed at; loose-onto-loose keeps the normative 22–78% zone. Chosen over dwell-to-merge or
  capping stacks at two members (both offered; user picked the tighter zone as it adds no new
  gesture). (4) **A half-width stack hogged a whole row**: rows are now packed from **cards**
  (`WidgetCard.Solo`/`Stack` via `cardsOf`) rather than raw widgets, so a stack packs on equal
  footing with a lone widget — `WidgetRow` collapsed from three cases to two (`Single`/`Pair`) and a
  half-width stack pairs beside a half-width widget (or another half-width stack). Also fixed while
  verifying: **the card visibly resized as it rotated**, since `halfContentWidthDp`'s provider
  min-width floor was taken from whichever member was showing — `WidgetStackView` now resolves every
  member's info up front (keyed, so slots stay stable) and takes the max, also removing a duplicate
  `rememberWidgetInfo`. Build + tests green (`WidgetSlotTest` 51 cases); fixes 1/4 + width stability
  verified on an emulator at the failing geometry, 2/3 unit-tested but their gestures still need a
  real finger per the ADB drag-synthesis limit below.
- **Post-v2.5.0 — feed widget stacks: merge two hosted widgets into one swipeable card.** New ask,
  not in the WP prototype/spec — see DECISIONS "Feed widget stacks". Brings Start's own widget-stack
  *pattern* (`StackTileContent`) to the feed's real `AppWidgetHostView`s, but not its code, since three
  things differ: (1) **gesture confinement is load-bearing** — swipe-to-flip is granted only to touches
  starting in a 40dp right-edge strip (`WIDGET_STACK_EDGE_ZONE_DP`, where the position indicator sits);
  anything starting elsewhere leaves `awaitEachGesture` without consuming anything, so it reaches the
  hosted widget's own taps/scrolling/buttons exactly as on an un-stacked card (no tap-to-launch or
  long-press-to-edit competing — the existing "edit" pill covers that); (2) **hidden members need no
  keep-alive plumbing** — `AppWidgetHost.startListening()` already caches every *bound* widget's latest
  `RemoteViews` whether or not a view is inflated, so only the visible member is composed and flipping
  back shows current content; (3) **only same-width widgets may merge** (`dragged.halfWidth ==
  target.halfWidth`), mirroring Start's uniform-member-size rule — a mismatched hover is a plain
  reorder, never highlighted as mergeable. Trigger is drag-onto-centre like Start's tile merge:
  `onWidgetDragBy` tests the drop point against the target's inner 22–78% band (`isInMergeZone`, the
  same normative merge zone as the Start grid) and `onWidgetDragEnd` routes to `mergeIntoStack` vs.
  `reorderWidgets`, with an accent outline previewing the merge before release. Grouping is a new
  `stackId: Int?` on `HostedWidget` — members share the founding widget's own `widgetId` and stay
  contiguous in the persisted order, so the packer scans outward instead of re-grouping;
  **no schema migration** (`WidgetCodec` gained a 5th column, written blank when null so an un-stacked
  widget is byte-identical to an older 4-column file — verified on-device against a real pre-existing
  `feed_widget.pb`). `packWidgetRows` now returns a `WidgetRow` sealed type (`Solo`/`HalfPair`/`Stack`)
  and `reorderWidgets` is **block-aware** (a stack moves as one unit, so a reorder can't slice a group
  apart); a group that drops to one member is packed as `Solo` and `WidgetStore.remove` clears a
  stranded survivor's `stackId`, so a "stack of one" can't exist. `WidgetView`'s AndroidView hosting,
  info resolution (the ~15s OEM grace period), and edit overlay were extracted into shared pieces
  (`rememberWidgetInfo`/`WidgetHostedView`/`WidgetEditOverlay`, the last taking live sizes as
  `MutableState` so the resize handles' once-captured gesture callbacks still read current values)
  reused by both the plain card and the new `WidgetStackView`; the overlay's `extraActions` slot is how
  a stack adds "unstack". **Two real bugs found during on-device verification, both in new code:** the
  position indicator was invisible because Start's `fillMaxHeight(0.5f)` idiom resolves to nothing in
  the feed's *unbounded-height* scrolling column (fixed with an explicit `(liveHeight / 2).dp`), and it
  would have been invisible anyway on light widgets since Start's white-on-accent track vanished on
  near-white ones (track is now dark, borrowing the "edit" pill's proven backing). Verified on an
  emulator: one card sized to the tallest member, auto-rotation with the indicator thumb tracking the
  index exactly (sampled 8 frames/32s, never out of sync), overlay acting on the visible member and
  correctly omitting "edit" for a widget with no configure activity, and "unstack" dissolving the pair
  (both `stackId`s cleared, re-rendered as two rows). **Drag-to-merge and swipe-to-flip still need a
  real finger** — both `adb shell input swipe` and `input motionevent` deliver only a single 1–2px move
  to `detectDragGestures` before the gesture ends (confirmed via temporary logging, against correct
  bounds), the same ADB limitation already recorded for the feed's drag-to-reorder work; worth a
  specific look at merging two *side-by-side* half-width widgets, whose mostly-horizontal drag shares
  an axis with the Start↔feed pager. Build + tests green (`WidgetSlotTest`/`WidgetCodecTest`, 26
  new/updated cases).
- **v2.5.0 (versionCode 250) — release cut.** Rolls up everything below: the "hide status bar"
  toggle (default on, with a real display-cutout fix and an auto-rehide timer for the swipe-to-
  peek reveal), the Quick Panel redocked to the top with a device-style status header (clock/date,
  wifi/bluetooth/cellular-or-airplane, colour-coded battery fill) and a shortcuts row below it, the
  swapped two-finger gesture directions (down → Quick Panel, up → quick search, with quick search's
  box moved to the bottom), full-screen Personalize/guide/about sheets, device-status stats removed
  from the glance page entirely (superseded by the Quick Panel header), real drag sliders with a
  tap-to-mute icon for brightness/ring/media volume, the Quick Panel's wallpaper-gradient background
  now respecting the glance page's own "no background" toggle too, haptic feedback throughout Quick
  Panel/quick search/the App List long-press menu, and a new "share a photo into TileShell to set
  it as wallpaper" entry point (`ACTION_SEND image/*` on `MainActivity`, reusing the existing
  import-then-crop wallpaper flow). Signed release APK + AAB built and verified (`apksigner
  verify`/`jarsigner -verify`, real release keystore, not the debug fallback); release notes added
  to `docs/PLAY_STORE.md`. Build + tests green.
- **v2.4.0 (versionCode 240) — release cut.** Rolls up every Post-v2.3.1 change below (Quick
  Panel square-tile redesign + all its on-device refinement rounds, the personalize/settings-
  tile reorganization, the rating prompt, and the new edge-swipe gestures) into a signed release.
  Signed release APK + AAB built and verified (`apksigner verify`, real release keystore, not the
  debug fallback); release notes added to `docs/PLAY_STORE.md`. Build + tests green.
- **Post-v2.3.1 — Quick Panel: media volume moved to extreme right of row two.** Direct
  follow-up, user-requested: row two's media volume tile is now added last (after ring volume),
  so it sits at the row's extreme right. New row two: `brightness, rotation lock, screen timeout,
  ring volume, media volume`. See DECISIONS "Quick Panel: media volume moved to extreme right of
  row two". Build + tests green; installed on the physical device.
- **Post-v2.3.1 — Quick Panel: rotation lock/brightness and volume/screen-timeout swapped.**
  Direct follow-up, user-requested: row two's order (`rotation lock, brightness, screen timeout,
  media volume, ring volume`) had two adjacent pairs swapped — brightness now comes before
  rotation lock, and screen timeout now comes after media volume instead of right after
  brightness. New row two: `brightness, rotation lock, media volume, screen timeout, ring
  volume`. See DECISIONS "Quick Panel: rotation lock/brightness and volume/screen-timeout
  swapped". Build + tests green; installed on the physical device.
- **Post-v2.3.1 — Quick Panel: bluetooth accent bug fix + tile sequence reorganization.**
  User-reported: the bluetooth tile never accent-filled even when bluetooth was actually on (its
  `active` state was hardcoded `false` — a deliberate scoping choice to avoid needing the dangerous
  `BLUETOOTH_CONNECT` permission on API 31+). Fixed with `rememberBluetoothOn()`
  (`:feature:livetiles`), which reads the public, permission-free `Settings.Global.BLUETOOTH_ON` key
  and listens for the unprotected `ACTION_STATE_CHANGED` broadcast — same pattern as the existing
  airplane-mode reader — so the tile now shows real on/off state without adding any new permission;
  it still deep-links to Bluetooth settings on tap rather than toggling directly. Also reorganized
  `quickPanelTiles()`'s order per explicit request: grouped by kind (connectivity → device-mode
  toggles → adjustable levels → dnd → theme → shortcuts) instead of the reference WP photo's literal
  order, with location moved to third in the top row and dnd moved down to sit just before the
  theme tile. See DECISIONS "Quick Panel bluetooth accent bug fix + tile sequence reorganization".
  Build + tests green; installed on the physical device.
- **Post-v2.3.1 — Quick Panel landscape fix: dock to the right half.** Bug fix, user-reported: the
  Quick Panel was the one Start-launched sheet whose call site in `StartScreen.kt` never passed
  `rightHalf = isLandscape` (`QuickPanelOverlay` and `SheetStage` already supported it — every
  sibling sheet already did) — so in landscape it spanned the full two-panel width instead of
  docking to Start's half, squeezing/misaligning its 5-column square-tile grid. One-line fix.
  Verified on a physical device: panel now docks bottom-right, above Start, feed panel undisturbed.
  See DECISIONS "Quick Panel landscape fix". Build + tests green.
- **Post-v2.3.1 — Quick Panel redesigned as true square tiles (real WP Action Center), settings
  tile, screen lock relocated, theme tiles.** New asks, not in the WP prototype/spec — see DECISIONS
  "Quick Panel redesigned as true square tiles..." and its three follow-up entries for the full trail
  (four rounds of live on-device correction — including a reversal: the personalize tile briefly got
  its own distinct `"palette"` icon in round three, then explicitly reverted back to the shared gear
  glyph in round four "to keep consistency," with the real Settings tile distinguished instead by
  showing its actual device-resolved icon). Tile identity was decoupled from icon choice along the way
  (`List<TileModel>.hasPersonalizeTile()` checks `label`, not `iconKey`), and every icon-mapping change
  needed an explicit backfill (`LayoutDao.updateTileIconKey`) for tiles already seeded before it, since
  Room doesn't retroactively apply a new `iconFor` mapping on its own. The App List's synthetic
  "personalize" entry can now be "pinned to start" (in case the real tile is accidentally removed) via
  a dedicated `pinPersonalize()` that avoids the generic pin flow's blank-package dedup bug; hide/
  uninstall stay disabled for it. The real Android Settings app — never actually removed from Start on
  the user's device, only from fresh-install seeding — is unhidden from the App List again
  (`SettingsAppMigration` rewritten from a one-shot hide flag to a one-shot unhide flag). The
  Personalize sheet's "android settings" nav row moved to the top of the sheet with the real
  device-resolved Settings icon and a proper title/subtitle, per explicit request. Quick Panel (`QuickPanelOverlay.kt`) is now one
  unified 5-column grid of true `aspectRatio(1f)` squares — toggles (wifi/bluetooth/flashlight/dnd/
  airplane/location/rotation-lock), brightness/media-volume/ring-volume/screen-timeout (all
  tap-to-step through fixed levels, no more drag sliders), a single tap-to-cycle theme tile
  (dark/light/auto, accent-highlighted), "personalize" (opens this app's Personalize sheet),
  "android settings" (real device icon, opens the real Settings app), and "lock screen". The
  floating corner settings-gear icon is gone — Personalize now opens via a normal, draggable/
  resizable/unpinnable Start tile (`DefaultTile("t-personalize", ..., liveOnly = true)`, same
  blank-package pattern as weather/calendar; existing installs get it backfilled once via
  `LayoutRepository.addDefaultTile`). The real Android Settings app is retired as a separate Start
  pin and hidden from the App List (one-shot `SettingsAppMigration` flag, not just "currently
  hidden" — so a user un-hiding it later isn't silently undone); it's also added as its own
  synthetic, non-installed App List entry so it's searchable/tappable there too
  (`PERSONALIZE_APP_ENTRY`). Screen lock moved into the Quick Panel's own tile, reusing the same
  `onLockScreen` disclosure-dialog flow the removed gear's long-press used. Theme (dark/light/auto)
  also became tiles in Personalize itself (3 square tiles, `ThemeTile`). A real bug was found and
  fixed along the way: volume tap-to-step got stuck because reading back the hardware's coarse
  native step count (often 15 or 7 levels) after writing a target percent rounds to a different
  percent than requested, making the tile think it's still below target forever —
  `rememberSteppedPercent` fixes this by cycling its own remembered state instead of re-deriving it
  from a hardware readback. A single-finger swipe up from either screen edge also now opens the
  Quick Panel, alongside the existing two-finger gesture (`isEdgeSwipeUp`, mirrors the existing
  edge-swipe-down machinery). The About sheet's "features & info" and the Personalize "how to
  personalize" guide (`AboutSheet.kt`/`PersonalizeGuideSheet.kt`, `:feature:personalize`) were updated
  to match this whole redesign — the "quick panel" groups in both now describe the square-tile grid,
  tap-to-step brightness/volume/timeout, the single theme tile, and the personalize/android-settings/
  lock-screen tiles (previously stale, describing the old drag-slider version); "screen lock" now
  points at the Quick Panel's tile instead of the removed corner gear's long-press; "personalization"
  mentions the theme tiles and the top-of-sheet android-settings row; "system shortcuts" mentions the
  new edge-swipe-up gesture; "start screen" notes the personalize tile is a normal, unpinnable-and-
  repinnable Start tile now. `PersonalizeGuideSheet.kt`'s `QuickPanelVisual` illustration swapped its
  old partially-filled slider-bar mockup for a third true square tile showing "60%," matching the
  tap-to-step redesign it illustrates. An earlier draft of this entry (and a matching line in this
  file) incorrectly attributed a Samsung One UI panel appearing during testing to a device/OS-level
  gesture-priority conflict; the user clarified it was their own concurrent interaction with the
  physical device, not a real collision, and both docs were corrected to remove the claim. Build +
  tests green (`PercentLevelTest`, `ThemeChoiceTest` new; `EdgeSwipeGestureTest`, `LayoutSeederTest`
  extended); verified live on both an emulator and a physical device via adb screenshots at every step.
- **Post-v2.3.1 — occasional "enjoying tileshell?" rating prompt.** New ask, not in the WP
  prototype/spec — see DECISIONS "Occasional 'enjoying tileshell?' rating prompt" for the full
  debugging trail. Day-interval gated, not "app open count" (TileShell is the launcher itself, so
  it has no discrete per-launch lifecycle) — `isRatingPromptCheckWindowOpen`/`RatingPromptPrefs`
  (`:core:data`): no ask before 3 days since first launch, then at most one check window every 5
  days, each with only a 30% chance of showing; evaluated on every Start `ON_RESUME`, with the
  "last asked" clock advanced the moment a window opens regardless of the roll's outcome so a
  resume storm can't turn one interval into several rolls. Answering either way stops it forever;
  dismissing without answering lets it resurface next window. "Enjoying it" calls Play's native
  in-app review overlay (`InAppReview.launch`, `:feature:system`, new `play-inapp-review-ktx` dep),
  falling back to a direct Play Store listing deep link only on a genuine request failure — the
  native overlay only ever renders for a Play-channel install (never a plain adb-sideloaded debug
  build, this project's whole local test loop), which is expected Play behaviour, not a bug.
  "Not really" opens a second dialog offering email feedback instead of a dead end. Build + tests
  green (`RatingPromptTest` new, 7 cases); dialogs + the store-listing fallback verified live
  on-device via screenshots.
- **Post-v2.3.1 — single-finger edge-swipe-down opens system notifications (left) /
  quick settings (right).** New ask, not in the WP prototype/spec — see DECISIONS
  "Edge swipe-down for notifications/quick settings". Reuses the existing
  `LockAccessibilityService` (already backs the gear long-press screen-lock and the
  edge-strip's recents button) with two new `performGlobalAction` one-liners —
  `expandNotifications()`/`GLOBAL_ACTION_NOTIFICATIONS` and
  `expandQuickSettings()`/`GLOBAL_ACTION_QUICK_SETTINGS` — both available since API
  16/17 (below minSdk 26), so no version-gating/fallback needed. New
  `EdgeSwipeGesture.kt` (`:feature:start`) is a single-finger sibling of the existing
  two-finger quick-search/quick-panel swipe gestures in `StartScreen.kt`: same
  never-consume-until-triggered shape, but classifies the touch's *starting X
  position* against a 32dp strip on each screen edge (`edgeZoneFor`) rather than
  pointer count, and deliberately isn't restricted to the top of the screen — it
  fires from any height along the left/right edge, per explicit user correction.
  `MainActivity` wires it through the same attempt-then-disclosure-dialog pattern as
  `onLockScreen`/`onRecents`. Build + tests green (`EdgeSwipeGestureTest` new).
- **Post-v2.2.2 — feed widgets: half/full sizing, side-by-side pairing, drag-to-reorder.**
  Direct follow-up to the glance-screen redesign below, on the widget hosting
  `WidgetSection`/`WidgetView` already has (`feed/WidgetSlot.kt`). Previously every
  added widget was forced to the full feed content width, with a narrow
  `isSquareWidget` special case centering square widgets at half width — no way for
  two widgets to sit side by side even though the feed's own built-in weather+today
  row already does exactly that. Replaced with a `halfWidth: Boolean` classification
  on `HostedWidget` (`WidgetStore.kt`, new codec column, tolerant of old 3-column save
  files): a widget defaults to half-row width when its declared natural width is
  comfortably under half the row (`isHalfWidthWidget`, unit-tested), else full width;
  the user can still drag to resize, now flipping between exactly those two sizes
  (crossing the row's midpoint) rather than a continuous custom width. New pure
  `packWidgetRows` (unit-tested) packs the ordered widget list into rows: full
  widgets get their own row, consecutive half widgets pair up (mirroring the
  weather+today `Row`/`weight(1f)` pattern), and — per explicit user correction — a
  half-width widget left without a partner (odd count, or its partner just removed)
  stays at half width on its own row rather than stretching to fill it. **Reordering
  is now drag-and-drop** (a single drag-handle pill, "≡") instead of ↑/↓ buttons: the
  old buttons reordered on every tap but that could reshuffle which row a widget was
  packed into (reparenting its composable), silently dropping it out of edit mode —
  user-reported after the sizing change shipped. Root-caused and fixed two ways:
  (1) the drag only *commits* a reorder once, on release (`onWidgetDragEnd`), not
  continuously while the live hit-target changes — committing mid-drag risked
  reparenting the very composable hosting the drag gesture out from under the
  in-progress touch; (2) `editing` (which widget is in edit mode) is now hoisted to
  `WidgetSection` keyed by widget id instead of `WidgetView`'s local `remember`
  state, so it survives a reorder-triggered reparent regardless. Each widget reports
  its own live on-screen bounds (`onGloballyPositioned`/`boundsInRoot`); dragging
  hit-tests the live drag point against every other widget's bounds, mirroring
  Start's own tile-drag pattern (`reorderTiles`/`onReorderTo`) — a new
  `reorderWidgets` pure function does the same splice-and-reinsert-at-target algorithm,
  unit-tested with the same case shapes as `TileReorderTest`. Also fixed, from the
  same round of on-device bug reports: the edit-mode overlay (scrim + move/edit/remove
  controls + resize handles) used a window-level `Popup`, which doesn't reliably
  track a widget's true position inside a scrolling page — controls could render
  detached from a widget lower on the page, and scrolling *or* reordering while
  editing could silently exit edit mode outright. Replaced with a plain in-place
  `Box` (scrolls/reorders with the rest of the widget's own content, since it's real
  Compose layout, not a separate window) plus an explicit `BackHandler` for back-press
  dismiss (no longer free from `PopupProperties.dismissOnBackPress`). A second reported
  overlap bug — the ↑/↓ buttons colliding with the edit/remove pills on a half-width
  widget, no room for two side-by-side pill groups — is moot now that reordering is a
  single drag handle instead of two buttons. Verified end-to-end on an emulator
  (instrumented logging confirmed bounds-tracking/hit-testing/commit-on-release all
  work correctly; a purely-vertical test drag reordered successfully — a wide/diagonal
  ADB-synthesized test swipe near the screen's left edge kept getting intercepted by
  Android's own system edge-back gesture, a testing artifact of how close the drag
  handle sits to the screen edge, not an app bug). Build + tests green (`WidgetSlotTest`
  new: 19 cases covering `isHalfWidthWidget`/`packWidgetRows`/`reorderWidgets`;
  `WidgetCodecTest` extended for the `halfWidth` column).
- **Post-v2.2.2 — glance screen background: synthesized colour gradient (never the
  raw photo), independent of Start's own wallpaper, plus a real Palette bug fix.**
  Follow-up to the redesign below: the feed's background was showing Start's actual
  (blurred) wallpaper photo, which the user felt competed with the feed's text/cards
  and didn't want. Rebuilt so the glance screen *never* shows the literal photo —
  always a synthesized abstract colour gradient built from the wallpaper's own
  prominent colours (a stock gradient's own layer colours are already abstract and
  pass through unchanged; a custom photo's palette is extracted via
  `androidx.palette`, `feed/FeedPage.kt`'s new `photoGradient`/`rememberFeedPalette`).
  **Real bug found and fixed along the way**: Android's `Palette` can return every
  named swatch (vibrant/muted/dominant/etc.) as null for a near-flat/low-variance
  photo even though `generate()` itself succeeds (confirmed via a synthetic flat-colour
  test photo + temporary logging) — silently falling back to an unrelated stock
  gradient (Aurora's teal) instead of the photo's actual colour. Fixed with a manual
  average-colour fallback reusing the existing `dominantIconColor` helper. Separately,
  **per explicit user request, the glance screen also got its own independent "no
  background" toggle** (`LauncherSettings.feedNoBackground`, new Personalize row under
  "feed & glance") — decoupled from Start's wallpaper choice entirely, since the
  feed is a denser reading surface where a colourful background behind text can be
  unwanted even when the same wallpaper looks fine behind Start's tiles; when on
  (or when Start genuinely has no wallpaper), the feed renders flat `tokens.bg` and
  falls back to the plain global accent for its cards/chrome instead of any
  synthesized colour. Build + tests green (`SettingsCodecTest` extended).
- **Post-v2.2.2 — Personalize: live-tile permission ask explains before jumping to
  settings; consolidated permissions sheet.** Enabling "live tile updates" while
  notification access isn't granted used to jump straight to the system notification-
  access settings screen — user-reported as too abrupt; wanted an explanation of
  *why* (notification access + background activity) with an explicit choice to
  proceed or not first. Now shows an in-app confirmation dialog ("allow live tile
  updates?", listing both permissions) before navigating anywhere; declining just
  leaves live tiles on without requesting access, no forced follow-through.
  `NotificationsPermissionsSheet` (contacts/calendar/location + the old inline
  notification/battery rows) was slimmed to `PermissionsSheet.kt` (contacts/calendar/
  location only) — "badges & live mail" and the battery-exemption row moved into the
  "live tiles" Personalize group directly, alongside the toggle they actually gate.
  Build + tests green.
- **Post-v2.2.2 — feed/glance page + Personalize sheet redesigned to match new
  external mockups ("Metro Reforged"); widgets-on-Start-grid idea researched then
  dropped.** Three-part plan, user-approved via plan mode, worked one part at a time
  on a dedicated branch (`feed-glance-redesign`) so it could be reverted if unwanted:
  **(A) Feed page** (`feed/FeedPage.kt`) — dropped the old glance/news tab switcher
  for one continuous scroll: personalized "good morning, `<name>`" greeting (new
  `userName` setting, auto-seeded once from the device contact profile if granted,
  editable in Personalize — `greetingFor(hour)` unit-tested time-of-day buckets),
  date/clock row, search pill, weather + today's agenda condensed side by side
  (mirrors this session's later half-width widget pairing), now-playing, widgets,
  device status, then news inline with the settings gear moved into its section
  header (the separate quick-filter chip row shipped then was explicitly removed
  again per user request — a separate per-feed region picker already exists).
  Adaptive text colour (`feedFg`/`feedFgDim`) reads the *actual* rendered background's
  brightness rather than assuming dark, after a reported black-on-dark invisible-text
  bug. Fixed a real clipping bug found in the same pass: the feed panel's blurred
  wallpaper bled onto Start because Compose's `graphicsLayer` doesn't clip by default,
  needed an explicit `clipToBounds()`. **(B) Personalize sheet** (`PersonalizeSheet.kt`)
  — reordered/restyled into the mockup's flow (theme collapsed to one flat
  dark/light/auto segmented row, tile-color-source and arrangement/tile-pack-mode
  each collapsed to compact inline segmented pills, tile background + tile style
  groups merged); new `liveTilesEnabled` master on/off switch (folded into the
  existing `rememberLiveTilesActive` gate); the "+ clock/+ weather/+ calendar"
  re-add buttons moved into `CategoryFolderSheet`; new `NotificationsPermissionsSheet`
  and `NewsRegionSheet` sub-sheets (both later revised further — see above/below).
  **(C) Widgets on the Start grid** — traced the full grid-packing/Room/gesture stack
  and planned a `TileModel.Widget` tile kind, but **dropped after discussion**: giving
  widgets arbitrary footprints conflicts with the tile grid's fixed small/medium/wide/
  large visual identity, and tile-stacking's carousel model doesn't carry over to real
  interactive widgets (no shared fixed footprint, no simple glance-content to cycle).
  The one still-relevant idea from that discussion — size a widget to its own
  preferred footprint instead of one fixed width — was redirected to the feed's
  *existing* widget hosting instead (see the half/full-width entry above). Build +
  tests green throughout (`FeedFormatTest` extended for `greetingFor`).
- **Post-v2.2.2 — fixed a real regression: merge-to-folder was silently unreachable
  in sticky (WP-style gap-preserving) tile arrangement mode.** User report: "app merge
  in folder and another app to create folder functionality is lost in windows phone
  style tile arrangement." Two rounds: a first fix (gating the merge-tracking block on
  `inCentre` so the push-down preview is cleared at dwell start) was committed but the
  user reported it still didn't work — "it pushes the destination tile, not allowing to
  stable." **Root-caused for real via on-device diagnostic logging** (temporary
  `Log.d` in `editDragGesture`, `adb logcat`, reproduced by hand): the merge-target
  hit-test (`hovered`) was computed from `othersPacked()`, whose doc comment claims the
  layout is "invariant for the whole gesture" — but in sticky mode that's **false**. It
  packs using the shared `slotOf` closure, which reads `stickyPreview` — the very live
  push-down preview this same gesture rewrites on every tick. So a tile the drag brushed
  earlier stays rendered (and hit-tested) at a *displaced* position even once the finger
  lines up over its true cell; the merge-zone check compares the drag centre against a
  hitbox that has drifted elsewhere and never matches. Fixed by adding
  `othersPackedStable()` — identical to `othersPacked()` but in sticky mode packs from
  each tile's real persisted `gridSlot` (never the live `slotOf`/preview) — and using it
  for merge hit-testing only; the push-down preview itself still works normally for its
  own (drop-onto-occupied) purpose. `TileMerge.computeMerge` and the write path
  (`onDrop(mergeId)`) were always intact; the whole bug was that the hitbox used to
  *detect* a merge target moved out from under the finger. Dense mode was never affected
  (no `slotOf`, so `othersPacked` genuinely is invariant there). The first-round
  `inCentre` gating was kept — it's a correct, complementary guard. **Verified working
  on the user's physical device** after the second fix. All temporary logging removed.
  Build + tests green; gesture-timing/hit-test bug with no unit-test harness for touch
  dwell sequences, so verify by hand in sticky mode: edit mode → drag one tile onto
  another → hold briefly → releases into a folder.
- **Post-v2.2.2 — fixed a real bug: one high-volume region crowded out every other
  selected region's articles.** User report after multi-select landed: "though multi
  select is allowed. feed only loads one country at a time check." Verified by pulling
  the actual `news_feed.pb` off the connected physical device (`adb shell run-as
  com.tileshell cat files/datastore/news_feed.pb`) with India + UK + US all selected:
  every region's feeds *were* correctly enabled and subscribed (multi-select itself
  works), but of the 40 cached articles, 39 were Indian and only 1 was American — zero
  from the UK, even though live-curling the BBC UK feed directly confirmed it fetches
  fine and has recent articles. Root cause: `mergeFeedArticles` (`FeedWork.kt`) did a
  flat global top-40 sort purely by recency with no per-source ceiling — India's 10
  default feeds post so frequently that their own newest articles alone exceed 40,
  so slower-posting regions' articles never survive the cut regardless of how many
  regions are actively subscribed. Fixed by capping each individual feed's
  contribution to `FEED_PER_SOURCE_CAP` (8) newest articles *before* the global
  merge/sort/final-cap — every enabled source now gets a chance to place in the
  cache, however many other high-volume sources are also active. Unit-tested
  directly (`FeedCodecTest`: a 50-article prolific feed no longer fully crowds out a
  3-article slow feed). Build + tests green.
- **Post-v2.2.2 — news-region picker is multi-select, not single-choice.** User
  request: "multiple country selection should be allowed" — until now, tapping a
  region chip in `FeedSettingsSheet` replaced the whole subscribed-feed list with
  that one region's preset (India *or* UK *or* US, never several). `FeedData.region:
  String` → `regions: Set<String>`; `FeedCodec` now writes/reads one `R` line per
  active region instead of at most one. `FeedStore.toggleRegion(code, enabled)`
  replaces `applyRegionPreset`: turning a region **on** additively merges its preset's
  feeds into `sources` (skipping urls already present, so it never disturbs another
  active region's feeds or custom feeds); turning one **off** removes only the urls
  unique to that region's preset — anything still claimed by another currently-active
  region stays. `reconcileDefaults` now reconciles against the **union** of all active
  regions' presets (deduped by url via `distinctBy`), not just one.
  `seedRegionDefaults` seeds a single-element set at first run as before, but now
  explicitly resolves an unlisted/blank device country to `INTERNATIONAL_REGION_CODE`
  rather than storing the raw locale code — a latent gap the old single-`region`
  design had (an unrecognised locale like `"CN"` would've persisted as-is, and since
  the picker only ever renders chips for India/International/the 19 named countries,
  no chip would ever show as selected for that install). `StartViewModel.feedRegion:
  StateFlow<String>` → `feedRegions: StateFlow<Set<String>>`,
  `setFeedRegion(region)` → `setFeedRegionEnabled(region, enabled)`; the
  `FeedSettingsSheet` chip row (`FeedPage.kt`) is now a true toggle set (each chip's
  `on` state = `code in feedRegions`, independent of the others) instead of a
  single-selection switch. Build + tests green (`FeedCodecTest` updated for repeated
  `R` lines / multiple regions round-tripping).
- **Post-v2.2.2 — real image-bearing top-stories source for US/UK/Australia/Canada/
  UAE + a live-verified cleartext bug fix.** Direct follow-up: user asked "google feed
  is without pictures.. will it be useful?" — confirmed by fetching a live Google News
  RSS feed that it truly carries **no per-article image** at all (no `media:content`/
  `enclosure`, description is just a text link list), so every country-preset article
  rendered as a bare text card in `ArticleCard` (whose image block — and the category
  tag chip nested inside it — only renders when `imageUrl != null`). Rather than fixing
  this everywhere, only the 5 requested countries' "nation" slot in `countryFeedSources`
  now overrides to a real, hand-picked source (`CURATED_TOP_STORIES` map in
  `RssFeed.kt`): NYT Home Page (US), BBC UK (GB), ABC News "Just In" (AU), CBC Top
  Stories (CA), Gulf Today (AE) — every one live-curled during this session to confirm
  reachability over https and the presence of `media:content`/`media:thumbnail`/
  `enclosure` or (CBC's case) an inline `<img>` the existing parser already extracts.
  CNN was tried first for the US and rejected: its feed only serves over plain http
  (the https handshake fails outright), which Android's default cleartext policy
  blocks. **That check surfaced a real, pre-existing bug**: `INTERNATIONAL_FEED_SOURCES`
  (added last session) had four BBC feeds on `http://`, which — same cleartext policy —
  would have silently never populated on a real device (`FeedRefreshWorker` wraps the
  fetch in `runCatching`, so a `CleartextNotPermittedException` there just degrades to
  "no articles," with no visible error); switched all to `https://`, and separately
  found + fixed a wrong URL path (`entertainment_arts` → `entertainment_and_arts` —
  the old one 302-redirected to a 404 over https). Added a permanent regression test,
  `all built-in feed source urls are https`, over every built-in `FeedSource` (India +
  international + all 19 country presets) so this class of bug fails the build next
  time instead of silently degrading on-device. See DECISIONS "Feed sources must be
  https and dead-link verified" + "Curated top-stories override for the highest-value
  country presets." Build + tests green (`RssFeedTest` extended).
- **Post-v2.2.2 — feed region picker expanded from India/International to ~20
  named countries.** Direct follow-up to the locale-aware region entry below,
  after the user asked for "default country + select other countries" rather
  than just a binary choice. Rather than hand-curating a source list per
  country (dead-URL risk, real curation effort for 20 countries), `RssFeed.kt`
  adds `SELECTABLE_COUNTRIES` (19 major markets — US/UK/Australia/Canada/
  Germany/France/Japan/Brazil/Singapore/UAE/Pakistan/Bangladesh/South Africa/
  Nigeria/Indonesia/Philippines/Mexico/Italy/Spain) with feeds **generated**
  per country via `countryFeedSources(countryCode)`: five Google News RSS
  URLs (`googleNewsFeed`, private — plain top-stories + BUSINESS/TECHNOLOGY/
  ENTERTAINMENT/SPORTS topic sections, `hl` pinned to `en-US` since the app's
  UI/parsing assumes English throughout, only `gl`/`ceid` vary by country) —
  zero manual curation, since it's all Google's own domain. `defaultFeedSourcesForCountry`
  now routes India → its existing rich 10-feed list, any `SELECTABLE_COUNTRIES`
  code → `countryFeedSources`, anything else (including the manual
  `INTERNATIONAL_REGION_CODE`/unresolved locale) → the existing generic
  `INTERNATIONAL_FEED_SOURCES` fallback — `FeedStore`/`StartViewModel`'s
  region-seeding and reconcile logic needed **no changes**, since they already
  treated the region as an opaque string key. `FeedSettingsSheet`'s two-chip
  india/international row (`FeedPage.kt`) is now a `FlowRow` of ~21 chips
  (India, International, then each named country by `regionDisplayName`),
  wrapping onto multiple lines. Build + tests green (`RssFeedTest` extended:
  `countryFeedSources` URL/category shape, `regionDisplayName`, and
  `defaultFeedSourcesForCountry` routing updated now that named countries like
  US/GB no longer fall through to the generic international list).
- **Post-v2.2.2 — news feed gets a locale-aware region preset (India vs.
  international), first step toward feed-placement ad monetization.** User
  context: before adding AdMob native ads to the feed, wanted the feed itself
  localized beyond the hardcoded 10 India RSS sources — both for relevance to
  non-India users and because ad eCPM is far higher outside India. `RssFeed.kt`
  gains `INTERNATIONAL_FEED_SOURCES` (BBC World/Entertainment/Sport/Tech/
  Business + Google News global edition + NYT Food, tagged with the same
  `FEED_CATEGORIES` as the India list; "state"/"cricket" have no international
  equivalent and are simply left empty) and a pure `defaultFeedSourcesForCountry
  (countryCode)` (India → `DEFAULT_FEED_SOURCES`, everything else →
  international; unit-tested). `FeedData` gains a persisted `region: String`
  field (`""` = unresolved; round-tripped by `FeedCodec` as a new `R` line,
  omitted from output when unset so existing exports don't grow a stray line).
  `FeedStore.seedRegionDefaults(deviceCountryCode)` resolves the region **once
  per install** from `Locale.getDefault().country` (called from
  `StartViewModel.init`, before `reconcileDefaults` — order matters, since
  reconcile now reads the resolved region): a no-op if the region was already
  set (never re-seeds after a manual choice or later travel), and only
  replaces `sources` wholesale when they still exactly match the built-in
  India default (i.e. genuinely never customized) — otherwise it just records
  the region so future reconciles target the right preset, leaving any
  existing customization untouched. `reconcileDefaults` itself was a **latent
  bug fix**: it always diffed against the India list regardless of region, so
  a hypothetical international install would have had every India feed
  silently re-added as "missing" on first reconcile — now diffs against
  `defaultFeedSourcesForCountry(current.region)`. A manual **"news region"**
  chip pair (india / international) in `FeedSettingsSheet` (`FeedPage.kt`)
  calls the new `StartViewModel.setFeedRegion(region)` → `FeedStore
  .applyRegionPreset`, replacing the subscribed list outright — the
  user-facing override for whenever the locale guess is wrong, with no
  confirmation dialog (matches this project's existing un-confirmed reset
  actions, e.g. "reset tile style"). Deliberately scoped to **exactly two**
  presets this session (India + one generic international set), not a
  per-country library — extend `INTERNATIONAL_FEED_SOURCES`/add more presets
  only when a specific country is actually requested. **Ad monetization
  itself (AdMob native ads in the feed) is explicitly out of scope this
  session** — this was step one of that plan; adding the SDK, AdMob
  registration/app-ads.txt, UMP consent flow, and the Play Data Safety +
  Accessibility-disclosure updates it requires are still to come. Build +
  tests green (`RssFeedTest`/`FeedCodecTest` extended).
- **Post-v2.2.2 — closed folder's mini-grid shows a per-app badge alongside the
  existing aggregate.** User-requested: a closed folder tile already summed its
  children's notification counts into one badge (`TileView`'s `badgeCount`),
  but couldn't tell you which app the count came from. `FolderTileContent`'s
  icon mini-grid now also draws a small `FolderChildBadge` (shrunk
  `NotificationBadge` pill) on each child cell whose package has a pending
  count > 0, via a newly-threaded `NotificationSnapshot` (`TileView` →
  `FolderTileContent`). The folder's own aggregate badge is unchanged — this is
  additive. Out of scope (already covered by the existing per-tile badge logic,
  since both render children as full `TileView`/`AppTileContent` tiles rather
  than mini-grid cells): the widget-stack carousel and the inline-expanded
  folder view. See DECISIONS "Closed folder's mini-grid shows a per-app badge,
  not just the folder's total." Build + tests green.
- **Post-v2.2.1 — second Accessibility API rejection: the demo video, not the
  disclosure text, was the actual problem.** After the v2.2.0 disclosure fix
  (below), Play rejected the resubmission again under the same policy, but
  this time flagged only **Calendar events** and **Contacts** as missing from
  the prominent disclosure — even though `AccessibilityDisclosureDialog`
  already itemized both, at positions 2–3 of a 6-item list. Confirmed with
  the developer: reviewers grade this from the demo video required in the
  Play Console submission, not by running the app themselves, and the
  uploaded video scrolled past the calendar/contacts bullets too quickly to
  read while the other four items happened to stay on-screen long enough.
  **v2.2.2 (versionCode 222)**: reordered the six-item list so Contacts and
  Calendar come first, tightened the wording so less scrolling is needed
  overall, and split the dialog's one giant concatenated string into three
  `Text()` calls matching its actual sections — a defensive improvement, not
  the real fix. **The real fix is process, not code**: re-record the
  disclosure-dialog walkthrough video, scrolling slowly and pausing on every
  bullet (especially Contacts and Calendar), and upload it with this build
  when resubmitting. See DECISIONS.md "Second Accessibility API rejection."
  Build green.
- **Post-v1.9 — Play Console rejection fixed: accessibility prominent
  disclosure now itemizes all data the app collects.** Google Play rejected
  a release with "Accessibility API policy: Insufficient data use declaration
  in the prominent disclosure," flagging that the existing
  `AccessibilityDisclosureDialog` (`MainActivity.kt`) only described what the
  Accessibility Service itself does (nothing — it's `performGlobalAction`
  only) and never mentioned the app's other data practices, even though Play
  requires the disclosure shown before the Accessibility Settings redirect to
  explain *all* data the app collects. Rewrote the dialog to itemize
  approximate location (weather), calendar events, contacts, notification
  content, the installed-apps list (inherent to being a launcher), and the
  locally-tracked "recent apps" tap history — each with its purpose and
  whether it leaves the device — plus a "Privacy policy" button linking to
  the hosted policy (`https://vivek-sovani.github.io/tileshell/`, matches
  `docs/PRIVACY_POLICY.md`). Verified on a physical device: dialog renders,
  scrolls, and all three buttons (Go to Settings / Privacy policy / Not now)
  work. **Still needed before resubmitting**: bump `versionCode`/`versionName`
  (Play won't accept a re-upload at the same versionCode) and build/upload a
  new signed release; separately, review the Play Console Data Safety form —
  it flagged "Precise location" and "Page views and taps in app," but the app
  only ever requests `ACCESS_COARSE_LOCATION` (never fine/precise), so that
  checkbox may be a stale/incorrect declaration worth correcting there.
- **Post-v1.9 — sticky-mode drag-drop onto an occupied cell now pushes it
  down instead of rejecting the drop.** Direct user follow-up on the sticky
  (gap-preserving) tile arrangement below: dropping a dragged tile onto a cell
  that already held another tile used to silently snap back to the drag's
  start (`editDragGesture` only ever set a placement when the target cell was
  entirely free) — the only way to actually place a tile somewhere occupied
  was to first clear a free cell by hand. Real WP makes room instead: the
  occupant is pushed down, the same way growing a tile via resize already
  displaces a neighbor, but this must never turn into a full dense-repack
  auto-arrange (the whole point of sticky mode is that unrelated tiles never
  move). Fixed by extracting `StartViewModel.stickyResizeSlots`'s push-down +
  empty-row-collapse body into a shared `stickySlotsForPlacement(movedId,
  size, targetCol, targetRow)`, called both by resize (target = the tile's own
  current cell) and by the drag-drop write path, `setTileGridSlot` (target =
  wherever the drag was released — replacing the old `collapseEmptyRowsAfterMove`,
  which repositioned only the dragged tile with no push-down, silently
  overlapping two tiles if the target was occupied). `editDragGesture` no
  longer computes a "is the cell free" check at all — it always reports the
  cell under the finger; occupied-or-not is resolved entirely on the write
  side. Verified on an emulator (`adb shell input swipe` drag one medium tile
  onto another's cell + `uiautomator dump` bounds checks): the dropped tile
  lands exactly where released, the displaced tile(s) cascade down the minimum
  amount needed, no overlaps, no fully-empty row left standing, and unrelated
  tiles (folder, clock, tiles in the other column) are untouched. Dropping
  onto a genuinely free cell is unaffected. See DECISIONS "Sticky-mode
  drag-drop onto an occupied cell pushes it down, instead of rejecting the
  drop." Build + tests green.
- **Post-v1.9 — folders: inline expand-in-place replaces the modal
  FolderOverlay.** Deliberately
  deferred during the tile-arrangement session below ("we will do gap
  preserving grid first, folders later"); user requested it as a direct
  follow-up. Tapping a folder no longer opens a full-screen overlay — it
  expands in place on the Start grid: the folder tile becomes an up-arrow
  placeholder at its existing cell, its children appear as extra rows directly
  below it (pushing everything further down to make room), and tapping the
  placeholder again collapses it. New pure `GridPacker.expandFolderInline`
  applies this as a render-time-only transform *after* the normal
  `pack`/`packSticky` computation (added as an optional `postProcess` hook to
  both `DenseTileGrid` and `editDragGesture`) — the expanded folder's own
  placement never moves, its children pack as their own local block right
  below it, everything at/below that row shifts down, and nothing is
  persisted, so it works identically in dense or sticky mode and collapsing
  is free. Children get synthetic ids (`folderChildTileId`) and render as a
  stand-in `TileModel.App` (`FolderChild.asTileModel`), so they flow through
  the *exact* same `TileView`/`AppTileContent` rendering, corner controls, and
  accessibility semantics as any pinned app — no parallel rendering path.
  Resize, colour-picker, and pull-out-to-Start all work on expanded children
  (routed via a new `folderChildRef(id)` lookup at the three spots that
  already existed for top-level tiles); merging is disabled while any folder
  is expanded (a child is never a valid merge target). **Deliberately not
  carried over**: drag-to-reorder within an expanded section, rename, and the
  "make stack" chip — the existing `order` list never contains synthetic child
  ids, so a drag-lift on a child harmlessly snaps back rather than corrupting
  anything, but it's not full parity with the old overlay yet. `FolderOverlay`
  + its exclusive helpers (`StackModeChip`, `FolderTitleEditor`) are deleted
  outright. Verified on an emulator via both a screenshot and cross-checked
  `uiautomator dump` accessibility-tree snapshots: expand shows the up-arrow +
  children inline with neighbors undisturbed, collapse cleanly reverts (dump
  matches the pre-expansion state exactly), no crashes. See DECISIONS "Folders:
  inline expand-in-place replaces the modal FolderOverlay" for the full
  mechanism. Build + tests green (`GridPackerTest` extended, 304 total).
- **Post-v1.9 — tile arrangement: dense repack vs. WP-style gap-preserving grid
  (user-selectable, awaiting on-device verification before commit).** User
  checked a real Windows Phone device: unlike this launcher's always-repack
  dense grid (`GridPacker.pack`, mirroring the prototype's CSS
  `grid-auto-flow: dense`), real WP leaves a gap open where a tile was
  removed until the user drags something into it. Added a new "tile
  arrangement" toggle in Personalize (`LauncherSettings.tilePackMode`:
  `STICKY` default / `DENSE` — user later asked for sticky to be the
  out-of-the-box default now that it's verified), scoped to the top-level
  Start grid only this
  session — folder overlays are deferred to a follow-up session that also
  replaces the modal `FolderOverlay` with real WP's inline-expand-in-place
  folder model (per the user's own request/sequencing). New nullable
  `TileEntity.gridSlot: Int?` (schema v5→v6 migration) holds an anchored
  absolute grid cell, independent of the 4/5/6 column-count setting;
  `GridPacker.packSticky` renders anchored tiles at their stored cell and
  auto-places never-anchored tiles after the frontier row (new tiles always
  append at the bottom in both modes — confirmed as real WP's own behaviour
  too). `editDragGesture` gained a sticky variant (drop onto any free cell
  instead of list-splice reorder). `StartViewModel.resize`'s collision handling
  went through two user-reported wrong turns: blocking the resize outright
  (growing failed almost everywhere in a normally-packed layout), then
  un-anchoring the colliding tile entirely (it flew to the bottom of the grid
  instead of staying nearby). Landed on **push-down**
  (`StartViewModel.stickyPushDown`): a colliding tile shifts straight down —
  same column, cascading to whatever it in turn newly overlaps — so two
  adjacent smalls, one resized to medium, leave the other sitting directly
  below instead of teleported away. Two more on-device-reported fixes in the
  same uncommitted pass: **(1)** a *fully* empty row (no tile touching any
  column) is now never left standing — new pure `GridPacker.collapseEmptyRows`
  (unit-tested) shifts everything below a vacated row up to close it, wired
  into drag-drop, resize (after push-down settles), and unpin; a *partial*
  row gap (some columns empty) is still fine, only a wholly empty row
  collapses. **(2)** edit-mode tile-switch: user reported tapping a different
  tile while editing exited edit mode instead of switching the selection to
  it. Root-caused with temporary `Log.d` calls + `adb shell input tap`
  reproduction on an emulator: `editDragGesture`'s tap handling never called
  `change.consume()`, so a plain tap-release was *also* seen by the sibling
  `emptySpaceExit` gesture (attached higher up), which exits edit mode on any
  unconsumed, un-moved release — it fired right behind the correct
  selection-switch and undid it every time. Fixed by consuming the change
  whenever a tile (not empty space) is tapped. Verified on-device: switching
  tiles now stays in edit mode; tapping the same tile (or real empty space)
  exits, as intended. **(3)** a related, separate bug in the same corner-control
  hit-test: the unpin/resize/colour zone checks were one-sided thresholds
  against the *selected* tile's edges with no bound tying them to actually
  being inside that tile — e.g. `x <= r.left + zone` matched any x all the way
  to the screen edge, not just near that corner — so tapping a *different*
  tile up-left or down-right of the selected one could misfire unpin/resize/
  colour on the previously-selected tile ("many times it opens colour palette
  or resizes or removes the tile"). Fixed by requiring
  `r.contains(down.position)` before any zone check. **(4)** a fourth
  on-device-reported bug in the same pass: resizing a tile in sticky mode
  "finds first available space on top or bottom instead of expanding in
  place" — but *only* when the tile was on the right with another tile to its
  left, never on the left. Cause: `stickyPushDown` bailed out entirely
  whenever the tile's own anchored column didn't leave room for the wider
  size — the common case for any tile not at column 0 growing to WIDE (needs
  the full grid width from *any* other starting column). With no push/collapse
  computed, the DB grew the tile's size at its old column, `packSticky`
  couldn't place that oversized cell there, and silently re-flowed it via its
  unanchored-tile fallback — reads exactly as "teleports to the top/bottom."
  Fixed by shifting the tile's own *effective column* left just enough to fit
  (`col.coerceAtMost(columns - w)`) instead of bailing out, so a former
  left-neighbor inside the shifted footprint gets pushed down like any other
  collision (`StartViewModel.stickyResizeSlots`, replacing `stickyPushDown`'s
  model/nextSize-driven variant with a lower-level box-collision helper).
  Verified on an emulator: camera (column 1, phone at column 0) resized
  straight to WIDE now shifts to column 0 and pushes phone down a row, instead
  of jumping to the bottom of the grid. User then asked for sticky to be the
  **fresh-install default** (was `DENSE`) — but reported the very first launch
  still behaved like auto-arrange, only starting to work correctly after
  toggling the setting off and back on. Cause: gap preservation depends on
  tiles having an anchored `gridSlot`, and the "anchor every currently-unslotted
  tile at its present cell" step (`seedStickySlots`, extracted out of
  `setTilePackMode`) only ever ran as a side effect of an explicit user
  toggle — never merely because sticky was already the active mode. A fresh
  install's default layout starts every tile unanchored, so with nothing ever
  anchored, `packSticky`'s fallback degenerates to the same append-only scan
  `pack` uses — plain auto-arrange, indistinguishable until a toggle
  round-trip happened to seed everything at once. Fixed by also calling
  `seedStickySlots` once at `StartViewModel` init, right after
  `repository.seedIfEmpty()`, whenever the persisted setting is already
  `STICKY`. Verified with `pm clear` on an emulator: unpinning a tile on a
  truly fresh install now leaves the gap open on the first try. See DECISIONS
  "Sticky mode wasn't actually active until the setting was toggled off and
  on", "Windows-phone-style tile arrangement is now the default on a fresh
  install", "Sticky-mode resize: shift the growing tile's own column instead
  of bailing out", "Corner-control zones weren't bounded to the selected
  tile's own rect", "Sticky mode: a full empty row is never allowed;
  edit-mode tap-to-exit fix", and "Tile arrangement: user-selectable dense
  repack vs. WP-style gap-preserving grid" for the full set of WP-faithful
  calls made and the debugging trail. Build + tests green
  (`GridPackerTest`/`SettingsCodecTest` extended, 298 total); each fix
  verified individually on an emulator via `adb shell input` taps/swipes +
  screenshots (not just code review). Also installed on the user's physical
  device for real-hardware testing (required uninstalling a differently-signed
  prior build first, with the user's explicit go-ahead, since Android won't
  update over a mismatched signature — wiped that device's existing layout).
  **Committed and pushed** (`feat(start): windows-phone-style gap-preserving
  tile arrangement`).
- **v1.9.0 (versionCode 100) — glass tiles now tint by their own accent + wallpaper blend
  retuned.** Follow-up in the same pre-release polish pass, after on-device testing of the
  light-theme wallpaper fix below turned up two more issues. (1) **Wallpaper blend was too
  strong**: the light-theme base/layer blend (82%/30% toward the light bg/white) washed the
  gradients almost all the way to a flat light colour, losing their identity — retuned to 45%
  (base) / 12% (layers) in `Wallpapers.kt`'s `themedBase`/`themedLayer`, which keeps a
  recognisable mid-tone version of each gradient instead of near-black or near-white. (2)
  **Glass (transparent tiles) never tinted by the tile's own colour, in either theme** —
  `Glass.fill(dark, transparency)` always returned one of two fixed neutral colours (dark
  charcoal / near-white) at an alpha derived from the transparency slider, so every tile —
  whatever its resolved accent — rendered the identical grey/white glass square; a real bug,
  not a WP-fidelity choice (deliberate deviation from the prototype, which is accent-blind
  here — see DECISIONS "Glass tint follows tile accent"). `Glass.fill` now takes an `accent:
  Color` param and blends it 65% into the neutral frost before applying alpha. Fixing this
  required moving the fill computation from once-per-screen (`StartScreen.kt`'s top-level
  `glassFill`) to per-tile: `StartPage`/`TileView`/`StackTileContent`/`FolderTileContent` now
  take `glass: Boolean` + `transparency: Float` instead of a precomputed `Color?`, and each
  composable computes its own tint from its own already-resolved accent (`tileAccent`,
  `memberAccent` per stack member, `cellBg` per folder-mini-grid cell) — so a blue tile, a red
  stack member, and a folder cell with its own override colour each render their own tinted
  glass instead of one shared value. Build + tests green; verified signed release APK + AAB
  (versionCode 100/1.9.0) built off this state, release notes added to `docs/PLAY_STORE.md`.
- **Pre-release polish — wallpaper light-theme adaptation + banding fix.** User-reported ahead
  of production release (closed testing complete): the 6 bundled gradient wallpapers
  (`Wallpapers.kt`, `:core:design`) are dark-base-first by design, so in light theme the
  near-black base showed through unchanged wherever a glow layer hadn't reached — most of the
  gaps between tiles read as flat black instead of the light theme's `#ece9e4`. Fixed
  algorithmically rather than hand-authoring 6 new palettes: new `themedBase`/`themedLayer`
  helpers blend each gradient's base and each glow layer toward the light theme's tone (see the
  v1.9.0 entry above for the final, retuned blend amounts) via a new `dark: Boolean = true`
  param on `wallpaperBackground`/`wallpaperWindow` (default preserves the personalize picker's
  swatch previews, which intentionally always show the dark identity look). `TiledScreenDark`
  (a hardcoded `#0A0A0D` used by "wallpaper behind tiles" mode's screen fill and both
  `photoWindow` `darkBase` call sites) is removed entirely in favour of
  `colorTokens(darkTheme).bg`, so tiled mode now respects theme too. Also fixed a separate,
  unrelated polish issue on the same gradients: each radial layer's 2-stop color→transparent
  falloff banded visibly on 8-bit panels; added a third half-alpha mid-stop to smooth it. See
  DECISIONS "Wallpaper theming: light-theme adaptation + gradient banding fix." Build + tests
  green.
- **Post-S27 — LARGE tile allowed on 4-column grids too.** User-requested: dropped the
  `columns >= 5` gate on the 3×3 LARGE size — `AppCategories.allowsLargeTile` now always returns
  `true` (a 3-wide tile still fits inside the minimum 4-column grid). Removed the now-dead
  `demoteLargeTiles` (`LayoutRepository`/`LayoutDao`) and the `setColumns` call that shrank every
  LARGE tile back to MEDIUM whenever the grid dropped to 4 columns — no column transition needs
  that anymore. `StartViewModel.resizeFolderChild` and the folder overlay's resize-indicator check
  in `StartScreen.kt` (both previously hardcoded `columns >= 5`) now call
  `AppCategories.allowsLargeTile` too, so folder children get the same treatment. See DECISIONS
  "LARGE tile allowed on 4-column grids too." Build + tests green (updated `AppCategoriesTest`).
- **Post-S27 — widget stack: swipe-to-flip confined to a right-edge zone (supersedes an
  in-session long-press-then-drag attempt).** Known issue on the widget-stack tile
  (`StackTileContent`, `StartScreen.kt`): its manual member-cycling gesture used to detect a vertical
  drag at plain touch-slop, immediately consuming the touch — since the Start grid's own scroll is on
  the same (vertical) axis, any swipe that started on a stack tile always flipped the stack instead of
  scrolling the screen. A first attempt moved the drag-to-flip capture to after the tile's long-press
  timeout (so a plain swipe always bailed unconsumed); on-device testing found this felt sluggish —
  requiring a ~430ms hold before a flip-drag engages reads as unresponsive for a gesture users expect
  to be instant. Replaced with a **spatial** fix instead of a *temporal* one: the gesture now only
  grants instant, no-wait vertical drag-to-flip to touches that start within `STACK_EDGE_DRAG_ZONE_DP`
  (40dp) of the tile's right edge — the same corner as the existing position indicator, so the
  affordance and the hit zone line up. A touch starting anywhere else on the tile (the vast majority of
  its area) never captures vertical movement at all: it bails unconsumed the instant it exceeds
  touch-slop, so the Start grid's own scroll always wins there, and only supports tap-to-launch /
  long-press-to-select (no drag-to-flip fallback in the main body — that's the edge zone's job now).
  Net effect: flipping is still an immediate one-finger swipe, just anchored to a small corner instead
  of the whole tile, so an ordinary scroll swipe starting on the tile body is never intercepted. Tap,
  auto-rotate, and long-press-to-edit are unchanged. Both attempts landed under v1.8.1 (versionCode 91)
  — the long-press-then-drag version was never tagged/shipped separately. Build + tests green.
- **Post-S27 — Play Store update check + prompt on Start.** New ask, not in the WP prototype/spec
  — see DECISIONS "Play Store update prompt on Start". Uses Google Play Core's In-App Updates API,
  **flexible flow only** (never immediate/blocking — TileShell is Home, so a full-screen update
  takeover over the launcher isn't acceptable). `rememberAppUpdateState()` (new
  `AppUpdateChecker.kt`, `:feature:system`, which gained a Compose dependency for this) wraps
  `AppUpdateManagerFactory`: checks `appUpdateInfo` on first composition and every `ON_RESUME`
  (mirrors `rememberNotificationAccess`'s re-check pattern), registers an
  `InstallStateUpdatedListener` for background-download progress, and exposes a plain
  `(AppUpdateState, () -> Unit)` pair — `NONE`/`AVAILABLE`/`DOWNLOADING`/`READY_TO_INSTALL` — with
  no Play Core types leaking past the module boundary. `UpdateAvailableBanner.kt` (`:feature:start`,
  new one-directional `implementation(project(":feature:system"))` dependency, same pattern as
  `:feature:applist` → `:feature:livetiles`) renders a thin dismissible strip pinned to the top of
  Start (not a `FirstRunHint`-style full-screen scrim, since this can recur every session) — "a new
  version of tileshell is available · update" while downloading, "update downloaded — restart to
  finish · restart" once ready (taps `completeUpdate()`, which restarts the app). Silent while
  `DOWNLOADING`. Gated off (`showUpdateBanner` in `StartScreen.kt`) whenever edit mode, the app
  list, an open folder, personalize, or quick search is showing. New `com.google.android.play:
  app-update-ktx` dependency (`playAppUpdate` version catalog entry); no new manifest permission
  (reuses the existing `INTERNET` grant). Build + tests green.
- **Post-S27 — notification package alias for OEM companion-service splits.** Debugged on a
  physical Samsung device: a "gallery" widget stack (Samsung Gallery + Google Photos, both
  pinned as LARGE tiles) wasn't showing a pending Gallery notification. Root cause: Samsung's
  Gallery "story"/highlights feature posts its notifications under a separate companion package
  (`com.samsung.storyservice`), not the Gallery app's own package (`com.sec.android.gallery3d`)
  — every notification-to-tile match in this app is by exact package name, so it silently found
  nothing. Fixed with a small, explicit alias table (`NOTIFICATION_PACKAGE_ALIASES` in
  `TileNotificationListenerService.kt`, `:feature:livetiles`): `StatusBarNotification.packageName`
  is remapped through it (`tilePackageName()`) before being grouped into badges/previews/images,
  so the story notification now surfaces on the Gallery tile. The remap only touches the grouping
  key — `NotificationActionRow.key` (used to actually cancel the notification on tap) still holds
  the real underlying key, so tap-to-open/clear is unaffected. Deliberately a tiny hardcoded table,
  not a heuristic — extend only for a confirmed, specific OEM split, per DECISIONS. Build + tests
  green.
- **Post-S27 — quick search follow-up: call/message/pin-to-start on contacts, recent/suggested.**
  Three additions to quick search (a fourth, photo search, was built then deliberately removed —
  see below), all UI-only (see DECISIONS "Quick search follow-up"):
  (1) **contact quick actions** — long-press a contact result (450ms, mirrors the app list's
  pin gesture) for a menu: "call"/"message" (`ACTION_DIAL`/`ACTION_SENDTO`, only shown once a
  number resolves via new `ContactsSource.primaryPhoneNumber`) and "pin to start"; a plain tap
  still opens the contact card. (2) **pin a contact to Start** — `LayoutRepository.pinContact`
  stores it as a plain `TileModel.App` with a blank `packageName` (like the weather/calendar
  liveOnly tiles) whose `activityName` encodes the contact's identity (new `ContactTile.encode`/
  `decode`, `:core:data`, unit-tested round-trip) — no schema change, and the tile gets merge/
  resize/drag/accent-override for free by reusing the App tile machinery. `AppTileContent` gained
  a `ContactTileFace` (photo full-bleed + name over a bottom scrim, or the "people" glyph over
  the tile's normal accent when there's no photo) and `onTileClick`/`launchFolderChild` reopen the
  contact card instead of the liveOnly weather/calendar fallback. Fixed a latent merge-dedup bug
  this surfaced: `TileMerge.mergeKey()` keyed blank-package tiles on `iconKey` alone, which is fine
  for weather/calendar/clock (one of each) but every contact shares the `"contact"` iconKey, so
  merging two would silently drop one — now also keys on `activityName`. (3) **recent searches +
  suggested apps** — new `RecentSearches` DataStore (`:core:data`, mirrors `RecentApps`) records
  each acted-on query (not abandoned/cancelled ones); before typing anything the overlay now shows
  up to 5 recent queries (tap to reuse, "×" to remove) and up to 5 frequently-launched apps (reuses
  `AppListFilter.topApps`, already tested) instead of being blank. **Photo search removed**: it
  shipped once (`MediaSearch.kt`, `READ_MEDIA_IMAGES`/`READ_EXTERNAL_STORAGE`) but Google Play's
  Photos and Videos Permissions policy requires a Play Console declaration to request either of
  those for Play Store distribution — deliberately dropped rather than take on that obligation for
  a personal-launcher feature; contacts/apps/web don't carry that requirement (`READ_CONTACTS`
  isn't one of Play's restricted-permission categories). Build + tests green (new
  `ContactTileTest`).
- **Post-S27 — quick search (two-finger swipe-down): apps, contacts, web.** New gesture entry
  point on Start, not in the WP prototype/spec — see DECISIONS "Quick search". A two-finger
  swipe-down (tracked in `StartScreen.kt`'s outer `pointerInput`, pure threshold check
  `isQuickSearchSwipe` in `QuickSearchGesture.kt`, unit-tested) opens `QuickSearchOverlay.kt`
  (`:feature:start`) — a top-slide-down overlay (mirrors `AboutSheet`'s bottom-sheet animation,
  direction negated) with a search box that shows up to 5 matching apps (`AppListFilter.filter`,
  reused as-is), up to 5 matching contacts (new `ContactsSource.searchContacts`, `:feature:livetiles`,
  via `ContactsContract.Contacts.CONTENT_FILTER_URI` — same lookup as Dialer/People), and a
  "search the web for '&lt;query&gt;'" row (reuses `launchWebSearch`, widened to `internal`).
  Tapping an app launches it (`AppLauncher.launch`); tapping a contact opens its contact card
  (`ContactsContract.Contacts.getLookupUri` + `ACTION_VIEW`). No new permission — contacts
  reuses the existing `READ_CONTACTS` grant (the people tile's), degrading to a single "allow
  contacts access" row when denied; apps/web still work either way. Gated off during edit mode,
  an open folder, or any personalize sub-sheet (`StartViewModel.searchOpen`/`openSearch()`/
  `closeSearch()`, closed from `goHome()`, same convention as `aboutOpen`/`backupOpen`). Hidden
  apps are excluded from the apps section. Build + tests green (new `QuickSearchGestureTest`).
- **Post-S27 — unpinned apps with pending notifications surface in the app list's "recent" section.** A notification badge is only ever visible on a Start tile — an app with a pending notification that isn't pinned to Start had nowhere to show it. `AppListViewModel` now derives `pinnedPackages` (top-level tiles + folder children, from `LayoutRepository.tiles`) and `notifiedPackages` (`NotificationCenter.snapshot.badges.keys - pinnedPackages`), folded into the existing `topApps` combine (now 5 flows) and passed to `AppListFilter.topApps`'s new `notifiedPackages` param: after the up-to-5 recent + up-to-5 newly-installed apps, any not-already-shown notified app is appended (pure, unit-tested — `AppListFilterTest`). `AppListScreen.kt`'s recent-section `AppRow` gained a `badgeCount` param rendering a small accent-coloured count pill (top-end of the icon, mirrors Start's `NotificationBadge`) and its `onTap` now calls `NotificationCenter.openAndClear(context, app.packageName)` first — opens the notification's content intent and clears it, falling back to a plain `AppLauncher.launch` when nothing is pending — matching the existing Start-tile tap pattern (`StartScreen.kt`'s `onTileClick`/`launchFolderChild`). `:feature:applist` gained a new `implementation(project(":feature:livetiles"))` dependency for `NotificationCenter` (one-directional; `:feature:livetiles` doesn't depend back). Build + tests green.
- **Post-S27 — hide / unhide apps from the app list.** Long-press an app row for a new "hide" action alongside pin/uninstall (`DropdownMenu` + `CustomAccessibilityAction`, `AppListScreen.kt`). Hidden packages persist in a new `HiddenApps` DataStore (`:core:data`, mirrors `RecentApps`) and are excluded from both the alphabetical list and the "recent" section (`AppListViewModel`'s `filteredApps`/`topApps` combines); hiding toasts with a pointer to where to undo it. A new "hidden apps" row under personalize's "app visibility" group opens `HiddenAppsSheet` (`:feature:personalize`) — lists every hidden app with a "show" action, following the existing `AboutSheet`/`BackupRestoreSheet` sub-sheet pattern (`StartViewModel.hiddenAppsOpen`/`openHiddenApps()`/`closeHiddenApps()`, closed from `goHome()`). Verified end-to-end on an emulator: hide → gone from list + toast → personalize → hidden apps → show → reappears in the list. Build + tests green.
- **Post-S27 — gallery live tile flips to show pending notifications.** The photos/gallery tile (`LiveFace.PHOTOS`, `flips=false`) resolves to the real gallery package via `APP_GALLERY` but never surfaced its notifications even though `NotificationCenter` already had the data. `PhotosTileFace` now self-flips (independent of the shared random flip scheduler, which still never touches this tile) between the photo slideshow and an Android-notification-style back face whenever the tile's package has an active notification (~4 s photos / ~3 s notification while `active`, gated to settle back on the slideshow when the live gate pauses); with nothing pending it behaves exactly as before. When no photos are picked at all there's no slideshow to flip back to, so a pending notification renders directly (no flip) instead of falling back to the static glyph. Build + tests green.
- **Post-S27 — wide tile stacks + folder overlay per-tile colour, full resize cycle.** `TileModel.Folder.isStack`/`stackSize` generalized: a folder is now a stack whenever every member is uniformly **WIDE or LARGE** (previously LARGE-only), so any folder can become a stack via the overlay's new "make stack · wide"/"make stack · large" shortcuts (plus a "keep as folder" bail-out) instead of only by merging two large tiles by hand. Folder children also gained a **full resize cycle** (small→medium→wide→large on 5/6-column grids, small↔medium on 4 cols, mirroring top-level tiles) and their own **colour picker** (`LayoutDao.updateFolderChildAccent`, same picker sheet pattern as top-level tiles) — previously folder children could only toggle small/medium with no palette control. Follow-up fixes landed the same session: stack members now keep their own per-tile colour while rotating (`StackTileContent` previously painted only the folder's own colour once behind the whole carousel, ignoring each member's `accentOverride`); merging a `liveOnly` tile (weather/calendar/clock with no resolved app — all share a blank identity) into an existing stack no longer silently drops it (`computeMerge` deduped by `"package/activity"`, colliding every liveOnly tile onto the same key; blank-package children now dedup on `iconKey` instead); calendar/weather tiles no longer clip their enlarged text at WIDE size (the "big text" sizing was keyed off `size == WIDE`, but WIDE and MEDIUM share the same 2-row height — only true LARGE has the extra room). Also fixed tapping a `liveOnly` folder child (weather/clock) from the mini-grid/overlay, which always attempted a direct `AppLauncher.launch` and errored instead of falling back to the live-tile intent top-level tiles already use. Build + tests green (new `TileModelStackTest`/`TileMergeTest` cases). Tagged `v1.5.1` (versionCode 61).
- **Post-S27 — app list search now clears on launch/back.** The search query typed into the app list persisted indefinitely across open/close cycles because `AppListScreen` is never disposed (the pager just translates it off-screen; see `renderAppList` in `StartScreen.kt`), so its default-scoped `AppListViewModel` — and its `_query` StateFlow — stayed alive with the old text. Fix: `AppListViewModel` gains `resetQuery()`; `AppListScreen.kt`'s two launch-tap handlers (`AppRow` `onTap` in the "recent" section and the alphabetical list) call it right before `AppLauncher.launch(...)`, and a new `visible: Boolean = true` param on `AppListScreen` drives `LaunchedEffect(visible) { if (!visible) viewModel.resetQuery() }`. `StartScreen.kt` now collects `viewModel.isAppList` (the *committed* open/close flag set only by `settleTo`'s post-animation call and the `homeRequests` collector — deliberately not the continuously-updating drag-derived `appListShown`, to avoid resetting mid-swipe) and passes it as `visible` into `AppListScreen`. Covers all three paths: tapping an app to launch it, back button/gesture, and swipe-back-to-Start. Verified on-device: search "camera" → tap Camera → home → reopen list → empty; search "weather" (no match) → back → reopen list → empty. Build + tests green.
- **Post-S27 — backup & restore polish: cloud-save hint, about entry, accent-tinted first-run hint.** `BackupRestoreSheet.kt` gains a tip below the export/restore rows: "save the exported file to google drive (or another cloud folder) so it's there to restore on your next device." `AboutSheet.kt` gains a "backup & restore" `FeatureGroup` (auto-save, layout history, manual snapshot, export/restore, the Drive tip) — the feature previously had no entry in "what you can do" at all. `FirstRunHint.kt` now takes an `accentId: String` param (`StartScreen.kt` passes `settings.accentId`) and tints its bold gesture-hint spans + "got it" action with the resolved accent colour instead of a fixed lavender-gray, so the card visually ties to the (now blue-by-default) tiles behind the scrim rather than reading as a generic dark dialog — matches the existing convention (`WallpaperNavRow`/`PermissionRow` etc. already colour their action text with `accent`). Verified on-device with a fresh install. Build + tests green.
- **Post-S27 — classic Nokia-blue first-run defaults + feature-brief hint.** A fresh install previously landed on the "aurora" gradient wallpaper with glass (translucent) tiles; changed `LauncherSettings` defaults (`core/data/settings/LauncherSettings.kt`) to `wallpaperId = "none"` (flat theme-bg fill, mirrors `Wallpapers.NONE_ID`) and `glass = false`, so first launch now renders solid `accentId = "blue"` (`#2B78E4`) tiles on a plain dark background — the classic Nokia Lumia/WP8 Start screen look. `accentId` itself was already `"blue"`/`#2B78E4`, so no change needed there; per-tile `colorId` on seeded seed tiles is legacy/unread for rendering (global `accentId` is the only colour input absent an explicit override), so this one settings-default change is sufficient — no seeding code touched. Only affects genuinely fresh installs (no settings file yet); existing users' persisted choices are untouched. Also expanded `FirstRunHint.kt` (`:feature:start`) with a new `featureText` paragraph (live tiles, feed, folders/widget stacks, personalization) shown above the existing gesture-hint text in the same one-time first-run card — still a single dismissible overlay, no new architecture. Verified end-to-end with `pm clear` to simulate a true fresh install. Build + tests green.
- **Post-S27 — one-sheet-at-a-time personalize navigation.** Sub-sheets opened from `PersonalizeSheet` (about/folders/backup) and from `BackupRestoreSheet` (layout history) used to stack visibly — since each sheet is less than full height with a full-screen scrim, the parent sheet stayed dimly visible behind/above the child, looking cluttered. `StartScreen.kt` now derives `personalizeVisible = personalizeOpen && !aboutOpen && !foldersOpen && !backupOpen` and `backupVisible = backupOpen && !historyOpen`, passed as each sheet's `visible` param instead of the raw ViewModel flag. A parent slides away the moment a child opens and slides back in when the child closes — for free, via each sheet's existing `BackHandler(enabled = visible)`, so Android back naturally unwinds one level at a time. Verified on-device. Build + tests green.
- **Post-S27 — backup & restore extracted into its own sub-sheet.** `PersonalizeSheet` had grown too long; the "backup & restore" group (layout history nav, auto-save toggle + frequency pills, save-now, file-transfer divider, export/restore rows — ~85 lines) is now a separate `BackupRestoreSheet.kt` (`:feature:personalize`), following the same pattern as `AboutSheet`/`LayoutHistorySheet`: its own slide-up sheet with a `ViewModel`-owned `backupOpen: StateFlow<Boolean>` + `openBackup()`/`closeBackup()` (`StartViewModel.kt`, alongside `aboutOpen`/`historyOpen`; wired into `goHome()`). `PersonalizeSheet` now just shows a single "manage backups ›" nav row (`onBackupRestore` callback) in its "backup & restore" `SettingGroup`, matching the existing "folders"/"about" row style. `WallpaperNavRow` (previously `private` in `PersonalizeSheet.kt`) is now `internal` so the new sheet file can reuse it. `StartScreen.kt` composes `BackupRestoreSheet` as a sibling to `AboutSheet`/`LayoutHistorySheet`, closing both `personalizeOpen` and `backupOpen` before `onSaveSnapshot` triggers the PixelCopy capture (so neither sheet is in the screenshot). Verified end-to-end on an emulator: sheet opens/stacks/closes correctly, "layout history" nav from within it opens `LayoutHistorySheet` on top showing the existing snapshot with its thumbnail. Build + tests green.
- **Post-S27 — auto-backup screenshot cache.** Auto-backup snapshots (`LayoutAutoBackupWorker`, `:feature:livetiles`) previously always had `screenshotPath = null` — the worker is a headless WorkManager job with no Activity/Window, and `captureSnapshotJpeg`'s `PixelCopy.request(activity.window, ...)` (`StartScreen.kt`) can only read from a live, on-screen window, so it could never be called from there (not a screen-on/off toggle — off-screen capture is structurally impossible). Fix: a new `CachedScreenshotPrefs` (`:core:data`, backed by the existing `tileshell.prefs` SharedPreferences) caches the most recent screenshot path + the layout's `contentHash` at capture time. `StartScreen` now opportunistically captures on `ON_PAUSE` (window still attached/visible then, unlike `ON_STOP`) via a `DisposableEffect` on the lifecycle, throttled to once per 10 min (`CachedScreenshotPrefs.claimAttempt`) since `ON_PAUSE` fires on every app switch; skipped mid-edit. `StartViewModel.cacheForegroundScreenshot` computes the hash and saves it, deleting the previously-cached file unless a saved history entry still references it. `LayoutAutoBackupWorker.doWork()` now calls `CachedScreenshotPrefs.pathFor(context, hash)` — reuses the cached screenshot only if its hash matches the layout being backed up right now, else stays `null` (a stale thumbnail would misrepresent the snapshot). Build + tests green.
- **Post-S27 — widget stack (merge two large tiles).** Any app can now be resized to LARGE on a 5/6-column grid (`AppCategories.allowsLargeTile` dropped the media/news restriction → `columns>=5`). Dropping a LARGE tile onto another LARGE tile (or onto an existing stack) forms a **widget stack**: a 3×3 folder whose members all stay LARGE, rendered as a swipeable carousel of full-size live tiles instead of an icon mini-grid. "Stack" is a **derived render mode**, not stored — `TileModel.Folder.isStack = children.isNotEmpty() && children.all { size == LARGE }`, so **no DB migration**. `computeMerge` keeps members LARGE + tile LARGE only when both sides are stackable (LARGE app or existing stack); any other merge is a normal folder (members clamped to MEDIUM), which is also the reversion path. `StackTileContent` (`StartScreen.kt`) renders the current member via the existing `AppTileContent` at the tile's size (reusing every live face — music/notifications/etc.), auto-rotates every `STACK_ROTATE_MS` (3 s, gated by `liveActive`/edit/single-member); members **slide vertically** (`AnimatedContent`, direction = travel) so each reads as a distinct tile, with a thin right-edge scroll indicator. **Management via folder overlay**: tapping a stack (like any folder) opens the standard `FolderOverlay` — members can be dragged out (pull-out → re-pins to Start via `removeFolderChild`), reordered, or renamed; no resize/colour controls (`TileControls` gated off via `isStackTile`; `StartViewModel.resize` already no-ops for stacks). Reversion: resizing any member down (`resizeFolderChild`→`dao.collapseStackToFolder`: all children MEDIUM, tile WIDE) or merging in a non-large tile collapses it. Stack tile resize is a no-op. Edge: a 4-col `demoteLargeTiles` shrinks the stack tile to MEDIUM (renders as a smaller stack; one-way). Build + tests green (new `TileMergeTest`/`AppCategoriesTest` cases). See DECISIONS "Widget stack".
- **Post-S27 — landscape two-panel layout.** In landscape (`isLandscape` = `LocalConfiguration.orientation == ORIENTATION_LANDSCAPE`) the feed↔Start swipe is dropped and both render as side-by-side panels in a `Row` (50/50 `weight(1f)`): feed left (always `active=true`), Start right at half width (`widthPx/2f`) so the responsive grid stays portrait-sized instead of ballooning. The app list slides in over the **Start panel only** (its slide Box lives inside the right panel, translating by `panelWidthPx`). The `pager` val became `fun pagerModifier(pageWidthPx, lower)` so each layout drives the gesture with its own width + lower bound (portrait −1 reaches the feed; landscape 0). Page bodies hoisted into `renderStartPage(pageWidthPx)`/`renderAppList()`/`renderFeed(active)` composable lambdas shared by both layouts. Feed-off landscape fallback: Start centred at capped portrait width (`min(widthPx, 460dp)`), app list full width. `LaunchedEffect(isLandscape)` clamps `progress` to ≥0 on rotation. Caveat: tiled-wallpaper window mapping uses panel width as full screen (cosmetic, landscape + tiled mode only). Build + tests green. See DECISIONS "Landscape: two-panel layout".
- **Post-S27 — per-tile accent colour + tile colour from app icon.** Each tile can carry its own colour override independent of the global accent. In edit mode, tapping the palette icon on a selected tile opens an inline colour picker (`colorPickerFor` state in `StartScreen`) showing: the exact dominant colour extracted from the app's launcher icon, the nearest palette accent to that colour, and all 14 accent swatches. Stored as `accentOverride: String?` on `TileModel.App`, `TileModel.Folder`, and `FolderChild`; persisted via `LayoutRepository.setTileAccent` → `dao.updateTileAccent`. Render priority per tile: `accentOverride` → app-icon dominant colour (when `TileColorSource.APP_ICON`) → global `settings.accentId`. `rememberDominantIconColor(packageName, activityName)` decodes the launcher icon off-thread and extracts the dominant hue. `accentOverride` is preserved through folder merges, folder dissolves, and child pull-outs. A **"tile colour from app icon"** toggle in PersonalizeSheet switches `TileColorSource` between `GLOBAL_ACCENT` and `APP_ICON`; icon-derived colour is suppressed when a per-tile override is set. Folder overlay also uses each child's `accentOverride` (fixed in recent commits).
- **Post-S27 — adjustable tile spacing.** `tileGap: Float` added to `LauncherSettings` (default 3 dp, range 0–16 dp, persisted in the flat DataStore codec). A "tile spacing" slider in `PersonalizeSheet`'s tile style group passes the value as `tileGapPx` to `DenseTileGrid` and `editDragGesture` on the Start screen. Spacing is suppressed (forced to the prototype default) when "wallpaper behind tiles" is on, so wider gaps never fragment the show-through wallpaper. The folder overlay now also inherits `tileGap` from settings (folder overlay gap fix, same session as personalisation reorganisation).
- **Post-S27 — personalisation UX fixes.** Two fixes to `StartScreen` + `PersonalizeSheet`: (1) **folder overlay gap** — `FolderOverlay` now accepts `tileGap: Float` passed from `settings.tileGap` at the call site; `tileGapPx` is computed from density and forwarded to both `editDragGesture` and `DenseTileGrid` inside the overlay, so the folder grid respects the user's spacing setting instead of always using the prototype default 3 px. (2) **personalisation sheet reorganisation** — sections reordered into a logical flow (theme → accent colour → wallpaper → tile style → typography → grid columns → live tiles → live photos → folders → permissions → notifications → system → about); the formerly ungrouped glass/blur/tiled-wallpaper toggles and the standalone "tile transparency" section are merged into the "tile style" group (transparency slider sits directly below the transparent tiles toggle); corner radius slider gains a "corner radius" label; "reset tile style" moves to the bottom of the tile style group; "reset start layout" row and its `onResetLayout` parameter are removed entirely; "folders" moved above "permissions". Build green.
- **Post-S27 — bing daily wallpaper.** New "bing daily wallpaper" toggle in `PersonalizeSheet`'s wallpaper group. When on, `BingWallpaperWorker` (`:feature:livetiles`, mirrors `WeatherRefreshWorker`) fetches Microsoft's image-of-the-day JSON (`HPImageArchive.aspx?format=js&idx=0&n=1&mkt=<locale>`), downloads the JPEG into `filesDir/bing_wallpaper.jpg`, and writes its `file://` URI (with a cache-busting `?v=<ts>` query) into `customWallpaperUri` via `SettingsRepository.setBingImage` — so the existing custom-wallpaper render path shows it with no new rendering code. New `bingWallpaper: Boolean` flag in `LauncherSettings`/`SettingsCodec`; selecting a gradient/own-photo/none clears it. Scheduling: daily periodic (24 h, network constraint, KEEP) + immediate one-off on enable; `ensureScheduled` re-armed from `StartScreen` on every launch while on, `cancel` on disable. Pure `parseBingImageUrl`/`bingMarket` unit-tested; codec round-trip test extended. **Adjust + history (follow-up):** the wallpaper group gains a **"recent bing wallpapers › browse"** row opening `BingHistorySheet` (`:feature:start`) — a slide-up grid of the last ~8 days (`fetchBingImages` merges idx 0/8, `parseBingImages` resolves full+thumb URLs, `rememberRemoteImage` loads thumbs); tapping one calls `BingWallpaperWorker.applyImage` (input-data `KEY_IMAGE_URL` → downloads + `setCustomWallpaper`, pinning that day and turning daily mode off). And an **"adjust position › reframe"** row (shown when a photo/Bing image is active) reopens `WallpaperCropOverlay` seeded from the saved focal point, writing alignment only via `setWallpaperAlignment` (image/daily-mode untouched). `setBingImage` no longer resets alignment, so framing persists across daily refreshes. The bing-off path now also `cancel`s the worker from `StartScreen`. Pure `parseBingImages`/`bingDateLabel` unit-tested. **Build run on GitHub Actions CI (`.github/workflows/build-apk.yml`) — `dl.google.com` is blocked in the dev sandbox (403), so verify Gradle there or locally.**
- **Post-S27 — about screen.** `AboutSheet` added to `:feature:personalize` — a slide-up bottom sheet (same animation + tokens as `PersonalizeSheet`) with two sections: **what you can do** (7 feature groups: start screen, feed & news, widgets, live tiles, personalization, screen lock, accessibility — bulleted plain-language list) and **built with** (dev stack cards + module list + © footer). Version reads live from `PackageManager.getPackageInfo` — no BuildConfig needed. Triggered via a new "about · features & info ›" row at the bottom of `PersonalizeSheet` (`onAbout` callback → `StartViewModel.openAbout()`/`closeAbout()`, `aboutOpen: StateFlow<Boolean>`). Build green.
- **Post-S27 — screen lock.** Long-press the settings gear icon on the Start screen to lock the device. API 29+: `LockAccessibilityService` issues `GLOBAL_ACTION_LOCK_SCREEN` — preserves biometric unlock. API 26–28 fallback: `LockAdminReceiver` (DevicePolicyManager.lockNow()) — clears PIN. Two-path setup: accessibility service settings or device admin activation. Wired in `StartScreen` as `onLockScreen` callback on the gear long-press. See recent commits (`feat: long-press settings gear to lock screen`, `fix: use AccessibilityService lock to preserve biometric unlock`).
- **Post-S27 — feed page (glance + news).** Third pager position (−1, swipe right from Start). `FeedPage` composable in `:feature:start` hosts two tabs: **glance** (Google search pill, date + live 12-hour clock, `WeatherCard` with live Open-Meteo data, `AgendaCard` for upcoming calendar events, `NowPlayingCard` with album art + prev/play-pause/next transport controls, widget slot) and **news** (RSS article list with thumbnail, source, time-ago via `ArticleCard`). `FeedSettingsSheet` manages per-category + per-feed toggles and custom URL entry. `feedEnabled` setting (default on); when disabled the pager hides the −1 page entirely. Media poll interval on feed: 1.5 s (vs 2 s on Start). Start suspends live-tile flip scheduler while the feed is the foreground page.
- **Post-S27 — RSS/Atom feed engine.** `RssFeed.kt` is a pure RSS 2.0 + Atom parser (javax.xml DOM, namespace-unaware). Extracts title, link, source/channel, category, image, and published time. Helpers: `parseFeedDate` (RFC-822 + RFC-3339), `stripHtml`, `feedAgo` (now/Xm/Xh/Xd). `FeedStore` persists articles + per-feed settings in a DataStore (`news_feed.pb`, tolerant tab-delimited codec). `FeedRefreshWorker` (CoroutineWorker) runs as a unique 30-min periodic job + immediate one-off; dedupes by link, newest-first, caps at 40 articles. 10 India feeds seeded by default: The Hindu, NDTV, Indian Express, Gadgets 360, TOI Tech, ESPNcricinfo, NDTV Sports, Moneycontrol, ET Markets, NDTV Food + Google News aggregator. 8 categories: nation, state, entertainment, cricket, sports, tech, business, food, custom. Remote image loading via `HttpURLConnection` (follows redirects, upgrades http→https, browser-like User-Agent, `LruCache`). All guarded with `runCatching`. Feed categories + custom feed URLs configurable from `FeedSettingsSheet` in the personalize sheet and directly from the feed tab header.
- **Post-S27 — Android widget hosting.** `FeedAppWidgetHost` (custom `AppWidgetHost`) lives on the feed/glance tab. `FeedWidgetHostView` detects long-press without blocking widget tap events. Supports multiple widgets (list of `HostedWidget(widgetId, heightDp)`). In-app widget picker dialog shows provider preview + label; binds via `ACTION_APPWIDGET_PICK` or `ACTION_APPWIDGET_BIND` fallback. Optional configure activity invoked after binding. Vertical resize by drag (±24 dp steps, 72–720 dp range). Long-press reveals an edit overlay (edit/remove buttons + drag handle). Default heights from provider `minHeight` clamped 96–480 dp (taller for calendar/collection widgets). Persisted in `WidgetStore` DataStore (`widget_store.pb`). Uninstalled providers self-remove on next load (error-guarded).
- **Post-S27 — tile style personalization.** `PersonalizeSheet` exposes three additional style controls: **corner radius** slider (0–20 dp, stored as `cornerRadius: Float` in `LauncherSettings`, clamped to 0..20f by `SettingsCodec`, injected via `LocalTileCornerRadius`); **gradient fill** toggle (flat solid accent vs per-tile gradient, `TileFill.FLAT`/`GRADIENT`, stored as `tileFill`); **typography** selector (System / Outfit / Nunito, `FontStyle` enum, injected via `LocalTileFont`). All three settings are persisted in the flat Proto DataStore codec alongside existing keys and applied live without restart.
- **Post-S27 — tiled wallpaper (show-through) mode.** Toggled via "wallpaper behind tiles" in personalize. When on, the background is a solid dark fill (`#0A0A0D`) and each tile draws its wallpaper as a screen-anchored window — gradient layers shift by `−tileOrigin` so the wallpaper appears fixed to the screen while tiles scroll over it (parallax-correct). `wallpaperWindow()` handles gradients; `photoWindow()` handles custom photos (cover-scaled, clipped to the tile rect). A 1 px hairline (`#66000000`) separates adjacent windows. Accent tiles still render their per-tile colour in tiled mode. Glass mode is suppressed when tiled wallpaper is active.
- **S27 — accessibility + compatibility (release candidate, tag `v0.9`).** TalkBack: each tile is a single `clearAndSetSemantics` button (name + unread count; launch/open `onClick`) with the drag-only edit ops as `CustomAccessibilityAction`s (resize/unpin/move back-forward/done; activate = select; "customize" enters edit); edit label adds size + selection. `AppRow` gains launch `onClick` + "pin to start" custom action. 48dp targets (chevron 40→48, folder close 34→48 + real `clickable`, edit-bar `defaultMinSize(48,48)`). Animations-off: `rememberJigglePhase` returns 0 when `ANIMATOR_DURATION_SCALE==0` (transient anims already honour `MotionDurationScale`; flips gated by `liveActive`). `displayCutoutPadding()` on Start + app-list columns. Font scale ✓ to 1.3×. RTL: standard layouts mirror via `LayoutDirection`; the dense grid stays LTR by design (absolute-offset packing). Pure `tileAccessibilityLabel` unit-tested; verified on emulator via the a11y node dump. See DECISIONS S27.
- Post-S26: **single tile colour (accent, default blue) + sticky folder-merge + calendar date-only + resize/clock/edit fixes.** Start tiles render `settings.accentId` not per-tile `colorId`; `heldAsMergeTarget` holds a merge target while the finger stays on the tile; calendar tile dropped the time; resize cycle medium→small→wide→medium (wraps back to medium, per `TileSize.next()`); clock time restored to 64/42px non-clipping; edit-mode tap switches selection / open space exits. See DECISIONS "Post-S24 follow-up" + S26.
- S26 — **performance.** `:macrobenchmark` module (baseline-profile plugin on `:app` + profileinstaller, `<profileable>`); cold start ≈260 ms (≤800 ms budget) with a shipped baseline profile; recomposition audit via `compose_stability.conf` (tiles `restartable skippable`); bitmap downsampling already sound. Jank percentiles need a physical device. See DECISIONS S26.
- Post-S24: **now-playing on music app tiles + bigger clock + distinct people photos.** New process-wide `MediaCenter` (StateFlow package→`NowPlaying`) published by a single `MediaSessionsEffect` on Start (one `MediaSessionManager` listener + poll, replacing per-tile listeners). `MusicTileFace` reads it + takes optional `packageName`: dedicated music tile = null (any playing); generic app tiles pass their package so **Apple Music / YT Music tiles show their own now-playing**. `face == null` branch falls through now-playing→notification→static. Clock time bumped to 84 sp wide / 54 sp medium. People mosaic refresh rotates in only **off-screen** contacts (no repeated photos; disabled when ≤cellCount contacts). See DECISIONS "S24 follow-up".
- Post-S24: **app icon on notification tiles + calendar AM/PM time.** Live notification tiles (mail/messages `ConversationTileFace` + generic `NotificationTileFace`) now draw the posting app's launcher icon (18 dp, top-left; badge stays top-right) via new `rememberAppIconBitmap`/`AppIconCorner` (decodes `getApplicationIcon` off-thread; package visible via LAUNCHER `<queries>`). Calendar date face shows `"<month> · <h:mm AM/PM>"` — pure unit-tested `formatClock12` folded into `calendarToday(...)`; the date/time loop now ticks on the **minute boundary** (events still poll every 5 min). See DECISIONS "S24 follow-up".
- Post-S24: **drop large size + photos-only people tile.** `TileSize` reduced to SMALL/MEDIUM/WIDE (resize cycle small→medium→wide→small); default photos tile LARGE→WIDE; legacy `LARGE` rows decode to MEDIUM via the Room converter fallback (no migration). People mosaic now shows **profile photos only, randomly** — `queryContacts` filters to contacts with a `PHOTO_THUMBNAIL_URI`, `Person.photoUri` non-null, initial mosaic `shuffled()`; avatar renders the photo (plain tint while loading, **never initials**); degrades to glyph when no contact has a photo. Verified mail/messages faces (bind to the tile's package, show latest sender/snippet + unread/new count + badge — gated on notification access) and the photos slideshow (≥2 picked photos + live tiles active) are correct. See DECISIONS "S24 follow-up".
- Post-S24: **live location-specific weather (FR-2).** Real forecasts from `OpenMeteoWeatherProvider` (free, no API key) via `HttpURLConnection` + `org.json` — current temp + WMO `weather_code` + today's high/low + precip chance for the resolved coords. `WeatherRefreshWorker` now uses it (was `SampleWeatherProvider`); a coarse fix is **reverse-geocoded** with Android `Geocoder` for the **location name** (shown on both tile faces), a typed city is forward-geocoded by Open-Meteo. Pure parsers (`parseOpenMeteoForecast`/`parseOpenMeteoGeocode`/`weatherCodeToCondition`/`weatherDetail`) unit-tested with real `org.json` (`testImplementation` added). New `INTERNET` permission. **Tap:** blank-package weather tile opens `google.com/search?q=weather` (like the calendar tap fallback). See DECISIONS "S24 follow-up".
- Post-S24: **drag an app out of a folder (FR-4) + calendar fixes (FR-2).** Folder overlay children now support a pull-out **drag** (`detectDragGesturesAfterLongPress`): long-press lifts the tile, releasing it >~70% of a tile away from its slot calls `onPullOut` → `viewModel.removeFolderChild(folderId, child)`; a quick tap still launches. `LayoutDao.removeFolderChild` now **re-pins** the removed app as a fresh Start tile (`newTileId`/`newTileColorId` from the repo, like `pinApp`) before collapsing the folder (≥2 left renumber/keep; 1 left dissolve in place to survivor; 0 left delete tile+meta) — pulling an app out returns it to Start instead of deleting it. **Calendar open:** `roleFor("calendar")` resolves via `ACTION_VIEW content://com.android.calendar/time` (more reliable than `APP_CALENDAR`); `onTileClick` also fires that VIEW intent as a fallback for a blank-package calendar tile. **Calendar tile date:** `CalendarTileFace` always renders a today's-date face (lowercase weekday + big day number + month, no permission needed) and flips to the next event only when READ_CALENDAR is granted + an event exists; pure `calendarToday(...)` unit-tested. No schema change. See DECISIONS "S24 follow-up".
- Last completed session: S24 — music tile + degradation matrix (Phase 5, FR-2.3 — **feature complete, tag `v0.5`**). `LiveFace` gains `MUSIC` (flippable; icon key `music`). **Music:** `MusicTileFace` binds to the active media session via `MediaSessionManager.getActiveSessions(component)` using our notification-listener `ComponentName` as the access token (no new permission — same grant as badges/faces); prefers a `STATE_PLAYING` controller else the first priority-ordered one. A `DisposableEffect` registers `OnActiveSessionsChangedListener`; a light 2 s `LaunchedEffect` poll (gated on `active`) catches in-session track/playback changes that don't fire the callback. Front = gated EQ bars (5 bars step every 240 ms only while `active && playing`, else flat) + title/artist; back = "paused / tap to resume". Pure, unit-tested `nowPlayingFrom(title, artist, state)` (trim, "now playing" placeholder, playing = playing|buffering, null when no title+artist). All manager calls `runCatching`-guarded → denied access falls back to the static glyph. **Notification tiles for all other apps (FR-2.3):** new `NotificationTileFace` generalises the mail/messages face — any medium+ app tile with no dedicated `LiveFace` whose package has an active notification shows the newest sender + snippet (same `NotificationCenter` snapshot), else the static glyph; wired in `AppTileContent`'s `face == null` branch (size ≠ small). It doesn't flip (badge carries the count; not in the flip scheduler's `liveIds`) and isn't gated by `liveActive`. **Weather + calendar at first run:** `DefaultTile.liveOnly` marks the two self-contained live tiles so the `LayoutSeeder` seeds them even when their role doesn't resolve (weather has no role; `APP_CALENDAR` may be absent), using a blank inert launch component (`onTileClick` no-ops a blank package — no error toast); a resolvable role is still preferred so tapping opens the app. **Degradation matrix verified:** all permissions denied → every face routes through its `fallback` static glyph, empty notification snapshot → no badges, all provider/manager calls guarded → zero crashes; no code gaps found. Build + all unit tests green (10 new tests: music mapping/formatter, liveOnly seeding). See DECISIONS S24.
- Previously: S23 — people + photos tiles (Phase 5, FR-2). `LiveFace` gains `PEOPLE` (flippable) and `PHOTOS` (the only `flips=false` face → excluded from the flip scheduler, the prototype `data-noflip`); icon keys `people`/`photos`. **People:** `PeopleTileFace` requests `READ_CONTACTS` once via `rememberOptInPermission`, `queryContacts` reads ≤12 distinct contacts (name + `PHOTO_THUMBNAIL_URI`) from `ContactsContract`; mosaic is 2×2 at medium / 4×2 at wide+large; while the live gate is active a gated loop swaps **one random cell every 2.1 s** (prototype `peopleStep`) via per-cell `Crossfade(tween 300)`; back face = one large avatar + "<first> posted". Pure, unit-tested `mosaicCells` (cycles to fill cells) + `colorFor` (deterministic initials tint); avatar shows the contact photo if present else initials. **Photos:** `PhotosTileFace` reads `PhotosStore` (own DataStore `photos_tile.pb`, newline URI codec à la WeatherCache) and cross-fades every 3.0 s (`Crossfade(tween 800)`, prototype `slideshowStep`) while active, with a bottom-left shadowed "photos" label; never flips. Photos picked via a new personalize "live photos · choose photos" row launching `OpenMultipleDocuments` (persistable grant, S18-consistent) → `PhotosStore.setUris`. `rememberTileBitmap` decodes content URIs off-thread, down-sampled (`sampleSizeFor`, unit-tested) to tile size. **Degrade:** contacts denied / no contacts, or no photos picked → static glyph. New `READ_CONTACTS` permission in the app manifest. Build + all unit tests green (13 new livetiles tests: mosaic fill, avatar colour, photos codec, sample size, people/photos mapping). See DECISIONS S23.
- Previously: S22 — notification listener: badges + mail/messages (Phase 5, FR-1.2 / FR-2). `TileNotificationListenerService` (declared in the `:feature:livetiles` library manifest so it merges into `:app`; `BIND_NOTIFICATION_LISTENER_SERVICE` + the listener intent-filter) recomputes the whole picture from `getActiveNotifications()` on every connect/post/removal and publishes a `NotificationSnapshot` to the process-wide `NotificationCenter` `StateFlow`. Pure, unit-tested `summarizeNotifications` drops ongoing (`!isClearable`) + group-summary rows, then counts remaining notifications per package (badge) and keeps the newest as the conversation preview (sender/snippet/count). **Badges (FR-1.2):** Start collects the snapshot; `TileView` overlays a `NotificationBadge` pill on app tiles keyed by `tile.packageName` (prototype `.badge`: 22dp / 18dp small, white-on-dark / inverted on light, `>99`→`99+`). **Mail/messages faces (FR-2):** `LiveFace` gains `MAIL`/`MESSAGES` (icon keys `mail`/`messages`, both flippable); `ConversationTileFace` binds to the tile's *own* package (no default-app resolution), front = sender avatar + snippet, back = count with "unread"/"new". **Opt-in:** notification access isn't a runtime permission, so the personalize sheet gains a "notifications" row deep-linking to `Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS`; `rememberNotificationAccess` re-checks `getEnabledListenerPackages` on `ON_RESUME`. **Degrade/opt-out:** access off / listener disconnected → empty snapshot → no badges + faces fall back to the static glyph. **Reconnect:** `onListenerDisconnected` clears + `requestRebind`s; `onListenerConnected` republishes. Build + all unit tests green (13 new livetiles tests: summary aggregation, initials, mail/messages mapping). See DECISIONS S22.
- Previously: S21 — weather + calendar tiles (Phase 5, FR-2). `LiveFace` now maps `weather`→`WEATHER` and `calendar`→`CALENDAR` (both flippable; mapping stays permission-agnostic). **Calendar:** `queryUpcomingEvents` reads the next two events from `CalendarContract.Instances` (36-h window); `CalendarTileFace` requests `READ_CALENDAR` once via `rememberOptInPermission`, then re-queries every 5 min while the live gate is active (front = next event, back = following). Pure `eventTimeLine`/`calendarEvent` formatters (24-h start + compact `30m`/`1h`/`1h 30m`; all-day drops duration). **Weather:** `WeatherProvider` is a `fun interface` (offline `SampleWeatherProvider` returns the prototype 23°/partly cloudy/26-17/"rain by 6pm · 40%"); `WeatherRefreshWorker` (CoroutineWorker) is enqueued as a unique 30-min periodic job + immediate one-off, scheduled lazily from `WeatherTileFace` only when a weather tile shows. `resolveWeatherQuery` picks granted coarse location (best-effort `LocationManager.getLastKnownLocation`, no Play Services) → `manualCity` fallback → null (skip, static). Snapshot persisted in own DataStore `weather_cache.pb` via tolerant `WeatherCacheCodec` (S17-style). **Degrade:** both tiles take a `fallback` slot from `AppTileContent` (the static `StaticTileGlyph`) and render it when the permission is denied / no data cached. New permissions `READ_CALENDAR` + `ACCESS_COARSE_LOCATION` in the app manifest; new catalog dep `androidx-work-runtime-ktx`. Build + all unit tests green (16 new livetiles tests: weather format/query/codec, calendar format, LiveFace mapping). See DECISIONS S21.
- Previously: S20 — flip engine + clock tile (Phase 5 begins, live tiles). `:feature:livetiles` now has real sources: `LiveFace.forIconKey(iconKey, size)` maps a tile's monoline icon key to its live face (prototype `app.live`) — null for small tiles / unmapped keys (stays static); S20 ships `CLOCK` only. `FlipTile` is a real X-axis 3D flip (`rotationX` 0→180, shallow `cameraDistance`, faces swap at 90°, back counter-rotated), 500 ms / `cubic-bezier(.5,.05,.2,1)` — chosen over the prototype's `translateY` slide (DECISIONS S20). `rememberFlipState(liveIds, active)` runs the prototype `setInterval(flipOne, 2600)` as a gated `LaunchedEffect` loop toggling one random flippable tile/2.6 s (prunes scrolled-out ids). `rememberLiveTilesActive(suspended)` ANDs the caller's suspend flag (edit mode, app-list >50%, open folder/personalize) with three live system signals — lifecycle resumed, battery saver off (`ACTION_POWER_SAVE_MODE_CHANGED`), animator duration scale ≠ 0 (`ContentObserver`). `ClockTileFace` renders front (time/weekday/date) + back (date/alarm) per FR-2.1, ticking on the minute boundary while active; `clockFace(...)` is a pure, unit-tested formatter (24-hour, unpadded hours, lowercase names; `alarm` is a placeholder). `:feature:start` depends on `:feature:livetiles` and renders the clock face via `AppTileContent`. Build + all unit tests green (11 new livetiles tests).
- Previously: S19 — persistence hardening + first run (Phase 4 complete, tag `v0.4`). All Start-layout writes in `StartViewModel` now run on a single-thread `Dispatchers.IO.limitedParallelism(1)` `writeContext` (serialized, ordered, non-interleaving over the already-`@Transaction` DAO ops); reorder commits are **debounced 120 ms** via a `DROP_OLDEST` `MutableSharedFlow` → `.debounce()` collector (resize/unpin/merge/rename/reset/prune write immediately). `TileShellDatabase.build()` is now **corruption-safe**: `fallbackToDestructiveMigration()` for schema/downgrade mismatch + a force-open of `openHelper.readableDatabase` at startup, and an explicit `deleteDatabase` + rebuild on an unrecoverable `SQLiteException` — the DB always comes up (empty if wiped) and `seedIfEmpty()` re-seeds the WP default; settings live in a separate DataStore file, unaffected. New `FirstRunHint` composable in `:feature:start` shows the prototype `.hint` text (same bolded spans) as a one-time bottom card over Start, gated by a `first_run_hint_shown` flag in `tileshell.prefs`. `MainActivity` default-launcher prompt polished (early-return when already HOME, record the ask before launching, `runCatching` the launch). New `docs/RESTORE-CHECKLIST.md` captures the manual kill/reboot/corruption verification steps. Build + all unit tests green; checklist executed manually on device (not CI).
- Previously: S18 — glass, blur, wallpapers (FR-7). `LauncherSettings` grew `glass`/`transparency`/`blur`/`wallpaperId`/`customWallpaperUri`; `PersonalizeSheet` renders the full prototype groups (transparent-tiles + blur pill toggles, transparency `Slider`, 6-gradient wallpaper row + custom-photo picker, reset-layout). `WallpaperBackground` draws gradient or custom photo with optional `blur(18dp)`+scale 1.12. Glass mode swaps Start tile fill for `Glass.fill(dark, transparency)` + inset `glassLine` + per-tile accent dot on small tiles. Custom wallpaper via `ACTION_OPEN_DOCUMENT` (persistable URI). S17 added the theme/accent sheet + the flat `key=value` settings codec; see DECISIONS S17/S18.
- Next session: feature complete through S27 + post-S27 additions (feed page, widget hosting, RSS engine, tiled wallpaper, tile style controls, screen lock, about sheet). Phase 0–4 (S1–S19) done + S20–S27; `v0.4`/`v0.5` tagged earlier, **`v0.9` tagged (release candidate)**. Remaining polish: manual-city UI, alarm provider, glass+light live text colours, folder badge aggregation, on-device jank numbers (macrobenchmark needs a physical device), optional RTL grid mirroring.
- Known issues: the people mosaic **queries contacts once per grant** (no live re-query as contacts change — fine for a launcher; revisit if stale); ordering is alphabetical (`DISPLAY_NAME_PRIMARY ASC`), not by frequency/starred. The cell refresh uses a **`Crossfade`** rather than the prototype's fade-out-then-scale-bounce (cosmetic; reads the same). Photos tile **decodes per visible step** (no decoded-bitmap cache across slides) — acceptable for a handful of picked photos; a revoked/deleted photo URI shows the tile's accent fill for that step rather than the static glyph (only an *empty* selection degrades to static). The people/photos opt-in (contacts ask, photos picker) follows the same **one-shot-per-process** ask as calendar/weather. notification **badges sit on app tiles only** — folder tiles don't aggregate child badge counts this session (revisit if a folder of mail/chat apps should sum). The mail/messages face reads the **tile's own package**, so a tile pinned for a non-mail app but given the `mail` icon key would show that app's notifications (never happens in the default layout). The notification **count is "active dismissable notifications," not a true unread count** — apps that don't post-per-item (e.g. one collapsed summary) under-count; good enough for FR-1.2. `ConversationTileFace` shows live content whenever the snapshot has data — it is **not gated by `liveActive`** (badges/mail shouldn't pause); only the *flip* is gated (via the scheduler's `liveIds`). live face/badge text colours don't yet adapt to glass+light (badge pill does invert by theme; face text stays white — same caveat as S21). weather has **no manual-city entry UI** yet — without a coarse-location grant or a set city the weather tile stays static (faithful opt-in; the `manualCity` plumbing exists in `WeatherCache`, settings UI deferred). Weather uses `OpenMeteoWeatherProvider` (real forecasts, free, no key) — `SampleWeatherProvider` exists for offline/test builds only. The opt-in permission ask is **one-shot per process** (`rememberSaveable`); a denial isn't re-prompted until the next process — a settings re-prompt is a later pass. Calendar/weather degraded (static) tiles still sit in `liveIds` so the flip scheduler toggles their flip state — harmless no-op since the fallback ignores `flipped`. live face text is `Color.White` regardless of glass/light theme (matches the existing static `AppTileContent`; revisit when glass + light + live overlap looks off). The clock `alarm` value is a static "7:00" placeholder until an alarm provider lands. A clock tile dragged into a folder would render the live clock face (folder children reuse `AppTileContent`); harmless and never happens in the default layout. pre-Q (API 26–28) default-launcher prompt falls back to Settings ACTION_HOME_SETTINGS; isDefault uses RoleManager on Q+, resolveActivity heuristic below. Wallpaper radial layers approximate the CSS ellipse radius with a circle (reads identically). Wallpaper `blur(18dp)` is a RenderEffect → no-op below API 31 (same as folder overlay). Custom-wallpaper persistable grant is best-effort (`runCatching`); a revoked/deleted URI falls back to the selected gradient. `app_cache` table + DAO ops defined but not yet populated (S9). `:core:design` keeps a separate private preview-only size enum (intentional). Tiles for non-default/pinned apps with no role have a null `iconKey` → fall back to the generic "app" glyph (real-app-icon fallback not implemented; revisit if mixing looks off). Room DB is schema **v5** with four migrations (1→2 iconKey, 2→3 child size, 3→4 tile accentOverride, 4→5 child accentOverride); fresh installs create v5 directly; all four migrations are wired in `TileShellDatabase.MIGRATIONS`. The music **EQ bars are random levels, not a real audio spectrum** (no `Visualizer`/audio-record permission — cosmetic, matches the prototype). The music tile **polls every 2 s while active even with no session** (sets the same null repeatedly — no recomposition; cheap). The generic `NotificationTileFace` applies to **folder children at MEDIUM** too (they reuse `AppTileContent`) — harmless, degrades to the glyph when the child app has nothing pending. Self-contained `liveOnly` tiles (weather/calendar with no resolved app) carry a **blank package**; the launcher's package-removed pruning can't match them (correct — there's no app to track) and tapping is inert. The music tile's media binding reads the **first/playing session only** — a second background player isn't shown (faithful to a single now-playing tile). Feed page **RSS images load on demand** with no pre-fetch — first scroll may show placeholders briefly; the `LruCache` warms up as articles are viewed. Widget host **does not survive process death** without the DataStore — on a fresh cold start `WidgetStore` is re-read and widgets re-bound, which can cause a brief blank slot. Feed **article read-state is not tracked** — all articles appear unread on every refresh. **Gradient tile fill is fully wired**: when `tileFill == GRADIENT`, `TileView` paints `tileGradientBrush(accent)` (a diagonal accent gradient, +15% light → −30% dark; `core/design/TileStyle.kt`) instead of the flat `background(accent)`; the gradient shades whichever colour wins the per-tile priority chain (`accentOverride` → app-icon dominant → global `accentId`). The **screen lock accessibility service** requires a one-time manual enable in Android Settings → Accessibility; the launcher cannot prompt for it directly (OS restriction).
