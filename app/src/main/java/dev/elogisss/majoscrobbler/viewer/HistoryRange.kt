package dev.elogisss.majoscrobbler.viewer

import java.time.LocalDate

/** Periodo navegable de la pantalla de historial. */
enum class HistoryPeriod {
    DAY,
    WEEK,
    MONTH,
    YEAR,
    ALL,
}

/** Rango de historial anclado a una fecha, o `ALL` sin fecha. */
data class HistoryRange(
    val period: HistoryPeriod,
    val anchor: LocalDate? = null,
) {
    /** Parámetro `in` de Maloja con la precisión del periodo; `null` para [HistoryPeriod.ALL]. */
    fun apiIn(): String? {
        if (period == HistoryPeriod.ALL) return null
        val date = requireNotNull(anchor) { "HistoryRange ${period.name} requires an anchor" }
        return when (period) {
            HistoryPeriod.DAY -> formatDate(date)
            HistoryPeriod.WEEK -> formatWeek(date)
            HistoryPeriod.MONTH -> formatMonth(date)
            HistoryPeriod.YEAR -> formatYear(date)
            HistoryPeriod.ALL -> null
        }
    }

    /** Rango anterior: resta un día, semana, mes o año. `ALL` es inmutable. */
    fun previous(): HistoryRange = shift(-1)

    /** Rango siguiente: suma un día, semana, mes o año. `ALL` es inmutable. */
    fun next(): HistoryRange = shift(1)

    private fun shift(amount: Long): HistoryRange {
        if (period == HistoryPeriod.ALL) return this
        val date = requireNotNull(anchor) { "HistoryRange ${period.name} requires an anchor" }
        val shifted = when (period) {
            HistoryPeriod.DAY -> date.plusDays(amount)
            HistoryPeriod.WEEK -> date.plusWeeks(amount)
            HistoryPeriod.MONTH -> date.plusMonths(amount)
            HistoryPeriod.YEAR -> date.plusYears(amount)
            HistoryPeriod.ALL -> date
        }
        return copy(anchor = shifted)
    }

    companion object {
        fun allTime(): HistoryRange = HistoryRange(HistoryPeriod.ALL, null)

        fun today(now: LocalDate): HistoryRange = HistoryRange(HistoryPeriod.DAY, now)

        fun chips(now: LocalDate): Map<HistoryPeriod, HistoryRange> =
            HistoryPeriod.entries.associateWith { period ->
                if (period == HistoryPeriod.ALL) {
                    allTime()
                } else {
                    HistoryRange(period, now)
                }
            }

        fun weekNumber(date: LocalDate): Pair<Int, Int> = isoWeekNumber(date)

        fun current(period: ChartPeriod, now: LocalDate): HistoryRange = when (period) {
            ChartPeriod.TODAY -> HistoryRange(HistoryPeriod.DAY, now)
            ChartPeriod.WEEK -> HistoryRange(HistoryPeriod.WEEK, now)
            ChartPeriod.MONTH -> HistoryRange(HistoryPeriod.MONTH, now)
            ChartPeriod.YEAR -> HistoryRange(HistoryPeriod.YEAR, now)
            ChartPeriod.ALL -> allTime()
        }
    }
}
