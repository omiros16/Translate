package com.resolvecommunity.awaydoomscrollin

import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Events kept for the user-shared support log. Each carries only protection
 * decisions, screen kinds and numbers; never on-screen text or names.
 */
internal enum class SupportEvent(val code: String) {
    SERVICE_CONNECTED("svc.on"),
    SERVICE_INTERRUPTED("svc.int"),
    SERVICE_UNBOUND("svc.unbind"),
    SERVICE_DESTROYED("svc.off"),
    SERVICE_PREVIOUS_EXIT("svc.prev"),
    SETTINGS_CHANGED("settings"),
    DISPLAY_CHANGED("display"),
    RECENTS_OPENED("recents"),
    RECENTS_CLOSED("recents.off"),
    INSTAGRAM_SCREEN("ig.screen"),
    INSTAGRAM_CURTAIN_SHOWN("ig.curtain"),
    INSTAGRAM_CURTAIN_HIDDEN("ig.curtain.off"),
    INSTAGRAM_RESUME_CURTAIN("ig.resume"),
    INSTAGRAM_REEL_ALLOWED("ig.reel.ok"),
    INSTAGRAM_REEL_DENIED("ig.reel.no"),
    INSTAGRAM_REEL_NEXT_VIDEO("ig.reel.next"),
    INSTAGRAM_VIEWER_EXIT("ig.exit"),
    YOUTUBE_CURTAIN_SHOWN("yt.curtain"),
    YOUTUBE_CURTAIN_HIDDEN("yt.curtain.off"),
    YOUTUBE_SHORTS("yt.shorts"),
    SLOW("slow"),
    /** A curtain made room for a window it must not cover (unknown page, pop-up, other app). */
    STEPPED_ASIDE("aside"),
    INSTAGRAM_OPENED_MESSAGES("ig.dm"),
    /** Found off without an unbind: the phone stopped the app in the background. */
    SERVICE_STOPPED_BY_PHONE("svc.killed");

    companion object {
        fun fromCode(code: String): SupportEvent? = entries.firstOrNull { it.code == code }
    }
}

/**
 * One stored line: `time|code|key=value;key=value`. Only protection outcomes
 * are stored (screen kinds, decisions, numbers), never what the accessibility
 * service read from the screen: no text, labels or view identifiers. Values
 * are reduced to a small ASCII alphabet, so free text cannot be stored even
 * if a caller passed it by mistake.
 */
internal data class SupportLogEntry(
    val timeMs: Long,
    val event: SupportEvent,
    val fields: Map<String, String> = emptyMap()
) {
    fun encode(): String = buildString {
        append(timeMs)
        append('|')
        append(event.code)
        append('|')
        append(fields.entries.joinToString(";") { (key, value) ->
            val cleanedKey = cleanKey(key)
            "$cleanedKey=${cleanField(cleanedKey, value)}"
        })
    }

    companion object {
        private val valuePattern = Regex("[^A-Za-z0-9_.,:-]")

        /**
         * Android's exit description (`desc`) is the only value that needs
         * more room: vendors write codes such as `4012KM:115,45J:100(...)` and
         * the 40-character cut left a realme kill reason unreadable
         * (2026-11-27). It keeps brackets and a few symbols and 120 characters;
         * the field separators `;`, `=` and `|` stay out. Package names in it
         * are reduced by [SupportDiagnostics.exitDescription] first.
         */
        private val descriptionPattern = Regex("[^A-Za-z0-9_.,:()\\[\\]/#%+-]")
        const val DESCRIPTION_KEY = "desc"
        const val DESCRIPTION_MAX = 120

        fun cleanKey(key: String): String = key.replace(Regex("[^a-z]"), "").take(16)

        fun cleanValue(value: String): String = value.replace(valuePattern, "").take(40)

        fun cleanDescription(value: String): String =
            value.replace(descriptionPattern, "").take(DESCRIPTION_MAX)

        fun cleanField(key: String, value: String): String =
            if (key == DESCRIPTION_KEY) cleanDescription(value) else cleanValue(value)

        fun of(timeMs: Long, event: SupportEvent, fields: Map<String, Any?> = emptyMap()): SupportLogEntry =
            SupportLogEntry(
                timeMs, event,
                fields.entries.filter { it.value != null }
                    .associate { (key, value) ->
                        val cleanedKey = cleanKey(key)
                        cleanedKey to cleanField(cleanedKey, value.toString())
                    }
                    .filterKeys { it.isNotEmpty() })

        fun decode(line: String): SupportLogEntry? {
            // Earlier debug builds wrote a fourth part; it is ignored.
            val parts = line.split('|')
            if (parts.size !in 3..4) return null
            val time = parts[0].toLongOrNull() ?: return null
            val event = SupportEvent.fromCode(parts[1]) ?: return null
            val fields = parts[2].split(';').filter { '=' in it }.associate {
                val key = cleanKey(it.substringBefore('='))
                key to cleanField(key, it.substringAfter('='))
            }
            return SupportLogEntry(time, event, fields)
        }
    }
}

/** Last 24 hours, bounded in size; the oldest lines go first. */
internal class SupportLogBuffer(
    private val maxChars: Int = MAX_CHARS,
    private val maxAgeMs: Long = MAX_AGE_MS
) {
    private val lines = ArrayDeque<Pair<Long, String>>()
    private var chars = 0

    val size: Int get() = lines.size

    fun load(text: String, now: Long) {
        clear()
        text.lineSequence().mapNotNull(SupportLogEntry::decode).forEach { add(it, now) }
    }

    fun add(entry: SupportLogEntry, now: Long) {
        val line = entry.encode()
        lines.addLast(entry.timeMs to line)
        chars += line.length + 1
        prune(now)
    }

    fun prune(now: Long) {
        while (lines.isNotEmpty() &&
            (chars > maxChars || now - lines.peekFirst()!!.first > maxAgeMs)) {
            chars -= lines.removeFirst().second.length + 1
        }
    }

    fun text(): String = lines.joinToString("") { it.second + "\n" }

    fun entries(now: Long): List<SupportLogEntry> {
        prune(now)
        return lines.mapNotNull { SupportLogEntry.decode(it.second) }
    }

    fun clear() {
        lines.clear()
        chars = 0
    }

    companion object {
        const val MAX_CHARS = 120 * 1024
        const val MAX_AGE_MS = 24L * 60 * 60 * 1000
    }
}

/** Turns stored entries into sentences a user can read before sending them. */
internal object SupportLogFormatter {
    fun render(
        entries: List<SupportLogEntry>,
        header: List<String>,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val clock = SimpleDateFormat("dd.MM HH:mm:ss", Locale.US).apply { this.timeZone = timeZone }
        return buildString {
            header.forEach { appendLine(it) }
            appendLine()
            if (entries.isEmpty()) {
                appendLine("Nothing was recorded in the last 24 hours.")
            }
            entries.forEach { entry ->
                append(clock.format(Date(entry.timeMs)))
                append("  ")
                appendLine(sentence(entry))
            }
        }.trimEnd() + "\n"
    }

    fun sentence(entry: SupportLogEntry): String {
        val f = entry.fields
        fun screen(key: String) = instagramScreen(f[key])
        fun previous(extra: String = ""): String {
            if (f["from"] == null) return ""
            return (" (previous screen: ") + screen("from") + extra + ")"
        }
        return when (entry.event) {
            SupportEvent.SERVICE_CONNECTED ->
                "Protection started"
            SupportEvent.SERVICE_INTERRUPTED ->
                "Android briefly paused protection"
            SupportEvent.SERVICE_UNBOUND ->
                "Accessibility permission was turned off or protection lost its connection"
            SupportEvent.SERVICE_DESTROYED ->
                "Protection stopped"
            SupportEvent.SERVICE_PREVIOUS_EXIT ->
                ("Before this, protection was stopped at ${f["at"]}: ") +
                    exitCause(f["reason"]) + exitDescription(f["desc"])
            SupportEvent.SERVICE_STOPPED_BY_PHONE ->
                ("Protection was found switched off without being turned off (the app was stopped in the background). Android's reason: ") +
                    exitCause(f["reason"]) + exitDescription(f["desc"])
            SupportEvent.SETTINGS_CHANGED -> settings(f)
            SupportEvent.DISPLAY_CHANGED ->
                "Screen size changed to ${f["w"]}x${f["h"]} (folded, unfolded or rotated)"
            SupportEvent.RECENTS_OPENED ->
                "Recent apps opened over ${appName(f["app"])}; curtains removed"
            SupportEvent.RECENTS_CLOSED ->
                if (f["back"] == "true") {
                    "Back in ${appName(f["app"])} from recent apps; protection restored"
                } else {
                    "Left recent apps for another app"
                }
            SupportEvent.INSTAGRAM_SCREEN ->
                "Instagram: ${screen("from")} → ${screen("to")} (${action(f["action"])})"
            SupportEvent.INSTAGRAM_CURTAIN_SHOWN ->
                ("Instagram curtain shown: ") + screen("screen") +
                    " (" + curtainCause(f["why"]) + bounds(f) + ")"
            SupportEvent.INSTAGRAM_CURTAIN_HIDDEN ->
                ("Instagram curtain removed: ") + screen("screen")
            SupportEvent.INSTAGRAM_RESUME_CURTAIN ->
                ("Back in Instagram; the last screen's curtain was shown again: ") + screen("screen")
            SupportEvent.INSTAGRAM_REEL_ALLOWED ->
                ("Reel allowed: ") + ingress(f["via"]) + previous()
            SupportEvent.INSTAGRAM_REEL_DENIED ->
                ("Reel not allowed: ") + denial(f["reason"]) +
                    previous(details(f))
            SupportEvent.INSTAGRAM_REEL_NEXT_VIDEO ->
                "Moved to the next video, so the Reel was closed"
            SupportEvent.INSTAGRAM_VIEWER_EXIT ->
                ("Closed in Instagram: ") + screen("screen") +
                    " (" + exitCauseInstagram(f["why"]) + ")" + backRefused(f)
            SupportEvent.YOUTUBE_CURTAIN_SHOWN ->
                ("YouTube curtain shown: ") + youtubeSurface(f["surface"])
            SupportEvent.YOUTUBE_CURTAIN_HIDDEN ->
                ("YouTube curtain removed: ") + youtubeSurface(f["surface"])
            SupportEvent.YOUTUBE_SHORTS -> youtubeShorts(f) + backRefused(f)
            SupportEvent.SLOW ->
                "Protection responded slowly: ${f["ms"]} ms (${appName(f["app"])})"
            SupportEvent.STEPPED_ASIDE -> {
                val cause = when (f["why"]) {
                    "page" -> "a page protection does not recognize opened"
                    "popup" -> "a pop-up opened"
                    else -> "another app's window came to the front (such as a permission prompt)"
                }
                "${appName(f["app"])}: $cause, so the curtain stepped aside"
            }
            SupportEvent.INSTAGRAM_OPENED_MESSAGES ->
                if (f["ok"] == "false") {
                    "Instagram opened on Home, but the Messages button could not be tapped (Open in Messages is on)"
                } else {
                    "Instagram opened on Home, so Messages was opened (Open in Messages is on)"
                }
        }
    }

    private fun bounds(f: Map<String, String>): String {
        val top = f["top"] ?: return ""
        val bottom = f["bottom"] ?: return ""
        return ", $top–$bottom px"
    }

    private fun backRefused(f: Map<String, String>): String =
        if (f["ok"] == "false") (" (Android didn't carry out Back)") else ""

    private fun curtainCause(name: String?) = when (name) {
        "tab" -> "a tab was tapped"
        "back" -> "came back to this screen"
        "resume" -> "returned to Instagram"
        "shade" -> "the notification panel was closed"
        "restore" -> "the previous curtain was put back"
        "profile" -> "profile page"
        "chatmedia" -> "media shared in a chat"
        "search" -> "search results"
        "scroll" -> "the feed was scrolled"
        else -> "screen recognized"
    }

    private fun exitCauseInstagram(name: String?) = when (name) {
        "notification" -> "opened from a notification"
        "post" -> "single post outside the allowed places"
        "story" -> "Stories are blocked in this mode"
        "retry" -> "still open after the first Back, tried again"
        "reel" -> "Reel not allowed"
        "reelpreview" -> "Reel preview in a feed"
        "reelstab" -> "main Reels tab"
        "chatmedia" -> "opened from a chat's shared media"
        "collection" -> "collection that isn't allowed"
        else -> "screen recognized as protected"
    }

    /** Android's own words on who ended the process, e.g. "fully_stop_by_user_request". */
    private fun exitDescription(desc: String?): String =
        if (desc.isNullOrBlank()) "" else " [$desc]"

    private fun exitCause(name: String?) = when (name) {
        "user" -> "the app was closed by the user (swiped away from recent apps or force stopped)"
        "user-stopped" -> "the app was stopped by the user"
        "low-memory" -> "Android closed it because memory was low"
        "resources" -> "Android closed it for using too many resources (battery or background limits)"
        "killed" -> "the system ended it (often the phone's battery or memory manager)"
        "crash" -> "the app crashed"
        "anr" -> "the app stopped responding"
        "updated" -> "the app was updated"
        "permission" -> "a permission was changed"
        "frozen" -> "Android froze the app in the background"
        "self" -> "the app's process ended on its own"
        "system-other" -> "the system ended it for another reason (often the phone's own manager)"
        else -> ("other reason ") + "(${name.orEmpty()})"
    }

    private fun settings(f: Map<String, String>): String {
        val app = appName(f["app"])
        val on = f["on"] == "true"
        val mode = when (f["mode"]) {
            "STRICT" -> "Strict"
            else -> "Balanced"
        }
        val withMode = ", $mode"
        return "Settings: $app protection ${if (on) "on$withMode" else "off"}"
    }

    private fun youtubeShorts(f: Map<String, String>) = when (f["what"]) {
        "next" -> "YouTube: moved to the next Short, so the Short was closed"
        "retry" -> "YouTube: the Short was still open, closed again"
        "blocked" -> if (f["fromtab"] == "true") {
            "YouTube: a Short opened from the Shorts tab was closed"
        } else {
            "YouTube: Short closed (Strict mode)"
        }
        "tab" -> "YouTube: a tap on the Shorts tab was blocked"
        else -> "YouTube: Shorts"
    }

    private fun details(f: Map<String, String>): String = buildString {
        f["tabbar"]?.let { append(", bottom menu: "); append(yesNo(it)) }
        f["back"]?.let { append(", back arrow: "); append(yesNo(it)) }
        f["tab"]?.let { append(", selected tab: "); append(tab(it)) }
    }

    private fun yesNo(value: String) = when (value) {
        "true" -> "yes"
        "false" -> "no"
        else -> value
    }

    private fun tab(name: String) = when (name) {
        "HOME" -> "Home"
        "REELS" -> "Reels"
        "DIRECT" -> "Messages"
        "SEARCH" -> "Search"
        "PROFILE" -> "Profile"
        else -> name
    }

    fun instagramScreen(name: String?): String = when (name) {
        "HOME_FEED" -> "Home"
        "REELS" -> "Reels"
        "EXPLORE" -> "Explore"
        "NOTIFICATIONS" -> "Notifications"
        "SEARCH_RESULTS" -> "Search results"
        "DIRECT_MESSAGES" -> "Messages"
        "DIRECT_SHARED_MEDIA" -> "Media shared in a chat"
        "PROFILE" -> "Profile"
        "SAVED_COLLECTION" -> "Saved"
        "COMMENTS_OR_DETAIL" -> "Post or comments"
        "STORY" -> "Story"
        "CREATION" -> "Camera"
        "UNKNOWN", null -> "unrecognized screen"
        else -> name
    }

    private fun action(name: String?) = when (name) {
        "ALLOW" -> "allowed"
        "SHOW_CURTAIN" -> "covered"
        "EXIT" -> "closed"
        "KEEP_CURRENT" -> "left as it was"
        else -> name.orEmpty()
    }

    private fun ingress(name: String?) = when (name) {
        "ACTION_BAR" -> "recognized as a single Reel"
        "DIRECT_INTENT" -> "tapped in a chat"
        "DIRECT_VIEWER_WINDOW" -> "opened from a chat"
        "PROFILE_REEL_INTENT" -> "opened from a profile"
        "COLLECTION_REEL_INTENT" -> "opened from Saved"
        "NOTIFICATION_COMMENT_SHEET" -> "opened from a notification"
        "return" -> "returned to the same Reel"
        else -> name.orEmpty()
    }

    private fun denial(name: String?) = when (name) {
        "no-ingress" -> "couldn't tell where it was opened from"
        "main-reels-tab" -> "opened from the main Reels tab"
        "feed-origin" -> "opened from a protected feed"
        else -> name.orEmpty()
    }

    private fun youtubeSurface(name: String?) = when (name) {
        "HOME" -> "Home"
        "SUBSCRIPTIONS" -> "Subscriptions"
        else -> "unknown screen"
    }

    private fun appName(name: String?) = when (name) {
        "instagram" -> "Instagram"
        "youtube" -> "YouTube"
        else -> name.orEmpty()
    }
}
