package dev.elogisss.majoscrobbler.viewer

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class HistoryRangeTest {
    @Test
    fun apiInFormatsEachPeriod() {
        assertEquals("2026/03/05", HistoryRange(HistoryPeriod.DAY, LocalDate.of(2026, 3, 5)).apiIn())
        assertEquals("2026/W10", HistoryRange(HistoryPeriod.WEEK, LocalDate.of(2026, 3, 5)).apiIn())
        assertEquals("2026/03", HistoryRange(HistoryPeriod.MONTH, LocalDate.of(2026, 3, 5)).apiIn())
        assertEquals("2026", HistoryRange(HistoryPeriod.YEAR, LocalDate.of(2026, 3, 5)).apiIn())
        assertNull(HistoryRange(HistoryPeriod.ALL).apiIn())
    }

    @Test
    fun isoWeek53UsesIsoWeekBasedYear() {
        val date = LocalDate.of(2021, 1, 1)
        assertEquals(2020 to 53, HistoryRange.weekNumber(date))
        assertEquals("2020/W53", HistoryRange(HistoryPeriod.WEEK, date).apiIn())
    }

    @Test
    fun previousAndNextShiftByOnePeriod() {
        val day = LocalDate.of(2026, 3, 5)
        assertEquals(
            HistoryRange(HistoryPeriod.DAY, LocalDate.of(2026, 3, 4)),
            HistoryRange(HistoryPeriod.DAY, day).previous(),
        )
        assertEquals(
            HistoryRange(HistoryPeriod.DAY, LocalDate.of(2026, 3, 6)),
            HistoryRange(HistoryPeriod.DAY, day).next(),
        )
        assertEquals(
            HistoryRange(HistoryPeriod.WEEK, LocalDate.of(2026, 2, 26)),
            HistoryRange(HistoryPeriod.WEEK, day).previous(),
        )
        assertEquals(
            HistoryRange(HistoryPeriod.WEEK, LocalDate.of(2026, 3, 12)),
            HistoryRange(HistoryPeriod.WEEK, day).next(),
        )
        assertEquals(
            HistoryRange(HistoryPeriod.MONTH, LocalDate.of(2026, 2, 5)),
            HistoryRange(HistoryPeriod.MONTH, day).previous(),
        )
        assertEquals(
            HistoryRange(HistoryPeriod.YEAR, LocalDate.of(2025, 3, 5)),
            HistoryRange(HistoryPeriod.YEAR, day).previous(),
        )
    }

    @Test
    fun previousAndNextCrossMonthAndYearBoundaries() {
        assertEquals(
            HistoryRange(HistoryPeriod.MONTH, LocalDate.of(2025, 12, 15)),
            HistoryRange(HistoryPeriod.MONTH, LocalDate.of(2026, 1, 15)).previous(),
        )
        assertEquals(
            HistoryRange(HistoryPeriod.MONTH, LocalDate.of(2027, 1, 15)),
            HistoryRange(HistoryPeriod.MONTH, LocalDate.of(2026, 12, 15)).next(),
        )
        assertEquals(
            HistoryRange(HistoryPeriod.YEAR, LocalDate.of(2025, 12, 25)),
            HistoryRange(HistoryPeriod.YEAR, LocalDate.of(2026, 12, 25)).previous(),
        )
        assertEquals(
            HistoryRange(HistoryPeriod.WEEK, LocalDate.of(2025, 12, 29)),
            HistoryRange(HistoryPeriod.WEEK, LocalDate.of(2026, 1, 5)).previous(),
        )
    }

    @Test
    fun allRangeIsImmutable() {
        val all = HistoryRange.allTime()
        assertEquals(HistoryRange(HistoryPeriod.ALL, null), all)
        assertSame(all, all.previous())
        assertSame(all, all.next())
        assertNull(all.apiIn())
    }

    @Test
    fun todayAndChipsAnchorOnNow() {
        val now = LocalDate.of(2026, 12, 25)
        assertEquals(HistoryRange(HistoryPeriod.DAY, now), HistoryRange.today(now))

        val chips = HistoryRange.chips(now)
        assertEquals(
            listOf(
                HistoryPeriod.DAY,
                HistoryPeriod.WEEK,
                HistoryPeriod.MONTH,
                HistoryPeriod.YEAR,
                HistoryPeriod.ALL,
            ),
            chips.keys.toList(),
        )
        assertEquals(HistoryRange(HistoryPeriod.DAY, now), chips[HistoryPeriod.DAY])
        assertEquals(HistoryRange(HistoryPeriod.WEEK, now), chips[HistoryPeriod.WEEK])
        assertEquals(HistoryRange(HistoryPeriod.MONTH, now), chips[HistoryPeriod.MONTH])
        assertEquals(HistoryRange(HistoryPeriod.YEAR, now), chips[HistoryPeriod.YEAR])
        assertEquals(HistoryRange.allTime(), chips[HistoryPeriod.ALL])
    }

    @Test
    fun currentMapsChartPeriods() {
        val now = LocalDate.of(2026, 12, 25)
        assertEquals(HistoryRange(HistoryPeriod.DAY, now), HistoryRange.current(ChartPeriod.TODAY, now))
        assertEquals(HistoryRange(HistoryPeriod.WEEK, now), HistoryRange.current(ChartPeriod.WEEK, now))
        assertEquals(HistoryRange(HistoryPeriod.MONTH, now), HistoryRange.current(ChartPeriod.MONTH, now))
        assertEquals(HistoryRange(HistoryPeriod.YEAR, now), HistoryRange.current(ChartPeriod.YEAR, now))
        assertEquals(HistoryRange.allTime(), HistoryRange.current(ChartPeriod.ALL, now))
    }
}
