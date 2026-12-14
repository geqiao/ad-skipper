package io.github.geqiao.adskipper

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.format.DateUtils
import android.view.View
import android.widget.Button
import android.widget.TextView

/**
 * Shows whether skipping works, how many ads it skipped and when the last one was, and which
 * version is installed, and links to the switch.
 */
class MainActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private val recheck = Runnable { showStatus(final = true) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        findViewById<Button>(R.id.open_settings).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        val version = packageManager.getPackageInfo(packageName, 0).versionName
        findViewById<TextView>(R.id.version).text = getString(R.string.version, version)
        ServiceWatchdog.schedule(this)
        askForNotifications()
    }

    override fun onResume() {
        super.onResume()
        findViewById<TextView>(R.id.count).text = getString(R.string.ads_skipped, SkipStats.count(this))
        showLastSkip()
    }

    /** Skips counted before version 1.3.0 have no time, so the line stays hidden until the next one. */
    private fun showLastSkip() {
        val view = findViewById<TextView>(R.id.last_skip)
        val lastSkip = SkipStats.lastSkip(this)
        view.visibility = if (lastSkip == null && SkipStats.count(this) > 0) View.GONE else View.VISIBLE
        view.text = if (lastSkip == null) {
            getString(R.string.last_skip_never)
        } else {
            val flags = DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH
            getString(R.string.last_skip, DateUtils.formatDateTime(this, lastSkip, flags))
        }
    }

    /** Android 13 and later only show the "skipping stopped" notification with this permission. */
    private fun askForNotifications() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
    }

    /** Checks once the screen is in front: a healthy service can then see this very screen. */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) showStatus(final = false) else handler.removeCallbacks(recheck)
    }

    override fun onPause() {
        handler.removeCallbacks(recheck)
        super.onPause()
    }

    /**
     * A service that was just turned on takes a moment to connect, so "not running" is only shown
     * if it is still the case [RECHECK_MS] later.
     */
    private fun showStatus(final: Boolean) {
        val status = when {
            !ServiceWatchdog.isServiceOn(this) -> R.string.status_off
            SkipAdService.running?.seesScreen() == true -> R.string.status_on
            !final -> {
                findViewById<TextView>(R.id.status).setText(R.string.status_checking)
                handler.postDelayed(recheck, RECHECK_MS)
                return
            }
            else -> R.string.status_not_running
        }
        findViewById<TextView>(R.id.status).setText(status)
        findViewById<TextView>(R.id.restricted_hint).visibility =
            if (status == R.string.status_off) View.VISIBLE else View.GONE
    }


    private companion object {
        const val RECHECK_MS = 1_500L
    }
}
