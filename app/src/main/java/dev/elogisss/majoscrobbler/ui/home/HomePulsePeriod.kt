package dev.elogisss.majoscrobbler.ui.home

import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.viewer.ReportStep
import dev.elogisss.majoscrobbler.viewer.trailingSince
import java.time.LocalDate

/** Periodo configurable de la gráfica Pulse de Inicio (12 periodos terminando hoy). */
enum class HomePulsePeriod(
    val step: String,
    val labelRes: Int,
    val subtitleRes: Int,
) {
    DAY("day", R.string.home_pulse_day, R.string.home_pulse_subtitle_day),
    WEEK("week", R.string.home_pulse_week, R.string.home_pulse_subtitle_week),
    MONTH("month", R.string.home_pulse_month, R.string.home_pulse_subtitle),
    YEAR("year", R.string.home_pulse_year, R.string.home_pulse_subtitle_year),
    ;

    /** Valor `step` que entiende Maloja para `/pulse`. */
    val apiStep: String get() = step

    /** Inicio de la serie de 12 periodos que termina en el periodo actual de [now]. */
    fun since(now: LocalDate): String = trailingSince(
        step = when (this) {
            DAY -> ReportStep.DAILY
            WEEK -> ReportStep.WEEKLY
            MONTH -> ReportStep.MONTHLY
            YEAR -> ReportStep.YEARLY
        },
        now = now,
        count = PULSE_PERIODS,
    )

    companion object {
        const val PULSE_PERIODS = 12

        fun fromName(name: String?): HomePulsePeriod =
            entries.firstOrNull { it.name == name } ?: MONTH
    }
}
