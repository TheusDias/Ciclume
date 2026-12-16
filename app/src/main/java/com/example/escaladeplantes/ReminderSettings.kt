package com.example.escaladeplantes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import com.example.escaladeplantes.ui.theme.Space
import java.time.Instant
import kotlinx.coroutines.delay

@Composable
internal fun ReminderSettings(
    preference: ReminderPreference,
    schedule: ShiftSchedule?,
    notificationsEnabled: Boolean,
    exactAlarmsEnabled: Boolean,
    channelSilent: Boolean,
    onChange: (ReminderPreference) -> Boolean,
    onNotificationSettings: () -> Unit,
    onExactAlarmSettings: () -> Unit
) {
    var hours by rememberSaveable { mutableStateOf((preference.minutes / 60).toString()) }
    var minutes by rememberSaveable { mutableStateOf((preference.minutes % 60).toString()) }
    var saveFailed by remember { mutableStateOf(false) }
    val draft = parseReminderMinutes(hours, minutes)
    val focus = LocalFocusManager.current
    Column(verticalArrangement = Arrangement.spacedBy(Space.Sm)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = Space.Touch).toggleable(preference.enabled, role = Role.Switch) { enabled ->
                saveFailed = !onChange(preference.copy(enabled = enabled))
            },
            horizontalArrangement = Arrangement.spacedBy(Space.Sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Ativar lembretes", Modifier.weight(1f))
            Switch(checked = preference.enabled, onCheckedChange = null)
        }
        if (preference.enabled) {
            Text("Antecedência de até 7 dias. Use 0 h e 0 min para avisar no início.")
            OutlinedTextField(
                value = hours,
                onValueChange = {
                    hours = it
                    saveFailed = false
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Horas") },
                singleLine = true,
                isError = draft == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            OutlinedTextField(
                value = minutes,
                onValueChange = {
                    minutes = it
                    saveFailed = false
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Minutos") },
                singleLine = true,
                isError = draft == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            if (draft == null) {
                Text(
                    "Preencha os dois campos. Use de 0 a 168 horas e de 0 a 59 minutos, até 168 h no total.",
                    color = MaterialTheme.colorScheme.error
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.Sm)) {
                for ((value, label) in listOf(15 to "15 min", 30 to "30 min", 60 to "1 h", 120 to "2 h", 1440 to "24 h")) {
                    SuggestionChip(
                        onClick = {
                            hours = (value / 60).toString()
                            minutes = (value % 60).toString()
                            saveFailed = false
                            focus.clearFocus()
                        },
                        label = { Text(label) }
                    )
                }
            }
            if (draft != null) ReminderTimePreview(schedule, draft)
            Button(
                enabled = draft != null && draft != preference.minutes,
                onClick = {
                    draft?.let { saveFailed = !onChange(preference.copy(minutes = it)) }
                    focus.clearFocus()
                }
            ) { Text("Salvar antecedência") }
            if (!notificationsEnabled) {
                Text("Ative as notificações do app para receber os lembretes.")
                TextButton(onClick = onNotificationSettings) { Text("Abrir notificações") }
            } else {
                if (!exactAlarmsEnabled) {
                    Text("Sem acesso a alarmes exatos, o Android pode atrasar o aviso.")
                    TextButton(onClick = onExactAlarmSettings) { Text("Permitir alarmes exatos") }
                }
                if (channelSilent) Text("Os lembretes estão sem som e sem vibração nas configurações do Android.")
                TextButton(onClick = onNotificationSettings) { Text("Som e vibração") }
            }
        }
        if (saveFailed) Text("Não foi possível salvar o lembrete. Tente novamente.", color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun ReminderTimePreview(schedule: ShiftSchedule?, lead: Int) {
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Instant.now()
            delay(60_000 - now.toEpochMilli().mod(60_000L))
        }
    }
    val preview = remember(schedule, now, lead) { reminderPreview(schedule, now, lead) }
    Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        Text("Prévia do próximo plantão", style = MaterialTheme.typography.titleSmall)
        if (schedule == null || preview == null) {
            Text("Nenhum plantão disponível para calcular o aviso.")
        } else {
            val shift = schedule.config.local(preview.shift)
            val trigger = schedule.config.local(preview.trigger)
            Text("Plantão em ${shift.format(shiftDateFormat)} às ${shift.format(shiftTimeFormat)}")
            Text("Aviso previsto para ${trigger.format(shiftDateFormat)} às ${trigger.format(shiftTimeFormat)}")
            Text("Fuso da escala · ${schedule.config.zone.id}")
            if (trigger.toLocalDate() < shift.toLocalDate()) Text("O aviso está previsto para um dia anterior ao plantão.")
            if (preview.trigger < now) Text("O horário previsto para o aviso já passou.")
        }
    }
}
