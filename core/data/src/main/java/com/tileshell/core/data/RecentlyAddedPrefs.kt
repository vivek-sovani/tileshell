package com.tileshell.core.data

import android.content.Context

/**
 * When the app list's "recently added" block was last closed: apps installed up
 * to then stay out of it, and a later install brings the block back.
 */
object RecentlyAddedPrefs {
    private const val FILE = "tileshell.prefs"
    private const val KEY = "recently_added_closed_at"

    fun closedAt(context: Context): Long =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getLong(KEY, 0L)

    fun close(context: Context, at: Long) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putLong(KEY, at).apply()
    }
}
