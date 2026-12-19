package com.tileshell.feature.livetiles.health

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.AggregateGroupByDurationRequest
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.tileshell.core.data.HealthConnectFeature
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneId

/** What the pages read from Health Connect. Held in memory only: nothing here is saved (decision 5). */
data class HcReading(
    /** LOADING until the first look has been made; OFF = pages use the phone's own sensors. */
    val mode: Mode = Mode.LOADING,
    val stepsToday: Int? = null,
    /** Daily totals for the last 30 days, ascending. */
    val days: List<DaySteps> = emptyList(),
    /** Steps by hour (hours since 1970, local) for today. */
    val hours: Map<Long, Int> = emptyMap(),
    val sleepOn: Boolean = false,
    val sleep: List<HcSleep> = emptyList(),
    /** The newest heart rate in the last 6 hours (bpm) and when it was taken; shown only on a tile that asked for it. */
    val heartBpm: Int? = null,
    val heartAtMs: Long = 0L,
    /** Whose steps count: "combined" (Health Connect's merge) or the pinned app's name. */
    val stepsSource: String = "combined",
) {
    enum class Mode { LOADING, OFF, ON }

    val stepsOn: Boolean get() = mode == Mode.ON
}

/**
 * Reads steps and sleep from Health Connect for the pages, only while Start or the hub is on screen (decision 7):
 * a call is made on show, on resume and then at most once a minute. Steps are Health Connect's combined count
 * (its own merge across apps), or one app's when the owner pinned a source (decision 1).
 */
object HealthConnectReader {
    private const val MIN_INTERVAL_MS = 60_000L
    private val _reading = MutableStateFlow(HcReading())
    val reading: StateFlow<HcReading> = _reading.asStateFlow()
    private val lock = Mutex()
    private var lastAt = 0L

    suspend fun refresh(context: Context, force: Boolean = false) = lock.withLock {
        val now = System.currentTimeMillis()
        if (!force && now - lastAt < MIN_INTERVAL_MS && _reading.value.mode != HcReading.Mode.LOADING) return
        val app = context.applicationContext
        val next = withContext(Dispatchers.IO) { readNow(app) }
        lastAt = System.currentTimeMillis()
        _reading.value = next
    }

    /** Whether Health Connect is the steps source now (for the background sampler, which then skips the sensor). */
    suspend fun stepsActive(context: Context): Boolean {
        val choices = HealthConnectPrefs.current(context)
        val availability = HealthConnectAccess.availability(context)
        if (availability != HcAvailability.AVAILABLE) return false
        return hcStepsOn(HealthConnectFeature.ENABLED, availability, HealthConnectAccess.grantedTypes(context), choices.types)
    }

    private suspend fun readNow(context: Context): HcReading {
        val choices = HealthConnectPrefs.current(context)
        val availability = HealthConnectAccess.availability(context)
        if (availability != HcAvailability.AVAILABLE) return HcReading(HcReading.Mode.OFF)
        val granted = HealthConnectAccess.grantedTypes(context)
        val stepsOn = hcStepsOn(HealthConnectFeature.ENABLED, availability, granted, choices.types)
        val sleepOn = hcSleepOn(HealthConnectFeature.ENABLED, availability, granted, choices.types)
        val heartOn = HealthConnectFeature.ENABLED && HcType.HEART_RATE in granted && HcType.HEART_RATE in choices.types
        if (!stepsOn && !sleepOn && !heartOn) return HcReading(HcReading.Mode.OFF)
        val client = runCatching { HealthConnectClient.getOrCreate(context) }.getOrNull() ?: return HcReading(HcReading.Mode.OFF)
        val zone = ZoneId.systemDefault()
        val pinned = choices.pinnedStepsSource.takeIf { it.isNotBlank() }?.let { setOf(DataOrigin(it)) } ?: emptySet()
        var today: Int? = null
        var days = emptyList<DaySteps>()
        var hours = emptyMap<Long, Int>()
        if (stepsOn) {
            val todayDate = LocalDate.now(zone)
            val from30 = todayDate.minusDays(HealthConnectAccess.HISTORY.toDays() - 1).atStartOfDay()
            val tomorrow = todayDate.plusDays(1).atStartOfDay()
            days = runCatching {
                client.aggregateGroupByPeriod(
                    AggregateGroupByPeriodRequest(setOf(StepsRecord.COUNT_TOTAL), TimeRangeFilter.between(from30, tomorrow), Period.ofDays(1), pinned),
                ).map { DaySteps(it.startTime.toLocalDate().toEpochDay(), (it.result[StepsRecord.COUNT_TOTAL] ?: 0L).toInt()) }
            }.getOrDefault(emptyList())
            today = runCatching {
                client.aggregate(AggregateRequest(setOf(StepsRecord.COUNT_TOTAL), TimeRangeFilter.between(todayDate.atStartOfDay(zone).toInstant(), Instant.now().plusSeconds(60)), pinned))[StepsRecord.COUNT_TOTAL]?.toInt()
            }.getOrNull() ?: days.lastOrNull { it.epochDay == todayDate.toEpochDay() }?.steps
            hours = runCatching {
                client.aggregateGroupByDuration(
                    AggregateGroupByDurationRequest(setOf(StepsRecord.COUNT_TOTAL), TimeRangeFilter.between(todayDate.atStartOfDay(zone).toInstant(), tomorrow.atZone(zone).toInstant()), Duration.ofHours(1), pinned),
                ).associate { hourOfMillis(it.startTime.toEpochMilli(), zone) to (it.result[StepsRecord.COUNT_TOTAL] ?: 0L).toInt() }
            }.getOrDefault(emptyMap())
        }
        var sleep = emptyList<HcSleep>()
        if (sleepOn) {
            val pm = context.packageManager
            val from = Instant.now().minus(Duration.ofDays(9))
            sleep = runCatching {
                client.readRecords(ReadRecordsRequest(SleepSessionRecord::class, TimeRangeFilter.between(from, Instant.now().plusSeconds(60)), pageSize = 200)).records.map { r ->
                    val pkg = r.metadata.dataOrigin.packageName
                    HcSleep(
                        start = r.startTime.toEpochMilli(),
                        end = r.endTime.toEpochMilli(),
                        awake = r.stages.filter { it.stage == SleepSessionRecord.STAGE_TYPE_AWAKE || it.stage == SleepSessionRecord.STAGE_TYPE_OUT_OF_BED }
                            .map { UseSpan(it.startTime.toEpochMilli(), it.endTime.toEpochMilli()) },
                        source = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrElse { fallbackLabel(pkg) },
                    )
                }
            }.getOrDefault(emptyList())
        }
        var heart: Int? = null
        var heartAt = 0L
        if (heartOn) runCatching {
            val rs = client.readRecords(
                ReadRecordsRequest(androidx.health.connect.client.records.HeartRateRecord::class, TimeRangeFilter.between(Instant.now().minus(Duration.ofHours(6)), Instant.now().plusSeconds(60)), ascendingOrder = false, pageSize = 20),
            ).records
            val latest = rs.flatMap { it.samples }.maxByOrNull { it.time }
            if (latest != null) { heart = latest.beatsPerMinute.toInt(); heartAt = latest.time.toEpochMilli() }
        }
        val pinnedPkg = choices.pinnedStepsSource.takeIf { it.isNotBlank() }
        val source = pinnedPkg?.let { pkg -> runCatching { context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrElse { fallbackLabel(pkg) } } ?: "combined"
        return HcReading(
            heartBpm = heart, heartAtMs = heartAt, stepsSource = source,
            mode = if (stepsOn) HcReading.Mode.ON else HcReading.Mode.OFF,
            stepsToday = today,
            days = days,
            hours = hours,
            sleepOn = sleepOn,
            sleep = sleep,
        )
    }
}

/**
 * The reading for a page or tile: refreshed while [active] (and again on resume), at most once a minute.
 * Until the first look the mode is LOADING, so the caller keeps its own sensor off rather than starting it for nothing.
 */
@Composable
internal fun rememberHcReading(active: Boolean): HcReading {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    LaunchedEffect(active, tick) {
        if (!active || !HealthConnectFeature.ENABLED) return@LaunchedEffect
        HealthConnectReader.refresh(context)
    }
    val reading by HealthConnectReader.reading.collectAsState()
    // Switched off at build time: never LOADING.
    return if (HealthConnectFeature.ENABLED) reading else HcReading(HcReading.Mode.OFF)
}
