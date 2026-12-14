package com.example.escaladeplantes

import android.app.DatePickerDialog
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.window.Dialog
import com.example.escaladeplantes.ui.EmeraldAction
import com.example.escaladeplantes.ui.EmeraldDialog
import com.example.escaladeplantes.ui.Glyph
import com.example.escaladeplantes.ui.emeraldPickerContext
import com.example.escaladeplantes.ui.theme.Space
import com.example.escaladeplantes.ui.theme.LocalShiftColors
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

@Composable
internal fun ShiftCalendar(
    schedule: ShiftSchedule,
    changes: ScheduleChanges,
    onChange: (ScheduleChanges) -> Unit
) {
    val context = LocalContext.current
    val pickerContext = emeraldPickerContext(context)
    val haptic = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    val now = rememberShiftTime()
    val today = now.toLocalDate()
    var shownMonthText by rememberSaveable { mutableStateOf(YearMonth.from(today).toString()) }
    var selectedDayText by rememberSaveable { mutableStateOf(today.toString()) }
    var editingStartText by rememberSaveable { mutableStateOf<String?>(null) }
    var addingExtra by rememberSaveable { mutableStateOf(false) }
    var removingStartText by rememberSaveable { mutableStateOf<String?>(null) }
    var sharing by rememberSaveable { mutableStateOf(false) }
    var showingDay by rememberSaveable { mutableStateOf(false) }
    var restoreError by rememberSaveable(selectedDayText) { mutableStateOf<String?>(null) }
    val month = YearMonth.parse(shownMonthText)
    val selectedDay = LocalDate.parse(selectedDayText)

    fun selectDay(day: LocalDate, openDetails: Boolean = false) {
        shownMonthText = YearMonth.from(day).toString()
        selectedDayText = day.toString()
        showingDay = openDetails
    }

    Column(verticalArrangement = Arrangement.spacedBy(Space.Sm)) {
        ShiftOverview(schedule, now) {
            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
            selectDay(it, openDetails = true)
        }
        CalendarMonth(
            schedule = schedule,
            month = month,
            today = today,
            selectedDay = selectedDay,
            onMonthChange = { selectDay(it.atDay(1)) },
            onPickDate = {
                DatePickerDialog(
                    pickerContext,
                    { _, year, monthIndex, day ->
                        selectDay(LocalDate.of(year, monthIndex + 1, day), openDetails = true)
                    },
                    selectedDay.year,
                    selectedDay.monthValue - 1,
                    selectedDay.dayOfMonth
                ).show()
            },
            onDayClick = { selectDay(it, openDetails = true) },
            onToday = { selectDay(LocalDate.now()) },
            onShare = { sharing = true }
        )
    }

    if (showingDay && !addingExtra && editingStartText == null && removingStartText == null) {
        ShiftDaySheet(
            day = selectedDay,
            schedule = schedule,
            restoreError = restoreError,
            onDismiss = { showingDay = false },
            onEdit = { editingStartText = it.toString() },
            onRemove = { removingStartText = it.toString() },
            onRestoreDayOff = { original ->
                if (schedule.isAvailable(schedule.dayOffStart(original))) {
                    restoreError = null
                    onChange(changes.copy(daysOff = changes.daysOff - original))
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                } else {
                    restoreError = "Remarque ou remova o plantão que coincide com esse horário para desfazer a folga."
                }
            },
            onAddExtra = { addingExtra = true }
        )
    }
    if (addingExtra || editingStartText != null) {
        val start = editingStartText?.let(LocalDateTime::parse)
        val extra = start == null || schedule.isExtra(start)
        val original = start?.let(schedule::originalStart)
        val dismiss = {
            editingStartText = null
            addingExtra = false
        }
        Dialog(onDismissRequest = dismiss) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = colors.surface,
                border = BorderStroke(Space.Stroke, colors.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.imePadding().verticalScroll(rememberScrollState()).padding(Space.Xl),
                    verticalArrangement = Arrangement.spacedBy(Space.Md)
                ) {
                    ReferenceForm(
                        initialDate = (start?.toLocalDate() ?: selectedDay).format(shiftDateFormat),
                        initialTime = start?.format(shiftTimeFormat).orEmpty(),
                        heading = when {
                            addingExtra -> "Adicionar plantão extra"
                            extra -> "Editar plantão extra"
                            else -> "Trocar plantão"
                        },
                        instructions = if (extra) "Informe quando começa o plantão extra de $SHIFT_HOURS horas."
                            else "Escolha a nova data e hora de início deste plantão.",
                        saveLabel = if (extra) "Salvar extra" else "Salvar troca",
                        restore = original?.takeIf { !extra && it != start },
                        validate = { destination ->
                            if (schedule.isAvailable(destination, ignoring = start)) null
                            else "Esse horário coincide com outro plantão. Escolha outro horário."
                        },
                        warning = { destination ->
                            if (extra) schedule.shortestNearbyGap(destination, ignoring = start)?.let { minutes ->
                                val interval = if (minutes == 0L) "sem intervalo" else "com ${durationLabel(minutes)} de intervalo"
                                "Intervalo curto: este plantão ficaria $interval em relação a outro turno. Confira antes de salvar."
                            } else null
                        },
                        onCancel = dismiss,
                        onSave = { date, time ->
                            val destination = checkNotNull(shiftReference(date, time))
                            val updated = when {
                                start == null -> changes.copy(extras = changes.extras + destination)
                                extra -> changes.copy(extras = changes.extras - start + destination)
                                original == destination -> changes.copy(moves = changes.moves - original)
                                else -> changes.copy(moves = changes.moves + (checkNotNull(original) to destination))
                            }
                            restoreError = null
                            onChange(updated)
                            selectDay(destination.toLocalDate(), openDetails = true)
                            dismiss()
                        }
                    )
                }
            }
        }
    }
    removingStartText?.let {
        val start = LocalDateTime.parse(it)
        val extra = schedule.isExtra(start)
        val title = if (extra) "Remover extra" else "Marcar folga"
        EmeraldDialog(
            title = title,
            glyph = Glyph.Rest,
            onDismiss = { removingStartText = null },
            confirmLabel = title,
            accent = if (extra) LocalShiftColors.current.extra else LocalShiftColors.current.dayOff,
            onConfirm = {
                restoreError = null
                onChange(
                    if (extra) changes.copy(extras = changes.extras - start)
                    else changes.copy(daysOff = changes.daysOff + schedule.originalStart(start))
                )
                if (!extra) selectDay(start.toLocalDate(), openDetails = true)
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                removingStartText = null
            }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Space.Sm)) {
                Text(
                    if (extra) "Este plantão extra será retirado da escala."
                    else "Este plantão sairá da sua escala pessoal e do total de horas previstas. Os demais plantões seguem o ciclo normal. Você pode desfazer a folga nos detalhes do dia."
                )
                ShiftTimePreview(start, title = "Plantão afetado")
            }
        }
    }
    if (sharing) {
        EmeraldDialog(
            title = "Compartilhar ${month.format(monthFormat)}",
            glyph = Glyph.Share,
            onDismiss = { sharing = false },
            confirmLabel = "Cancelar"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Space.Sm)) {
                listOf(
                    Triple(false, "Plantões do mês", "Envie a lista com os horários de cada turno."),
                    Triple(true, "Dias sem plantão", "Inclui só dias sem horas de plantão. Dias apenas com saída ficam de fora.")
                ).forEach { (daysOff, label, description) ->
                    EmeraldAction(
                        if (daysOff) Glyph.Rest else Glyph.Calendar,
                        label,
                        description,
                        onClick = {
                            sharing = false
                            val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(Intent.EXTRA_TEXT, shareSchedule(schedule, month, daysOff))
                            context.startActivity(Intent.createChooser(send, "Compartilhar escala"))
                        }
                    )
                }
            }
        }
    }
}
