package com.tileshell.core.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * The original monoline icon family ported from design/.../launcher/icons.js —
 * thin geometric outline glyphs in the Windows-Phone visual language (not
 * Microsoft assets). Every glyph is a 24×24 stroke-only path, stroke width 1.6,
 * round caps/joins, matching the prototype's `.ico` styling.
 *
 * Icons are stroke-coloured black here and meant to be drawn with the Compose
 * `Icon` composable, which tints them to the current content colour (white on
 * accent tiles, foreground elsewhere).
 *
 * SVG primitives from the prototype (circle / rect / line / ellipse) are
 * converted to equivalent path data so the entire set flows through a single
 * `addPathNodes` builder.
 */
object TileIcons {

    /** All icons keyed by the prototype `ic` name. */
    val byName: Map<String, ImageVector> by lazy { build() }

    /** True when [name] has a real WP-style monoline icon (not the generic "app" fallback). */
    fun hasIcon(name: String?): Boolean = name != null && byName.containsKey(name)

    /** Icon for a name, falling back to the generic "app" glyph. */
    operator fun get(name: String?): ImageVector =
        byName[name] ?: byName.getValue("app")

    // ---- primitive → path-data helpers ----------------------------------

    private fun f(v: Double): String =
        if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()

    private fun line(x1: Double, y1: Double, x2: Double, y2: Double): String =
        "M${f(x1)} ${f(y1)}L${f(x2)} ${f(y2)}"

    private fun circle(cx: Double, cy: Double, r: Double): String =
        "M${f(cx - r)} ${f(cy)}" +
            "a${f(r)} ${f(r)} 0 1 0 ${f(2 * r)} 0" +
            "a${f(r)} ${f(r)} 0 1 0 ${f(-2 * r)} 0"

    private fun ellipse(cx: Double, cy: Double, rx: Double, ry: Double): String =
        "M${f(cx - rx)} ${f(cy)}" +
            "a${f(rx)} ${f(ry)} 0 1 0 ${f(2 * rx)} 0" +
            "a${f(rx)} ${f(ry)} 0 1 0 ${f(-2 * rx)} 0"

    private fun rect(x: Double, y: Double, w: Double, h: Double, r: Double = 0.0): String =
        if (r <= 0.0) {
            "M${f(x)} ${f(y)}h${f(w)}v${f(h)}h${f(-w)}z"
        } else {
            "M${f(x + r)} ${f(y)}" +
                "h${f(w - 2 * r)}" +
                "a${f(r)} ${f(r)} 0 0 1 ${f(r)} ${f(r)}" +
                "v${f(h - 2 * r)}" +
                "a${f(r)} ${f(r)} 0 0 1 ${f(-r)} ${f(r)}" +
                "h${f(-(w - 2 * r))}" +
                "a${f(r)} ${f(r)} 0 0 1 ${f(-r)} ${f(-r)}" +
                "v${f(-(h - 2 * r))}" +
                "a${f(r)} ${f(r)} 0 0 1 ${f(r)} ${f(-r)}z"
        }

    private val strokeColor = SolidColor(Color(0xFF101014))

    private const val HEART_PATH =
        "M12 20.5c-.3 0-.6-.1-.8-.3C7 16.7 3 13 3 9.2 3 6.3 5.2 4 8 4c1.7 0 3.2.8 4 2.1C12.8 4.8 14.3 4 16 4c2.8 0 5 2.3 5 5.2 0 3.8-4 7.5-8.2 11-.2.2-.5.3-.8.3z"

    /** Build an icon from one or more sub-paths, each optionally alpha-scaled. */
    private fun vector(name: String, vararg paths: Pair<String, Float>): ImageVector {
        val builder = ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        )
        for ((d, alpha) in paths) {
            builder.addPath(
                pathData = addPathNodes(d),
                fill = null,
                stroke = strokeColor,
                strokeAlpha = alpha,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        return builder.build()
    }

    private fun p(d: String): Pair<String, Float> = d to 1f

    private fun build(): Map<String, ImageVector> = buildMap {
        put("phone", vector("phone", p("M21 16.5v2.6a1.9 1.9 0 0 1-2.1 1.9 18.8 18.8 0 0 1-8.2-2.9 18.5 18.5 0 0 1-5.7-5.7A18.8 18.8 0 0 1 2.1 4.1 1.9 1.9 0 0 1 4 2h2.6a1.9 1.9 0 0 1 1.9 1.6c.12.9.34 1.8.66 2.66a1.9 1.9 0 0 1-.43 2L7.5 9.6a15 15 0 0 0 5.7 5.7l1.36-1.22a1.9 1.9 0 0 1 2-.43c.86.32 1.76.54 2.67.66A1.9 1.9 0 0 1 21 16.5z")))

        put("camera", vector("camera",
            p(rect(3.0, 6.5, 18.0, 13.5, 1.0)),
            p("M8.4 6.5l1.4-2.5h4.4l1.4 2.5"),
            p(circle(12.0, 13.2, 3.4)),
            p(circle(6.0, 9.6, 0.6)),
        ))

        put("maps", vector("maps",
            p("M12 21s7-6.5 7-11a7 7 0 1 0-14 0c0 4.5 7 11 7 11z"),
            p(circle(12.0, 10.0, 2.5)),
        ))

        put("store", vector("store",
            p("M5 8h14l-1 12H6L5 8z"),
            p("M9 8a3 3 0 0 1 6 0"),
        ))

        put("settings", vector("settings",
            p(circle(12.0, 12.0, 3.2)),
            p("M12 3v3M12 18v3M3 12h3M18 12h3M5.6 5.6l2.1 2.1M16.3 16.3l2.1 2.1M18.4 5.6l-2.1 2.1M7.7 16.3l-2.1 2.1"),
        ))

        put("lock", vector("lock",
            p(rect(5.0, 11.0, 14.0, 10.0, 2.0)),
            p("M8 11V7a4 4 0 0 1 8 0v4"),
            p(circle(12.0, 16.0, 1.3)),
        ))

        put("files", vector("files", p("M3 7a1 1 0 0 1 1-1h5l2 2h8a1 1 0 0 1 1 1v9a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V7z")))

        put("web", vector("web",
            p(circle(12.0, 12.0, 9.0)),
            p(ellipse(12.0, 12.0, 4.0, 9.0)),
            p(line(3.0, 12.0, 21.0, 12.0)),
        ))

        put("note", vector("note",
            p(rect(5.0, 3.0, 14.0, 18.0, 1.5)),
            p(line(8.0, 8.0, 16.0, 8.0)),
            p(line(8.0, 12.0, 16.0, 12.0)),
            p(line(8.0, 16.0, 13.0, 16.0)),
        ))

        put("bank", vector("bank",
            p("M4 9l8-5 8 5"),
            p(line(4.0, 9.0, 20.0, 9.0)),
            p(line(6.0, 9.0, 6.0, 18.0)),
            p(line(10.0, 9.0, 10.0, 18.0)),
            p(line(14.0, 9.0, 14.0, 18.0)),
            p(line(18.0, 9.0, 18.0, 18.0)),
            p(line(4.0, 18.0, 20.0, 18.0)),
        ))

        put("fitness", vector("fitness", p("M3 12h4l2-5 3 10 2-5h7")))

        put("pay", vector("pay",
            p(rect(3.0, 6.0, 18.0, 12.0, 1.5)),
            p(line(3.0, 10.0, 21.0, 10.0)),
        ))

        put("cast", vector("cast",
            p(rect(4.0, 5.0, 16.0, 12.0, 1.5)),
            p("M4 19a3 3 0 0 1 3 3M4 16a6 6 0 0 1 6 6"),
        ))

        put("mail", vector("mail",
            p(rect(3.0, 5.0, 18.0, 14.0, 1.5)),
            p("M3 7l9 6 9-6"),
        ))

        put("messages", vector("messages", p("M4 5h16a1 1 0 0 1 1 1v9a1 1 0 0 1-1 1H9l-4 4v-4H4a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1z")))

        // A rounder bubble + tail (distinct from "messages"'s squared-off one)
        // with a small handset squiggle inside — original monoline silhouette
        // evoking WhatsApp's own shape without reproducing its actual asset.
        put(
            "whatsapp",
            vector(
                "whatsapp",
                p(rect(3.5, 3.0, 17.0, 15.0, 7.5)),
                p("M9 18l-2 3.5 5-3.5"),
                p("M9.2 9.8c0 3.6 2.3 5.9 5.9 5.9"),
                p(circle(9.2, 9.8, 0.9)),
                p(circle(15.1, 15.7, 0.9)),
            ),
        )

        put("music", vector("music",
            p("M9 18V6l10-2v12"),
            p(circle(6.5, 18.0, 2.5)),
            p(circle(16.5, 16.0, 2.5)),
        ))

        // Media transport controls (S-followup: music live-tile play/prev/next).
        put("play", vector("play", p("M9 7l8 5-8 5z")))

        put("stop", vector("stop", p("M8 8h8v8H8z")))

        // An hourglass: a pinned timer set.
        put("timerset", vector("timerset",
            p(line(7.0, 4.0, 17.0, 4.0)),
            p(line(7.0, 20.0, 17.0, 20.0)),
            p("M7 4c0 5 5 5 5 8s-5 3-5 8"),
            p("M17 4c0 5-5 5-5 8s5 3 5 8"),
        ))

        put("pause", vector("pause",
            p(line(9.5, 7.0, 9.5, 17.0)),
            p(line(14.5, 7.0, 14.5, 17.0)),
        ))

        put("prev", vector("prev",
            p(line(8.0, 7.0, 8.0, 17.0)),
            p("M17 7l-7 5 7 5z"),
        ))

        put("next", vector("next",
            p("M7 7l7 5-7 5z"),
            p(line(16.0, 7.0, 16.0, 17.0)),
        ))

        // Not in the prototype's icons.js (shuffle has no WP hub equivalent
        // there) — hand-authored in the same monoline stroke style, the
        // well-known crossed-arrows shuffle shape.
        put("shuffle", vector("shuffle",
            p("M17 3h4v4"),
            p(line(3.0, 21.0, 21.0, 3.0)),
            p("M21 17v4h-4"),
            p(line(14.0, 14.0, 21.0, 21.0)),
            p(line(3.0, 3.0, 9.0, 9.0)),
        ))

        put("photos", vector("photos",
            p(rect(3.0, 5.0, 18.0, 14.0, 1.5)),
            p(circle(8.0, 10.0, 1.6)),
            p("M3 17l5-4 4 3 4-4 5 5"),
        ))

        put("people", vector("people",
            p(circle(9.0, 8.0, 3.0)),
            p("M3 20a6 6 0 0 1 12 0"),
            p("M16 6a3 3 0 0 1 0 6M15 14a6 6 0 0 1 6 6"),
        ))

        put("clock", vector("clock",
            p(circle(12.0, 12.0, 9.0)),
            p("M12 7v5l3 2"),
        ))

        put("weather", vector("weather",
            p(circle(8.0, 9.0, 3.2)),
            p("M6.5 18h10.5a3.2 3.2 0 0 0 0-6.4 4.8 4.8 0 0 0-9.2-1"),
        ))

        // Sun half-disc above a horizon line, an arrow through the middle
        // showing which way it's moving — up (rising) or down (setting).
        // Rays are identical between the two; only the arrow direction
        // (and its position relative to the sun) differs.
        put("sunrise", vector("sunrise",
            p("M7 18a5 5 0 0 1 10 0"),
            p(line(2.0, 18.0, 22.0, 18.0)),
            p(line(12.0, 6.0, 12.0, 2.0)),
            p("M8.5 9l3.5-3.5 3.5 3.5"),
            p(line(5.0, 18.0, 3.0, 16.0)),
            p(line(19.0, 18.0, 21.0, 16.0)),
        ))

        put("sunset", vector("sunset",
            p("M7 18a5 5 0 0 1 10 0"),
            p(line(2.0, 18.0, 22.0, 18.0)),
            p(line(12.0, 2.0, 12.0, 6.0)),
            p("M8.5 4.5l3.5 3.5 3.5-3.5"),
            p(line(5.0, 18.0, 3.0, 16.0)),
            p(line(19.0, 18.0, 21.0, 16.0)),
        ))

        // The sunrise/sunset pair's lunar twins (Panchang tile): the "moon"
        // crescent shrunk to sit on the same horizon line, with the arrow
        // moved above it (the crescent is taller than the sun's half-disc).
        put("moonrise", vector("moonrise",
            p("M13.35 8.9a4.05 4.05 0 1 0 2.7 6.75 3.15 3.15 0 0 1-2.7-6.75z"),
            p(line(2.0, 18.0, 22.0, 18.0)),
            p(line(12.0, 7.0, 12.0, 2.0)),
            p("M9.5 4.5l2.5-2.5 2.5 2.5"),
        ))

        put("moonset", vector("moonset",
            p("M13.35 8.9a4.05 4.05 0 1 0 2.7 6.75 3.15 3.15 0 0 1-2.7-6.75z"),
            p(line(2.0, 18.0, 22.0, 18.0)),
            p(line(12.0, 2.0, 12.0, 7.0)),
            p("M9.5 4.5l2.5 2.5 2.5-2.5"),
        ))

        put("calendar", vector("calendar",
            p(rect(3.0, 5.0, 18.0, 16.0, 1.5)),
            p(line(3.0, 9.0, 21.0, 9.0)),
            p(line(8.0, 3.0, 8.0, 6.0)),
            p(line(16.0, 3.0, 16.0, 6.0)),
        ))

        put("battery", vector("battery",
            p(rect(3.0, 8.0, 16.0, 9.0, 1.0)),
            p(line(21.0, 11.0, 21.0, 14.0)),
        ))

        put("search", vector("search",
            p(circle(11.0, 11.0, 6.0)),
            p(line(15.5, 15.5, 20.0, 20.0)),
        ))

        put("pin", vector("pin",
            p(circle(12.0, 9.0, 4.0)),
            p(line(12.0, 13.0, 12.0, 21.0)),
        ))

        put("unpin", vector("unpin",
            p(circle(12.0, 9.0, 4.0)),
            p(line(12.0, 13.0, 12.0, 21.0)),
            p(line(4.0, 4.0, 20.0, 20.0)),
        ))

        put("close", vector("close",
            p(line(6.0, 6.0, 18.0, 18.0)),
            p(line(18.0, 6.0, 6.0, 18.0)),
        ))

        put("check", vector("check", p("M5 12l5 5 9-11")))

        // Simple pencil silhouette outline — the "enter edit mode" toggle for
        // Quick Panel / glance-page tile resizing (see QuickPanelOverlay.kt,
        // feed/WidgetSlot.kt).
        put("edit", vector("edit",
            p("M4 20l1-4L15 6l3 3L8 19l-4 1z"),
            p(line(13.0, 8.0, 16.0, 11.0)),
        ))

        put("chevron", vector("chevron", p("M9 6l6 6-6 6")))

        put("back", vector("back", p("M15 6l-6 6 6 6")))

        // Three filled dots (real Windows Phone's own "all apps" glyph) —
        // used for "open app list" instead of a directional chevron now that
        // arrows are already doing double duty for page swipe/reorder.
        // Filled, not stroked like every other glyph here, so it needs its
        // own small builder rather than the shared `vector()` helper.
        put("more", ImageVector.Builder(
            name = "more",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            listOf(6.0, 12.0, 18.0).forEach { cx ->
                addPath(pathData = addPathNodes(circle(cx, 12.0, 1.7)), fill = strokeColor, stroke = null)
            }
        }.build())

        put("share", vector("share",
            p(circle(18.0, 5.0, 2.5)),
            p(circle(6.0, 12.0, 2.5)),
            p(circle(18.0, 19.0, 2.5)),
            p(line(8.2, 10.8, 15.8, 6.2)),
            p(line(8.2, 13.2, 15.8, 17.8)),
        ))

        put("plus", vector("plus",
            p(line(12.0, 5.0, 12.0, 19.0)),
            p(line(5.0, 12.0, 19.0, 12.0)),
        ))

        put("minus", vector("minus", p(line(5.0, 12.0, 19.0, 12.0))))

        // A question mark in a circle, for "how to" / guide buttons.
        put("help", vector("help",
            p(circle(12.0, 12.0, 9.0)),
            p("M9.6 9.4a2.5 2.5 0 0 1 4.9.7c0 1.7-2.5 2.2-2.5 3.9"),
            p(circle(12.0, 17.0, 0.6)),
        ))

        // Drag handle for reorderable lists: two columns of three dots.
        put("keyboard", vector("keyboard",
            p(rect(2.0, 6.0, 20.0, 12.0, 1.5)),
            p(line(6.0, 10.0, 7.0, 10.0)), p(line(11.5, 10.0, 12.5, 10.0)), p(line(17.0, 10.0, 18.0, 10.0)),
            p(line(7.0, 14.0, 17.0, 14.0)),
        ))

        put("eyeoff", vector("eyeoff",
            p("M2 12s4-6 10-6 10 6 10 6-4 6-10 6S2 12 2 12z"),
            p(circle(12.0, 12.0, 2.5)),
            p(line(4.0, 20.0, 20.0, 4.0)),
        ))

        put("grip", vector("grip",
            p(circle(9.0, 6.0, 1.0)), p(circle(15.0, 6.0, 1.0)),
            p(circle(9.0, 12.0, 1.0)), p(circle(15.0, 12.0, 1.0)),
            p(circle(9.0, 18.0, 1.0)), p(circle(15.0, 18.0, 1.0)),
        ))

        // Not in the prototype's icons.js (no favoriting concept there) —
        // hand-authored for the music hub's podcast/radio favorite toggle.
        // Solid, not stroked like the rest of the set (user-requested) — so,
        // like "more", it has its own builder rather than `vector()`.
        // Favorited vs. not is carried by the tint alone (accent vs. dim).
        put("heart", ImageVector.Builder(
            name = "heart",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(
                pathData = addPathNodes(HEART_PATH),
                fill = strokeColor,
                stroke = strokeColor,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }.build())

        put("palette", vector("palette",
            p("M12 3a9 9 0 1 0 0 18c1.5 0 2-1 2-2 0-1.5 1-2 2-2h2a3 3 0 0 0 3-3c0-5-4-9-9-9z"),
            p(circle(7.5, 11.0, 1.0)),
            p(circle(11.0, 7.5, 1.0)),
            p(circle(15.0, 8.5, 1.0)),
        ))

        put("image", vector("image",
            p(rect(3.0, 5.0, 18.0, 14.0, 1.5)),
            p(circle(8.0, 10.0, 1.6)),
            p("M3 17l5-4 4 3 4-4 5 5"),
        ))

        put("contacts", vector("contacts",
            p(circle(12.0, 8.0, 3.5)),
            p("M5 20a7 7 0 0 1 14 0"),
        ))

        put("alarm", vector("alarm",
            p(circle(12.0, 13.0, 7.0)),
            p("M12 10v3l2 2"),
            p("M5 4L2 7M19 4l3 3"),
        ))

        put("calc", vector("calc",
            p(rect(5.0, 3.0, 14.0, 18.0, 1.5)),
            p(line(5.0, 9.0, 19.0, 9.0)),
            p(line(9.0, 13.0, 9.0, 13.0)),
            p(line(13.0, 13.0, 13.0, 13.0)),
            p(line(9.0, 17.0, 9.0, 17.0)),
            p(line(13.0, 17.0, 13.0, 17.0)),
        ))

        put("game", vector("game",
            p(rect(3.0, 8.0, 18.0, 9.0, 4.5)),
            p(line(8.0, 11.0, 8.0, 14.0)),
            p(line(6.5, 12.5, 9.5, 12.5)),
            p(circle(16.0, 12.0, 1.0)),
            p(circle(18.0, 14.0, 1.0)),
        ))

        put("video", vector("video",
            p(rect(3.0, 6.0, 13.0, 12.0, 1.5)),
            p("M16 10l5-3v10l-5-3z"),
        ))

        put("podcast", vector("podcast",
            p(circle(12.0, 9.0, 4.0)),
            p("M8 20a4 4 0 0 1 8 0"),
            p(line(12.0, 13.0, 12.0, 16.0)),
        ))

        put("health", vector("health", p("M12 20s-7-4.5-7-9.5A3.5 3.5 0 0 1 12 7a3.5 3.5 0 0 1 7 3.5C19 15.5 12 20 12 20z")))

        put("wallet", vector("wallet",
            p(rect(3.0, 6.0, 18.0, 13.0, 2.0)),
            p("M16 12h3"),
            p("M3 9h13a2 2 0 0 1 2 2"),
        ))
        // The money hub's tile: the wallet shape.
        put("money", vector("money",
            p(rect(3.0, 6.0, 18.0, 13.0, 2.0)),
            p("M16 12h3"),
            p("M3 9h13a2 2 0 0 1 2 2"),
        ))

        put("cloud", vector("cloud", p("M6.5 18h10.5a3.5 3.5 0 0 0 0-7 5 5 0 0 0-9.7-1.2A3.5 3.5 0 0 0 6.5 18z")))

        put("doc", vector("doc",
            p("M6 3h8l4 4v14H6z"),
            p("M14 3v4h4"),
        ))

        put("mic", vector("mic",
            p(rect(9.0, 3.0, 6.0, 11.0, 3.0)),
            p("M6 11a6 6 0 0 0 12 0"),
            p(line(12.0, 17.0, 12.0, 21.0)),
        ))

        put("app", vector("app",
            p(rect(4.0, 4.0, 7.0, 7.0)),
            p(rect(13.0, 4.0, 7.0, 7.0)),
            p(rect(4.0, 13.0, 7.0, 7.0)),
            p(rect(13.0, 13.0, 7.0, 7.0)),
        ))

        put("home", vector("home",
            p("M3 11l9-8 9 8"),
            p("M6 10v10h12V10"),
        ))

        put("recents", vector("recents", p(rect(5.0, 5.0, 14.0, 14.0, 2.0))))

        put("folder", vector("folder", p("M3 7a1 1 0 0 1 1-1h5l2 2h8a1 1 0 0 1 1 1v9a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V7z")))

        // Two overlapping rounded squares — a widget stack's own icon
        // (distinct from "folder"), used by the "show as stack"/"show as
        // folder" toggle in the tile colour sheet.
        put("stack", vector("stack",
            p(rect(4.0, 4.0, 13.0, 13.0, 2.0)),
            p(rect(7.0, 7.0, 13.0, 13.0, 2.0)),
        ))

        put("blur", vector("blur",
            circle(12.0, 12.0, 3.0) to 1f,
            circle(12.0, 12.0, 7.0) to 0.5f,
        ))

        // Quick panel (S-followup: two-finger swipe-up chip grid + volume sliders).
        put("wifi", vector("wifi",
            p("M4.5 9.5a12 12 0 0 1 15 0"),
            p("M7.5 13a8 8 0 0 1 9 0"),
            p("M10.5 16.5a4 4 0 0 1 3 0"),
            p(circle(12.0, 19.5, 0.6)),
        ))

        // Cellular signal — four ascending bars, bottom-aligned (quick panel header status row).
        put("cellular", vector("cellular",
            p(rect(3.0, 16.0, 3.0, 4.0)),
            p(rect(8.0, 12.0, 3.0, 8.0)),
            p(rect(13.0, 8.0, 3.0, 12.0)),
            p(rect(18.0, 4.0, 3.0, 16.0)),
        ))

        put("bluetooth", vector("bluetooth",
            p(line(12.0, 4.0, 12.0, 20.0)),
            p("M12 4l5 4-5 4 5 4-5 4"),
        ))

        put("flashlight", vector("flashlight",
            p("M8 2h8l-1 5H9z"),
            p(rect(8.0, 8.0, 8.0, 12.0, 1.5)),
            p(line(12.0, 11.0, 12.0, 17.0)),
        ))

        put("dnd", vector("dnd", p("M15 3a9 9 0 1 0 6 15 7 7 0 0 1-6-15z")))

        // Same crescent shape as "dnd" but under its own semantic key — the
        // personalize theme selector's "dark" tile shouldn't borrow the DND
        // toggle's identity even though the glyph is identical.
        put("moon", vector("moon", p("M15 3a9 9 0 1 0 6 15 7 7 0 0 1-6-15z")))

        // "auto" theme: a circle bisected by a vertical line — the classic
        // half-dark/half-light "auto brightness" glyph shape.
        put("auto", vector("auto", p(circle(12.0, 12.0, 9.0)), p(line(12.0, 3.0, 12.0, 21.0))))

        put("airplane", vector("airplane", p("M3 12l18-8-8 18-2-8z")))

        put("volume", vector("volume",
            p("M4 10v4h4l5 4V6l-5 4z"),
            p("M15 9a4 4 0 0 1 0 6"),
            p("M17.5 7a8 8 0 0 1 0 10"),
        ))

        put("volume-mute", vector("volume-mute",
            p("M4 10v4h4l5 4V6l-5 4z"),
            p(line(15.0, 9.0, 19.5, 15.0)),
            p(line(19.5, 9.0, 15.0, 15.0)),
        ))

        put("bell", vector("bell",
            p("M6 17h12l-1.5-2V11a4.5 4.5 0 0 0-9 0v4z"),
            p("M10 19a2 2 0 0 0 4 0"),
        ))

        put("bell-mute", vector("bell-mute",
            p("M6 17h12l-1.5-2V11a4.5 4.5 0 0 0-9 0v4z"),
            p("M10 19a2 2 0 0 0 4 0"),
            p(line(4.0, 5.0, 20.0, 19.0)),
        ))

        put("panel", vector("panel",
            p(line(4.0, 8.0, 20.0, 8.0)),
            p(circle(9.0, 8.0, 1.8)),
            p(line(4.0, 16.0, 20.0, 16.0)),
            p(circle(15.0, 16.0, 1.8)),
        ))

        put("rotate", vector("rotate",
            p("M4 12a8 8 0 0 1 8-8c2 0 4 1 5.5 2.5"),
            p("M20 6v4h-4"),
        ))

        // Same circular-arrow shape as "rotate" (Quick Panel's rotation-lock
        // glyph) — a distinct key since this one means "refresh"/"reload",
        // not rotation, even though the two read identically as a glyph.
        put("refresh", vector("refresh",
            p("M4 12a8 8 0 0 1 8-8c2 0 4 1 5.5 2.5"),
            p("M20 6v4h-4"),
            p("M20 12a8 8 0 0 1-8 8c-2 0-4-1-5.5-2.5"),
            p("M4 18v-4h4"),
        ))

        // Home settings: three sliders with their knobs (customise), distinct from the sun-like "settings" glyph.
        put("sliders", vector("sliders",
            p("M4 7h9M17 7h3M4 12h3M11 12h9M4 17h11M19 17h1"),
            p(circle(15.0, 7.0, 2.0)),
            p(circle(9.0, 12.0, 2.0)),
            p(circle(17.0, 17.0, 2.0)),
        ))

        // Quick settings: two switches, one on and one off.
        put("toggles", vector("toggles",
            p(rect(2.0, 5.0, 20.0, 6.0, 3.0)),
            p(circle(17.0, 8.0, 1.6)),
            p(rect(2.0, 13.0, 20.0, 6.0, 3.0)),
            p(circle(7.0, 16.0, 1.6)),
        ))

        put("brightness", vector("brightness",
            p(circle(12.0, 12.0, 4.0)),
            p("M12 2v3M12 19v3M4.2 4.2l2.1 2.1M17.7 17.7l2.1 2.1M2 12h3M19 12h3M4.2 19.8l2.1-2.1M17.7 6.3l2.1-2.1"),
        ))

        // A disc with an S-curved terminator, not the plain "moon"/"dnd" crescent —
        // that shape is already claimed by the theme selector's "dark" tile, and a
        // phase widget's whole point is showing a *specific* phase, not just "night."
        put("moonphase", vector("moonphase",
            p(circle(12.0, 12.0, 9.0)),
            p("M12 3a9 9 0 0 0 0 18a5 5 0 0 1 0-18z"),
        ))

        // Two uneven stacked rectangles — deliberately distinct from "app"'s uniform
        // 2x2 grid, since this glyph means "widgets" (mixed tile sizes), not "apps."
        put("widgets", vector("widgets",
            p(rect(4.0, 4.0, 9.0, 9.0, 1.0)),
            p(rect(10.5, 11.0, 9.5, 9.0, 1.0)),
        ))

        // A two-row checklist: a checked box + line, an unchecked box + line.
        put("tasks", vector("tasks",
            p(rect(4.0, 5.0, 5.0, 5.0, 1.0)),
            p("M5.3 7.5l.9.9 1.7-1.9"),
            p(line(12.0, 7.5, 20.0, 7.5)),
            p(rect(4.0, 14.0, 5.0, 5.0, 1.0)),
            p(line(12.0, 16.5, 20.0, 16.5)),
        ))

        // Same glyph as "note" (a plain note page), under its own key — "note"
        // is reserved for the dead `DefaultLayout` app-pin placeholder for a
        // real (not-yet-resolvable) third-party notes app, so the in-app
        // notepad widget uses a distinct identity even though it looks the
        // same, and never collides if that placeholder is ever wired up.
        put("notepad", vector("notepad",
            p(rect(5.0, 3.0, 14.0, 18.0, 1.5)),
            p(line(8.0, 8.0, 16.0, 8.0)),
            p(line(8.0, 12.0, 16.0, 12.0)),
            p(line(8.0, 16.0, 13.0, 16.0)),
        ))

        // A page with a folded top-right corner — the classic sticky-note
        // silhouette, distinct from "notepad"'s plain ruled page (that one's a
        // list of many notes; this one is always exactly one).
        put("stickynote", vector("stickynote",
            p("M5 4h11l4 4v12a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1z"),
            p("M16 4v4h4"),
        ))

        // A down-arrow into a tray — "save a copy" (export to device/Drive via
        // the system file picker), distinct from "cloud"'s outline-only glyph.
        put("download", vector("download",
            p(line(12.0, 3.0, 12.0, 14.0)),
            p("M7.5 9.5L12 14l4.5-4.5"),
            p("M4 17v2a1 1 0 0 0 1 1h14a1 1 0 0 0 1-1v-2"),
        ))

        // A pennant flag on a pole — "counting down to an event," distinct
        // from "calendar"'s grid glyph.
        put("countdown", vector("countdown",
            p(line(6.0, 3.0, 6.0, 21.0)),
            p("M6 4h11l-3 3.2 3 3.2H6z"),
        ))

        // Two footprints, offset diagonally as if mid-stride.
        put("steps", vector("steps",
            p(ellipse(8.0, 16.0, 2.6, 4.2)),
            p(ellipse(16.0, 8.0, 2.6, 4.2)),
        ))

        // A ball: a circle with two curved seam lines, generic across sports
        // rather than any one game's own equipment.
        put("sports", vector("sports",
            p(circle(12.0, 12.0, 9.0)),
            p("M4 8c4 3 12 3 16 0"),
            p("M4 16c4-3 12-3 16 0"),
        ))

        // An upward trend line with an arrowhead — a stock ticker's price
        // line, not a bar/candlestick chart, to stay monoline like the rest
        // of the family.
        put("stock", vector("stock",
            p("M4 16l5-5 4 4 7-8"),
            p("M14 7h6v6"),
        ))

        // A stopwatch: a ring, a hand and the crown on top; the clock hub (the
        // plain "clock" glyph is the clock tile's own).
        put("clockhub", vector("clockhub",
            p(circle(12.0, 13.5, 7.5)),
            p("M12 13.5V9.5"),
            p("M9.5 3h5"),
            p("M12 3v3"),
        ))

        // A heart: the health hub.
        put("healthhub", vector("healthhub",
            p("M12 20s-7-4.6-7-10a4 4 0 0 1 7-2.6A4 4 0 0 1 19 10c0 5.4-7 10-7 10z"),
        ))

        // A shopping bag with a handle: the shopping hub.
        put("shophub", vector("shophub",
            p("M5 8h14l-1 12H6z"),
            p("M9 8V6a3 3 0 0 1 6 0v2"),
        ))

        // A screen with a play triangle on a stand: the music + videos apps tile.
        put("mediaapps", vector("mediaapps",
            p("M4 5h16v11H4z"),
            p("M10 8.5l4.5 2.5-4.5 2.5z"),
            p("M8 19h8"),
        ))

        // A folded newspaper: the news hub.
        put("newshub", vector("newshub",
            p("M4 5h13v13a1 1 0 0 0 1 1H6a2 2 0 0 1-2-2z"),
            p("M17 9h3v8a2 2 0 0 1-2 2"),
            p("M7 9h7"),
            p("M7 12h7"),
            p("M7 15h4"),
        ))

        // Three bars on a baseline: the markets hub, distinct from "stock"'s
        // single trend line.
        put("markets", vector("markets",
            p("M4 20h16"),
            p("M7 20v-6"),
            p("M12 20V8"),
            p("M17 20v-9"),
        ))

        // A trophy: the sports hub, distinct from "sports"' ball (one team).
        put("sportshub", vector("sportshub",
            p("M8 4h8v5a4 4 0 0 1-8 0z"),
            p("M8 6H5a3 3 0 0 0 3 4"),
            p("M16 6h3a3 3 0 0 1-3 4"),
            p("M12 13v4"),
            p("M8 20h8"),
        ))

        // A coin: an outer disc rim + a smaller inner ring, distinct from
        // "stock"'s trend-line glyph — generic across metals/energy/currency
        // rather than any one commodity's own symbol.
        put("commodity", vector("commodity",
            p(circle(12.0, 12.0, 9.0)),
            p(circle(12.0, 12.0, 4.0)),
        ))

        // "calendar"'s grid body with a small crescent in place of a date
        // number — a date shown in another (often lunar) calendar system,
        // distinct from the plain grid-only "calendar" glyph.
        put("calsys", vector("calsys",
            p(rect(3.0, 5.0, 18.0, 16.0, 1.5)),
            p(line(3.0, 9.0, 21.0, 9.0)),
            p(line(8.0, 3.0, 8.0, 6.0)),
            p(line(16.0, 3.0, 16.0, 6.0)),
            p("M14.5 12.2a3.1 3.1 0 0 0 0 6a3.6 3.6 0 0 1 0-6z"),
        ))

        // Productivity hub tile: a briefcase.
        put("productivity", vector("productivity",
            p(rect(3.0, 7.5, 18.0, 12.5, 1.5)),
            p("M9 7.5V5.5a1.5 1.5 0 0 1 1.5-1.5h3A1.5 1.5 0 0 1 15 5.5v2"),
            p(line(3.0, 13.0, 21.0, 13.0)),
        ))
    }
}
