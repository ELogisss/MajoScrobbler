package dev.elogisss.majoscrobbler.ui.home

import dev.elogisss.majoscrobbler.maloja.RangeInfo
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class HomePulseFormatTest {
    private fun stamp(year: Int, month: Int, day: Int): Long =
        LocalDate.of(year, month, day)
            .atTime(LocalTime.MIDNIGHT)
            .toEpochSecond(ZoneOffset.UTC)

    @Test
    fun dailyLabelIsShortDayAndMonthInAppLanguage() {
        val range = RangeInfo(
            fromStamp = stamp(2026, 12, 20),
            toStamp = stamp(2026, 12, 21) - 1,
            description = "20 December 2026",
        )
        assertEquals("20 dic", formatPulseRangeLabel(range, Locale.forLanguageTag("es-ES"), ZoneOffset.UTC))
        assertEquals("20 Dec", formatPulseRangeLabel(range, Locale.ENGLISH, ZoneOffset.UTC))
    }

    @Test
    fun monthAndYearLabelsStayShort() {
        val month = RangeInfo(
            fromStamp = stamp(2026, 12, 1),
            toStamp = stamp(2027, 1, 1) - 1,
            description = "December 2026",
        )
        assertEquals("dic 2026", formatPulseRangeLabel(month, Locale.forLanguageTag("es-ES"), ZoneOffset.UTC))

        val year = RangeInfo(
            fromStamp = stamp(2025, 1, 1),
            toStamp = stamp(2026, 1, 1) - 1,
            description = "2025",
        )
        assertEquals("2025", formatPulseRangeLabel(year, Locale.forLanguageTag("es-ES"), ZoneOffset.UTC))
    }

    @Test
    fun fallsBackToDescriptionWhenNoTimestamp() {
        val range = RangeInfo(description = "January 2001")
        assertEquals("January 2001", formatPulseRangeLabel(range, Locale.forLanguageTag("es-ES")))
    }
}
