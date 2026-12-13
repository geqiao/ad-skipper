package io.github.geqiao.adskipper

import android.content.Context

/** Counts the skipped ads, so the app's screen can show that skipping works. */
object SkipStats {
    private const val PREFS = "stats"
    private const val KEY_SKIPPED = "skipped"

    fun recordSkip(context: Context) {
        prefs(context).edit().putInt(KEY_SKIPPED, count(context) + 1).apply()
    }

    fun count(context: Context): Int = prefs(context).getInt(KEY_SKIPPED, 0)

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
