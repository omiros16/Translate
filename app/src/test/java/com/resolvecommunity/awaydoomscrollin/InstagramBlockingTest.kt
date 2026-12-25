package com.resolvecommunity.awaydoomscrollin

import android.view.accessibility.AccessibilityNodeInfo
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

/** The real service against a scripted Instagram: how fast it covers, and what it must leave open. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi",
    shadows = [FakeInstagram.ServiceShadow::class, FakeInstagram.NodeShadow::class])
@LooperMode(LooperMode.Mode.PAUSED)
class InstagramBlockingTest {
    private lateinit var ig: FakeInstagram

    @Before fun open() { ig = FakeInstagram() }
    @After fun close() { ig.close() }

    private fun go(root: AccessibilityNodeInfo, window: Int = FakeInstagram.MAIN_WINDOW) {
        ig.display(root, window)
        ig.event(android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED, window = window)
    }
    private fun settle(root: AccessibilityNodeInfo, window: Int = FakeInstagram.MAIN_WINDOW) {
        go(root, window); ig.run(3_000); go(root, window); ig.run(3_000)
    }
    private fun coveredAfter(name: String, root: AccessibilityNodeInfo, limitMs: Long) {
        go(root)
        val ms = ig.untilCovered()
        println("COVER $name ms=$ms")
        assertTrue("$name was covered after $ms ms", ms in 0..limitMs)
    }

    // The upstream order of checks, one lookup after the other, measures here
    // 690 (Home), 674 (Explore), 817 (keyword grid) and 337 ms (Reels tab); a
    // swipe from Messages to Reels got Back but no cover.
    @Test fun homeIsCoveredWhenInstagramOpens() = coveredAfter("home", FakeInstagram.home(), 120)
    @Test fun exploreIsCoveredWhenInstagramOpens() = coveredAfter("explore", FakeInstagram.explore(), 120)
    @Test fun reelsTabIsCoveredWhenInstagramOpens() = coveredAfter("reels", FakeInstagram.reelsTab(), 120)
    /** The phone knows Home's place from an earlier visit; Instagram opens in a new window. */
    private fun reopened(): FakeInstagram {
        settle(FakeInstagram.home())
        ig.close()
        return FakeInstagram().also { ig = it }
    }
    @Test fun openingInstagramIsCoveredOnItsFirstEvent() {
        reopened()
        FakeInstagram.lookups = 0
        ig.display(FakeInstagram.screen(), 21) // Still starting: nothing to recognise.
        ig.event(android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, window = 21)
        assertEquals(InstagramScreen.HOME_FEED, ig.curtain)
        assertEquals("covered before any lookup", 0, FakeInstagram.lookups)
        ig.run(500)
        settle(FakeInstagram.home(), 21)
        assertEquals(InstagramScreen.HOME_FEED, ig.curtain)
    }
    @Test fun openingOnAChatLiftsTheOpeningCurtain() {
        reopened()
        go(FakeInstagram.inbox(), 21)
        assertTrue(ig.until { ig.curtain == null } in 0..250)
        ig.run(3_000)
        assertFalse(ig.covered)
    }
    @Test fun anUnknownFirstPageIsNotKeptCovered() {
        reopened()
        go(FakeInstagram.screen(FakeInstagram.node("login_form", FakeInstagram.display)), 21)
        ig.run(4_000)
        assertFalse(ig.covered)
    }
    @Test fun swipeFromMessagesToExploreIsCovered() {
        settle(FakeInstagram.inbox())
        coveredAfter("messages to explore", FakeInstagram.explore(), 120)
        ig.run(3_000)
        assertEquals(InstagramScreen.EXPLORE, ig.curtain)
    }
    @Test fun exploreIsCoveredFasterOnceItsPlaceIsKnown() {
        settle(FakeInstagram.explore())
        val measured = ig.overlay.visibleCurtain()?.second
        settle(FakeInstagram.inbox())
        coveredAfter("explore again", FakeInstagram.explore(), 120)
        assertEquals(measured, ig.overlay.visibleCurtain()?.second)
    }
    @Test fun swipeFromMessagesToReelsIsCoveredBeforeBack() {
        settle(FakeInstagram.inbox())
        coveredAfter("messages to reels", FakeInstagram.reelsTab(), 120)
        ig.until { ig.backs > 0 }
        assertTrue(ig.covered)
    }
    @Test fun swipeFromProfileToReelsIsCovered() {
        settle(FakeInstagram.profile())
        coveredAfter("profile to reels", FakeInstagram.reelsTab(), 120)
    }
    @Test fun keywordSearchGridIsCoveredAndStaysCovered() {
        settle(FakeInstagram.inbox())
        coveredAfter("keyword grid", FakeInstagram.keywordResults(), 120)
        ig.run(3_000)
        assertEquals(InstagramScreen.EXPLORE, ig.curtain)
    }
    @Test fun strictCoversTheSameFeeds() {
        ig.setMode(ProtectionMode.STRICT)
        coveredAfter("strict explore", FakeInstagram.explore(), 120)
        settle(FakeInstagram.inbox())
        coveredAfter("strict reels", FakeInstagram.reelsTab(), 120)
    }

    @Test fun aReelOpenedFromExploreIsCoveredAndClosed() {
        settle(FakeInstagram.explore())
        go(FakeInstagram.reelViewer(), window = 11)
        assertTrue(ig.until { ig.backs > 0 } >= 0)
        assertTrue(ig.slipCover)
        // Back worked: Explore's own curtain takes over and the full cover goes.
        settle(FakeInstagram.explore())
        assertFalse(ig.slipCover)
        assertEquals(InstagramScreen.EXPLORE, ig.curtain)
    }
    @Test fun theFullCoverHandsOverToTheHomeCurtain() {
        settle(FakeInstagram.home())
        settle(FakeInstagram.inbox())
        go(FakeInstagram.reelsTab())
        ig.until { ig.backs > 0 }
        go(FakeInstagram.home())
        val ms = ig.until {
            assertTrue("something always covers the feed", ig.covered)
            !ig.slipCover
        }
        println("COVER hand-over ms=$ms")
        assertTrue("full cover stayed $ms ms", ms in 0..700)
        assertEquals(InstagramScreen.HOME_FEED, ig.curtain)
    }
    @Test fun aReelChosenInAChatStaysOpen() {
        settle(FakeInstagram.inbox())
        go(FakeInstagram.reelViewer(), window = 11)
        ig.run(3_000)
        assertFalse(ig.covered)
        assertEquals(0, ig.backs)
    }
    @Test fun theFullCoverNeverOutlivesItsLimit() {
        settle(FakeInstagram.inbox())
        go(FakeInstagram.reelsTab())
        ig.until { ig.slipCover }
        // An unknown page follows instead of a known tab.
        go(FakeInstagram.screen(FakeInstagram.node("something_new", FakeInstagram.display)))
        ig.run(6_000)
        assertFalse(ig.slipCover)
    }
    @Test fun messagesAndProfileStayOpen() {
        settle(FakeInstagram.home())
        settle(FakeInstagram.inbox())
        assertFalse(ig.covered)
        settle(FakeInstagram.profile())
        assertFalse(ig.covered)
    }
    @Test fun tappingMessagesDoesNotBringTheCurtainBack() {
        val home = FakeInstagram.home()
        settle(home)
        ig.tap(ig.find(home, "direct_tab"))
        for (step in 1..5) { // Instagram still shows Home's tree for a moment.
            ig.changed()
            ig.run(20)
            assertNull(ig.curtain)
        }
        settle(FakeInstagram.inbox())
        assertFalse(ig.covered)
    }

    private fun openHeart(heartId: String, page: AccessibilityNodeInfo): Long {
        val home = FakeInstagram.home(heartId)
        settle(home)
        assertEquals(InstagramScreen.HOME_FEED, ig.curtain)
        ig.tap(ig.find(home, heartId))
        ig.run(200)
        assertEquals("the feed stays covered until the page is there", InstagramScreen.HOME_FEED, ig.curtain)
        go(page)
        return ig.until { ig.curtain == null }
    }
    private fun assertActivityOpens(heartId: String, listId: String?, backId: String?) {
        val page = FakeInstagram.activity(listId, backId)
        val ms = openHeart(heartId, page)
        assertTrue("Activity opened after $ms ms", ms in 0..700)
        repeat(3) { go(page); ig.run(1_500) }
        assertFalse("Activity stays open", ig.covered)
        assertEquals(0, ig.backs)
        go(FakeInstagram.home(heartId))
        assertTrue("Home is covered again", ig.untilCovered() in 0..300)
        ig.run(3_000)
        assertEquals(InstagramScreen.HOME_FEED, ig.curtain)
    }
    @Test fun heartOpensAKnownActivityPage() =
        assertActivityOpens("notification", "activity_feed_root", "action_bar_button_back")
    @Test fun heartOpensWhenInstagramRenamedIt() =
        assertActivityOpens("renamed_heart", "activity_feed_root", "action_bar_button_back")
    @Test fun heartOpensWhenItsPageWasRenamed() =
        assertActivityOpens("renamed_heart", null, "action_bar_button_back")
    @Test fun heartOpensWhenEverythingWasRenamed() = assertActivityOpens("renamed_heart", null, "renamed_back")
    @Test fun activityOpensEvenWithoutATapEvent() {
        settle(FakeInstagram.home())
        go(FakeInstagram.activity(null))
        assertTrue(ig.until { ig.curtain == null } in 0..1_500)
    }
    @Test fun aProfileOpenedFromActivityReturnsToActivity() {
        openHeart("renamed_heart", FakeInstagram.activity(null))
        ig.run(2_000)
        settle(FakeInstagram.profile())
        settle(FakeInstagram.activity(null))
        assertFalse(ig.covered)
    }
    @Test fun followingFeedStaysCovered() {
        val home = FakeInstagram.home()
        settle(home)
        go(FakeInstagram.following())
        for (step in 1..20) {
            ig.run(200)
            assertEquals("after ${step * 200} ms", InstagramScreen.HOME_FEED, ig.curtain)
        }
    }
    @Test fun followingFeedStaysCoveredEvenRightAfterTheHeart() {
        val home = FakeInstagram.home()
        settle(home)
        ig.tap(ig.find(home, "notification"))
        go(FakeInstagram.following())
        ig.run(4_000)
        assertEquals(InstagramScreen.HOME_FEED, ig.curtain)
    }
    @Test fun strictKeepsItsOwnHeartHandling() {
        ig.setMode(ProtectionMode.STRICT)
        settle(FakeInstagram.home())
        settle(FakeInstagram.activity())
        assertNull(ig.curtain)
    }
}
