package com.tileshell.feature.personalize

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import kotlin.math.roundToInt
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tileshell.core.design.ColorTokens
import com.tileshell.core.design.LumiaSwitch
import com.tileshell.core.design.TileIcons
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size

/** The line icon beside each row of the settings list and the device page, by title. */
internal val SETTINGS_ICONS: Map<String, String> = mapOf(
    "device" to "phone", "theme" to "palette", "start" to "home",
    "live tiles" to "widgets", "refresh rates" to "refresh", "glance & news" to "newshub",
    "live photos" to "photos", "category folders" to "folder", "hidden apps" to "eyeoff",
    "permissions" to "lock", "keyboard" to "keyboard", "home app & quick tile" to "toggles",
    "backups & reset" to "cloud", "help & about" to "help",
    "home & icons" to "app", "tiles" to "widgets", "app list" to "tasks", "dock" to "panel",
    "lock & status bar" to "lock",
    "wi-fi" to "wifi", "bluetooth" to "bluetooth", "location" to "maps", "do not disturb" to "dnd",
    "screen timeout" to "clock", "rotation lock" to "rotate", "brightness" to "brightness",
    "media volume" to "music", "ring volume" to "volume", "ringtone" to "bell", "android settings" to "settings",
)

/** One line of the settings list: a title over what it is set to now. */
internal class SettingsRow(
    val title: String,
    val value: String,
    /** 0..1 when the row is a slider (brightness, volume) rather than something to open. */
    val level: Float? = null,
    val onLevel: (Float) -> Unit = {},
    /** Non-null: an on / off switch at the right. */
    val on: Boolean? = null,
    /** A long press, to the setting's own screen. */
    val onHold: (() -> Unit)? = null,
    /** Non-empty: a list box, [value] the current choice. */
    val choices: List<String> = emptyList(),
    val onChoose: (Int) -> Unit = {},
    val onClick: () -> Unit,
) {
    constructor(title: String, value: String, onClick: () -> Unit) : this(title, value, null, {}, null, null, emptyList(), {}, onClick)
}

/** The one title every settings screen wears, so they all match. */
@Composable
internal fun SettingsPageTitle(
    title: String,
    tokens: ColorTokens,
    modifier: Modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 10.dp),
) {
    Text(
        title,
        color = tokens.fg,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        fontWeight = FontWeight.ExtraLight,
        modifier = modifier,
    )
}

/** The small capital line above a settings title, as on Windows Phone. */
@Composable
internal fun SettingsCaption(tokens: ColorTokens) {
    Text(
        "TILESHELL",
        color = tokens.fg,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 20.dp, top = 14.dp),
    )
}

/** The Windows Phone settings screen: the title, the search box and one plain list. */
@Composable
internal fun SettingsList(
    rows: List<SettingsRow>,
    accent: Color,
    tokens: ColorTokens,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        SettingsCaption(tokens)
        SettingsPageTitle("settings", tokens)
        SettingSearchBox(tokens, onSearch)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            SettingsRows(rows, accent, tokens)
        }
    }
}

/** The rows of the settings list, and of the device page. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SettingsRows(rows: List<SettingsRow>, accent: Color, tokens: ColorTokens) {
    rows.forEach { row ->
        SettingsIconRow(SETTINGS_ICONS[row.title], accent) {
            if (row.level != null) {
                CompositionLocalProvider(LocalSettingStyle provides SettingStyle(accent, tokens)) {
                    SettingSlider(row.title, row.level, 0f..1f, { "${(it * 100).roundToInt()}%" }, row.onLevel, onHold = row.onHold)
                }
                return@SettingsIconRow
            }
            if (row.choices.isNotEmpty()) {
                CompositionLocalProvider(LocalSettingStyle provides SettingStyle(accent, tokens)) {
                    SettingChoice(
                        row.title,
                        row.choices.mapIndexed { index, text -> index to text },
                        row.choices.indexOf(row.value),
                        unmatched = row.value,
                        onHold = row.onHold,
                        onPick = row.onChoose,
                    )
                }
                return@SettingsIconRow
            }
            // Sliders and list boxes mark their own place for search; a plain row is marked here.
            SettingAnchor(row.title, accent) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onLongClickLabel = row.onHold?.let { "open ${row.title} settings" },
                            onLongClick = row.onHold,
                            onClick = row.onClick,
                        )
                        .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(row.title, color = tokens.fg, fontSize = SettingSizes.ROW, fontWeight = FontWeight.Light)
                        Text(row.value, color = tokens.fgDim, fontSize = 13.sp)
                    }
                    if (row.on != null) LumiaSwitch(row.on, accent, tokens) { row.onClick() }
                }
            }
        }
    }
}

/**
 * [content] with [icon] at its left. The content keeps its own 20dp padding, so
 * with an icon that padding is the gap between the two; a slider or list box
 * has its label level with the icon.
 */
@Composable
private fun SettingsIconRow(icon: String?, accent: Color, content: @Composable () -> Unit) {
    if (icon == null) {
        content()
        return
    }
    Row(modifier = Modifier.fillMaxWidth()) {
        Icon(
            TileIcons[icon],
            contentDescription = null,
            tint = accent,
            modifier = Modifier.padding(start = 20.dp, top = 14.dp).size(SettingSizes.ICON),
        )
        Column(modifier = Modifier.weight(1f)) { content() }
    }
}
