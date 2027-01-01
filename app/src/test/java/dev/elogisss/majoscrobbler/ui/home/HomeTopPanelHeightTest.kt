package dev.elogisss.majoscrobbler.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeTopPanelHeightTest {
    @Test
    fun panelKeepsBaseHeightAtNormalScaleAndGrowsWithLargeFonts() {
        assertEquals(368f, homeTopPanelHeight(1f).value, 0.01f)
        assertEquals(368f, homeTopPanelHeight(0.85f).value, 0.01f)
        assertEquals(478.4f, homeTopPanelHeight(1.3f).value, 0.01f)
        assertEquals(736f, homeTopPanelHeight(2f).value, 0.01f)
    }
}
