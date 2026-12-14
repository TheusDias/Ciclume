package com.example.escaladeplantes.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

internal object EmeraldDark {
    val Background = Color(0xFF0C1416)
    val Surface = Color(0xFF162326)
    val Primary = Color(0xFF5EEAD4)
    val Secondary = Color(0xFF2ECC9A)
    val PrimarySurface = Color(0xFF204A43)
    val Text = Color(0xFFEFF8F6)
    val Muted = Color(0xFFA0B5B3)
    val Border = Color(0xFF2A3B3D)
    val Raised = Color(0xFF1B2D30)
    val Inset = Color(0xFF111E21)
    val ControlOutline = Color(0xFF859B98)
}

@Immutable
internal data class ShiftColors(
    val moved: Color,
    val extra: Color,
    val dayOff: Color,
    val day: Color,
    val night: Color
)

internal val DarkShiftColors = ShiftColors(
    moved = Color(0xFFD8A5ED),
    extra = Color(0xFFF5C477),
    dayOff = Color(0xFFF091A0),
    day = Color(0xFFB6E889),
    night = Color(0xFFAEBEFF)
)

internal val LightShiftColors = ShiftColors(
    moved = Color(0xFF76448C),
    extra = Color(0xFF784D13),
    dayOff = Color(0xFF9D3C54),
    day = Color(0xFF456624),
    night = Color(0xFF455999)
)

internal val LocalShiftColors = staticCompositionLocalOf { DarkShiftColors }
