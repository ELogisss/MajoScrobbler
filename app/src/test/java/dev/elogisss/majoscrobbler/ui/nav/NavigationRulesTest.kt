package dev.elogisss.majoscrobbler.ui.nav

import androidx.lifecycle.Lifecycle
import dev.elogisss.majoscrobbler.ui.detail.DetailRoutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationRulesTest {
    @Test
    fun backIsOnlyAllowedWhenCurrentEntryIsResumed() {
        assertTrue(canNavigateBack(Lifecycle.State.RESUMED))
        assertFalse(canNavigateBack(Lifecycle.State.STARTED))
        assertFalse(canNavigateBack(Lifecycle.State.CREATED))
        assertFalse(canNavigateBack(null))
    }

    @Test
    fun argumentlessRoutesUseSingleTopButDetailsDoNot() {
        assertTrue(usesSingleTop(NavRoutes.SEARCH))
        assertTrue(usesSingleTop(NavRoutes.PENDING))
        assertTrue(usesSingleTop(NavRoutes.RULES))
        assertTrue(usesSingleTop(NavRoutes.MANUAL_SCROBBLE))
        assertTrue(usesSingleTop(NavRoutes.ALBUMLESS_TRACKS))
        assertFalse(usesSingleTop(DetailRoutes.ARTIST))
        assertFalse(usesSingleTop(DetailRoutes.TRACK))
        assertFalse(usesSingleTop(DetailRoutes.ALBUM))
    }

    @Test
    fun filteredHomeRemembersOriginPageAndClearsOnlyDetailFilter() {
        val opened = nextFilterOrigin(current = null, fromRoute = DetailRoutes.ARTIST, currentPage = 0)
        assertEquals(FilterOriginState(route = DetailRoutes.ARTIST, page = 0), opened)
        assertTrue(shouldClearOriginFilter(opened))

        // Toque o gesto olvidan el filtro de ficha, pero no lo vuelven a pedir.
        val afterTab = afterTabChange(opened)
        assertEquals(FilterOriginState(route = DetailRoutes.ARTIST, page = 0, filterActive = false), afterTab)
        assertFalse(shouldClearOriginFilter(afterTab))

        // El filtro manual (sin origen de ficha) nunca se toca.
        assertFalse(shouldClearOriginFilter(null))
        // Al salir del HOME filtrado se restaura la pestaña de origen.
        assertEquals(0, restorePageOnFilteredHomeExit(opened, MainTabs.size))
        assertEquals(null, restorePageOnFilteredHomeExit(null, MainTabs.size))
    }
}
