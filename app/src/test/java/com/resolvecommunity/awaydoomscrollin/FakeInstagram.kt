package com.resolvecommunity.awaydoomscrollin

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowAccessibilityRecord
import org.robolectric.shadows.ShadowAccessibilityNodeInfo
import org.robolectric.shadows.ShadowAccessibilityService
import java.time.Duration

/**
 * A scripted Instagram (1080 x 2340, floating tab bar) driving the real
 * service. Every view-id lookup is a remote call that waits for Instagram's UI
 * thread; upstream measured about 16 ms each on a Galaxy S23, so each one
 * moves the clock by [LOOKUP_MS]. Times here compare code paths; they are not
 * a measurement on a phone.
 */
internal class FakeInstagram {
    @Implements(AccessibilityService::class)
    class ServiceShadow : ShadowAccessibilityService() {
        var root: AccessibilityNodeInfo? = null
        @Implementation fun getRootInActiveWindow(): AccessibilityNodeInfo? = root
    }

    @Implements(AccessibilityNodeInfo::class)
    class NodeShadow : ShadowAccessibilityNodeInfo() {
        var windowNumber = MAIN_WINDOW
        var parentNode: AccessibilityNodeInfo? = null
        val kids = mutableListOf<AccessibilityNodeInfo>()
        @org.robolectric.annotation.RealObject lateinit var self: AccessibilityNodeInfo
        @Implementation override fun getWindowId(): Int = windowNumber
        @Implementation override fun performAction(action: Int): Boolean {
            if (action == AccessibilityNodeInfo.ACTION_CLICK) clicked += self.viewIdResourceName.orEmpty()
            return true
        }
        // An event hands out a copy of its source node; find the original by id and place.
        @Implementation override fun getParent(): AccessibilityNodeInfo? = parentNode ?: screenNodes
            .firstOrNull { it !== self && it.viewIdResourceName == self.viewIdResourceName && bounds(it) == bounds(self) }
            ?.let { Shadow.extract<NodeShadow>(it).parentNode }
        @Implementation override fun getChildCount(): Int = kids.size
        @Implementation override fun getChild(index: Int): AccessibilityNodeInfo? = kids.getOrNull(index)
        @Implementation fun findAccessibilityNodeInfosByViewId(id: String): List<AccessibilityNodeInfo> {
            onLookup(); lookups++; trace += (if (together) "" else "!") + id.substringAfter(":id/")
            if (!together) SystemClock.setCurrentTimeMillis(SystemClock.uptimeMillis() + LOOKUP_MS)
            val found = mutableListOf<AccessibilityNodeInfo>()
            fun visit(node: AccessibilityNodeInfo) {
                if (node.viewIdResourceName == id) found += node
                Shadow.extract<NodeShadow>(node).kids.forEach(::visit)
            }
            visit(self)
            return found
        }
    }

    companion object {
        const val PACKAGE = "com.instagram.android"
        const val MAIN_WINDOW = 10
        const val LOOKUP_MS = 16L
        private var together = false

        /** Eight lookups at a time wait for Instagram's UI thread once. */
        private val pool = object : java.util.concurrent.AbstractExecutorService() {
            override fun <T> invokeAll(tasks: Collection<java.util.concurrent.Callable<T>>) =
                tasks.chunked(8).flatMap { round ->
                    SystemClock.setCurrentTimeMillis(SystemClock.uptimeMillis() + LOOKUP_MS)
                    together = true
                    try {
                        round.map { java.util.concurrent.FutureTask(it).apply { run() } }
                    } finally { together = false }
                }
            override fun execute(command: Runnable) = command.run()
            override fun shutdown() = Unit
            override fun shutdownNow() = emptyList<Runnable>()
            override fun isShutdown() = false
            override fun isTerminated() = false
            override fun awaitTermination(timeout: Long, unit: java.util.concurrent.TimeUnit) = true
        }
        var lookups = 0
        val clicked = mutableListOf<String>()
        var onLookup: () -> Unit = {}
        val trace = mutableListOf<String>()
        val screenNodes = mutableListOf<AccessibilityNodeInfo>()
        private fun bounds(node: AccessibilityNodeInfo) = Rect().also(node::getBoundsInScreen)
        val display = Rect(0, 0, 1080, 2340)
        val headerBounds = Rect(0, 90, 1080, 230)
        val storiesBounds = Rect(0, 230, 1080, 612)
        val heartBounds = Rect(960, 110, 1080, 220)
        private val tabs = listOf("feed_tab", "clips_tab", "direct_tab", "search_tab", "profile_tab")

        fun node(id: String?, bounds: Rect, vararg children: AccessibilityNodeInfo) =
            AccessibilityNodeInfo().apply {
                packageName = PACKAGE
                viewIdResourceName = id?.let { "$PACKAGE:id/$it" }
                className = "android.view.View"
                isVisibleToUser = true
                setBoundsInScreen(bounds)
                val shadow = Shadow.extract<NodeShadow>(this)
                children.forEach {
                    shadow.kids += it
                    Shadow.extract<NodeShadow>(it).parentNode = this
                }
            }

        fun screen(vararg children: AccessibilityNodeInfo) = node("layout_container_main", display, *children)

        fun tabBar(selected: String) = node("tab_bar", Rect(0, 2103, 1080, 2340),
            *tabs.mapIndexed { index, id ->
                node(id, Rect(72 + index * 187, 2139, 72 + (index + 1) * 187, 2283)).apply {
                    isClickable = true
                    isSelected = id == selected
                }
            }.toTypedArray())

        /** Home; the heart's id is a parameter because Instagram renames ids. */
        fun home(heartId: String? = "notification") = screen(
            node("main_feed_action_bar", headerBounds,
                node("action_bar_plus", Rect(0, 110, 120, 220)).apply { isClickable = true },
                node(heartId, heartBounds).apply { isClickable = true }),
            node("reels_tray_container", storiesBounds),
            node("row_feed_profile_header", Rect(0, 640, 1080, 760)),
            node("video_container", Rect(0, 760, 1080, 2000)),
            tabBar("feed_tab"))

        fun explore() = screen(
            node("explore_action_bar", Rect(0, 90, 1080, 230)),
            node("grid_card_layout_container", Rect(0, 230, 1080, 2340)),
            tabBar("search_tab"))

        fun reelsTab() = screen(
            node("root_clips_layout", display,
                node("clips_viewer_view_pager", display, node("clips_ufi", Rect(900, 1200, 1080, 2000)))),
            tabBar("clips_tab"))

        /** The "For you" menu's Following feed: Back, no Home header, Home still selected. */
        fun following() = screen(
            node("action_bar_container", headerBounds,
                node("action_bar_button_back", Rect(0, 110, 120, 220)).apply { isClickable = true }),
            node("refreshable_container", Rect(0, 230, 1080, 2340),
                node("list", Rect(0, 230, 1080, 2340),
                    node("row_feed_profile_header", Rect(0, 240, 1080, 360)))),
            tabBar("feed_tab"))

        /** One Reel in the full-screen viewer, with its Back arrow. */
        fun reelViewer() = node("layout_container_main", display,
            node("root_clips_layout", display,
                node("action_bar_button_back", Rect(0, 110, 120, 220)).apply { isClickable = true },
                node("clips_viewer_view_pager", display, node("clips_ufi", Rect(900, 1200, 1080, 2000)))))

        fun inbox() = screen(
            node("direct_inbox_action_bar", headerBounds),
            node("inbox_refreshable_thread_list_recyclerview", Rect(0, 230, 1080, 2340)),
            tabBar("direct_tab"))

        fun profile() = screen(
            node("profile_action_bar", headerBounds),
            node("profile_header_container", Rect(0, 230, 1080, 900)),
            node("profile_viewpager", Rect(0, 900, 1080, 2340)),
            tabBar("profile_tab"))

        /** Keyword search results: the "For you" grid of Reels under the query. */
        fun keywordResults() = screen(
            node("action_bar_button_back", Rect(0, 110, 120, 220)).apply { isClickable = true },
            node("action_bar_search_edit_text", Rect(120, 100, 1000, 220)),
            node("search_tab_bar_layout", Rect(0, 230, 1080, 350)),
            node("grid_card_layout_container", Rect(0, 350, 1080, 2340)),
            tabBar("search_tab"))

        /**
         * Notifications pushed over Home: the tab bar stays, Home selected.
         * [listId] is what an Instagram build calls the list; null when renamed
         * to something this app has never seen.
         */
        fun activity(listId: String? = "activity_feed_root", backId: String? = "action_bar_button_back") = screen(
            node("action_bar_container", headerBounds,
                node(backId, Rect(0, 110, 120, 220)).apply { isClickable = true }),
            node(listId ?: "some_new_list", Rect(0, 230, 1080, 2340)),
            tabBar("feed_tab"))
    }

    val service: AntiScrollService
    private val state: ServiceShadow
    val overlay: InstagramFeedOverlayController

    init {
        lookups = 0
        clicked.clear()
        // A phone has been on for a while.
        SystemClock.setCurrentTimeMillis(SystemClock.uptimeMillis() + 60_000L)
        service = Robolectric.buildService(AntiScrollService::class.java).create().get()
        AppText.init(service)
        AccessibilityConsent.accept(service)
        shadowOf(service.packageManager).installPackage(android.content.pm.PackageInfo().apply {
            packageName = PACKAGE
            applicationInfo = android.content.pm.ApplicationInfo().apply { packageName = PACKAGE }
        })
        state = Shadow.extract(service)
        overlay = AntiScrollService::class.java.getDeclaredMethod("getInstagramOverlay").run {
            isAccessible = true
            invoke(service) as InstagramFeedOverlayController
        }
    }

    init {
        // The search reader's worker thread, on the test's own clock.
        fun field(name: String) = AntiScrollService::class.java.getDeclaredField(name).apply { isAccessible = true }
        field("lookupPool").set(service, pool)
        val main = android.os.Handler(Looper.getMainLooper())
        val reader = InstagramSearchInputReader({ service.rootInActiveWindow }, { service.windows },
            expectHome = { field("searchInputExpectHome").getBoolean(service) })
        field("searchInputDispatcher").set(service, lazy {
            LatestObservationDispatcher(worker = { main.post(it) }, owner = { main.post(it) },
                read = reader::read, accept = { result: Result<InstagramSearchInputObservation> ->
                    fun call(name: String, vararg args: Any) = AntiScrollService::class.java.declaredMethods
                        .first { it.name == name }.apply { isAccessible = true }.invoke(service, *args)
                    if (field("searchInputActive").getBoolean(service)) result.fold(
                        { call("applySearchInputObservation", it) }, { call("fallBackFromSearchInput") })
                })
        })
    }

    val backs: Int get() = state.globalActionsPerformed.count { it == AccessibilityService.GLOBAL_ACTION_BACK } +
        clicked.count { it.endsWith("/action_bar_button_back") }

    fun setMode(mode: ProtectionMode) {
        ProtectionPreferences.setMode(service.getSharedPreferences(ProtectionPreferences.PREFS_NAME, 0),
            ProtectedApp.INSTAGRAM, mode)
    }

    /** What the phone shows from now on; no event is sent. */
    fun display(root: AccessibilityNodeInfo, window: Int = MAIN_WINDOW) {
        screenNodes.clear()
        fun tag(node: AccessibilityNodeInfo) {
            screenNodes += node
            val shadow = Shadow.extract<NodeShadow>(node)
            shadow.windowNumber = window
            shadow.kids.forEach(::tag)
        }
        tag(root)
        state.root = root
        shadowOf(service).setWindows(listOf(AccessibilityWindowInfo.obtain().apply {
            shadowOf(this).setType(AccessibilityWindowInfo.TYPE_APPLICATION)
            shadowOf(this).setId(window)
            shadowOf(this).setFocused(true)
            shadowOf(this).setActive(true)
            shadowOf(this).setRoot(root)
        }))
    }

    @Suppress("DEPRECATION")
    fun event(type: Int, source: AccessibilityNodeInfo? = null, window: Int = MAIN_WINDOW,
        dx: Int = 0, dy: Int = 0) {
        val event = AccessibilityEvent.obtain(type)
        event.packageName = PACKAGE
        event.eventTime = SystemClock.uptimeMillis()
        event.className = source?.className ?: "android.view.View"
        event.scrollDeltaX = dx
        event.scrollDeltaY = dy
        Shadow.extract<ShadowAccessibilityRecord>(event).setWindowId(window)
        source?.let { Shadow.extract<ShadowAccessibilityRecord>(event).setSourceNode(it) }
        service.onAccessibilityEvent(event)
    }

    fun changed() = event(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
    fun tap(node: AccessibilityNodeInfo?) = event(AccessibilityEvent.TYPE_VIEW_CLICKED, node)

    fun run(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))

    /** Runs until [done], in [stepMs] steps; the elapsed milliseconds, or -1. */
    private var coveredAt = -1L
    /** Milliseconds until something covered the screen, seen at every lookup; -1 when nothing did. */
    fun untilCovered(limitMs: Long = 5_000L): Long {
        val start = SystemClock.uptimeMillis()
        coveredAt = -1L
        onLookup = { if (coveredAt < 0 && covered) coveredAt = SystemClock.uptimeMillis() }
        until(limitMs) { onLookup(); coveredAt >= 0 }
        onLookup = {}
        return if (coveredAt < 0) -1L else coveredAt - start
    }

    fun until(limitMs: Long = 5_000L, stepMs: Long = 4L, done: () -> Boolean): Long {
        val start = SystemClock.uptimeMillis()
        while (!done()) {
            if (SystemClock.uptimeMillis() - start > limitMs) return -1L
            run(stepMs)
        }
        return SystemClock.uptimeMillis() - start
    }

    val curtain: InstagramScreen? get() = overlay.visibleCurtain()?.first
    val slipCover: Boolean get() = InstagramFeedOverlayController::class.java
        .getDeclaredField("reelsSlipCover").apply { isAccessible = true }.get(overlay) != null
    val covered: Boolean get() = curtain != null || slipCover

    fun find(root: AccessibilityNodeInfo, id: String): AccessibilityNodeInfo {
        fun visit(node: AccessibilityNodeInfo): AccessibilityNodeInfo? =
            if (node.viewIdResourceName == "$PACKAGE:id/$id") node
            else Shadow.extract<NodeShadow>(node).kids.firstNotNullOfOrNull(::visit)
        return visit(root) ?: error("No $id on this screen")
    }

    fun close() {
        onLookup = {}
        service.onDestroy()
    }
}
