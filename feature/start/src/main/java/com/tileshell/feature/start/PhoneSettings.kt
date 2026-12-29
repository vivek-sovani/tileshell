package com.tileshell.feature.start

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.tileshell.feature.livetiles.deepLink
import com.tileshell.feature.livetiles.nextScreenTimeoutPreset
import com.tileshell.feature.livetiles.openDndSettings
import com.tileshell.feature.livetiles.openWifiSettings
import com.tileshell.feature.livetiles.openWriteSettingsAccess
import com.tileshell.feature.livetiles.rememberAirplaneModeOn
import com.tileshell.feature.livetiles.rememberBluetoothOn
import com.tileshell.feature.livetiles.rememberDndAccessGranted
import com.tileshell.feature.livetiles.rememberDndOn
import com.tileshell.feature.livetiles.rememberLocationEnabled
import com.tileshell.feature.livetiles.rememberRotationLockOn
import com.tileshell.feature.livetiles.rememberScreenTimeoutMs
import com.tileshell.feature.livetiles.rememberTorchOn
import com.tileshell.feature.livetiles.rememberWifiEnabled
import com.tileshell.feature.livetiles.rememberWriteSettingsGranted
import com.tileshell.feature.livetiles.screenTimeoutLabel
import com.tileshell.feature.livetiles.setRotationLock
import com.tileshell.feature.livetiles.toggleDnd
import com.tileshell.feature.personalize.PhoneSetting

/**
 * The "phone" pivot of the settings list: the device's own settings, with what
 * Android lets a launcher read and switch, using the quick panel's helpers and
 * permissions only. A launcher can't switch radios itself, so those rows open
 * Android's screen. In its own file to keep Start's layout lambda small.
 */
@Composable
internal fun rememberPhoneSettings(): List<PhoneSetting> {
    val context = LocalContext.current
    val wifi = rememberWifiEnabled()
    val bluetooth = rememberBluetoothOn()
    val airplane = rememberAirplaneModeOn()
    val location = rememberLocationEnabled()
    val (torch, toggleTorch) = rememberTorchOn()
    val dndGranted = rememberDndAccessGranted()
    val dnd = rememberDndOn()
    val canWrite = rememberWriteSettingsGranted()
    val rotationLock = rememberRotationLockOn()
    val (timeoutMs, setTimeoutMs) = rememberScreenTimeoutMs()

    fun on(value: Boolean) = if (value) "on" else "off"
    fun open(id: String, title: String, value: String, action: String) =
        PhoneSetting(id, title, value) { openScreen(context, action) }

    return listOfNotNull(
        PhoneSetting("wifi", "wi-fi", on(wifi)) { openWifiSettings(context) },
        open("bluetooth", "bluetooth", on(bluetooth), Settings.ACTION_BLUETOOTH_SETTINGS),
        open("mobile", "mobile network", "sim, mobile data, roaming", Settings.ACTION_DATA_ROAMING_SETTINGS),
        open("airplane", "airplane mode", on(airplane), Settings.ACTION_AIRPLANE_MODE_SETTINGS),
        open("hotspot", "hotspot & connections", "tethering and other networks", Settings.ACTION_WIRELESS_SETTINGS),
        if (context.packageManager.hasSystemFeature(PackageManager.FEATURE_NFC)) {
            open("nfc", "nfc", "tap to pay and share", Settings.ACTION_NFC_SETTINGS)
        } else {
            null
        },
        open("vpn", "vpn", "private networks", Settings.ACTION_VPN_SETTINGS),
        open("cast", "cast", "show the screen on a tv", Settings.ACTION_CAST_SETTINGS),
        open("location", "location", on(location), Settings.ACTION_LOCATION_SOURCE_SETTINGS),
        PhoneSetting("flashlight", "flashlight", "${on(torch)}, tap to switch") { toggleTorch() },
        PhoneSetting("dnd", "do not disturb", if (dndGranted) "${on(dnd)}, tap to switch" else "open settings") {
            if (dndGranted) toggleDnd(context, !dnd) else openDndSettings(context)
        },
        PhoneSetting("rotation", "rotation lock", if (canWrite) "${on(rotationLock)}, tap to switch" else "tap to allow") {
            if (canWrite) setRotationLock(context, !rotationLock) else openWriteSettingsAccess(context)
        },
        PhoneSetting(
            "timeout",
            "screen timeout",
            if (canWrite) "${screenTimeoutLabel(timeoutMs)}, tap to change" else "tap to allow",
        ) {
            if (canWrite) setTimeoutMs(nextScreenTimeoutPreset(timeoutMs)) else openWriteSettingsAccess(context)
        },
        open("display", "display", "brightness, dark mode, text size", Settings.ACTION_DISPLAY_SETTINGS),
        open("sound", "sound", "volume, ringtone, vibration", Settings.ACTION_SOUND_SETTINGS),
        open("battery", "battery saver", "save power", Settings.ACTION_BATTERY_SAVER_SETTINGS),
        open("storage", "storage", "space used and free", Settings.ACTION_INTERNAL_STORAGE_SETTINGS),
        open("apps", "apps", "installed apps", Settings.ACTION_APPLICATION_SETTINGS),
        if (Build.VERSION.SDK_INT >= 28) {
            open("datausage", "data usage", "how much each app uses", Settings.ACTION_DATA_USAGE_SETTINGS)
        } else {
            null
        },
        open("security", "security", "screen lock, fingerprint", Settings.ACTION_SECURITY_SETTINGS),
        open("accounts", "accounts & sync", "google and other accounts", Settings.ACTION_SYNC_SETTINGS),
        open("language", "language", "phone language", Settings.ACTION_LOCALE_SETTINGS),
        open("datetime", "date & time", "clock and time zone", Settings.ACTION_DATE_SETTINGS),
        open("all", "all settings", "the phone's settings app", Settings.ACTION_SETTINGS),
    )
}

/** Some phones lack a screen or two; say so rather than doing nothing. */
private fun openScreen(context: Context, action: String) {
    runCatching { context.startActivity(android.content.Intent(action)) }.onFailure {
        deepLink(context, Settings.ACTION_SETTINGS)
        Toast.makeText(context, "this phone has no separate screen for that", Toast.LENGTH_SHORT).show()
    }
}
