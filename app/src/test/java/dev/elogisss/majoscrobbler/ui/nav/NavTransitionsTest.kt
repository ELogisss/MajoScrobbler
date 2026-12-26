package dev.elogisss.majoscrobbler.ui.nav

import dev.elogisss.majoscrobbler.appearance.TabLabelMode
import dev.elogisss.majoscrobbler.ui.detail.DetailRoutes
import dev.elogisss.majoscrobbler.ui.insights.InsightsRoutes
import dev.elogisss.majoscrobbler.ui.top.TopHistoryRoutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class NavTransitionsTest {
    @Test
    fun tabDirectionFollowsTabOrder() {
        assertEquals(1, tabTransitionDirection(NavRoutes.HOME, NavRoutes.CHARTS))
        assertEquals(1, tabTransitionDirection(NavRoutes.CHARTS, NavRoutes.HISTORY))
        assertEquals(1, tabTransitionDirection(NavRoutes.HISTORY, NavRoutes.SETTINGS))
        assertEquals(-1, tabTransitionDirection(NavRoutes.SETTINGS, NavRoutes.HOME))
        assertEquals(-1, tabTransitionDirection(NavRoutes.HISTORY, NavRoutes.CHARTS))
    }

    @Test
    fun tabDirectionIsZeroForSameOrNonTabRoutes() {
        assertEquals(0, tabTransitionDirection(NavRoutes.HOME, NavRoutes.HOME))
        assertEquals(0, tabTransitionDirection(NavRoutes.HOME, NavRoutes.RULES))
        assertEquals(0, tabTransitionDirection(NavRoutes.RULES, NavRoutes.HOME))
        assertEquals(0, tabTransitionDirection(null, NavRoutes.HOME))
    }

    @Test
    fun mainTabRoutesAreOnlyTheFourTabs() {
        assertTrue(isMainTabRoute(NavRoutes.HOME))
        assertTrue(isMainTabRoute(NavRoutes.CHARTS))
        assertTrue(isMainTabRoute(NavRoutes.HISTORY))
        assertTrue(isMainTabRoute(NavRoutes.SETTINGS))
        assertFalse(isMainTabRoute(NavRoutes.PENDING))
        assertFalse(isMainTabRoute(NavRoutes.RULES))
        assertFalse(isMainTabRoute(NavRoutes.PENDING))
        assertFalse(isMainTabRoute(NavRoutes.ONBOARDING))
    }

    @Test
    fun swipeChangesToAdjacentTabOnlyPastThreshold() {
        assertEquals(NavRoutes.CHARTS, swipeTabTarget(NavRoutes.HOME, dragXPx = -300f, thresholdPx = 200f))
        assertEquals(NavRoutes.HOME, swipeTabTarget(NavRoutes.CHARTS, dragXPx = 300f, thresholdPx = 200f))
        assertEquals(NavRoutes.SETTINGS, swipeTabTarget(NavRoutes.HISTORY, dragXPx = -300f, thresholdPx = 200f))
        assertNull(swipeTabTarget(NavRoutes.SETTINGS, dragXPx = -300f, thresholdPx = 200f))
        assertNull(swipeTabTarget(NavRoutes.HOME, dragXPx = 300f, thresholdPx = 200f))
        assertNull(swipeTabTarget(NavRoutes.HOME, dragXPx = -100f, thresholdPx = 200f))
        assertNull(swipeTabTarget(NavRoutes.RULES, dragXPx = -300f, thresholdPx = 200f))
        assertNull(swipeTabTarget(null, dragXPx = -300f, thresholdPx = 200f))
    }

    @Test
    fun routeDirectionCoversTabsDetailsAndBack() {
        assertEquals(1, routeTransitionDirection(NavRoutes.HOME, NavRoutes.SETTINGS, isPop = false))
        assertEquals(-1, routeTransitionDirection(NavRoutes.SETTINGS, NavRoutes.HOME, isPop = false))
        assertEquals(1, routeTransitionDirection(NavRoutes.HOME, DetailRoutes.ARTIST, isPop = false))
        assertEquals(-1, routeTransitionDirection(DetailRoutes.ARTIST, NavRoutes.HOME, isPop = true))
        assertEquals(1, routeTransitionDirection(NavRoutes.SETTINGS, NavRoutes.RULES, isPop = false))
        assertEquals(-1, routeTransitionDirection(NavRoutes.RULES, NavRoutes.SETTINGS, isPop = true))
        assertEquals(1, routeTransitionDirection(NavRoutes.SETTINGS, NavRoutes.PENDING, isPop = false))
        assertEquals(-1, routeTransitionDirection(NavRoutes.PENDING, NavRoutes.SETTINGS, isPop = true))
        assertEquals(1, routeTransitionDirection(NavRoutes.HOME, NavRoutes.PENDING, isPop = false))
        assertEquals(-1, routeTransitionDirection(NavRoutes.PENDING, NavRoutes.HOME, isPop = true))
    }

    @Test
    fun tabJumpSpecUsesSharedDurationAndCurveForAnyDistance() {
        val spec = tabScrollAnimationSpec()
        assertEquals(NAV_SLIDE_DURATION_MS, TAB_SCROLL_DURATION_MS)
        assertEquals(NAV_SLIDE_DURATION_MS, spec.durationMillis)
        assertSame(EaseOutExponential, spec.easing)
        // La misma spec (sin parámetro de distancia) la usan el pager y la cápsula, así que
        // saltos de 1, 2 o 3 páginas duran exactamente lo mismo y no hay magia duplicada.
        assertEquals(TAB_SCROLL_DURATION_MS, tabScrollAnimationSpec().durationMillis)
        assertSame(EaseOutExponential, tabScrollAnimationSpec().easing)
    }

    @Test
    fun predictiveBackCancelSpecUsesRemainingFractionAndSharedCurve() {
        val spec = predictiveBackCancelSpec(fraction = 0.5f, totalDurationMillis = 200L)
        assertEquals(100, spec.durationMillis)
        assertSame(EaseOutExponential, spec.easing)
        assertEquals(0, predictiveBackCancelSpec(0f, 200L).durationMillis)
    }

    @Test
    fun repeatedTabTapsOnlyIgnoreTheAlreadyRequestedTarget() {
        // En reposo: solo se anima si la pestaña pedida no es la actual.
        assertFalse(
            shouldStartTabJump(
                targetIndex = 1,
                currentPage = 1,
                pendingTarget = null,
                animationActive = false,
            ),
        )
        assertTrue(
            shouldStartTabJump(
                targetIndex = 3,
                currentPage = 0,
                pendingTarget = null,
                animationActive = false,
            ),
        )
        // A mitad de salto 0->3 el pager puede estar en la página 1: tocar 1 debe redirigir la
        // animación aunque coincida con currentPage, porque el destino pendiente era 3.
        assertTrue(
            shouldStartTabJump(
                targetIndex = 1,
                currentPage = 1,
                pendingTarget = 3,
                animationActive = true,
            ),
        )
        assertTrue(
            shouldStartTabJump(
                targetIndex = 2,
                currentPage = 1,
                pendingTarget = 3,
                animationActive = true,
            ),
        )
        // Repetir el mismo destino mientras ya vamos hacia él no reinicia la animación.
        assertFalse(
            shouldStartTabJump(
                targetIndex = 3,
                currentPage = 1,
                pendingTarget = 3,
                animationActive = true,
            ),
        )
    }

    @Test
    fun tabJumpStartsWhenPagerHasFractionalOffsetEvenOnCurrentPage() {
        assertTrue(
            shouldStartTabJump(
                targetIndex = 0,
                currentPage = 0,
                pendingTarget = null,
                animationActive = false,
                currentPageOffsetFraction = 0.25f,
            ),
        )
        assertFalse(
            shouldStartTabJump(
                targetIndex = 0,
                currentPage = 0,
                pendingTarget = null,
                animationActive = false,
                currentPageOffsetFraction = 0f,
            ),
        )
    }

    @Test
    fun farTabJumpsSnapWhileAdjacentAndZeroAnimate() {
        assertTrue(shouldAnimateTabJump(distance = 0, animationsEnabled = true))
        assertTrue(shouldAnimateTabJump(distance = 1, animationsEnabled = true))
        assertFalse(shouldAnimateTabJump(distance = 2, animationsEnabled = true))
        assertFalse(shouldAnimateTabJump(distance = 3, animationsEnabled = true))
    }

    @Test
    fun disabledAnimationsAlwaysSnap() {
        assertFalse(shouldAnimateTabJump(distance = 0, animationsEnabled = false))
        assertFalse(shouldAnimateTabJump(distance = 1, animationsEnabled = false))
        assertFalse(shouldAnimateTabJump(distance = 3, animationsEnabled = false))
    }

    @Test
    fun farJumpTransitionOnlyForFarJumpsWithAnimations() {
        assertFalse(shouldAnimateFarJumpTransition(distance = 0, animationsEnabled = true))
        assertFalse(shouldAnimateFarJumpTransition(distance = 1, animationsEnabled = true))
        assertTrue(shouldAnimateFarJumpTransition(distance = 2, animationsEnabled = true))
        assertTrue(shouldAnimateFarJumpTransition(distance = 3, animationsEnabled = true))
        assertFalse(shouldAnimateFarJumpTransition(distance = 2, animationsEnabled = false))
        assertFalse(shouldAnimateFarJumpTransition(distance = 3, animationsEnabled = false))
    }

    @Test
    fun transparentEnterIsDelayedBetweenAnyTransparentRoutesWithAnimations() {
        val transparentPairs = listOf(
            NavRoutes.HOME to DetailRoutes.ARTIST,
            NavRoutes.SEARCH to DetailRoutes.TRACK,
            TopHistoryRoutes.ROUTE to DetailRoutes.ALBUM,
            InsightsRoutes.PULSE to DetailRoutes.ARTIST,
            NavRoutes.ALBUMLESS_TRACKS to DetailRoutes.TRACK,
            DetailRoutes.ARTIST to DetailRoutes.TRACK,
            DetailRoutes.TRACK to DetailRoutes.ALBUM,
            DetailRoutes.ALBUM to NavRoutes.HOME,
        )
        transparentPairs.forEach { (from, to) ->
            assertEquals(
                "$from -> $to",
                NAV_FADE_DURATION_MS,
                detailEnterDelayMillis(
                    fromRoute = from,
                    toRoute = to,
                    animationsEnabled = true,
                ),
            )
        }
        assertEquals(
            NAV_FADE_DURATION_MS,
            detailEnterDelayMillis(
                fromRoute = NavRoutes.HOME,
                toRoute = DetailRoutes.ARTIST,
                animationsEnabled = true,
                minimalMotion = true,
            ),
        )
        assertEquals(
            0,
            detailEnterDelayMillis(
                fromRoute = DetailRoutes.ARTIST,
                toRoute = DetailRoutes.TRACK,
                animationsEnabled = false,
            ),
        )
        assertTrue(routeHasTransparentBackground(NavRoutes.HOME))
        assertTrue(routeHasTransparentBackground(NavRoutes.SEARCH))
        assertTrue(routeHasTransparentBackground(TopHistoryRoutes.ROUTE))
        assertTrue(routeHasTransparentBackground(InsightsRoutes.PERFORMANCE))
        assertTrue(routeHasTransparentBackground(NavRoutes.ALBUMLESS_TRACKS))
        assertTrue(routeHasTransparentBackground(DetailRoutes.ARTIST))
    }

    @Test
    fun tabLabelModesBehaveAsDocumented() {
        assertTrue(shouldShowTabLabel(TabLabelMode.AUTO, selected = true, ultraNarrow = false))
        assertFalse(shouldShowTabLabel(TabLabelMode.AUTO, selected = false, ultraNarrow = false))
        assertFalse(shouldShowTabLabel(TabLabelMode.AUTO, selected = true, ultraNarrow = true))
        assertTrue(shouldShowTabLabel(TabLabelMode.ALWAYS, selected = false, ultraNarrow = true))
        assertTrue(shouldShowTabLabel(TabLabelMode.ACTIVE_ONLY, selected = true, ultraNarrow = true))
        assertFalse(shouldShowTabLabel(TabLabelMode.ACTIVE_ONLY, selected = false, ultraNarrow = false))
        assertFalse(shouldShowTabLabel(TabLabelMode.NEVER, selected = true, ultraNarrow = false))
    }
}
