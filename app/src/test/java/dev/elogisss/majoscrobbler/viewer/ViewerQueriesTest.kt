package dev.elogisss.majoscrobbler.viewer

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ViewerQueriesTest {
    @Test
    fun reportStepValuesMatchMaloja() {
        assertEquals("day", ReportStep.DAILY.apiStep)
        assertEquals(1, ReportStep.DAILY.apiStepN)
        assertEquals("week", ReportStep.WEEKLY.apiStep)
        assertEquals(1, ReportStep.WEEKLY.apiStepN)
        assertEquals("week", ReportStep.FORTNIGHTLY.apiStep)
        assertEquals(2, ReportStep.FORTNIGHTLY.apiStepN)
        assertEquals("month", ReportStep.MONTHLY.apiStep)
        assertEquals(1, ReportStep.MONTHLY.apiStepN)
        assertEquals("month", ReportStep.QUARTERLY.apiStep)
        assertEquals(3, ReportStep.QUARTERLY.apiStepN)
        assertEquals("year", ReportStep.YEARLY.apiStep)
        assertEquals(1, ReportStep.YEARLY.apiStepN)
    }

    @Test
    fun reportModeValuesMatchMaloja() {
        assertEquals(1, ReportMode.STANDARD.trail)
        assertEquals(false, ReportMode.STANDARD.cumulative)
        assertEquals(2, ReportMode.TRAILING.trail)
        assertEquals(false, ReportMode.TRAILING.cumulative)
        assertEquals(3, ReportMode.LONG_TRAILING.trail)
        assertEquals(false, ReportMode.LONG_TRAILING.cumulative)
        assertEquals(10, ReportMode.INERT.trail)
        assertEquals(false, ReportMode.INERT.cumulative)
        assertEquals(1, ReportMode.CUMULATIVE.trail)
        assertEquals(true, ReportMode.CUMULATIVE.cumulative)
    }

    @Test
    fun chartPeriodApiRangesIncludeToday() {
        assertEquals("today", ChartPeriod.TODAY.apiRange)
        assertEquals("thisweek", ChartPeriod.WEEK.apiRange)
        assertEquals("thismonth", ChartPeriod.MONTH.apiRange)
        assertEquals("thisyear", ChartPeriod.YEAR.apiRange)
        assertEquals("alltime", ChartPeriod.ALL.apiRange)
    }

    @Test
    fun trailingSinceDailyUsesDayPrecision() {
        assertEquals("2026/12/14", trailingSince(ReportStep.DAILY, LocalDate.of(2026, 12, 25)))
    }

    @Test
    fun trailingSinceWeeklyUsesIsoWeekPrecision() {
        assertEquals("2026/W41", trailingSince(ReportStep.WEEKLY, LocalDate.of(2026, 12, 25)))
    }

    @Test
    fun trailingSinceWeeklyCrossesIsoYearBoundary() {
        assertEquals("2020/W42", trailingSince(ReportStep.WEEKLY, LocalDate.of(2021, 1, 1)))
    }

    @Test
    fun trailingSinceFortnightlySubtractsTwoWeeksPerPeriod() {
        assertEquals("2026/W30", trailingSince(ReportStep.FORTNIGHTLY, LocalDate.of(2026, 12, 25)))
    }

    @Test
    fun trailingSinceMonthlyUsesMonthPrecision() {
        assertEquals("2026/01", trailingSince(ReportStep.MONTHLY, LocalDate.of(2026, 12, 25)))
    }

    @Test
    fun trailingSinceQuarterlySubtractsThreeMonthsPerPeriod() {
        assertEquals("2024/03", trailingSince(ReportStep.QUARTERLY, LocalDate.of(2026, 12, 25)))
    }

    @Test
    fun trailingSinceYearlyUsesYearPrecision() {
        assertEquals("2015", trailingSince(ReportStep.YEARLY, LocalDate.of(2026, 12, 25)))
    }

    @Test
    fun filterRequestsRoundTripAndConsume() {
        val requests = ViewerFilterRequests()
        assertNull(requests.charts.value)
        assertNull(requests.history.value)

        val charts = ChartsFilterRequest(
            entity = ChartEntity.ALBUMS,
            filter = EntityFilter.Artist("Ado Itou", associated = true),
        )
        val history = HistoryFilterRequest(
            range = HistoryRange(HistoryPeriod.YEAR, LocalDate.of(2026, 12, 25)),
            filter = EntityFilter.Track(listOf("Ado", "Giga"), "Kyoufuu All Back"),
            associated = false,
        )

        requests.requestCharts(charts)
        requests.requestHistory(history)

        assertEquals(charts, requests.charts.value)
        assertEquals(history, requests.history.value)
        assertEquals(charts, requests.consumeCharts())
        assertEquals(history, requests.consumeHistory())
        assertNull(requests.consumeCharts())
        assertNull(requests.consumeHistory())
        assertNull(requests.charts.value)
        assertNull(requests.history.value)
    }
}
