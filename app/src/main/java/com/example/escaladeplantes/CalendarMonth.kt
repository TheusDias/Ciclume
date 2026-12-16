package com.example.escaladeplantes

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.escaladeplantes.ui.EmeraldIcon
import com.example.escaladeplantes.ui.EmeraldIconButton
import com.example.escaladeplantes.ui.EmeraldDialog
import com.example.escaladeplantes.ui.EmeraldTextAction
import com.example.escaladeplantes.ui.Glyph
import com.example.escaladeplantes.ui.theme.LocalShiftColors
import com.example.escaladeplantes.ui.theme.MonthTransitionMillis
import com.example.escaladeplantes.ui.theme.Space
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val portuguese = Locale.forLanguageTag("pt-BR")
internal val monthFormat = DateTimeFormatter.ofPattern("MMMM 'de' uuuu", portuguese)
private val dayFormat = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", portuguese)
private val weekdays = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")

internal fun calendarDateLabel(day: LocalDate): String =
    day.format(dayFormat).replaceFirstChar { it.titlecase(portuguese) }

internal enum class DayMark(val label: String, val description: String) {
    Entry("Início", "Início de plantão"),
    Exit("Saída", "Saída de plantão"),
    Continuing("Em andamento", "Plantão continua neste dia"),
    Empty("Sem plantão", "Sem horas de plantão neste dia"),
    Moved("Remarcado", "Plantão remarcado"),
    Extra("Extra", "Plantão extra"),
    DayOff("Folga", "Folga registrada")
}

@Composable
internal fun CalendarMonth(
    schedule: ShiftSchedule,
    month: YearMonth,
    today: LocalDate,
    selectedDay: LocalDate,
    onMonthChange: (YearMonth) -> Unit,
    onPickDate: () -> Unit,
    onDayClick: (LocalDate) -> Unit,
    onToday: () -> Unit,
    onShare: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val summary = remember(schedule, month) { schedule.summaryOf(month) }
    val haptic = LocalHapticFeedback.current
    var showTotalsInfo by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(Space.Sm)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.Xs)) {
            Text(
                "Calendário",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f).align(Alignment.CenterVertically).semantics { heading() }
            )
            EmeraldTextAction(Glyph.Today, "Hoje", onToday)
            EmeraldTextAction(Glyph.Share, "Compartilhar", onShare)
        }
        MonthTotals(summary) { showTotalsInfo = true }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = colors.surface,
            shape = MaterialTheme.shapes.extraLarge,
            border = BorderStroke(Space.Stroke, colors.outlineVariant)
        ) {
            Column(
                Modifier.padding(horizontal = Space.Sm, vertical = Space.Sm),
                verticalArrangement = Arrangement.spacedBy(Space.Sm)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = onPickDate,
                        modifier = Modifier.weight(1f).semantics { contentDescription = "Ir para uma data" }
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(Space.Xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                month.format(monthFormat).replaceFirstChar { it.titlecase(portuguese) },
                                modifier = Modifier.weight(1f, fill = false),
                                style = MaterialTheme.typography.titleMedium
                            )
                            EmeraldIcon(Glyph.Down, size = 16.dp)
                        }
                    }
                    EmeraldIconButton(Glyph.Previous, "Mês anterior") {
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onMonthChange(month.minusMonths(1))
                    }
                    EmeraldIconButton(Glyph.Next, "Próximo mês") {
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onMonthChange(month.plusMonths(1))
                    }
                }
                Row(Modifier.fillMaxWidth()) {
                    weekdays.forEach { weekday ->
                        Text(
                            weekday,
                            Modifier.weight(1f),
                            color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                Crossfade(month, animationSpec = tween(MonthTransitionMillis), label = "mês") { shown ->
                    MonthGrid(schedule, shown, today, selectedDay) { day ->
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onDayClick(day)
                    }
                }
                HorizontalDivider(color = colors.outlineVariant)
                FlowRow(
                    modifier = Modifier.padding(horizontal = Space.Sm, vertical = Space.Xs),
                    horizontalArrangement = Arrangement.spacedBy(Space.Md),
                    verticalArrangement = Arrangement.spacedBy(Space.Sm)
                ) {
                    DayMark.entries.forEach { mark ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(Space.Xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CalendarMarker(mark)
                            Text(mark.label, color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
    if (showTotalsInfo) {
        EmeraldDialog("Como o mês é calculado", Glyph.Clock, { showTotalsInfo = false }) {
            Text(
                "Plantões iniciados conta as entradas no mês. Horas previstas soma apenas o tempo de plantão dentro do mês, considerando trocas, folgas e extras. " +
                    "Por exemplo, um plantão das 19h do último dia até as 7h do dia seguinte soma 5h no primeiro mês e 7h no segundo."
            )
        }
    }
}

@Composable
private fun MonthGrid(
    schedule: ShiftSchedule,
    month: YearMonth,
    today: LocalDate,
    selectedDay: LocalDate,
    onDayClick: (LocalDate) -> Unit
) {
    val leading = month.atDay(1).dayOfWeek.value - 1
    val weeks = (leading + month.lengthOfMonth() + 6) / 7
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(weeks) { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                repeat(7) { weekday ->
                    val number = week * 7 + weekday - leading + 1
                    val cell = Modifier.weight(1f)
                    if (number !in 1..month.lengthOfMonth()) {
                        Box(cell)
                    } else {
                        val day = month.atDay(number)
                        val marks = remember(schedule, day) {
                            val shifts = schedule.occurrencesOn(day)
                            buildList {
                                if (shifts.any { schedule.config.local(it.start).toLocalDate() == day }) add(DayMark.Entry)
                                if (shifts.any {
                                    schedule.config.local(it.end).toLocalDate() == day
                                }) add(DayMark.Exit)
                                if (shifts.any {
                                    schedule.config.local(it.start).toLocalDate() < day &&
                                        it.end >= day.plusDays(1).atStartOfDay(schedule.config.zone).toInstant()
                                }) add(DayMark.Continuing)
                                if (shifts.any { schedule.isMoved(it) }) add(DayMark.Moved)
                                if (shifts.any { it.extra }) add(DayMark.Extra)
                                if (schedule.daysOffOn(day).isNotEmpty()) add(DayMark.DayOff)
                                if (isEmpty()) add(DayMark.Empty)
                            }
                        }
                        CalendarDay(day, marks, day == today, day == selectedDay, cell) { onDayClick(day) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CalendarDay(
    day: LocalDate,
    marks: List<DayMark>,
    today: Boolean,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val background by animateColorAsState(
        if (selected || DayMark.Entry in marks) colors.primaryContainer else colors.surface,
        tween(MonthTransitionMillis),
        label = "fundo do dia"
    )
    Surface(
        modifier = modifier
            .heightIn(min = Space.Touch)
            .selectable(selected, role = Role.Button, onClick = onClick)
            .semantics {
                val details = "${calendarDateLabel(day)}, ${marks.joinToString { it.description }}"
                contentDescription = if (today) "Hoje, $details" else details
            },
        color = background,
        contentColor = colors.onSurface,
        shape = MaterialTheme.shapes.small,
        border = when {
            selected -> BorderStroke(2.dp, colors.primary)
            today -> BorderStroke(Space.Stroke, colors.outline)
            else -> null
        }
    ) {
        Column(
            Modifier.padding(vertical = Space.Xs),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
        ) {
            Text(
                day.dayOfMonth.toString(),
                color = if (marks == listOf(DayMark.Empty) && !selected && !today) colors.onSurfaceVariant else colors.onSurface,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected || today) FontWeight.Bold else FontWeight.Medium,
                textDecoration = if (today) TextDecoration.Underline else null
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                maxItemsInEachRow = 3
            ) { marks.forEach { CalendarMarker(it) } }
        }
    }
}

@Composable
private fun MonthTotals(summary: MonthSummary, onExplain: () -> Unit) {
    val hours = summary.minutes / 60
    val minutes = summary.minutes % 60
    val duration = if (minutes == 0L) "$hours h" else "${hours}h ${minutes}min"
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = colors.surface,
        border = BorderStroke(Space.Stroke, colors.outlineVariant)
    ) {
        Row(
            Modifier.padding(start = Space.Md, top = Space.Xs, bottom = Space.Xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.Sm)
        ) {
            MonthMetric(summary.starts.toString(), "Plantões iniciados", Modifier.weight(1f))
            MonthMetric(duration, "Horas previstas", Modifier.weight(1f))
            EmeraldIconButton(Glyph.Info, "Como o mês é calculado", onExplain)
        }
    }
}

@Composable
private fun MonthMetric(value: String, label: String, modifier: Modifier) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.titleMedium)
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun CalendarMarker(mark: DayMark) {
    val colors = MaterialTheme.colorScheme
    val states = LocalShiftColors.current
    val tint = when (mark) {
        DayMark.Entry, DayMark.Exit, DayMark.Continuing -> colors.primary
        DayMark.Empty -> colors.onSurfaceVariant
        DayMark.Moved -> states.moved
        DayMark.Extra -> states.extra
        DayMark.DayOff -> states.dayOff
    }
    Canvas(Modifier.size(8.dp)) {
        val line = 1.35.dp.toPx()
        val radius = size.width / 2 - line / 2
        when (mark) {
            DayMark.Entry -> drawRoundRect(tint, cornerRadius = CornerRadius(1.4.dp.toPx()))
            DayMark.Exit -> drawCircle(tint, radius, style = Stroke(line))
            DayMark.Continuing -> {
                drawLine(tint, Offset(line, size.height / 3), Offset(size.width - line, size.height / 3), line)
                drawLine(tint, Offset(line, size.height * 2 / 3), Offset(size.width - line, size.height * 2 / 3), line)
            }
            DayMark.Empty -> drawLine(tint, Offset(line, center.y), Offset(size.width - line, center.y), line, StrokeCap.Round)
            DayMark.Moved -> drawPath(Path().apply {
                moveTo(center.x, 0f)
                lineTo(size.width, center.y)
                lineTo(center.x, size.height)
                lineTo(0f, center.y)
                close()
            }, tint)
            DayMark.Extra -> {
                drawLine(tint, Offset(line, center.y), Offset(size.width - line, center.y), line, StrokeCap.Round)
                drawLine(tint, Offset(center.x, line), Offset(center.x, size.height - line), line, StrokeCap.Round)
            }
            DayMark.DayOff -> {
                drawCircle(tint, radius, style = Stroke(line))
                drawLine(tint, Offset(center.x - radius / 2, center.y), Offset(center.x + radius / 2, center.y), line)
            }
        }
    }
}
