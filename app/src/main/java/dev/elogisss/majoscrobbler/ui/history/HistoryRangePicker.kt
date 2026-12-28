package dev.elogisss.majoscrobbler.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.ui.components.rememberAppLocale
import dev.elogisss.majoscrobbler.viewer.HistoryPeriod
import dev.elogisss.majoscrobbler.viewer.HistoryRange
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale

/**
 * Selector manual de rango para Historial, con fechas en el idioma de la app:
 * - Día: calendario mensual navegable.
 * - Semana: año escribible + lista de semanas ISO.
 * - Mes: año escribible + lista de meses.
 * - Año: año escribible + lista de años cercanos.
 */
@Composable
fun HistoryRangePickerDialog(
    current: HistoryRange,
    onDismiss: () -> Unit,
    onSelect: (HistoryRange) -> Unit,
    today: LocalDate = LocalDate.now(),
) {
    val appLocale = rememberAppLocale()
    val anchor = current.anchor ?: today
    when (current.period) {
        HistoryPeriod.DAY -> DayPickerDialog(
            anchor = anchor,
            locale = appLocale,
            onDismiss = onDismiss,
            onSelect = onSelect,
        )

        HistoryPeriod.WEEK -> WeekPickerDialog(
            anchor = anchor,
            locale = appLocale,
            onDismiss = onDismiss,
            onSelect = onSelect,
        )

        HistoryPeriod.MONTH -> MonthPickerDialog(
            anchor = anchor,
            locale = appLocale,
            onDismiss = onDismiss,
            onSelect = onSelect,
        )

        HistoryPeriod.YEAR -> YearPickerDialog(
            anchor = anchor,
            onDismiss = onDismiss,
            onSelect = onSelect,
        )

        HistoryPeriod.ALL -> Unit
    }
}

@Composable
private fun DayPickerDialog(
    anchor: LocalDate,
    locale: Locale,
    onDismiss: () -> Unit,
    onSelect: (HistoryRange) -> Unit,
) {
    var month by remember { mutableStateOf(YearMonth.from(anchor)) }
    val monthFormatter = remember(locale) { DateTimeFormatter.ofPattern("MMMM yyyy", locale) }
    val weekdayFormatter = remember(locale) { DateTimeFormatter.ofPattern("EE", locale) }
    val weekdays = remember(locale) {
        val monday = LocalDate.of(2024, 1, 1)
        DayOfWeek.entries.map { day ->
            weekdaysTitle(weekdayFormatter.format(monday.plusDays((day.value - 1).toLong())), locale)
        }
    }
    val days = remember(month) {
        val first = month.atDay(1)
        val leading = first.dayOfWeek.value - 1
        buildList<LocalDate?> {
            repeat(leading) { add(null) }
            for (day in 1..month.lengthOfMonth()) add(month.atDay(day))
            while (size % 7 != 0) add(null)
        }
    }
    PickerDialogFrame(
        title = stringResource(R.string.history_picker_day_title),
        onDismiss = onDismiss,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilledTonalIconButton(
                onClick = { month = month.minusMonths(1) },
                modifier = Modifier.size(48.dp),
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(
                    imageVector = Icons.Filled.ChevronLeft,
                    contentDescription = stringResource(R.string.history_picker_previous_month),
                )
            }
            Text(
                text = monthFormatter.format(month.atDay(1))
                    .replaceFirstChar { it.titlecase(locale) },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            FilledTonalIconButton(
                onClick = { month = month.plusMonths(1) },
                modifier = Modifier.size(48.dp),
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = stringResource(R.string.history_picker_next_month),
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            weekdays.forEach { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            days.chunked(7).forEach { week ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    week.forEach { date ->
                        Box(
                            modifier = Modifier.weight(1f).height(48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (date != null) {
                                val selected = date == anchor
                                Surface(
                                    onClick = {
                                        onSelect(HistoryRange(HistoryPeriod.DAY, date))
                                    },
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                    shape = MaterialTheme.shapes.large,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        Color.Transparent
                                    },
                                    contentColor = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = date.dayOfMonth.toString(),
                                            style = MaterialTheme.typography.bodyLarge,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun weekdaysTitle(label: String, locale: Locale): String =
    label.replaceFirstChar { it.titlecase(locale) }

@Composable
private fun WeekPickerDialog(
    anchor: LocalDate,
    locale: Locale,
    onDismiss: () -> Unit,
    onSelect: (HistoryRange) -> Unit,
) {
    var yearInput by remember { mutableStateOf(HistoryRange.weekNumber(anchor).first.toString()) }
    val year = yearInput.toIntOrNull()?.takeIf { it in 1..9999 }
    val (anchorYear, anchorWeek) = HistoryRange.weekNumber(anchor)
    val selectedYear = year ?: anchorYear
    val formatter = remember(locale) { DateTimeFormatter.ofPattern("d MMM", locale) }
    val weeks = remember(selectedYear) {
        (1..53).mapNotNull { week -> isoWeekDate(selectedYear, week)?.let { week to it } }
    }
    PickerDialogFrame(
        title = stringResource(R.string.history_picker_week_title),
        onDismiss = onDismiss,
    ) {
        YearInput(
            value = yearInput,
            onValueChange = { yearInput = it.filter(Char::isDigit).take(4) },
            onApply = { year?.let { y ->
                onSelect(HistoryRange(HistoryPeriod.WEEK, isoWeekDate(y, 1) ?: LocalDate.of(y, 1, 4)))
            } },
            applyLabel = stringResource(R.string.history_picker_go_week),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 340.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            weeks.forEach { (week, start) ->
                val end = start.plusDays(6)
                val label = stringResource(
                    R.string.history_picker_week_option,
                    week,
                    formatter.format(start),
                    formatter.format(end),
                )
                PickerOption(
                    text = label,
                    selected = selectedYear == anchorYear && week == anchorWeek,
                    onClick = { onSelect(HistoryRange(HistoryPeriod.WEEK, start)) },
                )
            }
        }
    }
}

@Composable
private fun MonthPickerDialog(
    anchor: LocalDate,
    locale: Locale,
    onDismiss: () -> Unit,
    onSelect: (HistoryRange) -> Unit,
) {
    var yearInput by remember { mutableStateOf(anchor.year.toString()) }
    val parsedYear = yearInput.toIntOrNull()?.takeIf { it in 1..9999 }
    val year = parsedYear ?: anchor.year
    val months = remember(locale) {
        (1..12).map { month ->
            month to DateTimeFormatter.ofPattern("MMMM", locale).format(LocalDate.of(2000, month, 1))
        }
    }
    PickerDialogFrame(
        title = stringResource(R.string.history_picker_month_title),
        onDismiss = onDismiss,
    ) {
        YearInput(
            value = yearInput,
            onValueChange = { yearInput = it.filter(Char::isDigit).take(4) },
            onApply = { parsedYear?.let { y ->
                onSelect(HistoryRange(HistoryPeriod.MONTH, LocalDate.of(y, anchor.monthValue, 1)))
            } },
            applyLabel = stringResource(R.string.history_picker_go_month),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 340.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            months.forEach { (month, name) ->
                val label = name.replaceFirstChar { it.titlecase(locale) } + " $year"
                PickerOption(
                    text = label,
                    selected = year == anchor.year && month == anchor.monthValue,
                    onClick = {
                        onSelect(HistoryRange(HistoryPeriod.MONTH, LocalDate.of(year, month, 1)))
                    },
                )
            }
        }
    }
}

@Composable
private fun YearPickerDialog(
    anchor: LocalDate,
    onDismiss: () -> Unit,
    onSelect: (HistoryRange) -> Unit,
) {
    var yearInput by remember { mutableStateOf(anchor.year.toString()) }
    val parsedYear = yearInput.toIntOrNull()?.takeIf { it in 1..9999 }
    val baseYear = parsedYear ?: anchor.year
    val years = remember(baseYear) {
        ((baseYear + 2) downTo (baseYear - 12)).toList()
    }
    PickerDialogFrame(
        title = stringResource(R.string.history_picker_year_title),
        onDismiss = onDismiss,
    ) {
        YearInput(
            value = yearInput,
            onValueChange = { yearInput = it.filter(Char::isDigit).take(4) },
            onApply = { parsedYear?.let { y ->
                onSelect(HistoryRange(HistoryPeriod.YEAR, LocalDate.of(y, 1, 1)))
            } },
            applyLabel = stringResource(R.string.history_picker_go_year),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 340.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            years.forEach { year ->
                PickerOption(
                    text = year.toString(),
                    selected = year == anchor.year,
                    onClick = { onSelect(HistoryRange(HistoryPeriod.YEAR, LocalDate.of(year, 1, 1))) },
                )
            }
        }
    }
}

@Composable
private fun PickerDialogFrame(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                content()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                        Text(stringResource(R.string.history_picker_cancel))
                    }
                }
            }
        }
    }
}

@Composable
private fun YearInput(
    value: String,
    onValueChange: (String) -> Unit,
    onApply: () -> Unit,
    applyLabel: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(stringResource(R.string.history_picker_year_label)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
        )
        Button(
            onClick = onApply,
            enabled = value.toIntOrNull()?.let { it in 1..9999 } == true,
            shapes = ButtonDefaults.shapes(),
            contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
            modifier = Modifier.heightIn(min = ButtonDefaults.MinHeight),
        ) {
            Text(applyLabel, style = ButtonDefaults.textStyleFor(ButtonDefaults.MinHeight))
        }
    }
}

@Composable
private fun PickerOption(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val container = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val content = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = MaterialTheme.shapes.large,
        color = container,
        contentColor = content,
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = content,
                textAlign = TextAlign.Start,
            )
        }
    }
}

/** Fecha del lunes de la semana ISO [week] del [year], o null si esa semana no existe. */
internal fun isoWeekDate(year: Int, week: Int): LocalDate? {
    if (week !in 1..53) return null
    val jan4 = LocalDate.of(year, 1, 4)
    val week1Monday = jan4.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val candidate = week1Monday.plusWeeks((week - 1).toLong())
    val fields = WeekFields.ISO
    val candidateYear = candidate.get(fields.weekBasedYear())
    val candidateWeek = candidate.get(fields.weekOfWeekBasedYear())
    return candidate.takeIf { candidateYear == year && candidateWeek == week }
}
