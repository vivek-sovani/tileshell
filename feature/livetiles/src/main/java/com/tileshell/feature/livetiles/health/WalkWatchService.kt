package com.tileshell.feature.livetiles.health

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock

/**
 * "Ask to start a walk": from the moment walking is noticed until one has walked as long as the setting says, the steps
 * are followed live (a stop of up to two minutes is allowed, and not counted), then the prompt is put and, if wanted,
 * spoken. A quiet "walking noticed" notification shows meanwhile. Gives up after a longer stop.
 */
class WalkWatchService : Service(), SensorEventListener {
    private val handler = Handler(Looper.getMainLooper())
    private val clock = WalkClock()
    private var startedAt = 0L
    private var lastStepAt = 0L
    private var lastCount = -1f
    private var recordedMs = 0L
    private var asked = false
    private var wake: PowerManager.WakeLock? = null
    private var voice: WalkAnnouncer? = null

    private val check = object : Runnable {
        override fun run() {
            if (asked) return
            if (!AutoWalk.wanted(this@WalkWatchService)) return stopSelf()
            AutoWalk.walkedSoFar(this@WalkWatchService) { earlier -> recordedMs = earlier?.activeMs ?: recordedMs }
            val now = SystemClock.elapsedRealtime()
            val after = HealthPrefs.current(this@WalkWatchService).askAfterMin * 60_000L
            // The phone's history runs a little behind; the live count covers the newest steps.
            when (askStep(maxOf(recordedMs, clock.live(now)), now - lastStepAt, after, now - startedAt)) {
                AskStep.ASK -> ask()
                AskStep.GIVE_UP -> stopSelf()
                AskStep.WAIT -> handler.postDelayed(this, CHECK_MS)
            }
        }
    }

    private val done = Runnable { stopSelf() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val watching = startedAt != 0L
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "noticing a walk", NotificationManager.IMPORTANCE_LOW).apply {
            description = "shown for a few minutes before you are asked to start a walk"
            setShowBadge(false)
        })
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(applicationInfo.icon.takeIf { it != 0 } ?: android.R.drawable.ic_menu_directions)
            .setContentTitle("walking noticed")
            .setContentText("you will be asked to start a walk after ${HealthPrefs.current(this).askAfterMin} minutes")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
        val ok = runCatching {
            if (Build.VERSION.SDK_INT >= 29) startForeground(ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH)
            else startForeground(ID, notification)
        }.isSuccess
        if (!ok) stopSelf()
        if (!ok || watching) return START_NOT_STICKY

        startedAt = SystemClock.elapsedRealtime()
        lastStepAt = startedAt
        clock.resume(startedAt)
        val sensors = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        sensors?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)?.let { sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
        wake = runCatching {
            getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "tileshell:walkwatch")
                .apply { acquire(WATCH_MAX_MS + CHECK_MS) }
        }.getOrNull()
        handler.post(check)
        return START_NOT_STICKY
    }

    override fun onSensorChanged(event: SensorEvent) {
        val count = event.values.firstOrNull() ?: return
        val steps = if (lastCount < 0f) 0 else (count - lastCount).toInt()
        lastCount = count
        if (steps <= 0) return
        lastStepAt = event.timestamp / 1_000_000L
        clock.step(lastStepAt, steps)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun ask() {
        asked = true
        AutoWalk.ask(applicationContext)
        val settings = HealthPrefs.current(this)
        val audible = getSystemService(AudioManager::class.java)?.ringerMode == AudioManager.RINGER_MODE_NORMAL
        if (!settings.askVoice || !audible) return stopSelf()
        voice = WalkAnnouncer(this).also {
            it.say("you have been walking for ${settings.askAfterMin} minutes. tap the notification to start your walk.", CHIME_MS)
        }
        handler.postDelayed(done, SPEAK_MS)
    }

    override fun onDestroy() {
        handler.removeCallbacks(check)
        handler.removeCallbacks(done)
        (getSystemService(Context.SENSOR_SERVICE) as? SensorManager)?.unregisterListener(this)
        voice?.shutdown()
        runCatching { wake?.takeIf { it.isHeld }?.release() }
        super.onDestroy()
    }

    private companion object {
        const val CHANNEL = "walk_watch"
        const val ID = 7424
        const val CHECK_MS = 15_000L
        /** The notification's own sound plays first. */
        const val CHIME_MS = 1_800L
        const val SPEAK_MS = 12_000L
    }
}
