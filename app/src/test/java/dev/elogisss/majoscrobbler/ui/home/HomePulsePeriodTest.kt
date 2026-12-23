package dev.elogisss.majoscrobbler.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class HomePulsePeriodTest {
    @Test
    fun periodsMapToMalojaRangeAndStepParameters() {
        assertEquals("thisweek", HomePulsePeriod.DAY.apiRange)
        assertEquals("day", HomePulsePeriod.DAY.apiStep)
        assertEquals("thismonth", HomePulsePeriod.WEEK.apiRange)
        assertEquals("week", HomePulsePeriod.WEEK.apiStep)
        assertEquals("thisyear", HomePulsePeriod.MONTH.apiRange)
        assertEquals("month", HomePulsePeriod.MONTH.apiStep)
        assertEquals("alltime", HomePulsePeriod.YEAR.apiRange)
        assertEquals("year", HomePulsePeriod.YEAR.apiStep)
    }

    @Test
    fun defaultAndUnknownNamesFallBackToMonth() {
        assertEquals(HomePulsePeriod.MONTH, HomePulsePeriod.fromName(null))
        assertEquals(HomePulsePeriod.MONTH, HomePulsePeriod.fromName("NO_EXISTE"))
        assertEquals(HomePulsePeriod.YEAR, HomePulsePeriod.fromName("YEAR"))
    }
}
