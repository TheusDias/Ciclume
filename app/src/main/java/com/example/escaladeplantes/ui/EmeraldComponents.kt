package com.example.escaladeplantes.ui

import android.content.Context
import android.view.ContextThemeWrapper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.escaladeplantes.ui.theme.LocalBrandPalette
import com.example.escaladeplantes.ui.theme.Space

@Composable
internal fun emeraldPickerContext(context: Context): Context {
    val theme = LocalBrandPalette.current.pickerTheme
    return remember(context, theme) { ContextThemeWrapper(context, theme) }
}

internal enum class Glyph(val path: String) {
    Calendar("M5 5H19A2 2 0 0 1 21 7V19A2 2 0 0 1 19 21H5A2 2 0 0 1 3 19V7A2 2 0 0 1 5 5ZM7 3V7M17 3V7M3 10H21M8 15H10M14 15H16"),
    Settings("M4 6H8M12 6H20M8 3V9M4 12H14M18 12H20M14 9V15M4 18H8M12 18H20M8 15V21"),
    Appearance("M3 12A9 9 0 1 1 21 12C21 15 19 17 16 17H14A2 2 0 0 0 12 19V21A9 9 0 0 1 3 12ZM7 11H7.2M10 7H10.2M15 7H15.2M18 11H18.2"),
    Check("M5 12L10 17L19 7"),
    Clock("M12 22A10 10 0 1 0 12 2A10 10 0 1 0 12 22ZM12 7V12L15 14"),
    Info("M12 22A10 10 0 1 0 12 2A10 10 0 1 0 12 22ZM12 11V17M12 7V7.5"),
    Sun("M12 17A5 5 0 1 0 12 7A5 5 0 1 0 12 17ZM12 2V4M12 20V22M2 12H4M20 12H22M5 5L6.5 6.5M17.5 17.5L19 19M5 19L6.5 17.5M17.5 6.5L19 5"),
    Moon("M20 15.5A8.6 8.6 0 0 1 8.5 4A8.8 8.8 0 1 0 20 15.5Z"),
    Entry("M12 4H18A2 2 0 0 1 20 6V18A2 2 0 0 1 18 20H12M4 12H15M11 8L15 12L11 16"),
    Exit("M12 4H6A2 2 0 0 0 4 6V18A2 2 0 0 0 6 20H12M10 12H20M16 8L20 12L16 16"),
    Previous("M15 5L8 12L15 19"),
    Next("M9 5L16 12L9 19"),
    Down("M6 9L12 15L18 9"),
    Close("M6 6L18 18M18 6L6 18"),
    Share("M12 15V3M8 7L12 3L16 7M5 12V19A2 2 0 0 0 7 21H17A2 2 0 0 0 19 19V12"),
    Swap("M4 8H20M16 4L20 8L16 12M20 16H4M8 12L4 16L8 20"),
    Plus("M12 5V19M5 12H19"),
    Rest("M5 12H19"),
    Undo("M9 7L4 12L9 17M4 12H15A4 4 0 0 1 19 16V18"),
    Bell("M18 8A6 6 0 0 0 6 8V13L4 17H20L18 13ZM10 21H14"),
    Today("M12 21A9 9 0 1 0 12 3A9 9 0 1 0 12 21ZM12 15A3 3 0 1 0 12 9A3 3 0 1 0 12 15Z")
}

@Composable
internal fun EmeraldIcon(
    glyph: Glyph,
    tint: Color = LocalContentColor.current,
    size: Dp = 20.dp
) {
    val path = remember(glyph) { PathParser().parsePathString(glyph.path).toPath() }
    Canvas(Modifier.size(size)) {
        scale(this.size.width / 24f, this.size.height / 24f, pivot = Offset.Zero) {
            drawPath(path, tint, style = Stroke(width = 1.65f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
internal fun EmeraldIconButton(glyph: Glyph, label: String, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.semantics { contentDescription = label }
    ) { EmeraldIcon(glyph) }
}

@Composable
internal fun IconTile(glyph: Glyph, tint: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.size(38.dp),
        shape = MaterialTheme.shapes.small,
        color = tint.copy(alpha = 0.11f),
        contentColor = tint
    ) {
        Box(contentAlignment = Alignment.Center) { EmeraldIcon(glyph) }
    }
}

@Composable
internal fun StatusPill(label: String, tint: Color, glyph: Glyph) {
    val background = tint.copy(alpha = 0.09f).compositeOver(MaterialTheme.colorScheme.surfaceContainerLow)
    Surface(shape = CircleShape, color = background, contentColor = tint) {
        Row(
            Modifier.padding(horizontal = Space.Sm, vertical = Space.Xs),
            horizontalArrangement = Arrangement.spacedBy(Space.Xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EmeraldIcon(glyph, size = 14.dp)
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
internal fun EmeraldAction(
    glyph: Glyph,
    title: String,
    description: String,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.primary,
    compact: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = colors.surfaceContainerLow,
        border = BorderStroke(Space.Stroke, colors.outlineVariant)
    ) {
        Row(
            modifier = Modifier.defaultMinSize(minHeight = Space.Touch).padding(if (compact) Space.Sm else Space.Md),
            horizontalArrangement = Arrangement.spacedBy(Space.Md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconTile(glyph, tint)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(description, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            EmeraldIcon(Glyph.Next, colors.onSurfaceVariant, 16.dp)
        }
    }
}

@Composable
internal fun EmeraldTextAction(glyph: Glyph, label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.defaultMinSize(minHeight = Space.Touch)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.Sm), verticalAlignment = Alignment.CenterVertically) {
            EmeraldIcon(glyph, size = 17.dp)
            Text(label)
        }
    }
}

@Composable
internal fun EmeraldDialog(
    title: String,
    glyph: Glyph,
    onDismiss: () -> Unit,
    confirmLabel: String = "Fechar",
    onConfirm: (() -> Unit)? = null,
    accent: Color = MaterialTheme.colorScheme.primary,
    content: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = colors.surface,
        tonalElevation = 0.dp,
        icon = { IconTile(glyph, accent) },
        title = { Text(title, style = MaterialTheme.typography.headlineSmall) },
        text = content,
        confirmButton = {
            if (onConfirm != null) {
                Button(onClick = onConfirm, shape = MaterialTheme.shapes.medium) { Text(confirmLabel) }
            } else {
                TextButton(onClick = onDismiss) { Text(confirmLabel) }
            }
        },
        dismissButton = if (onConfirm != null) {
            { TextButton(onClick = onDismiss) { Text("Cancelar") } }
        } else null
    )
}
