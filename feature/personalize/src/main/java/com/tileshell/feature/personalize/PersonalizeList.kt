package com.tileshell.feature.personalize

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import kotlin.math.roundToInt
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tileshell.core.design.ColorTokens
import com.tileshell.core.design.LumiaSwitch
import kotlinx.coroutines.launch

/** One line of the settings list: a title over what it is set to now. */
internal class SettingsRow(
    val title: String,
    val value: String,
    /** 0..1 when the row is a slider (brightness, volume) rather than something to open. */
    val level: Float? = null,
    val onLevel: (Float) -> Unit = {},
    /** Non-null: an on / off switch at the right. */
    val on: Boolean? = null,
    /** A long press, to the setting's own screen. */
    val onHold: (() -> Unit)? = null,
    /** Non-empty: a list box, [value] the current choice. */
    val choices: List<String> = emptyList(),
    val onChoose: (Int) -> Unit = {},
    /** A small heading over the rows that follow, not a setting. */
    val heading: Boolean = false,
    val onClick: () -> Unit,
) {
    constructor(title: String, value: String, onClick: () -> Unit) : this(title, value, null, {}, null, null, emptyList(), {}, false, onClick)

    companion object {
        fun group(title: String) = SettingsRow(title, "", heading = true, onClick = {})
    }
}

/** The small capital line above a settings title, as on Windows Phone. */
@Composable
internal fun SettingsCaption(tokens: ColorTokens) {
    Text(
        "SETTINGS",
        color = tokens.fg,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 20.dp, top = 14.dp),
    )
}

/**
 * The Windows Phone settings screen: "system | applications" pivot headers, the
 * search box, and each pivot's plain list of rows.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SettingsList(
    pagerState: PagerState,
    pivots: List<Pair<String, List<SettingsRow>>>,
    accent: Color,
    tokens: ColorTokens,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    Column(modifier = modifier.fillMaxSize()) {
        SettingsCaption(tokens)
        // The headers slide so the current one is at the left and the next peeks in.
        Row(
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clipToBounds()
                .wrapContentWidth(Alignment.Start, unbounded = true)
                .padding(start = 20.dp, bottom = 10.dp),
        ) {
            // The current pivot first, then the others in order.
            pivots.indices.forEach { offset ->
                val index = (pagerState.currentPage + offset) % pivots.size
                Text(
                    pivots[index].first,
                    color = if (offset == 0) tokens.fg else tokens.fg.copy(alpha = 0.35f),
                    fontSize = 46.sp,
                    fontWeight = FontWeight.ExtraLight,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClickLabel = "show ${pivots[index].first}",
                    ) { scope.launch { pagerState.animateScrollToPage(index) } },
                )
            }
        }
        SettingSearchBox(tokens, onSearch)
        HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { page ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp),
            ) {
                pivots[page].second.forEach { row ->
                    if (row.heading) {
                        Text(
                            row.title,
                            color = accent,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 20.dp, top = 22.dp, bottom = 4.dp),
                        )
                        return@forEach
                    }
                    if (row.level != null) {
                        CompositionLocalProvider(LocalSettingStyle provides SettingStyle(accent, tokens)) {
                            SettingSlider(row.title, row.level, 0f..1f, { "${(it * 100).roundToInt()}%" }, row.onLevel, onHold = row.onHold)
                        }
                        return@forEach
                    }
                    if (row.choices.isNotEmpty()) {
                        CompositionLocalProvider(LocalSettingStyle provides SettingStyle(accent, tokens)) {
                            SettingChoice(
                                row.title,
                                row.choices.mapIndexed { index, text -> index to text },
                                row.choices.indexOf(row.value),
                                unmatched = row.value,
                                onHold = row.onHold,
                                onPick = row.onChoose,
                            )
                        }
                        return@forEach
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onLongClickLabel = row.onHold?.let { "open ${row.title} settings" },
                                onLongClick = row.onHold,
                                onClick = row.onClick,
                            )
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(row.title, color = tokens.fg, fontSize = 22.sp, fontWeight = FontWeight.Light)
                            Text(row.value, color = tokens.fgDim, fontSize = 13.sp)
                        }
                        if (row.on != null) LumiaSwitch(row.on, accent, tokens) { row.onClick() }
                    }
                }
            }
        }
    }
}
