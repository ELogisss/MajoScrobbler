package dev.elogisss.majoscrobbler.ui.insights

import dev.elogisss.majoscrobbler.viewer.EntityFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InsightsScreenLogicTest {
    @Test
    fun kindSwitchIsHiddenWithoutEntity() {
        assertFalse(showInsightsKindSwitch(null))
        assertTrue(showInsightsKindSwitch(EntityFilter.Artist("Ado")))
    }

    @Test
    fun associatedIsFirstOptionAndExclusiveSecond() {
        assertEquals(0, insightsAssociatedSelectedIndex(associated = true))
        assertEquals(1, insightsAssociatedSelectedIndex(associated = false))
        assertTrue(insightsAssociatedFromSelection(0))
        assertFalse(insightsAssociatedFromSelection(1))
    }
}
