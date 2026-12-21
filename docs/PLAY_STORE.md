# TileShell — Play Store Listing & Data Safety

*Release notes and checklist for v6.0.0 added 2026-12-21 (listing texts unchanged since 5.6.0). Earlier: updated for v5.5.0 (everything since 5.0.0; 5.1.0 and 5.2.0 were burned in Play, 5.3.0 is live) — listing texts refreshed 2026-10-11; release notes and checklist below*

---

## Store Listing

### App name
`TileShell Launcher + Widgets`

*(Play Store listing title only — the on-device app/icon label stays "TileShell,"
unchanged, since that's a separate `android:label` change with much broader
visible impact for existing users and wasn't part of this ask.)*

### Short description (80 chars max)
`Windows Phone style launcher with live tiles and full screen hubs`

*(65 characters. Words only: no hyphens, dashes, ampersands, symbols, emoji or commas. Play said it cannot promote an app whose short description has them (rejection, 2026-10-08); this one has none, so it should not trip that check again. Updated 2026-10-11.)*

### Full description (4 000 chars max)

*Updated 2026-11-06 for 5.6.0 (adds the Keyboard (beta) section; trimmed two sentences to fit). Written against the two earlier rejections and Play's metadata policy: the optional Accessibility Service is disclosed in its own section and names exactly the three actions it performs (rejection 2026-10-08); headings are plain words with no star symbols, no ALL CAPS gimmicks, no repeated keywords and no claims that are not in the app; a line says TileShell is independent of Microsoft; every feature that reads notifications, messages or usage says so. If Play objects again, shorten the hubs list first.*

```
TileShell is a launcher for Android that recreates the Start screen of Windows Phone and Windows 10 Mobile. It is an independent app and is not affiliated with or endorsed by Microsoft.

Start screen
Live tiles in 4, 5 or 6 columns: small, medium, wide and large. Drag to rearrange, merge tiles into folders or widget stacks, resize, recolour or unpin. Press and hold a tile for quick actions: the app's own shortcuts, size and colour, move, app info, and for a notification, reply, mark read or open. Prefer icons? Switch to the Icons home style with your choice of icon shape.

Hubs
Tap a tile to open its full screen hub with swipeable pages:
• Weather: now, hourly, daily, UV, sunrise and sunset
• Music: your library and playlists, podcasts and internet radio, also in Android Auto
• Calendar: events by day, week and month
• People: chats, SMS and mail in one list with inline reply
• Productivity: next meeting with a join button, notes and tasks
• Markets and Sports: your watchlist, indices, live scores and results
• News: top stories, topics, saved stories and live tv
• Clock: alarms, world clocks, timers, stopwatch and timer sets
• Shopping: orders on their way, deals and past orders
• Health: steps today and this week
• Battery: drain, time left and screen time per app
• Money: bank, UPI and card messages, bills by due date, locked with your fingerprint

News in your language
Choose countries or languages for the news feed: Hindi, Marathi, Gujarati, Bengali, Tamil, Telugu, Kannada, Malayalam, Punjabi, Odia, Urdu, Assamese and Chinese, plus India, China, Hong Kong, Taiwan and many other countries.

Panchang
Tithi, paksha, nakshatra, sunrise and moonrise, with festivals, Ekadashi, Sankashti and eclipses, in English, Hindi, Marathi, Gujarati, Tamil, Malayalam, Kannada or Telugu.

Live tiles and widgets
Tiles flip like the originals: clock, weather, next event, now playing, contact photos, photos and notification previews. They pause in battery saver. Fourteen real home screen widgets work with any launcher. Merge same size tiles or widgets into a swipeable stack.

Everything else
A feed page with a greeting, agenda and news. A quick panel with resizable toggles and a quick search for apps, contacts and the web. An app list with an A to Z jump grid, a back and search rail and an optional square tile style. Fourteen accents, wallpaper colours, dark and light themes, glass or widget card tiles, photo, slideshow or daily wallpapers. Backup to your phone or to a file.

Keyboard (beta)
An optional Windows Phone style keyboard in your accent colour: wordflow swipe typing, suggestions, emoji, clipboard history, and Marathi and Hindi typing in English letters or on Devanagari keys. It never goes online.

Notification access (optional)
If you allow it, TileShell reads notifications on your phone to show badges and previews on tiles, to list messages in People, and to read order updates and bank messages for the Shopping and Money hubs. This stays on your phone. Everything else works without it.

Accessibility Service (optional)
TileShell offers an optional Accessibility Service, off until you turn it on in Android Settings after an in app explanation. It is not an assistive technology app. It is used only to perform three system actions you ask for, as a launcher feature:
• Lock the screen: the quick panel lock tile
• Open recent apps: the dock button
• Open the notification shade: swipe down along the left screen edge
It uses Android's global action API only. It does not read your screen, other apps, passwords or anything you type, collects and shares no data, and changes no settings. You can switch it off any time in Settings, Accessibility.

Privacy
No accounts, no analytics and no ads. Your data stays on your phone. Weather, news, markets, sports, podcasts and radio fetch only what they show, and only your approximate location is sent for the weather.

Requires Android 8.0 or higher.
```

*(3944 chars, under Play's 4 000 limit. Short description 65 of 80.)*

### Category
Personalization

### Content rating
Everyone

### Tags / Keywords
launcher, windows phone, live tiles, start screen, personalization, home screen,
widget, tiles, windows mobile, wp8, wp10, metro, fluent, hubs, panchang, keyboard,
marathi keyboard, hindi keyboard, transliteration

---

## Data Safety Form (Play Console answers)

### Does your app collect or share any of the required user data types?
**Yes** — location is sent to a third-party weather API.

### Data types

#### Location — Approximate location
| Field | Answer |
|---|---|
| Collected? | Yes |
| Shared with third parties? | Yes — sent to Open-Meteo (weather API) |
| Required or optional? | Optional (the Weather tile stays static if denied) |
| Processed ephemerally? | No — coordinates are sent over the network per weather refresh |
| Why collected? | App functionality (weather forecast for the live tile) |

*Note: location is NOT stored on developer servers, only sent device→Open-Meteo.*

#### Contacts
| Field | Answer |
|---|---|
| Collected? | Yes — contact names and profile photos |
| Shared? | No — stays on device |
| Required or optional? | Optional (People tile stays static if denied) |
| Processed ephemerally? | Yes — read at display time, not persisted by the app |
| Why collected? | App functionality (People live tile mosaic) |

#### Calendar events
| Field | Answer |
|---|---|
| Collected? | Yes — upcoming event titles and times |
| Shared? | No — stays on device |
| Required or optional? | Optional (Calendar tile shows date-only without permission) |
| Processed ephemerally? | Yes — polled every 5 min while tile is visible, not persisted |
| Why collected? | App functionality (Calendar live tile next-event display) |

#### App activity — App interactions
| Field | Answer |
|---|---|
| Collected? | Yes — recently launched apps (capped at 12), and with usage access how often apps are opened and per-app screen time (local only) |
| Shared? | No |
| Required or optional? | Recent apps: core (App List "recent"); usage: optional (usage access) |
| Processed ephemerally? | No — stored in local DataStore |
| Why collected? | App functionality (recent apps; most-used ordering; Battery hub screen time) |

#### Financial info — Purchase history / Other financial info (not User payment info: only account / card last 4 digits; not Credit score)
| Field | Answer |
|---|---|
| Collected? | Yes — bank, UPI and card transactions, card statements and bill reminders (amount, due date, account last 4 digits, balance) read from new notifications, kept on the device for one year |
| Shared? | No — stays on device, never transmitted |
| Required or optional? | Optional (Money hub; "read bank messages" can be turned off) |
| Processed ephemerally? | No — stored in the app's own files |
| Why collected? | App functionality (Money hub transactions and bills due) |

#### Messages — Emails / SMS or MMS / Other in-app messages
| Field | Answer |
|---|---|
| Collected? | Yes — the text of new notifications (sender and snippet) from mail, SMS and chat apps, only with notification access; no SMS or call-log permission, the inbox is never read |
| Shared? | No — stays on device |
| Required or optional? | Optional (notification access) |
| Processed ephemerally? | Mostly — previews are shown live; the names of people who message you are kept 30 days for "recently messaged" |
| Why collected? | App functionality (badges, message tiles, People hub, Money hub) |

#### Audio — Music files
| Field | Answer |
|---|---|
| Collected? | Yes — the music on the device (titles, albums, playlists) |
| Shared? | No — stays on device |
| Required or optional? | Optional (Music hub) |
| Processed ephemerally? | Yes — read from Android's media library when shown |
| Why collected? | App functionality (Music hub library and playback) |

#### Health and fitness — Fitness info
| Field | Answer |
|---|---|
| Collected? | Yes — the phone's step-counter reading |
| Shared? | No — stays on device |
| Required or optional? | Optional (Steps tile / card) |
| Processed ephemerally? | No — today's count kept for the tile |
| Why collected? | App functionality (Steps tile) |

### Data types NOT collected
- Personal information (name, email, phone, address, government IDs)
- Photos or videos — photos *you pick* for wallpaper are copied into the app's own storage, on-device only
- Files and docs
- Web browsing
- Device or other IDs
- Audio recordings / voice (no microphone permission)
- Precise location

*Everything above except location stays on the phone. It is declared anyway, as 4.5.0 did for
contacts and calendar, so the form matches the privacy policy line for line. Only approximate
location is shared (with Open-Meteo).*

*The TileShell keyboard is held back from 5.0.0 (`tileshell.keyboard=false`), so it has no
Data safety entry; its notes are in git history (commit before "keyboard held back") for when
it ships.*

### TileShell keyboard (beta)
Not "collected" in Play's sense: nothing typed leaves the phone. Learned words and word pairs, the
Marathi/Hindi spelling memory, clipboard history and a few touch-calibration numbers are kept in TileShell's own
storage, can be cleared from the keyboard's settings, and are removed with the app. Password
fields are never learned and never kept in clipboard history. The keyboard makes no
network requests. Voice typing is off in this build (`tileshell.keyboardVoice=false`),
so no RECORD_AUDIO permission is requested. The typing test and glide test are debug builds only.

### Encryption in transit?
**Yes** — all network requests (Open-Meteo, RSS feeds, ESPN, Yahoo Finance, Bing, podcasts, Radio Browser) use HTTPS.

### Can users request data deletion?
**Yes** — all data is stored locally on the device. Uninstalling TileShell removes all
data. Users can also clear app data via Android Settings at any time.

---

## Play Console checklist for 5.0.0 (rejection risks)

Built 2026-10-04: versionCode 500 (Play has 450), targetSdk 36, release-signed (upload key
cert SHA-256 1a904ad5…), keyboard left out. Permissions new since 4.5.0:
`FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `PACKAGE_USAGE_STATS`, `POST_NOTIFICATIONS`,
`READ_MEDIA_AUDIO`, `READ_EXTERNAL_STORAGE` (≤ Android 12), `SCHEDULE_EXACT_ALARM`,
`USE_BIOMETRIC` — each in the privacy policy (§1) and the accessibility disclosure.

1. **Privacy policy** — https://vivek-sovani.github.io/tileshell/ (GitHub Pages from
   `main`/docs; live once pushed). Lists every permission in the APK; no longer claims SMS isn't
   accessed (bank messages are read as notifications — the old line contradicted the Money hub).
2. **Data safety** — answer as the section above: approximate location shared with
   Open-Meteo; contacts, calendar, app interactions, financial info, messages, music files and
   fitness collected on-device only, not shared; HTTPS only (no cleartext allowed); deletion by
   uninstall / clear data. New since 4.5.0: financial info, messages, music files, fitness.
3. **Accessibility API declaration — demo video** (Play asks for an updated video with every
   submission; 2.2.0 and 2.2.1 were rejected for a too-fast video, and the 5.0.0 listing was
   rejected because the long description did not mention the service). Re-record from the
   build being submitted, one continuous take, screen recording with touches shown:
   1. **Show the store listing text first**: the "ACCESSIBILITY SERVICE (optional)" section of
      the long description must match what the video shows (lock screen, recent apps,
      notification shade — three actions, nothing else).
   2. **Trigger the prominent disclosure** from a fresh state (service off): Quick Panel →
      "lock screen" tile. The dialog "Before you enable accessibility" opens.
   3. **Scroll the whole dialog slowly and pause ~3 s on every bullet**: the purpose paragraph
      (lock screen, recent apps, notification shade; never reads your screen, other apps or
      keystrokes), then contacts, calendar, approximate location, notification content,
      installed apps, which apps you tap, app usage, bank and payment notifications, music
      files, step count, battery log — and the privacy policy line. Tap "Privacy policy" once
      to show it opens.
   4. Tap **"Go to Settings"**, open Android's Accessibility list, tap TileShell and read its
      description aloud on screen, turn it **on**, accept Android's own permission prompt.
   5. **Show each action working**: back in TileShell, Quick Panel → "lock screen" (screen
      locks, unlock with fingerprint); dock's recents button (recent apps open);
      swipe down along the **left** screen edge (system notification shade opens).
      The right-edge swipe opens TileShell's own Quick Panel and does not use the service.
   6. Show it can be **turned off**: Settings → Accessibility → TileShell → off.
   7. In the Play Console form, say the service is **not** an accessibility tool
      (`isAccessibilityTool` stays false), and that it only calls `performGlobalAction`
      (lock screen, recents, notifications), ignores every accessibility event
      (`onAccessibilityEvent` is empty) and never reads window content. Upload the video link with this build.
   The service's own description (`lock_accessibility_service_description`) names all three
   actions.
4. **Foreground service declaration** (new) — type `mediaPlayback`: music, podcasts and radio
   the user starts in the Music hub keep playing with the screen off, with media controls in the
   notification; stops when the user pauses or closes it. Attach a short video: start a song,
   turn the screen off, show the notification controls.
5. **Exact alarms** — `SCHEDULE_EXACT_ALARM` only (not `USE_EXACT_ALARM`), granted by the user
   in "Alarms & reminders" for task reminders; no declaration form. If asked: user-set task
   reminders that must ring at the set minute.
6. **Financial features declaration** — TileShell provides no banking, loans, payments,
   investments or crypto. The Money hub only lists the user's own bank / card messages on the
   phone (an expense tracker). Pick the personal-finance / money-management option if the form
   offers one, else "no financial features"; never claim loans or payments.
7. **Health apps declaration** (if shown) — step count from the phone's sensor for the Steps
   tile only; no health data stored off the phone or shared. Same as 4.5.0.
8. **Contacts** — `READ_CONTACTS` needs no declaration yet (enforcement is for targetSdk 37+,
   2027-01-27).
9. **Usage access / device admin / battery exemption** — usage access and battery exemption
   are user-granted special access, explained in the policy; the device-admin receiver (screen
   lock on Android 8–9) and battery exemption shipped in 4.5.0 unchanged.
10. **Store listing** — (5.0.0 figures; the 5.5.0 texts are 65 / 80 and 3909 / 4000 chars) release notes under 500 (below), no
    keyboard mentions; app icon and screenshots use original glyphs, no Microsoft assets.
    Consider adding hub screenshots (not required).
11. **Upload** — `release-out/tileshell-5.0.0-release.aab` (signed; Play App Signing re-signs).

---

## Graphic Assets Checklist

| Asset | Size | Notes |
|---|---|---|
| App icon | 512 × 512 px PNG | No alpha, high-res launcher icon |
| Feature graphic | 1024 × 500 px | Required for listing banner |
| Phone screenshots | Min 2, 1080×1920 or 1440×2560 | Start screen, feed, personalize, edit mode |
| 10" tablet screenshots | Optional | |

*Format convention, effective v4.5.0 and every release after it: the "what's new" blurb below is two
labeled sections — "New features:" and "Bugs fixed:" — each a short bulleted list, replacing the older
"• New: / • Improved: / • Fixed:" per-line style used in every entry before this one (those keep their
original format as the historical record, unchanged). Still capped at Play's 500-character limit.*

## Release notes (v6.0.0)

*Everything since 5.7.1 (versionCode 571), which is the last build live on Play. It includes 5.8.4 (584), which is uploaded to Play Console but not yet published by Google, so these notes and the in-app what's-new card cover 5.8.4 as well; 6.0.0 replaces it as the build to publish. versionCode is 620, not 600: the owner's phone runs test builds numbered 609 and 610, and Android refuses to install a lower versionCode over them. 580 to 584 were never published (580 never uploaded; 581 to 583 test installs).*

### Play-facing blurb (500 chars max, 468)
```
TileShell 6.0.0

New features:
• Tinted glass tiles in five glass
  colours: tile, smoke, wallpaper,
  accent, frost
• Icon style: match tiles, solid,
  tinted glass, monochrome
• App list: category pivot, grid and
  2 col styles
• Water and movement reminders
• Walks end by themselves

Bugs fixed:
• Android Auto, exact reminders
  were missing from the build
• Launcher stalled after a hub closed
• Wallpaper vanished at home / lock
• Taps lost when the finger slid
```

### Full changelog since 5.7.1 (including 5.8.4)

**Tinted glass tiles.** Personalize › tiles › tile style gains "tinted glass": every tile is a see-through wash of its own colour with a soft sheen and a gradient edge, the glyph and text a light or deep shade of the same colour (checked for 4.5:1 contrast). A tint strength slider sets the wash. "Glass colour" chooses where the wash takes its colour: tile colour (each tile's own), smoke (a dark grey veil with light text, readable on any wallpaper), wallpaper (the wallpaper's main colour), accent, or frost (each tile shows its own window of a softened copy of the wallpaper photo under a light veil; gradient wallpapers get just the veil). Folder cells, stack members, the glance cards and hosted widget edges follow. "Tile outline" also applies.

**Icon style.** Personalize › start › icon style: "match tiles" (default: glass icons with tinted glass tiles, solid otherwise), "solid", "tinted glass" and "monochrome". App icons everywhere (Start, the app list, quick search, folder mini-grids, hub plates, tile corner icons), notification count badges, the weather picture and the sunrise / sunset marks, and the music transport buttons follow it; monochrome icons sit on a glass plate with the tinted glass tile style. A settings file from before keeps an explicit glass or monochrome choice.

**Glance and news pages.** The weather, agenda and now-playing cards, the news cards and the search pill follow the tile style (tinted glass, transparent glass, widget cards) and the tile corner radius; the news hub's pictures follow the corner radius.

**Tiles.** The people apps tile, the music + videos apps tile, productivity and people's what's new flip every 6 seconds (they waited 15). The music tile's equaliser and text no longer run under the playing app's icon.

**App list** (5.8.x). Category pivot (all, recent and a page per category), "grid" and "2 col" styles, move apps between categories, your own categories, a jump list on long pages, TalkBack and right-to-left support.

**Health hub.** Water and movement reminders (health hub settings, off by default; exact alarms when allowed, notification buttons, a step-counter check for movement). A walk ends by itself after 3 / 5 / 10 minutes without a step (default 5, or never).

**Backup.** A backup carries the pictures behind live photos, the slideshow and the photo wallpaper (at most 60, embedded). A backup made before this has no pictures: photos whose files are missing are dropped and must be picked again.

**Android Auto and task reminders are back in the build.** The manifest switches replaced each other, so 5.6.0 to 5.8.0 shipped without the Android Auto meta-data and without `SCHEDULE_EXACT_ALARM`; all enabled switches now take effect.

**Fixes.** A closing hub no longer stalls the launcher for three seconds; a hub task that closes right after a save waits for it; a picked wallpaper no longer vanishes at the home / lock choice; "save a snapshot now" and "reset start layout" work from personalize; a quick tap that slides up to 12 dp launches (it was 7); the home settings guide button is highlighted instead of the guide opening by itself.

**Internal.** Settings codec tests restored; hub task safety test added.

### Play Console checklist for 6.0.0 (upload day)

Build: `release-out/tileshell-6.0.0-release.aab`, versionCode 620, signed with the upload key.

- [ ] Discard the 5.8.4 (584) draft or release if it is still not published, and upload this AAB instead. Paste the blurb above into "What's new".
- [ ] Check Play Console > App content > Exact alarms and Setup > Advanced settings > Form factors (Android Auto ticked): the manifest now has `SCHEDULE_EXACT_ALARM` and the Android Auto meta-data. Test TileShell Music on the Desktop Head Unit or in a car if one is at hand (never tested).
- [ ] No new permissions, foreground-service types or data collection since 5.7.1 apart from what the 5.7.0 checklist already lists (health and location foreground services, precise location, OpenStreetMap tiles): confirm those declarations and the Data safety answers are in place, and the hosted privacy policy page (`docs/index.html`) is published. Health Connect stays off (no health permissions in the APK).
- [ ] The store listing texts are unchanged; add a line about tinted glass and the icon style to the full description if there is room (3944 of 4000 characters used).

## Release notes (v5.8.4)

*The build formerly called 5.8.1 (581, never uploaded; 581 to 583 were test installs). Everything added after 5.8.0 (versionCode 580, built, never uploaded; live on Play is 5.7.1, 571, or earlier). 5.8.4 is the build to upload instead of 5.8.0.*

### Play-facing blurb (500 chars max, 500; everything since 5.7.1)
```
TileShell 5.8.4

New features:
• App list: category pivot, grid and
  2 col styles, move apps between
  your own categories, jump list
• Walks end by themselves after
  minutes without a step
• Backups carry live photos,
  slideshow, wallpaper pictures

Bugs fixed:
• Android Auto, exact reminders
  were missing from the build
• Launcher stalled after a hub closed
• Taps lost when the finger slid
• Wallpaper vanished at home / lock
• Snapshot, reset did nothing
• Saves lost when a hub closed fast
```

### Full changelog since 5.8.0

**Android Auto and task reminders are back in the build.** The app's manifest switches (`taskReminders`, `androidAuto`, `hubTasks`) replaced each other, so 5.6.0 to 5.8.0 shipped without the Android Auto meta-data (TileShell Music was not offered in the car) and 5.6.0 to 5.8.0 without the exact-alarm permission (task reminders fell back to inexact alarms). All enabled switches now take effect (`app/build.gradle.kts` builds one combined manifest); checked in the merged manifest and the APK with aapt2.

**Walks.** A walk ends by itself after 3 / 5 / 10 minutes without a step (default 5, "never" turns it off; health hub settings). It is saved as it was at the last step, a notification says it ended, and the walk page warns after one idle minute. A paused walk is never ended.

**Backup.** A backup now carries the pictures behind live photos, the slideshow and the photo wallpaper (embedded in the file, at most 60 pictures, re-encoded when over 1.5 MB). A restored backup used to show blank tiles because it held only paths to files the new install did not have. A backup made before this has no pictures: photos whose files are missing are dropped and must be picked again.

**App list.** The pivot's "recent" page keeps notification badges and opens the notification; the category dialogs and a header's menu close when the list is left; renaming the category you are on stays on it; the sideways swipe follows right-to-left layouts; an empty or already used category name cannot be confirmed; a settings file with repeated or unclean category names no longer crashes the list; TalkBack can open each pivot page and move an app to a category.

**Hubs and personalize.** A hub task that closes right after a save waits for the save to finish (it used to wait on the wrong thing). "Reset start layout" handed over from personalize keeps the "keep my pinned apps" choice.

**Taps.** A quick tap on a tile that slid up to 12 dp (it was 7) now launches; a slide of 7 to 12 dp sideways used to be dropped by the tile and ignored by the page too, so nothing happened.

**Hub close.** A closing hub no longer waits three seconds for saves that never finish (found while testing: the launcher felt frozen after closing a hub).

**Internal.** The settings codec tests (`SettingsCodecTest`) had been emptied in 5.8.0's source and are back.

### Play Console checklist for 5.8.4 (upload day)

Build: `release-out/tileshell-5.8.4-release.aab`, versionCode 584, signed with the upload key.

- [ ] Upload the AAB instead of 5.8.0 (580 was never uploaded). Paste the blurb above into "What's new".
- [ ] The manifest now really has what it was meant to: `SCHEDULE_EXACT_ALARM` (user-granted "Alarms and reminders", declared for task reminders in the 5.0.0 checklist) and the Android Auto meta-data. Check Play Console > App content > Exact alarms and Setup > Advanced settings > Form factors (Android Auto ticked) before releasing, and test TileShell Music on the Desktop Head Unit or a car if one is at hand (never tested).
- [ ] Nothing else changed: no new foreground-service types, no Health Connect (the switch is off), Data safety unchanged.

## Release notes (v5.8.0)

*Everything added after 5.7.1 (versionCode 571, live on Play). No manifest, permission or Play declaration changes.*

### Play-facing blurb (500 chars max, 412)
```
TileShell 5.8.0

New features:
• App list layouts: category pivot
  (all, recent, one page per category),
  grid and two-column styles
• Move apps between categories, add,
  rename and delete your own
• Jump list on long category pages

Bugs fixed:
• Wallpaper vanished when choosing
  home / lock / both
• Save a snapshot and reset start
  layout did nothing from personalize
• Saves lost when a hub closed fast
```

### Full changelog since 5.7.1

**App list layouts.** Personalize > start > app list style gains a category pivot (a Lumia-style header: all, recent, one page per category with apps, other; switch by tapping a header or swiping sideways, a swipe right off the first page returns to Start), a "grid" style (square icons four to a line with the name under each) and a "2 col" style (two apps to a line). Letter headers, recent, the pivot and the jump grid work in both new styles.

**Categories you control.** Long-press an app > "move to category": a built-in category, your own, "other", "new category..." or "automatic" (undo). Your categories have a page of their own; hold its header to rename or delete it (its apps go back to automatic). A page with more than 12 apps gets letter headers and the jump grid. Tapping the header you are already on opens a full list of every category with its app count.

**Wallpaper.** A photo wallpaper vanished when the "home screen / lock screen / home + lock screen" chooser appeared: personalize runs as its own task, which closed as the crop was confirmed and took the pick with it. It now stays until you choose or cancel, and the push to the system wallpaper finishes even if the screen closes. If the system refuses the wallpaper, a message says why, and the push is retried without the crop framing first. Slideshow wallpaper refusals are logged.

**Personalize.** "save a snapshot now" never saved from personalize (its screenshot came after the screen had closed) and "reset start layout" lost its setup wizard the same way; both now hand over to the main Start screen. A hub that closes right after a save or pin waits for the save to finish before it goes away.

**Internal.** A unit test fails the build when a function closes a hub layer and then opens a wizard, card or snapshot that the closing hub task would take with it.

### Play Console checklist for 5.8.0 (upload day)

Build: `release-out/tileshell-5.8.0-release.aab`, versionCode 580 (571 is live), signed with the upload key.

- [ ] Upload the AAB; no new foreground-service, permission or Data safety answers (unchanged from 5.7.1).
- [ ] Paste the blurb above into "What's new".

## Release notes (v5.7.1)

*Everything added after 5.6.0 (versionCode 561, live on Play). Note: 560 was refused by Play Console for the implied `android.hardware.wifi` requirement; 561 declares wifi and location hardware as optional (kept in 5.7.1).*

### Play-facing blurb (500 chars max, 386)
```
TileShell 5.7.1

New features:
• Health walks: route on a map, pace
  per kilometre, elevation gain,
  calories, beep at each km
• Sleep, air quality, steps by hour
• Every hub is its own card in
  recents; find and pin hubs from the
  app list and quick search
• Hold a quick panel toggle (wifi,
  bluetooth, torch...) to pin it to
  Start

Bugs fixed:
• Quick panel crash on Android 8
```

### Full changelog since 5.6.0

**Health hub: walks.** Start, pause and stop a walk from the tile or the walk page; a foreground service (types health and location) keeps it counting with the screen off, with an ongoing "walking" notification. The route is recorded with GPS (optional, precise location, asked at the first walk) and drawn over OpenStreetMap tiles on the walk's detail page (a setting turns the map background off); the map opens full screen with pinch-zoom. Each kilometre's pace is a horizontal bar (longer = slower, fastest in green). A beep, or a beep with the time said aloud, at each kilometre or mile. Elevation gain from the barometer replaces floors climbed. Calories per walk by the MET formula ((MET - 1) x weight x hours, MET from speed plus the climb), with a weight setting (default 70 kg); the day, week and month totals add each walk's calories to a per-step figure for steps outside walks. Walks are listed on the week page and a new month page.

**Health hub: sleep, air and steps by the hour.** A sleep estimate with an optional bedtime reminder, air quality (Open-Meteo), steps by hour with the walks marked, and tile faces for all of it.

**Hubs as their own recents cards.** Every hub, home settings, quick settings and the panchang is its own card in Android's recents with its own icon and label (hub tasks on); the hub grows out of the tapped tile and shrinks back. Hubs are listed in the app list and quick search by name, counted in the app list's recent section, and can be pinned to Start from there (hub entries on).

**Quick panel.** Hold a toggle (wifi, bluetooth, torch, do not disturb and the rest) to pin it to Start, no edit mode needed. The calendar systems page has chips. Generic tiles say "n unread" or "n new".

**Fix.** The quick panel crashed on Android 8 (the location toggle called a method that needs Android 9); it now works on every supported version.

**Manifest and permissions.** Adds `FOREGROUND_SERVICE_HEALTH`, `FOREGROUND_SERVICE_LOCATION` and `ACCESS_FINE_LOCATION` (all optional in use: the walk works without a route); wifi and location hardware stay optional.

### Play Console checklist for 5.7.1 (upload day)

Build: `release-out/tileshell-5.7.1-release.aab`, versionCode 571 (561 is live; 570 was never uploaded), signed with the upload key.

- [ ] Upload the AAB to a draft release first; the Foreground service form then lists the **health** and **location** types besides media playback. Declare both: a user-started walk is counted and its route recorded with the screen off, with an ongoing "walking" notification, stopping when the walk ends. One short video: start a walk, show the notification, screen off and on, stop it, open the saved walk (route, calories).
- [ ] Data safety: add **precise location** (walk route; kept on the phone, optional) and note that map tiles are requested from OpenStreetMap (the tile coordinates and the phone's IP reach their servers). Fitness info (steps, walks, sleep estimate) is already declared.
- [ ] Publish the privacy policy (`docs/index.html`, matches `docs/PRIVACY_POLICY.md`: OpenStreetMap section, precise location).
- [ ] Re-record the accessibility demo video if Play asks; the accessibility, notification, contacts and keyboard declarations are unchanged from 5.6.0.
- [ ] Paste the blurb above into "What's new".

## Release notes (v5.6.0)

*Everything added after 5.0.0. 5.3.0 (versionCode 530) is live on Play; 5.5.0 (versionCode 550) was uploaded but never released, so it is replaced by 5.6.0 (versionCode 560): the 5.5.0 points plus the TileShell keyboard (beta). These notes carry the additions of all three: what is new since 5.3.0 and what 5.3.0 brought. Number history: built as 5.1.0 (510) and 5.2.0 (520, uploaded and discarded in Play Console because the live tv player left the screen held on), then released as 5.3.0 (530) with that fix.*

### Play-facing blurb (500 chars max)
```
TileShell 5.6.0

New features:
• A keyboard like the one Windows
  Phone had (beta): swipe typing,
  Marathi, Hindi. Turn it on in
  personalize > system > TileShell
  keyboard
• Units follow your region: °F, mph,
  miles (US and others) or °C, km/h, km
• News tile: tap to read, swipe or
  arrows for the next story
• Slideshow sets home, lock or both

Bugs fixed:
• Android Auto resumes the same song,
  episode or station, shuffle too
• Keyboard no longer overlaps the
  bottom bar
```

### Full changelog since v5.0.0 (for reference, not the Play-facing blurb above)

#### New in 5.6.0 (since the live 5.3.0; includes everything in the never-released 5.5.0)

**TileShell keyboard (beta).** An optional Windows Phone / Metro-style keyboard (input method) in the accent colour and theme, turned on in Android's keyboard list and chosen from personalize › system (a BETA tag shows there; About and the guide describe it). Wordflow swipe typing, suggestions, autocorrect that learns, next-word suggestions, emoji with search and word emoji, clipboard history, number pad, one-handed mode, space-bar cursor, smart touch (likely letters are easier to hit) and touch calibration (learns where your thumbs land; numbers only), key size, key spacing and a one-tap Windows Phone look, haptic strength. Marathi and Hindi by English-letter transliteration or Devanagari keys. Never connects to the internet, learns nothing in password fields, no voice typing and no microphone permission. The typing test and glide test are for debug builds only and are not in this release. The what's-new card introduces it with a button to Android's keyboard list. Adds `BIND_INPUT_METHOD` (the service) and `VIBRATE`.

**Units.** Weather, battery temperature and the health hub's distance and height show °C, km/h and km, or °F, mph and miles, by the phone's region (the US and a few other regions get imperial), with a "units" choice in personalize › tiles (auto, °C · km, °F · miles).

**News tile.** Tapping the news tile opens the story on show in the browser, swiping it up or down (or tapping the ▲ ▼ arrows at its edge) steps through the stories without waiting for the roll, and a small list icon in its corner opens the news hub.

**Wallpaper slideshow on the real wallpaper.** Each slide is also set as the phone's home screen, lock screen or both wallpaper, chosen with a "set on" row under personalize › wallpaper › slides (as a single photo already could be).

**Android Auto resumes.** After the car disconnects and reconnects, the same song, podcast episode or radio station carries on from the same place, and a shuffled playlist resumes with its whole queue in the same shuffled order.

**Guide and About** now describe all of the above, units, tile depth and hub colour.

#### The 5.5.0 points (never released, now in 5.6.0)

**Music + videos.** The music hub is now "music + videos": a videos page with videos from folders picked in the system folder picker (no storage permission), opened in the phone's default player; a "video and ott" apps section; editable apps lists (add, drag between sections, take off; most used first); a tile for the apps page. Podcast episodes keep their position, the last song resumes, played episodes are marked "played" or show the time left, and a finished episode goes on to the next newer unplayed one.

**Motion.** Hubs open by growing out of the tapped tile and close back into it. Launched apps grow out of the tile as a colour plate with the app icon (the wallpaper's most prominent colour when a wallpaper is set) and shrink back on return. The home window shows the wallpaper, so apps open with the system's quick fade instead of sliding in from the right.

**Colour.** Hubs, sheets and the app list follow the wallpaper's colour when tiles take theirs from the wallpaper, with a "hub colour" choice in personalize (same as tiles, or the chosen accent).

**People.** Call, message and whatsapp buttons let you pick the number when a contact has several; the hub's search box takes focus when opened.

**Wallpaper.** Wide windows show the whole landscape wallpaper; a landscape wallpaper can scroll across Start pages (also behind tiles).

**Battery.** A lightning bolt on the battery gauge while charging (tile, widget, quick panel).

**Fixes.** Returning from an app lands on the page you left, not the first Start page. A tile no longer stays part-way through a flip after the screen goes off, a notification clears or a face changes.

#### New in 5.3.0 (since 5.0.0, carried here so the notes cover both)

**Android Auto resumes after a disconnect.** When the phone is disconnected from the car (or the car stops) and reconnected, Auto no longer shows a blank screen: the last song, podcast episode or radio station is shown paused and play carries on from the same position (radio starts live again). Fixed in 5.6.0.

**Android Auto.** TileShell Music in the car: library, playlists, favourite podcasts (with episodes) and favourite radio stations with recently played under each; voice search ("play a show, station, artist or song", also through the assistant); a heart on now playing for shows and stations. One media session shared with the lock screen and Bluetooth controls. Behind the `tileshell.androidAuto` switch.

**New hubs and tiles.** Markets (watchlist, indices with day / week / month / year charts, movers, on-tile marks); sports (live and results pages, favourite sports and teams, match status and scorecards); news (top stories, topics, saved stories, live tv with in-place playback, rolling news tile with photos); clock (alarms dial, world clocks with day / night discs, timers, stopwatch, timer sets that can be pinned to Start with start / pause / stop); shopping (arriving orders with progress and delivery OTP, deals, past orders, shopping apps; US, European and Chinese stores); health (steps today, week, apps). "Add live tiles" is organised into hubs and widgets. Calendar systems tile enriched (structured date, month facts, observances, month grid); panchang month calendar on the big tile.

**Long-press quick actions on a tile.** A cluster of small squares beside the tile: the app's own shortcuts, tile settings (size and colour), move, app info, unpin; folders and widget stacks get open / ungroup; apps inside an expanded folder get take out. A pending notification shows in a card next to the tile with reply, mark read, archive and open app; links and email addresses in it are tappable. Long press then drag picks the tile up and carries it. The size picker is a 4x4 cell grid with a live preview, opening next to the tile; panels ease in and out.

**Live tiles.** The whole tile flips under one global 3D camera, like a Windows Phone tile. Notification tiles are laid out like a Windows Phone flip tile (sender, message, app name and icon) and keep their 2x2 type on bigger tiles so the extra room holds more text. Messages step through with a slide-up; the news, what's-new and photos tiles slide the same way. People photos flip. A notification with a picture fills the tile. Live tiles fill every size, with overflow fixes on narrow and one-row sizes. Outlined-circle notification badge everywhere, hubs and apps pages included.

**App list.** A fixed left rail with a back arrow over a round search button, like Windows Phone. Optional square "tiles" style showing each app's original icon on a plate of its surrounding colour.

**Panchang.** Eight languages (English, Hindi, Marathi, Gujarati, Tamil, Malayalam, Kannada, Telugu) with each region's festivals; black banner on amavasya, white on purnima, no banner on the back face; the home-screen widget matches; tithi numbers kept at a large system font. Translations and festival names need a native speaker's review.

**News in your language.** New "languages" group in all three news settings: Hindi, Marathi, Gujarati, Bengali, Tamil, Telugu, Kannada, Malayalam, Punjabi, Odia, Urdu, Assamese and Chinese, each with its own feeds plus Google News in the language where it exists. China, Hong Kong and Taiwan added as countries, with English and Chinese outlets. Live tv follows countries only.

**Money, shopping and people.** Chinese stores, couriers and food delivery (Taobao, Tmall, JD.com, Pinduoduo, Meituan, SF Express, Cainiao and more, by English and Chinese names) with Chinese order wording and parcel-locker pickup codes; Alipay, UnionPay and Chinese bank apps recognised as payment and bank apps (payments in yuan are not captured as transactions). People hub: what's new shows the whole notification and lists a chat's messages one by one, attached photos shown whole, add / move / drop apps on the People, Money and Productivity apps pages (an app can sit in several sections), a store's notification shows in shopping or people, not both.

**Dual-screen and foldable devices.** Surface Duo and Galaxy Z Fold (half open) are handled: Start and the glance page sit one per screen beside a vertical hinge, or glance on top and Start below a horizontal one, and any window 600dp wide or more (an unfolded Fold, a tablet) shows them side by side. Hubs, personalize, the guide and about span both screens with whole sections on each screen and nothing under the hinge; the bar's buttons sit on the first screen and the second screen has its own for the section it shows (adding a task from the right-hand section); the second screen's top lists the sections, tappable. Other sheets stay on one screen. The setup wizard and the welcome cards keep to one screen, with a filled "got it" button. The Personalize bar's android settings button shows the phone's own Settings icon.

**Quick settings.** On Android 13 and later TileShell asks the system to add its "personalize" tile to the quick settings panel (the system shows its own dialog): once on a fresh install after the welcome card, and from a new "add to quick settings" row in personalize › system while the tile is not on the panel. Earlier versions add it from the panel's edit mode.

**Personalize and system.** Personalize is a panorama; Windows Phone-style switches; theme choices preview Start; "dock" is the new name of the edge strip; double tap on empty space turns the screen off (opt-in); a personalize tile for the system's quick settings; about and the guide are panoramas; hubs fill the whole screen in landscape; backup is three clear groups (snapshots, backup file, reset), covers notes, tasks, music favourites and glance widgets, with optional auto-export to a folder; setup screens scroll with a big font.

**Fixes and battery.** Battery audit of the background work (battery log, Bing, health sampler, weather, notification capture, animations, icons); opening an app clears its notification count; dragging tiles no longer carries a small tile to the next page by accident and small tiles drag from anywhere; a wallpaper type keeps its own pick; "play X" voice requests reach TileShell; timer chime plays on the alarm stream; Bluetooth music resumes after a disconnect.

### Play Console checklist for 5.6.0 (upload day)

Build: `release-out/tileshell-5.6.0-release.aab`, versionCode 560 (510 and 520 are burned, 530 is live and 550 is uploaded but unreleased: discard that draft first, or the 5.6.0 upload sits behind it; check the Console for the highest code), targetSdk 36, signed with the upload key (cert SHA-256 1a904ad5…), no `RECORD_AUDIO`.

**A. Before you open the Play Console (on this Mac / a device)**
- [ ] Check the AAB is the one just built (`jarsigner -verify` says "jar verified"; check the file date).
- [ ] Hosted privacy policy is live at https://vivek-sovani.github.io/tileshell/ and matches `docs/index.html` (checked 2026-10-12: it lists Android Auto, shopping, Yahoo / ESPN, usage access). Re-read it against anything added since 2026-10-09 (Chinese wallets, dual-screen: no new data).
- [ ] Fresh-install run on a phone: setup wizard, welcome card, then the system's "add tile" dialog for the quick settings tile (Android 13+). Not yet seen end to end.
- [ ] Real Duo / Fold pass (only the emulator and a first look at the Duo so far): every hub spans both screens, the bar's right-hand buttons act on the right section, the section pivot jumps, setup / welcome cards keep to one screen, fold and unfold keeps state.
- [ ] Android Auto: test on the Desktop Head Unit or a real car. None was available when it was built.
- [ ] Re-record the **accessibility demo video** from this build (Play asks for a fresh one with every submission; follow the steps in the 5.0.0 checklist above, slowly, pausing on every bullet).
- [ ] **Walk route (location)**: the walk records a GPS route (`ACCESS_FINE_LOCATION`, asked at the first walk start, optional; service type `health|location`, `FOREGROUND_SERVICE_LOCATION`). Declare type *location* too (user-started walk, route shown on the walk detail page, kept on the phone), mention it in Data safety (precise location, not collected / not shared, processed on device) and add it to the video.
- [ ] **Foreground service declaration for the Health hub walk** (`FOREGROUND_SERVICE_HEALTH`, service type `health`, `WalkService`): in Play Console > App content > Foreground service permissions, declare the type *health*: a user-started walk is counted with the screen off, with an ongoing "walking" notification and a stop button; it stops when the user stops the walk. Add a short video of starting and stopping a walk. (Not yet released: the health pages are on branch `claude/nervous-shannon-7b9b4e`.) Data safety: the walk history and sleep estimate stay on the phone; air quality sends coarse coordinates to Open-Meteo, as weather does.

**B. Store listing (paste by hand; nothing syncs from the repo)**
- [ ] Short description (65 / 80) and full description (3944 / 4000) from "Store Listing" above, including the two disclosure sections (notification access, accessibility service).
- [ ] "What's new" blurb from "Play-facing blurb" above (480 / 500).
- [ ] Screenshots: phone as before. **Add large-screen ones**: 7" and 10" tablet / foldable screenshots (a Duo or Fold spanned screen: Start beside the glance page, a hub across both screens). Without them Play shows the app as phone-only on large screens.
- [ ] Form factors: tick **Android Auto** (Release > Setup > Advanced settings). Tablets / foldables need nothing extra: the manifest has no orientation lock and no required hardware features, and the app is resizable.

**C. App content and declarations**
- [ ] **Keyboard (new in this build):** Data safety: add the "TileShell keyboard (beta)" note (nothing typed leaves the phone; learned words, clipboard history and touch numbers stay on the device). Publish the updated privacy policy (it now has the keyboard rows and section) before submitting. Reviewer notes: the keyboard is optional, off until chosen in Android's keyboard list, never online, no microphone. Fresh-install check on a phone: turn it on, choose it, type in a normal field and a password field (nothing learned).
- [ ] Accessibility API declaration: upload the new video link; say the service is not an accessibility tool and only calls `performGlobalAction` (lock screen, recents, notifications).
- [ ] Foreground service `mediaPlayback` declaration with a short video (start a song, screen off, notification controls).
- [ ] Data safety: no new data types in this re-cut (dual-screen and the quick settings tile collect nothing). Re-read the form against the 5.0.0 answers: financial info, messages, music files, fitness, approximate location to Open-Meteo.
- [ ] Exact alarms: `SCHEDULE_EXACT_ALARM` only, user-granted; financial features: none provided; health: steps counter only; contacts: no declaration needed until targetSdk 37.

**D. Release**
- [ ] Upload the AAB to **closed testing** first (Android for Cars review for the Auto form factor; wait for its result before production).
- [ ] Videos page (new in 5.5.0): needs no declaration (folder picker, no `READ_MEDIA_VIDEO`); mention it in the reviewer notes. Update the privacy policy / listing text if they mention music only.
- [ ] Reviewer notes: TileShell is a launcher (set as default Home) whose Music hub is a full media app. Grant "music access" when asked; play a song, a favourite podcast episode and a radio station.
- [ ] Look at the **pre-launch report** (crashes on the Play test devices, including foldables) and Android vitals after rollout.
- [ ] Promote to production with a **staged rollout** (20% then up). If the Auto review blocks it, set `tileshell.androidAuto=false` in `gradle.properties`, rebuild at a new versionCode, and ship the rest without it.

---

## Release notes (v5.0.0)

```
TileShell 5.0.0

New features:
• Hubs: weather, music, calendar, people,
  productivity, battery & money
• Music: library, podcasts, radio, gapless
• People: messages, mail, favourites tile
• Money: bank, UPI & card bills by due date
• Panchang: festivals, ekadashi, grahan
• Task reminders with repeat
• Quick setup keeps your pinned apps

Bugs fixed:
• Lower battery use from live tiles
• Bluetooth music: buttons, reconnect
• Sports: today's matches, dated
• Each wallpaper type keeps your pick
```

*(Character count 497, under Play's 500 limit.)*

### Full changelog since v4.5.0

**Folded in 2026-10-03/04 (still versionCode 500):** Money hub cards split into spends, bills
due and payments — a statement and its reminders are one bill, listed by due date, marked paid
when a card payment arrives; a card bill payment never counts as spending; the money tile can
show bills due. Sports tile and widget show every match a team plays today (India's Asian Games
final and the senior ODI share one ESPN id), each with its day and which match it is. "Set up
start with hubs" keeps the apps already on Start. The wallpaper target chooser shows the new
wallpaper behind it, and each wallpaper type keeps its own choice. Privacy policy, Data safety
answers and the accessibility disclosure brought in line with every permission in the build.

**Keyboard — held back from the 5.0.0 release (2026-10-03, `tileshell.keyboard=false`), to
ship once it's in good shape; the notes below describe it for then.** TileShell keyboard (beta), a
Windows Phone / Metro-style keyboard in the accent colour — suggestions, autocorrect that
learns, swipe typing, emoji with search, clipboard history, number pad, one-handed mode,
space-bar cursor; Marathi and Hindi by English-letter transliteration or Devanagari keys
(वर्णमाला order), picked with the globe key. Turned on from personalize › system. Voice typing
is built but off (`tileshell.keyboardVoice=false`, no microphone permission). Release switch
`tileshell.keyboard`.

**New: hubs.** Tapping a weather, music, calendar, people, productivity or battery tile opens a
full-screen hub with windows-phone-style swipeable pages.

- **Weather hub** — now, hourly and daily forecasts; max/min, feels like, wind, humidity, uv index
  and sunrise/sunset on the today tab. Weather shows a moon at night on the tile, hub, glance card
  and widget, and the widget repaints at sunrise and sunset.
- **Music hub** — your own music library (albums, playlists you can create and edit, shuffle) with
  background playback and a playback notification; podcasts (Apple iTunes search) and internet
  radio (Radio Browser) with favourites and recents; a history of what you played in other apps.
  Playback pauses when bluetooth or headphones disconnect, and the screen no longer stays on.
- **Calendar hub** — upcoming events grouped by day; tap one to open it.
- **People hub** — all contacts with call/message/view; "what's new" gathers chat, messages, mail
  and social notifications with per-app filter chips, attached photos, inline reply, mark read or
  archive, tap to open, and swipe to dismiss; an apps page grouping communication apps, most used
  first (with usage access), pinnable as a tile with inbox apps on the front and social on the back.
- **Productivity hub** — today (next meeting with a Meet/Zoom/Teams/Webex join button, open tasks,
  latest note, quick actions), notes with optional titles, named task lists (create, delete, pin),
  and office, meeting and tool apps most used first. A customisable quick row, and links to the
  calendar hub and what's new.
- **Money hub** — bank and payment transactions read from new bank SMS and payment-app notifications
  (no SMS permission; only new notifications, OTPs and promotions ignored, duplicates across the SMS
  and the payment app counted once), kept only on the phone for a year: monthly spent/received,
  per-account/UPI/card filters, the last reported balance. Transactions are locked behind
  fingerprint, face or screen lock. An apps page lists payment & wallet apps, banking apps, and
  credit & debit card apps. The tile shows nothing or the last payment and receipt (a setting), with
  payment apps on the back. Transactions split into "accounts & upi" and "cards"; card statement,
  bill-due and payment-received messages are kept under cards with the latest amount due. Tap a
  transaction for its full message, swipe to remove it (with undo), or clear all.
- **Battery** — TileShell now keeps its own on-device battery log; a redesigned tile (drain rate,
  time left, today's curve), a battery hub (today, week, per-app screen time, details) and an
  upgraded widget.

**New: task reminders.** Tap the bell on any task for a date, time and repeat (once, daily,
weekly, monthly, yearly or every N days). A reminder rings with TileShell's own chime and vibrates:
a banner with done, snooze 10 min and open over other apps, or a Windows Phone–style toast across
the top while Start is showing. The tasks tile lists due tasks first with a badge and shows the next
reminder; the productivity tile shows "due now" and the next one; productivity's today page lists
what's scheduled today; the hub's task lists show each reminder. Ticking a repeating task moves it to
its next date. On-time delivery uses Android's "Alarms & reminders" access (asked once); without
it the task says its reminder is off. Reminders are set again after a restart or update. A
reminder can also be set while adding a task, and today's open tasks show theirs, soonest first.

**New: people favourites.** "recent" (which relied on Android's "last contacted", no longer kept up to
date on most phones) is now "favourites": your starred contacts, then people who recently messaged
you on WhatsApp, SMS and other chat apps, kept by TileShell on the phone for 30 days, on a
favourites / recently messaged switch. Put favourites in your own order with "arrange", and mark
who shows on the pinned favourites tile with "on tile". The tile shows 4 people on a 2x2 (two more
per extra row, with bigger names on bigger tiles) and "+N more"; tap a person for call, message,
their chat app or contact. A pinned "recent" tile becomes the favourites tile.

**Clock.** The clock and alarm tiles name the app that set the next alarm ("set by todoist")
instead of a generic "alarm / bedtime".

**New: setup and defaults.**
- A hub-centred default start layout, colour-grouped in the new **multicolour** tile colour source,
  with an "essentials" folder (youtube, google, chrome, calculator, files).
- A setup wizard on first run and on **reset start layout**: tiles or icons, theme (dark, light,
  auto), one colour or multicolour, and default or custom apps (defaults pre-ticked, hubs always
  kept).
- 5 grid columns by default.
- Default apps (phone, mail, calendar…) can be pinned from the app list with their real icon beside
  the built-in live tile; "add live tiles" restores built-in people, photos, mail and messages tiles.

**New: settings.**
- **Permissions** — every permission in one full-height list (data and special access), with what
  it's for and whether it's on.
- **Live data refresh** — its own screen, with weather and news rows and 1h/3h choices; home-screen
  widgets follow the rates too (Android limits background work to every 15 minutes).
- Personalize's "backup & restore" is now "backup, restore & reset", with reset in its own section.
- Your name in the feed greeting starts with a capital letter.

**New: Panchang.**
- The Hindu Panchang tile and widget highlight the day in an amber strip: Sankashti (Angaraki on a
  Tuesday, with moonrise), each Ekadashi by name — Smarta and Vaishnava shown separately when they
  fall on different days — Mahashivaratri, Vinayaki, Pradosh, Purnima, Amavasya, and any tithi you
  pick; plus about 28 Hindu festivals and solar and lunar eclipses visible from where you are.
- Tapping the tile or widget opens a Panchang sheet, all in Devanagari: today, this month and this
  year, with important days, festivals and grahan (with sparsha/moksha times, or "not visible
  here") in separate sections, and a page of pills to choose what's highlighted.
- A big tithi number with paksha, moonrise and moonset, and faces that fit every tile size.

**New: on update.** The first launch after updating introduces each hub and offers to set up Start
with the new hubs layout (your current layout is saved to layout history first) or keep it.

**Other.**
- Music: gapless playback with a 1–3 s cross-fade, and share in the corner of the favourites line.
- People: "what's new" leaves out bank and card messages, and profile photos are sharp.
- TileShell widget settings open full screen in portrait and over the glance half in landscape.
- "Already on start" names the page the tile is on and switches to it.
- About and guide sheets describe all of the above.

**Fixed.**
- Less battery use: decoded notification images are cached, app usage is recounted hourly, and the
  productivity tile's calendar poll now pauses with the other live tiles.
- The default layout now includes the camera on phones where no default camera app is set.
- Removing a track from a playlist works on Android 16.
- Bluetooth headset and car play/pause buttons now work for the music hub (they were ignored, and "pause" could restart paused audio). Now playing gains a seekable progress bar, 10 s back / 30 s forward buttons, and share. Next/previous on a radio station step through your favourite stations.
- Radio no longer skips through your favourites when a station fails to load.
- Music paused when Bluetooth or headphones disconnected now plays on the Bluetooth device that
  connects next (the car, earbuds), instead of the phone speaker.
- Panchang, calendar-system, stock and commodity tiles now open when tapped inside a folder or stack.
- Hub tiles (music, calendar, people, clock) are no longer tied to one app: they no longer show
  that app's name or icon, and uninstalling the app no longer removes the tile. Existing tiles
  are fixed on update.

**Privacy.** The privacy policy now covers usage access, the music library, the on-device battery
log, and the stock, sports, podcast, radio and Bing services. The accessibility disclosure lists the
same. **Publish the updated `docs/PRIVACY_POLICY.md` to https://vivek-sovani.github.io/tileshell/
before submitting.**

## Release notes (v4.5.0)

*A deliberate one-time exception: this entry's "New features" section reaches back further than
v4.0.2 to also name a few defining, long-standing capabilities (icons home style, live tiles, the
gadgets-as-widgets catalog) that no prior release's Play-facing text ever actually described — since
v4.0.0/v4.0.1 never reached Play and v4.0.2's own blurb never mentioned them either, most real users
have never seen them called out anywhere in the store listing's update history. "Bugs fixed" is
scoped to battery/performance work specifically (by request), not the full 4.0.2→4.5.0 fix list —
see the "for reference" section below for everything else that shipped. **From the next release
onward**: every future entry's blurb goes back to describing only that release's own new features
and fixes, per this project's usual convention — this wider scope is a one-time exception for v4.5.0.*

```
TileShell 4.5.0

New features:
• Icons home style – shaped icons, 11 sizes
• Live tiles: clock, weather, calendar & music stay
  live as icons too
• 14 gadgets (stocks, sports, calendars...) as real
  widgets, any launcher
• Start supports multiple pages – swipe to switch
• Widget-card tile style; 3 new wallpapers
• Monochrome icons – accent or black/white glyphs

Bugs fixed:
• Widgets & feed no longer wake device overnight
• Notification bursts no longer freeze UI
```

*(Character count 491, under Play's 500 limit. "Removed duplicate widget refresh jobs" and "Fixed
a stutter on every screen swipe" were dropped from this blurb to make room for the monochrome-icons
line — both fixes still shipped, just no longer called out in this character-limited text; see the
sub-sections below for the full detail on every fix.)*

### Also folded into this same versionCode 450 — the latest re-cut, still never uploaded to Play

- **Fixed: the home-screen calendar/panchang, moon-phase and countdown widgets** could still be
  showing yesterday's date well into the next morning. The midnight refresh now repaints the
  widget immediately when the date actually rolls over, instead of queuing a background job the
  system could postpone for hours; the once-a-day backup refresh, which had also drifted away
  from midnight, is back on it. (Everything here follows your device's local time, and the
  widgets also repaint if you change time zone.)
- **New: "monochrome icons"** (Personalize → home style) — a Nothing-Phone-style unified icon
  theme. Every app icon renders as a flat, single-colour glyph instead of its normal full-colour
  icon, across Start (both tiles and icons home style), the app list, folder mini-grids, and
  live-tile "posted by" notification badges. Uses an app's own Android 13+ themed-icon layer where
  it declares one; otherwise a glyph is synthesized from the app's ordinary icon, so the effect
  covers every app, not just the few that ship a themed layer. A second row lets you pick whether
  the glyphs tint to your current accent colour (default) or a fixed black/white, independent of
  whatever accent is chosen elsewhere.
- **Fixed: several real installed apps' monochrome icons** — after broad testing across a wide
  range of everyday, banking, and utility apps, four separate rounds of fixes to the underlying
  synthesis (logo text vanishing on a coloured background, rounded icons losing all detail, a
  couple of apps' own declared themed layer rendering as a blank plate, and a few small icons
  flattening to a solid block instead of showing their real logo) — every reported icon now shows
  its actual glyph correctly.
- **Fixed: monochrome icons with icon shape "original"** now sit on a rounded-corner plate for
  legibility, instead of the wrong shape it was rendering on before.

### What's new since v4.0.2 (for reference — not the Play-facing blurb above)

- **New: Start-screen "pages"** — swipe left/right on Start to move between named pages of tiles,
  the same gesture already used to reach the feed and app list, no menu involved. The first page is
  always "main" (everything you haven't grouped); a small dot row at the top shows how many pages
  there are and which one you're on. In edit mode, tap "+" at the top and name it to add a page —
  each page's own name (otherwise hidden) appears there too, with ←/→ to reorder it. Pin a new app,
  or an already-pinned tile via its colour picker's "move to page," straight into whichever page you
  were last viewing — or drag a tile to the left/right screen edge to carry it onto a neighboring
  page directly, with a floating preview so you can keep aiming before you let go. While editing a
  named page, a "remove" control in the top-right corner offers "merge with main" (ungroups its
  tiles back into main, nothing lost) or "remove page & tiles" (unpins the page and everything on
  it at once, confirmed first — apps stay installed). Folders get the same two-option treatment from
  their own colour picker: "unfold folder" or "remove folder & tiles."
- **New: "widget cards" tile style**, and it's no longer Start-only. A 4th tile background style —
  no flat fill, no outline, just the tile's own content over a translucent, wallpaper-showing card
  with its own corner-radius and gap so tiles read as distinct raised panes (like a home-screen
  widget) rather than a borderless void. Tied to the existing "tile transparency" slider. The same
  card material now also carries onto the feed page's weather/agenda/now-playing cards and every
  Quick Panel tile (there, the on/off signal moves to the icon's own colour instead of the tile's
  fill, since the card no longer changes shape between states); Quick Panel's brightness/volume
  sliders got a matching frosted-glass restyle.
- **New: three wallpapers — Nebula, Ember, and Reef.** Flat, hard-edged colour discs (not soft
  glows), each a different colour pairing on identical geometry so they read as one family. The
  wallpaper picker's swatch grid is now a proper 3-per-row layout (a leftover hardcoded "3 then
  everything else" split had started producing a lopsided second row).
- **Fixed: the clock tile's back face** no longer clips its date at larger sizes ("15 september
  2026" could render as just "15" on a 2×2 tile). Rebuilt to match the calendar tile's own
  day-number-hero layout — always fits, with weekday and month as small captions — and the
  alarm caption now pairs its own weekday with its date too.
- **Fixed: FREE tile arrangement mode no longer displaces an existing tile.** Dropping a dragged
  tile onto an already-occupied cell used to swap it with whatever was there, even with free space
  elsewhere on the grid — against FREE mode's whole premise that nothing moves unless you move it.
  It now redirects to the nearest free cell instead, both in the live drag preview and in what
  actually gets saved.
- **Fixed: the Hindu Panchang widget's back face** no longer repeats the same tithi/month facts
  it already shows on the front — it now shows real sunrise/sunset times and the current ayana
  (uttarayana/dakshinayana), in Devanagari, on both the in-app tile and the real home-screen widget.
- Also included: the tile-style picker wraps to a clearer 2×2 grid now that two of its four
  labels are two words; selected accent-filled pills (theme, tile colour source, grid columns, and
  others) pick readable text automatically against a light wallpaper-derived accent instead of
  staying hardcoded white.

### Also folded into this same versionCode 450 — an earlier re-cut, still never uploaded to Play

- **New: an in-app "what's new" card**, shown once the first time you open TileShell after an
  update (never on a genuinely fresh install), mirroring this exact Play listing's own "new
  features"/"bugs fixed" text. Tap the version number in Personalize to bring it back up any time.
- **New: a TileShell branding mark** on the glance page's greeting row (top-right, level with
  "good morning") — the same 2×2 accent mosaic already shown in the About sheet, on its own icon
  plate so it reads as the real app icon over the page's colourful background.
- **Fixed: Nebula/Ember/Reef now scatter 11 circles across the whole canvas**, not just two in
  opposite corners — the two-disc version read as nearly empty on a full-height lock screen. Quick
  Panel and the glance page no longer show the crisp circles directly either (they didn't suit a
  small chrome surface) — both now show a soft glow synthesized from the wallpaper's own two
  colours instead, the same treatment a custom photo's palette already got.
- **Fixed: the wallpaper preview** (shown while positioning a custom photo) could show a jumbled
  mix of tiles from every page at once instead of your actual main page.
- **Fixed: dragging a tile to a neighboring page** could leave its floating preview stuck on
  screen if the drag was interrupted (e.g. by the system's own edge-back gesture) instead of
  released normally.
- Also included: the page-dot indicator moved from the top of Start to the bottom, clearing the
  edge strip when it's expanded.

## Release notes (v4.0.2)

*Same user-facing release notes as v4.0.1 and v4.0.0 below — none of those ever reached Play, so the
feature set a Play user would be seeing for the first time is unchanged. This release adds a
battery/data and correctness pass on top, all of it driven by measurement on a real device rather
than code review. See "What's new since v4.0.1" below for that detail; **only the latest built 4.0.x
APK/AAB should ever be uploaded**.*

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 4.0.2

• New: 14 real Android widgets - weather, battery, alarm, moon,
  steps, calendars, flashlight, stocks, sports, tasks, notes &
  more - usable on any launcher, not just TileShell
• New: multi-location weather; refresh buttons on stock/sports/
  weather widgets; App List pins sub-apps, shortcuts & widgets
• Improved: battery use, edge-to-edge tiles, smoother swiping,
  fewer accessibility prompts
• Fixed: a launcher crash, security, data-loss & permission fixes
```

*(Character count 481, under Play's 500 limit.)*

### What's new since v4.0.1 (for reference — not the Play-facing blurb above)

- **Backup restore no longer deletes the built-in weather and calendar cards.** Restoring a backup
  checked every saved widget against `AppWidgetManager` to decide whether it still existed — but the
  three built-in glance cards use synthetic placeholder IDs that Android will never recognise, so
  they failed that check on *every* restore and were silently dropped.
- **Invisible widgets that were still costing battery.** Restoring a backup left previously-placed
  widgets bound to the system but no longer shown anywhere: unreachable on the glance page, yet still
  live enough for Android to keep waking their refresh jobs. On the test device this was four
  unreachable TileShell widgets driving roughly 240 wakeups a day. TileShell now reconciles what the
  system has bound against what it actually shows, and releases the rest — which took background jobs
  from 7 down to 3 on that device.
- **Much less background data from the news feed.** Measured at 19.7 MB received in 19 hours, the
  most of any app on that device: one refresh cycle across 10 subscribed feeds is 777 KB, and the
  30-minute cadence ran around the clock. The feed now refreshes when you open it and what you'd read
  is stale (over 30 minutes old), instead of on a timer while you sleep. Opening it always fetches
  immediately, as before.
- **Weather stays current after you unlock.** A side-effect of the change above was that the weather
  tile could show pre-sleep data for a while after waking the phone — measured at nearly eight hours
  stale one morning. It now refreshes the moment you come back to the launcher if what's cached has
  gone stale, so you see current conditions immediately.
- **Fewer background wakeups from widgets.** The frequent widget refreshes (steps, battery, weather,
  stock, commodities, sports) no longer tick while the screen is off. The once-a-day widgets
  (calendar systems, moon phase, countdown) are deliberately untouched, since their single daily
  update is scheduled for just after midnight.

## Release notes (v4.0.1)

*A genuine point release, not another same-`versionCode` re-cut of 4.0.0 — 4.0.0 (code 400)
accumulated three re-cuts, all still never uploaded to Play (see that section below), so this
closes it out with a real new `versionCode` (401). **The feature set and full changelog are
identical to v4.0.0** — same 14 real widgets, same App List sub-app/shortcut/widget pinning, same
security/data-loss/crash/permission audit fixes, same edge-to-edge tiles and pager-smoothness fixes
— see "Release notes (v4.0.0)" directly below for that complete list. This section only covers what's
new on top of it, all four found from real user reports on the live v3.6.0 Play release:*

- **Crash fix**: every one of 13 real-device crashes found across 4 days (via `dumpsys batterystats`,
  `dumpsys activity exit-info`, and the OS's own crash-log buffer) was the identical
  `IllegalArgumentException("Window doesn't have a backing surface!")` from the `PixelCopy` call in
  the auto-backup screenshot capture (fired on `ON_PAUSE`, e.g. screen-off) — uncaught, killing the
  whole Home process outright. This explains both a battery-drain report (repeated full cold-restarts
  instead of cheap warm resumes) and a "Start screen takes longer to load" report (the next wake has
  to cold-start). Fixed by failing safe instead of crashing — every call site already treats a
  skipped capture as normal.
- **Accessibility prompt: stopped one real false-nag source**: the in-app check for "is accessibility
  already enabled" relied on an in-process flag that any process restart (including the crash above)
  could reset to null even with the real system-level grant untouched, incorrectly re-showing the
  "please enable" disclosure. Now checks the real system state instead, the same way notification-
  listener access already does.
- **Accessibility prompt: added a one-tap recovery**: the most likely real explanation for the
  prompt still recurring on some devices is an OEM's own background-service management (well
  documented on Samsung) silently revoking the grant over time — something no app can prevent via
  API. The disclosure dialog now includes an "open battery settings" button that deep-links straight
  to the manufacturer's own protected-apps screen (Samsung/Xiaomi/Huawei/Oppo/Vivo/OnePlus), so
  re-enabling it after that happens is one tap instead of hunting through Settings.

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 4.0.1

• New: 14 real Android widgets - weather, battery, alarm, moon,
  steps, calendars, flashlight, stocks, sports, tasks, notes &
  more - usable on any launcher, not just TileShell
• New: multi-location weather; refresh buttons on stock/sports/
  weather widgets; App List pins sub-apps, shortcuts & widgets
• Improved: battery use, edge-to-edge tiles, smoother swiping,
  fewer accessibility prompts
• Fixed: a launcher crash, security & data-loss issues
```

*(Character count 470, under Play's 500 limit.)*

## Release notes (v4.0.0)

*Major version bump — the old in-app-only "glance gadgets" are gone, replaced by 14 real,
standalone Android `AppWidgetProvider`s installable from any launcher's own widget picker,
not just TileShell's; plus a round of App List improvements (pin an app's other sub-apps/
shortcuts/widgets directly from its long-press menu) and assorted widget/UX fixes.*

***Re-cut at the same `versionCode` (400), three times.** 400 was built but never uploaded
to Play, so nothing is burned and each re-cut replaces the earlier artifacts in place rather
than becoming a point release — the same call made for the v3.2.0 re-cut. The first re-cut
exists because an audit pass over battery, speed, correctness and security found two
**exported-receiver vulnerabilities** in this release's own new widgets, three silent
data-loss bugs, a launcher-killing crash path, and a large amount of avoidable background
work. The second re-cut folds in a further round of fixes found after that audit: per-widget
Steps and multi-instance weather-location permissions, an OEM default-launcher-prompt bug,
and a refresh-feedback (flash/pulse) pass on the stock/sports/weather widgets. The third
re-cut folds in two Start-screen fixes found from direct user reports: tiles now sit flush
against the screen edges (the prototype's own small `9/393` side margin is removed — see
"Also folded into this same versionCode" below), and the Start↔feed↔app-list swipe no longer
launches a coroutine on every touch-move sample, fixing a real stutter during a fast drag.
**Only the latest built 4.0.0 APK/AAB should ever be uploaded** — earlier ones contain the
fixed vulnerabilities/bugs.*

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 4.0.0

• New: 14 real Android home-screen widgets - weather, battery,
  alarm, moon, steps, calendars, flashlight, stock, commodities,
  sports, tasks, notes, sticky note & countdown - usable on any
  launcher, not just TileShell
• New: multi-location weather; refresh buttons on stock/sports/
  weather widgets; App List pins sub-apps, shortcuts & widgets
• Improved: far lighter on battery, edge-to-edge tiles, smoother
  swiping
• Fixed: security, data-loss, crash & permission fixes
```

*(Character count 496, under Play's 500 limit.)*

### Full changelog since v3.6.0 (for reference — not the Play-facing blurb above)

**Audit pass folded into the same versionCode 400 (see the note above).**

*Security* — two exported widget receivers let **any installed app silently modify user
data**. `TasksAppWidgetProvider` acted on a raw `task_id` from an incoming intent with no
ownership check and no permission guard; Room task ids are small sequential integers, and
the underlying delete/`setDone` has no list scoping, so a spoofed broadcast could complete
or permanently delete any task in any list — no permission, no interaction, no UI.
`FlashlightAppWidgetProvider` could likewise be spoofed to toggle the torch. An
`AppWidgetProvider` must be exported (that is how the OS delivers `APPWIDGET_UPDATE`) and an
*explicit* intent reaches an exported component regardless of its `intent-filter`, so both
actions moved onto non-exported receivers; the widgets' own `PendingIntent`s still reach
them because a `PendingIntent` dispatches with the app's own identity. `WidgetConfigureActivity`
now also verifies the incoming `appWidgetId` resolves to a widget owned by this package
before rewriting its configuration. Verified on a physical device: `cmd package
query-receivers` for the delete action returns "No receivers found", and the placed widgets'
live `PendingIntent`s target the new private receivers.

*Data loss* — a package event in **another profile** deleted this profile's tiles (the
`UserHandle` was ignored), and `onPackagesUnavailable` was treated as an uninstall even
though it fires for a paused work profile or an unmounted SD card, with nothing restoring
them. Creating a folder deleted **every tile sharing a package**, undoing this release's own
multi-activity pinning. `displayAsIcon` was never written to a backup, so every restore
reverted per-tile "show as tile" choices, and the change-detection hash ignored
`accentOverride`/`displayAsIcon`, so a colour-only change hashed identically — "save now"
reported success while taking no snapshot.

*Crash* — a widget broadcast receiver ran `refreshNow()` outside its `runCatching` on a bare
`CoroutineScope` with no exception handler; that call can throw in a cold widget-host
process, and an uncaught throw there kills the Home process.

*Battery* — nine widgets declared an OS update alarm **and** a WorkManager job doing the same
refresh, doubling everything (weather fetched 4×/hour where 2 was intended); no widget worker
had any `Constraints` at all, so the network ones woke offline to fail; moon phase, countdown
and calendar system rebuilt every 30 minutes for a value that changes at midnight, and now run
once daily aligned to it; the alarm widget is event-driven on `ACTION_NEXT_ALARM_CLOCK_CHANGED`;
cricket's day-by-day lookback cost 31 sequential requests every 30 minutes for an out-of-season
team and is now cached including the miss; stock and commodity follow the **market's** trading
hours resolved from the symbol's exchange suffix instead of a fixed 9–4 in the device's
timezone (which was backwards for anyone watching a foreign exchange, and throttled FX and
futures through the hours they actually move); sports skips the network entirely unless a match
is live; RSS feeds fetch concurrently rather than serially; quote fetches are de-duplicated
across widgets, tiles and cards; and several in-app loops that kept running while off-screen
were gated. Crucially, `ensureScheduled` only ever ran from `onEnabled` and used `KEEP`, so
**none of these changes could reach an already-placed widget** — providers now re-assert their
schedule on app update with `UPDATE`.

*Rendering* — two confirmed jank sources. `StartScreen` read the pager's
per-frame `progress` value plainly in the composable body to derive
`restingAtStart`, so **every frame of every swipe invalidated the entire
StartScreen scope** — for three booleans that only flip when the pager crosses a
threshold. Every other read of that value in the file was already deferred into
a `graphicsLayer` block (draw-time, no recomposition) or wrapped in
`derivedStateOf`; this one line was the exception, and it sat on the
Start-to-app-list swipe, one of the two most-used gestures in a launcher.
Separately, `TileNotificationListenerService` recomputed the whole snapshot
**synchronously on the main thread** on every notification post *and* removal,
with no debouncing — four passes over the live array, two of them decoding and
rescaling avatars with no cache. A burst (a busy group chat, a mail sync) fires
one callback per notification, so N notifications meant N full recomputes and N
rounds of bitmap work on the UI thread, on the home screen. Now coalesced
through a conflated flow with a 200 ms debounce, collected on a background
dispatcher; connect still refreshes immediately, since there is no burst to
coalesce and the snapshot is empty. Verified on-device that badges stayed live
and accurate after the move off the main thread.

*Also* — the two standalone widget editors (`TaskListWidgetActivity`,
`NotesWidgetActivity`) collected a Room `Flow` inside a `LaunchedEffect` with no
guard; an uncaught exception there takes the Activity down, and both are launched
by a foreign widget host, often in a memory-constrained process — exactly where
`CursorWindowAllocationException` appears. The database already self-heals
corruption at *open* time, but not a failure mid-query. `NotesWidgetActivity`
also reset its stage by assigning to state directly during composition when the
open note was deleted elsewhere; that moved into an effect.

*Also* — app shortcuts show their own icon rather than the parent app's; a shared app-icon
cache (there was none, so every list scroll re-decoded); two per-pixel icon scans moved off the
main thread; the RSS/Atom parser rejects DOCTYPEs (arbitrary user-supplied feed URLs were parsed
with entity expansion enabled); turning the feed off now actually stops its background refresh,
which previously had no `cancel()` at all and ran for the life of the install; slider drags no
longer rewrite the whole settings blob per frame; and `tasks.listId` is indexed (schema v11 → v12).

### Also folded into this same versionCode 400 — a second re-cut, after the audit pass above

*Permissions* — the Steps widget (and the Steps live tile) never actually requested
`ACTIVITY_RECOGNITION` from the home screen: the widget silently showed nothing, and the tile's
tap target looked unresponsive because it had already been asked once, denied, and had no way
back in. Both now show an in-app rationale before the system prompt, and fall back to an "open
permission settings" link if the permission was permanently denied; this permission is also now
listed in Personalize's permissions section, so it can always be revisited by hand.

*Weather, per-instance location* — every weather tile/widget used to share one device-location
query, so only one could ever be meaningfully pinned. Adding a weather tile or widget now asks
"use current location" or "pick a place" per instance, and each is fetched/cached independently
(`WeatherTile.Location`, keyed snapshots in `WeatherCache`) — multiple, independently-located
weather tiles/widgets are supported at once. Two bugs surfaced while building this: a race where
a brand-new widget's own `onUpdate` could silently pre-answer "current location" ahead of the
real configure step (fixed by removing that backfill — a null-location fallback already covers
pre-existing widgets), and the half/compact weather widget layout had no place-name label at all.

*Default-launcher prompt* — "set default launcher" was firing repeatedly on some OEM builds even
though TileShell already was the default. `RoleManager.isRoleHeld` can go stale on certain
skins even when the OS's own Home resolution already agrees TileShell is default; `isDefault()`
now treats `RoleManager` and `resolveActivity()` as corroborating signals (either being true is
enough) instead of trusting `RoleManager` alone.

*Widget refresh feedback* — stock, sports, and weather widgets now refresh faster while their
content is genuinely live (market open / match in progress) or while the glance page is on
screen, and each gained its own manual refresh button. Tapping it flashes and pulses the icon so
the tap is felt even before new data lands; a stock refresh that landed on a still-warm 45-second
quote cache could resolve in single-digit milliseconds and reset the flash before it was ever
visible, fixed with a guaranteed 600ms-minimum-visible reset decoupled from how fast the real
fetch completes. An earlier attempt at a spin animation used a RemoteViews reflection setter
(`setActivated`) that isn't on that view's allowed-method list and blanked the widgets outright
on-device; reverted in the same pass for the safe `setColorFilter` +
`setViewLayoutWidth`/`Height` (API 31+, first-class RemoteViews methods, not reflection-checked)
pulse used today.

*Also* — a real jank/battery diagnosis pass tightened the feed's re-fetch cadence, added a
shared thumbnail cache, and gated the step-sensor listener so it isn't running when nothing can
see it.

### Also folded into this same versionCode 400 — a third re-cut, from direct user reports

*Start grid: tiles go edge-to-edge* — a user report ("tiles dont occupy full horizontal screen
size") led to pixel-level verification (screenshots + measurement) on both an emulator and a
physical device confirming the grid's side margin was rendering correctly and symmetrically —
the visual asymmetry that prompted the report was an optical illusion from a dark wallpaper
photo blending into the near-black theme background on one side only. The margin itself,
though, turned out to be a direct 1:1 port of the HTML prototype's own `--side: 9px` (on a
393px reference screen) — real Windows Phone's small outer Start-screen margin, not something
any gesture or hit-testing logic depends on. Once that was explained, the side margin was
removed at the user's request: `GridGeometry.of`'s `side` is now `0`, so tiles on Start (and the
folder overlay, which shares the same geometry function) sit flush against the screen edges,
with only the inter-tile gap remaining.

*Pager drag smoothness* — direct follow-up report: "left scroll is not very smooth" (the
Start↔feed swipe; the same code drives Start↔app-list too). The drag handler launched a brand-
new coroutine on **every touch-move sample** (up to ~120/second during a fast drag) to apply
each position update — the resulting per-event allocation/scheduling overhead is what read as
the drag lagging or stuttering behind the finger, especially compositing over the feed page's
heavier content. Fixed with one conflated update channel and a single consumer coroutine **per
gesture** instead of per touch sample, so a whole drag now costs one coroutine launch rather
than dozens. Also fixed a latent correctness edge case found while making this change: the
drag-release "which page to settle on" decision read the animated value directly, which could
still be one step stale at that exact instant since the position is now applied asynchronously
— it now reads a synchronously-tracked value instead.


- **14 real, installable-anywhere home-screen widgets** — replaces the old glance-page-only
  "gadget" cards with genuine `AppWidgetProvider`s: weather, battery, alarm, moon phase, steps,
  a second calendar system (Hindu Panchang and others), flashlight, stock market, commodities &
  currency pairs, sports scores, tasks, notes, sticky note, and countdown. Each is a real Android
  home-screen widget usable from *any* launcher's own widget picker (confirmed in Pixel
  Launcher's), not just TileShell's in-app glance page — a genuine differentiator, not a
  cosmetic rename. Stock/commodity/sports widgets carry their full in-app configuration
  (multi-stock lists, sector baskets, currency-pair builder, league/team picker) with a live
  preview before confirming; reopening a placed widget's gear pre-fills its current pick to
  edit. Tasks and Sticky Note each keep an independent per-instance value (own checklist / own
  note text); Notes is one shared notepad, matching the in-app design. Sports/commodity widgets
  show a game- or category-specific icon (football, cricket, basketball, metal, energy,
  currency) instead of one generic glyph; every widget's full and compact layout has its own
  icon now (several were missing one). Fixed along the way: a crash resizing Tasks/Notes larger
  (RemoteViews doesn't support `<Space>`); both capped at a fixed row count regardless of resize,
  now scaling 3→6 rows with height; missing add/delete affordances and no visible text cursor on
  their editor screens; backing out of a widget's editor could land on TileShell's own Start
  instead of the real host launcher underneath (missing task affinity). Battery and steps
  widgets refresh closer to their in-app counterparts (battery reacts to plug-in/unplug/low
  events immediately; steps tightened from 30 to 15 minutes, WorkManager's own floor).
- **App List: pin an app's other sub-apps, shortcuts, and widgets** — long-pressing a row now
  offers "more from this app" (every other launcher activity in the same package, e.g. a
  shopping app's regional sub-apps, plus its app shortcuts like a camera's selfie/video/portrait/
  scan quick actions — each independently pinnable, with a checkmark for what's already on
  Start) and "widgets" (that app's own home-screen widgets, shown with real preview thumbnails
  exactly like the system picker, picked straight into the glance page). Fixes a real bug too:
  pinning was previously de-duped by package name alone, so an app with several launcher
  activities could only ever have one pinned at a time.
- **"add widgets" renamed to "add live tiles"** on Start's edit bar — it only ever pinned
  TileShell's own live-tile catalogue, never a real third-party widget (those now live via the
  glance page's picker or the App List's new "widgets" row), so the old name was misleading.
  Guide/about sheets updated to match, including a search field added to the glance page's own
  widget picker (TileShell's own 14 widgets pinned first, searchable by app or widget name).
- **Also attempted, then parked (no user-facing change)**: themed/monochrome icon rendering
  (Android 13+'s tinted adaptive-icon layer) for the App List and Start's ICONS mode — built,
  reviewed on-device, and found to look inconsistent since most installed apps don't ship a
  monochrome layer; the toggle was removed and the feature disabled, with the underlying code
  left in place, dormant, for a future revisit.

## Release notes (v3.6.0)

*v3.5.0 was submitted to Play Console and then aborted before completing rollout — its
versionCode (350) is burned, so this release jumps straight to 3.6.0/360. Because 3.5.0
never actually reached users, this entry's full changelog below deliberately rolls up
everything since the last release that truly published (v3.3.0), not just what's new since
then — see the per-section notes for which batch each item originally shipped in.*

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 3.6.0

• New: glance gadgets - stock/commodity/sports trackers, extra
  calendar systems, countdown, notes, tasks, battery, alarm, moon
  phase, flashlight & steps cards, on Start or the feed
• New: resize any icon 1x1-4x4 in icons mode; long-press any card
  for instant edit mode; wallpaper crop shows a live preview
• Fixed: stock card shows every pick at any size; edit mode no
  longer misfires mid-scroll; steps permission asked only when used
• Changed: colourful new launcher icon
```

*(Character count 498, under Play's 500 limit.)*

### Full changelog since v3.3.0 (for reference — not the Play-facing blurb above)

**From v3.3.0** (already published):

- **Resizable icons-mode app icons**, a OneUI/Nothing-OS-style capability: in "icons" home
  style, any app icon can now be stretched from 1×1 up to 4×4 (previously fixed at 1×1, with
  anything bigger auto-rendering as a live tile). A new per-app **"show as icon" / "show as
  tile"** toggle lives in the tile's colour picker (mirroring the folder stack toggle) — icons
  mode still defaults every app to a plain icon, and the toggle only appears once the app is
  resized past 1×1, since a stretched icon can't also show live content.
- **Icon-shape masking made consistent at every size** — the chosen shape (circle/squircle/
  rounded/square/original) previously only applied correctly to 1×1 icons; icons rendered
  inside bigger tiles (notification/music/photos corner icons, folder mini-grid children, and
  the new resizable icons above) now all mask to the same shape.
- **Icon blur at larger sizes fixed** — icon bitmaps now decode at a resolution matching their
  actual on-screen size instead of a fixed low resolution, so a stretched-up icon stays sharp.
- **Notification badges on resized icons** now anchor to the icon's own corner (not the whole
  cell), scale proportionally with icon size, and sit right at the corner edge instead of
  inset inward.
- **Wallpaper crop/apply gets a real live preview**: choosing a photo — from Personalize,
  sharing one into TileShell, or another app's "apply via" / "set as wallpaper" chooser — now
  shows the actual Start screen (real tiles, real grid) composited on the candidate photo,
  instead of a bare photo or an approximate mockup. Confirming plays a short apply animation
  and, when opened from Personalize, returns straight to Start instead of leaving Personalize
  open.
- **Fixed**: the new wallpaper preview leaked the full photo behind everything when
  "wallpaper behind tiles" mode was active, instead of respecting the flat-background/
  tiled-window split that mode uses everywhere else.
- **Gradient tile fill extended**: the existing "gradient fill" tile-style setting previously
  only painted Start tiles — it now also applies to Quick Panel tiles and the feed's glance
  cards (weather/agenda/now-playing).

**From v3.5.0** (submitted then aborted — never actually reached users):

- **Glance gadgets**: a catalog of TileShell's own cards, pinnable from Start's own "widgets"
  edit-bar button just as much as from the feed's "add widget" picker — listed ahead of real
  apps in both. **Stock market** — one stock, a curated sector/country basket, or a user-built
  custom list; shows live price, change, and an intraday sparkline, backed by Yahoo Finance's
  public chart endpoint. **Commodities** — gold, silver, platinum, copper, crude oil, and major
  currency pairs, same price source. **Sports** — live scores across football, cricket, and
  other leagues via ESPN's public site API (cricket via a dedicated source), following one
  chosen team. **Calendar systems** — a second calendar alongside the Gregorian one: Hindu
  Panchang (tithi, nakshatra, lunar month, Shaka/Vikram Samvat year, and a moon-phase glyph,
  computed directly rather than via ICU), plus Islamic, Hebrew, Chinese, Buddhist, and more via
  Android's own ICU calendars. **Countdown** — count down to any date, your own label, one
  independent countdown per pinned card. **Sticky note** — a colourful note tile, independent
  per pin. **Notes** — one shared notepad, opened and edited from any pinned notes card.
  **Tasks** — a checklist card; each pinned Tasks card now keeps its own independent list
  rather than sharing one global checklist. **Battery**, **alarm**, and **moon phase** —
  at-a-glance device/sky status cards. **Flashlight** — the whole card is a tap-to-toggle torch
  switch. **Steps** — today's step count read from the device's step-counter sensor.
- **Long-press any glance card to enter edit mode**, the same effect as tapping the feed
  header's "edit" action — previously edit mode was reachable only via that header button.
  Covers hosted Android widgets, TileShell's own gadget cards, the built-in weather/agenda/
  now-playing cards, and every member of a widget stack (gadget or real-widget stacks alike).
  A real hosted widget needed a dedicated passthrough gesture watcher rather than a plain
  Compose long-press modifier, since a Compose gesture wrapping a real widget's view would
  otherwise have to steal some of its own touch handling (taps, scrolling, buttons) to
  recognize the long-press.
- **Fixed**: picking multiple stocks or a whole sector/country category on the stock card
  only ever showed the lead member's price — the full-member list was gated on a tile size
  the glance page's card can never reach. Every picked stock now shows (glance card only —
  see the v3.6.0 generalization below).
- **Colourful launcher icon**: replaces the old monoline outline glyph with a four-accent
  tile mosaic (blue/magenta/amber/green), on the same dark background.

**New in v3.6.0:**

- **Fixed further**: the stock full-list fix above was gated to exactly the glance card, which
  is always [TileSize.WIDE]; generalized to any tile taller than one row (Medium/Wide/Tall/
  etc., not just Large), so a resized Start-screen stock tile shows every picked stock too.
- **Fixed**: edit mode could enter by itself on a glance card mid-gesture — most often
  reported while scrolling the feed with a finger that paused briefly before the scroll
  began. Long-press-to-edit now waits longer (900ms, up from the ~500ms platform default)
  before triggering, on every glance card and widget; a real hosted widget's long-press
  watcher was also rebuilt to explicitly cancel the moment a second finger touches down
  (e.g. the two-finger quick-panel/quick-search swipe starting over a widget), which its
  previous plain `GestureDetector`-based implementation didn't reliably guard against.
- **New**: a one-time "what's new · glance gadgets" notice tells an existing install
  updating into this version what was added and how to pin it — from either Start (long-press
  empty space, tap "widgets") or the feed (swipe right, "add" under widgets). A fresh install
  never sees it — it gets the first-run hint/home-style wizard instead.
- **Fixed**: the Steps gadget's `ACTIVITY_RECOGNITION` permission was requested upfront at
  first app launch regardless of whether the user had ever added a Steps tile/card — an
  unexplained, out-of-context ask for a health-adjacent permission. Now requested only the
  first time a steps face actually renders, with its own in-app rationale dialog first;
  the privacy policy was updated to disclose this permission, which it previously omitted.

## Release notes (v3.5.0)

*Submitted to Play Console and then aborted before completing rollout — kept here as the
historical record of what this version actually contained; every fix originally folded into
this entry moved to v3.6.0 instead (a fresh versionCode), see that section above.*

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 3.5.0

• New: glance gadgets - pin stock/commodity/sports trackers, extra
  calendar systems (Hindu Panchang and more), countdown, sticky note,
  notes, tasks, battery, alarm, moon phase, flashlight, and steps
  cards to the feed, alongside real Android widgets
• New: long-press any glance card to jump straight into edit mode
• Fixed: stock card only showed one stock when you picked multiple or
  a whole category
• Changed: colourful new launcher icon
```

*(Character count 465, under Play's 500 limit.)*

### Full changelog since v3.3.0 (for reference — not the Play-facing blurb above)

- **Glance gadgets**: a catalog of TileShell's own cards for the feed's "add widget" picker,
  listed ahead of real apps in the same picker. **Stock market** — one stock, a curated
  sector/country basket, or a user-built custom list; shows live price, change, and an
  intraday sparkline, backed by Yahoo Finance's public chart endpoint. **Commodities** —
  gold, silver, platinum, copper, crude oil, and major currency pairs, same price source.
  **Sports** — live scores across football, cricket, and other leagues via ESPN's public site
  API (cricket via a dedicated source), following one chosen team. **Calendar systems** — a
  second calendar alongside the Gregorian one: Hindu Panchang (tithi, nakshatra, lunar month,
  Shaka/Vikram Samvat year, and a moon-phase glyph, computed directly rather than via ICU),
  plus Islamic, Hebrew, Chinese, Buddhist, and more via Android's own ICU calendars.
  **Countdown** — count down to any date, your own label, one independent countdown per
  pinned card. **Sticky note** — a colourful note tile, independent per pin. **Notes** — one
  shared notepad, opened and edited from any pinned notes card. **Tasks** — a checklist card;
  each pinned Tasks card now keeps its own independent list rather than sharing one global
  checklist. **Battery**, **alarm**, and **moon phase** — at-a-glance device/sky status cards.
  **Flashlight** — the whole card is a tap-to-toggle torch switch. **Steps** — today's step
  count read from the device's step-counter sensor.
- **Long-press any glance card to enter edit mode**, the same effect as tapping the feed
  header's "edit" action — previously edit mode was reachable only via that header button.
  Covers hosted Android widgets, TileShell's own gadget cards, the built-in weather/agenda/
  now-playing cards, and every member of a widget stack (gadget or real-widget stacks alike).
  A real hosted widget needed a dedicated passthrough gesture watcher rather than a plain
  Compose long-press modifier, since a Compose gesture wrapping a real widget's view would
  otherwise have to steal some of its own touch handling (taps, scrolling, buttons) to
  recognize the long-press.
- **Fixed**: picking multiple stocks or a whole sector/country category on the stock card
  only ever showed the lead member's price — the full-member list was gated on a tile size
  the glance page's card can never reach. Every picked stock now shows.
- **Colourful launcher icon**: replaces the old monoline outline glyph with a four-accent
  tile mosaic (blue/magenta/amber/green), on the same dark background.

## Release notes (v3.3.0)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 3.3.0

• New: in icons mode, stretch any app icon from 1x1 up to 4x4 — pick "show as
  icon" or "show as tile" per app from the colour picker
• New: wallpaper crop/apply shows a live preview of your real Start screen on
  the photo, with an apply animation
• Changed: gradient tile fill now also applies to Quick Panel and glance cards
• Fixed: icon blur at bigger sizes, notification badge scale/position on
  resized icons, icon shape masking, wallpaper-behind-tiles leak in preview
```

*(Character count 494, under Play's 500 limit.)*

### Full changelog since v3.2.0 (for reference — not the Play-facing blurb above)

- **Resizable icons-mode app icons**, a OneUI/Nothing-OS-style capability: in "icons" home
  style, any app icon can now be stretched from 1×1 up to 4×4 (previously fixed at 1×1, with
  anything bigger auto-rendering as a live tile). A new per-app **"show as icon" / "show as
  tile"** toggle lives in the tile's colour picker (mirroring the folder stack toggle) — icons
  mode still defaults every app to a plain icon, and the toggle only appears once the app is
  resized past 1×1, since a stretched icon can't also show live content.
- **Icon-shape masking made consistent at every size** — the chosen shape (circle/squircle/
  rounded/square/original) previously only applied correctly to 1×1 icons; icons rendered
  inside bigger tiles (notification/music/photos corner icons, folder mini-grid children, and
  the new resizable icons above) now all mask to the same shape.
- **Icon blur at larger sizes fixed** — icon bitmaps now decode at a resolution matching their
  actual on-screen size instead of a fixed low resolution, so a stretched-up icon stays sharp.
- **Notification badges on resized icons** now anchor to the icon's own corner (not the whole
  cell), scale proportionally with icon size, and sit right at the corner edge instead of
  inset inward.
- **Wallpaper crop/apply gets a real live preview**: choosing a photo — from Personalize,
  sharing one into TileShell, or another app's "apply via" / "set as wallpaper" chooser — now
  shows the actual Start screen (real tiles, real grid) composited on the candidate photo,
  instead of a bare photo or an approximate mockup. Confirming plays a short apply animation
  and, when opened from Personalize, returns straight to Start instead of leaving Personalize
  open.
- **Fixed**: the new wallpaper preview leaked the full photo behind everything when
  "wallpaper behind tiles" mode was active, instead of respecting the flat-background/
  tiled-window split that mode uses everywhere else.
- **Gradient tile fill extended**: the existing "gradient fill" tile-style setting previously
  only painted Start tiles — it now also applies to Quick Panel tiles and the feed's glance
  cards (weather/agenda/now-playing).

## Release notes (v3.2.0)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

**Note:** a genuine new capability (Quick Panel and glance-page resize/reorder, One UI-
inspired), not a fix-only release — surfaced above the fixes here, per this doc's usual
split. The fixes are real bugs found and fixed during the SAME on-device testing pass that
shipped the feature, not separate pre-existing issues, so they're folded into this one
changelog entry rather than a follow-up patch release.

```
TileShell 3.2.0

• New: resize Quick Panel tiles between square and wide — drag the edge handle
• New: drag to reorder Quick Panel tiles, or weather/agenda/now-playing on the feed
• New: one edit toggle now shows move/resize handles on every tile or card at once
• Changed: distinct move (grip-dot) vs resize (bar/arc) handles, matching One UI
• Fixed: resize/reorder bugs, and personalize not following the wallpaper accent
```

*(Character count 424, under Play's 500 limit.)*

### Full changelog since v3.1.0 (for reference — not the Play-facing blurb above)

- **Quick Panel tiles are now resizable and reorderable**, mirroring One UI's own resizable
  quick-settings tiles (the explicit reference point for this whole feature) — a new pencil
  icon in the panel header toggles edit mode, showing a move handle (top) and a width-resize
  handle (right edge) on every tile at once, no per-tile long-press. Drag a tile's resize
  handle to switch it between square (1 column) and wide (2 columns); drag its move handle
  to reorder. The edit icon swaps to a checkmark while editing.
- **Weather, agenda, and now-playing on the feed page are now resizable and reorderable too**,
  folded into the exact same system the feed's hosted Android widgets already used — one
  "edit"/"done" toggle next to "widgets" now drives every card (built-in and hosted) at once,
  replacing the old per-widget "edit" tap-in. These three cards can resize both width and
  height now, not just width.
- **Handle redesign**: move and resize now use visually distinct shapes — a small grip-dot
  pill for move (previously a "≡" glyph, then briefly a plain bar indistinguishable from a
  resize handle), thin bars for single-axis resize, and a quarter-circle arc (not a dot) for
  the corner both-axes handle — applied consistently across the Quick Panel and every feed
  widget/card.
- **Live resize preview**: dragging a resize handle now shows the tile/card growing or
  shrinking smoothly in real time (a lightweight visual scale, not a full relayout), instead
  of no feedback at all until release (Quick Panel) or a discontinuous jump once you let go
  (feed cards paired side by side).
- *Fixes found and made during this session's own on-device testing (not pre-existing
  issues)*: a Quick Panel tile could occasionally resize its neighbour instead of itself; a
  resize handle sitting too far inside a feed card made it compete with the card's own
  content for the touch; and — the deepest one — resizing or reordering the *same* tile a
  second time within one edit session could silently do nothing, traced to a well-known
  Jetpack Compose gesture-handler pitfall (a drag handler's callbacks getting "frozen" after
  the very first use unless explicitly kept fresh) affecting every handle built this session.
- **Fixed**: the Personalize sheet's own chrome (selected pills, sliders, highlights) always
  showed the plain global accent colour, even when "wallpaper" was chosen as the tile colour
  source — every other screen (Start, feed, Quick Panel, app list) already followed the
  wallpaper-derived accent correctly; Personalize itself was the one screen still out of sync.

## Release notes (v3.1.0)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

**Note:** almost entirely fixes and polish, plus one real feature (drag a folder child to
any spot) and one widened rule (widget-stack eligibility) — per this doc's usual split,
they're both surfaced above the fixes here rather than pushed to the changelog-only section,
matching how a fix-heavy release (see v1.1.1) is handled.

```
TileShell 3.1.0

• New: drag an app out of a folder straight to any spot on the grid
• Changed: widget stacks now allow Wide Small and Banner sized tiles
• Fixed: tapping a cycling notification tile opens the message shown, not always the newest
• Fixed: weather, calendar, and Quick Panel tiles stay readable over a light wallpaper colour
• Fixed: music/weather/calendar/clock tiles no longer clip text or controls at Wide Small/Banner size
```

*(Character count 452, under Play's 500 limit.)*

### Full changelog since v3.0.0 (for reference — not the Play-facing blurb above)

- **Drag an app out of a folder to a chosen spot**: alongside the existing tap-the-corner-×
  unpin shortcut (which still always appends to the bottom), a folder child can now be
  press-and-dragged out and dropped exactly where released — onto an empty cell (sticky/free
  push-down, or dense-mode live reflow of the surrounding tiles), or onto another tile's merge
  zone to fold into it, matching how every other tile move in this app already works. Three
  real bugs were caught and fixed while building and verifying this on-device:
  - The merge zone committed to a merge the instant the drag passed through it, with no
    dwell — unlike every other merge in the app, which needs a deliberate ~250 ms pause. This
    made it read as if dense mode only ever offered "merge" or "append at the bottom," since
    almost any drag path toward a specific spot grazed some tile's merge zone along the way.
  - Dense mode's drop preview had no live reflow — sticky mode already showed the other tiles
    sliding out of the way as you dragged, but dense mode gave no visual feedback at all about
    where the tile would land. Fixed by temporarily splicing the dragged child into the real
    top-level tile order during the hover, the same mechanism an ordinary tile drag already
    gets for free.
  - The real root cause of "it still lands at the bottom sometimes": a client-side effect that
    reconciles the on-screen tile order after each database write blindly appended any
    brand-new tile id to the very end, discarding the specific position the database had
    actually just written for it. Ordinary new pins never exposed this (appending is exactly
    where they belong anyway) — this drag-out feature was the first case where a brand-new
    tile needed to land in the middle of the grid.
- **Widget stacks: Wide Small and Banner now allowed.** Stack eligibility required both tile
  dimensions greater than one cell, which excluded these two single-row (but multi-column)
  presets even though they have plenty of horizontal room. Loosened to "more than one column,"
  so Wide Small/Banner folders can now become stacks too; Tall/Column (single-*column*) stay
  excluded, since a one-cell-wide strip is still too cramped to swipe between.
- **Notification tile tap mismatch, fixed.** A cycling mail/messages/notification tile
  genuinely shows a different message every ~2.6s, but tapping it always opened the newest
  one's screen regardless of which message was actually on display — the visual cycling and
  the tap target were entirely disconnected. Fixed by having the tile report which specific
  message it's currently showing, and opening exactly that one.
- **Adaptive text colour for wallpaper-accented surfaces.** The glance screen's weather/
  today/now-playing cards and the Quick Panel's active toggle tiles (wifi, bluetooth, theme,
  etc.) always rendered white text over their accent fill — unreadable once that
  wallpaper-derived accent turned out light. Both now pick dark or light text based on their
  own fill's brightness, reusing the same contrast helper the feed page already uses elsewhere.
- **Single-row tile fixes (Wide Small/Banner): music, weather, calendar, clock.** Each of
  these live faces laid out its content as a stack of lines/controls that needed more height
  than one grid row provides, so the last item — the music tile's play/pause/skip row, or the
  weather/calendar tile's last text line — was silently clipped off. Music now switches to a
  compact horizontal layout at this size; weather and calendar shrink their fonts and padding
  to fit the same left-aligned stack in one row. Clock needed its own fix: it already
  continuously scales its font size to its measured height, but that scale is floored at 60%
  — fine at the default 4 columns, but at 5 or 6 columns (where every tile, including a
  one-row one, is smaller again) the floor stopped it shrinking far enough, clipping the date
  line specifically at higher column counts. Fixed with fixed, already-small sizes for this
  one case instead of relying on the floored scale.

## Release notes (v3.0.0)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

**Note:** major-version bump — this is the biggest new capability since the original Windows
Phone recreation: a second, genuinely different home-screen style living side by side with the
first. Bug fixes are deliberately left out of the Play-facing text, per this doc's usual
convention; the full changelog below carries them for reference.

```
TileShell 3.0.0

• New: "icons" home style — shaped app icons alongside live tiles, picked in a first-run wizard
• New: icon shapes — circle, squircle, rounded, square, or your device's own
• New: eleven tile sizes with drag-to-resize corners
• New: "free" arrangement — nothing moves unless you move it
• New: any tile size can become a swipeable widget stack
• New: weather/calendar/clock stay live as small icons
• Changed: notification tiles use the full tile, centred
```

*(Character count 492, under Play's 500 limit.)*

### Full changelog since v2.5.1 (for reference — not the Play-facing blurb above)

- **"Icons" home style**: a new top-level choice (Personalize · home style) alongside the
  existing Windows Phone "tiles" look — a normal Android-style launcher with shaped app icons,
  live tiles, folders, and free placement, sharing the same layout/persistence/gestures/app-
  drawer/backup as "tiles" underneath. Icon vs. live tile is derived purely from a tile's own
  size: Small renders as a shaped icon, Medium and up render exactly as in tiles mode. Shown via
  a one-time first-run wizard (fresh installs, and existing installs upgrading to this version)
  with a real live preview built from the actual tile-rendering composables, not a mockup.
- **Icon shapes**: circle, squircle (a true superellipse, not an approximated rounded rect),
  rounded, square, and original (the device's own, unmasked shape) — a real adaptive-icon
  re-masking technique is used so squircle/rounded/square actually change an adaptive icon's
  shape instead of leaving the OS's own circular mask baked in underneath.
- **Eleven tile sizes total**: the original four (Small/Medium/Wide/Large) plus seven reachable
  only by dragging a tile's corner handle (Wide Small, Tall, Wide Medium, Tall Medium, XLarge,
  Banner, Column) — growing or shrinking a tile across the Small boundary is what converts it
  between a shaped icon and a live tile.
- **"Free" tile arrangement**: a third placement mode (alongside the existing Sticky and Dense)
  that icons mode defaults to — nothing moves unless you move it, and dropping a tile onto an
  occupied cell swaps the two instead of pushing anything down.
- **Widget stacks widened**: any tile size roomy enough on both axes (not just uniform Wide/
  Large) can become a swipeable widget-stack folder via a "show as stack" toggle in the per-tile
  colour picker; dragging a stack's corner resizes and homogenizes every member at once.
- **Weather/calendar/clock stay live as small icons**: instead of a static glyph, these render as
  a genuine mini live tile (real-time clock, live weather, today's date) even at the smallest
  icon size, matching how a real Android launcher's dynamic icons behave.
- **Notification tiles use their full space**: mail/messages/any app's notification tile at
  every one of the eleven sizes now scales its avatar, font size, and number of visible snippet
  lines to that size — a big tile shows meaningfully more text instead of the same cramped
  layout a small tile uses — and centres that content vertically instead of pinning it to the
  top with empty space left below.
- Also included: narrow (Tall/Column) live tiles reflow their text stacked and centred instead of
  clipping at one column wide; the App List respects icon shape and home style too; a folder's
  closed mini-grid always shows real app icons (and a bigger icon, no background plate) in icons
  mode; tile colour source gained a "wallpaper" option matching the feed/Quick Panel's own
  wallpaper-derived accent; picking "icons" in the first-run wizard actually shrinks the seeded
  default tiles down to icon size instead of leaving them as big live tiles; the guide and about
  sheets document all of the above.

## Release notes (v2.5.1)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

**Note:** this blurb intentionally repeats v2.5.0's feature list alongside v2.5.1's own, so
anyone updating from v2.4.x sees everything that is new to them in one place. Bug fixes are
deliberately left out of the Play-facing text — both v2.5.0's and the widget-stack fixes made
after v2.5.1's feature landed. The full changelog below carries them for reference.

```
TileShell 2.5.1

• New: stack two glance widgets into one swipeable card
• New: hide the status bar for a full-screen Start (default on)
• New: Quick Panel docks from the top with a status header
• Changed: swipe down for Quick Panel, up for quick search
• New: brightness/volume sliders with tap-to-mute
• New: share a photo to set it as your wallpaper
• New: haptic feedback across Quick Panel and search
• Personalize, guide and about are now full-screen
```

*(Character count 457, under Play's 500 limit.)*

### Full changelog since v2.5.0 (for reference — not the Play-facing blurb above)

- **Feed widget stacks**: two hosted widgets on the glance screen can be merged into a single
  swipeable card by dragging one onto the other's centre, so a dense reading surface doesn't lose
  a whole row per widget. The card auto-rotates between its members every ~10s, a strip at its
  right edge flips them by hand, and "unstack" from the edit overlay splits them apart again.
  Only same-width widgets can merge, and a half-width stack still pairs beside a half-width
  widget rather than taking a row of its own.
- *Fixes (not in the Play blurb)*: the stack's drag handle was hidden underneath its action
  pills so it couldn't be moved at all; dragging a stack dissolved it instead of repositioning
  it; a widget dropped near a stack was absorbed into it rather than placed beside it; the card
  visibly resized as it rotated between members.
- *Fix (not in the Play blurb)*: the App List's pin/hide/uninstall long-press was raised from
  450 ms to 700 ms — it was firing on an ordinary tap-and-linger, so a press meant to launch an
  app opened the menu instead.

## Release notes (v2.5.0)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 2.5.0

• New: hide the status bar for a full-screen Start (on by default)
• New: Quick Panel now docks from the top with clock/wifi/battery status
• Changed: swipe down for Quick Panel, swipe up for quick search
• New: brightness/volume are real sliders with a tap-to-mute icon
• New: share a photo from Gallery to set it as your wallpaper
• New: haptic feedback across Quick Panel, search, and App List
• Personalize, guide, and about screens are now full-screen
```

*(Character count 424, under Play's 500 limit.)*

### Full changelog since v2.4.0 (for reference — not the Play-facing blurb above)

- **Hide status bar**: new Personalize toggle (on by default) hides the system status bar for a
  more full-screen Start; fixed the freed space not being reclaimed on some devices (a display-
  cutout inset needed skipping too) and the swipe-to-peek reveal staying shown permanently on at
  least one real device (now auto-rehides after a short delay).
- **Quick Panel redocked to the top**, with a new device-style header: clock/date on the left,
  wifi/bluetooth/cellular-or-airplane-mode/battery status on the right (battery shows a
  proportionate fill, colour-coded green/amber/red), and a second row of personalize/android-
  settings/lock-screen shortcut icons. Grid trimmed to 4 columns with better spacing.
  Brightness/ring/media volume are now real drag sliders (replacing tap-to-step), with a tap-to-
  mute icon on ring/media. A drag-down handle closes the panel.
- **Gesture directions swapped**: two-finger swipe down now opens the Quick Panel (was quick
  search); two-finger swipe up now opens quick search (was the Quick Panel), whose search box
  moved to the bottom of the screen to match its new slide-up-from-bottom animation.
- **Full-screen sheets**: Personalize, the "how to personalize" guide, and the "features & info"
  about sheet now fill the whole screen instead of a capped bottom sheet.
- **Device status moved, then removed from glance**: battery/cellular/wifi were first moved from
  the glance page into the new Quick Panel header; after further feedback the whole device-status
  card was removed from the glance page entirely, since the same information now lives in the
  Quick Panel.
- **Quick Panel background**: now synthesizes a colour gradient from the wallpaper, same mechanism
  as the glance page, and respects the glance page's own "no background" opt-out toggle in
  addition to Start's own wallpaper state.
- **Share a photo to set your wallpaper**: TileShell can now be picked as a target from another
  app's "share" sheet (e.g. Gallery/Photos) — sharing a photo imports it and opens the same crop/
  reframe overlay used by the in-app wallpaper picker, before it's saved as the wallpaper.
- **Haptic feedback** added throughout the Quick Panel (gesture/slider/tile/toggle interactions),
  quick search (app/contact/search taps, recent-search actions), and the App List's long-press
  pin/hide/uninstall menu.
- Considered showing per-SIM signal strength on dual-SIM devices; dropped in favour of the existing
  single connectivity indicator, since real per-SIM state needs the Play-restricted
  `READ_PHONE_STATE` permission.

## Release notes (v2.4.0)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 2.4.0

• New: Quick Panel rebuilt as square WP-style tiles, real toggle states
• New: swipe up from a screen edge also opens the Quick Panel
• New: swipe down from a screen edge opens notifications/quick settings
• New: occasional "enjoying tileshell?" rating prompt
• New: personalize is now a normal Start tile, not a corner icon
• Fixed: bluetooth tile now shows its real on/off state
• Fixed: Quick Panel now docks correctly in landscape mode
```

*(Character count 456, under Play's 500 limit.)*

### Full changelog since v2.3.1 (for reference — not the Play-facing blurb above)

- **Quick Panel rebuilt as a true WP Action Center**: one 5-column grid of perfect square tiles
  (was wide chip/slider rows) — toggles for wifi, bluetooth, location, airplane, flashlight,
  rotation lock, dnd; tap-to-step brightness/media-volume/ring-volume/screen-timeout
  (0/10/20/40/60/80/100%, no drag sliders); one tap-to-cycle dark/light/auto theme tile;
  "personalize", "android settings" (real device icon), and "lock screen" shortcut tiles.
- **Settings affordance moved onto Start**: the floating corner settings-gear icon is gone —
  personalize now opens via a normal, draggable/resizable/unpinnable Start tile, pinnable back
  from the App List if accidentally removed. The real Android Settings app keeps its own
  existing Start tile (now showing its real device icon) and is unhidden from the App List again.
- **Fixed**: the bluetooth toggle never showed real on/off state (hardcoded off); the Quick Panel
  spanned the full screen width and overlapped tiles in landscape instead of docking beside Start.
- **Tile order refined** across several rounds of on-device feedback: connectivity toggles
  grouped first, location moved third, dnd moved down the list, rotation lock placed next to
  brightness, media volume moved to the row's right edge.
- **New gestures**: single-finger swipe up from either screen edge opens the Quick Panel
  (alongside the existing two-finger swipe); single-finger swipe down from the left/right screen
  edge opens system notifications/quick settings respectively.
- **New**: an occasional, day-interval-gated "enjoying tileshell?" prompt using Play's native
  in-app review flow, with an email-feedback fallback for "not really."

## Release notes (v2.3.1)

*"What's new" — newest release first. Keep under Play's 500-character limit.
2.3.0 (code 230) is already published — same feature set, same blurb, plus
one additional fix found via Play Console's pre-launch report for that
release (bitmap downsampling in the layout-history thumbnail).*

```
TileShell 2.3.1

• New: feed & personalize screens redesigned with a personalized greeting
• New: feed widgets pair side by side and reorder by drag
• New: glance background is a synthesized colour gradient, with its own toggle
• Fixed: now-playing tile no longer shows "paused" while music is playing
• Fixed: feed greeting name now reliably picks up your contact profile
• Fixed: badges & live mail now has its own row in Personalize
• Fixed: layout-history thumbnails now decode at a smaller size
```

*(Character count 499, under Play's 500 limit.)*

## Release notes (v2.3.0)

*"What's new" — newest release first. Keep under Play's 500-character limit.
v2.2.8 (code 228) was submitted to Play but rejected under "Invalid Data
safety form" (approximate location was collected but not declared — a
console-only fix, see DECISIONS.md "Data Safety form rejection"; that
console correction still needs to be made before this build is resubmitted).
v2.3.0 supersedes it, rolling in all interim work plus three fresh bug fixes
from this session's user reports.*

```
TileShell 2.3.0

• New: feed & personalize screens redesigned with a personalized greeting
• New: feed widgets pair side by side and reorder by drag
• New: glance background is a synthesized colour gradient, with its own toggle
• Fixed: now-playing tile no longer shows "paused" while music is playing
• Fixed: feed greeting name now reliably picks up your contact profile
• Fixed: badges & live mail now has its own row in Personalize
```

*(Character count 435, under Play's 500 limit.)*

### Full changelog since v2.2.0 (for reference — not the Play-facing blurb above)

- **Tile arrangement & folders**: sticky-mode drag now shows a live push-down/push-sideways
  preview while dragging; drag-to-reorder apps inside an open folder; fixed merge-to-folder
  being unreachable in sticky (Windows-Phone-style) arrangement; closed folders show which
  app inside has a pending notification, not just the combined total; folder/stack
  notification badges resized to match a regular tile's badge.
- **News feed**: region picker is multi-select across ~20 countries (previously one at a
  time); curated real image-bearing sources for US/UK/Australia/Canada/UAE; fixed one
  high-volume region crowding out every other selected region's articles.
- **Widget stacks**: an open stack can switch directly between wide/large or go back to a
  regular folder; each rotating member shows its own notification badge instead of one
  combined total.
- **Personalize & app list**: "lock layout" toggle blocks entering edit mode by accident;
  quick "set as default launcher" row; TileShell no longer lists itself in its own app list;
  live-tile text/icons/glyphs/labels now switch to dark automatically over a light
  background instead of staying white and unreadable; people tile shows circular avatars
  and (2.2.7) a small drifting/bouncing bubble cluster instead of a flip; clock tile shows
  12-hour am/pm time.
- **Quick panel** (two-finger swipe up on Start): wi-fi/bluetooth/flashlight/dnd/airplane
  mode/location/rotation-lock toggles plus volume/brightness/screen-timeout controls,
  restyled as Start-tile-style coloured toggles; device status card (battery, storage,
  connectivity, next alarm) on the feed's glance tab; fixed turning off "show feed page"
  leaving no way to turn it back on.
- **Reliability**: fixed background refresh (feed, weather, layout backups) silently
  failing after the AGP/Kotlin/Room/Gradle toolchain upgrade; clock tile alarm/reminder now
  shows the correct title and date by matching the real scheduled trigger time instead of
  guessing from the event start; backup & restore now round-trips tile grid positions, feed
  subscriptions/custom feeds/regions, hidden apps, feed widget layout, and the photos-tile
  selection — previously several of these silently reset on restore.
- **Feed & personalize redesign** (matches newer "Metro Reforged" mockups): continuous-
  scroll feed with a personalized "good morning, `<name>`" greeting, date/clock, search
  pill, condensed weather + today's agenda side by side, now-playing, widgets, device
  status, then news; feed widgets classify as half/full-row width and pair side by side,
  with single-drag-handle reordering that survives an edit-mode-preserving row reparent;
  glance screen background is now always a synthesized colour gradient (never the raw
  wallpaper photo) with its own independent "no background" toggle, plus a real fix for
  Android's Palette API returning null swatches on a low-variance photo; Personalize
  reorganized (flat theme row, compact segmented pills, merged tile-style groups) with a
  live-tiles master toggle; enabling live tile updates now explains what it needs before
  jumping to system settings, instead of navigating straight there.
- **This session's fixes**: the feed greeting's contact-profile name seed raced the runtime
  permission dialog and never got a second attempt once access was actually granted — now
  retried automatically the moment contacts access is observed granted; the now-playing
  tile shared the generic decorative flip timer with clock/weather/mail, so a
  random tick could show a false "paused" face mid-song — gated on real playback state now;
  "badges & live mail" had been folded into the live-tiles master toggle (which defaults
  on), so the notification-access ask was never actually triggered on a fresh install —
  restored as its own row directly below the master toggle.

## Release notes (v2.2.8)

*"What's new" — newest release first. Keep under Play's 500-character limit.
2.2.7 never got a signed build submitted to Play, so 2.2.8 supersedes it and
folds in its changes too, plus the feed/personalize redesign that landed
afterward on the same versionCode (see CLAUDE.md/DECISIONS.md for the full
detail behind each item).*

```
TileShell 2.2.8

• Feed & personalize screens redesigned with a cleaner layout and a personalized greeting
• Feed widgets can now sit side by side and be reordered by drag
• Fixed: backup & restore now covers feed subscriptions, hidden apps, widgets, and photos too
• Fixed: clock tile alarm/reminder shows the right title & date
• Fixed: wallpaper reframe tool can pan top/bottom/side, not just zoom centrally
• Fixed: background refresh (feed, weather, backups) could silently fail
```

*(Character count 483, under Play's 500 limit.)*

## Release notes (v2.2.7)

*"What's new" — newest release first. Keep under Play's 500-character limit.
Superseded by v2.2.8 — never submitted to Play as its own release.*

```
TileShell 2.2.7

• Quick panel redesigned as colourful start-tile-style toggles instead of plain switches
• People tile: no more flip — a small cluster of bubbles drifts, bounces, and swaps photos
• Fixed: wallpaper reframe tool now lets you pan to just the top or bottom (or side) of a photo, not only zoom centrally
• Fixed: background refresh (feed, weather, layout backups) could silently fail to run
• Under-the-hood performance and stability improvements
```

*(Character count 460, under Play's 500 limit.)*

## Release notes (v2.2.6)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 2.2.6

• New: quick panel — swipe up with two fingers on Start for wi-fi, bluetooth, flashlight, dnd, airplane mode, location, and rotation-lock toggles, plus volume, brightness, and screen-timeout controls
• New: device status card (battery, storage, connectivity, next alarm) on the feed's glance tab
• Fixed: turning off "show feed page" left no way to turn it back on
```

*(Character count 381, under Play's 500 limit.)*

## Release notes (v2.2.5)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 2.2.5

• Fixed: live tile text and icons stayed white and hard to read on light wallpapers — now switch to dark automatically
• Fixed: notification badges on stack tiles and closed folders were too small — now match regular tile badges
• Fixed: an empty slot in a closed folder's icon grid showed as an ugly dark square
• People tile photos now show as circles instead of square crops
• Clock tile now shows 12-hour am/pm time, matching the feed's clock
```

*(Character count ~463, under Play's 500 limit.)*

## Release notes (v2.2.4)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 2.2.4

• New: an open widget stack can switch directly between wide and large, or go back to a regular folder
• New: each stack member shows its own notification badge, not just one combined total for the whole stack
• Fixed: a closed folder's notification total no longer overlaps the per-app badge on its top-right app icon
• Fixed: merging two tiles into a folder in Windows Phone-style arrangement
```

*(Character count ~410, under Play's 500 limit.)*

## Release notes (v2.2.3)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 2.2.3

• New: localized news feed — pick one or more countries in feed settings (20+ supported), with rich image-led sources for the US, UK, Australia, Canada, and UAE
• New: drag to reorder apps inside an open folder
• New: a closed folder shows which app inside it has a notification, not just the total
• Fixed: merging two tiles into a folder now works in Windows Phone-style arrangement
• Fixed: with several news regions on, one country no longer crowds out the others
```

*(Character count ~460, under Play's 500 limit.)*

## Release notes (v2.2.2)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 2.2.2

• Minor fixes and improvements
```

*(Internal: this build clarifies the accessibility prominent-disclosure wording ahead of Play
Console resubmission — see DECISIONS.md "Second Accessibility API rejection." Remember to
re-record and re-upload the disclosure walkthrough video, scrolling slowly and pausing on every
bullet, especially Contacts and Calendar.)*

## Release notes (v2.2.1)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 2.2.1

• New: "lock layout" toggle in Personalize prevents accidental tile edits — long-press does nothing until you unlock it
• New: quick "set as default launcher" option in Personalize
• Fixed: dragging a tile in Windows Phone-style arrangement now previews live as you drag, and slides sideways into free space in the same row before pushing down
• Fixed: TileShell no longer lists itself in its own app list
```

## Release notes (v2.2.0)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 2.2.0

• New: folders open in place on the Start screen — tap a folder to expand its apps right where it sits, tap again to collapse; no more separate folder screen
• New: Windows Phone-style tile arrangement (Personalize → tile arrangement) — gaps stay open where a tile was, instead of everything sliding to fill it
• Fixed: dragging a tile onto another now pushes it aside to make room, instead of snapping back
```

## Release notes (v2.1.3)

*Same content as 2.1.2 below — that upload failed on the Play Console, re-cut under a new version code with no functional change.*

```
TileShell 2.1.3

• Fixed: better app category suggestions for folders — ride-hailing apps no longer land in Navigation, unrelated apps no longer swept into Productivity, "Smart"-named apps no longer miscategorized as Shopping
• Fixed: edge strip no longer resets to expanded every time you open personalize, edit mode, or a folder
• Edge strip: app list and settings buttons now move out of the way when the strip is expanded; small tap animation polish
```

## Release notes (v2.1.2)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 2.1.2

• Fixed: better app category suggestions for folders — ride-hailing apps no longer land in Navigation, unrelated apps no longer swept into Productivity, "Smart"-named apps no longer miscategorized as Shopping
• Fixed: edge strip no longer resets to expanded every time you open personalize, edit mode, or a folder
• Edge strip: app list and settings buttons now move out of the way when the strip is expanded; small tap animation polish
```

## Release notes (v2.1.1)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 2.1.1

• Fixed: a settings-only change (wallpaper, accent, tile style, etc.) made after the last time you moved a tile could be silently skipped when saving to layout history — restoring an older snapshot could revert your personalization even though tiles looked fine. File export/import backups were never affected.
```

## Release notes (v2.1.0)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 2.1

• New: Edge Strip — a quick-launch bar at the bottom of the screen; search on the left, recents on the right, your favourite apps in the centre; collapses to a thin sliver when not in use; pin apps and choose the style from Personalize
• Fixed: widget stacks now wait longer before auto-rotating — tapping a notification is no longer a race against the timer
```

## Release notes (v2.0.0)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 2.0

• Notification tiles now show your unread count front-and-centre — big number, clear label ("3 unread", "5 new", "2 notifications")
• Flip the tile to cycle through each pending message in turn, one at a time — no message hidden behind a count anymore
• Works for mail, messaging apps, and every other app with notifications
• Each message shows its sender's photo as you cycle through
• New: in-app personalization guide with illustrated tips — find it in Personalize
```

## Release notes (v1.9.0)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 1.9.0

• Fixed: stock wallpapers no longer show black gaps between tiles in light theme — every gradient now adapts its tone to the active theme
• Fixed: smoother wallpaper gradients, less visible banding
• Fixed: transparent (glass) tiles now tint with each tile's own colour instead of all looking the same shade
```

## Release notes (v1.8.2)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 1.8.2

• New: the large (3×3) tile is now available on 4-column grids too, not just 5/6 — resize any tile, or a tile inside a folder, all the way up; "make large stack" is now offered on every grid density
```

## Release notes (v1.8.1)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 1.8.1

• Fixed: swiping to flip a widget stack no longer blocks scrolling the start screen — swipe near the right edge (by the position indicator) to flip members, swipe anywhere else to scroll as normal
```

## Release notes (v1.8.0)

*1.7.0 was built but never actually published to the Play Store — the last live release is 1.6.2,
so this note folds in everything since then, not just the 1.8.0-only delta.*

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 1.8.0

• New: wallpaper picker simplified to one clear choice — none, photo, slideshow, bing, or stock
• New: quick search can ask ChatGPT, Gemini, Claude, Perplexity, or search Google, Bing, and more
• New: resize widgets by width, height, or both — three independent handles
• Fixed: clock tile date was cut off on 5- and 6-column grids
• Fixed: widgets not rendering at the right size, and some vanishing after being added
```

## Release notes (v1.7.0)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 1.7.0

• New: personalize's wallpaper section is now a simple picker — none, photo, slideshow, bing, or stock — showing just what that type needs
• New: quick search can ask ChatGPT, Gemini, Claude, or Perplexity
• Fixed: clock tile date was cut off on 5- and 6-column grids
```

## Release notes (v1.6.2)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 1.6.2

• New: wallpaper slideshow — pick multiple photos and rotate them automatically every 15 min to 3 hours
• New: pinch to zoom when positioning your wallpaper photo
• New: in-app update notifications so you always have the latest version
```

## Release notes (v1.6.1)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 1.6.1

• Fixed: widget stacks and folders with a custom tile colour now correctly show through in "wallpaper behind tiles" and glass (transparent tiles) modes, instead of staying solid
```

## Release notes (v1.6.0)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 1.6.0

• New: Quick Search — swipe down with two fingers on Start to search apps, contacts, and the web
• Long-press a contact to call, message, or pin it to Start
• New: hide apps from the App List; apps with a notification show in Recent even if unpinned
• Gallery tile now reliably flips to show pending notifications
```

## Release notes (v1.5.1)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 1.5.1

• Fixed: widget stack tiles now keep each member's own colour while rotating
• Fixed: merging weather (or another no-app live tile) into a stack no longer makes it disappear
• Folders: set a per-app colour, and resize apps up to wide/large on 5-6 column grids
• New: turn any folder into a wide or large widget stack from its overlay
• Fixed: calendar and weather tiles no longer clip text at wide size
```

## Release notes (v1.5.0)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 1.5

• New: Backup & Restore — auto-save on a schedule, browse & restore from visual layout history, or export/import a file (save it to Google Drive for your next device)
• Fresh installs start with the classic flat blue Windows Phone look
• Fixed: app list search now clears after opening an app or pressing back
```

## Release notes (v1.4.1)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 1.4.1

• Fixed: tapping the corner button on a folder or widget stack in edit mode
  now opens the folder overlay instead of deleting all the tiles inside —
  remove apps one by one, and the folder closes automatically when it's empty
```

## Release notes (v1.4.0)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 1.4

• Widget stacks: merge two large tiles into a full-size live-tile carousel — swipe up/down or let it auto-rotate; each stack runs on its own schedule so the screen never all-flips at once
• Large tiles (3×3) now available for any app on 5 and 6-column grids
• Landscape: feed and Start screen shown side by side on wide devices
• Notification tiles on wide and large sizes now show bigger photos and more message lines
• Clock tile back face leads with your alarm time, not the date
```

## Release notes (v1.3.0)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 1.3

• Give any tile its own colour — tap the palette in edit mode to pick an accent, or let TileShell pull the colour straight from the app's icon
• Adjustable tile spacing — drag the spacing slider in Personalize to pack tiles tighter or give them more room
• Battery improvements: background weather, news, and Bing wallpaper workers now wait for a network connection before running, so they never wake the radio on airplane mode
```

## Release notes (v1.2.0)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 1.2

• Choose grid density — 4, 5, or 6 tiles across a row, from Personalize
• New: daily Bing wallpaper, with a viewer to pick from recent days
• Drag a tile into the empty space below the grid to send it to the bottom
• Smoother editing: a moving tile reorders cleanly — folders form only when you pause one tile over another
• Easier merging: line up two same-size tiles to combine them, wherever you grabbed
• A small weather tile now shows the current temperature
```

## Release notes (v1.1.1)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 1.1.1

• Fixed: dragging an app into a folder no longer resizes or reshuffles the apps already inside — each keeps its size and place (wide apps become medium, since folders use small and medium tiles)
• Fixed: play, pause, and skip controls on music tiles now respond to taps, even with system animations off or battery saver on
• Folders now show a combined unread badge, adding up the notification counts of the apps inside
```

## Release notes (v1.1)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 1.1

• Category folders: group your installed apps into a folder in seconds from Personalize — TileShell suggests the apps, you tick the ones you want
• Edit a folder anytime: current apps stay checked; suggested and other apps are listed separately to add or drop
• Organise inside a folder like the Start screen: hold a tile to edit, drag to reorder, resize between small and medium, or pull an app back to Start
• Your folder layout and tile sizes are kept when you update a folder
```

## Release notes (v1.0.4)

*(1.0.3 / code 13 was uploaded to Play then discarded — Play reserves the code, so this ships as 1.0.4.)*

```
TileShell 1.0.4

• People tile now shows photos of only your favourite contacts (and frequently-contacted on older Android) instead of all contacts
```

## Release notes (v1.0.2)

*"What's new" — newest release first. Keep under Play's 500-character limit.*

```
TileShell 1.0.2

• Clock tile shows your real next alarm and updates instantly — tap it to open your clock app
• Live mail & message tiles now show the sender, message, and photo in a clean row, not a full-tile image
• Pick your wallpaper and live photos straight from your gallery
• Grant tile permissions (contacts, calendar, location) anytime from Personalize, and clear chosen photos
• Fixed a stray dot on small tiles with transparent tiles on
```

## Release notes (v1.0)

```
TileShell 1.0 — Windows Phone–style launcher for Android

• Live tiles: clock, weather, calendar, now-playing, people, photos, notifications
• Feed page with news categories, weather card, agenda, and widget hosting
• Deep personalization: 14 accents, glass tiles, blur wallpaper, custom fonts
• Instant screen lock from the Start screen (preserves biometric unlock)
• Full TalkBack support with custom accessibility actions
• Reliable notifications on all OEMs — battery exemption guidance built in
• R8-shrunk release build; baseline profile for <300 ms cold start
```
