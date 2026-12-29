package com.tileshell.feature.start

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.RingtoneManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.provider.Settings
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.tileshell.feature.livetiles.deepLink
import com.tileshell.feature.livetiles.nextScreenTimeoutPreset
import com.tileshell.feature.livetiles.openDndSettings
import com.tileshell.feature.livetiles.openWifiSettings
import com.tileshell.feature.livetiles.openWriteSettingsAccess
import com.tileshell.feature.livetiles.rememberBluetoothOn
import com.tileshell.feature.livetiles.rememberDndAccessGranted
import com.tileshell.feature.livetiles.rememberDndOn
import com.tileshell.feature.livetiles.rememberLocationEnabled
import com.tileshell.feature.livetiles.rememberRotationLockOn
import com.tileshell.feature.livetiles.rememberScreenBrightness
import com.tileshell.feature.livetiles.rememberStreamVolume
import com.tileshell.feature.livetiles.rememberScreenTimeoutMs
import com.tileshell.feature.livetiles.rememberWifiEnabled
import com.tileshell.feature.livetiles.rememberWriteSettingsGranted
import com.tileshell.feature.livetiles.screenTimeoutLabel
import com.tileshell.feature.livetiles.setRotationLock
import com.tileshell.feature.livetiles.toggleDnd
import com.tileshell.feature.personalize.PhoneSetting

/**
 * The "device" pivot of the settings list: the device's own settings, with what
 * Android lets a launcher read and switch, using the quick panel's helpers and
 * permissions only. A launcher can't switch radios itself, so those rows open
 * Android's screen. In its own file to keep Start's layout lambda small.
 */
@Composable
internal fun rememberPhoneSettings(): List<PhoneSetting> {
    val context = LocalContext.current
    val wifi = rememberWifiEnabled()
    val bluetooth = rememberBluetoothOn()
    val location = rememberLocationEnabled()
    val dndGranted = rememberDndAccessGranted()
    val dnd = rememberDndOn()
    val canWrite = rememberWriteSettingsGranted()
    val rotationLock = rememberRotationLockOn()
    val (timeoutMs, setTimeoutMs) = rememberScreenTimeoutMs()
    val (brightness, setBrightness) = rememberScreenBrightness()
    val (media, setMedia) = rememberStreamVolume(AudioManager.STREAM_MUSIC)
    val (ring, setRing) = rememberStreamVolume(AudioManager.STREAM_RING)
    val ringtone = rememberRingtone(canWrite)

    fun on(value: Boolean) = if (value) "on" else "off"
    fun screen(action: String): () -> Unit = { openScreen(context, action) }
    val wifiScreen = screen(Settings.ACTION_WIFI_SETTINGS)
    val bluetoothScreen = screen(Settings.ACTION_BLUETOOTH_SETTINGS)
    val locationScreen = screen(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
    val dndScreen: () -> Unit = { openDndSettings(context) }
    val display = screen(Settings.ACTION_DISPLAY_SETTINGS)
    val sound = screen(Settings.ACTION_SOUND_SETTINGS)

    // Android lets no launcher switch wi-fi, bluetooth or location: their switch
    // shows the state, and a tap opens the screen (or panel) that changes it.
    return listOf(
        PhoneSetting("wifi", "wi-fi", on(wifi), on = wifi, onHold = wifiScreen) { openWifiSettings(context) },
        PhoneSetting("bluetooth", "bluetooth", on(bluetooth), on = bluetooth, onHold = bluetoothScreen, onClick = bluetoothScreen),
        PhoneSetting("location", "location", on(location), on = location, onHold = locationScreen, onClick = locationScreen),
        PhoneSetting(
            "dnd",
            "do not disturb",
            if (dndGranted) on(dnd) else "tap to allow",
            on = dnd,
            onHold = dndScreen,
        ) {
            if (dndGranted) toggleDnd(context, !dnd) else openDndSettings(context)
        },
        PhoneSetting(
            "timeout",
            "screen timeout",
            if (canWrite) "${screenTimeoutLabel(timeoutMs)}, tap to change" else "tap to allow",
            onHold = display,
        ) {
            if (canWrite) setTimeoutMs(nextScreenTimeoutPreset(timeoutMs)) else openWriteSettingsAccess(context)
        },
        PhoneSetting(
            "rotation",
            "rotation lock",
            if (canWrite) on(rotationLock) else "tap to allow",
            on = rotationLock,
            onHold = display,
        ) {
            if (canWrite) setRotationLock(context, !rotationLock) else openWriteSettingsAccess(context)
        },
        if (canWrite) {
            // Never all the way to black.
            PhoneSetting(
                "brightness", "brightness", "",
                level = brightness, onLevel = { setBrightness(it.coerceAtLeast(0.02f)) }, onHold = display,
            )
        } else {
            PhoneSetting("brightness", "brightness", "tap to allow", onHold = display) { openWriteSettingsAccess(context) }
        },
        PhoneSetting("media", "media volume", "", level = media, onLevel = setMedia, onHold = sound),
        PhoneSetting("ring", "ring volume", "", level = ring, onLevel = setRing, onHold = sound),
        PhoneSetting("ringtone", "ringtone", ringtone.first, onHold = sound, onClick = ringtone.second),
        PhoneSetting("all", "android settings", "all the phone's other settings") {
            openScreen(context, Settings.ACTION_SETTINGS)
        },
    )
}

/**
 * The phone's ringtone: its name, and a tap that opens Android's picker. Saving
 * the pick needs "modify system settings"; without it the sound screen opens.
 */
@Composable
private fun rememberRingtone(canWrite: Boolean): Pair<String, () -> Unit> {
    val context = LocalContext.current
    fun current(): android.net.Uri? =
        runCatching { RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_RINGTONE) }.getOrNull()
    var uri by remember { mutableStateOf(current()) }
    val name = remember(uri) {
        if (uri == null) {
            "silent"
        } else {
            runCatching { RingtoneManager.getRingtone(context, uri)?.getTitle(context) }.getOrNull() ?: "choose"
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            @Suppress("DEPRECATION")
            val picked = result.data?.getParcelableExtra<android.net.Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            runCatching { RingtoneManager.setActualDefaultRingtoneUri(context, RingtoneManager.TYPE_RINGTONE, picked) }
            uri = current()
        }
    }
    return name to {
        if (canWrite) {
            val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_RINGTONE)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, uri)
            runCatching { picker.launch(intent) }.onFailure { openScreen(context, Settings.ACTION_SOUND_SETTINGS) }
        } else {
            openScreen(context, Settings.ACTION_SOUND_SETTINGS)
        }
    }
}

/** Some phones lack a screen or two; say so rather than doing nothing. */
private fun openScreen(context: Context, action: String) {
    runCatching { context.startActivity(Intent(action)) }.onFailure {
        deepLink(context, Settings.ACTION_SETTINGS)
        Toast.makeText(context, "this phone has no separate screen for that", Toast.LENGTH_SHORT).show()
    }
}
