package dev.elogisss.majoscrobbler.viewer

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields

/** Filtro de entidad aplicable a scrobbles, pulse, performance y charts. */
sealed interface EntityFilter {
    data class Artist(val name: String, val associated: Boolean? = null) : EntityFilter
    data class Track(val artists: List<String>, val title: String) : EntityFilter
    data class Album(val artists: List<String>, val title: String) : EntityFilter
}

/** Paso temporal de los informes, con su traducción a parámetros de Maloja. */
enum class ReportStep(val apiStep: String, val apiStepN: Int) {
    DAILY("day", 1),
    WEEKLY("week", 1),
    FORTNIGHTLY("week", 2),
    MONTHLY("month", 1),
    QUARTERLY("month", 3),
    YEARLY("year", 1),
}

/** Modo de la serie (trail/cumulative) que entiende Maloja. */
enum class ReportMode(val trail: Int, val cumulative: Boolean) {
    STANDARD(1, false),
    TRAILING(2, false),
    LONG_TRAILING(3, false),
    INERT(10, false),
    CUMULATIVE(1, true),
}

/** Consulta tipada de `GET /pulse`. */
data class PulseQuery(
    val from: String? = null,
    val until: String? = null,
    val inRange: String? = null,
    val step: String? = null,
    val stepN: Int? = null,
    val trail: Int? = null,
    val cumulative: Boolean? = null,
    val filter: EntityFilter? = null,
    val associated: Boolean? = null,
    val separate: Boolean? = null,
    val page: Int? = null,
    val perpage: Int? = null,
)

/** Consulta tipada de `GET /performance` (como [PulseQuery] sin paginación). */
data class PerformanceQuery(
    val from: String? = null,
    val until: String? = null,
    val inRange: String? = null,
    val step: String? = null,
    val stepN: Int? = null,
    val trail: Int? = null,
    val cumulative: Boolean? = null,
    val filter: EntityFilter? = null,
    val associated: Boolean? = null,
    val separate: Boolean? = null,
)

/** Entidades con histórico de #1 (`GET /top/artists|tracks|albums`). */
enum class TopHistoryEntity {
    ARTISTS,
    TRACKS,
    ALBUMS,
}

/** Consulta tipada de los históricos de #1. */
data class TopHistoryQuery(
    val from: String? = null,
    val until: String? = null,
    val inRange: String? = null,
    val step: String? = null,
    val stepN: Int? = null,
    val trail: Int? = null,
    val cumulative: Boolean? = null,
    val separate: Boolean? = null,
    val page: Int = 0,
    val perpage: Int = 100,
)

/** Consulta tipada de charts; cada endpoint ignora los filtros que no soporta. */
data class ChartQuery(
    val inRange: String? = null,
    val separate: Boolean? = null,
    val filter: EntityFilter? = null,
)

/** Consulta tipada de scrobbles y recuento de scrobbles. */
data class ScrobblesQuery(
    val page: Int = 0,
    val perpage: Int = 25,
    val inRange: String? = null,
    val filter: EntityFilter? = null,
    val associated: Boolean? = null,
    val reverse: Boolean? = null,
)

/** Parámetros de filtro de entidad ya traducidos a los nombres de la API. */
internal data class EntityFilterParams(
    val artist: String? = null,
    val associated: Boolean? = null,
    val trackArtists: List<String> = emptyList(),
    val title: String? = null,
    val albumArtists: List<String> = emptyList(),
    val albumTitle: String? = null,
)

internal fun EntityFilter?.toParams(fallbackAssociated: Boolean? = null): EntityFilterParams =
    when (this) {
        null -> EntityFilterParams(associated = fallbackAssociated)
        is EntityFilter.Artist -> EntityFilterParams(
            artist = name,
            associated = associated ?: fallbackAssociated,
        )
        is EntityFilter.Track -> EntityFilterParams(
            associated = fallbackAssociated,
            trackArtists = artists,
            title = title,
        )
        is EntityFilter.Album -> EntityFilterParams(
            associated = fallbackAssociated,
            albumArtists = artists,
            albumTitle = title,
        )
    }

/**
 * Parámetro `in`/`from` con la precisión de [step] para el primer periodo de una serie de
 * [count] periodos que termina en el periodo actual de [now].
 *
 * Resta `count - 1` periodos completos desde el inicio del periodo actual, igual que
 * `xranges.firstrange` de Maloja.
 */
fun trailingSince(step: ReportStep, now: LocalDate, count: Int = 12): String {
    require(count >= 1) { "count must be >= 1" }
    val previousPeriods = (count - 1).toLong()
    return when (step) {
        ReportStep.DAILY -> formatDate(now.minusDays(previousPeriods))
        ReportStep.WEEKLY -> formatWeek(
            startOfIsoWeek(now).minusWeeks(previousPeriods * ReportStep.WEEKLY.apiStepN),
        )
        ReportStep.FORTNIGHTLY -> formatWeek(
            startOfIsoWeek(now).minusWeeks(previousPeriods * ReportStep.FORTNIGHTLY.apiStepN),
        )
        ReportStep.MONTHLY -> formatMonth(
            now.withDayOfMonth(1).minusMonths(previousPeriods * ReportStep.MONTHLY.apiStepN),
        )
        ReportStep.QUARTERLY -> formatMonth(
            now.withDayOfMonth(1).minusMonths(previousPeriods * ReportStep.QUARTERLY.apiStepN),
        )
        ReportStep.YEARLY -> formatYear(
            now.withDayOfYear(1).minusYears(previousPeriods * ReportStep.YEARLY.apiStepN),
        )
    }
}

internal fun startOfIsoWeek(date: LocalDate): LocalDate =
    date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

internal fun isoWeekNumber(date: LocalDate): Pair<Int, Int> {
    val fields = WeekFields.ISO
    return date.get(fields.weekBasedYear()) to date.get(fields.weekOfWeekBasedYear())
}

internal fun formatDate(date: LocalDate): String =
    "${date.year.toString().padStart(4, '0')}/" +
        "${date.monthValue.toString().padStart(2, '0')}/" +
        date.dayOfMonth.toString().padStart(2, '0')

internal fun formatWeek(date: LocalDate): String {
    val (year, week) = isoWeekNumber(date)
    return "${year.toString().padStart(4, '0')}/W${week.toString().padStart(2, '0')}"
}

internal fun formatMonth(date: LocalDate): String =
    "${date.year.toString().padStart(4, '0')}/${date.monthValue.toString().padStart(2, '0')}"

internal fun formatYear(date: LocalDate): String = date.year.toString().padStart(4, '0')
