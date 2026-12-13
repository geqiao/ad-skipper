package io.github.geqiao.adskipper

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.accessibility.AccessibilityManager
import android.widget.Button
import android.widget.TextView

/**
 * Shows whether skipping works, how many ads it skipped and which version is installed, and links
 * to the switch.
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
    }

    override fun onResume() {
        super.onResume()
        findViewById<TextView>(R.id.count).text = getString(R.string.ads_skipped, SkipStats.count(this))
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
            !isSkipServiceOn() -> R.string.status_off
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

    private fun isSkipServiceOn(): Boolean =
        getSystemService(AccessibilityManager::class.java)
            .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any {
                it.resolveInfo.serviceInfo.packageName == packageName &&
                    it.resolveInfo.serviceInfo.name == SkipAdService::class.java.name
            }

    private companion object {
        const val RECHECK_MS = 1_500L
    }
}
