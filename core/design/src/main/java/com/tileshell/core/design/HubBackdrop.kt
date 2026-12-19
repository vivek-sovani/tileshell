package com.tileshell.core.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color

/**
 * The picture behind a hub (personalize › hub background: wallpaper or tinted glass), drawn by [SheetStage] under a
 * hub's content. Null = plain, the theme's flat colour, which each hub paints itself ([hubBackground]).
 */
val LocalHubBackdrop = staticCompositionLocalOf<(@androidx.compose.runtime.Composable BoxScope.() -> Unit)?> { null }

/** A hub's own background: the flat [color] when no backdrop is on, nothing when [SheetStage] draws one beneath. */
fun Modifier.hubBackground(color: Color): Modifier = composed {
    if (LocalHubBackdrop.current != null) Modifier else Modifier.background(color)
}
