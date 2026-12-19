package com.tileshell.feature.start

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.tileshell.core.data.settings.HubBackground
import com.tileshell.core.data.settings.LauncherSettings
import com.tileshell.core.design.TileTint
import com.tileshell.core.design.Wallpapers
import com.tileshell.core.design.colorTokens
import com.tileshell.core.design.wallpaperBackground

/**
 * What a hub draws behind its content (personalize › hub background), for `LocalHubBackdrop`; null = plain, the theme's
 * flat colour. Used by Start and by the hub that has its own window (the music hub), so both look the same.
 *
 * [accent] is the colour tinted glass washes the wallpaper with, [wide] is a landscape window.
 */
@Composable
fun rememberHubBackdrop(
    settings: LauncherSettings,
    dark: Boolean,
    accent: Color,
    wide: Boolean = false,
): (@Composable BoxScope.() -> Unit)? {
    val wallpaper = Wallpapers.forId(settings.wallpaperId)
    // "blur wallpaper" = like the glance page: never the picture, only a gradient of its colours.
    val photo = settings.customWallpaperUri?.let { rememberWallpaperBitmap(it) }
    val palette = com.tileshell.feature.start.feed.rememberFeedPalette(photo, wallpaper, accent).first
    return remember(
        settings.hubBackground, settings.hubBlur, dark, accent, wallpaper, palette, settings.wallpaperId, settings.customWallpaperUri,
        settings.wallpaperAlignX, settings.wallpaperAlignY, settings.wallpaperZoom, wide,
    ) {
        val mode = settings.hubBackground
        val tokens = colorTokens(dark)
        val noWallpaper = settings.wallpaperId == Wallpapers.NONE_ID && settings.customWallpaperUri == null
        val body: @Composable BoxScope.() -> Unit = {
            Box(modifier = Modifier.fillMaxSize().background(tokens.bg))
            if (!noWallpaper && settings.hubBlur) {
                Box(modifier = Modifier.fillMaxSize().wallpaperBackground(palette, dark))
            } else if (!noWallpaper) {
                WallpaperBackground(
                    gradient = wallpaper,
                    customWallpaperUri = settings.customWallpaperUri,
                    blur = settings.hubBlur,
                    alignX = settings.wallpaperAlignX,
                    alignY = settings.wallpaperAlignY,
                    zoom = settings.wallpaperZoom,
                    dark = dark,
                    wide = wide,
                )
            }
            // A veil keeps the text readable over any wallpaper; glass adds the accent's wash and the sheen.
            val glass = mode == HubBackground.GLASS
            Box(modifier = Modifier.fillMaxSize().background(tokens.bg.copy(alpha = if (glass) 0.55f else if (dark) 0.62f else 0.66f)))
            if (glass) {
                Box(
                    modifier = Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            0f to accent.copy(alpha = if (dark) 0.42f else 0.38f),
                            0.55f to accent.copy(alpha = if (dark) 0.24f else 0.22f),
                            1f to Color.Transparent,
                        ),
                    ),
                )
                Box(modifier = Modifier.fillMaxSize().background(TileTint.sheen(dark)))
            }
        }
        if (mode == HubBackground.PLAIN) null else body
    }
}
