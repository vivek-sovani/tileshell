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
import com.tileshell.core.data.settings.TilePackMode
import com.tileshell.core.data.settings.TileColorSource
import com.tileshell.core.data.settings.HubBackground
import com.tileshell.core.data.settings.GlassColor
import com.tileshell.core.data.settings.DockStyle
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.PathEffect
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
    // Names like "behind tiles" need room: five options go three to a line.
    val perRow = if (options.size > 4) 3 else 4
    SettingBlock(label, hint) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            options.chunked(perRow).forEach { line ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    line.forEach { (value, name) ->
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
                                    .aspectRatio(if (perRow == 3) 0.8f else 0.66f)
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
                    // Empty places keep every picture the same size.
                    repeat(perRow - line.size) { Spacer(Modifier.weight(1f)) }
                }
            }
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
            y += letter(pad, y, accent, tiles)
            repeat(5) { i ->
                val side = w * 0.2f
                if (tiles) {
                    block(pad, y, side, side, Color.White)
                    disc(pad + side * 0.22f, y + side * 0.22f, side * 0.56f, APP_COLOURS[i % 4])
                } else {
                    disc(pad, y, side, APP_COLOURS[i % 4])
                }
                val name = w * (0.42f - 0.05f * (i % 3))
                words(pad + side + w * 0.09f, y + side * 0.42f, name, tokens)
                if (i == 1) count(pad + side + w * 0.14f + name, y + side * 0.42f, accent)
                y += side + h * 0.035f
            }
        }
        AppListStyle.GRID -> {
            val gap = w * 0.05f
            val side = (w - 2 * pad - 3 * gap) / 4f
            var y = h * 0.08f
            y += letter(pad, y, accent, true)
            repeat(3) { row ->
                repeat(4) { col ->
                    val x = pad + col * (side + gap)
                    val top = y + row * (side + h * 0.1f)
                    block(x, top, side, side, APP_COLOURS[(row + col) % 4])
                    words(x, top + side + h * 0.025f, side * 0.75f, tokens)
                    if (row == 0 && col == 1) count(x + side * 0.82f, top + side + h * 0.025f, accent)
                }
            }
        }
        AppListStyle.TWO_COLUMNS -> {
            val side = w * 0.17f
            val half = (w - 2 * pad) / 2f
            var y = h * 0.08f
            y += letter(pad, y, accent, true)
            repeat(4) { row ->
                repeat(2) { col ->
                    val x = pad + col * half
                    val top = y + row * (side + h * 0.05f)
                    val name = half - side - w * 0.14f
                    block(x, top, side, side, APP_COLOURS[(row + col) % 4])
                    words(x + side + w * 0.04f, top + side * 0.42f, name, tokens)
                    if (row == 0 && col == 0) count(x + side + w * 0.07f + name, top + side * 0.42f, accent)
                }
            }
        }
    }
}

/** A letter header in the accent (an outlined square in the tile styles); returns the room it took. */
private fun DrawScope.letter(x: Float, y: Float, accent: Color, square: Boolean): Float {
    if (!square) {
        block(x, y + size.height * 0.02f, size.width * 0.1f, size.height * 0.045f, accent)
        return size.height * 0.11f
    }
    val side = size.width * 0.17f
    drawRect(accent, Offset(x, y), Size(side, side), style = Stroke(1.5.dp.toPx()))
    block(x + side * 0.25f, y + side * 0.62f, side * 0.3f, side * 0.16f, accent)
    return side + size.height * 0.035f
}

/** A notification count after a name, in the accent. */
private fun DrawScope.count(x: Float, y: Float, accent: Color) =
    block(x, y - size.height * 0.01f, size.width * 0.06f, size.height * 0.042f, accent)

/** A stand-in wallpaper, so what shows through a tile can be seen. */
private fun DrawScope.wallpaper(accent: Color) {
    drawCircle(accent.copy(alpha = 0.75f), size.width * 0.55f, Offset(size.width * 0.05f, size.height * 0.1f))
    drawCircle(Color(0xFF9B3FB0).copy(alpha = 0.65f), size.width * 0.5f, Offset(size.width, size.height * 0.85f))
}

/** A wide tile over two medium ones: n, x, y, width, height of each. */
private fun DrawScope.sampleTiles(gapShare: Float, tile: (Int, Float, Float, Float, Float) -> Unit) {
    val pad = size.width * 0.09f
    val gap = size.width * gapShare
    val inner = size.width - 2 * pad
    val half = (inner - gap) / 2f
    val wide = size.height * 0.24f
    val top = size.height * 0.1f
    tile(0, pad, top, inner, wide)
    val row = top + wide + gap
    tile(1, pad, row, half, half)
    tile(2, pad + half + gap, row, half, half)
    val next = row + half + gap
    tile(3, pad, next, inner, wide)
}

private fun DrawScope.glyph(x: Float, y: Float, w: Float, h: Float, color: Color) {
    val side = minOf(w, h) * 0.34f
    disc(x + (w - side) / 2f, y + (h - side) / 2f, side, color)
}

internal enum class TileStyleSample { SOLID, TRANSPARENT, BEHIND, CARDS, TINTED }

internal fun DrawScope.tileStyleSample(choice: TileStyleSample, accent: Color, tokens: ColorTokens) {
    if (choice == TileStyleSample.BEHIND) {
        // The wallpaper shows only inside the tiles.
        sampleTiles(0.05f) { _, x, y, w, h ->
            clipRect(x, y, x + w, y + h) {
                drawRect(accent.copy(alpha = 0.55f), Offset(x, y), Size(w, h))
                drawCircle(Color(0xFF9B3FB0), size.width * 0.6f, Offset(size.width, size.height * 0.8f))
            }
        }
        return
    }
    wallpaper(accent)
    val cards = choice == TileStyleSample.CARDS
    sampleTiles(if (cards) 0.1f else 0.05f) { _, x, y, w, h ->
        val corner = if (cards) size.width * 0.08f else 0f
        when (choice) {
            TileStyleSample.SOLID -> block(x, y, w, h, accent)
            TileStyleSample.TRANSPARENT -> {
                block(x, y, w, h, tokens.bg.copy(alpha = 0.4f))
                drawRect(tokens.fg.copy(alpha = 0.45f), Offset(x, y), Size(w, h), style = Stroke(1.dp.toPx()))
            }
            TileStyleSample.CARDS -> block(x, y, w, h, Color.White.copy(alpha = 0.26f), corner)
            else -> {
                block(x, y, w, h, lerp(tokens.bg, accent, 0.32f))
                drawRect(accent.copy(alpha = 0.7f), Offset(x, y), Size(w, h), style = Stroke(1.dp.toPx()))
            }
        }
        glyph(x, y, w, h, if (choice == TileStyleSample.TINTED) lerp(accent, tokens.fg, 0.5f) else tokens.fg)
    }
}

internal fun DrawScope.glassColourSample(
    choice: GlassColor,
    source: TileColorSource,
    accent: Color,
    wallpaperColour: Color,
    strength: Float,
    tokens: ColorTokens,
) {
    wallpaper(wallpaperColour)
    val share = 0.14f + 0.36f * strength.coerceIn(0f, 1f)
    sampleTiles(0.05f) { n, x, y, w, h ->
        val fill = when (choice) {
            // each tile's own colour: one accent, unless tiles are multicolour or take app icons'
            GlassColor.TILE -> {
                val own = source == TileColorSource.MULTICOLOR || source == TileColorSource.APP_ICON
                lerp(tokens.bg, if (own) APP_COLOURS[n % 4] else accent, share)
            }
            GlassColor.SMOKE -> Color(0xFF55555E)
            GlassColor.WALLPAPER -> lerp(tokens.bg, wallpaperColour, share)
            GlassColor.ACCENT -> lerp(tokens.bg, accent, share)
            GlassColor.FROST -> Color.White.copy(alpha = 0.3f + 0.3f * strength)
        }
        block(x, y, w, h, fill)
        glyph(x, y, w, h, tokens.fg)
    }
}

internal fun DrawScope.tileColourSample(choice: TileColorSource, accent: Color, wallpaperColour: Color) {
    sampleTiles(0.05f) { n, x, y, w, h ->
        val fill = when (choice) {
            TileColorSource.GLOBAL_ACCENT -> accent
            TileColorSource.MULTICOLOR -> APP_COLOURS[n % 4]
            TileColorSource.APP_ICON -> APP_COLOURS[n % 4]
            TileColorSource.WALLPAPER_ACCENT -> wallpaperColour
        }
        block(x, y, w, h, fill)
        // "app icon" takes each app's colour, so its sample shows the icon it came from.
        if (choice == TileColorSource.APP_ICON) {
            val side = minOf(w, h) * 0.5f
            block(x + (w - side) / 2f, y + (h - side) / 2f, side, side, Color.White, side * 0.25f)
            glyph(x, y, w, h, fill)
        } else {
            glyph(x, y, w, h, Color.White)
        }
    }
}

internal fun DrawScope.columnsSample(columns: Int, accent: Color) {
    val pad = size.width * 0.09f
    val gap = size.width * 0.035f
    val cell = (size.width - 2 * pad - (columns - 1) * gap) / columns
    var y = size.height * 0.1f
    while (y < size.height * 0.9f - cell) {
        repeat(columns) { block(pad + it * (cell + gap), y, cell, cell, accent) }
        y += cell + gap
    }
}

/** Where tiles end up after one has been taken away. */
internal fun DrawScope.arrangementSample(mode: TilePackMode, accent: Color, tokens: ColorTokens) {
    val pad = size.width * 0.09f
    val gap = size.width * 0.04f
    val cell = (size.width - 2 * pad - 2 * gap) / 3f
    val places = when (mode) {
        // the gap stays where the tile was
        TilePackMode.STICKY -> listOf(0 to 0, 2 to 0, 0 to 1, 1 to 1, 2 to 1, 0 to 2)
        // tiles stay wherever they were put
        TilePackMode.FREE -> listOf(0 to 0, 2 to 0, 1 to 1, 2 to 2, 0 to 3)
        // everything closes up
        TilePackMode.DENSE -> listOf(0 to 0, 1 to 0, 2 to 0, 0 to 1, 1 to 1, 2 to 1)
    }
    places.forEach { (col, row) ->
        block(pad + col * (cell + gap), size.height * 0.1f + row * (cell + gap), cell, cell, accent)
    }
    if (mode == TilePackMode.STICKY) {
        drawRect(
            tokens.fg.copy(alpha = 0.4f), Offset(pad + cell + gap, size.height * 0.1f), Size(cell, cell),
            style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))),
        )
    }
}

internal fun DrawScope.hubBackgroundSample(choice: HubBackground, accent: Color, tokens: ColorTokens) {
    if (choice != HubBackground.PLAIN) wallpaper(accent)
    if (choice == HubBackground.GLASS) drawRect(lerp(tokens.bg, accent, 0.25f).copy(alpha = 0.75f))
    val pad = size.width * 0.1f
    block(pad, size.height * 0.1f, size.width * 0.6f, size.height * 0.08f, tokens.fg)
    repeat(4) { words(pad, size.height * (0.32f + 0.13f * it), size.width * (0.7f - 0.08f * (it % 3)), tokens) }
}

internal fun DrawScope.dockSample(style: DockStyle, accent: Color, tokens: ColorTokens) {
    val w = size.width
    val h = size.height
    repeat(3) { row ->
        repeat(3) { col -> block(w * (0.09f + 0.29f * col), h * 0.08f + w * 0.29f * row, w * 0.24f, w * 0.24f, accent.copy(alpha = 0.35f)) }
    }
    val bar = h * 0.17f
    block(0f, h - bar, w, bar, Color(0xFF17171C))
    val dot = bar * 0.34f
    val y = h - bar / 2f - dot / 2f
    // back at the left, search at the right, in both
    disc(w * 0.09f, y, dot, Color.White)
    disc(w * 0.91f - dot, y, dot, Color.White)
    if (style == DockStyle.APPS) {
        repeat(3) { disc(w * (0.31f + 0.14f * it), y - dot * 0.2f, dot * 1.4f, APP_COLOURS[it]) }
    } else {
        val side = dot * 0.55f
        listOf(0f to 0f, 1.15f to 0f, 0f to 1.15f, 1.15f to 1.15f).forEach { (dx, dy) ->
            block(w / 2f - side + dx * side, y + dy * side - side * 0.3f, side, side, Color.White)
        }
    }
}
