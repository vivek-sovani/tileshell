package com.tileshell.feature.livetiles.health

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.HealthConnectClient
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tileshell.core.data.HealthConnectFeature
import com.tileshell.core.design.ColorTokens
import com.tileshell.core.design.LumiaSwitch
import kotlinx.coroutines.launch

/** What the health hub knows about Health Connect right now (re-read each time the screen resumes). */
internal class HcUi(
    val availability: HcAvailability,
    val granted: Set<HcType>,
    val writeGranted: Boolean,
    val sources: List<HcSource>,
    val choices: HealthConnectChoices,
    val refresh: () -> Unit,
) {
    val row: HcRowState get() = rowState(HealthConnectFeature.ENABLED, availability, granted, choices.types)
}

@Composable
internal fun rememberHcUi(): HcUi {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    val choices by HealthConnectPrefs.choices(context).collectAsStateWithLifecycle()
    var availability by remember { mutableStateOf(HcAvailability.UNSUPPORTED) }
    var granted by remember { mutableStateOf(emptySet<HcType>()) }
    var writeOk by remember { mutableStateOf(false) }
    var sources by remember { mutableStateOf(emptyList<HcSource>()) }
    LaunchedEffect(tick) {
        availability = HealthConnectAccess.availability(context)
        granted = HealthConnectAccess.grantedTypes(context)
        writeOk = HealthConnectAccess.writeGranted(context)
        sources = if (granted.isEmpty()) emptyList() else HealthConnectAccess.readSources(context, granted)
    }
    return HcUi(availability, granted, writeOk, sources, choices ?: HealthConnectChoices()) { tick++ }
}

private val Amber = Color(0xFFE2A200)
private val Red = Color(0xFFE5645A)

/** The "health connect" group at the top of the hub's settings page. [onOpen]: 1 = the explanation, 2 = connected. */
@Composable
internal fun HcSettingsRow(ui: HcUi, tokens: ColorTokens, accent: Color, onOpen: (Int) -> Unit) {
    val context = LocalContext.current
    val state = ui.row
    if (state == HcRowState.HIDDEN) return
    val (line, action, run) = when (state) {
        HcRowState.GET_APP -> Triple("needs the health connect app (free, from google play) on android 9 to 13.", "get health connect ›") { HealthConnectAccess.openStore(context) }
        HcRowState.UPDATE_APP -> Triple("health connect on this phone needs an update.", "update health connect ›") { HealthConnectAccess.openStore(context) }
        HcRowState.CONNECT -> Triple("read steps, sleep, heart rate and workouts from your watch and other apps. not connected. it all stays on this phone.", "connect ›") { onOpen(1) }
        HcRowState.NEEDS_ACCESS -> Triple("some of what you switched on was not allowed, so those pages use this phone only.", "allow in health connect ›") { onOpen(2) }
        else -> Triple("connected to ${ui.sources.size.let { if (it == 1) "1 app" else "$it apps" }}. ${ui.granted.size} of ${HcType.entries.size} kinds allowed.", "manage ›") { onOpen(2) }
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("health connect", color = tokens.fg, fontSize = 15.sp)
            if (state == HcRowState.NEEDS_ACCESS) Text("  needs access", color = Amber, fontSize = 12.sp)
        }
        Text(line, color = tokens.fgDim, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
        Text(action, color = accent, fontSize = 14.sp, modifier = Modifier.clickable(onClick = run).padding(top = 6.dp, bottom = 4.dp))
    }
}

@Composable
private fun HcFrame(caption: String, title: String, tokens: ColorTokens, content: @Composable () -> Unit) {
    Column(modifier = Modifier.fillMaxSize()) {
        Text(caption, color = tokens.fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, modifier = Modifier.padding(start = 18.dp, top = 18.dp))
        Text(title, color = tokens.fg, fontSize = 56.sp, fontWeight = FontWeight.Light, modifier = Modifier.padding(start = 16.dp, bottom = 8.dp))
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) { content() }
    }
}

@Composable
private fun HcLine(title: String, note: String, tokens: ColorTokens, trailing: String? = null, accent: Color = Color.Unspecified) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = tokens.fg, fontSize = 15.sp)
            Text(note, color = tokens.fgDim, fontSize = 12.sp)
        }
        if (trailing != null) Text(trailing, color = accent, fontSize = 15.sp)
    }
}

/** Our own explanation, shown before Android's permission sheet. */
@Composable
internal fun HcExplainPage(ui: HcUi, tokens: ColorTokens, accent: Color, onDone: (connected: Boolean) -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    var blocked by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(HealthConnectAccess.requestContract()) { granted ->
        ui.refresh()
        if (granted.isEmpty()) blocked = true else onDone(true)
    }
    HcFrame("HEALTH CONNECT", "connect", tokens) {
        Text("bring in what your watch and other apps record.", color = tokens.fg, fontSize = 17.sp, fontWeight = FontWeight.Light)
        Text("tileshell will read", color = tokens.fgDim, fontSize = 12.sp)
        HcType.entries.forEach { HcLine(it.label, it.note, tokens, "✓", accent) }
        HcLine("routes", "of those workouts, only when you open one", tokens, "✓", accent)
        Text("tileshell will write", color = tokens.fgDim, fontSize = 12.sp)
        HcLine("your walks", "as exercise sessions with their distance and route, so other apps see them. never your steps.", tokens, "✓", accent)
        Text(
            "it all stays on this phone. nothing is sent to a server and nothing from health connect goes into tileshell's backups. you choose each kind on android's next screen and can switch any off later.",
            color = tokens.fgDim, fontSize = 12.sp,
        )
        if (blocked) {
            Text("android did not show its permission screen (it stops asking after a few refusals). open health connect and allow tileshell there.", color = Amber, fontSize = 13.sp)
        Text("open health connect ›", color = accent, fontSize = 15.sp, modifier = Modifier.clickable { HealthConnectAccess.openSettings(context) }.padding(vertical = 4.dp))
        }
        Box(
            modifier = Modifier.fillMaxWidth().background(accent).clickable {
                blocked = false
                launcher.launch(HealthConnectAccess.requestSet(HcType.entries.toSet(), withWrite = true))
            }.padding(14.dp),
            contentAlignment = Alignment.Center,
        ) { Text("continue", color = Color.White, fontSize = 16.sp) }
        Text("not now", color = tokens.fgDim, fontSize = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().clickable(onClick = onCancel).padding(8.dp))
    }
}

/** After connecting: which apps wrote data, whose steps count, one switch per kind, disconnect. */
@Composable
internal fun HcConnectedPage(ui: HcUi, tokens: ColorTokens, accent: Color, onDisconnected: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val request = rememberLauncherForActivityResult(HealthConnectAccess.requestContract()) { ui.refresh() }
    val choices = ui.choices
    HcFrame("HEALTH CONNECT", "connected", tokens) {
        Text("apps that wrote data", color = tokens.fgDim, fontSize = 12.sp)
        if (ui.sources.isEmpty()) Text("none yet. wear your watch, or open its app once so it syncs.", color = tokens.fgDim, fontSize = 13.sp)
        ui.sources.forEach { HcLine(it.label, typesLine(it.types), tokens) }

        Text("steps from", color = tokens.fgDim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        val stepSources = ui.sources.filter { HcType.STEPS in it.types }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            StepChoice("health connect's combined count", choices.pinnedStepsSource.isEmpty(), tokens, accent) { HealthConnectPrefs.update(context) { it.copy(pinnedStepsSource = "") } }
            stepSources.forEach { src ->
                StepChoice(src.label, choices.pinnedStepsSource == src.packageName, tokens, accent) { HealthConnectPrefs.update(context) { it.copy(pinnedStepsSource = src.packageName) } }
            }
        }
        Text("the combined count adds up the watch and the phone without counting a step twice.", color = tokens.fgDim, fontSize = 12.sp)

        Text("what to use", color = tokens.fgDim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        HcType.entries.forEach { type ->
            val allowed = type in ui.granted
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(type.label, color = tokens.fg, fontSize = 15.sp)
                    Text(if (allowed || type !in choices.types) type.note else "not allowed yet. switch on to allow.", color = if (allowed || type !in choices.types) tokens.fgDim else Amber, fontSize = 12.sp)
                }
                LumiaSwitch(on = type in choices.types && allowed, accent = accent, tokens = tokens) { on ->
                    HealthConnectPrefs.update(context) { it.copy(types = if (on) it.types + type else it.types - type) }
                    if (on && !allowed) request.launch(HealthConnectAccess.requestSet(setOf(type), withWrite = false))
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("save my walks", color = tokens.fg, fontSize = 15.sp)
                Text("each walk recorded in tileshell is saved to health connect with its distance and route", color = tokens.fgDim, fontSize = 12.sp)
            }
            LumiaSwitch(on = choices.saveWalks && ui.writeGranted, accent = accent, tokens = tokens) { on ->
                HealthConnectPrefs.update(context) { it.copy(saveWalks = on) }
                if (on && !ui.writeGranted) request.launch(HealthConnectAccess.writePermissions)
            }
        }
            var olderSent by remember { mutableStateOf(HealthConnectWalkWriter.olderSentAlready(context)) }
        var olderNote by remember { mutableStateOf<String?>(null) }
        if (choices.saveWalks && ui.writeGranted && !olderSent) {
            Text("send my older walks ›", color = accent, fontSize = 15.sp, modifier = Modifier.clickable {
                scope.launch {
                    val n = HealthConnectWalkWriter.sendOlder(context)
                    olderSent = true
                    olderNote = if (n == 0) "no older walks to send" else "sent $n walk${if (n == 1) "" else "s"}"
                }
            }.padding(vertical = 4.dp))
            Text("once only: every walk saved on this phone goes to health connect with its distance and route. sending again would only replace the same walks.", color = tokens.fgDim, fontSize = 12.sp)
        }
        olderNote?.let { Text(it, color = tokens.fgDim, fontSize = 13.sp) }
        Text("open health connect ›", color = accent, fontSize = 15.sp, modifier = Modifier.clickable { HealthConnectAccess.openSettings(context) }.padding(vertical = 4.dp))
        Text("disconnect", color = Red, fontSize = 15.sp, modifier = Modifier.clickable {
            scope.launch {
                runCatching { HealthConnectClient.getOrCreate(context).permissionController.revokeAllPermissions() }
                ui.refresh()
                onDisconnected()
            }
        }.padding(vertical = 4.dp))
        Text(
            "disconnecting takes away tileshell's permissions. it does not delete anything from health connect, and tileshell's own step and walk history stays.",
            color = tokens.fgDim, fontSize = 12.sp,
        )
    }
}

@Composable
private fun StepChoice(label: String, selected: Boolean, tokens: ColorTokens, accent: Color, onClick: () -> Unit) {
    Text(label, color = if (selected) accent else tokens.fgDim, fontSize = 15.sp, fontWeight = FontWeight.Light, modifier = Modifier.clickable(onClick = onClick))
}
