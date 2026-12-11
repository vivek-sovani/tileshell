package com.tileshell.core.design

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect

/**
 * Screen areas (in root coordinates) where Start's page-swipe pager must not take horizontal
 * drags, because the content there swipes sideways itself (the app list's category pivot).
 * The pager sees every touch first, so without this a sideways drag over such content moves
 * the pager and the content never gets it. Not snapshot state: it is only read when a touch
 * goes down.
 */
class GestureVetoZones {
    private val zones = HashMap<String, Rect>()

    fun set(id: String, rect: Rect?) {
        if (rect == null) zones.remove(id) else zones[id] = rect
    }

    fun contains(rootPoint: Offset): Boolean = zones.values.any { it.contains(rootPoint) }
}

val LocalGestureVeto = staticCompositionLocalOf<GestureVetoZones?> { null }
