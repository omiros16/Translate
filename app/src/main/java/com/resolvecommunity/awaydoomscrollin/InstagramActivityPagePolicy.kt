package com.resolvecommunity.awaydoomscrollin

/**
 * Instagram's Activity page (the heart at the top of Home), recognised without
 * knowing the ids of its list.
 *
 * The page is pushed over Home: the floating tab bar stays and Home stays its
 * selected tab. A list renamed by an Instagram update therefore looked like
 * the Home feed, and the Home curtain covered it for good. What tells it from
 * a feed holds for any build: Home's own header is gone and nothing on the page
 * belongs to a feed, a viewer or another tab.
 */
internal object InstagramActivityPagePolicy {
    /** How long after the tap on the heart its page is looked for every frame. */
    const val OPEN_WINDOW_MS = 1_500L

    /** Without a tap known to be the heart's, the page must stay unchanged this long. */
    const val SETTLE_MS = 400L

    /** A tap on another control of Home (the "For you" menu) is no way to Activity. */
    const val OTHER_TAP_MS = 5_000L

    /** One of these visible: a feed, a viewer or another page, never Activity. */
    val otherPageIds = listOf(
        "row_feed_profile_header", "row_feed_photo_profile_name", "row_feed_photo_imageview",
        "row_feed_view_group_buttons", "media_group", "carousel_media_group", "video_container",
        "root_clips_layout", "clips_viewer_view_pager", "reel_viewer_root", "story_viewer_container",
        "grid_card_layout_container", "explore_action_bar", "profile_header_container",
        "profile_tabs_container", "direct_inbox_action_bar", "message_composer_bar",
        "thread_details_pager", "layout_comment_thread_edittext_multiline"
    )

    /**
     * The heart is the small control at the trailing end of Home's header.
     * Rectangles are given as in a left-to-right layout. A header that still
     * carries the Messages button has it there too; its id excludes it.
     */
    fun isHeart(control: InstagramGeometrySample, header: InstagramGeometrySample, ids: Collection<String>): Boolean {
        val headerWidth = header.right - header.left
        val width = control.right - control.left
        return headerWidth > 0 && width in 1..headerWidth / 3 &&
            control.top >= header.top && control.bottom <= header.bottom &&
            (control.left + control.right) / 2 >= header.left + headerWidth * 3 / 4 &&
            ids.none { it.contains("direct") || it.contains("inbox") || it.contains("camera") }
    }

    /**
     * [heartTapped]: the tap is known to be the heart's. [sourcelessTap]: Home
     * was tapped, but Instagram did not say where. [unchangedForMs]: how long
     * this page has been on screen without being recognised.
     */
    fun opens(heartTapped: Boolean, sourcelessTap: Boolean, backVisible: Boolean,
        unchangedForMs: Long): Boolean =
        heartTapped || ((backVisible || sourcelessTap) && unchangedForMs >= SETTLE_MS)
}
