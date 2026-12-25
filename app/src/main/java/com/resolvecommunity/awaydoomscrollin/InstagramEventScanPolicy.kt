package com.resolvecommunity.awaydoomscrollin

import android.view.accessibility.AccessibilityEvent

/** Lets a click overtake the noisy content event that Instagram emits just before it. */
internal object InstagramEventScanPolicy {
    /**
     * [firstAfterQuiet]: nothing was scanned for a while, so this event can be
     * the start of a new screen and is looked at now. Only what follows it is
     * grouped.
     */
    fun delayMs(eventType: Int, firstAfterQuiet: Boolean = false): Long = when (eventType) {
        AccessibilityEvent.TYPE_VIEW_CLICKED -> 0L
        AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> if (firstAfterQuiet) 0L else 64L
        AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> 0L
        else -> if (firstAfterQuiet) 0L else 16L
    }
}
