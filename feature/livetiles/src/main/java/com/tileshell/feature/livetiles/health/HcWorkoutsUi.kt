package com.tileshell.feature.livetiles.health

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tileshell.core.design.ColorTokens
import com.tileshell.core.design.HubFilter
import com.tileshell.feature.livetiles.Units
import kotlinx.coroutines.CoroutineScope
import java.util.Locale

/** Walks and runs other apps wrote into Health Connect, listed under the phone's own walks on the walk page. */
internal fun LazyListScope.hcWorkoutsSection(
    info: HcWorkouts,
    filter: HcWorkoutFilter,
    onFilter: (HcWorkoutFilter) -> Unit,
    tokens: ColorTokens,
    accent: Color,
    onOpen: (HcWorkout) -> Unit,
) {
    item(key = "hc-caption") { Caption("FROM HEALTH CONNECT", tokens, Modifier.padding(top = 22.dp, bottom = 6.dp)) }
    item(key = "hc-filters") {
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.padding(bottom = 4.dp)) {
            HcWorkoutFilter.entries.forEach { f -> HubFilter(f.label, filter == f, tokens, accent) { onFilter(f) } }
        }
    }
    val shown = filterWorkouts(info.workouts, filter)
    if (shown.isEmpty()) {
        item(key = "hc-none") {
            Text(
                if (info.workouts.isEmpty()) "no walks or runs from other apps in the last 30 days" else "none of this kind",
                color = tokens.fgDim, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp),
            )
        }
        return
    }
    shown.forEach { w ->
        item(key = "hc-${w.id}") {
            Column(modifier = Modifier.fillMaxWidth().clickable { onOpen(w) }) {
                Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(tokens.sheetLine))
                Row(modifier = Modifier.padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${w.title} · ${walkWhenLabel(w.startMs)}", color = tokens.fg, fontSize = 15.sp, fontWeight = FontWeight.Light)
                        Text("${spokenDuration(w.durationMs)} · from ${w.source}", color = tokens.fgDim, fontSize = 13.sp)
                    }
                    Text("›", color = accent, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
internal fun HcWorkoutDetailPage(
    w: HcWorkout,
    info: HcWorkouts,
    settings: HealthSettings,
    tokens: ColorTokens,
    accent: Color,
    onBack: () -> Unit,
    onRefresh: (CoroutineScope) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var detail by remember(w.id) { mutableStateOf<HcWorkoutDetail?>(null) }
    var reload by remember(w.id) { mutableStateOf(0) }
    LaunchedEffect(w.id, reload) { detail = HealthConnectWorkouts.detail(context, w, HealthConnectWorkouts.list(context)) }
    // A route is shared one workout at a time: Health Connect shows its own consent screen for this session.
    val ask = rememberLauncherForActivityResult(androidx.health.connect.client.contracts.ExerciseRouteRequestContract()) {
        reload++
    }
    val d = detail
    val imperial = Units.isImperial
    val interval = if (imperial) 1609.344 else 1000.0
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 4.dp)) {
        item(key = "back") { Text("‹ walk", color = accent, fontSize = 15.sp, modifier = Modifier.clickable(onClick = onBack).padding(vertical = 8.dp)) }
        item(key = "head") {
            Column {
                Caption("${w.title} · ${walkWhenLabel(w.startMs)}".uppercase(), tokens)
                Text(d?.distanceM?.let { Units.distance(it / 1000.0) } ?: if (d == null) "…" else "—", color = tokens.fg, fontSize = 56.sp, fontWeight = FontWeight.ExtraLight)
                Text("${clockDuration(w.durationMs)} · from ${w.source}", color = tokens.fgDim, fontSize = 14.sp)
            }
        }
        if (d == null) return@LazyColumn
        item(key = "route") {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
                Caption("ROUTE", tokens)
                when (d.routeState) {
                    RouteState.SHOWN -> {
                        val pts = remember(d.route) { d.route.map { RoutePoint(it.lat, it.lon, it.timeMs) } }
                        var full by remember { mutableStateOf(false) }
                        if (full) RouteMapFullScreen(pts, interval, settings.mapTiles, accent, tokens) { full = false }
                        RouteMap(
                            pts, interval, settings.mapTiles, accent, tokens.sheetLine.copy(alpha = 0.25f),
                            Modifier.fillMaxWidth().padding(top = 8.dp).height(260.dp).clipToBounds().clickable { full = true },
                        )
                        Text(
                            "read from Health Connect just now and not kept. tap the map for full screen.${if (settings.mapTiles) " map © OpenStreetMap contributors." else ""}",
                            color = tokens.fgDim, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    RouteState.NEEDS_ACCESS -> {
                        Text("this workout has a route. Health Connect asks you to share it for this workout; tileshell reads it only while this page is open and never saves it.", color = tokens.fgDim, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp, bottom = 8.dp))
                        FlatButton("share this route", false, accent, tokens, Modifier.fillMaxWidth()) { ask.launch(w.id) }
                    }
                    RouteState.UNREADABLE -> Text("the route could not be read${if (d.routeInfo.isNotEmpty()) ": ${d.routeInfo}" else ""}", color = tokens.fgDim, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                    RouteState.NONE -> Text("this workout has no route${if (d.routeInfo.isNotEmpty()) ": ${d.routeInfo}" else ""}", color = tokens.fgDim, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
        item(key = "gap") { Box(modifier = Modifier.height(12.dp)) }
        val km = (d.distanceM ?: 0.0) / 1000.0
        val kcal = workoutKcal(d.sourceKcal) { walkKcal(w.durationMs, km, d.ascentM, settings.weightKg) }
        rows(
            buildList {
                add("duration" to clockDuration(w.durationMs))
                d.avgMps?.let { m ->
                    add("average speed" to speedText(m, imperial))
                    paceFromMps(m, imperial)?.let { add("average pace" to it) }
                }
                d.maxMps?.let { add("top speed" to speedText(it, imperial)) }
                d.avgHr?.let { add("heart rate" to "avg $it · ${d.minHr ?: "—"}–${d.maxHr ?: "—"} bpm") }
                if (kcal.first > 0) add((if (kcal.second) "calories (estimate)" else "calories") to "${kcal.first} kcal")
                if (d.ascentM > 0) add("elevation gain" to Units.elevation(d.ascentM))
                add("started" to clockLabel(w.startMs))
                add("ended" to clockLabel(w.endMs))
            },
            tokens,
        )
        val times = splitDurations(d.cumulative, interval)
        if (times.isEmpty()) {
            item(key = "splits-none") {
                Text("no ${if (imperial) "mile" else "kilometre"} times: ${w.source} saved no fine distance, speed or route for this workout.", color = tokens.fgDim, fontSize = 11.sp, modifier = Modifier.padding(top = 14.dp))
            }
        }
        if (times.isNotEmpty()) {
            item(key = "splits") { Caption(if (imperial) "MILE TIMES" else "KILOMETRE TIMES", tokens, Modifier.padding(top = 18.dp, bottom = 4.dp)) }
            item(key = "split-bars") {
                val fastest = times.min()
                val slowest = times.max()
                Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    times.forEachIndexed { i, t ->
                        val frac = (t.toFloat() / slowest).coerceIn(0.15f, 1f)
                        val best = times.size > 1 && t == fastest
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${i + 1}", color = tokens.fgDim, fontSize = 12.sp, modifier = Modifier.width(22.dp))
                            Box(modifier = Modifier.weight(1f).height(20.dp).background(tokens.sheetLine.copy(alpha = 0.3f))) {
                                Box(modifier = Modifier.fillMaxWidth(frac).height(20.dp).background(if (best) Green else accent.copy(alpha = 0.7f)))
                            }
                            Text(clockDuration(t), color = tokens.fg, fontSize = 13.sp, textAlign = TextAlign.End, modifier = Modifier.width(52.dp))
                        }
                    }
                    Text("longer bar = slower ${if (imperial) "mile" else "kilometre"}${if (times.size > 1) ", green is the fastest" else ""}.", color = tokens.fgDim, fontSize = 11.sp)
                }
            }
        }
        val series = workoutSeries(d, w, imperial)
        if (series.isNotEmpty()) {
            item(key = "chart") {
                var on by remember(w.id) { mutableStateOf(series.map { it.name }.toSet()) }
                Column(modifier = Modifier.fillMaxWidth().padding(top = 18.dp)) {
                    Caption("OVER THE WORKOUT", tokens)
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(top = 8.dp)) {
                        series.forEach { sr ->
                            val active = sr.name in on
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable { on = if (active) on - sr.name else on + sr.name }.padding(vertical = 4.dp),
                            ) {
                                Box(modifier = Modifier.width(10.dp).height(10.dp).background(if (active) sr.color else sr.color.copy(alpha = 0.25f)))
                                Text(sr.name, color = if (active) tokens.fg else tokens.fgDim, fontSize = 13.sp, modifier = Modifier.padding(start = 5.dp))
                            }
                        }
                    }
                    Canvas(modifier = Modifier.fillMaxWidth().height(150.dp).padding(top = 8.dp).background(tokens.sheetLine.copy(alpha = 0.12f))) {
                        for (g in 1..3) drawLine(tokens.sheetLine.copy(alpha = 0.4f), Offset(0f, size.height * g / 4), Offset(size.width, size.height * g / 4), 1f)
                        series.filter { it.name in on }.forEach { sr ->
                            val lo = sr.values.filterNotNull().min()
                            val hi = sr.values.filterNotNull().max()
                            val span = (hi - lo).coerceAtLeast(1e-6)
                            var path = Path()
                            var open = false
                            val n = sr.values.size
                            sr.values.forEachIndexed { i, v ->
                                if (v == null) { open = false; return@forEachIndexed }
                                val x = size.width * i / (n - 1).coerceAtLeast(1)
                                val y = size.height - 6f - ((v - lo) / span).toFloat() * (size.height - 12f)
                                if (!open) { path.moveTo(x, y); open = true } else path.lineTo(x, y)
                            }
                            drawPath(path, sr.color, style = Stroke(width = 2.dp.toPx()))
                        }
                    }
                    series.filter { it.name in on }.forEach { sr ->
                        Text("${sr.name}: ${sr.rangeText}", color = sr.color, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
                    }
                    if (series.none { it.name == "elevation" }) {
                        Text(
                            when {
                                d.routeState == RouteState.NEEDS_ACCESS -> "no elevation line: share this workout's route above, elevation comes from it."
                                d.route.isEmpty() -> "no elevation line: this workout has no route."
                                else -> "no elevation line: the app did not record altitude in this route."
                            },
                            color = tokens.fgDim, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    Text("each line is scaled to its own range, so they can overlap. tap a name to show or hide it.", color = tokens.fgDim, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        item(key = "note") {
            Text(
                "this workout was recorded by ${w.source} and read live from Health Connect. tileshell keeps none of it, and shows only what the app wrote.",
                color = tokens.fgDim, fontSize = 12.sp, modifier = Modifier.padding(top = 18.dp, bottom = 12.dp),
            )
        }
    }
}

private class ChartSeries(val name: String, val color: Color, val values: List<Double?>, val rangeText: String)

/** Speed, heart rate, elevation and calories as comparable lines (only those the workout has data for). */
private fun workoutSeries(d: HcWorkoutDetail, w: HcWorkout, imperial: Boolean): List<ChartSeries> {
    fun build(name: String, color: Color, pts: List<TimedValue>, text: (Double, Double) -> String): ChartSeries? {
        val v = bucketValues(pts, w.startMs, w.endMs)
        val real = v.filterNotNull()
        return if (real.size < 2) null else ChartSeries(name, color, v, text(real.min(), real.max()))
    }
    val elev = d.route.mapNotNull { p -> p.altitudeM?.let { TimedValue(p.timeMs, it) } }
    return listOfNotNull(
        build("speed", Color(0xFF2B78E4), d.speed.map { TimedValue(it.timeMs, it.mps) }) { lo, hi -> "${speedText(lo, imperial)} to ${speedText(hi, imperial)}" },
        build("heart rate", Color(0xFFD6262B), d.heart) { lo, hi -> "${lo.toInt()} to ${hi.toInt()} bpm" },
        build("elevation", Color(0xFF7CB518), elev) { lo, hi -> "${Units.elevation(lo.toInt())} to ${Units.elevation(hi.toInt())}" },
    )
}
