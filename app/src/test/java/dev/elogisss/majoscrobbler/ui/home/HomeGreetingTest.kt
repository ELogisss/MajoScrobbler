package dev.elogisss.majoscrobbler.ui.home

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeGreetingTest {
    @Test
    fun phraseListHasAtLeast60UniqueSpanishPhrases() {
        val texts = HomeGreetingPhrases.map { it.text }
        assertTrue("Hay ${texts.size} frases", texts.size >= 60)
        assertEquals(texts.size, texts.toSet().size)
        assertTrue(texts.all { it.isNotBlank() })
        assertTrue("Frases demasiado largas para 2 líneas a 360dp", texts.all { it.length <= 36 })
    }

    @Test
    fun sameDateAndDayPartAlwaysReturnsSamePhrase() {
        val date = LocalDate.of(2026, 12, 22)
        val morning = selectHomeGreeting(date, LocalTime.of(9, 15), Hemisphere.NORTH)
        val sameMorning = selectHomeGreeting(date, LocalTime.of(11, 45), Hemisphere.NORTH)
        val differentMorningRecompose = selectHomeGreeting(date, LocalTime.of(6, 0), Hemisphere.NORTH)
        assertEquals(morning, sameMorning)
        assertEquals(morning, differentMorningRecompose)
    }

    @Test
    fun newBankRemovesOldGenericGreetingAndRotatesBetweenSessions() {
        val texts = HomeGreetingPhrases.map { it.text }
        assertFalse("Escucha, guarda, recuerda." in texts)
        val date = LocalDate.of(2026, 12, 22)
        val time = LocalTime.of(9, 15)
        val rotations = (0 until 12).map { rotation ->
            selectHomeGreeting(date, time, Hemisphere.NORTH, rotation = rotation)
        }
        assertTrue(rotations.toSet().size > 2)
        assertEquals(
            selectHomeGreeting(date, time, Hemisphere.NORTH, rotation = 5),
            selectHomeGreeting(date, time, Hemisphere.NORTH, rotation = 5),
        )
    }

    @Test
    fun dayPartsWeekdaysAndSeasonsChangeSelection() {
        val dates = (1..60).map { day -> LocalDate.of(2026, 1, 1).plusDays(day.toLong()) }
        val parts = DayPart.entries.map { part ->
            val hour = when (part) {
                DayPart.MADRUGADA -> 3
                DayPart.MANANA -> 9
                DayPart.MEDIODIA -> 13
                DayPart.TARDE -> 18
                DayPart.NOCHE -> 22
            }
            dates.map { date -> selectHomeGreeting(date, LocalTime.of(hour, 0), Hemisphere.NORTH) }.toSet()
        }
        assertTrue(parts.flatten().toSet().size > 5)

        val mondays = dates.filter { it.dayOfWeek == DayOfWeek.MONDAY }
        val sundays = dates.filter { it.dayOfWeek == DayOfWeek.SUNDAY }
        val mondayTexts = mondays.map { selectHomeGreeting(it, LocalTime.of(9, 0), Hemisphere.NORTH) }.toSet()
        val sundayTexts = sundays.map { selectHomeGreeting(it, LocalTime.of(9, 0), Hemisphere.NORTH) }.toSet()
        assertNotEquals(mondayTexts, sundayTexts)

        val winter = selectHomeGreeting(LocalDate.of(2026, 1, 15), LocalTime.of(9, 0), Hemisphere.NORTH)
        val summer = selectHomeGreeting(LocalDate.of(2026, 7, 15), LocalTime.of(9, 0), Hemisphere.NORTH)
        assertNotEquals(winter, summer)
    }

    @Test
    fun seasonFollowsHemisphereAndUnknownHemisphereUsesNoSeasonalPhrases() {
        assertEquals(Season.INVIERNO, seasonFor(LocalDate.of(2026, 1, 10), Hemisphere.NORTH))
        assertEquals(Season.VERANO, seasonFor(LocalDate.of(2026, 1, 10), Hemisphere.SOUTH))
        assertEquals(Season.VERANO, seasonFor(LocalDate.of(2026, 7, 10), Hemisphere.NORTH))
        assertEquals(Season.INVIERNO, seasonFor(LocalDate.of(2026, 7, 10), Hemisphere.SOUTH))
        assertNull(seasonFor(LocalDate.of(2026, 7, 10), null))

        val seasonalTexts = HomeGreetingPhrases
            .filter { it.seasons.isNotEmpty() }
            .map { it.text }
            .toSet()
        val date = LocalDate.of(2026, 1, 1)
        val allYearUnknown = generateSequence(date) { it.plusDays(1) }
            .take(366)
            .flatMap { day ->
                DayPart.entries.map { part ->
                    val hour = when (part) {
                        DayPart.MADRUGADA -> 3
                        DayPart.MANANA -> 9
                        DayPart.MEDIODIA -> 13
                        DayPart.TARDE -> 18
                        DayPart.NOCHE -> 22
                    }
                    selectHomeGreeting(day, LocalTime.of(hour, 0), hemisphere = null)
                }
            }
            .toSet()
        assertTrue(allYearUnknown.isNotEmpty())
        assertFalse(allYearUnknown.any { it in seasonalTexts })
    }

    @Test
    fun countryMapsToHemisphereOrUnknown() {
        assertEquals(Hemisphere.NORTH, hemisphereForCountry("ES"))
        assertEquals(Hemisphere.SOUTH, hemisphereForCountry("ar"))
        assertEquals(Hemisphere.SOUTH, hemisphereForCountry("AU"))
        assertNull(hemisphereForCountry(""))
        assertNull(hemisphereForCountry("XX"))
        assertNotNull(seasonFor(LocalDate.of(2026, 4, 1), Hemisphere.NORTH))
    }
}
