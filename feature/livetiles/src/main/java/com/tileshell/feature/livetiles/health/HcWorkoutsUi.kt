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
    val ask = rememberLauncherForActivityResult(HealthConnectAccess.requestContract()) {
        HealthConnectWorkouts.forget()
        onRefresh(scope)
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
                        Text("tileshell may read this route, but needs your permission first. it is read only while this page is open and never saved.", color = tokens.fgDim, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp, bottom = 8.dp))
                        FlatButton("allow reading routes", false, accent, tokens, Modifier.fillMaxWidth()) { ask.launch(setOf(HealthConnectAccess.READ_EXERCISE_ROUTES)) }
                    }
                    RouteState.UNREADABLE -> Text("the route could not be read", color = tokens.fgDim, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                    RouteState.NONE -> Text("this workout has no route", color = tokens.fgDim, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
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
        val buckets = speedBuckets(d.speed, w.startMs, w.endMs)
        if (buckets.any { it > 0 }) {
            item(key = "speed") {
                val top = buckets.max().coerceAtLeast(0.1)
                Column(modifier = Modifier.fillMaxWidth().padding(top = 18.dp)) {
                    Caption("SPEED", tokens)
                    Row(modifier = Modifier.fillMaxWidth().height(70.dp).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
                        buckets.forEach { v -> Box(modifier = Modifier.weight(1f).height((62 * (v / top)).coerceAtLeast(if (v > 0) 2.0 else 0.0).dp).background(accent.copy(alpha = 0.75f))) }
                    }
                    Text("through the workout, top ${speedText(top, imperial)}", color = tokens.fgDim, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        val profile = elevationProfile(d.route)
        if (profile.size >= 2) {
            item(key = "elevation") {
                val lo = profile.minOf { it.second }
                val hi = profile.maxOf { it.second }
                val len = profile.last().first.coerceAtLeast(1.0)
                Column(modifier = Modifier.fillMaxWidth().padding(top = 18.dp)) {
                    Caption("ELEVATION", tokens)
                    Canvas(modifier = Modifier.fillMaxWidth().height(80.dp).padding(top = 8.dp)) {
                        val path = Path()
                        profile.forEachIndexed { i, (x, y) ->
                            val px = (x / len).toFloat() * size.width
                            val py = size.height - ((y - lo) / (hi - lo).coerceAtLeast(1.0)).toFloat() * size.height
                            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                        }
                        drawPath(path, accent, style = Stroke(width = 2.dp.toPx()))
                    }
                    Text("${Units.elevation(lo.toInt())} to ${Units.elevation(hi.toInt())}", color = tokens.fgDim, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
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
