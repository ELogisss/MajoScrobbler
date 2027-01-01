package dev.elogisss.majoscrobbler.ui.history

import dev.elogisss.majoscrobbler.ui.components.appLocaleFor
import dev.elogisss.majoscrobbler.viewer.HistoryRange
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HistoryRangePickerTest {
    @Test
    fun isoWeekDateRoundTripsForValidWeeks() {
        listOf(2021, 2024, 2026).forEach { year ->
            val first = requireNotNull(isoWeekDate(year, 1))
            assertEquals(year to 1, HistoryRange.weekNumber(first))
            val last = requireNotNull(isoWeekDate(year, 52))
            assertEquals(year to 52, HistoryRange.weekNumber(last))
        }
        val week53 = requireNotNull(isoWeekDate(2026, 53))
        assertEquals(2026 to 53, HistoryRange.weekNumber(week53))
    }

    @Test
    fun isoWeekDateRejectsInvalidWeeks() {
        assertNull(isoWeekDate(2026, 0))
        assertNull(isoWeekDate(2026, 54))
        assertNull(isoWeekDate(2025, 53))
        assertEquals(LocalDate.of(2025, 12, 29), isoWeekDate(2026, 1))
    }

    @Test
    fun appLocaleKeepsSpanishDeviceLocaleAndForcesSpanishOtherwise() {
        assertEquals("es-MX", appLocaleFor("es-MX").toLanguageTag())
        assertEquals("es", appLocaleFor("en-US").language)
        assertEquals("es", appLocaleFor(null).language)
    }
}
