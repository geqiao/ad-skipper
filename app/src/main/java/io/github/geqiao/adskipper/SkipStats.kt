package io.github.geqiao.adskipper

import android.content.Context

/**
 * Counts the skipped ads and remembers when the last one was, so the app's screen can show that
 * skipping works.
 */
object SkipStats {
    private const val PREFS = "stats"
    private const val KEY_SKIPPED = "skipped"
    private const val KEY_LAST_SKIP = "last_skip"

    fun recordSkip(context: Context) {
        prefs(context).edit()
            .putInt(KEY_SKIPPED, count(context) + 1)
            .putLong(KEY_LAST_SKIP, System.currentTimeMillis())
            .apply()
    }

    fun count(context: Context): Int = prefs(context).getInt(KEY_SKIPPED, 0)

    /** When the last ad was skipped, in milliseconds since 1970, or null before the first skip. */
    fun lastSkip(context: Context): Long? = prefs(context).getLong(KEY_LAST_SKIP, 0L).takeIf { it > 0 }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
