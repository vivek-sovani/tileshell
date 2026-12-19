package com.tileshell.feature.livetiles.health

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What the owner chose for Health Connect. */
data class HealthConnectChoices(
    /** Kinds of data to read. All on once connected, each can be switched off. */
    val types: Set<HcType> = HcType.entries.toSet(),
    /** Save TileShell walks to Health Connect as exercise sessions (decision 3: on after connecting). */
    val saveWalks: Boolean = true,
    /** Package whose steps count instead of Health Connect's merged count; "" = the merged count. */
    val pinnedStepsSource: String = "",
)

/**
 * The choices live in their own prefs file, not in `tileshell.prefs`: nothing about Health Connect
 * goes into backups (decision 5), and a restored backup must not claim a connection the new
 * phone has not agreed to. What is connected is always read from Health Connect's own grants.
 */
object HealthConnectPrefs {
    private const val PREFS = "tileshell.healthconnect"
    private const val KEY_TYPES = "types"
    private const val KEY_SAVE_WALKS = "save_walks"
    private const val KEY_PINNED = "steps_source"

    private val _choices = MutableStateFlow<HealthConnectChoices?>(null)

    fun choices(context: Context): StateFlow<HealthConnectChoices?> {
        if (_choices.value == null) _choices.value = read(context)
        return _choices.asStateFlow()
    }

    fun current(context: Context): HealthConnectChoices = _choices.value ?: read(context).also { _choices.value = it }

    fun update(context: Context, transform: (HealthConnectChoices) -> HealthConnectChoices) {
        val next = transform(current(context))
        prefs(context).edit()
            .putString(KEY_TYPES, encodeTypes(next.types))
            .putBoolean(KEY_SAVE_WALKS, next.saveWalks)
            .putString(KEY_PINNED, next.pinnedStepsSource)
            .apply()
        _choices.value = next
    }

    private fun read(context: Context): HealthConnectChoices {
        val p = prefs(context)
        return HealthConnectChoices(
            types = decodeTypes(p.getString(KEY_TYPES, null)),
            saveWalks = p.getBoolean(KEY_SAVE_WALKS, true),
            pinnedStepsSource = p.getString(KEY_PINNED, "").orEmpty(),
        )
    }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

internal fun encodeTypes(types: Set<HcType>): String = HcType.entries.filter { it in types }.joinToString(",") { it.name }

/** Unknown names are ignored; nothing stored yet (null) means every kind is on. */
internal fun decodeTypes(raw: String?): Set<HcType> {
    if (raw == null) return HcType.entries.toSet()
    return raw.split(',').mapNotNull { name -> HcType.entries.firstOrNull { it.name == name } }.toSet()
}


/**
 * Which health tiles show the heart rate line (decision 5: a per-tile switch, off by default, because the tile is
 * visible to anyone who looks at the phone). Kept with the other Health Connect choices, so not in backups.
 */
object HealthTileHeart {
    private const val PREFS = "tileshell.healthconnect"
    private const val KEY = "heart_tiles"
    private val _ids = MutableStateFlow<Set<String>?>(null)

    fun ids(context: Context): StateFlow<Set<String>?> {
        if (_ids.value == null) _ids.value = read(context)
        return _ids.asStateFlow()
    }

    fun isOn(context: Context, tileId: String): Boolean = tileId in (_ids.value ?: read(context).also { _ids.value = it })

    fun toggle(context: Context, tileId: String) {
        val now = _ids.value ?: read(context)
        val next = if (tileId in now) now - tileId else now + tileId
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putStringSet(KEY, next).apply()
        _ids.value = next
    }

    private fun read(context: Context): Set<String> =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getStringSet(KEY, emptySet()).orEmpty().toSet()
}
