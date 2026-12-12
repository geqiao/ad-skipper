package app.adskipper

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Watches the YouTube app and taps its skip button the moment the button appears.
 *
 * The button is looked up by its view ID first, which is the same in every language, and by its
 * label second. YouTube renames these now and then: see the README for how to find the new ones.
 */
class SkipAdService : AccessibilityService() {

    private var lastSkipAt = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val now = SystemClock.uptimeMillis()
        if (now - lastSkipAt < COOLDOWN_MS) return

        val button = youTubeRoots().firstNotNullOfOrNull(::findSkipButton) ?: return
        if (tap(button)) {
            lastSkipAt = now
            SkipStats.recordSkip(this)
            Log.i(TAG, "Skipped an ad: ${button.viewIdResourceName ?: button.text ?: button.contentDescription}")
        }
    }

    override fun onInterrupt() = Unit

    /** YouTube's windows, so the skip also works in picture-in-picture and split screen. */
    private fun youTubeRoots(): List<AccessibilityNodeInfo> {
        val roots = windows.mapNotNull { it.root }.filter { it.isYouTube() }
        return roots.ifEmpty { listOfNotNull(rootInActiveWindow?.takeIf { it.isYouTube() }) }
    }

    private fun findSkipButton(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        for (id in SKIP_BUTTON_IDS) {
            root.findAccessibilityNodeInfosByViewId(id).firstOrNull { it.isVisibleToUser }?.let { return it }
        }
        for (label in SKIP_BUTTON_LABELS) {
            // The search also finds text that only contains the label; keep exact matches, so a
            // video titled "Skip the intro" is never tapped.
            root.findAccessibilityNodeInfosByText(label)
                .firstOrNull { it.isVisibleToUser && (it.text.isLabel(label) || it.contentDescription.isLabel(label)) }
                ?.let { return it }
        }
        return null
    }

    /** Clicks the button the way a screen reader does, or taps its centre if that is refused. */
    private fun tap(button: AccessibilityNodeInfo): Boolean {
        val clickable = generateSequence(button) { it.parent }.firstOrNull { it.isClickable }
        if (clickable?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true) return true

        val bounds = Rect().also(button::getBoundsInScreen)
        if (bounds.isEmpty) return false
        val path = Path().apply { moveTo(bounds.exactCenterX(), bounds.exactCenterY()) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, TAP_DURATION_MS))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    private fun AccessibilityNodeInfo.isYouTube() = packageName?.toString() == YOUTUBE_PACKAGE

    private fun CharSequence?.isLabel(label: String) =
        this != null && toString().trim().equals(label, ignoreCase = true)

    private companion object {
        const val TAG = "AdSkipper"
        const val YOUTUBE_PACKAGE = "com.google.android.youtube"

        /**
         * The button stays on screen for a moment after the tap. Without a pause the service would
         * tap it again, and a second tap can land on the video behind it and pause the video.
         */
        const val COOLDOWN_MS = 1_000L
        const val TAP_DURATION_MS = 50L

        /** View IDs of the skip button. They don't depend on the phone's language. */
        val SKIP_BUTTON_IDS = listOf(
            "$YOUTUBE_PACKAGE:id/skip_ad_button",
            "$YOUTUBE_PACKAGE:id/modern_skip_ad_text",
        )

        /** Exact labels of the skip button, ignoring case, in the languages YouTube may show. */
        val SKIP_BUTTON_LABELS = listOf(
            "Skip", "Skip ad", "Skip ads",
            "Überspringen", "Werbung überspringen", "Anzeige überspringen",
            "跳过", "跳过广告", "略過", "略過廣告",
        )
    }
}
