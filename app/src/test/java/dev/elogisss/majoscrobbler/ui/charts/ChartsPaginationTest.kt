package dev.elogisss.majoscrobbler.ui.charts

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartsPaginationTest {
    @Test
    fun autoLoadsWhenNearEndAndThereAreMoreRows() {
        assertTrue(shouldAutoLoadMoreCharts(lastVisibleIndex = 10, totalItemsCount = 12, hasMore = true))
        assertTrue(shouldAutoLoadMoreCharts(lastVisibleIndex = 8, totalItemsCount = 12, hasMore = true))
        assertTrue(shouldAutoLoadMoreCharts(lastVisibleIndex = 11, totalItemsCount = 12, hasMore = true))
    }

    @Test
    fun doesNotAutoLoadEarlyWithoutMoreRowsOrWithEmptyList() {
        assertFalse(shouldAutoLoadMoreCharts(lastVisibleIndex = 2, totalItemsCount = 12, hasMore = true))
        assertFalse(shouldAutoLoadMoreCharts(lastVisibleIndex = 11, totalItemsCount = 12, hasMore = false))
        assertFalse(shouldAutoLoadMoreCharts(lastVisibleIndex = -1, totalItemsCount = 0, hasMore = true))
    }
}
