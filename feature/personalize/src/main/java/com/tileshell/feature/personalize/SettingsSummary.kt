package com.tileshell.feature.personalize

/** The "what it is set to now" line under each row of the settings list. Pure, unit-tested. */

internal fun themeSummary(followSystem: Boolean, dark: Boolean): String =
    if (followSystem) "follows the phone" else if (dark) "dark" else "light"

internal fun tilesSummary(style: String, columns: Int, packMode: String): String =
    "$style, $columns columns, $packMode"

internal fun startSummary(icons: Boolean, locked: Boolean): String =
    "${if (icons) "icons" else "tiles"}, layout ${if (locked) "locked" else "unlocked"}"

internal fun lockSummary(hideStatusBar: Boolean, doubleTapLock: Boolean): String =
    "status bar ${if (hideStatusBar) "hidden" else "shown"}, double tap to lock ${if (doubleTapLock) "on" else "off"}"

/** [style] is the app list style's enum name. */
internal fun appListSummary(style: String, pivot: Boolean): String {
    val name = when (style) {
        "TWO_COLUMNS" -> "2 col"
        else -> style.lowercase()
    }
    return if (pivot) "$name, category pivot" else name
}

internal fun photosSummary(count: Int): String = when (count) {
    0 -> "none chosen"
    1 -> "1 photo"
    else -> "$count photos"
}
