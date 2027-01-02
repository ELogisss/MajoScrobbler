package dev.elogisss.majoscrobbler.ui.nav

import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.appearance.NavBarStyle
import dev.elogisss.majoscrobbler.ui.nav.MainNavLayout
import dev.elogisss.majoscrobbler.ui.nav.mainPagerUserScrollEnabled
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MainNavLayoutTest {
    @Test
    fun below600dpKeepsBottomNavigationUnchanged() {
        assertEquals(MainNavLayout.BOTTOM_CAPSULE, mainNavLayout(599.dp, NavBarStyle.CAPSULE))
        assertEquals(MainNavLayout.BOTTOM_LEGACY, mainNavLayout(599.dp, NavBarStyle.LEGACY))
    }

    @Test
    fun from600dpCapsuleIsVerticalAndLegacyStaysRail() {
        assertEquals(MainNavLayout.VERTICAL_CAPSULE, mainNavLayout(600.dp, NavBarStyle.CAPSULE))
        assertEquals(MainNavLayout.VERTICAL_CAPSULE, mainNavLayout(840.dp, NavBarStyle.CAPSULE))
        assertEquals(MainNavLayout.RAIL, mainNavLayout(600.dp, NavBarStyle.LEGACY))
        assertEquals(MainNavLayout.RAIL, mainNavLayout(1280.dp, NavBarStyle.LEGACY))
    }

    @Test
    fun bottomBarFlagMatchesLayoutsThatReserveBottomInset() {
        assertTrue(MainNavLayout.BOTTOM_CAPSULE.usesBottomBar)
        assertTrue(MainNavLayout.BOTTOM_LEGACY.usesBottomBar)
        assertTrue(!MainNavLayout.VERTICAL_CAPSULE.usesBottomBar)
        assertTrue(!MainNavLayout.RAIL.usesBottomBar)
    }

    @Test
    fun scrollHideOnlyAppliesToBottomNavigation() {
        assertTrue(scrollHidesMainNavigation(MainNavLayout.BOTTOM_CAPSULE, hideNavOnScroll = true))
        assertTrue(scrollHidesMainNavigation(MainNavLayout.BOTTOM_LEGACY, hideNavOnScroll = true))
        assertTrue(!scrollHidesMainNavigation(MainNavLayout.VERTICAL_CAPSULE, hideNavOnScroll = true))
        assertTrue(!scrollHidesMainNavigation(MainNavLayout.RAIL, hideNavOnScroll = true))
        assertTrue(!scrollHidesMainNavigation(MainNavLayout.BOTTOM_CAPSULE, hideNavOnScroll = false))
    }

    @Test
    fun capsuleSlideOffsetAddsExtraClearance() {
        assertEquals(132, capsuleSlideOffset(100, 32))
        assertEquals(100, capsuleSlideOffset(100, 0))
        assertEquals(100, capsuleSlideOffset(100, -5))
    }

    @Test
    fun mainNavigationHiddenInPortraitSettingsSubmenu() {
        assertTrue(
            !shouldShowMainNavigation(
                portrait = true,
                onSettingsTab = true,
                settingsInSubmenu = true,
            ),
        )
        assertTrue(shouldShowMainNavigation(portrait = true, onSettingsTab = true, settingsInSubmenu = false))
        assertTrue(shouldShowMainNavigation(portrait = true, onSettingsTab = false, settingsInSubmenu = true))
        assertTrue(shouldShowMainNavigation(portrait = false, onSettingsTab = true, settingsInSubmenu = true))
        assertTrue(shouldShowMainNavigation(portrait = false, onSettingsTab = true, settingsInSubmenu = false))
    }

    @Test
    fun filteredSecondaryViewHidesMainNavigation() {
        assertTrue(
            !shouldShowMainNavigation(
                portrait = true,
                onSettingsTab = false,
                settingsInSubmenu = false,
                inFilteredSecondary = true,
            ),
        )
        assertTrue(
            !shouldShowMainNavigation(
                portrait = false,
                onSettingsTab = false,
                settingsInSubmenu = false,
                inFilteredSecondary = true,
            ),
        )
        assertTrue(
            shouldShowMainNavigation(
                portrait = true,
                onSettingsTab = false,
                settingsInSubmenu = false,
                inFilteredSecondary = false,
            ),
        )
    }

    @Test
    fun mainPagerSwipeBlockedOnlyInsideSettingsSubmenuOrFilteredHistory() {
        assertTrue(mainPagerUserScrollEnabled(NavRoutes.HOME, settingsInSubmenu = true))
        assertTrue(mainPagerUserScrollEnabled(NavRoutes.CHARTS, settingsInSubmenu = true))
        assertTrue(mainPagerUserScrollEnabled(NavRoutes.SETTINGS, settingsInSubmenu = false))
        assertTrue(!mainPagerUserScrollEnabled(NavRoutes.SETTINGS, settingsInSubmenu = true))
        assertTrue(mainPagerUserScrollEnabled(NavRoutes.HISTORY, settingsInSubmenu = false))
        assertTrue(
            !mainPagerUserScrollEnabled(
                NavRoutes.HISTORY,
                settingsInSubmenu = false,
                historyFilterActive = true,
            ),
        )
        assertTrue(
            mainPagerUserScrollEnabled(
                NavRoutes.HOME,
                settingsInSubmenu = false,
                historyFilterActive = true,
            ),
        )
        assertTrue(
            !mainPagerUserScrollEnabled(
                NavRoutes.CHARTS,
                settingsInSubmenu = false,
                secondaryFilterActive = true,
            ),
        )
        assertTrue(
            !mainPagerUserScrollEnabled(
                NavRoutes.HOME,
                settingsInSubmenu = false,
                secondaryFilterActive = true,
            ),
        )
    }
}
