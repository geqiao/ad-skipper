package io.github.geqiao.adskipper

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.accessibility.AccessibilityManager
import android.widget.Button
import android.widget.TextView

/** Shows whether skipping is on and how many ads it skipped, and links to the switch. */
class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        findViewById<Button>(R.id.open_settings).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
    }

    override fun onResume() {
        super.onResume()
        val on = isSkipServiceOn()
        findViewById<TextView>(R.id.status).setText(if (on) R.string.status_on else R.string.status_off)
        findViewById<TextView>(R.id.restricted_hint).visibility = if (on) View.GONE else View.VISIBLE
        findViewById<TextView>(R.id.count).text = getString(R.string.ads_skipped, SkipStats.count(this))
    }

    private fun isSkipServiceOn(): Boolean =
        getSystemService(AccessibilityManager::class.java)
            .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any {
                it.resolveInfo.serviceInfo.packageName == packageName &&
                    it.resolveInfo.serviceInfo.name == SkipAdService::class.java.name
            }
}
