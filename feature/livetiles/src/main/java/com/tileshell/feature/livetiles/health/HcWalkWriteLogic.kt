package com.tileshell.feature.livetiles.health

/** The id TileShell gives a walk in Health Connect, so saving it twice replaces instead of duplicating. */
fun hcClientId(startMs: Long): String = "tileshell-walk-$startMs"

/**
 * The route points Health Connect will accept for a session: inside its time span, in time order, and none when fewer
 * than two remain (a route of one point means nothing).
 */
fun routeForSession(points: List<RoutePoint>, startMs: Long, endMs: Long): List<RoutePoint> {
    val inside = points.filter { it.timeMs in startMs..endMs }.sortedBy { it.timeMs }
    return if (inside.size >= 2) inside else emptyList()
}

/** Whether a walk is worth sending: it has time and either some distance or some steps. */
fun walkWorthSending(w: Walk): Boolean = w.endMs > w.startMs && (w.meters > 0 || w.steps > 0)
