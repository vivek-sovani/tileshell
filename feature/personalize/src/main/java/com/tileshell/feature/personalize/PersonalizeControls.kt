package com.tileshell.feature.personalize

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tileshell.core.design.ColorTokens
import com.tileshell.core.design.LumiaSwitch

/*
 * The controls every settings page is built from, so they line up: one left edge
 * (20dp), one small grey label above each setting, one hint size, Windows Phone's
 * list box, "On / Off" switch, square slider and bordered button. Each control is
 * also a place search can jump to, under its label.
 */

internal class SettingStyle(val accent: Color, val tokens: ColorTokens)

internal val LocalSettingStyle = staticCompositionLocalOf<SettingStyle> { error("no setting style") }

/** The one set of sizes settings text and pictures come in (page titles are 34sp). */
internal object SettingSizes {
    val PIVOT = 22.sp
    val ROW = 20.sp
    val VALUE = 17.sp
    val LABEL = 14.sp
    val NOTE = 13.sp
    val PICTURE = 28.dp
    val ICON = 24.dp
}

private val EDGE = 20.dp
private val GAP = 18.dp

/** One setting: its label, what [content] draws, and at most a short hint. */
@Composable
internal fun SettingBlock(
    label: String?,
    hint: String? = null,
    anchor: String? = label,
    content: @Composable () -> Unit,
) {
    val style = LocalSettingStyle.current
    val body: @Composable () -> Unit = {
        Column(modifier = Modifier.fillMaxWidth().padding(start = EDGE, end = EDGE, top = GAP)) {
            if (label != null) {
                Text(label, color = style.tokens.fgDim, fontSize = SettingSizes.LABEL, modifier = Modifier.padding(bottom = 6.dp))
            }
            content()
            if (hint != null) SettingHint(hint, Modifier.padding(top = 6.dp))
        }
    }
    if (anchor == null) body() else SettingAnchor(anchor, style.accent, body)
}

@Composable
internal fun SettingHint(text: String, modifier: Modifier = Modifier) {
    Text(text, color = LocalSettingStyle.current.tokens.fgDim, fontSize = SettingSizes.NOTE, lineHeight = 17.sp, modifier = modifier)
}

/**
 * Windows Phone's list box: the current choice in a bordered box; a tap opens all
 * the choices in place, a pick closes it. [swatch] draws a colour before a choice.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun <T> SettingChoice(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    hint: String? = null,
    anchor: String = label,
    swatch: (T) -> Color? = { null },
    /** Shown when [selected] is none of the options. */
    unmatched: String = "",
    onHold: (() -> Unit)? = null,
    onPick: (T) -> Unit,
) {
    val style = LocalSettingStyle.current
    val tokens = style.tokens
    var open by remember { mutableStateOf(false) }
    SettingBlock(label, hint, anchor) {
        if (!open) {
            ChoiceLine(
                options.firstOrNull { it.first == selected }?.second ?: unmatched,
                swatch(selected),
                tokens.fg,
                Modifier
                    .border(2.dp, tokens.fgDim)
                    .combinedClickable(
                        onClickLabel = "choose $label",
                        role = Role.DropdownList,
                        onLongClickLabel = onHold?.let { "open $label settings" },
                        onLongClick = onHold,
                    ) { open = true },
            )
        } else {
            // Inverted while open, as Windows Phone's was.
            Column(modifier = Modifier.fillMaxWidth().background(tokens.fg)) {
                options.forEach { (value, text) ->
                    ChoiceLine(
                        text,
                        swatch(value),
                        if (value == selected) style.accent else tokens.bg,
                        Modifier
                            .clickable {
                                open = false
                                if (value != selected) onPick(value)
                            }
                            .semantics { this.selected = value == selected },
                    )
                }
            }
        }
    }
}

@Composable
private fun ChoiceLine(text: String, swatch: Color?, color: Color, modifier: Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        if (swatch != null) {
            Box(Modifier.size(16.dp).background(swatch))
            Spacer(Modifier.width(10.dp))
        }
        Text(text, color = color, fontSize = SettingSizes.VALUE, fontWeight = FontWeight.Light, maxLines = 1)
    }
}

/** A label over "On" or "Off", with the switch at the right. */
@Composable
internal fun SettingSwitch(label: String, on: Boolean, hint: String? = null, onChange: (Boolean) -> Unit) {
    val style = LocalSettingStyle.current
    SettingBlock(label, hint) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Switch) { onChange(!on) }
                .semantics { stateDescription = "$label ${if (on) "on" else "off"}" },
        ) {
            Text(
                if (on) "On" else "Off",
                color = style.tokens.fg,
                fontSize = SettingSizes.VALUE,
                fontWeight = FontWeight.Light,
                modifier = Modifier.weight(1f),
            )
            LumiaSwitch(on, style.accent, style.tokens, onChange)
        }
    }
}

/** A label and its value on one line over a square track and thumb. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
internal fun SettingSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    format: (Float) -> String,
    onChange: (Float) -> Unit,
    onHold: (() -> Unit)? = null,
) {
    val style = LocalSettingStyle.current
    // A local draft so the thumb follows the finger while the saved value is debounced.
    var draft by remember(value) { mutableFloatStateOf(value) }
    SettingBlock(label = null, anchor = label) {
        Row(
            modifier = Modifier.fillMaxWidth().then(
                if (onHold == null) {
                    Modifier
                } else {
                    Modifier.combinedClickable(onLongClickLabel = "open $label settings", onLongClick = onHold, onClick = {})
                },
            ),
        ) {
            Text(label, color = style.tokens.fgDim, fontSize = SettingSizes.LABEL, modifier = Modifier.weight(1f))
            Text(format(draft), color = style.tokens.fgDim, fontSize = SettingSizes.LABEL)
        }
        Slider(
            value = draft,
            onValueChange = { draft = it; onChange(it) },
            valueRange = range,
            thumb = { Box(Modifier.size(width = 10.dp, height = 24.dp).background(style.tokens.fg)) },
            track = { state ->
                val span = state.valueRange.endInclusive - state.valueRange.start
                val part = ((state.value - state.valueRange.start) / span).coerceIn(0f, 1f)
                Box(Modifier.fillMaxWidth().height(10.dp).background(style.tokens.tileLine)) {
                    Box(Modifier.fillMaxWidth(part).height(10.dp).background(style.accent))
                }
            },
        )
    }
}

/** A bordered Windows Phone button. */
@Composable
internal fun SettingButton(text: String, anchor: String? = text, hint: String? = null, onClick: () -> Unit) {
    val tokens = LocalSettingStyle.current.tokens
    SettingBlock(label = null, hint = hint, anchor = anchor) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .border(2.dp, tokens.fg)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(vertical = 10.dp),
        ) {
            Text(text, color = tokens.fg, fontSize = SettingSizes.VALUE)
        }
    }
}

/** A row that opens something: a large title over a grey line, like the settings list's own. */
@Composable
internal fun SettingLink(title: String, description: String, anchor: String? = title, onClick: () -> Unit) {
    val tokens = LocalSettingStyle.current.tokens
    SettingBlock(label = null, anchor = anchor) {
        Column(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
            Text(title, color = tokens.fg, fontSize = SettingSizes.ROW, fontWeight = FontWeight.Light)
            Text(description, color = tokens.fgDim, fontSize = SettingSizes.NOTE)
        }
    }
}

/** Small "look | layout" headers inside a page. */
@Composable
internal fun SettingPivot(names: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val tokens = LocalSettingStyle.current.tokens
    Row(modifier = Modifier.padding(start = EDGE, end = EDGE)) {
        names.forEachIndexed { index, name ->
            Text(
                name,
                color = if (index == selected) tokens.fg else tokens.fg.copy(alpha = 0.35f),
                fontSize = SettingSizes.PIVOT,
                fontWeight = FontWeight.ExtraLight,
                modifier = Modifier
                    .clickable { onSelect(index) }
                    .semantics { this.selected = index == selected }
                    .padding(end = 18.dp),
            )
        }
    }
}
