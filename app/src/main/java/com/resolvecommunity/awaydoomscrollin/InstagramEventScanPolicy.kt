package com.resolvecommunity.awaydoomscrollin

import android.view.accessibility.AccessibilityEvent

/** Lets a click overtake the noisy content event that Instagram emits just before it. */
internal object InstagramEventScanPolicy {
    /** [nothingRecognised]: Instagram has just opened and its feed is not covered yet. */
    fun delayMs(eventType: Int, nothingRecognised: Boolean = false): Long = when (eventType) {
        AccessibilityEvent.TYPE_VIEW_CLICKED -> 0L
        AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> if (nothingRecognised) 16L else 64L
        else -> 16L
    }
}
