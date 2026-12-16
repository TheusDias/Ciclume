package com.example.escaladeplantes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import com.example.escaladeplantes.ui.EmeraldAction
import com.example.escaladeplantes.ui.Glyph
import com.example.escaladeplantes.ui.theme.Space
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@Composable
internal fun ScheduleEditor(
    current: ScheduleConfig?,
    onCancel: () -> Unit,
    previousConfigs: () -> List<ScheduleConfig>,
    loadChanges: (ScheduleConfig) -> ScheduleChanges,
    onStepChanged: suspend () -> Unit,
    onSave: (ScheduleConfig) -> Unit
) {
    var selection by rememberSaveable { mutableStateOf(current?.encode()) }
    var choosing by rememberSaveable { mutableStateOf(current == null) }
    val base = remember(selection) { selection?.let(ScheduleConfig::decode) }
    val drafts = rememberSaveableStateHolder()
    LaunchedEffect(choosing, selection) { onStepChanged() }
    BackHandler(choosing && base != null) { choosing = false }
    if (choosing || base == null) {
        Text("Escolha seu regime", style = MaterialTheme.typography.headlineSmall)
        Regime.entries.forEach { option ->
            EmeraldAction(Glyph.Calendar, option.label, option.description, onClick = {
                if (option != base?.regime || base.recurrence == Recurrence.Legacy12x36) {
                    val reference = current?.reference ?: LocalDate.now().atTime(8, 0)
                    selection = ScheduleConfig(reference, option, option.template(reference.toLocalTime()),
                        current?.zone ?: java.time.ZoneId.systemDefault()).encode()
                }
                choosing = false
            })
        }
        val previous = remember { previousConfigs().filter { it.cycleId != current?.cycleId } }
        if (previous.isNotEmpty()) Text("Ciclos anteriores", style = MaterialTheme.typography.titleMedium)
        previous.forEach { config ->
            EmeraldAction(Glyph.Calendar, config.regime.label,
                "Referência de ${config.reference.format(shiftDateFormat)} às ${config.reference.format(shiftTimeFormat)}",
                onClick = { selection = config.encode(); choosing = false })
        }
        TextButton(onClick = { if (base == null) onCancel() else choosing = false }) { Text("Voltar") }
    } else {
        drafts.SaveableStateProvider(base.encode()) {
            ScheduleFields(base, current, { choosing = true }, onCancel, loadChanges, onSave)
        }
    }
}

@Composable
private fun ScheduleFields(
    base: ScheduleConfig,
    current: ScheduleConfig?,
    choose: () -> Unit,
    cancel: () -> Unit,
    loadChanges: (ScheduleConfig) -> ScheduleChanges,
    save: (ScheduleConfig) -> Unit
) {
    val rule = base.recurrence
    val custom = base.regime == Regime.CUSTOM
    var byDays by rememberSaveable { mutableStateOf(rule is Recurrence.Days) }
    var work by rememberSaveable { mutableStateOf(((rule as? Recurrence.Hours)?.work ?: 12).toString()) }
    var rest by rememberSaveable { mutableStateOf(((rule as? Recurrence.Hours)?.rest ?: 36).toString()) }
    val defaultDay = DayDraft(true, base.reference.format(shiftTimeFormat), "8")
    var slots by rememberSaveable {
        mutableStateOf((rule as? Recurrence.Days)?.positions?.joinToString(";") {
            when (it) {
                is CycleDay.Work -> DayDraft(true, it.time.format(shiftTimeFormat), hoursInput(it.minutes)).encode()
                CycleDay.Rest -> defaultDay.copy(working = false).encode()
            }
        } ?: defaultDay.encode())
    }
    val days = slots.split(';').map(DayDraft::decode)
    fun updateDays(updated: List<DayDraft>) { slots = updated.joinToString(";", transform = DayDraft::encode) }

    Text(if (current == null) "Escala ${base.regime.label}" else "Minha escala · ${base.regime.label}",
        style = MaterialTheme.typography.headlineSmall)
    TextButton(onClick = choose) { Text("Alterar regime") }
    if (custom) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.Sm)) {
            FilterChip(selected = !byDays, onClick = { byDays = false }, label = { Text("Por horas") })
            FilterChip(selected = byDays, onClick = { byDays = true }, label = { Text("Por dias") })
        }
    }
    if (byDays) {
        Text("A data de referência corresponde ao dia 1. O ciclo se repete após o último dia.",
            style = MaterialTheme.typography.bodyMedium)
        if (custom) Text("Até $MAX_CYCLE_DAYS dias por sequência.", style = MaterialTheme.typography.bodySmall)
        val first = days.firstOrNull { it.working } ?: defaultDay
        var individual by rememberSaveable { mutableStateOf(custom || days.filter { it.working }.distinct().size > 1) }
        if (!custom) {
            Text(base.regime.description)
            if (!individual) DayFields(first) { updated -> updateDays(days.map { if (it.working) updated else it }) }
            TextButton(onClick = {
                if (individual) updateDays(days.map { if (it.working) first else it })
                individual = !individual
            }) { Text(if (individual) "Usar um horário para todos" else "Ajustar cada dia de trabalho") }
        }
        if (individual) days.forEachIndexed { index, day ->
            fun replace(updated: DayDraft) = updateDays(days.toMutableList().apply { set(index, updated) })
            fun move(offset: Int) = updateDays(days.toMutableList().apply { add(index + offset, removeAt(index)) })
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(Modifier.padding(Space.Sm), verticalArrangement = Arrangement.spacedBy(Space.Xs)) {
                    Text("Dia ${index + 1} · ${if (day.working) "Trabalho" else "Descanso"}",
                        style = MaterialTheme.typography.titleSmall)
                    if (custom) TextButton(onClick = { replace(day.copy(working = !day.working)) }) {
                        Text(if (day.working) "Marcar descanso" else "Marcar trabalho")
                    }
                    if (day.working) DayFields(day, ::replace)
                    if (custom) Row {
                        TextButton(onClick = { move(-1) }, enabled = index > 0) { Text("Subir") }
                        TextButton(onClick = { move(1) }, enabled = index < days.lastIndex) { Text("Descer") }
                        TextButton(onClick = { updateDays(days.filterIndexed { i, _ -> i != index }) },
                            enabled = days.size > 1) { Text("Remover") }
                    }
                }
            }
        }
        if (custom) TextButton(onClick = { updateDays(days + defaultDay.copy(working = false)) },
            enabled = days.size < MAX_CYCLE_DAYS) { Text("Adicionar dia") }
    } else if (custom) {
        HoursField("Trabalho em horas inteiras", work) { work = it }
        HoursField("Descanso em horas inteiras", rest) { rest = it }
    } else {
        Text(base.regime.description, style = MaterialTheme.typography.bodyMedium)
    }

    val parsed = if (byDays) days.map(DayDraft::parse) else emptyList()
    val recurrence = when {
        byDays && parsed.all { it != null } -> Recurrence.Days(parsed.filterNotNull())
        byDays -> null
        custom -> Recurrence.Hours(work.toLongOrNull() ?: -1, rest.toLongOrNull() ?: -1)
        else -> rule
    }
    fun config(reference: LocalDateTime) = recurrence?.let { base.copy(reference = reference, recurrence = it) }
    val cache = remember(base, recurrence) { mutableMapOf<Long, String?>() }
    fun error(reference: LocalDateTime): String? {
        val candidate = config(reference) ?: return "Informe horários e durações válidos nos dias de trabalho."
        val length = (recurrence as? Recurrence.Days)?.positions?.size?.coerceAtLeast(1) ?: 1
        val phase = Math.floorMod(reference.toLocalDate().toEpochDay(), length.toLong())
        if (phase !in cache) cache[phase] = candidate.validationError()
        return cache[phase]
    }
    ReferenceForm(
        initialDate = if (current == null) "" else base.reference.format(shiftDateFormat),
        initialTime = if (current == null) "" else base.reference.format(shiftTimeFormat),
        heading = null,
        instructions = if (byDays) "Selecione a data do dia 1. Fuso da escala: ${base.zone.id}."
            else "Informe a entrada de um plantão conhecido. Fuso da escala: ${base.zone.id}.",
        dateOnly = byDays,
        onCancel = cancel,
        saveLabel = if (current == null) "Abrir calendário" else "Salvar escala",
        validate = ::error,
        preview = { reference ->
            if (error(reference) == null) {
                val candidate = checkNotNull(config(reference))
                val changes = remember(candidate) { loadChanges(candidate) }
                ReferencePreview(candidate, changes)
            }
        },
        onSave = { date, time -> config(checkNotNull(shiftReference(date, time)))?.let(save) }
    )
}

private data class DayDraft(val working: Boolean, val time: String, val hours: String) {
    fun encode() = "${if (working) 1 else 0}|$time|$hours"
    fun parse(): CycleDay? {
        if (!working) return CycleDay.Rest
        val start = parseShiftTime(time) ?: return null
        val minutes = parseHours(hours) ?: return null
        return CycleDay.Work(start, minutes)
    }

    companion object {
        fun decode(value: String): DayDraft {
            val (working, time, hours) = value.split('|', limit = 3)
            return DayDraft(working == "1", time, hours)
        }
    }
}

@Composable
private fun DayFields(day: DayDraft, change: (DayDraft) -> Unit) {
    OutlinedTextField(
        value = day.time,
        onValueChange = { change(day.copy(time = it.filter { char -> char.isDigit() || char == ':' }.take(5))) },
        label = { Text("Entrada (HH:MM)") },
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        singleLine = true
    )
    HoursField("Duração em horas (ex.: 8 ou 8:30)", day.hours) { change(day.copy(hours = it)) }
}

@Composable
internal fun HoursField(label: String, value: String, change: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { change(it.filter { char -> char.isDigit() || char == ':' }.take(7)) },
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        singleLine = true
    )
}

internal fun parseHours(value: String): Long? {
    val parts = value.split(':', limit = 2)
    val hours = parts.first().toLongOrNull() ?: return null
    if (hours !in 0..MAX_SHIFT_HOURS) return null
    val minutes = if (parts.size == 1) 0 else parts[1].takeIf { it.length == 2 }?.toIntOrNull() ?: return null
    return (hours * 60 + minutes).takeIf { minutes in 0..59 && it in 1..MAX_SHIFT_HOURS * 60 }
}

internal fun hoursInput(minutes: Long): String =
    if (minutes % 60 == 0L) (minutes / 60).toString()
    else "${minutes / 60}:${(minutes % 60).toString().padStart(2, '0')}"
