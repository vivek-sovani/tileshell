package com.tileshell.feature.livetiles.health

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class HealthSettings(
    /** Steps a day to aim for. */
    val goal: Int = DEFAULT_GOAL,
    /** Height, for the distance estimate. */
    val heightCm: Int = DEFAULT_HEIGHT_CM,
    /** Body weight, for the calorie estimate. */
    val weightKg: Int = DEFAULT_WEIGHT_KG,
    /** Bedtime reminder, minutes after midnight; -1 = off. */
    val bedtimeMinute: Int = -1,
    /** At each kilometre (mile) of a walk: 0 nothing, 1 a beep, 2 a beep and the time said aloud. */
    val kmAlert: Int = 2,
    /** Record a walk's route with GPS (needs the location permission; the walk works without it). */
    val recordRoute: Boolean = true,
    /** Walk details draw OpenStreetMap tiles under the route (fetched when a walk is opened). */
    val mapTiles: Boolean = true,
    /** A walk ends by itself after this many minutes without a step; 0 = never. */
    val autoStopMin: Int = DEFAULT_AUTO_STOP_MIN,
    /** Minutes of walking after which a notification with a sound offers to start a walk; 0 = off (the default). */
    val askAfterMin: Int = 0,
    /** The offer is also spoken aloud (off by default). */
    val askVoice: Boolean = false,
    /** Water reminders (off by default): every [waterIntervalMin] inside the active hours, until [waterGoal] glasses. */
    val waterOn: Boolean = false,
    val waterIntervalMin: Int = DEFAULT_WATER_INTERVAL_MIN,
    val waterGoal: Int = DEFAULT_GLASSES_GOAL,
    val glassMl: Int = DEFAULT_GLASS_ML,
    /** Movement reminder (off by default): after [idleMin] minutes without a step inside the active hours. */
    val moveOn: Boolean = false,
    val idleMin: Int = DEFAULT_IDLE_MIN,
    /** Active hours for both reminders, minutes after midnight. */
    val activeStartMin: Int = DEFAULT_ACTIVE_START,
    val activeEndMin: Int = DEFAULT_ACTIVE_END,
)

/** The health hub's settings, in `tileshell.prefs` (so a backup carries them). */
object HealthPrefs {
    private const val PREFS = "tileshell.prefs"
    const val KEY_GOAL = "health_goal"
    const val KEY_HEIGHT = "health_height_cm"
    const val KEY_WEIGHT = "health_weight_kg"
    const val KEY_BEDTIME = "health_bedtime_min"
    const val KEY_KM_ALERT = "health_km_alert"
    const val KEY_ROUTE = "health_route"
    const val KEY_MAP = "health_map_tiles"
    const val KEY_AUTO_STOP = "health_auto_stop_min"
    const val KEY_ASK_AFTER = "health_ask_after_min"
    const val KEY_ASK_VOICE = "health_ask_voice"
    const val KEY_WATER_ON = "health_water_on"
    const val KEY_WATER_INTERVAL = "health_water_interval_min"
    const val KEY_WATER_GOAL = "health_water_goal"
    const val KEY_GLASS_ML = "health_glass_ml"
    const val KEY_MOVE_ON = "health_move_on"
    const val KEY_IDLE_MIN = "health_idle_min"
    const val KEY_ACTIVE_START = "health_active_start"
    const val KEY_ACTIVE_END = "health_active_end"
    /** Set once the location question has been put, so a walk never asks twice. */
    const val KEY_ROUTE_ASKED = "health_route_asked"
    const val MIN_GOAL = 1_000
    const val MAX_GOAL = 30_000

    private val _settings = MutableStateFlow<HealthSettings?>(null)

    fun settings(context: Context): StateFlow<HealthSettings?> {
        if (_settings.value == null) _settings.value = read(context)
        return _settings.asStateFlow()
    }

    fun current(context: Context): HealthSettings = _settings.value ?: read(context).also { _settings.value = it }

    /** Re-reads the stored values (after a backup restore wrote them). */
    fun reload(context: Context) {
        _settings.value = read(context)
    }

    fun update(context: Context, transform: (HealthSettings) -> HealthSettings) {
        val next = transform(current(context)).let { it.copy(goal = it.goal.coerceIn(MIN_GOAL, MAX_GOAL), heightCm = it.heightCm.coerceIn(100, 230), weightKg = it.weightKg.coerceIn(30, 200), bedtimeMinute = it.bedtimeMinute.coerceIn(-1, 1439), kmAlert = it.kmAlert.coerceIn(0, 2), autoStopMin = it.autoStopMin.coerceIn(0, 60), askAfterMin = it.askAfterMin.coerceIn(0, 30), waterIntervalMin = it.waterIntervalMin.coerceIn(15, 480), waterGoal = it.waterGoal.coerceIn(1, 30), glassMl = it.glassMl.coerceIn(100, 1000), idleMin = it.idleMin.coerceIn(15, 240), activeStartMin = it.activeStartMin.coerceIn(0, 1439), activeEndMin = it.activeEndMin.coerceIn(0, 1439)) }
        prefs(context).edit().putInt(KEY_GOAL, next.goal).putInt(KEY_HEIGHT, next.heightCm).putInt(KEY_WEIGHT, next.weightKg).putInt(KEY_BEDTIME, next.bedtimeMinute).putInt(KEY_KM_ALERT, next.kmAlert).putBoolean(KEY_ROUTE, next.recordRoute).putBoolean(KEY_MAP, next.mapTiles).putInt(KEY_AUTO_STOP, next.autoStopMin)
            .putInt(KEY_ASK_AFTER, next.askAfterMin).putBoolean(KEY_ASK_VOICE, next.askVoice).putBoolean(KEY_WATER_ON, next.waterOn).putInt(KEY_WATER_INTERVAL, next.waterIntervalMin).putInt(KEY_WATER_GOAL, next.waterGoal).putInt(KEY_GLASS_ML, next.glassMl)
            .putBoolean(KEY_MOVE_ON, next.moveOn).putInt(KEY_IDLE_MIN, next.idleMin).putInt(KEY_ACTIVE_START, next.activeStartMin).putInt(KEY_ACTIVE_END, next.activeEndMin).apply()
        _settings.value = next
    }

    private fun read(context: Context): HealthSettings {
        val p = prefs(context)
        return HealthSettings(goal = p.getInt(KEY_GOAL, DEFAULT_GOAL), heightCm = p.getInt(KEY_HEIGHT, DEFAULT_HEIGHT_CM), weightKg = p.getInt(KEY_WEIGHT, DEFAULT_WEIGHT_KG), bedtimeMinute = p.getInt(KEY_BEDTIME, -1), kmAlert = p.getInt(KEY_KM_ALERT, 2), recordRoute = p.getBoolean(KEY_ROUTE, true), mapTiles = p.getBoolean(KEY_MAP, true), autoStopMin = p.getInt(KEY_AUTO_STOP, DEFAULT_AUTO_STOP_MIN),
            askAfterMin = p.getInt(KEY_ASK_AFTER, 0), askVoice = p.getBoolean(KEY_ASK_VOICE, false),
            waterOn = p.getBoolean(KEY_WATER_ON, false), waterIntervalMin = p.getInt(KEY_WATER_INTERVAL, DEFAULT_WATER_INTERVAL_MIN), waterGoal = p.getInt(KEY_WATER_GOAL, DEFAULT_GLASSES_GOAL), glassMl = p.getInt(KEY_GLASS_ML, DEFAULT_GLASS_ML),
            moveOn = p.getBoolean(KEY_MOVE_ON, false), idleMin = p.getInt(KEY_IDLE_MIN, DEFAULT_IDLE_MIN), activeStartMin = p.getInt(KEY_ACTIVE_START, DEFAULT_ACTIVE_START), activeEndMin = p.getInt(KEY_ACTIVE_END, DEFAULT_ACTIVE_END))
    }

    fun routeAsked(context: Context): Boolean = prefs(context).getBoolean(KEY_ROUTE_ASKED, false)

    fun setRouteAsked(context: Context, asked: Boolean) {
        prefs(context).edit().putBoolean(KEY_ROUTE_ASKED, asked).apply()
    }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

/** The health tile's app marks (`health_tile_apps`). */
object HealthTileMarks : com.tileshell.feature.livetiles.shopping.HubTileMarks("health_tile_apps")
