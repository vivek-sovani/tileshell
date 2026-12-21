package com.tileshell.feature.applist

import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.material3.Icon
import com.tileshell.core.design.TileAccents
import com.tileshell.core.design.TileIcons
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.core.graphics.drawable.toBitmap
import com.tileshell.core.data.AppIconCache
import com.tileshell.core.data.settings.HomeStyle
import com.tileshell.core.data.shortcutIconDrawable
import com.tileshell.core.data.settings.IconShape
import com.tileshell.core.data.settings.MonochromeIconTint
import com.tileshell.core.design.Glass
import com.tileshell.core.design.LocalAccent
import com.tileshell.core.design.LocalColorTokens
import com.tileshell.core.design.SquircleShape
import com.tileshell.core.design.isLightBackground
import com.tileshell.core.design.isUniformAlpha
import com.tileshell.core.design.synthesizeMonochromeMask
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * App-list counterpart to `:feature:start`'s `IconCellView.kt` masking logic —
 * applies the same `IconShape` (circle/squircle/rounded/original) an ICONS
 * home style Start screen icon gets, so the app drawer matches. Deliberately
 * duplicated rather than shared: `:feature:applist` can't depend on
 * `:feature:start` (the dependency graph runs the other way — `:feature:start`
 * already depends on `:feature:applist`), and giving `:core:design` a
 * dependency on `:core:data` just to host this would reverse an earlier
 * deliberate decision to keep the two modules independent (see
 * docs/DECISIONS.md, "Icon shape masking"). In TILES home style this renders
 * a plain unmasked icon, same as before this feature existed.
 *
 * [plateColor] is only meaningful when [isAdaptive] is false (the "legacy
 * icon on a tinted plate" path — see [MaskedAppIcon]); computed once here,
 * off the main thread, rather than per-composition, since a per-pixel scan
 * over hundreds of scrolling app-list rows on the UI thread is real jank —
 * unlike Start's own `IconCellView`, which only ever has a couple dozen
 * on-screen icons at once, the app list can hold hundreds.
 */
/**
 * [bitmap] is exactly what the OS itself renders for this icon — used
 * whenever `HomeStyle.TILES` suppresses masking, or [IconShape.ORIGINAL] is
 * selected, since "original" means "however the device actually shows it."
 * [unmaskedBitmap] only differs for an adaptive icon (see
 * [unmaskedIconBitmap]): the raw background/foreground layers with no OS
 * mask applied, used only when our own [IconShape] clip needs clean content
 * to work with. See `:feature:start`'s `IconCellView.kt#MaskableIcon` for the
 * full rationale.
 */
internal data class MaskableAppIcon(
    val bitmap: ImageBitmap,
    val unmaskedBitmap: ImageBitmap,
    val isAdaptive: Boolean,
    val plateColor: Color?,
    val monochromeBitmap: ImageBitmap,
    /** The icon's dominant colour — the tile plate under "tile colour from app icon". */
    val dominantColor: Color? = null,
    /**
     * The colour surrounding the icon's picture: an adaptive icon's background where the OS mask's window meets its
     * edge, a legacy icon's border (or a light / dark fallback when it has none). The square-tile plate in the app
     * list's "tiles" style is this colour, with the original icon drawn on it ([SquareOriginalIcon]).
     */
    val surroundColor: Color = Color.White,
)

@Composable
internal fun rememberMaskableAppIcon(packageName: String, activityName: String): MaskableAppIcon? {
    val context = LocalContext.current
    // See :feature:start's rememberTileAppIcon (StartScreen.kt) — retries a
    // row that lost the boot-time icon-resolution race instead of being
    // stuck on the fallback glyph until the process restarts.
    val retryEpoch by AppIconCache.retryEpoch.collectAsState()
    return produceState<MaskableAppIcon?>(null, packageName, activityName, retryEpoch) {
        value = withContext(Dispatchers.IO) {
            fun load(drawable: Drawable): MaskableAppIcon {
                val isAdaptive = drawable is AdaptiveIconDrawable
                // Cached process-wide: this list recycles constantly, and without
                // a cache every scroll re-ran getActivityIcon + toBitmap (+ a
                // getShortcuts IPC for shortcut rows). See AppIconCache.
                val cacheKey = AppIconCache.iconCacheKey(packageName, activityName, 96)
                val osBitmap = (
                    AppIconCache.getOrPut(cacheKey) { drawable.toBitmap(width = 96, height = 96) }
                        ?: drawable.toBitmap(width = 96, height = 96)
                    ).asImageBitmap()
                val rawBitmap = if (isAdaptive) unmaskedIconBitmap(drawable) else osBitmap
                val dominant = dominantColor(osBitmap)
                return MaskableAppIcon(
                    osBitmap,
                    rawBitmap,
                    isAdaptive,
                    if (isAdaptive) null else dominant,
                    monochromeIconBitmap(drawable, rawBitmap),
                    mostCommonHueColor(osBitmap) ?: dominant,
                    surroundColor(osBitmap, rawBitmap, isAdaptive),
                )
            }
            // An app shortcut publishes its own icon and has no resolvable
            // ComponentName (see shortcutIconDrawable) — without this it fell
            // through to the parent app's icon below, so every shortcut looked
            // identical to the app it came from.
            shortcutIconDrawable(context, packageName, activityName)?.let { return@withContext load(it) }
            runCatching {
                load(context.packageManager.getActivityIcon(ComponentName(packageName, activityName)))
            }.recoverCatching {
                // A dead seasonal activity-alias can throw on getActivityIcon even
                // though the app itself is installed fine — fall back to its real icon.
                load(context.packageManager.getApplicationIcon(packageName))
            }.getOrNull()
        }
    }.value
}

/**
 * A flattened 96×96 bitmap of [drawable], bypassing [AdaptiveIconDrawable]'s
 * own `draw()` (which always clips to the OS's device-wide icon mask — a
 * circle on stock AOSP/Pixel — before our own [IconShape] ever gets applied).
 * See `:feature:start`'s `IconCellView.kt#unmaskedIconBitmap` for the full
 * on-device-confirmed rationale; duplicated here for the same reason the rest
 * of this file's masking logic is duplicated rather than shared.
 */
private fun unmaskedIconBitmap(drawable: Drawable): ImageBitmap {
    if (drawable !is AdaptiveIconDrawable) return drawable.toBitmap(width = 96, height = 96).asImageBitmap()
    val bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    listOfNotNull(drawable.background, drawable.foreground).forEach { layer ->
        layer.setBounds(0, 0, 96, 96)
        layer.draw(canvas)
    }
    return bitmap.asImageBitmap()
}

/**
 * An untinted alpha-mask glyph for [drawable] — the caller applies the
 * current accent via a Compose [ColorFilter] at render time (see
 * [MaskedAppIcon]), so retinting on an accent change never needs a reload.
 * Prefers the app's own Android 13+ "themed icon" layer
 * ([AdaptiveIconDrawable.monochrome], API 33+) when declared; otherwise
 * [synthesizeMonochromeMask] derives an equivalent silhouette from
 * [rawBitmap] (the already-loaded full composite) — see `:feature:start`'s
 * `IconCellView.kt#monochromeIconBitmap` for the full rationale, including
 * why this uses the full composite rather than isolating the foreground
 * layer alone, and why the native layer is sanity-checked
 * ([isUniformAlpha]) rather than trusted blindly (duplicated here for the
 * same reason the rest of this file's masking logic is duplicated). Never
 * null.
 */
private fun monochromeIconBitmap(drawable: Drawable, rawBitmap: ImageBitmap): ImageBitmap {
    val native = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        (drawable as? AdaptiveIconDrawable)?.monochrome
    } else {
        null
    }
    if (native != null) {
        val bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        native.setBounds(0, 0, 96, 96)
        native.draw(canvas)
        val nativePixels = IntArray(96 * 96)
        bitmap.getPixels(nativePixels, 0, 96, 0, 0, 96, 96)
        if (!isUniformAlpha(nativePixels)) return bitmap.asImageBitmap()
    }
    val pixels = IntArray(96 * 96)
    rawBitmap.asAndroidBitmap().getPixels(pixels, 0, 96, 0, 0, 96, 96)
    val masked = synthesizeMonochromeMask(pixels)
    val result = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
    result.setPixels(masked, 0, 96, 0, 0, 96, 96)
    // Deliberately *not* cropped to content, unlike Start's plate-less tile
    // faces (IconCellView.kt#cropToContent): every App List monochrome glyph
    // sits on its own accent plate (MaskedAppIcon), and the glyph's built-in
    // transparent margin is that plate's padding — cropping it made the glyph
    // fill the plate edge-to-edge (user-reported "app list icons have become
    // bigger").
    return result.asImageBitmap()
}

private fun IconShape.toShape(): Shape? = when (this) {
    IconShape.CIRCLE -> CircleShape
    IconShape.SQUIRCLE -> SquircleShape()
    IconShape.ROUNDED -> RoundedCornerShape(percent = 30)
    IconShape.SQUARE -> RectangleShape
    IconShape.ORIGINAL -> null
}


/**
 * The colour around an icon's picture, from the ring of pixels at the edge of what is visible: for an adaptive icon the
 * OS mask's window (the middle 72 of its 108 units) of the unmasked layers, for a legacy icon the bounding box of its
 * opaque pixels. The most common colour on that ring (4 bits a channel, averaged) when the ring is mostly opaque
 * (Google's icons: white); an icon with no border of its own (a logo on transparency) gets white, or a dark plate when
 * its picture is itself light.
 */
private fun surroundColor(osBitmap: ImageBitmap, rawBitmap: ImageBitmap, adaptive: Boolean): Color {
    val source = if (adaptive) rawBitmap else osBitmap
    val w = source.width
    val h = source.height
    val px = IntArray(w * h)
    runCatching { source.asAndroidBitmap().getPixels(px, 0, w, 0, 0, w, h) }.getOrElse { return Color.White }
    var left: Int
    var top: Int
    var right: Int
    var bottom: Int
    if (adaptive) {
        left = w / 6; top = h / 6; right = w - w / 6 - 1; bottom = h - h / 6 - 1
    } else {
        left = w; top = h; right = -1; bottom = -1
        for (y in 0 until h) for (x in 0 until w) {
            if ((px[y * w + x] ushr 24 and 0xff) >= 128) {
                if (x < left) left = x
                if (x > right) right = x
                if (y < top) top = y
                if (y > bottom) bottom = y
            }
        }
        if (right < left || bottom < top) return Color.White
    }
    val counts = HashMap<Int, IntArray>() // bucket -> [n, r, g, b]
    var ring = 0
    var opaque = 0
    fun take(x: Int, y: Int) {
        ring++
        val p = px[y.coerceIn(0, h - 1) * w + x.coerceIn(0, w - 1)]
        if ((p ushr 24 and 0xff) < 200) return
        opaque++
        val r = p ushr 16 and 0xff
        val g = p ushr 8 and 0xff
        val b = p and 0xff
        val c = counts.getOrPut((r shr 4 shl 8) or (g shr 4 shl 4) or (b shr 4)) { IntArray(4) }
        c[0]++; c[1] += r; c[2] += g; c[3] += b
    }
    // Two pixels thick, just inside the window's edge.
    for (inset in 1..2) {
        for (x in left..right) { take(x, top + inset); take(x, bottom - inset) }
        for (y in top..bottom) { take(left + inset, y); take(right - inset, y) }
    }
    if (ring > 0 && opaque >= ring * 0.6) {
        val best = counts.values.maxByOrNull { it[0] }
        if (best != null && best[0] > 0) return Color(best[1] / best[0], best[2] / best[0], best[3] / best[0])
    }
    // No border of its own: a light plate, or a dark one under a light picture.
    var lum = 0.0
    var n = 0
    for (p in px) {
        if ((p ushr 24 and 0xff) < 128) continue
        lum += 0.299 * (p ushr 16 and 0xff) + 0.587 * (p ushr 8 and 0xff) + 0.114 * (p and 0xff)
        n++
    }
    return if (n > 0 && lum / n > 170.0) Color(0xFF2A2A2E) else Color.White
}

/**
 * The original icon, uncut and in its own colours, on a square plate of the colour around its picture (the app list's
 * "tiles" style): an adaptive icon's layers cropped to the window the OS mask shows (so its content, which the
 * platform keeps inside the middle 66 of 108 units, is never cut), a legacy icon whole.
 */
@Composable
internal fun SquareOriginalIcon(loaded: MaskableAppIcon, size: Dp, modifier: Modifier = Modifier) {
    if (com.tileshell.core.design.LocalGlassIcons.current) {
        com.tileshell.core.design.GlassIconPlate(
            glyph = loaded.monochromeBitmap,
            color = loaded.dominantColor ?: loaded.surroundColor,
            shape = RectangleShape,
            size = size,
            modifier = modifier,
        )
        return
    }
    Box(
        modifier = modifier.size(size).clipToBounds().background(loaded.surroundColor),
        contentAlignment = Alignment.Center,
    ) {
        if (loaded.isAdaptive) {
            Image(
                bitmap = loaded.unmaskedBitmap,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(size).scale(1.5f),
            )
        } else {
            Image(
                bitmap = loaded.bitmap,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(size),
            )
        }
    }
}

/**
 * The icon's most common saturated hue (24 hue buckets weighted by saturation),
 * averaged within that bucket. A plain average turns a multi-colour logo
 * (Gmail, Chrome) into mud; a tile plate wants one clean colour. Null when
 * there's no saturated pixel (grey icons) — the caller falls back to [dominantColor].
 */
private fun mostCommonHueColor(bitmap: ImageBitmap): Color? {
    val w = bitmap.width
    val h = bitmap.height
    if (w == 0 || h == 0) return null
    val px = IntArray(w * h)
    runCatching { bitmap.asAndroidBitmap().getPixels(px, 0, w, 0, 0, w, h) }.getOrElse { return null }
    val weight = DoubleArray(24)
    val sr = DoubleArray(24); val sg = DoubleArray(24); val sb = DoubleArray(24)
    val hsv = FloatArray(3)
    for (p in px) {
        if ((p ushr 24 and 0xff) < 128) continue
        android.graphics.Color.colorToHSV(p, hsv)
        if (hsv[1] < 0.35f || hsv[2] < 0.25f) continue
        val bucket = (hsv[0] / 15f).toInt().coerceIn(0, 23)
        val wt = hsv[1].toDouble() * hsv[2]
        weight[bucket] += wt
        sr[bucket] += (p ushr 16 and 0xff) * wt
        sg[bucket] += (p ushr 8 and 0xff) * wt
        sb[bucket] += (p and 0xff) * wt
    }
    val best = weight.indices.maxByOrNull { weight[it] } ?: return null
    if (weight[best] <= 0.0) return null
    return Color((sr[best] / weight[best]).toInt(), (sg[best] / weight[best]).toInt(), (sb[best] / weight[best]).toInt())
}

/** Saturation-weighted average colour, falling back to a plain average — same
 *  algorithm as `:feature:start`'s `dominantIconColor`. */
private fun dominantColor(bitmap: ImageBitmap): Color? {
    val w = bitmap.width
    val h = bitmap.height
    if (w == 0 || h == 0) return null
    val px = IntArray(w * h)
    runCatching { bitmap.asAndroidBitmap().getPixels(px, 0, w, 0, 0, w, h) }
        .getOrElse { return null }
    var wr = 0.0; var wg = 0.0; var wb = 0.0; var wSum = 0.0
    var ar = 0.0; var ag = 0.0; var ab = 0.0; var aN = 0
    for (p in px) {
        if ((p ushr 24 and 0xff) < 128) continue
        val r = p ushr 16 and 0xff
        val g = p ushr 8 and 0xff
        val b = p and 0xff
        ar += r; ag += g; ab += b; aN++
        val mx = maxOf(r, g, b)
        val sat = if (mx == 0) 0f else (mx - minOf(r, g, b)).toFloat() / mx
        if (sat > 0.25f && mx > 40) {
            wr += r * sat; wg += g * sat; wb += b * sat; wSum += sat
        }
    }
    return when {
        wSum > 0 -> Color((wr / wSum).toInt(), (wg / wSum).toInt(), (wb / wSum).toInt())
        aN > 0 -> Color((ar / aN).toInt(), (ag / aN).toInt(), (ab / aN).toInt())
        else -> null
    }
}

/**
 * An app-list row's already-loaded real launcher icon ([loaded], see
 * [rememberMaskableAppIcon]), masked to [shape] when [homeStyle] is
 * [HomeStyle.ICONS] (matches Start's own icon rendering); a plain unmasked
 * icon in [HomeStyle.TILES], same as before this feature existed.
 *
 * [themedIcons] takes priority over both of those: the icon renders as a
 * monochrome glyph (the app's own Android 13+ layer when it declared one,
 * else a synthesized equivalent — see [monochromeIconBitmap]) tinted to
 * either [LocalAccent] or a fixed neutral (see [monochromeIconTint]), on a
 * matching plate — independent of [homeStyle], since "themed" is a colour
 * choice a user can want in either style.
 */
@Composable
internal fun MaskedAppIcon(
    loaded: MaskableAppIcon,
    homeStyle: HomeStyle,
    shape: IconShape,
    size: Dp,
    themedIcons: Boolean = false,
    monochromeIconTint: MonochromeIconTint = MonochromeIconTint.ACCENT,
    modifier: Modifier = Modifier,
    glyphScale: Float = 1f,
    plateColor: Color? = null,
) {
    if (com.tileshell.core.design.LocalGlassIcons.current) {
        com.tileshell.core.design.GlassIconPlate(
            glyph = loaded.monochromeBitmap,
            color = loaded.dominantColor ?: loaded.plateColor ?: LocalAccent.current,
            shape = shape.toShape() ?: RoundedCornerShape(percent = 30),
            size = size,
            modifier = modifier,
        )
        return
    }
    if (themedIcons) {
        val mono = loaded.monochromeBitmap
        val accent = when (monochromeIconTint) {
            MonochromeIconTint.ACCENT -> LocalAccent.current
            MonochromeIconTint.NEUTRAL -> LocalColorTokens.current.fg
        }
        // A monochrome glyph is a transparent silhouette, not a real icon's own
        // opaque bitmap — dropping the plate for ORIGINAL (tried along the way)
        // made it blend straight into whatever's behind it (user-reported:
        // "merged into background, no shape as such"). It needs *some* plate
        // regardless of shape. See IconCellView.kt's matching branch: the
        // plate's own shape for ORIGINAL went circle → square → rounded on
        // direct user request each round — rounded is the final, deliberate
        // choice.
        val plateShape = shape.toShape() ?: RoundedCornerShape(percent = 30)
        val plate = plateColor ?: accent
        Box(
            modifier = modifier.size(size).clip(plateShape).background(plate),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                bitmap = mono,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.tint(Glass.faceTextColor(isLightBackground(plate))),
                // Full size, not shrunk further: a monochrome layer is itself
                // an AdaptiveIconDrawable layer, so it already carries the
                // same built-in safe-zone inset as the real full-colour icon
                // — matching the isAdaptive branch below, which also draws at
                // full [size] with no extra scale-down.
                modifier = Modifier.size(size).scale(glyphScale),
            )
        }
        return
    }
    val composeShape = if (homeStyle == HomeStyle.ICONS) shape.toShape() else null
    when {
        composeShape == null -> {
            Image(
                bitmap = loaded.bitmap,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = modifier.size(size),
            )
        }
        loaded.isAdaptive -> {
            Image(
                bitmap = loaded.unmaskedBitmap,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = modifier.size(size).clip(composeShape),
            )
        }
        else -> {
            val plateColor = loaded.plateColor ?: Color.DarkGray
            Box(
                modifier = modifier.size(size).clip(composeShape).background(plateColor),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = loaded.bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(size * 0.65f),
                )
            }
        }
    }
}


/**
 * A hub's entry in the app list or quick search: the hub's glyph in white on a plate in the colour of its
 * Start tile. [square] is the app list's tiles style (a square tile, like the other rows in that style);
 * otherwise the plate takes the chosen icon shape in icons home style, else a rounded square.
 */
/**
 * Quick settings drew the same sun with rays as home settings (the "settings" and "brightness" glyphs), so its plate
 * draws switches instead. Home settings keeps the glyph its Start tile has.
 */
internal fun hubPlateGlyph(glyphKey: String): String = when (glyphKey) {
    "brightness" -> "toggles"
    else -> glyphKey
}

@Composable
fun HubPlate(
    glyphKey: String,
    colorId: String,
    size: Dp,
    square: Boolean,
    homeStyle: HomeStyle,
    shape: IconShape,
    modifier: Modifier = Modifier,
) {
    val plateShape: Shape = when {
        square -> RectangleShape
        homeStyle == HomeStyle.ICONS -> shape.toShape() ?: RoundedCornerShape(percent = 22)
        else -> RoundedCornerShape(percent = 22)
    }
    // A tinted plate: the hub's colour as a quiet wash with its glyph in that colour (lifted on dark, deepened on light).
    val accent = TileAccents.forId(colorId)
    val dark = LocalColorTokens.current.bg.luminance() < 0.5f
    val glyph = if (dark) lerp(accent, Color.White, 0.3f) else lerp(accent, Color.Black, 0.2f)
    if (com.tileshell.core.design.LocalGlassIcons.current) {
        com.tileshell.core.design.GlassPlate(accent, plateShape, size, modifier) { face ->
            Icon(TileIcons[hubPlateGlyph(glyphKey)], null, tint = face, modifier = Modifier.size(size * 0.62f))
        }
        return
    }
    com.tileshell.core.design.LocalMonochromeIconPlate.current?.let { plate ->
        Box(
            modifier = modifier.size(size).clip(plateShape).background(plate),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                TileIcons[hubPlateGlyph(glyphKey)], null,
                tint = Glass.faceTextColor(isLightBackground(plate)),
                modifier = Modifier.size(size * 0.62f),
            )
        }
        return
    }
    Box(
        modifier = modifier.size(size).clip(plateShape).background(accent.copy(alpha = if (dark) 0.24f else 0.18f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(TileIcons[hubPlateGlyph(glyphKey)], null, tint = glyph, modifier = Modifier.size(size * 0.62f))
    }
}
