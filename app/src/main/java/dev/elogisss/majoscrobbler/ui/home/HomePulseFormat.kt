package dev.elogisss.majoscrobbler.ui.home

import dev.elogisss.majoscrobbler.maloja.RangeInfo
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Etiqueta corta para un punto del Pulso en el idioma de la app:
 * días y semanas como «20 dic», meses como «dic» o «dic 2026» y años como «2026».
 */
fun formatPulseRangeLabel(
    range: RangeInfo,
    locale: Locale,
    zoneId: ZoneId = ZoneId.systemDefault(),
): String {
    if (range.fromStamp <= 0L) return range.description
    val from = Instant.ofEpochSecond(range.fromStamp).atZone(zoneId)
    val to = if (range.toStamp > range.fromStamp) {
        Instant.ofEpochSecond(range.toStamp).atZone(zoneId)
    } else {
        from
    }
    val sameYear = from.year == to.year
    val sameMonth = sameYear && from.monthValue == to.monthValue
    val pattern = when {
        ChronoUnit.DAYS.between(from, to) >= 300 -> "yyyy"
        sameMonth && from.dayOfMonth == 1 && to.dayOfMonth >= 25 -> "MMM yyyy"
        sameYear && from.dayOfMonth == 1 && to.dayOfMonth >= 25 -> "MMM"
        else -> "d MMM"
    }
    return runCatching {
        DateTimeFormatter.ofPattern(pattern, locale).format(from)
    }.getOrDefault(range.description)
}
