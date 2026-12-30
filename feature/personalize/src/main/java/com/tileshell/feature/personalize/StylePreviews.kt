package com.tileshell.feature.personalize

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tileshell.core.data.settings.AppListStyle
import com.tileshell.core.data.settings.HomeStyle
import com.tileshell.core.data.settings.IconStyle
import com.tileshell.core.design.ColorTokens

/**
 * A choice shown as small sample screens, one per option, with its name under it:
 * what will change can be seen before picking. The chosen one is ringed in the accent.
 */
@Composable
internal fun <T> PreviewChoice(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    hint: String? = null,
    onPick: (T) -> Unit,
    sample: DrawScope.(T) -> Unit,
) {
    val style = LocalSettingStyle.current
    SettingBlock(label, hint) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            options.forEach { (value, name) ->
                val on = value == selected
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onPick(value) }
                        .semantics { this.selected = on },
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.66f)
                            .border(
                                if (on) 2.dp else 1.dp,
                                if (on) style.accent else style.tokens.fgDim.copy(alpha = 0.45f),
                            )
                            .clipToBounds(),
                    ) {
                        drawRect(style.tokens.bg)
                        sample(value)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        name,
                        color = if (on) style.accent else style.tokens.fgDim,
                        fontSize = 13.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Light,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            // Two options should not fill the whole width with tall pictures.
            repeat((4 - options.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** Stand-ins for four apps' own colours. */
private val APP_COLOURS = listOf(Color(0xFFD6262B), Color(0xFF1F9E57), Color(0xFF2B78E4), Color(0xFFE2A200))

private fun DrawScope.block(x: Float, y: Float, w: Float, h: Float, color: Color, corner: Float = 0f) =
    drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(corner, corner))

private fun DrawScope.disc(x: Float, y: Float, side: Float, color: Color) =
    drawCircle(color, side / 2f, Offset(x + side / 2f, y + side / 2f))

/** A line standing for a name. */
private fun DrawScope.words(x: Float, y: Float, w: Float, tokens: ColorTokens) =
    block(x, y, w, size.height * 0.022f, tokens.fg.copy(alpha = 0.7f))

/** Start with tiles, or with plain icons: what the smallest size looks like. */
internal fun DrawScope.homeStyleSample(choice: HomeStyle, accent: Color, tokens: ColorTokens) {
    val pad = size.width * 0.08f
    val gap = size.width * 0.04f
    val cell = (size.width - 2 * pad - 3 * gap) / 4f
    fun at(n: Int) = pad + n * (cell + gap)
    // A wide tile on top in both: live tiles stay live in either style.
    block(at(0), size.height * 0.08f, cell * 4 + gap * 3, cell * 1.6f, accent)
    val top = size.height * 0.08f + cell * 1.6f + gap
    repeat(3) { row ->
        repeat(4) { col ->
            val x = at(col)
            val y = top + row * (cell + gap * 2.2f)
            if (choice == HomeStyle.TILES) {
                block(x, y, cell, cell, accent)
                disc(x + cell * 0.3f, y + cell * 0.3f, cell * 0.4f, Color.White)
            } else {
                disc(x + cell * 0.04f, y, cell * 0.92f, APP_COLOURS[(row + col) % 4])
                words(x + cell * 0.1f, y + cell * 1.05f, cell * 0.8f, tokens)
            }
        }
    }
}

/** How an app's icon is drawn: its own colours, a tinted pane, or one colour for all. */
internal fun DrawScope.iconStyleSample(
    choice: IconStyle,
    tintedTiles: Boolean,
    accent: Color,
    monochrome: Color,
    tokens: ColorTokens,
) {
    val drawn = if (choice == IconStyle.MATCH_TILES) {
        if (tintedTiles) IconStyle.TINTED_GLASS else IconStyle.SOLID
    } else {
        choice
    }
    val side = size.width * 0.32f
    val gap = size.width * 0.12f
    val left = (size.width - 2 * side - gap) / 2f
    repeat(2) { row ->
        repeat(2) { col ->
            val x = left + col * (side + gap)
            val y = size.height * 0.14f + row * (side + size.height * 0.16f)
            val own = APP_COLOURS[row * 2 + col]
            when (drawn) {
                IconStyle.TINTED_GLASS -> {
                    block(x, y, side, side, own.copy(alpha = 0.3f), side * 0.25f)
                    drawRoundRect(
                        own.copy(alpha = 0.7f), Offset(x, y), Size(side, side),
                        CornerRadius(side * 0.25f, side * 0.25f), style = Stroke(1.dp.toPx()),
                    )
                    disc(x + side * 0.27f, y + side * 0.27f, side * 0.46f, own)
                }
                IconStyle.MONOCHROME -> {
                    block(x, y, side, side, monochrome, side * 0.25f)
                    disc(x + side * 0.27f, y + side * 0.27f, side * 0.46f, Color.White.takeIf { monochrome != Color.White } ?: Color.Black)
                }
                else -> {
                    block(x, y, side, side, own, side * 0.25f)
                    disc(x + side * 0.27f, y + side * 0.27f, side * 0.46f, Color.White)
                }
            }
            words(x, y + side + size.height * 0.03f, side, tokens)
        }
    }
}

/** The app list in each of its styles. */
internal fun DrawScope.appListSample(choice: AppListStyle, accent: Color, tokens: ColorTokens) {
    val w = size.width
    val h = size.height
    val pad = w * 0.09f
    when (choice) {
        AppListStyle.ICONS, AppListStyle.TILES -> {
            val tiles = choice == AppListStyle.TILES
            var y = h * 0.08f
            if (tiles) {
                val side = w * 0.2f
                drawRect(accent, Offset(pad, y), Size(side, side), style = Stroke(1.dp.toPx()))
                y += side + h * 0.035f
            } else {
                block(pad, y + h * 0.02f, w * 0.1f, h * 0.045f, accent)
                y += h * 0.11f
            }
            repeat(5) { i ->
                val side = w * 0.2f
                if (tiles) {
                    block(pad, y, side, side, Color.White)
                    disc(pad + side * 0.22f, y + side * 0.22f, side * 0.56f, APP_COLOURS[i % 4])
                } else {
                    disc(pad, y, side, APP_COLOURS[i % 4])
                }
                words(pad + side + w * 0.09f, y + side * 0.42f, w * (0.42f - 0.05f * (i % 3)), tokens)
                y += side + h * 0.035f
            }
        }
        AppListStyle.GRID -> {
            val gap = w * 0.05f
            val side = (w - 2 * pad - 3 * gap) / 4f
            repeat(4) { row ->
                repeat(4) { col ->
                    val x = pad + col * (side + gap)
                    val y = h * 0.1f + row * (side + h * 0.1f)
                    block(x, y, side, side, APP_COLOURS[(row + col) % 4])
                    words(x, y + side + h * 0.025f, side, tokens)
                }
            }
        }
        AppListStyle.TWO_COLUMNS -> {
            val side = w * 0.17f
            val half = (w - 2 * pad) / 2f
            repeat(5) { row ->
                repeat(2) { col ->
                    val x = pad + col * half
                    val y = h * 0.09f + row * (side + h * 0.06f)
                    block(x, y, side, side, APP_COLOURS[(row + col) % 4])
                    words(x + side + w * 0.04f, y + side * 0.42f, half - side - w * 0.09f, tokens)
                }
            }
        }
    }
}
