package com.tileshell.feature.livetiles.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseRouteResult
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.SpeedRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.tileshell.core.data.HealthConnectFeature
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant

/** The workouts list, and whether the extra pieces (route, heart rate) may be read. */
data class HcWorkouts(
    val available: Boolean = false,
    val workouts: List<HcWorkout> = emptyList(),
    val routeGranted: Boolean = false,
    val heartGranted: Boolean = false,
)

enum class RouteState { NONE, NEEDS_ACCESS, SHOWN, UNREADABLE }

/** What a workout's detail page shows. Held in memory only while the page is open (decision 13). */
data class HcWorkoutDetail(
    val distanceM: Double? = null,
    val sourceKcal: Double? = null,
    val avgMps: Double? = null,
    val maxMps: Double? = null,
    val avgHr: Int? = null,
    val minHr: Int? = null,
    val maxHr: Int? = null,
    /** Cumulative (time, metres), from the source's distance records, else from the route. */
    val cumulative: List<Pair<Long, Double>> = emptyList(),
    val speed: List<SpeedSample> = emptyList(),
    val route: List<HcRoutePoint> = emptyList(),
    val routeState: RouteState = RouteState.NONE,
    val ascentM: Int = 0,
    val heart: List<TimedValue> = emptyList(),
    val kcalSeries: List<TimedValue> = emptyList(),
    /** What Health Connect answered about the route, for the page to say plainly. */
    val routeInfo: String = "",
)

/**
 * Walks and runs other apps wrote into Health Connect, read live (decision 13): the list for the last 30 days with a
 * short in-memory cache, and one workout's detail only when its page opens. TileShell's own records are skipped so a
 * walk is never listed twice. Nothing here is saved.
 */
object HealthConnectWorkouts {
    private const val CACHE_MS = 60_000L
    private var cached: HcWorkouts? = null
    private var cachedAt = 0L

    fun forget() { cached = null }

    suspend fun list(context: Context, force: Boolean = false): HcWorkouts = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        cached?.let { if (!force && now - cachedAt < CACHE_MS) return@withContext it }
        val app = context.applicationContext
        val result = read(app)
        cached = result
        cachedAt = System.currentTimeMillis()
        result
    }

    private suspend fun read(context: Context): HcWorkouts {
        if (!HealthConnectFeature.ENABLED) return HcWorkouts()
        if (HealthConnectAccess.availability(context) != HcAvailability.AVAILABLE) return HcWorkouts()
        if (HcType.WORKOUTS !in HealthConnectPrefs.current(context).types) return HcWorkouts()
        val granted = HealthConnectAccess.grantedPermissions(context)
        if (HealthPermission.getReadPermission(ExerciseSessionRecord::class) !in granted) return HcWorkouts()
        val routeOk = HealthConnectAccess.READ_EXERCISE_ROUTES in granted
        val heartOk = HcType.HEART_RATE in HealthConnectPrefs.current(context).types && HealthPermission.getReadPermission(HeartRateRecord::class) in granted
        val client = runCatching { HealthConnectClient.getOrCreate(context) }.getOrNull() ?: return HcWorkouts()
        val now = Instant.now()
        val pm = context.packageManager
        val labels = HashMap<String, String>()
        fun label(pkg: String) = labels.getOrPut(pkg) { runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrElse { fallbackLabel(pkg) } }
        val workouts = runCatching {
            client.readRecords(
                ReadRecordsRequest(ExerciseSessionRecord::class, TimeRangeFilter.between(now.minus(HealthConnectAccess.HISTORY), now.plusSeconds(60)), pageSize = 500),
            ).records.mapNotNull { r ->
                val kind = kindOfExerciseType(r.exerciseType) ?: return@mapNotNull null
                val pkg = r.metadata.dataOrigin.packageName
                if (pkg == context.packageName) return@mapNotNull null
                HcWorkout(r.metadata.id, kind, workoutTitle(kind, r.title), r.startTime.toEpochMilli(), r.endTime.toEpochMilli(), pkg, label(pkg))
            }
        }.getOrDefault(emptyList())
        return HcWorkouts(true, workouts.sortedByDescending { it.startMs }, routeOk, heartOk)
    }

    /** Reads one workout's figures, distance records, speed and (when allowed and shared) its route. */
    suspend fun detail(context: Context, w: HcWorkout, info: HcWorkouts): HcWorkoutDetail = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val client = runCatching { HealthConnectClient.getOrCreate(app) }.getOrNull() ?: return@withContext HcWorkoutDetail()
        val range = TimeRangeFilter.between(Instant.ofEpochMilli(w.startMs), Instant.ofEpochMilli(w.endMs))
        val origin = setOf(DataOrigin(w.sourcePackage))
        val granted = HealthConnectAccess.grantedPermissions(app)
        fun can(rec: kotlin.reflect.KClass<out androidx.health.connect.client.records.Record>) = HealthPermission.getReadPermission(rec) in granted

        var distance: Double? = null
        var kcal: Double? = null
        var avgMps: Double? = null
        var maxMps: Double? = null
        runCatching {
            val metrics = buildSet {
                if (can(DistanceRecord::class)) add(DistanceRecord.DISTANCE_TOTAL)
                if (can(TotalCaloriesBurnedRecord::class)) add(TotalCaloriesBurnedRecord.ENERGY_TOTAL)
                if (can(SpeedRecord::class)) { add(SpeedRecord.SPEED_AVG); add(SpeedRecord.SPEED_MAX) }
            }
            if (metrics.isNotEmpty()) {
                val r = client.aggregate(AggregateRequest(metrics, range, origin))
                distance = r[DistanceRecord.DISTANCE_TOTAL]?.inMeters
                kcal = r[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories
                avgMps = r[SpeedRecord.SPEED_AVG]?.inMetersPerSecond
                maxMps = r[SpeedRecord.SPEED_MAX]?.inMetersPerSecond
            }
        }
        var avgHr: Int? = null
        var minHr: Int? = null
        var maxHr: Int? = null
        if (info.heartGranted) runCatching {
            val r = client.aggregate(AggregateRequest(setOf(HeartRateRecord.BPM_AVG, HeartRateRecord.BPM_MIN, HeartRateRecord.BPM_MAX), range, origin))
            avgHr = r[HeartRateRecord.BPM_AVG]?.toInt()
            minHr = r[HeartRateRecord.BPM_MIN]?.toInt()
            maxHr = r[HeartRateRecord.BPM_MAX]?.toInt()
        }
        val spans = if (can(DistanceRecord::class)) runCatching {
            client.readRecords(ReadRecordsRequest(DistanceRecord::class, range, origin, pageSize = 1000)).records
                .map { DistanceSpan(it.startTime.toEpochMilli(), it.endTime.toEpochMilli(), it.distance.inMeters) }
        }.getOrDefault(emptyList()) else emptyList()
        val heartSamples = if (info.heartGranted) runCatching {
            client.readRecords(ReadRecordsRequest(HeartRateRecord::class, range, origin, pageSize = 1000)).records
                .flatMap { rec -> rec.samples.map { TimedValue(it.time.toEpochMilli(), it.beatsPerMinute.toDouble()) } }
        }.getOrDefault(emptyList()) else emptyList()
        val kcalSeries = if (can(TotalCaloriesBurnedRecord::class)) runCatching {
            cumulativeKcal(
                client.readRecords(ReadRecordsRequest(TotalCaloriesBurnedRecord::class, range, origin, pageSize = 1000)).records
                    .map { Triple(it.startTime.toEpochMilli(), it.endTime.toEpochMilli(), it.energy.inKilocalories) },
                w.startMs,
            )
        }.getOrDefault(emptyList()) else emptyList()
        val speed = if (can(SpeedRecord::class)) runCatching {
            client.readRecords(ReadRecordsRequest(SpeedRecord::class, range, origin, pageSize = 1000)).records
                .flatMap { rec -> rec.samples.map { SpeedSample(it.time.toEpochMilli(), it.speed.inMetersPerSecond) } }
        }.getOrDefault(emptyList()) else emptyList()

        // The route is read only now, with its session, and only held here.
        var route = emptyList<HcRoutePoint>()
        var state = RouteState.NONE
        var routeInfo = ""
        run {
            val read = runCatching { client.readRecord(ExerciseSessionRecord::class, w.id).record }
            val session = read.getOrNull()
            when (val result = session?.exerciseRouteResult) {
                is ExerciseRouteResult.Data -> {
                    routeInfo = "health connect gave the route"
                    route = result.exerciseRoute.route.map { HcRoutePoint(it.latitude, it.longitude, it.altitude?.inMeters, it.time.toEpochMilli()) }
                    state = if (route.size >= 2) RouteState.SHOWN else RouteState.NONE
                }
                is ExerciseRouteResult.ConsentRequired -> { state = RouteState.NEEDS_ACCESS; routeInfo = "health connect needs your consent for this route" }
                is ExerciseRouteResult.NoData -> { state = RouteState.NONE; routeInfo = "${w.source} saved no route with this workout" }
                null -> { state = RouteState.UNREADABLE; routeInfo = "the workout record could not be read back (${read.exceptionOrNull()?.message ?: "no reason given"})" }
                else -> state = RouteState.NONE
            }
        }
        // Splits are timed from distance records only when they are fine; coarse ones would make every split equal.
        val cumulative = (if (spansFineEnough(spans)) cumulativeFromSpans(spans) else emptyList()).takeIf { it.size >= 2 }
            ?: cumulativeFromRoute(route).takeIf { it.size >= 2 }
            ?: cumulativeFromSpeed(speed, distance ?: cumulativeFromSpans(spans).lastOrNull()?.second)
        val dist = distance ?: cumulativeFromSpans(spans).lastOrNull()?.second ?: cumulative.lastOrNull()?.second
        HcWorkoutDetail(
            distanceM = dist,
            sourceKcal = kcal,
            avgMps = avgMps ?: averageMps(dist ?: 0.0, w.durationMs),
            maxMps = maxMps,
            avgHr = avgHr, minHr = minHr, maxHr = maxHr,
            cumulative = cumulative,
            speed = speed,
            route = route,
            routeState = state,
            ascentM = ascentFromRoute(route),
            heart = heartSamples,
            kcalSeries = kcalSeries,
            routeInfo = routeInfo,
        )
    }
}
