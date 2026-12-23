package dev.elogisss.majoscrobbler.ui.home

import dev.elogisss.majoscrobbler.R

/** Periodo configurable de la gráfica Pulse de Inicio. */
enum class HomePulsePeriod(
    val apiRange: String,
    val apiStep: String,
    val labelRes: Int,
    val subtitleRes: Int,
) {
    DAY("thisweek", "day", R.string.home_pulse_day, R.string.home_pulse_subtitle_day),
    WEEK("thismonth", "week", R.string.home_pulse_week, R.string.home_pulse_subtitle_week),
    MONTH("thisyear", "month", R.string.home_pulse_month, R.string.home_pulse_subtitle),
    YEAR("alltime", "year", R.string.home_pulse_year, R.string.home_pulse_subtitle_year),
    ;

    companion object {
        fun fromName(name: String?): HomePulsePeriod =
            entries.firstOrNull { it.name == name } ?: MONTH
    }
}
