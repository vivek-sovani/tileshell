package com.tileshell.feature.livetiles.health

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import com.tileshell.core.data.StepsPrefs
import com.tileshell.feature.livetiles.Units

/**
 * Keeps a walk counting with the screen off: a foreground service of type `health` with an ongoing "walking"
 * notification (time, steps, distance). The sensors themselves are [WalkSession]'s; this only holds the process and
 * keeps the notification current (every few seconds). It stops itself when the walk ends.
 */
class WalkService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            if (!WalkSession.state.value.running) {
                stopSelf()
                return
            }
            runCatching { getSystemService(NotificationManager::class.java).notify(ID, build()) }
            handler.postDelayed(this, 5_000L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            WalkSession.stop(this)
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_PAUSE || intent?.action == ACTION_RESUME) {
            if (intent.action == ACTION_PAUSE) WalkSession.pause(this) else WalkSession.resume(this)
            runCatching { getSystemService(NotificationManager::class.java).notify(ID, build()) }
            return START_NOT_STICKY
        }
        // A tap on the walking prompt. A start from a notification may use location, so the route records too.
        if (intent?.action == ACTION_DETECTED) WalkSession.start(this)
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "walking", NotificationManager.IMPORTANCE_LOW).apply {
            description = "shown while a walk is being counted"
            setShowBadge(false)
        })
        val ok = runCatching {
            // Health, and location too while a route is being recorded (needs the fine location grant).
            if (Build.VERSION.SDK_INT >= 29) {
                val type = ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH or
                    if (WalkSession.canRoute(this) && HealthPrefs.current(this).recordRoute) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
                startForeground(ID, build(), type)
            } else startForeground(ID, build())
        }.isSuccess
        if (!ok || !WalkSession.state.value.running) {
            if (!ok) WalkSession.stop(this)
            stopSelf()
            return START_NOT_STICKY
        }
        handler.removeCallbacks(tick)
        handler.postDelayed(tick, 5_000L)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        // The system ended the service: do not leave a walk running with nothing holding the process.
        if (WalkSession.state.value.running) WalkSession.stop(this)
        super.onDestroy()
    }

    private fun build(): Notification {
        val s = WalkSession.state.value
        val km = s.meters / 1000.0
        val base = "${clockDuration(WalkSession.elapsedMs())} · ${s.steps} steps · ${Units.distance(km)}"
        val text = idleNote(WalkSession.idleMs(), WalkSession.autoStopMinutes())?.let { "$base\n$it" } ?: base
        val open = packageManager.getLaunchIntentForPackage(packageName)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val openPi = open?.let { PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE) }
        val stopPi = PendingIntent.getService(
            this, 1, Intent(this, WalkService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val pausePi = PendingIntent.getService(
            this, 2, Intent(this, WalkService::class.java).setAction(if (s.paused) ACTION_RESUME else ACTION_PAUSE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(applicationInfo.icon.takeIf { it != 0 } ?: android.R.drawable.ic_menu_directions)
            .setContentTitle(if (s.paused) "walk paused" else "walking")
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPi)
            .addAction(Notification.Action.Builder(null, if (s.paused) "resume" else "pause", pausePi).build())
            .addAction(Notification.Action.Builder(null, "stop", stopPi).build())
            .build()
    }

    companion object {
        private const val CHANNEL = "walk"
        private const val ID = 7421
        const val ACTION_DETECTED = "com.tileshell.walk.DETECTED"
        const val ACTION_STOP = "com.tileshell.walk.STOP"
        const val ACTION_PAUSE = "com.tileshell.walk.PAUSE"
        const val ACTION_RESUME = "com.tileshell.walk.RESUME"
        private const val ENDED_ID = 7422

        /**
         * Left behind when a walk ended by itself after [minutes] without a step: what was saved, and a tap opens
         * TileShell. Dismissable, on the same quiet channel as the walk.
         */
        fun notifyAutoStopped(context: Context, walk: Walk, minutes: Int) {
            val app = context.applicationContext
            val (title, text) = autoStopSummary(walk, minutes, Units.distance(walk.meters / 1000.0))
            val open = app.packageManager.getLaunchIntentForPackage(app.packageName)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val openPi = open?.let { PendingIntent.getActivity(app, 3, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE) }
            val saved = walk.steps > 0 || walk.activeMs > 60_000L
            runCatching {
                val nm = app.getSystemService(NotificationManager::class.java)
                nm.createNotificationChannel(NotificationChannel(CHANNEL, "walking", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
                nm.notify(
                    ENDED_ID,
                    Notification.Builder(app, CHANNEL)
                        .setSmallIcon(app.applicationInfo.icon.takeIf { it != 0 } ?: android.R.drawable.ic_menu_directions)
                        .setContentTitle(title)
                        .setContentText(if (saved) text else "nothing was counted, so it was not saved")
                        .setAutoCancel(true)
                        .setContentIntent(openPi)
                        .build(),
                )
            }
        }
    }
}
