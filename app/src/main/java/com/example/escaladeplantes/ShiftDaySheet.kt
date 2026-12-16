package com.example.escaladeplantes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.escaladeplantes.ui.EmeraldAction
import com.example.escaladeplantes.ui.EmeraldIconButton
import com.example.escaladeplantes.ui.Glyph
import com.example.escaladeplantes.ui.IconTile
import com.example.escaladeplantes.ui.theme.LocalShiftColors
import com.example.escaladeplantes.ui.theme.Space
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ShiftDaySheet(
    day: LocalDate,
    schedule: ShiftSchedule,
    restoreError: String?,
    onDismiss: () -> Unit,
    onEdit: (ShiftOccurrence) -> Unit,
    onRemove: (ShiftOccurrence) -> Unit,
    onRestoreDayOff: (LocalDateTime) -> Unit,
    onAddExtra: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val status = LocalShiftColors.current
    val shifts = schedule.occurrencesOn(day)
    val daysOff = schedule.daysOffOn(day)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    fun closeThen(action: () -> Unit) {
        scope.launch {
            sheetState.hide()
            if (!sheetState.isVisible) action()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.onSurface,
        tonalElevation = 0.dp
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = Space.Lg, end = Space.Lg, bottom = Space.Lg),
            verticalArrangement = Arrangement.spacedBy(Space.Sm)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.Md),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconTile(Glyph.Calendar, colors.primary)
                Text(
                    calendarDateLabel(day),
                    modifier = Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall
                )
                EmeraldIconButton(Glyph.Close, "Fechar detalhes") { closeThen(onDismiss) }
            }
            if (shifts.isEmpty() && daysOff.isEmpty()) {
                DayMessage(Glyph.Today, "Dia livre", "Sem horas de plantão neste dia.", colors.onSurfaceVariant)
            }
            shifts.forEachIndexed { index, occurrence ->
                val start = schedule.config.local(occurrence.start)
                if (index > 0) HorizontalDivider(color = colors.outlineVariant)
                val original = schedule.originLocal(occurrence.origin)
                val moved = schedule.isMoved(occurrence)
                val extra = occurrence.extra
                if (start.toLocalDate() < day) {
                    DayMessage(
                        Glyph.Exit,
                        if (schedule.config.local(occurrence.end).toLocalDate() == day) "Saída de um plantão anterior"
                        else "Continuação de um plantão anterior",
                        "Começou em ${start.format(shiftDateFormat)} às ${start.format(shiftTimeFormat)}.",
                        colors.primary
                    )
                }
                ShiftBadges(schedule, start, showRegular = true, occurrence = occurrence)
                if (moved) {
                    Text(
                        "Horário original: ${original.format(shiftDateFormat)} às ${original.format(shiftTimeFormat)}",
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                ShiftTimes(start, entryLabel = if (moved) "Nova entrada" else "Entrada", end = schedule.config.local(occurrence.end))
                EmeraldAction(
                    Glyph.Swap,
                    when {
                        extra -> "Editar extra"
                        moved -> "Editar troca"
                        else -> "Trocar plantão"
                    },
                    if (extra) "Altere a entrada ou a duração." else "Altere a data ou o horário de início.",
                    onClick = { closeThen { onEdit(occurrence) } },
                    tint = if (extra) status.extra else status.moved,
                    compact = true
                )
                EmeraldAction(
                    Glyph.Rest,
                    if (extra) "Remover extra" else "Marcar folga",
                    if (extra) "Retire este plantão extra do calendário." else "Retire este turno da sua escala pessoal.",
                    onClick = { closeThen { onRemove(occurrence) } },
                    tint = if (extra) status.extra else status.dayOff,
                    compact = true
                )
            }
            daysOff.forEach { original ->
                val time = schedule.dayOffStart(original).format(shiftTimeFormat)
                DayMessage(Glyph.Rest, "Folga registrada", "O plantão das $time foi retirado da sua escala.", status.dayOff)
                EmeraldAction(
                    Glyph.Undo,
                    "Desfazer folga",
                    "Recoloque este plantão na escala.",
                    onClick = { onRestoreDayOff(original) },
                    tint = status.dayOff,
                    compact = true
                )
            }
            if (restoreError != null) {
                Text(
                    restoreError,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = colors.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            EmeraldAction(
                Glyph.Plus,
                "Adicionar plantão extra",
                "Informe a entrada e a duração de um turno avulso.",
                onClick = { closeThen(onAddExtra) },
                tint = status.extra,
                compact = true
            )
        }
    }
}

@Composable
private fun DayMessage(glyph: Glyph, label: String, description: String, tint: Color) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = colors.surfaceContainerLow,
        border = BorderStroke(Space.Stroke, colors.outlineVariant)
    ) {
        Row(
            Modifier.padding(Space.Sm),
            horizontalArrangement = Arrangement.spacedBy(Space.Md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconTile(glyph, tint)
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.titleSmall)
                Text(description, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
}
