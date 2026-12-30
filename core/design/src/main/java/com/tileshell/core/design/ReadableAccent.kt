package com.tileshell.core.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * [accent] as text on [background]: the accent itself when it stands out enough, else mixed
 * towards [foreground] just far enough to (a lighter blue on black, a deeper yellow on white).
 */
fun readableAccent(accent: Color, background: Color, foreground: Color, minimum: Float = 7f): Color {
    for (step in 0..20) {
        val mixed = lerp(accent, foreground, step / 20f)
        if (contrastRatio(mixed, background) >= minimum) return mixed
    }
    return foreground
}
