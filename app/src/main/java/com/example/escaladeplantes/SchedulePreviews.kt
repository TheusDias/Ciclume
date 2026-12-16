package com.example.escaladeplantes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.escaladeplantes.ui.RevezSymbol
import com.example.escaladeplantes.ui.theme.Space
import java.time.LocalDateTime

@Composable
internal fun WelcomeToRevez(onStart: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.surface,
        shape = MaterialTheme.shapes.extraLarge,
        border = BorderStroke(Space.Stroke, colors.outlineVariant)
    ) {
        Column(Modifier.padding(Space.Xl), verticalArrangement = Arrangement.spacedBy(Space.Md)) {
            RevezSymbol(size = 48.dp)
            Text(
                stringResource(R.string.welcome_title, stringResource(R.string.app_name)),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall
            )
            Text("Configure seu regime para consultar os próximos plantões e os dias livres.", color = colors.onSurfaceVariant)
            Button(
                onClick = onStart,
                modifier = Modifier.fillMaxWidth().heightIn(min = Space.Touch),
                shape = MaterialTheme.shapes.medium
            ) { Text("Configurar minha escala") }
        }
    }
}

@Composable
internal fun ShiftTimePreview(start: LocalDateTime, title: String = "Prévia do plantão", end: LocalDateTime = start.plusHours(SHIFT_HOURS)) {
    PreviewPanel(title) {
        Text("Entrada · ${start.format(shiftDateFormat)} às ${start.format(shiftTimeFormat)}")
        Text("Saída · ${end.format(shiftDateFormat)} às ${end.format(shiftTimeFormat)}")
    }
}

@Composable
internal fun ReferencePreview(config: ScheduleConfig, changes: ScheduleChanges) {
    val now = rememberShiftInstant()
    val schedule = remember(config, changes) { ShiftSchedule(config, changes) }
    val upcoming = remember(now, schedule) {
        generateSequence(schedule.nextOccurrence(now)) { schedule.nextOccurrence(it.start) }
            .take(3).toList()
    }
    PreviewPanel("Próximos 3 plantões") {
        upcoming.forEach { occurrence ->
            val start = config.local(occurrence.start)
            val end = config.local(occurrence.end)
            Text("${start.format(shiftDateFormat)} às ${start.format(shiftTimeFormat)} até " +
                "${end.format(shiftDateFormat)} às ${end.format(shiftTimeFormat)}")
        }
    }
}

@Composable
private fun PreviewPanel(title: String, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.surfaceContainerLow,
        contentColor = colors.onSurface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(Space.Stroke, colors.outlineVariant)
    ) {
        Column(Modifier.padding(Space.Sm), verticalArrangement = Arrangement.spacedBy(Space.Xs)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            androidx.compose.material3.ProvideTextStyle(MaterialTheme.typography.bodySmall, content)
        }
    }
}
