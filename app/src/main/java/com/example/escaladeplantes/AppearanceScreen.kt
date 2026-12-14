package com.example.escaladeplantes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.escaladeplantes.ui.EmeraldIcon
import com.example.escaladeplantes.ui.EmeraldIconButton
import com.example.escaladeplantes.ui.EmeraldTextAction
import com.example.escaladeplantes.ui.Glyph
import com.example.escaladeplantes.ui.RevezHeader
import com.example.escaladeplantes.ui.RevezSymbol
import com.example.escaladeplantes.ui.theme.BrandIdentity
import com.example.escaladeplantes.ui.theme.Space
import java.time.LocalDateTime

@Composable
internal fun AppearanceScreen(
    appearance: AppearancePreferences,
    dark: Boolean,
    canSwitchIcon: Boolean,
    onBack: () -> Unit,
    onChange: ((AppearancePreferences) -> AppearancePreferences, BrandIdentity?) -> BrandIdentity
) {
    var feedback by rememberSaveable { mutableStateOf<String?>(null) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        EmeraldIconButton(Glyph.Previous, "Voltar", onBack)
        SectionTitle("Aparência", prominent = true)
    }
    Column(verticalArrangement = Arrangement.spacedBy(Space.Xs)) {
        SectionTitle("Modo de exibição")
        FlowRow(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(Space.Md)
        ) {
            ThemePreference.entries.forEach { mode ->
                val selected = appearance.mode == mode
                Row(
                    modifier = Modifier
                        .heightIn(min = Space.Touch)
                        .selectable(selected, role = Role.RadioButton) {
                            onChange({ it.copy(mode = mode) }, null)
                        }
                        .padding(horizontal = Space.Xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.Xs)
                ) {
                    RadioButton(selected = selected, onClick = null)
                    Text(mode.label, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(Space.Sm)) {
        SectionTitle("Identidade cromática")
        BrandIdentity.entries.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(Space.Sm)) {
                pair.forEach { identity ->
                    IdentityCard(identity, dark, appearance.identity == identity, Modifier.weight(1f)) {
                        onChange({ it.copy(identity = identity) }, null)
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(Space.Sm)) {
        SectionTitle("Prévia interativa")
        AppearancePreview()
    }
    LauncherOptions(appearance, canSwitchIcon, feedback) { enabled, target ->
        val applied = onChange({ it.copy(syncIcon = enabled) }, target)
        feedback = when {
            target == null -> null
            target == applied -> "Ícone ${applied.label} aplicado."
            else -> "O ícone ${target.label} não foi aplicado. O launcher usa ${applied.label}."
        }
    }
    OutlinedButton(
        onClick = {
            val applied = onChange({ AppearancePreferences() }, BrandIdentity.EMERALD)
            feedback = if (applied == BrandIdentity.EMERALD) "Aparência padrão restaurada."
            else "A aparência foi restaurada. O launcher ainda usa ${applied.label}."
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = Space.Touch)
    ) { Text("Restaurar aparência padrão") }
}

@Composable
private fun SectionTitle(text: String, prominent: Boolean = false) {
    val typography = MaterialTheme.typography
    Text(
        text, Modifier.semantics { heading() },
        style = if (prominent) typography.headlineSmall else typography.titleMedium
    )
}

@Composable
private fun IdentityCard(
    identity: BrandIdentity,
    dark: Boolean,
    selected: Boolean,
    modifier: Modifier,
    onSelect: () -> Unit
) {
    val active = MaterialTheme.colorScheme
    val colors = identity.palette(dark).colors
    Surface(
        modifier = modifier.selectable(selected, role = Role.RadioButton, onClick = onSelect),
        shape = MaterialTheme.shapes.medium,
        color = colors.surface,
        contentColor = colors.onSurface,
        border = BorderStroke(if (selected) 2.dp else Space.Stroke, if (selected) colors.primary else active.outlineVariant)
    ) {
        Column(Modifier.padding(Space.Md), verticalArrangement = Arrangement.spacedBy(Space.Sm)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                RevezSymbol(24.dp, identity.palette(dark).symbol)
                Spacer(Modifier.weight(1f))
                if (selected) EmeraldIcon(Glyph.Check, colors.primary, 18.dp)
            }
            Text(identity.label, style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(Space.Xs)) {
                listOf(colors.primary, colors.secondary, colors.primaryContainer, colors.background).forEach { swatch ->
                    Box(Modifier.size(12.dp).background(swatch, CircleShape))
                }
            }
        }
    }
}

private val previewStart = LocalDateTime.of(2026, 12, 4, 19, 0)
private val previewMarks = listOf(DayMark.Entry, DayMark.Exit, DayMark.Moved, DayMark.Extra, DayMark.DayOff)

@Composable
private fun AppearancePreview() {
    var selected by rememberSaveable { mutableStateOf(0) }
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.large,
        color = colors.surface,
        border = BorderStroke(Space.Stroke, colors.outlineVariant)
    ) {
        Column(Modifier.padding(Space.Md), verticalArrangement = Arrangement.spacedBy(Space.Sm)) {
            RevezHeader(showSymbol = true) {}
            Text("Exemplo de escala", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
            Surface(shape = MaterialTheme.shapes.medium, color = colors.primaryContainer) {
                Column(Modifier.padding(Space.Md), verticalArrangement = Arrangement.spacedBy(Space.Xs)) {
                    Text("Próximo plantão", style = MaterialTheme.typography.titleMedium)
                    ShiftTimes(previewStart, leadingTimeStyle = MaterialTheme.typography.titleLarge, framed = false)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.Xs)) {
                previewMarks.forEachIndexed { index, mark ->
                    CalendarDay(
                        previewStart.toLocalDate().plusDays(index.toLong()),
                        listOf(mark), index == 0, selected == index, Modifier.weight(1f)
                    ) { selected = index }
                }
            }
            Column {
                Text(previewMarks[selected].label, style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Space.Sm),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    EmeraldTextAction(Glyph.Today, "Hoje") { selected = 0 }
                    Button(
                        onClick = { selected = (selected + 1) % previewMarks.size },
                        modifier = Modifier.heightIn(min = Space.Touch)
                    ) { Text("Próximo dia") }
                }
            }
        }
    }
}

@Composable
private fun LauncherOptions(
    appearance: AppearancePreferences,
    canSwitchIcon: Boolean,
    feedback: String?,
    onChange: (Boolean, BrandIdentity?) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val preview = if (appearance.syncIcon && canSwitchIcon) appearance.identity else BrandIdentity.EMERALD
    Column(verticalArrangement = Arrangement.spacedBy(Space.Sm)) {
        SectionTitle("Ícone do launcher")
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = colors.surface,
            border = BorderStroke(Space.Stroke, colors.outlineVariant)
        ) {
            Column(Modifier.padding(Space.Md), verticalArrangement = Arrangement.spacedBy(Space.Sm)) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = Space.Touch)
                        .toggleable(
                            appearance.syncIcon, enabled = canSwitchIcon, role = Role.Switch,
                            onValueChange = { onChange(it, if (it) null else BrandIdentity.EMERALD) }
                        ),
                    horizontalArrangement = Arrangement.spacedBy(Space.Md),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Sincronizar ícone com a identidade", Modifier.weight(1f))
                    Switch(appearance.syncIcon, onCheckedChange = null, enabled = canSwitchIcon)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.Md)
                ) {
                    LauncherPreview(preview)
                    Column {
                        Text("Prévia · ${preview.label}", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Ícone aplicado · ${appearance.launcherIdentity.label}",
                            color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                Text(
                    if (canSwitchIcon) "Aplique para atualizar o ícone na tela inicial do Android. Alguns launchers demoram para atualizar ou recriam o atalho. O Android define a cor dos ícones temáticos."
                    else "A troca do ícone está disponível no Android 13 ou posterior.",
                    color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall
                )
                if (canSwitchIcon && appearance.syncIcon) {
                    Button(
                        onClick = { onChange(true, appearance.identity) },
                        enabled = appearance.identity != appearance.launcherIdentity,
                        modifier = Modifier.heightIn(min = Space.Touch)
                    ) { Text("Aplicar ícone") }
                }
                feedback?.let {
                    Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun LauncherPreview(identity: BrandIdentity) {
    val art = identity.launcher
    Surface(
        modifier = Modifier.size(52.dp),
        shape = MaterialTheme.shapes.medium,
        color = colorResource(art.background)
    ) {
        Image(
            painterResource(art.foreground),
            contentDescription = null,
            modifier = Modifier.graphicsLayer {
                scaleX = 1.5f
                scaleY = 1.5f
            }
        )
    }
}
