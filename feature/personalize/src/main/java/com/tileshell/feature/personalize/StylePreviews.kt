package com.tileshell.feature.personalize

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import com.tileshell.core.design.LightColorTokens
import com.tileshell.core.design.DarkColorTokens
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.Path
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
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
 * A choice shown as small pictures, one per option, with its name under it: what
 * will change can be seen before picking. The chosen one is ringed in the accent.
 * Every setting uses the same four places to a line, so pictures match in size.
 */
@Composable
internal fun <T> ChoiceList(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    hint: String? = null,
    onPick: (T) -> Unit,
    picture: @Composable (T) -> Unit,
) {
    val style = LocalSettingStyle.current
    SettingBlock(label, hint) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            options.chunked(PER_LINE).forEach { line ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    line.forEach { (value, name) ->
                        val on = value == selected
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clickable(role = Role.RadioButton) { onPick(value) }
                                .semantics { this.selected = on },
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .background(style.tokens.fg.copy(alpha = 0.05f))
                                    .then(if (on) Modifier.border(1.5.dp, style.accent) else Modifier),
                            ) { picture(value) }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                name,
                                color = if (on) style.accent else style.tokens.fgDim,
                                fontSize = SettingSizes.NOTE,
                                lineHeight = 15.sp,
                                fontWeight = FontWeight.Light,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    // Empty places keep every picture the same size.
                    repeat(PER_LINE - line.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

private const val PER_LINE = 4

/** [ChoiceList] with its pictures drawn. */
@Composable
internal fun <T> PreviewChoice(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    hint: String? = null,
    onPick: (T) -> Unit,
    sample: DrawScope.(T) -> Unit,
) = ChoiceList(label, options, selected, hint, onPick) { value ->
    Canvas(Modifier.fillMaxSize().clipToBounds()) { sample(value) }
}

/** Stand-ins for four apps' own colours, softened: used only where many colours are the point. */
private val APP_COLOURS = listOf(Color(0xFFC4585C), Color(0xFF4C9470), Color(0xFF5284C4), Color(0xFFC79B45))

private fun DrawScope.block(x: Float, y: Float, w: Float, h: Float, color: Color, corner: Float = 0f) =
    drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(corner, corner))

private fun DrawScope.disc(x: Float, y: Float, side: Float, color: Color) =
    drawCircle(color, side / 2f, Offset(x + side / 2f, y + side / 2f))

/** A line standing for a name. */
private fun DrawScope.words(x: Float, y: Float, w: Float, tokens: ColorTokens) =
    block(x, y, w, size.height * 0.03f, tokens.fg.copy(alpha = 0.3f))

/** Two by two, in the middle: n, x, y, side. */
private fun DrawScope.four(cell: (Int, Float, Float, Float) -> Unit) {
    val side = size.width * 0.27f
    val gap = size.width * 0.08f
    val start = (size.width - 2 * side - gap) / 2f
    repeat(4) { n -> cell(n, start + (n % 2) * (side + gap), start + (n / 2) * (side + gap), side) }
}

/** Two small tiles over a wide one: n, x, y, width, height. */
private fun DrawScope.sampleTiles(gapShare: Float, tile: (Int, Float, Float, Float, Float) -> Unit) {
    val pad = size.width * 0.18f
    val gap = size.width * gapShare
    val inner = size.width - 2 * pad
    val half = (inner - gap) / 2f
    val top = (size.height - half * 2 - gap) / 2f
    tile(0, pad, top, half, half)
    tile(1, pad + half + gap, top, half, half)
    tile(2, pad, top + half + gap, inner, half)
}

/** One soft shape standing for a wallpaper, so what shows through a tile can be seen. */
private fun DrawScope.wallpaper(accent: Color) =
    drawCircle(accent.copy(alpha = 0.3f), size.width * 0.6f, Offset(size.width * 0.15f, size.height * 0.15f))

/** Start with tiles, or with plain icons: what the smallest size looks like. */
internal fun DrawScope.homeStyleSample(choice: HomeStyle, accent: Color, tokens: ColorTokens) {
    four { _, x, y, side ->
        if (choice == HomeStyle.TILES) {
            block(x, y, side, side, accent)
        } else {
            disc(x + side * 0.1f, y, side * 0.8f, accent)
            words(x + side * 0.15f, y + side * 0.92f, side * 0.7f, tokens)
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
    four { n, x, y, side ->
        val own = APP_COLOURS[n]
        val corner = side * 0.25f
        when (drawn) {
            IconStyle.TINTED_GLASS -> {
                block(x, y, side, side, own.copy(alpha = 0.18f), corner)
                drawRoundRect(own, Offset(x, y), Size(side, side), CornerRadius(corner, corner), style = Stroke(1.dp.toPx()))
            }
            IconStyle.MONOCHROME -> block(x, y, side, side, monochrome.copy(alpha = 0.85f), corner)
            else -> block(x, y, side, side, own, corner)
        }
    }
}

/** The app list in each of its styles: a letter header in the accent over a few apps. */
internal fun DrawScope.appListSample(choice: AppListStyle, accent: Color, tokens: ColorTokens) {
    val w = size.width
    val pad = w * 0.18f
    block(pad, w * 0.12f, w * 0.12f, w * 0.05f, accent)
    val app = tokens.fg.copy(alpha = 0.45f)
    val top = w * 0.26f
    when (choice) {
        AppListStyle.ICONS, AppListStyle.TILES -> repeat(3) { i ->
            val side = w * 0.16f
            val y = top + i * (side + w * 0.06f)
            if (choice == AppListStyle.TILES) block(pad, y, side, side, app) else disc(pad, y, side, app)
            words(pad + side + w * 0.08f, y + side * 0.4f, w * 0.34f, tokens)
        }
        AppListStyle.GRID -> {
            val gap = w * 0.08f
            val side = (w - 2 * pad - 2 * gap) / 3f
            repeat(6) { n -> block(pad + (n % 3) * (side + gap), top + (n / 3) * (side + gap * 1.5f), side, side, app) }
        }
        AppListStyle.TWO_COLUMNS -> repeat(6) { n ->
            val side = w * 0.13f
            val x = pad + (n % 2) * w * 0.36f
            val y = top + (n / 2) * (side + w * 0.08f)
            block(x, y, side, side, app)
            words(x + side + w * 0.04f, y + side * 0.38f, w * 0.13f, tokens)
        }
    }
}

internal enum class TileStyleSample { SOLID, TRANSPARENT, BEHIND, CARDS, TINTED }

internal fun DrawScope.tileStyleSample(choice: TileStyleSample, accent: Color, tokens: ColorTokens) {
    // "behind tiles": the wallpaper shows only inside the tiles.
    if (choice != TileStyleSample.BEHIND) wallpaper(accent)
    val cards = choice == TileStyleSample.CARDS
    sampleTiles(if (cards) 0.1f else 0.05f) { _, x, y, w, h ->
        val line = Stroke(1.dp.toPx())
        when (choice) {
            TileStyleSample.SOLID -> block(x, y, w, h, accent)
            TileStyleSample.TRANSPARENT -> drawRect(tokens.fg.copy(alpha = 0.45f), Offset(x, y), Size(w, h), style = line)
            TileStyleSample.BEHIND -> clipRect(x, y, x + w, y + h) {
                drawRect(accent.copy(alpha = 0.3f))
                drawCircle(accent, size.width * 0.45f, Offset(size.width * 0.8f, size.height * 0.8f))
            }
            TileStyleSample.CARDS -> block(x, y, w, h, tokens.fg.copy(alpha = 0.2f), size.width * 0.08f)
            TileStyleSample.TINTED -> {
                block(x, y, w, h, accent.copy(alpha = 0.25f))
                drawRect(accent, Offset(x, y), Size(w, h), style = line)
            }
        }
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
    val share = 0.2f + 0.45f * strength.coerceIn(0f, 1f)
    sampleTiles(0.05f) { n, x, y, w, h ->
        val fill = when (choice) {
            // each tile's own colour: one accent, unless tiles are multicolour or take app icons'
            GlassColor.TILE -> {
                val own = source == TileColorSource.MULTICOLOR || source == TileColorSource.APP_ICON
                (if (own) APP_COLOURS[n] else accent).copy(alpha = share)
            }
            GlassColor.SMOKE -> Color(0xFF808088).copy(alpha = share)
            GlassColor.WALLPAPER -> wallpaperColour.copy(alpha = share)
            GlassColor.ACCENT -> accent.copy(alpha = share)
            GlassColor.FROST -> Color.White.copy(alpha = share)
        }
        block(x, y, w, h, fill)
        drawRect(tokens.fg.copy(alpha = 0.2f), Offset(x, y), Size(w, h), style = Stroke(1.dp.toPx()))
    }
}

internal fun DrawScope.tileColourSample(choice: TileColorSource, accent: Color, wallpaperColour: Color) {
    four { n, x, y, side ->
        val fill = when (choice) {
            TileColorSource.GLOBAL_ACCENT -> accent
            TileColorSource.MULTICOLOR, TileColorSource.APP_ICON -> APP_COLOURS[n]
            TileColorSource.WALLPAPER_ACCENT -> wallpaperColour
        }
        block(x, y, side, side, fill)
        // "app icon" takes each app's colour, so its sample shows an icon on the tile.
        if (choice == TileColorSource.APP_ICON) disc(x + side * 0.3f, y + side * 0.3f, side * 0.4f, Color.White)
    }
}

internal fun DrawScope.columnsSample(columns: Int, accent: Color) {
    val pad = size.width * 0.18f
    val gap = size.width * 0.04f
    val cell = (size.width - 2 * pad - (columns - 1) * gap) / columns
    val top = (size.height - 3 * cell - 2 * gap) / 2f
    repeat(columns * 3) { n -> block(pad + (n % columns) * (cell + gap), top + (n / columns) * (cell + gap), cell, cell, accent) }
}

/** Where tiles end up after one has been taken away. */
internal fun DrawScope.arrangementSample(mode: TilePackMode, accent: Color, tokens: ColorTokens) {
    val pad = size.width * 0.18f
    val gap = size.width * 0.05f
    val cell = (size.width - 2 * pad - 2 * gap) / 3f
    fun at(n: Int) = pad + n * (cell + gap)
    val places = when (mode) {
        // the gap stays where the tile was
        TilePackMode.STICKY -> listOf(0 to 0, 2 to 0, 0 to 1, 1 to 1, 2 to 1)
        // tiles stay wherever they were put
        TilePackMode.FREE -> listOf(0 to 0, 2 to 0, 1 to 1, 2 to 2)
        // everything closes up
        TilePackMode.DENSE -> listOf(0 to 0, 1 to 0, 2 to 0, 0 to 1, 1 to 1)
    }
    places.forEach { (col, row) -> block(at(col), at(row), cell, cell, accent) }
    if (mode == TilePackMode.STICKY) {
        drawRect(
            tokens.fg.copy(alpha = 0.35f), Offset(at(1), at(0)), Size(cell, cell),
            style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f))),
        )
    }
}

internal fun DrawScope.hubBackgroundSample(choice: HubBackground, accent: Color, tokens: ColorTokens) {
    if (choice != HubBackground.PLAIN) wallpaper(accent)
    if (choice == HubBackground.GLASS) drawRect(accent.copy(alpha = 0.18f))
    val pad = size.width * 0.18f
    block(pad, size.height * 0.24f, size.width * 0.44f, size.height * 0.08f, tokens.fg.copy(alpha = 0.75f))
    repeat(2) { words(pad, size.height * (0.48f + 0.16f * it), size.width * (0.62f - 0.16f * it), tokens) }
}

internal fun DrawScope.dockSample(style: DockStyle, accent: Color, tokens: ColorTokens) {
    val w = size.width
    val bar = size.height * 0.22f
    block(0f, size.height - bar, w, bar, tokens.fg.copy(alpha = 0.12f))
    val dot = bar * 0.28f
    val y = size.height - bar / 2f - dot / 2f
    // back at the left, search at the right, in both
    disc(w * 0.12f, y, dot, tokens.fg)
    disc(w * 0.88f - dot, y, dot, tokens.fg)
    if (style == DockStyle.APPS) {
        repeat(3) { disc(w * (0.34f + 0.13f * it), y, dot, accent) }
    } else {
        val side = dot * 0.55f
        repeat(4) { block(w / 2f - side * 1.07f + (it % 2) * side * 1.15f, y - side * 0.07f + (it / 2) * side * 1.15f, side, side, accent) }
    }
}

internal enum class ThemeSample { DARK, LIGHT, AUTO }

/** A few accent tiles on a dark ground, a light one, or split between the two. */
internal fun DrawScope.themeSample(choice: ThemeSample, accent: Color) {
    val dark = DarkColorTokens.bg
    val light = LightColorTokens.bg
    drawRect(if (choice == ThemeSample.LIGHT) light else dark)
    if (choice == ThemeSample.AUTO) {
        drawPath(
            Path().apply {
                moveTo(size.width, 0f)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            },
            light,
        )
    }
    sampleTiles(0.05f) { _, x, y, w, h -> block(x, y, w, h, accent) }
    drawRect(Color(0xFF80808A), style = Stroke(1.dp.toPx()))
}
