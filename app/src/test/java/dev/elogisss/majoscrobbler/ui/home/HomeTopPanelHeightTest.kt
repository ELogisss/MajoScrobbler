package dev.elogisss.majoscrobbler.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeTopPanelHeightTest {
    @Test
    fun panelKeepsBaseHeightAtNormalScaleAndGrowsWithLargeFonts() {
        assertEquals(384f, homeTopPanelHeight(1f).value, 0.01f)
        assertEquals(384f, homeTopPanelHeight(0.85f).value, 0.01f)
        assertEquals(499.2f, homeTopPanelHeight(1.3f).value, 0.01f)
        assertEquals(768f, homeTopPanelHeight(2f).value, 0.01f)
    }
}
