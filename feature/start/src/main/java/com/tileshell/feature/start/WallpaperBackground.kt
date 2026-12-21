package com.tileshell.feature.start

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.tileshell.core.design.WallpaperGradient
import com.tileshell.core.design.wallpaperBackground
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * How far through the Start pages the user is (0 = first, 1 = last), or null when the
 * wallpaper is not to scroll with them. Provided by `StartScreen`; read in draw phases.
 */
val LocalWallpaperPageFraction = staticCompositionLocalOf<(() -> Float)?> { null }

/**
 * The full-screen wallpaper layer behind Start (FR-7). Renders either the
 * selected bundled [gradient] or a user-picked [customWallpaperUri] photo, and
 * applies the blur-wallpaper effect from the prototype CSS
 * (`#screen.blur #wall { filter: blur(18px) saturate(1.1); transform: scale(1.12) }`)
 * when [blur] is on. Blur is a no-op below API 31 (matching the folder overlay).
 * [alignX]/[alignY] (0..1) control which part of a custom photo is visible when the
 * image is cropped to fill the screen (0 = left/top edge, 0.5 = centred, 1 = right/bottom).
 * [zoom] (1 = none) additionally magnifies the cropped photo around the screen
 * centre, matching the pinch-zoom set in `WallpaperCropOverlay`.
 * [wide] (a landscape / two-panel / spanned window) ignores that portrait crop:
 * see [wallpaperFramingFor].
 * [pageFraction] (0 = first Start page, 1 = last), when given, makes a photo wider
 * than the screen scroll with the pages instead of sitting at one fixed crop: the
 * photo is fitted to the screen height and its width is spread across the pages
 * ([spanningWallpaper]). Read in the draw phase, so a swipe never recomposes.
 */
@Composable
fun WallpaperBackground(
    gradient: WallpaperGradient,
    customWallpaperUri: String?,
    blur: Boolean,
    alignX: Float = 0.5f,
    alignY: Float = 0.5f,
    zoom: Float = 1f,
    dark: Boolean = true,
    wide: Boolean = false,
    pageFraction: (() -> Float)? = null,
    modifier: Modifier = Modifier,
) {
    val layer = modifier
        .fillMaxSize()
        .graphicsLayer {
            if (blur) {
                scaleX = 1.12f
                scaleY = 1.12f
            }
        }
        .then(if (blur) Modifier.blur(18.dp) else Modifier)

    if (customWallpaperUri != null) {
        val image = rememberWallpaperBitmap(customWallpaperUri)
        if (image != null) {
            val filter = if (blur) ColorFilter.colorMatrix(saturation(1.1f)) else null
            Box(
                modifier = layer.drawWithCache {
                    val framing = wallpaperFramingFor(
                        image.width.toFloat(), image.height.toFloat(), wide, alignX, alignY, zoom,
                    )
                    val geo = wallpaperCropGeometry(
                        image.width.toFloat(), image.height.toFloat(), size.width, size.height,
                        framing.alignX, framing.alignY, framing.zoom,
                    )
                    // A photo wider than the screen at full height has room to scroll
                    // sideways: spread it across the Start pages.
                    val span = if (pageFraction != null && !wide) {
                        spanningWallpaper(image.width.toFloat(), image.height.toFloat(), size.width, size.height)
                    } else null
                    onDrawBehind {
                        val drawn = if (span != null && pageFraction != null) {
                            span.copy(left = -pageFraction().coerceIn(0f, 1f) * (span.dstWidth - size.width))
                        } else geo
                        clipRect {
                            translate(left = drawn.left, top = drawn.top) {
                                scale(drawn.scale, pivot = Offset.Zero) {
                                    drawImage(image, colorFilter = filter)
                                }
                            }
                        }
                    }
                },
            )
            return
        }
        // URI unreadable (revoked/deleted) — fall through to the gradient.
    }
    Box(modifier = layer.wallpaperBackground(gradient, dark))
}

/** Saturation [ColorMatrix] (1 = unchanged). */
private fun saturation(value: Float): ColorMatrix =
    ColorMatrix().apply { setToSaturation(value) }

/**
 * Paints [image] as a *window* onto a screen-anchored canvas for "wallpaper behind
 * tiles" mode (FR-7 follow-up): the photo is cover-scaled to fill a virtual
 * [fullWidth]×[fullHeight] rectangle (the screen) and this tile shows the slice at
 * its current screen [origin]. [origin] is read in the draw phase, so the photo stays
 * fixed to the screen while the tiles scroll over it (WP parallax). [darkBase] fills
 * first, so any tile beyond the photo stays dark rather than empty.
 * [alignX]/[alignY] shift the photo's position within the screen rectangle (same
 * semantics as [WallpaperBackground]): 0 = left/top edge, 0.5 = centred, 1 = right/bottom.
 * [zoom] (1 = none) magnifies the photo — folded into the same scale
 * [wallpaperCropGeometry] uses to compute alignX/Y's pan range, so zooming in
 * is what creates room to reveal just the top/bottom (or left/right) of a
 * photo whose aspect ratio leaves no slack at zoom 1 (see docs/DECISIONS.md).
 * [pageFraction], when given and the photo is wide enough, scrolls the screen-sized
 * canvas with the Start pages instead (see [spanningWallpaper]).
 */
fun Modifier.photoWindow(
    image: ImageBitmap,
    fullWidth: Float,
    fullHeight: Float,
    darkBase: Color,
    origin: () -> Offset,
    alignX: Float = 0.5f,
    alignY: Float = 0.5f,
    zoom: Float = 1f,
    pageFraction: (() -> Float)? = null,
): Modifier = drawBehind {
    drawRect(darkBase)
    val o = origin()
    val span = if (pageFraction != null) {
        spanningWallpaper(image.width.toFloat(), image.height.toFloat(), fullWidth, fullHeight)
    } else null
    val geo = if (span != null && pageFraction != null) {
        span.copy(left = -pageFraction().coerceIn(0f, 1f) * (span.dstWidth - fullWidth))
    } else {
        wallpaperCropGeometry(image.width.toFloat(), image.height.toFloat(), fullWidth, fullHeight, alignX, alignY, zoom)
    }
    clipRect {
        translate(left = geo.left - o.x, top = geo.top - o.y) {
            scale(geo.scale, pivot = Offset.Zero) {
                drawImage(image)
            }
        }
    }
}

/**
 * Decodes the content URI off the main thread, down-sampled so a large camera
 * photo (12–50 MP) doesn't load as a full-resolution bitmap and cause GC
 * pressure / flickering. Targets the shorter decoded side at ≥ 1 080 px (enough
 * to fill any current phone screen without visible quality loss). Returns null
 * while loading or if the URI can't be read. Reloads only when the URI changes.
 */
@Composable
fun rememberWallpaperBitmap(uri: String): ImageBitmap? {
    val context = LocalContext.current
    val image by produceState<ImageBitmap?>(initialValue = null, uri) {
        value = withContext(Dispatchers.IO) { decodeWallpaper(context, uri) }
    }
    return image
}

internal fun decodeWallpaper(context: Context, uri: String): ImageBitmap? = runCatching {
    val parsed = Uri.parse(uri)
    // First pass: read dimensions without allocating pixels.
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(parsed)?.use {
        BitmapFactory.decodeStream(it, null, bounds)
    }
    val opts = BitmapFactory.Options().apply {
        inSampleSize = wallpaperSampleSize(bounds.outWidth, bounds.outHeight)
    }
    // Second pass: decode at the computed sample size.
    val bitmap = context.contentResolver.openInputStream(parsed)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, opts)
    } ?: return@runCatching null

    // Third pass: read EXIF orientation so landscape photos stored rotated display correctly.
    val orientation = context.contentResolver.openInputStream(parsed)?.use { stream ->
        ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    } ?: ExifInterface.ORIENTATION_NORMAL
    val degrees = when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90  -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }
    val rotated = if (degrees != 0f) {
        val matrix = Matrix().apply { postRotate(degrees) }
        Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            .also { if (it !== bitmap) bitmap.recycle() }
    } else {
        bitmap
    }
    rotated.asImageBitmap()
}.getOrNull()

/**
 * Largest power-of-two sample size that keeps the shorter decoded side ≥ 1 080 px,
 * matching a 1080p phone's shorter portrait dimension. A 12 MP photo (4 032 × 3 024)
 * decodes at 2×  →  2 016 × 1 512 (~12 MB); a 50 MP photo (8 064 × 6 048) decodes
 * at 4×  →  2 016 × 1 512 as well — a massive reduction from the raw bitmap sizes.
 */
internal fun wallpaperSampleSize(width: Int, height: Int): Int {
    val shorter = minOf(width, height)
    if (shorter <= 0) return 1
    var sample = 1
    while (shorter / (sample * 2) >= 1080) sample *= 2
    return sample
}


/**
 * A heavily softened copy of [source] (halved with filtering down to about a sixteenth, then drawn back up smooth) for the
 * "frost" glass colour; made off the main thread. Null while it is being made or when there is no photo.
 */
@Composable
fun rememberSoftenedWallpaper(source: ImageBitmap?): ImageBitmap? {
    val soft by produceState<ImageBitmap?>(initialValue = null, source) {
        value = if (source == null) null else withContext(Dispatchers.Default) { softenedWallpaper(source) }
    }
    return if (source == null) null else soft
}

internal fun softenedWallpaper(source: ImageBitmap): ImageBitmap? = runCatching {
    var bmp = source.asAndroidBitmap()
    val target = maxOf(bmp.width, bmp.height) / 16
    while (maxOf(bmp.width, bmp.height) / 2 >= maxOf(target, 24)) {
        bmp = android.graphics.Bitmap.createScaledBitmap(bmp, bmp.width / 2, bmp.height / 2, true)
    }
    bmp.asImageBitmap()
}.getOrNull()
