package com.example.escaladeplantes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.example.escaladeplantes.ui.EmeraldIcon
import com.example.escaladeplantes.ui.EmeraldTextAction
import com.example.escaladeplantes.ui.Glyph
import com.example.escaladeplantes.ui.StatusPill
import com.example.escaladeplantes.ui.theme.LocalShiftColors
import com.example.escaladeplantes.ui.theme.Space
import java.time.Instant
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

private val shortShiftDate = DateTimeFormatter.ofPattern("EEE, dd/MM", Locale.forLanguageTag("pt-BR"))

@Composable
internal fun rememberShiftInstant(): Instant {
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Instant.now()
            delay(60_000L - Math.floorMod(now.toEpochMilli(), 60_000L))
        }
    }
    return now
}

@Composable
internal fun ShiftOverview(schedule: ShiftSchedule, instant: Instant, onOpenDay: (LocalDate) -> Unit) {
    val active = schedule.activeOccurrence(instant)
    val occurrence = active ?: schedule.nextOccurrence(instant)
    val start = schedule.config.local(occurrence.start)
    val end = schedule.config.local(occurrence.end)
    val remaining = Duration.between(instant, if (active != null) occurrence.end else occurrence.start)
    val colors = MaterialTheme.colorScheme
    val eventColors = LocalShiftColors.current
    val night = startsAtNight(start)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
        border = BorderStroke(Space.Stroke, colors.outlineVariant)
    ) {
        Column(
            Modifier.padding(start = Space.Lg, end = Space.Lg, top = Space.Md, bottom = Space.Xs),
            verticalArrangement = Arrangement.spacedBy(Space.Sm)
        ) {
            Text(
                if (active != null) "Em plantão" else "Próximo plantão",
                style = MaterialTheme.typography.titleLarge
            )
            ShiftBadges(schedule, start, occurrence = occurrence)
            ShiftTimes(
                start,
                end = end,
                accent = if (night) eventColors.night else colors.primary,
                leadingTimeStyle = MaterialTheme.typography.displaySmall,
                framed = false
            )
            if (active != null) {
                val elapsed = Duration.between(occurrence.start, instant).seconds
                LinearProgressIndicator(
                    progress = { (elapsed.toFloat() / (occurrence.minutes * 60)).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.primary,
                    trackColor = colors.onPrimaryContainer.copy(alpha = 0.20f)
                )
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.Sm),
                maxItemsInEachRow = 2
            ) {
                val timing = if (active != null) "Termina" else "Começa"
                Row(
                    modifier = Modifier.weight(1f).align(Alignment.CenterVertically),
                    horizontalArrangement = Arrangement.spacedBy(Space.Sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EmeraldIcon(Glyph.Clock, colors.onPrimaryContainer, 17.dp)
                    Text(
                        if (remaining.seconds < 60) "$timing em menos de 1 min"
                        else "$timing em ${durationLabel(remaining.toMinutes())}",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                EmeraldTextAction(Glyph.Next, "Ver detalhes") {
                    onOpenDay(if (active != null) schedule.config.local(instant).toLocalDate() else start.toLocalDate())
                }
            }
        }
    }
}

private fun startsAtNight(start: LocalDateTime) = start.hour < 6 || start.hour >= 18

@Composable
internal fun ShiftBadges(schedule: ShiftSchedule, start: LocalDateTime, showRegular: Boolean = false, occurrence: ShiftOccurrence? = null) {
    val colors = MaterialTheme.colorScheme
    val statuses = LocalShiftColors.current
    val night = startsAtNight(start)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Space.Sm),
        verticalArrangement = Arrangement.spacedBy(Space.Xs)
    ) {
        StatusPill(
            if (night) "Entrada noturna" else "Entrada diurna",
            if (night) statuses.night else statuses.day,
            if (night) Glyph.Moon else Glyph.Sun
        )
        if (occurrence?.extra ?: schedule.isExtra(start)) {
            StatusPill("Extra", statuses.extra, Glyph.Plus)
        } else if ((occurrence?.let(schedule::isMoved) ?: (schedule.originalStart(start) != start))) {
            StatusPill("Remarcado", statuses.moved, Glyph.Swap)
        } else if (showRegular) {
            StatusPill("Regular", colors.onSurfaceVariant, Glyph.Calendar)
        }
        StatusPill(durationLabel(occurrence?.minutes ?: schedule.minutes(start), showDays = false), colors.onSurfaceVariant, Glyph.Clock)
    }
}

@Composable
internal fun ShiftTimes(
    start: LocalDateTime,
    entryLabel: String = "Entrada",
    accent: Color = MaterialTheme.colorScheme.primary,
    leadingTimeStyle: TextStyle = MaterialTheme.typography.headlineMedium,
    end: LocalDateTime = start.plusHours(SHIFT_HOURS),
    framed: Boolean = true
) {
    val colors = MaterialTheme.colorScheme
    val times: @Composable () -> Unit = {
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(if (framed) Space.Sm else 0.dp),
            horizontalArrangement = Arrangement.spacedBy(Space.Md),
            verticalArrangement = Arrangement.spacedBy(Space.Md),
            maxItemsInEachRow = 2
        ) {
            ShiftTime(entryLabel, start, Glyph.Entry, accent, leadingTimeStyle, Modifier.weight(1f).widthIn(min = 102.dp))
            ShiftTime("Saída", end, Glyph.Exit, accent, leadingTimeStyle, Modifier.weight(1f).widthIn(min = 102.dp))
        }
    }
    if (framed) {
        Surface(
            color = colors.surfaceContainerLow,
            contentColor = colors.onSurface,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(Space.Stroke, colors.outlineVariant),
            content = times
        )
    } else {
        times()
    }
}

@Composable
private fun ShiftTime(
    label: String,
    time: LocalDateTime,
    glyph: Glyph,
    accent: Color,
    timeStyle: TextStyle,
    modifier: Modifier
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(Space.Xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EmeraldIcon(glyph, accent, 16.dp)
            Text(label, color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
        }
        Text(time.format(shiftTimeFormat), style = timeStyle, color = colors.onSurface)
        Text(
            time.format(shortShiftDate).replaceFirstChar { it.uppercase() },
            color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

internal fun durationLabel(totalMinutes: Long, showDays: Boolean = true): String {
    val days = if (showDays) totalMinutes / (24 * 60) else 0L
    val hours = totalMinutes / 60 - days * 24
    return when {
        days > 0 -> {
            val dayLabel = if (days == 1L) "1 dia" else "$days dias"
            if (hours == 0L) dayLabel else "$dayLabel e $hours h"
        }
        totalMinutes % 60 == 0L -> "$hours h"
        hours == 0L -> "$totalMinutes min"
        else -> "$hours h ${totalMinutes % 60} min"
    }
}
