package com.tileshell.feature.livetiles

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import com.tileshell.core.data.TileSize
import com.tileshell.core.data.settings.HomeStyle
import com.tileshell.core.data.settings.IconShape
import com.tileshell.core.design.LocalTileFaceColor
import com.tileshell.core.design.TileIcons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.random.Random

private val FaceText: Color
    @Composable get() = LocalTileFaceColor.current
private const val POLL_MS = 3_000L

/**
 * Poll interval while no media session exists at all. The session-changed
 * listener already covers a session *appearing*, so this only needs to be a
 * slow safety net against a missed callback rather than a real poll.
 */
private const val IDLE_POLL_MS = 30_000L
private const val EQ_STEP_MS = 240L

/**
 * What the music tile shows, reduced from the active [MediaController]. `null`
 * media (no controller / no notification access) degrades the tile to static.
 *
 * @property title the track title (front line).
 * @property artist the artist / album-artist (sub line).
 * @property playing whether playback is active — drives the EQ animation and
 *   selects the front (now playing) vs. back (paused) face.
 */
data class NowPlaying(
    val title: String,
    val artist: String,
    val playing: Boolean,
)

/**
 * Builds a [NowPlaying] from raw media fields, or `null` when there is nothing
 * worth showing (no title and no artist). Pure so the title/artist fallbacks and
 * the playing flag are unit-testable without a live [MediaSession].
 *
 * [state] is a [PlaybackState] constant; playback counts as "playing" while it is
 * actively playing or buffering.
 */
fun nowPlayingFrom(title: String?, artist: String?, state: Int): NowPlaying? {
    val t = title?.trim().orEmpty()
    val a = artist?.trim().orEmpty()
    if (t.isEmpty() && a.isEmpty()) return null
    val playing = state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING
    return NowPlaying(title = t.ifEmpty { "now playing" }, artist = a, playing = playing)
}

/**
 * Builds the now-playing track for every active media session, keyed by the
 * owning package (highest-priority session per package wins; sessions with no
 * metadata are skipped). Returns empty when notification access is off (the
 * platform throws) or nothing is playing. The notification-listener [ComponentName]
 * is the access token — the same grant that powers badges/faces, so this needs no
 * extra permission.
 */
private fun buildMediaState(
    manager: MediaSessionManager,
    component: ComponentName,
): MediaState {
    val controllers = runCatching { manager.getActiveSessions(component) }.getOrNull().orEmpty()
    val np = LinkedHashMap<String, NowPlaying>()
    val ctrls = LinkedHashMap<String, MediaController>()
    val art = LinkedHashMap<String, Bitmap>()
    val artUri = LinkedHashMap<String, Uri>()
    for (controller in controllers) {
        val pkg = controller.packageName ?: continue
        // TileShell's own session (LocalMusicPlaybackService — local library,
        // podcasts, radio all share it) is deliberately NOT excluded here
        // anymore — user-reported: "when i play radio or podcast in music
        // hub it is not showing on tile face, neither ... in feed/glance now
        // playing". It used to be skipped entirely to avoid a *different* bug
        // (double-recording into "history" — see MusicHistoryEffect, which is
        // where that exclusion now lives instead, scoped to just history
        // recording rather than blinding the tile/feed to every one of this
        // app's own now-playing sources.
        if (np.containsKey(pkg)) continue // keep the highest-priority session per app
        val md = controller.metadata
        val title = md?.getString(MediaMetadata.METADATA_KEY_TITLE)
        val artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
        val state = controller.playbackState?.state ?: PlaybackState.STATE_NONE
        val now = nowPlayingFrom(title, artist, state) ?: continue
        np[pkg] = now
        ctrls[pkg] = controller
        // Album cover art (FR-2.3): prefer the full album art, then the smaller
        // display/art bitmaps; null when the session carries no artwork.
        val cover = md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: md?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        if (cover != null) {
            art[pkg] = cover
        } else {
            // Several real players (Spotify notably) never embed a Bitmap at
            // all — only a content:// URI, for memory efficiency. Resolved
            // asynchronously by MediaSessionsEffect (this function must stay
            // synchronous/main-thread-safe, so no I/O here).
            val uriString = md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
                ?: md?.getString(MediaMetadata.METADATA_KEY_ART_URI)
                ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI)
            uriString?.let { runCatching { Uri.parse(it) }.getOrNull() }?.let { artUri[pkg] = it }
        }
    }
    return MediaState(np, ctrls, art, artUri)
}

/** Per-package now-playing, live controllers, embedded album art and (when no embedded art exists) its URI. */
private data class MediaState(
    val now: Map<String, NowPlaying>,
    val controllers: Map<String, MediaController>,
    val artwork: Map<String, Bitmap>,
    val artworkUri: Map<String, Uri> = emptyMap(),
)

/**
 * Process-wide now-playing state, keyed by package, published by
 * [MediaSessionsEffect] and read by every music-capable tile (the dedicated music
 * tile and any app tile bound to its own package, e.g. Apple Music / YT Music).
 * One shared listener instead of one per tile. Empty when notification access is
 * off or nothing is playing.
 */
object MediaCenter {
    private val _nowPlaying = MutableStateFlow<Map<String, NowPlaying>>(emptyMap())
    val nowPlaying: StateFlow<Map<String, NowPlaying>> = _nowPlaying.asStateFlow()

    // Per-package album cover art, shown behind the music tile face (FR-2.3). A
    // separate flow from [nowPlaying] since bitmaps are framework objects.
    private val _artwork = MutableStateFlow<Map<String, Bitmap>>(emptyMap())
    val artwork: StateFlow<Map<String, Bitmap>> = _artwork.asStateFlow()

    // The live controllers behind [nowPlaying], for the tile's transport buttons.
    // Refreshed on every publish; commands are guarded so a stale controller no-ops.
    @Volatile
    private var controllers: Map<String, MediaController> = emptyMap()

    fun publish(
        map: Map<String, NowPlaying>,
        controllers: Map<String, MediaController>,
        artwork: Map<String, Bitmap>,
    ) {
        _nowPlaying.value = map
        this.controllers = controllers
        // Merge, don't replace: a package's art may already have been
        // resolved asynchronously from a URI (see updateArtwork /
        // MediaSessionsEffect) since the last publish, and this call's own
        // [artwork] only ever carries freshly-read *embedded* bitmaps for the
        // current session set — replacing wholesale would wipe that out and
        // flash the art in and out on every poll tick. An embedded bitmap
        // still wins when present. Packages no longer playing are dropped so
        // art doesn't leak forever.
        _artwork.value = _artwork.value.filterKeys { it in map.keys } + artwork
    }

    /**
     * Patches in one package's art once resolved asynchronously from a URI
     * (see [MediaSessionsEffect] — `buildMediaState` never does I/O itself).
     * No-ops if that session already ended by the time decoding finished.
     */
    fun updateArtwork(packageName: String, bitmap: Bitmap) {
        if (packageName !in _nowPlaying.value.keys) return
        _artwork.value = _artwork.value + (packageName to bitmap)
    }

    fun clear() {
        _nowPlaying.value = emptyMap()
        _artwork.value = emptyMap()
        controllers = emptyMap()
    }

    private fun controllerFor(packageName: String?): MediaController? = when {
        packageName != null -> controllers[packageName]
        else -> controllers.entries
            .firstOrNull { it.value.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?.value ?: controllers.values.firstOrNull()
    }

    /** Toggle play/pause on the session for [packageName] (or the playing one). */
    fun togglePlayPause(packageName: String?) {
        val controller = controllerFor(packageName) ?: return
        runCatching {
            val playing = controller.playbackState?.state == PlaybackState.STATE_PLAYING
            if (playing) controller.transportControls.pause()
            else controller.transportControls.play()
        }
    }

    fun skipToNext(packageName: String?) {
        runCatching { controllerFor(packageName)?.transportControls?.skipToNext() }
    }

    fun skipToPrevious(packageName: String?) {
        runCatching { controllerFor(packageName)?.transportControls?.skipToPrevious() }
    }
}

/**
 * A pending "open the music hub at this page" request from the dedicated
 * music tile's own back-face menu (user-requested: "live tile of music hub
 * flip side should have menus like library apps podcast and radio"). A
 * lightweight, process-wide signal — the same cross-module-bridging shape
 * [MediaCenter] itself already uses — rather than threading a callback all
 * the way down through `TileView`/`AppTileContent` (used from many call
 * sites: the top-level grid, folder mini-grids, widget stacks) just for this
 * one tap target. `StartScreen` observes [pendingPage] once, at its own top
 * level, and calls the real `StartViewModel.openMusicHub(page)`.
 */
object MusicHubNavigation {
    private val _pendingPage = MutableStateFlow<String?>(null)
    val pendingPage: StateFlow<String?> = _pendingPage.asStateFlow()

    fun requestPage(page: String) {
        _pendingPage.value = page
    }

    /** Called once the request has been acted on, so it isn't replayed. */
    fun consume() {
        _pendingPage.value = null
    }
}

/**
 * Binds the active media sessions into [MediaCenter] for the whole Start screen
 * (call once). A single [MediaSessionManager] listener catches session add/remove;
 * a light poll while [active] catches in-session track/playback changes that don't
 * fire the callback. All calls are guarded — denied access publishes an empty map,
 * so every music tile degrades rather than crashing.
 */
@Composable
fun MediaSessionsEffect(active: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Which "package|uri" art lookups have already been attempted this
    // session — a URI-only session republishes its identical metadata on
    // every poll tick, and without this a slow/failed decode would be
    // retried every few seconds forever.
    val attemptedArtUris = remember { mutableSetOf<String>() }

    // Resolves any artwork this build() pass could only find as a URI, off
    // the main thread, patching each one into MediaCenter as it completes —
    // buildMediaState itself must stay synchronous/allocation-only so it's
    // safe to call from a MediaController.Callback on the main thread.
    fun resolveArtworkAsync(artUri: Map<String, Uri>) {
        artUri.forEach { (pkg, uri) ->
            if (!attemptedArtUris.add("$pkg|$uri")) return@forEach
            scope.launch(Dispatchers.IO) {
                val bitmap = runCatching {
                    context.contentResolver.openInputStream(uri)?.use(BitmapFactory::decodeStream)
                }.getOrNull()
                if (bitmap != null) MediaCenter.updateArtwork(pkg, bitmap)
            }
        }
    }

    DisposableEffect(context) {
        val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE)
            as? MediaSessionManager
        val component = ComponentName(context, TileNotificationListenerService::class.java)
        if (manager == null) {
            MediaCenter.clear()
            return@DisposableEffect onDispose { }
        }
        val handler = Handler(Looper.getMainLooper())
        // Per-controller callbacks give live play/pause + track-change updates even
        // when the poll is gated off (e.g. on the feed page) — the session-changed
        // listener alone only fires on session add/remove, not playback/metadata.
        val perController = mutableListOf<Pair<MediaController, MediaController.Callback>>()

        // Republish the snapshot without re-binding callbacks (playback/metadata tick).
        val publishNow = {
            val state = buildMediaState(manager, component)
            MediaCenter.publish(state.now, state.controllers, state.artwork)
            resolveArtworkAsync(state.artworkUri)
        }
        // Re-read the session set, publish, and (re)register a callback on each
        // controller. Called on first run and whenever the session set changes.
        lateinit var rebind: () -> Unit
        rebind = {
            perController.forEach { (c, cb) -> runCatching { c.unregisterCallback(cb) } }
            perController.clear()
            val state = buildMediaState(manager, component)
            MediaCenter.publish(state.now, state.controllers, state.artwork)
            resolveArtworkAsync(state.artworkUri)
            state.controllers.values.forEach { controller ->
                val cb = object : MediaController.Callback() {
                    override fun onPlaybackStateChanged(s: PlaybackState?) = publishNow()
                    override fun onMetadataChanged(m: MediaMetadata?) = publishNow()
                    override fun onSessionDestroyed() = rebind()
                }
                runCatching { controller.registerCallback(cb, handler) }
                perController.add(controller to cb)
            }
        }
        val listener = MediaSessionManager.OnActiveSessionsChangedListener { rebind() }
        val registered = runCatching {
            manager.addOnActiveSessionsChangedListener(listener, component)
        }.isSuccess
        rebind()
        onDispose {
            perController.forEach { (c, cb) -> runCatching { c.unregisterCallback(cb) } }
            perController.clear()
            if (registered) runCatching { manager.removeOnActiveSessionsChangedListener(listener) }
        }
    }
    LaunchedEffect(active, context) {
        if (!active) return@LaunchedEffect
        val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE)
            as? MediaSessionManager ?: return@LaunchedEffect
        val component = ComponentName(context, TileNotificationListenerService::class.java)
        while (true) {
            val state = buildMediaState(manager, component)
            MediaCenter.publish(state.now, state.controllers, state.artwork)
            resolveArtworkAsync(state.artworkUri)
            // This poll exists only to catch in-session track/position changes
            // that some players never report through MediaController.Callback.
            // With no session at all there is nothing to miss — a session
            // *appearing* is delivered reliably by the
            // OnActiveSessionsChangedListener registered above — so idling here
            // costs a getActiveSessions() binder round-trip into system_server
            // every few seconds for nothing, which is the common case on a
            // device with no music playing. Back off hard until something is
            // actually playing.
            delay(if (state.controllers.isEmpty()) IDLE_POLL_MS else POLL_MS)
        }
    }
}

/**
 * One-shot rebuild + publish of the media snapshot. Lets a surface that shows
 * now-playing but sits outside the live-tile gate (the feed page) keep itself
 * fresh by polling, since per-app `MediaController.Callback`s are unreliable on
 * some players. Guarded — a denied/absent manager just no-ops.
 */
fun refreshMediaSessions(context: Context) {
    val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE)
        as? MediaSessionManager ?: return
    val component = ComponentName(context, TileNotificationListenerService::class.java)
    runCatching {
        val state = buildMediaState(manager, component)
        MediaCenter.publish(state.now, state.controllers, state.artwork)
    }
}

/**
 * The live music tile (FR-2.3): front = animated EQ bars + track title/artist
 * (prototype `liveFace('music')`), back = "paused / tap to resume". Reads
 * [MediaCenter]. When [packageName] is set the tile shows *that app's* now-playing
 * (so an Apple Music / YT Music app tile shows its own song); when null it shows
 * whatever is currently playing (the dedicated music tile). EQ bars animate only
 * while playing and the live gate is [active]. With no matching session it renders
 * [fallback].
 */
@Composable
fun MusicTileFace(
    flipped: Boolean,
    active: Boolean,
    fallback: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    packageName: String? = null,
    // Whether the transport buttons accept taps. Separate from [active] (which
    // only gates the EQ animation) so play/pause/skip stay operable even when the
    // live-tile animation gate is held low (animations off, battery saver) — they
    // should only go inert in edit mode, where the grid owns all touch.
    interactive: Boolean = active,
    // Drives MusicFront's layout — the stacked (EQ / title / artist / controls)
    // column needs more height than a single grid row provides, so a one-row
    // size (WIDE_SMALL, BANNER) switches to a compact horizontal row instead.
    // Default MEDIUM matches every pre-existing call site's actual shape.
    size: TileSize = TileSize.MEDIUM,
    homeStyle: HomeStyle = HomeStyle.TILES,
    iconShape: IconShape = IconShape.ORIGINAL,
    themedIcons: Boolean = false,
) {
    val media by MediaCenter.nowPlaying.collectAsState()
    val artworkMap by MediaCenter.artwork.collectAsState()
    // The dedicated hub tile — never bound to a specific app — gets a
    // quick-nav menu on its back face regardless of whether anything is
    // currently playing (see below); a tile bound to a specific app
    // (Apple Music / YT Music) never does, since that menu is TileShell's
    // own hub, not that app's.
    val isHubTile = packageName == null
    // The package whose now-playing this tile shows: the bound app for a music-app
    // tile (Apple Music / YT Music), else the source of the playing session for the
    // generic music tile — so its launcher icon can sit in the corner either way.
    val iconPackage: String?
    val np: NowPlaying?
    if (packageName != null) {
        iconPackage = packageName
        np = media[packageName]
    } else {
        val entry = media.entries.firstOrNull { it.value.playing } ?: media.entries.firstOrNull()
        iconPackage = entry?.key
        np = entry?.value
    }
    val art = iconPackage?.let { artworkMap[it] }?.asImageBitmap()

    if (np == null) {
        if (!isHubTile) return fallback()
        // The dedicated music tile still flips to its quick-nav menu with
        // nothing currently playing — user-requested ("live tile of music
        // hub flip side should have menus like library apps podcast and
        // radio"), arguably the tile's more common resting state.
        FlipTile(
            flipped = flipped,
            modifier = modifier.fillMaxSize(),
            front = { fallback() },
            back = { MusicHubMenuBack(size) },
        )
        return
    }

    FlipTile(
        // Unlike the other live faces' back sides, a bound-app MusicBack makes
        // an actual playback-state claim ("paused / tap to resume") rather
        // than just more content — so it must never show while np.playing is
        // true, even though the shared flip scheduler ticks this tile on a
        // blind timer with no idea what it's currently displaying. The hub
        // tile's own menu back has no such claim, so it's exempt.
        flipped = flipped && (isHubTile || !np.playing),
        modifier = modifier.fillMaxSize(),
        front = {
            MusicFront(
                np,
                animate = active && np.playing,
                interactive = interactive,
                packageName = iconPackage,
                art = art,
                size = size,
                homeStyle = homeStyle,
                iconShape = iconShape,
                themedIcons = themedIcons,
            )
        },
        back = {
            if (isHubTile) {
                MusicHubMenuBack(size)
            } else {
                MusicBack(
                    packageName = iconPackage,
                    art = art,
                    homeStyle = homeStyle,
                    iconShape = iconShape,
                    themedIcons = themedIcons,
                )
            }
        },
    )
}

// label to TileIcons key — user-requested ("instead of labels can we also
// show icons for individual menu item"). "radio" has no dedicated glyph in
// TileIcons; "wifi" (concentric signal arcs) is the closest visual match to
// a broadcast/radio-wave concept already in the set. Must match MusicHubScreen
// .kt's own HUB_PIVOTS entries exactly — these labels double as the page
// identity MusicHubNavigation/MusicHubScreen route on, not just display text.
private val MUSIC_HUB_MENU_ITEMS = listOf(
    "music library" to "music",
    "podcasts" to "podcast",
    "radio" to "wifi",
    "apps" to "app",
)

/**
 * The dedicated music tile's back face — a compact quick-nav menu into the
 * hub's own sections (user-requested: "live tile of music hub flip side
 * should have menus like library apps podcast and radio"). Tapping a label
 * posts to [MusicHubNavigation], which `StartScreen` turns into a real
 * `StartViewModel.openMusicHub(page)` call — see that object's own doc
 * comment for why this is a process-wide signal rather than a threaded
 * callback. No separate "music" corner glyph any more — briefly added, then
 * removed once every menu item got its own icon (user-requested: "tile
 * music icon not needed now as each label has icons").
 */
@Composable
private fun MusicHubMenuBack(size: TileSize) {
    TileImageBackground(image = null, modifier = Modifier.fillMaxSize()) {
        if (size.rows == 1 && size.cols > 1) {
            // One grid row tall (WIDE_SMALL/BANNER) — matches MusicFront's
            // own layout switch for the same shapes.
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (size.cols >= 4) Arrangement.spacedBy(10.dp) else Arrangement.SpaceEvenly,
            ) {
                MUSIC_HUB_MENU_ITEMS.forEach { (label, iconKey) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { MusicHubNavigation.requestPage(label) },
                        ),
                    ) {
                        Icon(TileIcons[iconKey], contentDescription = label, tint = FaceText, modifier = Modifier.size(if (size.cols >= 4) 14.dp else 20.dp))
                        // Names only where four fit in a row; two columns wide has room for the icons alone.
                        if (size.cols >= 4) {
                            Spacer(Modifier.width(4.dp))
                            Text(text = label, color = FaceText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        } else {
            val iconsOnly = size.cols <= 1
            Column(
                modifier = Modifier.fillMaxSize().padding(if (iconsOnly) 4.dp else 11.dp),
                verticalArrangement = if (iconsOnly) Arrangement.SpaceEvenly else Arrangement.Center,
                horizontalAlignment = if (iconsOnly) Alignment.CenterHorizontally else Alignment.Start,
            ) {
                MUSIC_HUB_MENU_ITEMS.forEachIndexed { index, (label, iconKey) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { MusicHubNavigation.requestPage(label) },
                        ),
                    ) {
                        Icon(TileIcons[iconKey], contentDescription = label, tint = FaceText, modifier = Modifier.size(if (iconsOnly) 22.dp else 16.dp))
                        if (!iconsOnly) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = label,
                                color = FaceText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (!iconsOnly && index < MUSIC_HUB_MENU_ITEMS.lastIndex) Spacer(Modifier.height(6.dp))
                }
            }
        }
    }
}

@Composable
private fun MusicFront(
    np: NowPlaying,
    animate: Boolean,
    interactive: Boolean,
    packageName: String?,
    art: ImageBitmap?,
    size: TileSize,
    homeStyle: HomeStyle = HomeStyle.TILES,
    iconShape: IconShape = IconShape.ORIGINAL,
    themedIcons: Boolean = false,
) {
    TileImageBackground(art, modifier = Modifier.fillMaxSize()) {
    Box(modifier = Modifier.fillMaxSize()) {
        if (size.rows == 1 && size.cols > 1) {
            // One grid row tall (WIDE_SMALL/BANNER, drag-resize-only presets):
            // the stacked EQ/title/artist/spacer/controls column below needs
            // more height than a single row provides, which silently clipped
            // the controls row off the bottom — laid out as one horizontal row
            // instead, title+artist on the left, compact controls on the right.
            Row(
                // The app's icon sits in the top-left corner: start the text after it.
                modifier = Modifier.fillMaxSize().padding(start = if (packageName != null) 8.dp + APP_ICON_CORNER_SIZE + 6.dp else 11.dp, end = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = np.title,
                        color = FaceText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (np.artist.isNotEmpty()) {
                        Text(
                            text = np.artist,
                            color = FaceText.copy(alpha = 0.82f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
                MusicControls(
                    playing = np.playing,
                    enabled = interactive && packageName != null,
                    packageName = packageName,
                    compact = true,
                )
            }
        } else {
            Column(
                // The app's icon sits in the top-left corner: the equaliser and text start below it
                // (they used to run under it).
                modifier = Modifier.fillMaxSize().padding(
                    start = 11.dp, end = 11.dp, bottom = 11.dp,
                    top = if (packageName != null) 8.dp + APP_ICON_CORNER_SIZE + 4.dp else 11.dp,
                ),
                verticalArrangement = Arrangement.Center,
            ) {
                EqBars(animate = animate)
                Spacer(Modifier.height(7.dp))
                Text(
                    text = np.title,
                    color = FaceText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (np.artist.isNotEmpty()) {
                    Text(
                        text = np.artist,
                        color = FaceText.copy(alpha = 0.82f),
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.weight(1f))
                // Transport controls — clickable only while the live gate is active
                // (so edit-mode drag/select isn't intercepted); they consume the tap,
                // so the tile doesn't also launch the app.
                MusicControls(
                    playing = np.playing,
                    enabled = interactive && packageName != null,
                    packageName = packageName,
                )
            }
        }
        // The playing app's own launcher icon, top-left (matches notification tiles).
        if (packageName != null) {
            AppIconCorner(
                packageName = packageName,
                homeStyle = homeStyle,
                iconShape = iconShape,
                themedIcons = themedIcons,
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
            )
        }
    }
    }
}

@Composable
private fun MusicControls(playing: Boolean, enabled: Boolean, packageName: String?, compact: Boolean = false) {
    MediaTransportControls(
        playing = playing,
        packageName = packageName,
        tint = FaceText,
        enabled = enabled,
        compact = compact,
    )
}

/**
 * Previous / play-pause / next transport row driving the [MediaCenter] session for
 * [packageName] (or the active one when null). Reusable across the music tile and
 * the feed's now-playing card; [tint] colours the icons for the host surface.
 */
@Composable
fun MediaTransportControls(
    playing: Boolean,
    packageName: String?,
    tint: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    // Shrinks the buttons to fit a single grid row's height (WIDE_SMALL/
    // BANNER music tile) — every other caller (the ordinary music tile, the
    // feed's now-playing card) keeps the normal, larger touch target.
    compact: Boolean = false,
    // Explicit overrides for a caller that wants a size other than the
    // compact/normal default — e.g. the music hub's own "now playing" page,
    // whose buttons are the page's main interactive element and read as too
    // small at the shared default (user-requested).
    buttonSize: Dp = if (compact) 26.dp else 34.dp,
    iconSize: Dp = if (compact) 16.dp else 22.dp,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 8.dp),
    ) {
        ControlButton("prev", "previous", enabled, tint, buttonSize, iconSize) { MediaCenter.skipToPrevious(packageName) }
        ControlButton(
            iconKey = if (playing) "pause" else "play",
            description = if (playing) "pause" else "play",
            enabled = enabled,
            tint = tint,
            buttonSize = buttonSize,
            iconSize = iconSize,
        ) { MediaCenter.togglePlayPause(packageName) }
        ControlButton("next", "next", enabled, tint, buttonSize, iconSize) { MediaCenter.skipToNext(packageName) }
    }
}

@Composable
private fun ControlButton(
    iconKey: String,
    description: String,
    enabled: Boolean,
    tint: Color,
    buttonSize: Dp,
    iconSize: Dp,
    onClick: () -> Unit,
) {
    // Glass or monochrome icon style: each button is a round glass plate with the glyph in its glass colour.
    val plated = com.tileshell.core.design.LocalGlassIcons.current || com.tileshell.core.design.LocalMonochromeIconPlate.current != null
    if (plated) {
        com.tileshell.core.design.GlassPlate(
            color = com.tileshell.core.design.LocalAccent.current,
            shape = CircleShape,
            size = buttonSize,
            modifier = Modifier.clip(CircleShape).clickable(enabled = enabled, onClick = onClick),
        ) { face ->
            Icon(imageVector = TileIcons[iconKey], contentDescription = description, tint = face, modifier = Modifier.size(iconSize))
        }
        return
    }
    Box(
        modifier = Modifier
            .size(buttonSize)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = TileIcons[iconKey],
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun MusicBack(
    packageName: String?,
    art: ImageBitmap?,
    homeStyle: HomeStyle = HomeStyle.TILES,
    iconShape: IconShape = IconShape.ORIGINAL,
    themedIcons: Boolean = false,
) {
    TileImageBackground(art, modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.fillMaxSize().padding(11.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(text = "paused", color = FaceText, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text(text = "tap to resume", color = FaceText.copy(alpha = 0.82f), fontSize = 12.sp)
            }
            if (packageName != null) {
                AppIconCorner(
                    packageName = packageName,
                    homeStyle = homeStyle,
                    iconShape = iconShape,
                    themedIcons = themedIcons,
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                )
            }
        }
    }
}

private const val EQ_BARS = 5

/**
 * Five equaliser bars (prototype `.eqbars`). While [animate], each bar's height
 * steps to a fresh random level every [EQ_STEP_MS] and tweens there, giving the
 * bouncing-EQ look; when paused / off-screen the bars settle to a flat baseline so
 * an idle launcher does no per-frame work.
 */
@Composable
private fun EqBars(animate: Boolean) {
    var levels by remember { mutableStateOf(List(EQ_BARS) { 0.35f }) }
    LaunchedEffect(animate) {
        if (!animate) {
            levels = List(EQ_BARS) { 0.3f }
            return@LaunchedEffect
        }
        while (true) {
            levels = List(EQ_BARS) { 0.3f + Random.nextFloat() * 0.7f }
            delay(EQ_STEP_MS)
        }
    }
    Row(
        modifier = Modifier.height(22.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        levels.forEach { level ->
            val h by animateFloatAsState(targetValue = level, animationSpec = tween(180), label = "eq")
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight(h)
                    .clip(RoundedCornerShape(1.dp))
                    .background(FaceText),
            )
        }
    }
}
