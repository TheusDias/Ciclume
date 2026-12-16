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
    onChange: (ScheduleChanges) -> Boolean
) {
    val context = LocalContext.current
    val pickerContext = emeraldPickerContext(context)
    val haptic = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    val now = rememberShiftInstant()
    val today = schedule.config.local(now).toLocalDate()
    var shownMonthText by rememberSaveable { mutableStateOf(YearMonth.from(today).toString()) }
    var selectedDayText by rememberSaveable { mutableStateOf(today.toString()) }
    var editingStartText by rememberSaveable { mutableStateOf<String?>(null) }
    var addingExtra by rememberSaveable { mutableStateOf(false) }
    var removingStartText by rememberSaveable { mutableStateOf<String?>(null) }
    var sharing by rememberSaveable { mutableStateOf(false) }
    var showingDay by rememberSaveable { mutableStateOf(false) }
    var restoreError by rememberSaveable(selectedDayText) { mutableStateOf<String?>(null) }
    val writeError = "Não foi possível salvar a alteração. Tente novamente."
    val month = YearMonth.parse(shownMonthText)
    val selectedDay = LocalDate.parse(selectedDayText)

    fun selectDay(day: LocalDate, openDetails: Boolean = false) {
        shownMonthText = YearMonth.from(day).toString()
        selectedDayText = day.toString()
        showingDay = openDetails
    }

    Column(verticalArrangement = Arrangement.spacedBy(Space.Sm)) {
        Text("Escala ${schedule.config.regime.label}", style = MaterialTheme.typography.labelMedium)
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
            onToday = { selectDay(LocalDate.now(schedule.config.zone)) },
            onShare = { sharing = true }
        )
    }

    if (showingDay && !addingExtra && editingStartText == null && removingStartText == null) {
        ShiftDaySheet(
            day = selectedDay,
            schedule = schedule,
            restoreError = restoreError,
            onDismiss = { showingDay = false },
            onEdit = { editingStartText = it.id },
            onRemove = { removingStartText = it.id },
            onRestoreDayOff = { original ->
                if (schedule.canRestore(original, keepMove = true)) {
                    restoreError = if (onChange(changes.copy(daysOff = changes.daysOff - original))) {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        null
                    } else writeError
                } else {
                    restoreError = "Remarque ou remova o plantão que coincide com esse horário para desfazer a folga."
                }
            },
            onAddExtra = { addingExtra = true }
        )
    }
    if (addingExtra || editingStartText != null) {
        val occurrence = schedule.occurrencesOn(selectedDay).firstOrNull { it.id == editingStartText }
        val start = occurrence?.let { schedule.config.local(it.start) }
        val extra = occurrence?.extra ?: true
        val original = occurrence?.origin
        var editError by rememberSaveable(editingStartText) { mutableStateOf<String?>(null) }
        var duration by rememberSaveable(editingStartText) {
            mutableStateOf(hoursInput(occurrence?.minutes ?: schedule.defaultExtraMinutes))
        }
        val minutes = if (extra) parseHours(duration) else occurrence?.minutes
        val keepsLegacyExtra = occurrence?.let {
            it.extra && schedule.config.recurrence == Recurrence.Legacy12x36 &&
                it.origin !in changes.extraMinutes && minutes == it.minutes
        } == true
        val elapsedExtra = extra && !keepsLegacyExtra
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
                        instructions = if (extra) "Informe a data e o horário de entrada."
                            else "Escolha a nova data e hora de início deste plantão.",
                        saveLabel = if (extra) "Salvar extra" else "Salvar troca",
                        leadingFields = {
                            if (extra) HoursField("Duração em horas (ex.: 8 ou 8:30)", duration) { duration = it }
                        },
                        restore = occurrence?.takeIf(schedule::isMoved)?.let { shifted ->
                            {
                                when {
                                    !schedule.canRestore(shifted.origin, keepMove = false) ->
                                        editError = "O horário original coincide com outro plantão."
                                    !onChange(changes.copy(moves = changes.moves - shifted.origin)) ->
                                        editError = writeError
                                    else -> {
                                        val restored = checkNotNull(schedule.originalOccurrence(shifted.origin))
                                        selectDay(schedule.config.local(restored.start).toLocalDate(), openDetails = true)
                                        dismiss()
                                    }
                                }
                            }
                        },
                        preview = { destination ->
                            minutes?.let { ShiftTimePreview(destination, end = schedule.config.local(
                                schedule.proposedEnd(destination, it, elapsedExtra))) }
                        },
                        validate = { destination ->
                            when {
                                minutes == null -> "Informe uma duração de até $MAX_SHIFT_HOURS horas."
                                schedule.config.zone.rules.getValidOffsets(destination).isEmpty() ->
                                    "Esse horário não existe no fuso da escala. Escolha outro horário."
                                schedule.isAvailable(destination, minutes = minutes, ignoringId = occurrence?.id, extra = elapsedExtra) -> null
                                else -> "Esse horário coincide com outro plantão. Escolha outro horário."
                            }
                        },
                        warning = { destination ->
                            minutes?.let { length -> schedule.shortestNearbyGap(destination, minutes = length, ignoringId = occurrence?.id, extra = elapsedExtra) }?.let { minutes ->
                                val interval = if (minutes == 0L) "sem intervalo" else "com ${durationLabel(minutes)} de intervalo"
                                "Intervalo curto: este plantão ficaria $interval em relação a outro turno. Confira antes de salvar."
                            }
                        },
                        onCancel = dismiss,
                        onSave = { date, time ->
                            val destination = checkNotNull(shiftReference(date, time))
                            val updated = when {
                                extra -> changes.copy(
                                    extras = changes.extras - setOfNotNull(original) + destination,
                                    extraMinutes = (changes.extraMinutes - setOfNotNull(original)) +
                                        if (keepsLegacyExtra) emptyMap() else mapOf(destination to checkNotNull(minutes))
                                )
                                else -> changes.copy(moves = changes.moves + (checkNotNull(original) to destination))
                            }
                            if (onChange(updated)) {
                                restoreError = null
                                selectDay(destination.toLocalDate(), openDetails = true)
                                dismiss()
                            } else editError = writeError
                        }
                    )
                    editError?.let { Text(it, color = colors.error) }
                }
            }
        }
    }
    removingStartText?.let {
        val occurrence = schedule.occurrencesOn(selectedDay).firstOrNull { shift -> shift.id == it }
            ?: return@let
        val start = schedule.config.local(occurrence.start)
        val extra = occurrence.extra
        val title = if (extra) "Remover extra" else "Marcar folga"
        EmeraldDialog(
            title = title,
            glyph = Glyph.Rest,
            onDismiss = { removingStartText = null },
            confirmLabel = title,
            accent = if (extra) LocalShiftColors.current.extra else LocalShiftColors.current.dayOff,
            onConfirm = {
                val saved = onChange(
                    if (extra) changes.copy(extras = changes.extras - occurrence.origin, extraMinutes = changes.extraMinutes - occurrence.origin)
                    else changes.copy(daysOff = changes.daysOff + occurrence.origin)
                )
                restoreError = if (saved) null else writeError
                if (saved) {
                    if (!extra) selectDay(start.toLocalDate(), openDetails = true)
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                }
                removingStartText = null
            }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Space.Sm)) {
                Text(
                    if (extra) "Este plantão extra será retirado da escala."
                    else "Este plantão sairá da sua escala pessoal e do total de horas previstas. Os demais plantões seguem o ciclo normal. Você pode desfazer a folga nos detalhes do dia."
                )
                ShiftTimePreview(start, title = "Plantão afetado", end = schedule.config.local(occurrence.end))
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
                    Triple(0, "Plantões do mês", "Envie a lista com os horários de cada turno."),
                    Triple(1, "Dias sem plantão", "Inclui só dias sem horas de plantão. Dias apenas com saída ficam de fora."),
                    Triple(2, "Dias sem entrada", "Inclui dias com saída ou continuação de um turno anterior.")
                ).forEach { (option, label, description) ->
                    EmeraldAction(
                        if (option == 1) Glyph.Rest else Glyph.Calendar,
                        label,
                        description,
                        onClick = {
                            sharing = false
                            val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(Intent.EXTRA_TEXT, shareSchedule(schedule, month, daysOff = option == 1, noEntry = option == 2))
                            context.startActivity(Intent.createChooser(send, "Compartilhar escala"))
                        }
                    )
                }
            }
        }
    }
}
