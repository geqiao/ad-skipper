package io.github.geqiao.adskipper

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Path
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo

/**
 * Watches the YouTube app and taps its skip button the moment the button appears.
 *
 * The button is looked up by its view ID first, which is the same in every language, and by its
 * label second. YouTube renames these now and then: see the README for how to find the new ones.
 */
class SkipAdService : AccessibilityService() {

    private var lastTapAt = 0L
    private var tappedButton = ""
    private val handler = Handler(Looper.getMainLooper())
    private val search = Runnable { skipIfShown() }
    private val check = Runnable { checkSkipped() }

    /**
     * Searches once per burst of events, [SEARCH_DELAY_MS] after its first one. YouTube changes its
     * screen many times a second, and the system doesn't hold back content-change events (the
     * notificationTimeout only delays them), so searching on every event would walk through all of
     * YouTube's views several times for each of them.
     */
    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (SystemClock.uptimeMillis() - lastTapAt < COOLDOWN_MS || handler.hasCallbacks(search)) return
        handler.postDelayed(search, SEARCH_DELAY_MS)
    }

    override fun onInterrupt() = Unit

    /** Logs YouTube's screen when adb broadcasts [ACTION_DUMP]; see the README. */
    private val dumpReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = dumpYouTube()
    }

    /**
     * Only senders that hold the DUMP permission, such as adb, can ask for a dump. RECEIVER_EXPORTED
     * came with Android 13; older versions ignore the flag, and their receivers are exported anyway.
     */
    @SuppressLint("InlinedApi")
    override fun onServiceConnected() {
        registerReceiver(dumpReceiver, IntentFilter(ACTION_DUMP), Manifest.permission.DUMP, null, RECEIVER_EXPORTED)
        running = this
        ServiceWatchdog.cancelNotification(this)
        ServiceWatchdog.schedule(this)
    }

    override fun onDestroy() {
        if (running === this) running = null
        handler.removeCallbacks(search)
        handler.removeCallbacks(check)
        runCatching { unregisterReceiver(dumpReceiver) }
        super.onDestroy()
    }

    /**
     * Whether Android lets the service see the screen at all. After an update Android can keep the
     * service connected but blind: it gets no windows, not even the app's own screen in front.
     */
    fun seesScreen(): Boolean = windows.isNotEmpty() || rootInActiveWindow != null

    private fun skipIfShown() {
        val button = findShownSkipButton(youTubeRoots()) ?: return
        if (tap(button)) {
            lastTapAt = SystemClock.uptimeMillis()
            tappedButton = describe(button)
            handler.postDelayed(check, COOLDOWN_MS)
        }
    }

    /**
     * Writes every element of YouTube's screen to the log, one line each, indented by depth. Unlike
     * `uiautomator dump` it works while a video plays, and it also lists elements that apps draw
     * themselves instead of as Android views.
     */
    private fun dumpYouTube() {
        val roots = youTubeRoots()
        if (roots.isEmpty()) Log.i(DUMP_TAG, "YouTube is not on screen")
        roots.forEach { dumpNode(it, depth = 0) }
    }

    private fun dumpNode(node: AccessibilityNodeInfo, depth: Int) {
        Log.i(DUMP_TAG, "  ".repeat(depth) + describe(node))
        for (i in 0 until node.childCount) node.getChild(i)?.let { dumpNode(it, depth + 1) }
    }

    private fun describe(node: AccessibilityNodeInfo) = buildString {
        append(node.className?.toString()?.substringAfterLast('.'))
        node.viewIdResourceName?.let { append(" id=").append(it.substringAfter(":id/")) }
        node.text?.let { append(" text=\"").append(it.oneLine()).append('"') }
        node.contentDescription?.let { append(" desc=\"").append(it.oneLine()).append('"') }
        if (node.isClickable) append(" clickable")
        if (!node.isVisibleToUser) append(" hidden")
        append(' ').append(Rect().also(node::getBoundsInScreen).toShortString())
    }

    private fun CharSequence.oneLine() = toString().replace('\n', ' ').take(80)

    /**
     * Counts a skip only once the button has gone. A tap is accepted before anything happens, so
     * counting taps would also count the ones that skipped nothing.
     */
    private fun checkSkipped() {
        val roots = youTubeRoots()
        when {
            roots.isEmpty() -> Log.i(TAG, "YouTube left the screen after the tap on $tappedButton; not counted")
            findShownSkipButton(roots) != null -> Log.w(TAG, "Tapped $tappedButton, but it is still on screen")
            else -> {
                SkipStats.recordSkip(this)
                Log.i(TAG, "Skipped an ad: $tappedButton")
            }
        }
    }

    private fun findShownSkipButton(roots: List<AccessibilityNodeInfo>) = roots.firstNotNullOfOrNull(::findSkipButton)

    /**
     * YouTube's windows, so the skip also works in picture-in-picture and split screen. Only app
     * windows are opened: the status bar, navigation bar and keyboard never hold the button.
     */
    private fun youTubeRoots(): List<AccessibilityNodeInfo> {
        val roots = windows.filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
            .mapNotNull { it.root }
            .filter { it.isYouTube() }
        return roots.ifEmpty { listOfNotNull(rootInActiveWindow?.takeIf { it.isYouTube() }) }
    }

    /**
     * Finds the button by its ID anywhere on YouTube's screen, which is safe because the ID is the
     * skip button's own. Labels are only accepted inside the video's area: elsewhere a label alone
     * can be a comment or a chat message that says "skip". Without a video on screen, such as on
     * the home feed, the label search is left out.
     */
    private fun findSkipButton(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        for (id in SKIP_BUTTON_IDS) {
            root.findAccessibilityNodeInfosByViewId(id).firstOrNull { it.isVisibleToUser }?.let { return it }
        }
        val area = playerArea(root) ?: return null
        for (query in SKIP_LABEL_QUERIES) {
            // The search also finds text that only contains the query; keep exact labels, so a
            // caption like "Skip to the end" is never tapped.
            root.findAccessibilityNodeInfosByText(query)
                .firstOrNull {
                    it.isVisibleToUser && area.contains(it.bounds()) &&
                        (it.text.isSkipLabel() || it.contentDescription.isSkipLabel())
                }
                ?.let { return it }
        }
        return null
    }

    /** Where the video plays, from the first of [PLAYER_AREA_IDS] on screen. */
    private fun playerArea(root: AccessibilityNodeInfo): Rect? =
        PLAYER_AREA_IDS.firstNotNullOfOrNull { id ->
            root.findAccessibilityNodeInfosByViewId(id).firstOrNull { it.isVisibleToUser }?.bounds()
        }

    private fun AccessibilityNodeInfo.bounds() = Rect().also(::getBoundsInScreen)

    /**
     * Clicks the button the way a screen reader does, or taps its centre if nothing close by takes
     * the click. Further up than [CLICK_LEVELS] sit the player and whole cards, and clicking those
     * would pause the video or open something else instead of skipping.
     */
    private fun tap(button: AccessibilityNodeInfo): Boolean {
        val clickable = generateSequence(button) { it.parent }.take(CLICK_LEVELS).firstOrNull { it.isClickable }
        if (clickable?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true) {
            Log.i(TAG, "Clicked ${describe(clickable)}")
            return true
        }

        val bounds = Rect().also(button::getBoundsInScreen)
        if (bounds.isEmpty) return false
        val path = Path().apply { moveTo(bounds.exactCenterX(), bounds.exactCenterY()) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, TAP_DURATION_MS))
            .build()
        Log.i(TAG, "Tapping the centre of ${describe(button)}")
        return dispatchGesture(gesture, null, null)
    }

    private fun AccessibilityNodeInfo.isYouTube() = packageName?.toString() == YOUTUBE_PACKAGE

    private fun CharSequence?.isSkipLabel() =
        this != null && toString().trim().let { text -> SKIP_BUTTON_LABELS.any { it.equals(text, ignoreCase = true) } }

    companion object {
        /** The connected service, for the app's screen to check on; null while none is connected. */
        @Volatile
        var running: SkipAdService? = null
            private set

        private const val TAG = "AdSkipper"
        private const val DUMP_TAG = "AdSkipperDump"
        private const val ACTION_DUMP = "io.github.geqiao.adskipper.DUMP"
        private const val YOUTUBE_PACKAGE = "com.google.android.youtube"

        /**
         * The button stays on screen for a moment after the tap. Without a pause the service would
         * tap it again, and a second tap can land on the video behind it and pause the video.
         */
        private const val COOLDOWN_MS = 1_000L
        private const val TAP_DURATION_MS = 50L

        /**
         * How long events are gathered before one search: at most four searches a second. The
         * button only appears after a countdown of several seconds, so the wait goes unnoticed.
         */
        private const val SEARCH_DELAY_MS = 250L

        /** The found node, its parent and grandparent: enough to reach the button around a label. */
        private const val CLICK_LEVELS = 3

        /**
         * Views that cover exactly the video (YouTube 21.49): the player on phones, and the overlay
         * drawn over the video, which is the only one of them on tablets.
         */
        private val PLAYER_AREA_IDS = listOf(
            "$YOUTUBE_PACKAGE:id/watch_player",
            "$YOUTUBE_PACKAGE:id/watch_while_time_bar_view_overlay",
        )

        /** View IDs of the skip button (YouTube 21.49). They don't depend on the phone's language. */
        private val SKIP_BUTTON_IDS = listOf("$YOUTUBE_PACKAGE:id/skip_ad_button")

        /**
         * Exact labels of the skip button, ignoring case, in the languages YouTube may show. YouTube
         * 21.49 in Chinese shows "跳过" with the description "跳过广告"; the others are unconfirmed.
         */
        private val SKIP_BUTTON_LABELS = listOf(
            "Skip", "Skip ad", "Skip ads",
            "Überspringen", "Werbung überspringen", "Anzeige überspringen",
            "跳过", "跳过广告", "略過", "略過廣告",
        )

        /**
         * What the label search looks for. Each search walks all of YouTube's views, and it finds
         * any text that contains the query, ignoring case, so a label that contains another one
         * ("Skip ad" contains "Skip") needs no search of its own.
         */
        private val SKIP_LABEL_QUERIES = SKIP_BUTTON_LABELS.filter { label ->
            SKIP_BUTTON_LABELS.none { it != label && label.contains(it, ignoreCase = true) }
        }
    }
}
