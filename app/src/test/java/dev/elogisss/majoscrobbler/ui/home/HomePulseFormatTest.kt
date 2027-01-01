package dev.elogisss.majoscrobbler.ui.home

import dev.elogisss.majoscrobbler.maloja.RangeInfo
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomePulseFormatTest {
    private fun stamp(year: Int, month: Int, day: Int): Long =
        LocalDate.of(year, month, day)
            .atTime(LocalTime.MIDNIGHT)
            .toEpochSecond(ZoneOffset.UTC)

    @Test
    fun pulsePointMapsToHistoryRangeByPeriod() {
        val monthRange = RangeInfo(
            fromStamp = stamp(2026, 8, 1),
            toStamp = stamp(2026, 9, 1) - 1,
        )
        assertEquals(
            dev.elogisss.majoscrobbler.viewer.HistoryRange(
                dev.elogisss.majoscrobbler.viewer.HistoryPeriod.MONTH,
                LocalDate.of(2026, 8, 1),
            ),
            pulsePointHistoryRange(monthRange, HomePulsePeriod.MONTH, ZoneOffset.UTC),
        )
        val dayRange = RangeInfo(
            fromStamp = stamp(2026, 8, 31),
            toStamp = stamp(2026, 9, 1) - 1,
        )
        assertEquals(
            dev.elogisss.majoscrobbler.viewer.HistoryRange(
                dev.elogisss.majoscrobbler.viewer.HistoryPeriod.DAY,
                LocalDate.of(2026, 8, 31),
            ),
            pulsePointHistoryRange(dayRange, HomePulsePeriod.DAY, ZoneOffset.UTC),
        )
        assertNull(
            pulsePointHistoryRange(RangeInfo(description = "sin fecha"), HomePulsePeriod.MONTH),
        )
    }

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
    fun monthLabelsFromMalojaStringsNeverShowADayNumber() {
        val es = Locale.forLanguageTag("es-ES")
        val month = RangeInfo(
            fromString = "2026/1",
            toStr = "2026/1",
            fromStamp = stamp(2026, 1, 1),
            toStamp = stamp(2026, 2, 1) - 1,
            description = "January 2026",
        )
        assertEquals("ene 2026", formatPulseRangeLabel(month, es))
        assertEquals("dic 2026", formatPulseRangeLabel(
            month.copy(fromString = "2026/12", toStr = "2026/12"),
            es,
        ))
    }

    @Test
    fun compositeRangesUseTheirOwnPeriodEndInsteadOfSharedStart() {
        val es = Locale.forLanguageTag("es-ES")
        val first = RangeInfo(
            fromString = "2026/9/22",
            toStr = "2026/12/28",
            fromStamp = stamp(2026, 9, 22),
            toStamp = stamp(2026, 12, 29) - 1,
            description = "since September 22",
        )
        val second = first.copy(
            toStr = "2026/12/29",
            toStamp = stamp(2026, 12, 30) - 1,
        )
        assertEquals("28 dic", formatPulseRangeLabel(first, es))
        assertEquals("29 dic", formatPulseRangeLabel(second, es))
        assertEquals(
            "dic 2026",
            formatPulseRangeLabel(
                first.copy(fromString = "2026/9", toStr = "2026/12"),
                es,
            ),
        )
    }

    @Test
    fun fallsBackToDescriptionWhenNoTimestamp() {
        val range = RangeInfo(description = "January 2001")
        assertEquals("January 2001", formatPulseRangeLabel(range, Locale.forLanguageTag("es-ES")))
    }

    @Test
    fun fallbackTranslatesUntilLabelsToSpanish() {
        val es = Locale.forLanguageTag("es-ES")
        assertEquals("2026", formatPulseRangeLabel(RangeInfo(description = "until 2026"), es))
        assertEquals(
            "dic 2026",
            formatPulseRangeLabel(RangeInfo(description = "until December 2026"), es),
        )
        assertEquals(
            "Semana 40 2026",
            formatPulseRangeLabel(RangeInfo(description = "until Week 40 2026"), es),
        )
    }
}
