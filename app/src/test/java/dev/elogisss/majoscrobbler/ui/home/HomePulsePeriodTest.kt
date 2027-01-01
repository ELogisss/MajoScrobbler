package dev.elogisss.majoscrobbler.ui.home

import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.viewer.ReportStep
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class HomePulsePeriodTest {
    @Test
    fun periodsMapToMalojaStepAndLabels() {
        assertEquals("day", HomePulsePeriod.DAY.apiStep)
        assertEquals("week", HomePulsePeriod.WEEK.apiStep)
        assertEquals("month", HomePulsePeriod.MONTH.apiStep)
        assertEquals("year", HomePulsePeriod.YEAR.apiStep)
        assertEquals(R.string.home_pulse_day, HomePulsePeriod.DAY.labelRes)
        assertEquals(R.string.home_pulse_week, HomePulsePeriod.WEEK.labelRes)
        assertEquals(R.string.home_pulse_month, HomePulsePeriod.MONTH.labelRes)
        assertEquals(R.string.home_pulse_year, HomePulsePeriod.YEAR.labelRes)
    }

    @Test
    fun sinceUsesTwelveTrailingPeriods() {
        val now = LocalDate.of(2026, 12, 25)
        assertEquals("2026/12/14", HomePulsePeriod.DAY.since(now))
        assertEquals("2026/W41", HomePulsePeriod.WEEK.since(now))
        assertEquals("2026/01", HomePulsePeriod.MONTH.since(now))
        assertEquals("2015", HomePulsePeriod.YEAR.since(now))
    }

    @Test
    fun defaultAndUnknownNamesFallBackToMonth() {
        assertEquals(HomePulsePeriod.MONTH, HomePulsePeriod.fromName(null))
        assertEquals(HomePulsePeriod.MONTH, HomePulsePeriod.fromName("NO_EXISTE"))
        assertEquals(HomePulsePeriod.YEAR, HomePulsePeriod.fromName("YEAR"))
    }

    @Test
    fun periodsMapToInsightsReportStep() {
        assertEquals(ReportStep.DAILY, HomePulsePeriod.DAY.reportStep)
        assertEquals(ReportStep.WEEKLY, HomePulsePeriod.WEEK.reportStep)
        assertEquals(ReportStep.MONTHLY, HomePulsePeriod.MONTH.reportStep)
        assertEquals(ReportStep.YEARLY, HomePulsePeriod.YEAR.reportStep)
    }
}
