package com.tileshell.feature.livetiles.health

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.tileshell.core.data.StepsPrefs
import com.tileshell.feature.livetiles.resolveSteps
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/**
 * What the water and movement reminders remember: today's glasses, snoozes, "not today", the last nudge and the step
 * clock. Its own prefs file, not in backups (it is a day's log, not a setting).
 */
object ReminderStore {
    private const val PREFS = "tileshell.reminders"
    private fun p(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _glasses = MutableStateFlow(-1)
    /** Glasses logged today. */
    fun glasses(context: Context): StateFlow<Int> {
        if (_glasses.value < 0) _glasses.value = readGlasses(context)
        return _glasses.asStateFlow()
    }

    private fun readGlasses(c: Context): Int {
        val pr = p(c)
        return if (pr.getLong("water_day", -1) == LocalDate.now().toEpochDay()) pr.getInt("water_count", 0) else 0
    }

    fun glassesToday(c: Context): Int = readGlasses(c)

    fun addGlass(c: Context, delta: Int) {
        val next = addGlass(readGlasses(c), delta)
        p(c).edit().putLong("water_day", LocalDate.now().toEpochDay()).putInt("water_count", next).apply()
        _glasses.value = next
    }

    fun waterOffDay(c: Context): Long = p(c).getLong("water_off_day", -1)
    fun moveOffDay(c: Context): Long = p(c).getLong("move_off_day", -1)
    fun setOffToday(c: Context, water: Boolean) {
        p(c).edit().putLong(if (water) "water_off_day" else "move_off_day", LocalDate.now().toEpochDay()).apply()
    }
    fun moveSnoozedUntil(c: Context): Long = p(c).getLong("move_snooze", 0L)
    fun snoozeMove(c: Context, until: Long) { p(c).edit().putLong("move_snooze", until).apply() }
    fun lastNudge(c: Context): Long = p(c).getLong("move_nudge", 0L)
    fun setLastNudge(c: Context, at: Long) { p(c).edit().putLong("move_nudge", at).apply() }
    fun motion(c: Context): Motion { val pr = p(c); return Motion(pr.getInt("m_total", -1), pr.getLong("m_at", 0L), pr.getLong("m_day", -1L)) }
    fun setMotion(c: Context, m: Motion) { p(c).edit().putInt("m_total", m.total).putLong("m_at", m.changedAt).putLong("m_day", m.day).apply() }
}

/**
 * The water and movement reminders. Water: one alarm for the next slot (exact when "alarms & reminders" is allowed,
 * else inexact); the receiver posts and arms the next. Movement: a 15-minute background check of the phone's step
 * counter (Health Connect cannot be read in the background without a permission TileShell does not ask for).
 * Re-armed on boot, on app update, and whenever the hub changes a setting.
 */
object HealthReminders {
    private const val WATER_CHANNEL = "water"
    private const val MOVE_CHANNEL = "movement"
    private const val WATER_ID = 7423
    private const val MOVE_ID = 7424
    const val ACTION_GLASS = "com.tileshell.health.GLASS"
    const val ACTION_SNOOZE_WATER = "com.tileshell.health.SNOOZE_WATER"
    const val ACTION_SNOOZE_MOVE = "com.tileshell.health.SNOOZE_MOVE"
    const val ACTION_OFF_WATER = "com.tileshell.health.OFF_WATER"
    const val ACTION_OFF_MOVE = "com.tileshell.health.OFF_MOVE"
    private const val WORK = "health_move_reminder"

    private fun alarmIntent(c: Context) = PendingIntent.getBroadcast(
        c, WATER_ID, Intent(c, WaterReminderReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun syncAll(context: Context) {
        syncWater(context)
        syncMove(context)
    }

    fun syncWater(context: Context, at: Long? = null) {
        val app = context.applicationContext
        val am = app.getSystemService(AlarmManager::class.java) ?: return
        val s = HealthPrefs.current(app)
        if (!s.waterOn) {
            am.cancel(alarmIntent(app))
            return
        }
        val time = at ?: nextWaterTime(System.currentTimeMillis(), s.activeStartMin, s.activeEndMin, s.waterIntervalMin)
        runCatching {
            if (am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, alarmIntent(app))
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, alarmIntent(app))
        }
    }

    fun syncMove(context: Context) {
        val app = context.applicationContext
        val wm = WorkManager.getInstance(app)
        if (!HealthPrefs.current(app).moveOn) {
            wm.cancelUniqueWork(WORK)
            return
        }
        wm.enqueueUniquePeriodicWork(
            WORK, ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<MoveReminderWorker>(15, TimeUnit.MINUTES).setConstraints(Constraints.Builder().build()).build(),
        )
    }

    private fun canNotify(c: Context) = android.os.Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun action(c: Context, code: Int, action: String, label: String): Notification.Action {
        val pi = PendingIntent.getBroadcast(
            c, code, Intent(c, ReminderActionReceiver::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Action.Builder(null, label, pi).build()
    }

    private fun builder(c: Context, channel: String, title: String, text: String): Notification.Builder {
        val open = c.packageManager.getLaunchIntentForPackage(c.packageName)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val openPi = open?.let { PendingIntent.getActivity(c, WATER_ID, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE) }
        return Notification.Builder(c, channel)
            .setSmallIcon(c.applicationInfo.icon.takeIf { it != 0 } ?: android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title).setContentText(text).setAutoCancel(true).setContentIntent(openPi)
    }

    internal fun postWater(c: Context) {
        if (!canNotify(c)) return
        val nm = c.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(WATER_CHANNEL, "water reminder", NotificationManager.IMPORTANCE_DEFAULT).apply { description = "a nudge to drink water, from the health hub's reminders" })
        val s = HealthPrefs.current(c)
        val n = builder(c, WATER_CHANNEL, "time for a glass of water", waterLine(ReminderStore.glassesToday(c), s.waterGoal, s.glassMl))
            .addAction(action(c, 1, ACTION_GLASS, "drank a glass"))
            .addAction(action(c, 2, ACTION_SNOOZE_WATER, "snooze $SNOOZE_MIN min"))
            .addAction(action(c, 3, ACTION_OFF_WATER, "not today"))
            .build()
        runCatching { nm.notify(WATER_ID, n) }
    }

    internal fun postMove(c: Context, idleMin: Int) {
        if (!canNotify(c)) return
        val nm = c.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(MOVE_CHANNEL, "movement reminder", NotificationManager.IMPORTANCE_DEFAULT).apply { description = "a nudge to move after a long time without steps" })
        val n = builder(c, MOVE_CHANNEL, "time to move", "no steps for $idleMin min")
            .addAction(action(c, 4, ACTION_SNOOZE_MOVE, "snooze $SNOOZE_MIN min"))
            .addAction(action(c, 5, ACTION_OFF_MOVE, "not today"))
            .build()
        runCatching { nm.notify(MOVE_ID, n) }
    }

    internal fun cancelWaterNotification(c: Context) { c.getSystemService(NotificationManager::class.java)?.cancel(WATER_ID) }
    internal fun cancelMoveNotification(c: Context) { c.getSystemService(NotificationManager::class.java)?.cancel(MOVE_ID) }
}

class WaterReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val s = HealthPrefs.current(context)
        if (s.waterOn && waterDue(System.currentTimeMillis(), s.activeStartMin, s.activeEndMin, ReminderStore.glassesToday(context), s.waterGoal, ReminderStore.waterOffDay(context))) {
            HealthReminders.postWater(context)
        }
        HealthReminders.syncWater(context)
    }
}

/** The notification buttons. */
class ReminderActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            HealthReminders.ACTION_GLASS -> {
                ReminderStore.addGlass(context, 1)
                HealthReminders.cancelWaterNotification(context)
            }
            HealthReminders.ACTION_SNOOZE_WATER -> {
                HealthReminders.cancelWaterNotification(context)
                HealthReminders.syncWater(context, System.currentTimeMillis() + SNOOZE_MIN * 60_000L)
            }
            HealthReminders.ACTION_OFF_WATER -> {
                ReminderStore.setOffToday(context, water = true)
                HealthReminders.cancelWaterNotification(context)
            }
            HealthReminders.ACTION_SNOOZE_MOVE -> {
                ReminderStore.snoozeMove(context, System.currentTimeMillis() + SNOOZE_MIN * 60_000L)
                HealthReminders.cancelMoveNotification(context)
            }
            HealthReminders.ACTION_OFF_MOVE -> {
                ReminderStore.setOffToday(context, water = false)
                HealthReminders.cancelMoveNotification(context)
            }
        }
    }
}

class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        HealthReminders.syncAll(context)
        AutoWalk.sync(context)
    }
}

/** Every 15 minutes: read the step counter, move the idle clock, nudge when it has run out. */
class MoveReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val c = applicationContext
        val s = HealthPrefs.current(c)
        if (!s.moveOn) {
            HealthReminders.syncMove(c)
            return Result.success()
        }
        if (ContextCompat.checkSelfPermission(c, Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED) return Result.success()
        val counter = withTimeoutOrNull(5_000L) { readStepCounterOnce(c) } ?: return Result.success()
        val baseline = StepsPrefs.readBaseline(c)
        val day = LocalDate.now().toEpochDay()
        val resolution = resolveSteps(counter, baseline, day)
        if (resolution.newBaseline != baseline) StepsPrefs.saveBaseline(c, resolution.newBaseline)
        val now = System.currentTimeMillis()
        val motion = updateMotion(ReminderStore.motion(c), resolution.stepsToday, now, day)
        ReminderStore.setMotion(c, motion)
        val due = moveDue(
            now, motion, s.idleMin, s.activeStartMin, s.activeEndMin, WalkSession.state.value.running,
            ReminderStore.moveSnoozedUntil(c), ReminderStore.moveOffDay(c), ReminderStore.lastNudge(c),
        )
        if (due) {
            ReminderStore.setLastNudge(c, now)
            HealthReminders.postMove(c, s.idleMin)
        }
        return Result.success()
    }
}
