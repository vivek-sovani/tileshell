package com.tileshell.feature.livetiles.health

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.fitness.FitnessLocal
import com.google.android.gms.fitness.LocalRecordingClient
import com.google.android.gms.fitness.data.LocalDataType
import com.google.android.gms.fitness.data.LocalField
import com.google.android.gms.fitness.request.LocalDataReadRequest
import com.google.android.gms.location.ActivityRecognition
import com.google.android.gms.location.ActivityTransition
import com.google.android.gms.location.ActivityTransitionRequest
import com.google.android.gms.location.ActivityTransitionResult
import com.google.android.gms.location.DetectedActivity
import java.util.concurrent.TimeUnit

/**
 * "Ask to start a walk" (health settings, off by default). While on, Google Play services watches for walking and
 * records steps on the phone; on walking, a notification with a sound offers to start a walk, and a walk started while
 * it is up takes in what was already walked. Nothing starts without the tap.
 */
object AutoWalk {
    private const val PREFS = "tileshell.walkprompt"
    private const val KEY_ON = "registered"
    private const val KEY_PROMPTED = "prompted_at"
    private const val KEY_ENDED = "walk_ended_at"
    private const val CHANNEL = "walk_ask"
    private const val ID = 7423
    private const val PROMPT_GAP_MS = 30 * 60_000L
    private const val AFTER_WALK_MS = 10 * 60_000L
    private const val STALE_EVENT_MS = 5 * 60_000L
    private const val REREAD_MS = 90_000L

    fun available(context: Context): Boolean = runCatching {
        GoogleApiAvailability.getInstance()
            .isGooglePlayServicesAvailable(context, LocalRecordingClient.LOCAL_RECORDING_CLIENT_MIN_VERSION_CODE) == ConnectionResult.SUCCESS
    }.getOrDefault(false)

    /** Brings the watching in line with the setting; safe to call often. */
    @Suppress("MissingPermission")
    fun sync(context: Context) {
        val app = context.applicationContext
        val on = HealthPrefs.current(app).askToStart && WalkSession.canWalk(app) && available(app)
        val was = prefs(app).getBoolean(KEY_ON, false)
        if (!on && !was) return
        runCatching {
            val recording = FitnessLocal.getLocalRecordingClient(app)
            val recognition = ActivityRecognition.getClient(app)
            if (on) {
                recording.subscribe(LocalDataType.TYPE_STEP_COUNT_DELTA)
                val walking = ActivityTransition.Builder()
                    .setActivityType(DetectedActivity.WALKING)
                    .setActivityTransition(ActivityTransition.ACTIVITY_TRANSITION_ENTER)
                    .build()
                recognition.requestActivityTransitionUpdates(ActivityTransitionRequest(listOf(walking)), detectedIntent(app))
            } else {
                recognition.removeActivityTransitionUpdates(detectedIntent(app))
                recording.unsubscribe(LocalDataType.TYPE_STEP_COUNT_DELTA)
                cancelPrompt(app)
            }
            prefs(app).edit().putBoolean(KEY_ON, on).apply()
        }
    }

    internal fun onDetected(context: Context) {
        val app = context.applicationContext
        if (!HealthPrefs.current(app).askToStart || !WalkSession.canWalk(app) || WalkSession.state.value.running) return
        val now = System.currentTimeMillis()
        val p = prefs(app)
        if (now - p.getLong(KEY_PROMPTED, 0L) < PROMPT_GAP_MS || now - p.getLong(KEY_ENDED, 0L) < AFTER_WALK_MS) return
        p.edit().putLong(KEY_PROMPTED, now).apply()
        post(app)
    }

    /** A walk began at [startedMs], from the prompt or anywhere else while the prompt was up. */
    internal fun onWalkStarted(context: Context, startedMs: Long) {
        val p = prefs(context)
        val prompted = p.getLong(KEY_PROMPTED, 0L)
        cancelPrompt(context)
        if (!HealthPrefs.current(context).askToStart || startedMs - prompted >= PROMPT_LIFE_MS) return
        val notBefore = p.getLong(KEY_ENDED, 0L)
        read(context, startedMs, notBefore)
        // The newest steps reach the history a little late, so it is read once more.
        Handler(Looper.getMainLooper()).postDelayed({ read(context, startedMs, notBefore) }, REREAD_MS)
    }

    internal fun onWalkEnded(context: Context) {
        prefs(context).edit().putLong(KEY_ENDED, System.currentTimeMillis()).apply()
    }

    private fun read(context: Context, untilMs: Long, notBeforeMs: Long) {
        runCatching {
            val request = LocalDataReadRequest.Builder()
                .aggregate(LocalDataType.TYPE_STEP_COUNT_DELTA)
                .bucketByTime(1, TimeUnit.MINUTES)
                .setTimeRange(untilMs - EARLIER_LOOKBACK_MS, untilMs, TimeUnit.MILLISECONDS)
                .build()
            FitnessLocal.getLocalRecordingClient(context).readData(request).addOnSuccessListener { response ->
                val spans = response.buckets.map { bucket ->
                    val steps = bucket.dataSets.flatMap { it.dataPoints }.sumOf { it.getValue(LocalField.FIELD_STEPS).asInt() }
                    StepSpan(bucket.getStartTime(TimeUnit.MILLISECONDS), bucket.getEndTime(TimeUnit.MILLISECONDS), steps)
                }
                walkedBefore(spans, untilMs, notBeforeMs)?.let { WalkSession.addEarlier(untilMs, it) }
            }
        }
    }

    private fun post(app: Context) {
        runCatching {
            val nm = app.getSystemService(NotificationManager::class.java)
            // By name, not number: the channel keeps the address across updates.
            val chime = Uri.parse("${ContentResolver.SCHEME_ANDROID_RESOURCE}://${app.packageName}/raw/task_reminder")
            val audio = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "start a walk?", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "asks to start a walk when you seem to be walking"
                setSound(chime, audio)
                enableVibration(true)
                setShowBadge(false)
            })
            val start = PendingIntent.getForegroundService(
                app, 4, Intent(app, WalkService::class.java).setAction(WalkService.ACTION_DETECTED),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            nm.notify(
                ID,
                Notification.Builder(app, CHANNEL)
                    .setSmallIcon(app.applicationInfo.icon.takeIf { it != 0 } ?: android.R.drawable.ic_menu_directions)
                    .setContentTitle("you seem to be walking")
                    .setContentText("tap to start a walk; what you have walked is counted")
                    .setContentIntent(start)
                    .addAction(Notification.Action.Builder(null, "start walk", start).build())
                    .setAutoCancel(true)
                    .setTimeoutAfter(PROMPT_LIFE_MS)
                    .build(),
            )
        }
    }

    private fun cancelPrompt(context: Context) {
        runCatching { context.getSystemService(NotificationManager::class.java).cancel(ID) }
    }

    // Mutable: Play services puts the detected transition into the intent. It names our receiver, so nothing else gets it.
    private fun detectedIntent(app: Context): PendingIntent = PendingIntent.getBroadcast(
        app, 5, Intent(app, WalkDetectedReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or (if (android.os.Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0),
    )

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    internal fun isFresh(eventElapsedNanos: Long): Boolean = SystemClock.elapsedRealtime() - eventElapsedNanos / 1_000_000L < STALE_EVENT_MS
}

class WalkDetectedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val result = ActivityTransitionResult.extractResult(intent) ?: return
        val walking = result.transitionEvents.any {
            it.activityType == DetectedActivity.WALKING && it.transitionType == ActivityTransition.ACTIVITY_TRANSITION_ENTER &&
                AutoWalk.isFresh(it.elapsedRealTimeNanos)
        }
        if (walking) AutoWalk.onDetected(context)
    }
}
