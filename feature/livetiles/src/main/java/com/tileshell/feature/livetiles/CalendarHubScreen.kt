package com.tileshell.feature.livetiles

import com.tileshell.core.design.hubBackground
import com.tileshell.core.design.HubPanorama
import com.tileshell.core.design.HubAppBarAction
import com.tileshell.core.design.HubAppBar
import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tileshell.core.data.CALENDAR_SYSTEMS
import com.tileshell.core.data.HINDU_PANCHANG_ID
import com.tileshell.core.data.calendarSystemFor
import com.tileshell.core.data.daysAwayText
import com.tileshell.core.design.ColorTokens
import com.tileshell.core.design.HubFilter
import com.tileshell.core.design.SheetStage
import com.tileshell.core.design.hubReveal
import com.tileshell.core.design.rememberHubOrigin
import com.tileshell.core.design.TileAccents
import com.tileshell.core.design.colorTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

private val HUB_PIVOTS = listOf("this week", "next", "month", "systems")

/**
 * Full-screen calendar hub — real WP Panorama/Pivot shape, matching the
 * approved mockup exactly (a captioned month/year line, a big two-tone
 * blue→purple gradient "calendar" title, a pivot row, then a two-column grid
 * of day cards each with a coloured bar per event or "no events"). The
 * destination for tapping the calendar tile, replacing the old
 * "open the system calendar app" fallback.
 *
 * "this week" and "next" both query a plain 7-day window via
 * [queryAgendaEvents]/[startOfDayMillis] ("next" starting 7 days after
 * "this week" does); "month" queries every day in the current calendar month
 * ([currentMonthDayStarts]) — there was no dedicated mockup for a month view,
 * so it reuses the exact same day-card grid rather than inventing a separate
 * visual language. All three share one [AgendaDayGrid].
 */
@Composable
fun CalendarHubScreen(
    visible: Boolean,
    dark: Boolean,
    accentId: String,
    onDismiss: () -> Unit,
    rightHalf: Boolean = false,
    modifier: Modifier = Modifier,
    // The "systems" page: pin a tile for a calendar system (the Hindu panchang goes through its own pin, which
    // asks the language first), the moon phase or a countdown, and open the full panchang.
    // What is already on Start: "calsys:<id>", "moonphase", "countdown" — those buttons say so instead of pinning again.
    pinned: Set<String> = emptySet(),
    onPinCalendarSystem: (systemId: String) -> Unit = {},
    onPinMoonPhase: () -> Unit = {},
    onPinCountdown: () -> Unit = {},
    onOpenPanchang: () -> Unit = {},
) {
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(300, easing = CubicBezierEasing(0.22f, 0.61f, 0.36f, 1f)),
        label = "calendarHubProgress",
    )
    if (!visible && progress == 0f) return
    val hubOrigin = rememberHubOrigin()

    val tokens = colorTokens(dark)
    val accent = TileAccents.forId(accentId)
    val context = LocalContext.current
    val granted = rememberPermissionGranted(Manifest.permission.READ_CALENDAR)

    BackHandler(enabled = visible) { onDismiss() }

    val pagerState = rememberPagerState(pageCount = { HUB_PIVOTS.size })
    val pagerScope = rememberCoroutineScope()

    val monthYearCaption = remember {
        val cal = Calendar.getInstance()
        val month = CALENDAR_MONTHS_FULL[cal.get(Calendar.MONTH)]
        "$month ${cal.get(Calendar.YEAR)}"
    }

    SheetStage(rightHalf = rightHalf, spanHinge = true, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .hubReveal(hubOrigin) { progress }
                .hubBackground(tokens.bg)
                // Swallows every tap on this screen — see WeatherHubScreen's
                // own doc comment for the real bug this fixes elsewhere in
                // the hub family (a tap falling through to a Start tile
                // underneath).
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            HubPanorama(
                title = "calendar",
                sections = HUB_PIVOTS,
                pagerState = pagerState,
                tokens = tokens,
                modifier = Modifier.weight(1f),
            ) { page ->
                if (page == 3) {
                    // Needs no calendar permission: pure date maths on the device.
                    CalendarSystemsPage(tokens, accent, pinned, onPinCalendarSystem, onPinMoonPhase, onPinCountdown, onOpenPanchang)
                } else if (!granted) {
                    CalendarPermissionGate(tokens, accent)
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp)
                            .padding(bottom = 16.dp),
                    ) {
                        when (page) {
                            0 -> AgendaWeekPage(context, startOffsetDays = 0, tokens = tokens)
                            1 -> AgendaWeekPage(context, startOffsetDays = 7, tokens = tokens)
                            else -> {
                                Text(
                                    text = monthYearCaption.uppercase(),
                                    color = accent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.sp,
                                    modifier = Modifier.padding(bottom = 8.dp),
                                )
                                AgendaMonthPage(context, tokens)
                            }
                        }
                    }
                }
            }

            HubAppBar(
                tokens = tokens,
                actions = listOf(
                    HubAppBarAction("back", "back", onDismiss),
                    HubAppBarAction("plus", "add event", "add") { launchAddCalendarEvent(context) },
                    HubAppBarAction("calendar", "open calendar app", "calendar") { openCalendarApp(context) },
                    HubAppBarAction("clock", "back to this week", "today") {
                        pagerScope.launch { pagerState.animateScrollToPage(0) }
                    },
                ),
            )
        }
    }
}

@Composable
private fun AgendaWeekPage(context: Context, startOffsetDays: Int, tokens: ColorTokens) {
    val dayStarts = remember(startOffsetDays) { (0 until 7).map { startOfDayMillis(startOffsetDays + it) } }
    val events by produceState<List<AgendaEvent>?>(initialValue = null, dayStarts) {
        value = withContext(Dispatchers.IO) {
            queryAgendaEvents(context, dayStarts.first(), startOfDayMillis(startOffsetDays + 7))
        }
    }
    AgendaDayGrid(dayStarts, events, tokens)
}

@Composable
private fun AgendaMonthPage(context: Context, tokens: ColorTokens) {
    val dayStarts = remember { currentMonthDayStarts() }
    val events by produceState<List<AgendaEvent>?>(initialValue = null, dayStarts) {
        value = withContext(Dispatchers.IO) {
            val monthEnd = Calendar.getInstance().apply {
                timeInMillis = dayStarts.last()
                add(Calendar.DAY_OF_MONTH, 1)
            }.timeInMillis
            queryAgendaEvents(context, dayStarts.first(), monthEnd)
        }
    }
    AgendaDayGrid(dayStarts, events, tokens)
}

/** The two-column day-card grid shared by every pivot page — [dayStarts] is
 * one start-of-day millis per card, in order; `null` [events] means still
 * loading. */
@Composable
private fun AgendaDayGrid(dayStarts: List<Long>, events: List<AgendaEvent>?, tokens: ColorTokens) {
    if (events == null) {
        Text("loading…", color = tokens.fgDim, fontSize = 14.sp)
        return
    }
    val buckets = remember(dayStarts, events) { groupEventsByDay(events, dayStarts) }
    Column {
        dayStarts.chunked(2).forEachIndexed { rowIndex, rowDayStarts ->
            Row(modifier = Modifier.fillMaxWidth()) {
                rowDayStarts.forEachIndexed { columnIndex, dayStart ->
                    val dayIndex = rowIndex * 2 + columnIndex
                    Box(modifier = Modifier.weight(1f)) {
                        AgendaDayCard(dayStart, buckets[dayIndex], tokens)
                    }
                }
                if (rowDayStarts.size == 1) Box(modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun AgendaDayCard(dayStartMillis: Long, dayEvents: List<AgendaEvent>, tokens: ColorTokens) {
    val cal = remember(dayStartMillis) { Calendar.getInstance().apply { timeInMillis = dayStartMillis } }
    Column(modifier = Modifier.padding(end = 10.dp)) {
        Text(
            text = agendaDayLabel(cal.get(Calendar.DAY_OF_WEEK), cal.get(Calendar.DAY_OF_MONTH)),
            color = tokens.fgDim,
            fontSize = 14.sp,
        )
        Spacer(Modifier.height(8.dp))
        if (dayEvents.isEmpty()) {
            Text("no events", color = tokens.fgDim, fontSize = 13.sp)
        } else {
            dayEvents.forEachIndexed { index, event ->
                AgendaEventRow(event, TileAccents.all[index % TileAccents.all.size], tokens)
                if (index < dayEvents.lastIndex) Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun AgendaEventRow(event: AgendaEvent, barColor: Color, tokens: ColorTokens) {
    val context = LocalContext.current
    val eventCal = remember(event.startMillis) { Calendar.getInstance().apply { timeInMillis = event.startMillis } }
    Row(
        modifier = Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = { openCalendarEvent(context, event) },
        ),
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(38.dp)
                .background(barColor, shape = RoundedCornerShape(2.dp)),
        )
        Spacer(Modifier.width(8.dp))
        Column {
            Text(
                text = if (event.allDay) "all day" else agendaTimeLabel(eventCal.get(Calendar.HOUR_OF_DAY), eventCal.get(Calendar.MINUTE)),
                color = tokens.fgDim,
                fontSize = 12.sp,
            )
            Text(
                text = event.title,
                color = tokens.fg,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CalendarPermissionGate(tokens: ColorTokens, accent: Color) {
    val context = LocalContext.current
    var blocked by remember { mutableStateOf(false) }
    val requestPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        if (!isGranted && !canShowSystemPermissionDialog(context, Manifest.permission.READ_CALENDAR, asked = true)) {
            blocked = true
        }
    }
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("see your schedule", color = tokens.fg, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(6.dp))
        Text(
            "shows your upcoming events by day, week and month. stays on your device — nothing is sent anywhere.",
            color = tokens.fgDim,
            fontSize = 13.sp,
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = if (blocked) "open settings to allow" else "allow calendar access",
            color = accent,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    if (blocked) openAppPermissionSettings(context) else requestPermission.launch(Manifest.permission.READ_CALENDAR)
                },
            ),
        )
    }
}

/** Opens the system calendar app's own "new event" screen — TileShell only
 * ever reads (READ_CALENDAR); creating an event is left to whichever real
 * calendar app is installed, the same way every launcher widget/shortcut
 * that offers "add event" does. */
private fun launchAddCalendarEvent(context: Context) {
    val intent = Intent(Intent.ACTION_INSERT)
        .setData(CalendarContract.Events.CONTENT_URI)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (runCatching { context.startActivity(intent) }.isFailure) {
        Toast.makeText(context, "no calendar app to add an event", Toast.LENGTH_SHORT).show()
    }
}

/** Opens the real calendar app at today, falling back to its "add event"
 * screen if nothing handles that first (mirrors the feed page's own
 * `openCalendar` fallback chain). */
private fun openCalendarApp(context: Context) {
    val viewIntent = Intent(Intent.ACTION_VIEW).setData(Uri.parse("content://com.android.calendar/time"))
    if (runCatching { context.startActivity(viewIntent) }.isSuccess) return
    launchAddCalendarEvent(context)
}

/** Opens a specific event (user-requested: "when event is tapped open
 * event") in the system calendar app — the standard `content://…/events/<id>`
 * `ACTION_VIEW` pattern, with the instance's own begin/end as extras so a
 * recurring event opens showing *this* occurrence, not just the series. */
private fun openCalendarEvent(context: Context, event: AgendaEvent) {
    val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, event.eventId)
    val intent = Intent(Intent.ACTION_VIEW, uri)
        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.startMillis)
        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.endMillis)
    if (runCatching { context.startActivity(intent) }.isFailure) {
        Toast.makeText(context, "no calendar app to open this event", Toast.LENGTH_SHORT).show()
    }
}

private val CALENDAR_MONTHS_FULL = listOf(
    "january", "february", "march", "april", "may", "june",
    "july", "august", "september", "october", "november", "december",
)


/**
 * The "systems" page: chips to choose the calendar system (Hindu panchang, Islamic, Hebrew, Chinese, Persian,
 * Buddhist, Coptic, Ethiopic), today's date in it, and the tiles that can be pinned from here. The choice is
 * remembered; the first time it is the region's usual one ([com.tileshell.core.data.defaultCalendarSystemFor]).
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun CalendarSystemsPage(
    tokens: ColorTokens,
    accent: Color,
    pinned: Set<String>,
    onPinCalendarSystem: (String) -> Unit,
    onPinMoonPhase: () -> Unit,
    onPinCountdown: () -> Unit,
    onOpenPanchang: () -> Unit,
) {
    val context = LocalContext.current
    var selected by remember { mutableStateOf(CalendarSystemsPrefs.selected(context)) }
    val now = remember { System.currentTimeMillis() }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(bottom = 16.dp),
    ) {
        Text(
            "calendar system",
            color = tokens.fgDim,
            fontSize = 13.sp,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CALENDAR_SYSTEMS.forEach { system ->
                HubFilter(
                    label = system.displayName.substringBefore(" (").lowercase(),
                    selected = system.id == selected,
                    tokens = tokens,
                    accent = accent,
                    onClick = {
                        selected = system.id
                        CalendarSystemsPrefs.select(context, system.id)
                    },
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        val id = selected
        if (id == null) {
            Text(
                "pick a calendar system above to see today's date in it and pin it to start.",
                color = tokens.fgDim,
                fontSize = 14.sp,
            )
        } else {
            val details = rememberSystemDetails(id, now)
            if (id == HINDU_PANCHANG_ID) {
                Text("panchang", color = tokens.fg, fontSize = 28.sp, fontWeight = FontWeight.Light)
                Text("tithi, nakshatra, festivals and moon times", color = tokens.fgDim, fontSize = 14.sp)
                Spacer(Modifier.height(10.dp))
                HubFilter(label = "open the panchang ›", selected = true, tokens = tokens, accent = accent, onClick = onOpenPanchang)
            } else {
                Text(
                    formatSelectedSystemDate(id, now),
                    color = tokens.fg,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Light,
                )
                details?.today?.let { day ->
                    Spacer(Modifier.height(6.dp))
                    Text(
                        listOfNotNull(
                            "day ${day.day} of ${day.monthLength} · ${day.daysLeftInMonth} left in ${day.monthName}",
                            day.yearNote,
                        ).joinToString("\n"),
                        color = tokens.fgDim,
                        fontSize = 14.sp,
                    )
                }
                details?.upcoming?.takeIf { it.isNotEmpty() }?.let { up ->
                    Spacer(Modifier.height(10.dp))
                    up.forEach {
                        Text("${it.name} ${daysAwayText(it.daysAway)}", color = tokens.fg, fontSize = 14.sp)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            val systemName = calendarSystemFor(id)?.displayName?.substringBefore(" (")?.lowercase().orEmpty()
            PinAction(
                label = "pin $systemName to start",
                onStart = "$systemName is on start",
                isOnStart = "calsys:$id" in pinned,
                tokens = tokens,
                accent = accent,
                onClick = { onPinCalendarSystem(id) },
            )
        }
        Spacer(Modifier.height(28.dp))
        Text("tiles you can pin from here", color = tokens.fgDim, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp))
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PinAction("pin moon phase to start", "moon phase is on start", "moonphase" in pinned, tokens, accent, onPinMoonPhase)
            PinAction("pin countdown to start", "countdown is on start", "countdown" in pinned, tokens, accent, onPinCountdown)
        }
    }
}


/** A pin button: a pin glyph and "pin … to start", or a check and "… is on start" (dimmed) once it is there. */
@Composable
private fun PinAction(
    label: String,
    onStart: String,
    isOnStart: Boolean,
    tokens: ColorTokens,
    accent: Color,
    onClick: () -> Unit,
) {
    androidx.compose.foundation.layout.Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
    ) {
        androidx.compose.material3.Icon(
            imageVector = com.tileshell.core.design.TileIcons[if (isOnStart) "check" else "pin"],
            contentDescription = null,
            tint = if (isOnStart) tokens.fgDim else accent,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (isOnStart) onStart else label,
            color = if (isOnStart) tokens.fgDim else accent,
            fontSize = 15.sp,
        )
    }
}
