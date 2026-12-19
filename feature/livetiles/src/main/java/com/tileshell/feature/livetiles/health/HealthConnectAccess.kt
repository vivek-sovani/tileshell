package com.tileshell.feature.livetiles.health

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.SpeedRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.tileshell.core.data.HealthConnectFeature
import java.time.Duration
import java.time.Instant
import kotlin.reflect.KClass

/**
 * Health Connect, the Android side: is it there, what is allowed, who wrote what. Reads only
 * while the hub (or Start) is on screen (decision 7), the default 30 days of history (decision 9).
 */
object HealthConnectAccess {
    // Written out: the route permissions are plain strings in the manifest and in the system sheet.
    const val READ_EXERCISE_ROUTES = "android.permission.health.READ_EXERCISE_ROUTES"
    const val WRITE_EXERCISE_ROUTE = "android.permission.health.WRITE_EXERCISE_ROUTE"
    const val PROVIDER_PACKAGE = "com.google.android.apps.healthdata"
    /** How far back anything is read: Health Connect's default, no history permission. */
    val HISTORY: Duration = Duration.ofDays(30)

    fun availability(context: Context): HcAvailability {
        if (!HealthConnectFeature.ENABLED) return HcAvailability.UNSUPPORTED
        val api = Build.VERSION.SDK_INT
        if (api < HC_MIN_API) return HcAvailability.UNSUPPORTED
        return availabilityOf(HealthConnectClient.getSdkStatus(context, PROVIDER_PACKAGE), api)
    }

    private fun records(type: HcType): List<KClass<out Record>> = when (type) {
        HcType.STEPS -> listOf(StepsRecord::class)
        HcType.SLEEP -> listOf(SleepSessionRecord::class)
        HcType.HEART_RATE -> listOf(HeartRateRecord::class)
        // Walks and runs: the session plus what gives splits, speed and calories (the route has its own permission).
        HcType.WORKOUTS -> listOf(ExerciseSessionRecord::class, DistanceRecord::class, SpeedRecord::class, TotalCaloriesBurnedRecord::class)
    }

    /** Every read permission a kind needs. Exercise routes ride along with workouts. */
    fun readPermissions(type: HcType): Set<String> = buildSet {
        records(type).forEach { add(HealthPermission.getReadPermission(it)) }
        if (type == HcType.WORKOUTS) add(READ_EXERCISE_ROUTES)
    }

    /** What TileShell writes: its walks as exercise sessions with distance and route, never steps (decision 2). */
    val writePermissions: Set<String> = setOf(
        HealthPermission.getWritePermission(ExerciseSessionRecord::class),
        HealthPermission.getWritePermission(DistanceRecord::class),
        WRITE_EXERCISE_ROUTE,
    )

    /** The permissions to put to the system sheet for these kinds (and the walk writes when asked). */
    fun requestSet(types: Set<HcType>, withWrite: Boolean): Set<String> =
        types.flatMap { readPermissions(it) }.toSet() + if (withWrite) writePermissions else emptySet()

    fun requestContract() = PermissionController.createRequestPermissionResultContract()

    /** Kinds whose read permissions are all granted now. */
    suspend fun grantedTypes(context: Context): Set<HcType> {
        if (availability(context) != HcAvailability.AVAILABLE) return emptySet()
        val granted = runCatching { HealthConnectClient.getOrCreate(context).permissionController.getGrantedPermissions() }.getOrDefault(emptySet())
        return HcType.entries.filter { granted.containsAll(readPermissions(it)) }.toSet()
    }

    /** Every permission granted now, for the pieces (a workout's route or heart rate) that are allowed one by one. */
    suspend fun grantedPermissions(context: Context): Set<String> {
        if (availability(context) != HcAvailability.AVAILABLE) return emptySet()
        return runCatching { HealthConnectClient.getOrCreate(context).permissionController.getGrantedPermissions() }.getOrDefault(emptySet())
    }

    suspend fun writeGranted(context: Context): Boolean {
        if (availability(context) != HcAvailability.AVAILABLE) return false
        val granted = runCatching { HealthConnectClient.getOrCreate(context).permissionController.getGrantedPermissions() }.getOrDefault(emptySet())
        return granted.containsAll(writePermissions)
    }

    /** Which apps wrote each allowed kind in the last 30 days (a page of each; enough to name the apps). */
    suspend fun readSources(context: Context, granted: Set<HcType>): List<HcSource> {
        if (availability(context) != HcAvailability.AVAILABLE) return emptyList()
        val client = HealthConnectClient.getOrCreate(context)
        val now = Instant.now()
        val range = TimeRangeFilter.between(now.minus(HISTORY), now)
        val origins = HcType.entries.filter { it in granted }.associateWith { type ->
            val primary = records(type).first()
            runCatching { client.readRecords(ReadRecordsRequest(primary, range, pageSize = 200)).records.map { it.metadata.dataOrigin.packageName }.toSet() }.getOrDefault(emptySet())
        }
        val pm = context.packageManager
        return groupSources(origins) { pkg ->
            runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrElse { fallbackLabel(pkg) }
        }
    }

    /** Opens Health Connect's own app, where its permissions and data are managed. */
    fun openSettings(context: Context) {
        val intent = Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.onFailure { openStore(context) }
    }

    /** The Play Store page of Health Connect (install it, or update it). */
    fun openStore(context: Context) {
        val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$PROVIDER_PACKAGE&url=healthconnect%3A%2F%2Fonboarding")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(market) }.onFailure {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$PROVIDER_PACKAGE")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
}
