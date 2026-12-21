package com.tileshell.core.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

val LocalTileCornerRadius = staticCompositionLocalOf { 0f }
val LocalTileGradient = staticCompositionLocalOf { false }

/** True while the "tinted" tile style is on: tiles are a wash of their colour with light or deep text of it. */
val LocalTileTinted = staticCompositionLocalOf { false }

/** Corner radius of the cards on the glance page: the tile corner radius, or 20dp for the widget cards style. */
val LocalGlanceCorner = staticCompositionLocalOf { 20.dp }

/** The transparent glass (or wallpaper-behind-tiles) tile style is on; cards on the glance page take a see-through fill. */
val LocalTileGlass = staticCompositionLocalOf { false }
val LocalTileTransparency = staticCompositionLocalOf { 0.5f }

/** True while "tinted glass icons" is on: app icons are a glass wash of their own colour with a tinted glyph. */
val LocalGlassIcons = staticCompositionLocalOf { false }

/** The "tinted" style's wash strength, 0..1 (personalize › tint strength). */
val LocalTileTintStrength = staticCompositionLocalOf { 0.5f }

/** Where the tinted glass takes its colour from (personalize › glass colour). */
enum class GlassTone { TILE, SMOKE, FIXED, FROST }

/** The glass colour in force: [tone], and for [GlassTone.FIXED] the one colour every glass surface uses. */
data class GlassLook(val tone: GlassTone = GlassTone.TILE, val fixed: Color = Color.Unspecified)

/** Provided by Start so everything drawing glass redraws when the glass colour changes. */
val LocalGlassLook = staticCompositionLocalOf { GlassLook() }

/** A heavily softened copy of the wallpaper photo, set only for the "frost" glass colour; tiles draw their window of it under the veil. */
val LocalFrostPhoto = staticCompositionLocalOf<androidx.compose.ui.graphics.ImageBitmap?> { null }

/** Colours of the "tinted" tile style, worked out from a tile's own accent. Pure, so it is unit-tested. */
object TileTint {
    private val DarkBase = Color(0xFF16161C)
    private val LightBase = Color(0xFFF4F2EE)
    private val SmokeBase = Color(0xFF202026)
    private val SmokeFace = Color(0xFFF2F2F6)
    private val FrostColor = Color(0xFFEEF2F8)
    const val MIN_CONTRAST = 4.5f

    /**
     * The glass colour in force. Set from the settings when Start composes, together with [LocalGlassLook] (which
     * makes the glass redraw); [GlassLook] default (each tile's own colour) unless personalize › glass colour says so.
     */
    @Volatile var look: GlassLook = GlassLook()

    private fun base(accent: Color): Color = when (look.tone) {
        GlassTone.TILE -> accent
        GlassTone.FIXED -> if (look.fixed == Color.Unspecified) accent else look.fixed
        GlassTone.FROST -> FrostColor
        GlassTone.SMOKE -> SmokeBase
    }

    /**
     * The tile fill: [accent] washed into the theme's surface, opaque. [strength] 0..1 (0.5 = default) moves the
     * share of accent from about 14% to 50% (dark) and 30% to 80% (light, which needs more to stand off a pale page).
     */
    fun fill(accent: Color, dark: Boolean, strength: Float = 0.5f): Color {
        val s = strength.coerceIn(0f, 1f)
        // Smoke is a dark grey veil in both themes.
        if (look.tone == GlassTone.SMOKE) return lerp(SmokeBase, Color.White, 0.04f + 0.14f * s)
        val a = base(accent)
        return if (dark) lerp(DarkBase, a, 0.14f + 0.36f * s) else lerp(LightBase, a, 0.30f + 0.50f * s)
    }

    /** Text and glyph colour on [fill]: the accent, pushed light (dark theme) or deep (light) until it reads at 4.5:1. */
    fun face(accent0: Color, dark: Boolean, strength: Float = 0.5f): Color {
        if (look.tone == GlassTone.SMOKE) return SmokeFace
        val accent = base(accent0)
        val bg = fill(accent0, dark, strength)
        val first = if (dark) Color.White else Color.Black
        val second = if (dark) Color.Black else Color.White
        // Pushed towards the theme's usual end first; a strong wash can be so deep that only the other end reads.
        val a = pushed(accent, bg, first, if (dark) 0.35f else 0.3f)
        if (contrast(a, bg) >= MIN_CONTRAST) return a
        val b = pushed(accent, bg, second, 0.35f)
        return if (contrast(b, bg) > contrast(a, bg)) b else a
    }

    private fun pushed(accent: Color, bg: Color, target: Color, start: Float): Color {
        var t = start
        var c = lerp(accent, target, t)
        while (contrast(c, bg) < MIN_CONTRAST && t < 1f) {
            t = (t + 0.05f).coerceAtMost(1f)
            c = lerp(accent, target, t)
        }
        return c
    }

    /** How much of the wash is solid: the rest lets the wallpaper through, as glass does. */
    fun glassAlpha(dark: Boolean): Float = if (dark) 0.74f else 0.82f

    /** [fill] made see-through, the fill of a tinted tile. */
    fun glassFill(accent: Color, dark: Boolean, strength: Float = 0.5f): Color =
        fill(accent, dark, strength).copy(alpha = when (look.tone) {
            GlassTone.FROST -> frostAlpha(dark, strength)
            GlassTone.SMOKE -> 0.45f + 0.25f * strength.coerceIn(0f, 1f)
            else -> glassAlpha(dark)
        })

    /** The frost veil is see-through (the softened wallpaper shows through it), more of it at higher strength. */
    fun frostAlpha(dark: Boolean, strength: Float): Float {
        val s = strength.coerceIn(0f, 1f)
        return if (dark) 0.20f + 0.30f * s else 0.28f + 0.34f * s
    }

    /** A soft light sheen over the top of a tinted tile, fading out by the middle. */
    fun sheen(dark: Boolean): androidx.compose.ui.graphics.Brush = androidx.compose.ui.graphics.Brush.verticalGradient(
        0f to Color.White.copy(alpha = if (dark) 0.16f else 0.50f),
        0.55f to Color.Transparent,
    )

    /** The edge: bright at the top where light lands, the tile's own colour at the bottom. */
    fun edge(accent: Color, dark: Boolean): androidx.compose.ui.graphics.Brush = androidx.compose.ui.graphics.Brush.verticalGradient(
        // The other glass colours have no tile colour at the bottom to balance a bright rim, so theirs is much fainter.
        0f to Color.White.copy(alpha = if (look.tone == GlassTone.TILE) (if (dark) 0.42f else 0.90f) else (if (dark) 0.16f else 0.35f)),
        1f to base(accent).copy(alpha = if (dark) 0.35f else 0.60f),
    )

    fun contrast(a: Color, b: Color): Float {
        val la = a.luminance()
        val lb = b.luminance()
        return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
    }
}
val LocalTileFont = staticCompositionLocalOf<FontFamily> { FontFamily.Default }

// Static-weight files (not variable fonts). Variable fonts apply the requested
// FontWeight directly to the wght axis, bypassing CSS weight-matching — so a
// W300 floor on a variable font still renders ExtraLight at wght=200. With static
// files the CSS algorithm truly caps at W300: any Thin/ExtraLight/Light request
// picks the nearest registered entry (W300) and renders at that fixed weight.
val OutfitFamily: FontFamily = FontFamily(
    Font(R.font.outfit_light,    weight = FontWeight.W300),
    Font(R.font.outfit_regular,  weight = FontWeight.W400),
    Font(R.font.outfit_medium,   weight = FontWeight.W500),
    Font(R.font.outfit_semibold, weight = FontWeight.W600),
)

val NunitoFamily: FontFamily = FontFamily(
    Font(R.font.nunito_light,    weight = FontWeight.W300),
    Font(R.font.nunito_regular,  weight = FontWeight.W400),
    Font(R.font.nunito_medium,   weight = FontWeight.W500),
    Font(R.font.nunito_semibold, weight = FontWeight.W600),
)

fun tileGradientBrush(accent: Color): Brush {
    // Strong enough to see at a glance (user-reported: on/off looked the
    // same). A transparent (glass) colour also gets more opaque at the
    // light corner and clearer at the dark one, since shading alone barely
    // shows through a see-through fill.
    val a = accent.alpha
    val light = lerp(accent, Color.White, 0.28f).copy(alpha = if (a < 1f) (a * 1.6f).coerceAtMost(1f) else 1f)
    val dark = lerp(accent, Color.Black, 0.45f).copy(alpha = if (a < 1f) a * 0.6f else 1f)
    return Brush.linearGradient(listOf(light, dark))
}

/**
 * The bottom-right corner-arc resize glyph (One-UI-inspired: a quarter-circle
 * stroke sweeping from the right edge down to the bottom, reading as "pull
 * the corner outward") — the same shape drawn for drag-resize on Quick Panel
 * tiles, the feed page's widget cards, and a selected Start tile's own corner
 * control, shared here so all three read as one visual language instead of
 * reimplementing the same arc per surface. Purely visual — draws in whatever
 * square area [modifier] gives it; the drag gesture itself is wired up
 * separately by the caller (e.g. Start's `tileStretchGesture`, unrelated to
 * this glyph).
 */
@Composable
fun CornerArcGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = 3.dp.toPx()
        val inset = stroke / 2
        drawArc(
            color = tint,
            startAngle = 0f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = Size(size.width - stroke, size.height - stroke),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
    }
}

private fun lerp(color: Color, other: Color, fraction: Float): Color = Color(
    red = color.red + (other.red - color.red) * fraction,
    green = color.green + (other.green - color.green) * fraction,
    blue = color.blue + (other.blue - color.blue) * fraction,
    alpha = color.alpha,
)


/** True with the "monochrome" icon style: the plate colour (accent, or a fixed neutral), else null. */
val LocalMonochromeIconPlate = staticCompositionLocalOf<Color?> { null }

/** A tinted glass plate of [color] (the tinted tiles' recipe: wash, sheen, gradient edge) with [content] drawn on it in the glass glyph colour. */
@Composable
fun GlassPlate(
    color: Color,
    shape: androidx.compose.ui.graphics.Shape,
    size: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    /** false on a tile, which already has its own glass edge: the plate is then just the wash and sheen. */
    edge: Boolean = true,
    content: @Composable (glyph: Color) -> Unit,
) {
    val dark = LocalColorTokens.current.bg.luminance() < 0.5f
    val strength = LocalTileTintStrength.current
    // With the monochrome icon style the plate takes the chosen mono tint (accent or neutral), not the icon's own colour.
    val color = LocalMonochromeIconPlate.current ?: color
    androidx.compose.foundation.layout.Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(TileTint.glassFill(color, dark, strength))
            .background(TileTint.sheen(dark))
            .then(if (edge) Modifier.border(1.dp, TileTint.edge(color, dark), shape) else Modifier),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) { content(TileTint.face(color, dark, strength)) }
}

/**
 * An app icon as tinted glass: [glyph] (a white-on-transparent silhouette) in a shade of [color] on a see-through wash
 * of [color] with a top sheen and a gradient edge, the same recipe as a tinted tile ([TileTint]).
 */
@Composable
fun GlassIconPlate(
    glyph: androidx.compose.ui.graphics.ImageBitmap,
    color: Color,
    shape: androidx.compose.ui.graphics.Shape,
    size: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    edge: Boolean = true,
) {
    GlassPlate(color, shape, size, modifier, edge) { face ->
        androidx.compose.foundation.Image(
            bitmap = glyph,
            contentDescription = null,
            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(face),
            modifier = Modifier.size(size),
        )
    }
}


/** A tinted glass surface (wash of [accent], sheen, gradient edge) for cards on the glance / news page; [shape] clips and outlines it. */
@Composable
fun Modifier.tintedGlassSurface(accent: Color, shape: androidx.compose.ui.graphics.Shape): Modifier {
    val dark = LocalColorTokens.current.bg.luminance() < 0.5f
    val strength = LocalTileTintStrength.current
    return this
        .clip(shape)
        .background(TileTint.glassFill(accent, dark, strength))
        .background(TileTint.sheen(dark))
        .border(1.dp, TileTint.edge(accent, dark), shape)
}

/** Text colour on a [tintedGlassSurface] of [accent]. */
@Composable
fun tintedGlassFace(accent: Color): Color {
    val dark = LocalColorTokens.current.bg.luminance() < 0.5f
    return TileTint.face(accent, dark, LocalTileTintStrength.current)
}


/**
 * A notification count badge's surface and text colour. With the tinted tile style it is a small tinted glass disc (wash of
 * the accent, sheen, gradient edge, number in the glass face colour); otherwise the dark / light ring badge ([solidBg] and
 * [solidFg] filled and outlined with [ringWidth]).
 */
class CountBadgeLook(val surface: Modifier, val fg: Color)

@Composable
fun countBadgeLook(solidBg: Color, solidFg: Color, ringWidth: androidx.compose.ui.unit.Dp): CountBadgeLook {
    if (!LocalTileTinted.current) {
        return CountBadgeLook(
            Modifier.background(solidBg, androidx.compose.foundation.shape.CircleShape)
                .border(ringWidth, solidFg, androidx.compose.foundation.shape.CircleShape),
            solidFg,
        )
    }
    val accent = LocalAccent.current
    return CountBadgeLook(Modifier.tintedGlassSurface(accent, androidx.compose.foundation.shape.CircleShape), tintedGlassFace(accent))
}
