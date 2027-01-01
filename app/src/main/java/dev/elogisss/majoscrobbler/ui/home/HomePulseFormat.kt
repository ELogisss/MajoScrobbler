package dev.elogisss.majoscrobbler.ui.home

import dev.elogisss.majoscrobbler.maloja.RangeInfo
import dev.elogisss.majoscrobbler.viewer.HistoryPeriod
import dev.elogisss.majoscrobbler.viewer.HistoryRange
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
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
    zoneId: ZoneId = ZoneOffset.UTC,
): String {
    if (range.fromStamp <= 0L) {
        return localizedFallbackRangeLabel(range.description, locale)
    }
    val from = Instant.ofEpochSecond(range.fromStamp).atZone(zoneId)
    val to = if (range.toStamp > range.fromStamp) {
        Instant.ofEpochSecond(range.toStamp).atZone(zoneId)
    } else {
        from
    }
    // Los rangos compuestos (trailing/cumulative) comparten el inicio del primer scrobble;
    // la fecha que identifica cada fila es el final de su periodo.
    val composite = range.fromString.isNotBlank() &&
        range.toStr.isNotBlank() &&
        range.fromString != range.toStr
    val anchor = if (composite) to else from
    val anchorString = (if (composite) range.toStr else range.fromString).trim()
    formatPulseStringLabel(anchorString, anchor, locale, zoneId)?.let { return it }
    return formatPulseTimestampLabel(from, to, composite, range.description, locale)
}

private fun formatPulseStringLabel(
    value: String,
    anchor: java.time.ZonedDateTime,
    locale: Locale,
    zoneId: ZoneId,
): String? {
    if (value.isBlank()) return null
    val parts = value.split('/').filter { it.isNotEmpty() }
    val pattern: String
    val date: java.time.temporal.TemporalAccessor
    when {
        parts.size >= 3 -> {
            val year = parts[0].toIntOrNull() ?: return null
            val month = parts[1].toIntOrNull() ?: return null
            val day = parts[2].toIntOrNull() ?: return null
            pattern = "d MMM"
            date = runCatching { LocalDate.of(year, month, day) }.getOrNull() ?: return null
        }

        parts.size == 2 && parts[1].startsWith("W", ignoreCase = true) -> {
            pattern = "d MMM"
            date = anchor
        }

        parts.size == 2 -> {
            val year = parts[0].toIntOrNull() ?: return null
            val month = parts[1].toIntOrNull() ?: return null
            pattern = "MMM yyyy"
            date = runCatching { YearMonth.of(year, month) }.getOrNull() ?: return null
        }

        parts.size == 1 -> {
            val year = parts[0].toIntOrNull() ?: return null
            pattern = "yyyy"
            date = runCatching { LocalDate.of(year, 1, 1) }.getOrNull() ?: return null
        }

        else -> return null
    }
    return runCatching {
        DateTimeFormatter.ofPattern(pattern, locale).withZone(zoneId).format(date)
    }.getOrNull()
}

private fun formatPulseTimestampLabel(
    from: java.time.ZonedDateTime,
    to: java.time.ZonedDateTime,
    composite: Boolean,
    fallback: String,
    locale: Locale,
): String {
    val sameYear = from.year == to.year
    val sameMonth = sameYear && from.monthValue == to.monthValue
    val pattern = when {
        !composite && ChronoUnit.DAYS.between(from, to) >= 300 -> "yyyy"
        sameMonth && from.dayOfMonth == 1 && to.dayOfMonth >= 25 -> "MMM yyyy"
        sameYear && from.dayOfMonth == 1 && to.dayOfMonth >= 25 -> "MMM"
        else -> "d MMM"
    }
    return runCatching {
        DateTimeFormatter.ofPattern(pattern, locale).format(from)
    }.getOrDefault(fallback)
}

/** Limpia descripciones inglesas de Maloja («until December 2026», «until Week 40 2026»). */
private fun localizedFallbackRangeLabel(description: String, locale: Locale): String {
    val trimmed = description.trim()
    val untilMatch = Regex("^until\\s+", RegexOption.IGNORE_CASE).find(trimmed)
        ?: return description
    val remainder = trimmed.substring(untilMatch.range.last + 1).trim()
    val weekMatch = Regex("^Week\\s+(\\d+)\\s+(\\d{4})$", RegexOption.IGNORE_CASE)
        .matchEntire(remainder)
    if (weekMatch != null) {
        val weekWord = if (locale.language == "es") "Semana" else "Week"
        return "$weekWord ${weekMatch.groupValues[1]} ${weekMatch.groupValues[2]}"
    }
    val parsedMonth = runCatching {
        YearMonth.parse(remainder, DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH))
    }.getOrNull() ?: return remainder
    return runCatching {
        DateTimeFormatter.ofPattern("MMM yyyy", locale).format(parsedMonth)
    }.getOrDefault(remainder)
}

/**
 * Convierte la fila de Pulse en el mismo rango que entiende Historial para abrir los scrobbles
 * de ese día, semana, mes o año.
 */
fun pulsePointHistoryRange(
    range: RangeInfo,
    period: HomePulsePeriod,
    zoneId: ZoneId = ZoneOffset.UTC,
): HistoryRange? {
    val date = if (range.fromStamp > 0L) {
        Instant.ofEpochSecond(range.fromStamp).atZone(zoneId).toLocalDate()
    } else {
        parsePulseFromString(range.fromString)
    } ?: return null
    return when (period) {
        HomePulsePeriod.DAY -> HistoryRange(HistoryPeriod.DAY, date)
        HomePulsePeriod.WEEK -> HistoryRange(HistoryPeriod.WEEK, date)
        HomePulsePeriod.MONTH -> HistoryRange(HistoryPeriod.MONTH, date.withDayOfMonth(1))
        HomePulsePeriod.YEAR -> HistoryRange(HistoryPeriod.YEAR, date.withDayOfYear(1))
    }
}

private fun parsePulseFromString(fromString: String): LocalDate? {
    val parts = fromString.trim().split('/').filter { it.isNotEmpty() }
    if (parts.isEmpty()) return null
    val year = parts[0].toIntOrNull() ?: return null
    return when (parts.size) {
        1 -> runCatching { LocalDate.of(year, 1, 1) }.getOrNull()
        2 -> runCatching {
            val month = parts[1].toIntOrNull() ?: return null
            LocalDate.of(year, month, 1)
        }.getOrNull()
        3 -> runCatching {
            LocalDate.of(year, parts[1].toInt(), parts[2].toInt())
        }.getOrNull()
        else -> null
    }
}
