package com.tileshell.feature.livetiles

import com.tileshell.core.design.hubBackground
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.layout.aspectRatio
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tileshell.core.data.TileSize
import com.tileshell.core.design.ColorTokens
import com.tileshell.core.design.HubAppBar
import com.tileshell.core.design.rightScreenActions
import com.tileshell.core.design.rememberRightScreenPage
import com.tileshell.core.design.HubAppBarAction
import com.tileshell.core.design.HubFilter
import com.tileshell.core.design.HubPanorama
import com.tileshell.core.design.LocalTileFaceColor
import com.tileshell.core.design.SheetStage
import com.tileshell.core.design.hubReveal
import com.tileshell.core.design.rememberHubOrigin
import com.tileshell.core.design.TileAccents
import com.tileshell.core.design.TileIcons
import com.tileshell.core.design.colorTokens
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

private val NEWS_PIVOTS = listOf("top stories", "my topics", "saved", "live tv")
private const val LIVE_PAGE = 3
private val statusGate = Semaphore(4)

/**
 * The news hub: the feed's stories as a Windows Phone panorama. "top stories"
 * (a lead with its picture, then headlines), "my topics" (the same stories by
 * topic), "saved" (stories kept to read later, on this phone only) and "live
 * tv" (news channels broadcasting on YouTube for the countries followed in the
 * news settings, each opening in YouTube; the "+" picks channels).
 *
 * It reads the news the feed worker already keeps and asks for a refresh when
 * opened and on the refresh button; nothing polls. A live channel's on-air state
 * is read from YouTube's own page when the live tv page is shown and on refresh.
 */
@Composable
fun NewsHubScreen(
    visible: Boolean,
    dark: Boolean,
    accentId: String,
    onDismiss: () -> Unit,
    onPinHub: () -> Unit,
    pinMessages: kotlinx.coroutines.flow.Flow<String> = kotlinx.coroutines.flow.emptyFlow(),
    rightHalf: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(300, easing = CubicBezierEasing(0.22f, 0.61f, 0.36f, 1f)),
        label = "newsHubProgress",
    )
    if (!visible && progress == 0f) return
    val hubOrigin = rememberHubOrigin()

    val tokens = colorTokens(dark)
    val accent = TileAccents.forId(accentId)
    val context = LocalContext.current
    val feed by remember { FeedStore.create(context).data }.collectAsState(initial = FeedData())
    val saved by NewsMarks.saved.collectAsState()
    val read by NewsMarks.read.collectAsState()
    val pagerState = rememberPagerState(pageCount = { NEWS_PIVOTS.size })

    var picking by remember { mutableStateOf(false) }
    var prefsTick by remember { mutableIntStateOf(0) }
    var statusTick by remember { mutableIntStateOf(0) }
    var liveRegion by remember { mutableStateOf<String?>(null) }
    var settingsOpen by remember { mutableStateOf(false) }
    // The keyboard belongs to the text boxes of the sub screens only: it goes when they close and when the hub does,
    // so it never comes up on Start behind a field that no longer exists.
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    LaunchedEffect(visible, picking, settingsOpen) {
        if (!visible || (!picking && !settingsOpen)) {
            keyboard?.hide()
            focusManager.clearFocus(force = true)
        }
    }
    DisposableEffect(Unit) { onDispose { keyboard?.hide() } }
    val turned = LocalConfiguration.current.orientation
    LaunchedEffect(turned) { if (!picking && !settingsOpen) keyboard?.hide() }
    var playing by remember { mutableStateOf<LiveChannel?>(null) }
    var fullscreenHide by remember { mutableStateOf<(() -> Unit)?>(null) }

    LaunchedEffect(visible) {
        if (visible) {
            NewsMarks.load(context)
            // Same staleness rule as the glance page: opening the hub twice in a few minutes fetched every feed twice.
            if (com.tileshell.core.data.shouldRefreshFeedOnOpen(System.currentTimeMillis(), com.tileshell.core.data.FeedUsagePrefs.lastRefreshedAtMillis(context))) {
                FeedRefreshWorker.refreshNow(context)
            }
        }
    }
    BackHandler(enabled = visible) {
        when {
            fullscreenHide != null -> fullscreenHide?.invoke()
            settingsOpen -> settingsOpen = false
            picking -> picking = false
            else -> onDismiss()
        }
    }

    val regions = remember(feed.regions) { feed.regions.filterNot(::isNewsLanguage).ifEmpty { setOf(INTERNATIONAL_REGION_CODE) }.toList().sorted() }
    val regionNow = liveRegion?.takeIf { it in regions } ?: regions.first()
    val customChannels = remember(prefsTick) { NewsLivePrefs.custom(context) }
    val chosen = remember(prefsTick) { NewsLivePrefs.chosen(context) }
    val channels = remember(feed.regions, chosen, customChannels) { effectiveLiveChannels(feed.regions, chosen, customChannels) }

    val onLivePage = pagerState.currentPage == LIVE_PAGE
    // Turning the phone changes the panorama's page width and can leave it on another page (or between two). The
    // page the person last scrolled to is remembered ([anchorPage], set only after a scroll) and returned to, so the
    // live tv page, and the video in it, stay put through a turn.
    var anchorPage by remember { mutableIntStateOf(0) }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.isScrollInProgress }.collect { scrolling -> if (!scrolling) anchorPage = pagerState.currentPage }
    }
    val orientation = LocalConfiguration.current.orientation
    var firstLayout by remember { mutableStateOf(true) }
    LaunchedEffect(orientation) {
        if (firstLayout) firstLayout = false else pagerState.scrollToPage(anchorPage)
    }
    // Leaving the launcher (Home, another app, screen off) ends the video too: an embedded player does not reliably
    // stop when paused, and keeps decoding and streaming unseen.
    val playerOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(playerOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) playing = null
        }
        playerOwner.lifecycle.addObserver(observer)
        onDispose { playerOwner.lifecycle.removeObserver(observer) }
    }
    // A video ends when closed, when the hub closes, when a sub screen opens, or when the person leaves the live tv page.
    LaunchedEffect(visible, picking, settingsOpen, anchorPage, fullscreenHide) {
        if (fullscreenHide == null && (!visible || picking || settingsOpen || anchorPage != LIVE_PAGE)) playing = null
    }
    // Process-wide, so closing and reopening the hub does not refetch every channel's YouTube page.
    val statusCache = LiveStatusCacheImpl
    val statuses by produceState(emptyMap<String, LiveStatus?>(), visible, onLivePage, channels, statusTick) {
        if (!visible || !onLivePage) return@produceState
        val wanted = channels.map { it.handle }.distinct()
        value = statusCache.filterKeys { it in wanted }
        val missing = wanted.filter { it !in statusCache }
        if (missing.isEmpty()) return@produceState
        coroutineScope {
            missing.map { h ->
                async {
                    val s = statusGate.withPermit { fetchLiveStatus(h) }
                    statusCache.put(h, s)
                    value = statusCache.filterKeys { it in wanted }
                }
            }.awaitAll()
        }
    }

    val nowMs = remember(feed.articles) { System.currentTimeMillis() }
    val articles = remember(feed.articles) { feed.articles.sortedByDescending { it.publishedAtMillis } }

    SheetStage(rightHalf = rightHalf, spanHinge = true, modifier = modifier) {
      Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                // Only while sliding in or out: a layer left on the hub keeps the embedded video black.
                .then(if (progress < 1f) Modifier.hubReveal(hubOrigin) { progress } else Modifier)
                .hubBackground(tokens.bg)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
                .statusBarsPadding()
                .navigationBarsPadding()
                // The keyboard lifts the hub so the field being typed in stays above it.
                .imePadding(),
        ) {
            if (settingsOpen) {
                NewsSettingsScreen(feed = feed, tokens = tokens, accent = accent, modifier = Modifier.weight(1f))
            } else if (picking) {
                ChannelPicker(
                    followed = regions,
                    current = channels,
                    tokens = tokens,
                    accent = accent,
                    onChanged = { prefsTick++ },
                    modifier = Modifier.weight(1f),
                )
            } else {
                HubPanorama(
                    title = "news",
                    sections = NEWS_PIVOTS,
                    pagerState = pagerState,
                    tokens = tokens,
                    modifier = Modifier.weight(1f),
                    pinned = {
                        // The video sits here, under the title and outside the sliding pages (inside one it stays black).
                        val playingNow = playing
                        val playingId = playingNow?.let { statuses[it.handle]?.videoId }
                        if (playingNow != null && playingId != null) {
                            // The full width, but never more than ~45% of the screen height (landscape), so the list keeps
                            // room. Worked out from the configuration (no measuring wrapper around the video).
                            val cfg = LocalConfiguration.current
                            val width = minOf((cfg.screenWidthDp - 36).dp, (cfg.screenHeightDp * 0.45f * 16f / 9f).dp).coerceAtLeast(200.dp)
                            Box(modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp).width(width)) {
                                LivePlayer(playingNow, playingId, tokens, accent, onClose = { playing = null }, onFullscreen = { hide -> fullscreenHide = hide }, context = context)
                            }
                        }
                    },
                ) { page ->
                    when (page) {
                        0 -> TopStoriesPage(articles, read, saved.map { it.link }.toSet(), nowMs, tokens, accent, context)
                        1 -> TopicsPage(articles, feed.sources, read, saved.map { it.link }.toSet(), nowMs, tokens, accent, context)
                        2 -> SavedPage(saved, read, nowMs, tokens, accent, context)
                        else -> LiveTvPage(
                            regions = regions,
                            region = regionNow,
                            onRegion = { liveRegion = it },
                            channels = channels.filter { it.region.equals(regionNow, ignoreCase = true) },
                            statuses = statuses,
                            tokens = tokens,
                            accent = accent,
                            onChoose = { picking = true },
                            playing = playing,
                            onPlay = { playing = it },
                            context = context,
                        )
                    }
                }
            }
            // With the keyboard up the bar would only eat the room the field needs.
            val keyboardUp = WindowInsets.ime.getBottom(LocalDensity.current) > 0
            val typing = keyboardUp && (picking || settingsOpen)
            if (!typing) HubPinNote(pinMessages, tokens, accent)
            // The bar's buttons for a section; the second screen of a split window gets the ones for its own section.
            val barActions: (Int) -> List<HubAppBarAction> = { forPage ->
                buildList {
                    add(HubAppBarAction("back", "back") { if (settingsOpen) settingsOpen = false else if (picking) picking = false else onDismiss() })
                    if (!settingsOpen) add(HubAppBarAction("settings", "news settings", "settings") { picking = false; settingsOpen = true })
                    if (((forPage == LIVE_PAGE) || picking) && !settingsOpen) {
                        add(HubAppBarAction("plus", "choose channels", "channels") { picking = true })
                    }
                    add(
                        HubAppBarAction("refresh", "refresh the news", "refresh") {
                            FeedRefreshWorker.refreshNow(context)
                            statusCache.clear()
                            statusTick++
                        },
                    )
                    add(HubAppBarAction("pin", "pin news to start", "pin to start", onPinHub))
                }
            }
            val leftBar = barActions(pagerState.currentPage)
            val rightBar = rightScreenActions(leftBar, rememberRightScreenPage(pagerState)?.let(barActions))
            if (!typing) HubAppBar(
                tokens = tokens,
                actions = leftBar,
                rightActions = rightBar,
            )
        }
      }
    }
}

/** Scrolls the focused field into the room left above the keyboard (which arrives after the field is focused). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.keepAboveKeyboard(): Modifier {
    val requester = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    val imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(focused, imeBottom) { if (focused && imeBottom > 0) requester.bringIntoView() }
    return this.bringIntoViewRequester(requester).onFocusChanged { focused = it.isFocused }
}

// --- opening --------------------------------------------------------------------

private fun openLink(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (runCatching { context.startActivity(intent) }.isFailure) {
        Toast.makeText(context, "nothing can open this link", Toast.LENGTH_SHORT).show()
    }
}

private fun openArticle(context: Context, article: FeedArticle) {
    NewsMarks.markRead(context, article.link)
    openLink(context, article.link)
}

// --- story pages ----------------------------------------------------------------

@Composable
private fun EmptyNote(text: String, tokens: ColorTokens) {
    Text(text, color = tokens.fgDim, fontSize = 15.sp, modifier = Modifier.padding(vertical = 12.dp))
}

@Composable
private fun TopStoriesPage(
    articles: List<FeedArticle>,
    read: List<String>,
    saved: Set<String>,
    nowMs: Long,
    tokens: ColorTokens,
    accent: Color,
    context: Context,
) {
    val lead = remember(articles) { articles.firstOrNull { it.imageUrl != null } ?: articles.firstOrNull() }
    val rest = remember(articles, lead) { articles.filter { it !== lead }.take(40) }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 4.dp)) {
        if (lead == null) {
            item(key = "empty") { EmptyNote("no stories yet. they arrive a moment after opening, or press refresh.", tokens) }
        } else {
            item(key = "lead") { LeadStory(lead, lead.link in read, lead.link in saved, nowMs, tokens, accent, context) }
        }
        items(rest, key = { it.link }) { a -> StoryRow(a, a.link in read, a.link in saved, nowMs, tokens, accent, context) }
    }
}

@Composable
private fun TopicsPage(
    articles: List<FeedArticle>,
    sources: List<FeedSource>,
    read: List<String>,
    saved: Set<String>,
    nowMs: Long,
    tokens: ColorTokens,
    accent: Color,
    context: Context,
) {
    // Topics are the categories of the feeds the stories came from, in the settings' order.
    val byTopic = remember(articles, sources) { articles.groupBy { topicOf(it, sources) } }
    val topics = remember(byTopic) {
        TOPIC_LABELS.keys.filter { it in byTopic } + byTopic.keys.filter { it !in TOPIC_LABELS }
    }
    var choice by remember { mutableStateOf<String?>(null) }
    val topic = choice?.takeIf { it in topics } ?: topics.firstOrNull()
    val shown = remember(byTopic, topic) { byTopic[topic].orEmpty().take(50) }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 4.dp)) {
        if (topics.isEmpty()) {
            item(key = "empty") { EmptyNote("no stories yet. they arrive a moment after opening, or press refresh.", tokens) }
        } else {
            item(key = "topics") {
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                ) { topics.forEach { t -> HubFilter(TOPIC_LABELS[t] ?: t, topic == t, tokens, accent) { choice = t } } }
            }
        }
        items(shown, key = { it.link }) { a -> StoryRow(a, a.link in read, a.link in saved, nowMs, tokens, accent, context) }
    }
}

@Composable
private fun SavedPage(
    saved: List<FeedArticle>,
    read: List<String>,
    nowMs: Long,
    tokens: ColorTokens,
    accent: Color,
    context: Context,
) {
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 4.dp)) {
        item(key = "note") {
            Text("saved stories stay on this phone. tap ★ on a story to keep it here.", color = tokens.fgDim, fontSize = 12.sp, modifier = Modifier.padding(bottom = 4.dp))
        }
        if (saved.isEmpty()) item(key = "empty") { EmptyNote("nothing saved yet", tokens) }
        items(saved, key = { it.link }) { a -> StoryRow(a, a.link in read, true, nowMs, tokens, accent, context) }
    }
}

@Composable
private fun SaveMark(on: Boolean, accent: Color, tokens: ColorTokens, onClick: () -> Unit) {
    Text(
        if (on) "★" else "☆",
        color = if (on) accent else tokens.fgDim,
        fontSize = 20.sp,
        modifier = Modifier.clickable(onClick = onClick).padding(start = 10.dp, top = 4.dp, bottom = 4.dp),
    )
}

@Composable
private fun LeadStory(a: FeedArticle, read: Boolean, saved: Boolean, nowMs: Long, tokens: ColorTokens, accent: Color, context: Context) {
    val image = rememberRemoteImage(a.imageUrl)
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp).clickable { openArticle(context, a) }) {
        if (a.imageUrl != null) {
            Box(modifier = Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(com.tileshell.core.design.LocalTileCornerRadius.current.dp)).background(accent.copy(alpha = 0.25f))) {
                if (image != null) {
                    androidx.compose.foundation.Image(bitmap = image, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
            }
        }
        Text(
            a.title,
            color = if (read) tokens.fgDim else tokens.fg,
            fontSize = 24.sp, fontWeight = FontWeight.Light, lineHeight = 29.sp, maxLines = 4, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("${a.source} · ${feedAgo(a.publishedAtMillis, nowMs)}", color = tokens.fgDim, fontSize = 12.sp, modifier = Modifier.weight(1f))
            SaveMark(saved, accent, tokens) { NewsMarks.toggleSaved(context, a) }
        }
    }
}

@Composable
private fun StoryRow(a: FeedArticle, read: Boolean, saved: Boolean, nowMs: Long, tokens: ColorTokens, accent: Color, context: Context) {
    val image = rememberRemoteImage(a.imageUrl)
    Column(modifier = Modifier.fillMaxWidth().clickable { openArticle(context, a) }) {
        Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(tokens.sheetLine))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    a.title,
                    color = if (read) tokens.fgDim else tokens.fg,
                    fontSize = 16.sp, fontWeight = FontWeight.Light, lineHeight = 20.sp, maxLines = 3, overflow = TextOverflow.Ellipsis,
                )
                Text("${a.source} · ${feedAgo(a.publishedAtMillis, nowMs)}", color = tokens.fgDim, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
            }
            if (image != null) {
                androidx.compose.foundation.Image(
                    bitmap = image, contentDescription = null,
                    modifier = Modifier.padding(start = 10.dp).size(width = 72.dp, height = 54.dp).clip(RoundedCornerShape(com.tileshell.core.design.LocalTileCornerRadius.current.dp)),
                    contentScale = ContentScale.Crop,
                )
            }
            SaveMark(saved, accent, tokens) { NewsMarks.toggleSaved(context, a) }
        }
    }
}

// --- live tv --------------------------------------------------------------------

private val LiveRed = Color(0xFFD6262B)

@Composable
private fun RegionChips(regions: List<String>, selected: String, tokens: ColorTokens, accent: Color, onSelect: (String) -> Unit) {
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
    ) { regions.forEach { r -> HubFilter(regionDisplayName(r).lowercase(), r.equals(selected, true), tokens, accent) { onSelect(r) } } }
}

@Composable
private fun LiveTvPage(
    regions: List<String>,
    region: String,
    onRegion: (String) -> Unit,
    channels: List<LiveChannel>,
    statuses: Map<String, LiveStatus?>,
    tokens: ColorTokens,
    accent: Color,
    onChoose: () -> Unit,
    playing: LiveChannel?,
    onPlay: (LiveChannel?) -> Unit,
    context: Context,
) {
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 4.dp)) {
        item(key = "regions") { RegionChips(regions, region, tokens, accent, onRegion) }
        item(key = "note") {
            Text(
                "the countries you follow in news. tap a live channel to watch it here.",
                color = tokens.fgDim, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp, bottom = 6.dp),
            )
        }
        if (channels.isEmpty()) {
            item(key = "empty") {
                Column(modifier = Modifier.padding(vertical = 12.dp)) {
                    Text("no channels for ${regionDisplayName(region).lowercase()} yet", color = tokens.fgDim, fontSize = 15.sp)
                    Text("add one by its youtube name ›", color = accent, fontSize = 15.sp, modifier = Modifier.padding(top = 8.dp).clickable(onClick = onChoose))
                }
            }
        }
        items(channels, key = { it.region + "/" + it.handle }) { c ->
            val status = statuses[c.handle]
            val known = statuses.containsKey(c.handle)
            LiveRow(c, status, known, tokens, accent, playing = playing?.handle == c.handle) {
                // Plays here when the stream id is known; otherwise opens the channel in YouTube.
                if (status?.live == true && status.videoId != null) onPlay(c) else openLink(context, liveUrl(c.handle))
            }
        }
    }
}

@Composable
private fun LiveRow(c: LiveChannel, status: LiveStatus?, known: Boolean, tokens: ColorTokens, accent: Color, playing: Boolean, onClick: () -> Unit) {
    val image = rememberRemoteImage(status?.videoId?.let { liveThumbnailUrl(it) })
    val live = status?.live == true
    val off = known && status != null && !status.live
    Column(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(tokens.sheetLine))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Box(modifier = Modifier.size(width = 84.dp, height = 48.dp).clip(RoundedCornerShape(com.tileshell.core.design.LocalTileCornerRadius.current.dp)).background(accent.copy(alpha = 0.2f))) {
                if (image != null) {
                    androidx.compose.foundation.Image(bitmap = image, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
                if (live) {
                    Text("LIVE", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Medium, modifier = Modifier.background(LiveRed).padding(horizontal = 4.dp, vertical = 1.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(c.name, color = if (off) tokens.fgDim else tokens.fg, fontSize = 17.sp, fontWeight = FontWeight.Light, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val state = when {
                    playing -> "playing"
                    live -> "live now · tap to watch"
                    off -> "off air"
                    known -> "tap to open in youtube"
                    else -> "checking…"
                }
                Text("${c.language} · $state", color = if (live) LiveRed else tokens.fgDim, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun ChannelPicker(
    followed: List<String>,
    current: List<LiveChannel>,
    tokens: ColorTokens,
    accent: Color,
    onChanged: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val all = remember(followed) {
        followed + (listOf(INDIA_COUNTRY_CODE) + SELECTABLE_COUNTRIES.map { it.code } + INTERNATIONAL_REGION_CODE).filter { c -> followed.none { it.equals(c, true) } }
    }
    var showMore by remember { mutableStateOf(false) }
    var region by remember { mutableStateOf(followed.first()) }
    var adding by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf("") }
    val chips = if (showMore) all else followed
    val chosenHandles = current.map { it.handle }.toSet()
    val custom = remember(current) { NewsLivePrefs.custom(context) }
    val channels = remember(region, custom) {
        (channelsForRegion(region) + custom.filter { it.region.equals(region, true) }).distinctBy { it.handle.lowercase() }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Text("NEWS", color = tokens.fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, modifier = Modifier.padding(start = 18.dp, top = 18.dp))
        Text("choose channels", color = tokens.fg, fontSize = 34.sp, fontWeight = FontWeight.Light, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp))
        LazyColumn(modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 4.dp)) {
            item(key = "chips") {
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                ) {
                    chips.forEach { r -> HubFilter(regionDisplayName(r).lowercase(), r.equals(region, true), tokens, accent) { region = r } }
                    if (!showMore) Text("+ more countries", color = tokens.fgDim, fontSize = 15.sp, modifier = Modifier.clickable { showMore = true })
                }
            }
            item(key = "note") {
                Text(
                    "countries on top are the ones you follow in news settings. ▣ is on your live tv page.",
                    color = tokens.fgDim, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp, bottom = 6.dp),
                )
            }
            items(channels, key = { region + "/" + it.handle }) { c ->
                val on = c.handle in chosenHandles
                Column(modifier = Modifier.fillMaxWidth().clickable { NewsLivePrefs.toggle(context, c, current); onChanged() }) {
                    Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(tokens.sheetLine))
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(c.name, color = tokens.fg, fontSize = 17.sp, fontWeight = FontWeight.Light)
                            Text(c.language, color = tokens.fgDim, fontSize = 12.sp)
                        }
                        Text(if (on) "▣" else "▢", color = if (on) accent else tokens.fgDim, fontSize = 22.sp)
                    }
                }
            }
            if (channels.isEmpty()) {
                item(key = "none") { EmptyNote("no channels listed for ${regionDisplayName(region).lowercase()} yet. add one below.", tokens) }
            }
            item(key = "add") {
                Column(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    if (!adding) {
                        Text("+ add a channel by its youtube name", color = accent, fontSize = 15.sp, modifier = Modifier.padding(vertical = 12.dp).clickable { adding = true })
                    } else {
                        Text("its youtube name, like @NDTV", color = tokens.fgDim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                        BasicTextField(
                            value = typed,
                            onValueChange = { typed = it },
                            singleLine = true,
                            textStyle = TextStyle(color = tokens.fg, fontSize = 17.sp),
                            cursorBrush = SolidColor(accent),
                            modifier = Modifier.fillMaxWidth().keepAboveKeyboard().background(tokens.sheet).padding(12.dp),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.padding(vertical = 10.dp)) {
                            Text(
                                "add", color = accent, fontSize = 15.sp,
                                modifier = Modifier.clickable {
                                    val handle = youtubeHandleOf(typed)
                                    if (handle.isNotEmpty()) {
                                        NewsLivePrefs.addCustom(context, LiveChannel(handle, typed.trim().removePrefix("@").ifBlank { handle }, "", region), current)
                                        typed = ""
                                        adding = false
                                        keyboard?.hide()
                                        focusManager.clearFocus(force = true)
                                        onChanged()
                                    }
                                },
                            )
                            Text("cancel", color = tokens.fgDim, fontSize = 15.sp, modifier = Modifier.clickable { typed = ""; adding = false; keyboard?.hide(); focusManager.clearFocus(force = true) })
                        }
                    }
                }
            }
        }
    }
}

// --- playing in place --------------------------------------------------------------

/**
 * A live stream played inside the hub through YouTube's own embedded player in a WebView (the channels probed all
 * allow embedding). The WebView lives on the activity window's decor view, not inside the Compose tree: placed in
 * the layered, sliding hub its video stayed black, while on the window itself it draws properly. The hub reserves
 * the 16:9 slot and the WebView is laid exactly over it (and follows it when the layout moves or the phone turns).
 * The page loads with this app as its referrer, as YouTube asks of embedding apps, and may only navigate within
 * youtube.com. Paused with the app and destroyed when closed. "youtube" hands the same stream to the YouTube
 * app; the player's own full-screen button covers the whole window, black, with the system bars hidden.
 */
@Composable
private fun LivePlayer(
    channel: LiveChannel,
    videoId: String,
    tokens: ColorTokens,
    accent: Color,
    onClose: () -> Unit,
    onFullscreen: ((() -> Unit)?) -> Unit,
    context: Context,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val activity = remember(context) { context.findActivity() }
    var web by remember { mutableStateOf<WebView?>(null) }
    var leaveFullscreen by remember { mutableStateOf<(() -> Unit)?>(null) }
    var slot by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }

    DisposableEffect(videoId, activity) {
        if (activity == null) return@DisposableEffect onDispose { }
        val decor = activity.window.decorView as ViewGroup
        val view = WebView(activity).apply {
            setBackgroundColor(android.graphics.Color.BLACK)
            // The picture takes touches but never keyboard focus (a focused page could bring the keyboard up on Start).
            isFocusable = false
            isFocusableInTouchMode = false
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(v: WebView?, request: WebResourceRequest?): Boolean {
                    val host = request?.url?.host.orEmpty()
                    // Stay on YouTube's embed; anything else (a channel link in the player) is not followed here.
                    return !(host.endsWith("youtube.com") || host.endsWith("youtube-nocookie.com") || host.endsWith("googlevideo.com"))
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onShowCustomView(video: View?, callback: CustomViewCallback?) {
                    if (video == null) {
                        callback?.onCustomViewHidden()
                        return
                    }
                    // The full-screen view goes onto the decor view above the inline player, black, bars hidden.
                    val container = FrameLayout(activity).apply {
                        setBackgroundColor(android.graphics.Color.BLACK)
                        addView(video, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                    }
                    decor.addView(container, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                    val controller = WindowInsetsControllerCompat(activity.window, decor)
                    val barsWereShown = androidx.core.view.ViewCompat.getRootWindowInsets(decor)?.isVisible(WindowInsetsCompat.Type.systemBars()) == true
                    controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                    val exit = {
                        video.keepScreenOn = false
                        container.keepScreenOn = false
                        decor.removeView(container)
                        container.removeAllViews()
                        if (barsWereShown) controller.show(WindowInsetsCompat.Type.systemBars())
                        callback?.onCustomViewHidden()
                        leaveFullscreen = null
                        onFullscreen(null)
                    }
                    leaveFullscreen = exit
                    onFullscreen(exit)
                }

                override fun onHideCustomView() {
                    leaveFullscreen?.invoke()
                }
            }
            loadUrl(
                "https://www.youtube.com/embed/$videoId?autoplay=1&playsinline=1&rel=0&modestbranding=1",
                mapOf("Referer" to "https://${activity.packageName}"),
            )
        }
        // Hidden until the slot's place is known.
        decor.addView(view, FrameLayout.LayoutParams(1, 1).apply { gravity = android.view.Gravity.TOP or android.view.Gravity.START })
        view.visibility = View.INVISIBLE
        web = view
        onDispose {
            leaveFullscreen?.invoke()
            view.clearFocus()
            // YouTube's player asks the page to keep the screen on while it plays, which the WebView applies as
            // keepScreenOn on its view. Dropped with the view it can leave the window holding the screen on, so
            // the system's screen timeout never fires: switch it off first and make the window re-read its views.
            view.keepScreenOn = false
            view.onPause()
            decor.removeView(view)
            view.stopLoading()
            view.destroy()
            decor.keepScreenOn = true
            decor.keepScreenOn = false
            web = null
            // Nothing on the window may leave the keyboard asking to show once the video is gone.
            WindowInsetsControllerCompat(activity.window, decor).hide(WindowInsetsCompat.Type.ime())
        }
    }
    // Lay the WebView over the slot (in window coordinates) whenever either is ready or moves.
    LaunchedEffect(web, slot) {
        val v = web ?: return@LaunchedEffect
        val r = slot ?: return@LaunchedEffect
        v.layoutParams = FrameLayout.LayoutParams(r.width.toInt().coerceAtLeast(1), r.height.toInt().coerceAtLeast(1)).apply {
            gravity = android.view.Gravity.TOP or android.view.Gravity.START
            leftMargin = r.left.toInt()
            topMargin = r.top.toInt()
        }
        v.visibility = View.VISIBLE
    }
    DisposableEffect(lifecycleOwner, web) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> web?.onPause()
                Lifecycle.Event.ON_RESUME -> web?.onResume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
        // The reserved slot; the video itself is the WebView laid over it.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(Color.Black)
                .onGloballyPositioned { slot = it.boundsInWindow() },
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
            Text(channel.name, color = tokens.fg, fontSize = 15.sp, fontWeight = FontWeight.Light, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("youtube ›", color = accent, fontSize = 14.sp, modifier = Modifier.clickable { openLink(context, liveUrl(channel.handle)) }.padding(horizontal = 10.dp, vertical = 6.dp))
            Text("close", color = tokens.fgDim, fontSize = 14.sp, modifier = Modifier.clickable(onClick = onClose).padding(horizontal = 10.dp, vertical = 6.dp))
        }
    }
}

// --- choosing the news ----------------------------------------------------------

private val TOPIC_LABELS = linkedMapOf(
    "nation" to "national news",
    "entertainment" to "entertainment",
    "cricket" to "cricket",
    "sports" to "sports",
    "tech" to "technology",
    "business" to "business",
    "food" to "food",
)

/**
 * The news settings, as in the glance page's feed settings: the countries followed (any
 * number), the topics on or off with each topic's feeds, and the feeds added by hand
 * (with a place to add one). Changes apply at once and ask the feed worker to refresh;
 * live tv follows the same countries.
 */
@Composable
private fun NewsSettingsScreen(feed: FeedData, tokens: ColorTokens, accent: Color, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { FeedStore.create(context) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    fun change(block: suspend () -> Unit) {
        scope.launch(Dispatchers.IO) {
            block()
            FeedRefreshWorker.refreshNow(context)
        }
    }
    var url by remember { mutableStateOf("") }
    val custom = feed.sources.filter { it.category !in TOPIC_LABELS }

    Column(modifier = modifier.fillMaxWidth()) {
        Text("NEWS", color = tokens.fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, modifier = Modifier.padding(start = 18.dp, top = 18.dp))
        Text("news settings", color = tokens.fg, fontSize = 34.sp, fontWeight = FontWeight.Light, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp))
        LazyColumn(modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 4.dp)) {
            item(key = "regions-h") { Text("news regions and languages (select any number)", color = tokens.fgDim, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)) }
            NEWS_REGION_GROUPS.forEach { (group, codes) ->
                item(key = "regions-$group") {
                    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                        Text(group, color = tokens.fgDim.copy(alpha = 0.8f), fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
                        androidx.compose.foundation.layout.FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            codes.forEach { code ->
                                val on = code in feed.regions
                                Text(
                                    (if (on) "▣ " else "▢ ") + regionDisplayName(code).lowercase(),
                                    color = if (on) accent else tokens.fgDim,
                                    fontSize = 15.sp,
                                    modifier = Modifier.clickable { change { store.toggleRegion(code, !on) } },
                                )
                            }
                        }
                    }
                }
            }
            item(key = "topics-h") { Text("topics and their feeds", color = tokens.fgDim, fontSize = 13.sp, modifier = Modifier.padding(top = 22.dp, bottom = 6.dp)) }
            TOPIC_LABELS.forEach { (category, label) ->
                val inCategory = feed.sources.filter { it.category == category }
                if (inCategory.isEmpty()) return@forEach
                val anyOn = inCategory.any { it.enabled }
                item(key = "topic-$category") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            (if (anyOn) "▣ " else "▢ ") + label,
                            color = if (anyOn) tokens.fg else tokens.fgDim,
                            fontSize = 17.sp, fontWeight = FontWeight.Light,
                            modifier = Modifier.fillMaxWidth().clickable { change { store.setCategoryEnabled(category, !anyOn) } }.padding(vertical = 8.dp),
                        )
                        if (anyOn) {
                            androidx.compose.foundation.layout.FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth().padding(start = 18.dp, bottom = 6.dp),
                            ) {
                                inCategory.forEach { f ->
                                    Text(
                                        (if (f.enabled) "▣ " else "▢ ") + f.name,
                                        color = if (f.enabled) accent else tokens.fgDim,
                                        fontSize = 13.sp,
                                        modifier = Modifier.clickable { change { store.setEnabled(f.url, !f.enabled) } },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (custom.isNotEmpty()) {
                item(key = "custom-h") { Text("your own feeds", color = tokens.fgDim, fontSize = 13.sp, modifier = Modifier.padding(top = 22.dp, bottom = 6.dp)) }
                items(custom, key = { "custom-" + it.url }) { f ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Text(
                            (if (f.enabled) "▣ " else "▢ ") + f.name,
                            color = if (f.enabled) tokens.fg else tokens.fgDim,
                            fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).clickable { change { store.setEnabled(f.url, !f.enabled) } },
                        )
                        Text("remove", color = tokens.fgDim, fontSize = 13.sp, modifier = Modifier.clickable { change { store.removeSource(f.url) } }.padding(start = 12.dp, top = 6.dp, bottom = 6.dp))
                    }
                }
            }
            item(key = "add") {
                Column(modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 12.dp)) {
                    Text("add a feed by its address", color = tokens.fgDim, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp))
                    BasicTextField(
                        value = url,
                        onValueChange = { url = it },
                        modifier = Modifier.fillMaxWidth().keepAboveKeyboard(),
                        singleLine = true,
                        textStyle = TextStyle(color = tokens.fg, fontSize = 16.sp),
                        cursorBrush = SolidColor(accent),
                        decorationBox = { inner ->
                            Box(modifier = Modifier.fillMaxWidth().background(tokens.sheet).padding(12.dp)) {
                                if (url.isEmpty()) Text("https://…/rss", color = tokens.fgDim, fontSize = 16.sp)
                                inner()
                            }
                        },
                    )
                    Text(
                        "add", color = accent, fontSize = 15.sp,
                        modifier = Modifier.clickable {
                            val u = url.trim()
                            if (u.startsWith("http", ignoreCase = true)) {
                                change { store.addSource(u, "") }
                                url = ""
                                keyboard?.hide()
                                focusManager.clearFocus(force = true)
                            } else {
                                Toast.makeText(context, "a feed address starts with http", Toast.LENGTH_SHORT).show()
                            }
                        }.padding(vertical = 12.dp),
                    )
                }
            }
        }
    }
}

// --- the tile -------------------------------------------------------------------

/** How long a headline stays on the news tile before the next rolls in. */
const val NEWS_TILE_ROLL_MS = 4_500L

/** How many of the newest stories roll on the news tile. */
const val NEWS_TILE_STORIES = 8

/**
 * The news hub's tile: the newest stories rolling one after another, each with its photo
 * when it has one (headline over the bottom of the picture), else the headline on the
 * tile's own colour. Rolls only while the live tiles are active (like every other live
 * tile) and reads the stored news only; tapping opens the hub.
 */
@Composable
fun NewsHubTileFace(size: TileSize, active: Boolean = true, interactive: Boolean = true, onOpenHub: () -> Unit = {}, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val feed by remember { FeedStore.create(context).data }.collectAsState(initial = FeedData())
    val color = LocalTileFaceColor.current
    val stories = remember(feed.articles) { feed.articles.sortedByDescending { it.publishedAtMillis }.take(NEWS_TILE_STORIES) }
    var index by remember { mutableIntStateOf(0) }
    // 0 = the timer rolled it, 1 = swiped up to the next, -1 = swiped down to the previous.
    var dir by remember { mutableIntStateOf(0) }
    // A swipe restarts the timer, so the story just chosen is not rolled away a moment later.
    var swipes by remember { mutableIntStateOf(0) }
    LaunchedEffect(active, stories.size, swipes) {
        if (!active || stories.size < 2) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(NEWS_TILE_ROLL_MS)
            dir = 0
            index = (index + 1) % stories.size
        }
    }
    if (size == TileSize.SMALL || stories.isEmpty()) {
        Box(modifier = modifier.fillMaxSize()) {
            Icon(TileIcons["newshub"], contentDescription = null, tint = color, modifier = Modifier.align(Alignment.Center).size(if (size == TileSize.SMALL) 28.dp else 44.dp))
            if (size != TileSize.SMALL) Text("news", color = color, fontSize = 12.sp, modifier = Modifier.align(Alignment.BottomStart).padding(8.dp))
        }
        return
    }
    // One column wide: smaller type and more lines, so a word is rarely split to fit 64dp.
    val narrow = size.cols <= 1
    val lines = when {
        narrow -> if (size.rows >= 4) 9 else 5
        size == TileSize.LARGE || size == TileSize.XLARGE || size == TileSize.TALL_MEDIUM -> 4
        size == TileSize.WIDE || size == TileSize.WIDE_MEDIUM -> 3
        else -> 2
    }
    // The next story rises from the bottom while the old one leaves through the top, like every tile that shows
    // items one after another (see MessageSlide).
    val density = androidx.compose.ui.platform.LocalDensity.current
    val swipePx = with(density) { 36.dp.toPx() }
    val shownNow = stories[index.coerceIn(0, stories.lastIndex)]
    fun step(d: Int) {
        dir = d
        index = (index + d + stories.size) % stories.size
        swipes++
    }
    // Tap opens the story on show, a vertical swipe (up = next, down = previous) steps through the stories, and the small
    // list button opens the hub's full list. It is taken only once the finger has clearly gone
    // up or down (horizontal drags belong to Start's page swipe, which claims them first).
    Box(
        modifier = modifier.fillMaxSize()
            .pointerInput(stories.size, interactive) {
                if (stories.size < 2 || !interactive) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var dx = 0f
                    var dy = 0f
                    var taken = false
                    while (true) {
                        val ev = awaitPointerEvent()
                        val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!c.pressed) break
                        val d = c.positionChange()
                        dx += d.x; dy += d.y
                        if (!taken && kotlin.math.abs(dy) > viewConfiguration.touchSlop && kotlin.math.abs(dy) > 1.5f * kotlin.math.abs(dx)) taken = true
                        if (taken) c.consume()
                    }
                    if (taken && kotlin.math.abs(dy) >= swipePx) {
                        step(if (dy < 0) 1 else -1)
                    }
                }
            }
            .then(if (interactive) Modifier.clickable { openArticle(context, shownNow) } else Modifier),
    ) { androidx.compose.animation.AnimatedContent(
        targetState = index.coerceIn(0, stories.lastIndex),
        modifier = Modifier.fillMaxSize(),
        transitionSpec = {
            val v = androidx.compose.animation.core.tween<androidx.compose.ui.unit.IntOffset>(
                450, easing = androidx.compose.animation.core.FastOutSlowInEasing,
            )
            val h = androidx.compose.animation.core.tween<androidx.compose.ui.unit.IntOffset>(
                260, easing = androidx.compose.animation.core.FastOutSlowInEasing,
            )
            when (dir) {
                0 -> androidx.compose.animation.ContentTransform(
                    targetContentEnter = androidx.compose.animation.slideInVertically(v) { it },
                    initialContentExit = androidx.compose.animation.slideOutVertically(v) { -it },
                    sizeTransform = androidx.compose.animation.SizeTransform(clip = true),
                )
                else -> androidx.compose.animation.ContentTransform(
                    targetContentEnter = androidx.compose.animation.slideInVertically(h) { it * dir },
                    initialContentExit = androidx.compose.animation.slideOutVertically(h) { -it * dir },
                    sizeTransform = androidx.compose.animation.SizeTransform(clip = true),
                )
            }
        },
        label = "newsTileSlide",
    ) { i ->
        val a = stories[i.coerceIn(0, stories.lastIndex)]
        val photo = rememberRemoteImage(a.imageUrl)
        Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
            if (photo != null) {
                androidx.compose.foundation.Image(bitmap = photo, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Box(
                    modifier = Modifier.fillMaxSize().background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color(0xCC000000)),
                    ),
                )
            }
            Column(
                verticalArrangement = Arrangement.Bottom,
                modifier = Modifier.fillMaxSize().padding(start = if (narrow) 5.dp else 8.dp, top = if (narrow) 5.dp else 8.dp, bottom = if (narrow) 5.dp else 8.dp, end = if (stories.size > 1 && interactive) (if (narrow) 22.dp else 28.dp) else if (narrow) 5.dp else 8.dp),
            ) {
                Text(
                    a.source,
                    color = (if (photo != null) Color.White else color).copy(alpha = 0.8f),
                    fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    a.title,
                    color = if (photo != null) Color.White else color,
                    fontSize = if (narrow) 10.sp else if (lines >= 3) 15.sp else 13.sp, lineHeight = if (narrow) 12.sp else if (lines >= 3) 18.sp else 15.sp,
                    fontWeight = FontWeight.Light, maxLines = lines, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
    // Up / down arrows: they show the tile can be swiped, and tapping one does the same step.
    if (stories.size > 1 && interactive) {
        Column(
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val arrow = Color.White.copy(alpha = 0.85f)
            Box(Modifier.size(if (narrow) 22.dp else 28.dp).clickable { step(-1) }, contentAlignment = Alignment.Center) {
                Text("\u25B2", color = arrow, fontSize = if (narrow) 9.sp else 11.sp)
            }
            Box(Modifier.size(if (narrow) 22.dp else 28.dp).clickable { step(1) }, contentAlignment = Alignment.Center) {
                Text("\u25BC", color = arrow, fontSize = if (narrow) 9.sp else 11.sp)
            }
        }
    }
    // Opens the news hub with the whole list (the tile itself now opens the story).
    Box(
        modifier = Modifier.align(Alignment.TopEnd).padding(2.dp).size(if (narrow) 24.dp else 28.dp)
            .then(if (interactive) Modifier.clickable(onClickLabel = "open news list", onClick = onOpenHub) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(TileIcons["newshub"], contentDescription = "news list", tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(if (narrow) 14.dp else 16.dp))
    }
    }
}


/** On-air status per channel handle, kept for ten minutes across hub visits. */
private object LiveStatusCacheImpl {
    private val map = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, LiveStatus?>>()
    private const val TTL_MS = 10 * 60_000L

    val keys: Set<String> get() = map.entries.filter { System.currentTimeMillis() - it.value.first < TTL_MS }.map { it.key }.toSet()
    operator fun contains(h: String) = map[h]?.let { System.currentTimeMillis() - it.first < TTL_MS } == true
    fun put(h: String, s: LiveStatus?) { map[h] = System.currentTimeMillis() to s }
    fun clear() = map.clear()
    fun filterKeys(keep: (String) -> Boolean): Map<String, LiveStatus?> =
        map.filter { keep(it.key) && System.currentTimeMillis() - it.value.first < TTL_MS }.mapValues { it.value.second }
}
