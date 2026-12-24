package com.resolvecommunity.awaydoomscrollin

/**
 * Fast, conservative classification used before the bounded general tree walk.
 * Every answer is a remote lookup, so each is asked only when it can decide.
 */
internal object InstagramFastSurfacePolicy {
    fun classify(
        homeSelected: () -> Boolean,
        searchSelected: () -> Boolean,
        hasBackNavigation: () -> Boolean,
        hasHomeHeader: () -> Boolean,
        hasExploreHeader: () -> Boolean,
        hasExploreGrid: () -> Boolean
    ): InstagramScreen? {
        if (homeSelected()) {
            return InstagramScreen.HOME_FEED.takeIf { !hasBackNavigation() && hasHomeHeader() }
        }
        return InstagramScreen.EXPLORE.takeIf {
            searchSelected() && !hasBackNavigation() && hasExploreHeader() && hasExploreGrid()
        }
    }
}
