package com.tileshell.feature.livetiles.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseRoute
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.units.Length
import com.tileshell.core.data.HealthConnectFeature
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId

/**
 * Saves TileShell's own walks to Health Connect (decision 3): a walking session with its distance and route, never
 * steps (the phone's step count already reaches Health Connect through its own sources, so steps here would be counted
 * twice). Each walk has a fixed client id, so saving again replaces it.
 */
object HealthConnectWalkWriter {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private const val PREFS = "tileshell.healthconnect"
    private const val KEY_OLDER_SENT = "older_walks_sent"

    /** Called when a walk ends; does nothing unless connected, allowed and the switch is on. */
    fun saveLater(context: Context, walk: Walk, points: List<RoutePoint>) {
        val app = context.applicationContext
        scope.launch { runCatching { save(app, walk, points) } }
    }

    private suspend fun canWrite(context: Context): Boolean {
        if (!HealthConnectFeature.ENABLED) return false
        if (!HealthConnectPrefs.current(context).saveWalks) return false
        return HealthConnectAccess.writeGranted(context)
    }

    /** Returns true when the walk is in Health Connect afterwards. */
    suspend fun save(context: Context, walk: Walk, points: List<RoutePoint>, heightCm: Int = HealthPrefs.current(context).heightCm): Boolean {
        if (!canWrite(context) || !walkWorthSending(walk)) return false
        val client = HealthConnectClient.getOrCreate(context)
        val zone = ZoneId.systemDefault().rules.getOffset(Instant.ofEpochMilli(walk.startMs))
        val endZone = ZoneId.systemDefault().rules.getOffset(Instant.ofEpochMilli(walk.endMs))
        val start = Instant.ofEpochMilli(walk.startMs)
        val end = Instant.ofEpochMilli(walk.endMs)
        val meta = Metadata.activelyRecorded(Device(type = Device.TYPE_PHONE), hcClientId(walk.startMs), 0L)
        val route = routeForSession(points, walk.startMs, walk.endMs)
        val session = ExerciseSessionRecord(
            startTime = start, startZoneOffset = zone, endTime = end, endZoneOffset = endZone,
            metadata = meta, exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_WALKING, title = "walk",
            exerciseRoute = if (route.size >= 2) ExerciseRoute(route.map { ExerciseRoute.Location(time = Instant.ofEpochMilli(it.timeMs), latitude = it.lat, longitude = it.lon) }) else null,
        )
        val meters = walkKm(walk, heightCm) * 1000.0
        val records = buildList<androidx.health.connect.client.records.Record> {
            add(session)
            if (meters > 0) add(
                DistanceRecord(
                    startTime = start, startZoneOffset = zone, endTime = end, endZoneOffset = endZone,
                    distance = Length.meters(meters),
                    metadata = Metadata.activelyRecorded(Device(type = Device.TYPE_PHONE), hcClientId(walk.startMs) + "-distance", 0L),
                ),
            )
        }
        client.insertRecords(records)
        return true
    }

    fun olderSentAlready(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_OLDER_SENT, false)

    /** One-time: sends every walk saved on the phone. Returns how many were sent (0 when not allowed). */
    suspend fun sendOlder(context: Context): Int = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        if (!canWrite(app)) return@withContext 0
        var sent = 0
        for (w in WalkSession.savedWalksNow(app)) {
            val ok = runCatching { save(app, w, if (w.hasRoute) WalkSession.loadRoute(app, w.startMs) else emptyList()) }.getOrDefault(false)
            if (ok) sent++
        }
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_OLDER_SENT, true).apply()
        sent
    }
}
