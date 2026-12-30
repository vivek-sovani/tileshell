package com.tileshell.feature.personalize

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tileshell.core.design.ColorTokens
import com.tileshell.core.design.TileIcons
import kotlinx.coroutines.delay

/**
 * Where a search result lands: rows and groups on the panorama register here
 * under their label, and [reveal] scrolls one into view and lights it briefly.
 */
@OptIn(ExperimentalFoundationApi::class)
internal class SettingSpotlight {
    private val anchors = mutableStateMapOf<String, BringIntoViewRequester>()

    /** The anchor lit up right now. */
    var lit by mutableStateOf<String?>(null)
        private set

    fun register(key: String, requester: BringIntoViewRequester) {
        anchors[key] = requester
    }

    fun unregister(key: String, requester: BringIntoViewRequester) {
        if (anchors[key] === requester) anchors.remove(key)
    }

    /** Waits for [target]'s page to be laid out, then shows its row, or its group. */
    suspend fun reveal(target: SettingDestination.Page) {
        val rowKey = target.row?.let { anchorKey(target.page.ordinal, it) }
        val groupKey = anchorKey(target.page.ordinal, target.group)
        // A row can appear a little after its group, so give it some frames first.
        var frames = 0
        while (frames < 30) {
            if (rowKey != null && anchors[rowKey] != null) break
            if (anchors[groupKey] != null && (rowKey == null || frames >= 10)) break
            withFrameNanos { }
            frames++
        }
        val key = if (rowKey != null && anchors[rowKey] != null) rowKey else groupKey
        val requester = anchors[key] ?: return
        // One more frame: registered is not yet laid out.
        withFrameNanos { }
        lit = key
        try {
            requester.bringIntoView()
            delay(1600)
        } finally {
            lit = null
        }
    }
}

private fun anchorKey(section: Int, label: String) = "$section/$label"

internal val LocalSettingSpotlight = staticCompositionLocalOf<SettingSpotlight?> { null }

/** The settings page being composed, so equal labels on two pages stay apart. */
internal val LocalSettingSection = staticCompositionLocalOf { 0 }

/** Makes [label]'s row or group a place search can jump to, tinted while lit. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SettingAnchor(label: String, accent: Color, content: @Composable () -> Unit) {
    val spotlight = LocalSettingSpotlight.current
    if (spotlight == null) {
        content()
        return
    }
    val key = anchorKey(LocalSettingSection.current, label)
    val requester = remember { BringIntoViewRequester() }
    DisposableEffect(spotlight, key) {
        spotlight.register(key, requester)
        onDispose { spotlight.unregister(key, requester) }
    }
    val alpha by animateFloatAsState(
        targetValue = if (spotlight.lit == key) 0.28f else 0f,
        animationSpec = tween(250),
        label = "spotlight",
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(requester)
            .background(accent.copy(alpha = alpha)),
    ) { content() }
}

/** The square search box under the title; a tap opens the search screen. */
@Composable
internal fun SettingSearchBox(tokens: ColorTokens, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(start = 18.dp, end = 18.dp, bottom = 8.dp)
            .fillMaxWidth()
            .border(2.dp, tokens.fgDim)
            .clickable(onClickLabel = "search settings", onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        Text("search settings", color = tokens.fgDim, fontSize = SettingSizes.VALUE, modifier = Modifier.weight(1f))
        Icon(TileIcons["search"], contentDescription = null, tint = tokens.fgDim, modifier = Modifier.size(18.dp))
    }
}

/** The search screen over the settings list: a box, and the matching settings under it. */
@Composable
internal fun SettingSearchScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    availability: SettingsAvailability,
    accent: Color,
    tokens: ColorTokens,
    onClose: () -> Unit,
    onPick: (SettingEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val results = remember(query, availability) { searchSettings(query, availability) }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        focus.requestFocus()
        keyboard?.show()
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.bg)
            // Swallow taps so they don't reach the panorama underneath.
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp),
    ) {
        Text(
            text = "‹ personalize",
            color = accent,
            fontSize = 14.sp,
            modifier = Modifier.clickable(onClick = onClose).padding(top = 16.dp, bottom = 10.dp),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .border(2.dp, accent)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(color = tokens.fg, fontSize = 17.sp),
                cursorBrush = SolidColor(accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                modifier = Modifier.weight(1f).focusRequester(focus),
                decorationBox = { inner ->
                    Box {
                        if (query.isEmpty()) Text("search settings", color = tokens.fgDim, fontSize = 17.sp)
                        inner()
                    }
                },
            )
            if (query.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                Icon(
                    TileIcons["close"],
                    contentDescription = "clear search",
                    tint = tokens.fg,
                    modifier = Modifier.size(18.dp).clickable { onQueryChange("") },
                )
            }
        }
        LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f).padding(top = 8.dp)) {
            if (results.isEmpty()) {
                item {
                    Text(
                        text = if (query.isBlank()) {
                            "type what you want to change — \"font\", \"dark mode\", \"backup\""
                        } else {
                            "no setting found. try another word; settings inside a hub are on that hub's own settings page"
                        },
                        color = tokens.fgDim,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
            items(results, key = { it.title + it.path }) { entry ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            keyboard?.hide()
                            onPick(entry)
                        }
                        .padding(vertical = 8.dp),
                ) {
                    Text(entry.title, color = tokens.fg, fontSize = 20.sp, fontWeight = FontWeight.Light)
                    Text(
                        text = if (entry.note.isEmpty()) entry.path else "${entry.path} · ${entry.note}",
                        color = tokens.fgDim,
                        fontSize = SettingSizes.NOTE,
                    )
                }
            }
        }
    }
}
