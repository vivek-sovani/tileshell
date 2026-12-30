package com.tileshell.feature.start

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tileshell.core.design.TileIcons
import com.tileshell.core.design.Wallpapers
import com.tileshell.feature.livetiles.NotificationSnapshot
import com.tileshell.feature.livetiles.rememberAppIconBitmap
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val TILE_DP = 48.dp      // slot size — compact touch target
private val STRIP_ICON = 30.dp   // app icons in the dock
private val NAV_ICON = 24.dp     // back and search, the size of Windows Phone's
private val STRIP_GAP = 3.dp
private const val AUTO_HIDE_MS = 4000L

// The pull tab lies over the top edge of the bar, so it adds no height.
private val HANDLE_EXTENT = 14.dp
// internal: StartScreen's app-list/gear affordance reserves clearance above this
// so the edge strip never covers it when expanded.
internal val STRIP_THICK = 48.dp  // Windows Phone's button bar

/**
 * Optional bottom edge-strip overlay: back on the left and search on the right,
 * where Windows Phone had them, with pinned app shortcuts (or the start button)
 * between. A long press on back shows recent apps. Auto-hides to a 14dp sliver at the bottom edge; tap to reveal/collapse.
 * Background is either one of the 6 bundled gradients or a translucent surface.
 * No live tile faces — static icon + badge only.
 */
@Composable
internal fun BoxScope.EdgeStrip(
    apps: List<String>,
    backgroundId: String,
    handleSize: String,
    notifications: NotificationSnapshot,
    dark: Boolean,
    accent: Color,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    suppressed: Boolean = false,
    onLaunch: (pkg: String) -> Unit,
    onSearch: () -> Unit,
    onRecents: () -> Unit,
    onBack: () -> Unit,
    // Non-null: the Windows Phone dock, a start button in place of the apps.
    onStart: (() -> Unit)? = null,
    // Hide again after a few seconds; off = always on screen, with no pull tab.
    autoHide: Boolean = true,
) {
    if (apps.isEmpty() && onStart == null) return

    // Momentary self-clearing pulse: recents has no in-app "closing" state to key off
    // (the system recents screen lives outside Compose), so tapping it fakes the same
    // leave/return motion search gets for real — slide fully away, then spring back.
    var recentsPulsing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val collapsedOffset = STRIP_THICK - HANDLE_EXTENT
    val fullyHiddenOffset = STRIP_THICK + 12.dp
    val targetOffset = when {
        suppressed || recentsPulsing -> fullyHiddenOffset
        expanded || !autoHide -> 0.dp
        else -> collapsedOffset
    }
    // Any touch on the bar restarts the wait.
    var touches by remember { mutableStateOf(0) }
    LaunchedEffect(autoHide, expanded, touches) {
        if (autoHide && expanded) {
            delay(AUTO_HIDE_MS)
            onExpandedChange(false)
        }
    }

    val offset by animateDpAsState(
        targetValue = targetOffset,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "edgeStripOffset",
    )

    val wallpaper = if (backgroundId != Wallpapers.NONE_ID) Wallpapers.forId(backgroundId) else null
    val solidBg = if (dark) Color(0xF0111118) else Color(0xF0F0EDE8)
    val iconTint = if (dark) Color.White.copy(alpha = 0.85f) else Color(0xFF111111).copy(alpha = 0.85f)

    Box(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .graphicsLayer { translationY = offset.toPx() }
            .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
            .then(if (wallpaper == null) Modifier.background(solidBg) else Modifier)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
    ) {
        if (wallpaper != null) {
            WallpaperBackground(
                gradient = wallpaper,
                customWallpaperUri = null,
                blur = false,
                dark = dark,
                modifier = Modifier.matchParentSize(),
            )
        }
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth().height(STRIP_THICK).pointerInput(Unit) {
                // Watch only: the buttons and the row still get the touch.
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    touches++
                }
            },
        ) {
            // Back and search are centred a sixth of the way in from each side.
            val side = (maxWidth / 6 - TILE_DP / 2).coerceAtLeast(0.dp)
            val showRecents = {
                onRecents()
                scope.launch {
                    recentsPulsing = true
                    delay(260)
                    recentsPulsing = false
                }
                Unit
            }
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = side),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StripActionButton("back", iconTint, onBack, onHold = showRecents)
                if (onStart != null) {
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        StartButton(onStart)
                    }
                } else {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = STRIP_GAP),
                        horizontalArrangement = Arrangement.spacedBy(STRIP_GAP, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        items(apps, key = { it }) { pkg ->
                            EdgeIconSlot(pkg, notifications, dark, onLaunch)
                        }
                    }
                }
                StripActionButton("search", iconTint, onSearch)
            }
            if (autoHide) {
                StripHandle(accent = accent, thick = handleSize == "thick") {
                    onExpandedChange(!expanded)
                }
            }
        }
    }
}

/** TileShell's own mark, the launcher icon's four squares, where Windows had its flag. */
@Composable
private fun StartButton(onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(TILE_DP).clickable(onClickLabel = "start", onClick = onClick),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.semantics { contentDescription = "start" },
        ) {
            listOf(0xFF2B78E4 to 0xFFC4287E, 0xFFE2A200 to 0xFF1F9E57).forEach { (left, right) ->
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Box(Modifier.size(10.dp).background(Color(left)))
                    Box(Modifier.size(10.dp).background(Color(right)))
                }
            }
        }
    }
}

/** Pull tab that reveals/collapses the strip. Pill bar grows for "thick" setting. */
@Composable
private fun StripHandle(accent: Color, thick: Boolean, onToggle: () -> Unit) {
    val barWidth = if (thick) 48.dp else 32.dp
    val barHeight = if (thick) 5.dp else 3.dp
    val barAlpha = if (thick) 0.85f else 0.55f
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(HANDLE_EXTENT)   // always constant — does not affect panel height
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onToggle,
            ),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            Modifier
                .padding(top = 3.dp)
                .width(barWidth)
                .height(barHeight)
                .background(accent.copy(alpha = barAlpha), RoundedCornerShape(barHeight / 2)),
        )
    }
}

/** Back or search, at the ends of the bar. Bounces on press for tap feedback. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StripActionButton(iconKey: String, tint: Color, onClick: () -> Unit, onHold: (() -> Unit)? = null) {
    val icon = TileIcons[iconKey]
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.8f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "stripActionScale",
    )
    Box(
        modifier = Modifier
            .size(TILE_DP)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(8.dp))
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onLongClickLabel = onHold?.let { "recent apps" },
                onLongClick = onHold,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = iconKey,
                tint = tint,
                modifier = Modifier.size(NAV_ICON),
            )
        }
    }
}

/** One 48×48dp app-icon slot with a notification badge pill. */
@Composable
private fun EdgeIconSlot(
    packageName: String,
    notifications: NotificationSnapshot,
    dark: Boolean,
    onLaunch: (String) -> Unit,
) {
    val icon = rememberAppIconBitmap(packageName)
    val badgeCount = notifications.badges[packageName] ?: 0

    Box(
        modifier = Modifier
            .size(TILE_DP)
            .clip(RoundedCornerShape(8.dp))
            .clickable { onLaunch(packageName) },
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(STRIP_ICON),
            )
        }
        if (badgeCount > 0) {
            val bg = if (dark) Color.White else Color(0xFF111111)
            val fg = if (dark) Color(0xFF111111) else Color.White
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 3.dp, end = 3.dp)
                    .defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
                    .height(16.dp)
                    .background(bg, CircleShape)
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                    color = fg,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}
