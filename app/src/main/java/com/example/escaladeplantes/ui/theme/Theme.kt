package com.example.escaladeplantes.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

internal object Space {
    val Xs = 4.dp
    val Sm = 8.dp
    val Md = 12.dp
    val Lg = 16.dp
    val Xl = 20.dp
    val Xxl = 24.dp
    val Touch = 48.dp
    val ContentWidth = 600.dp
    val Stroke = 1.dp
}

internal const val MonthTransitionMillis = 180

private val EmeraldShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

internal val EmeraldLightScheme = lightColorScheme(
    primary = Color(0xFF006A5C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDAF1EB),
    onPrimaryContainer = Color(0xFF143D36),
    secondary = Color(0xFF3E655F),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE3EFEC),
    onSecondaryContainer = Color(0xFF254741),
    tertiary = LightShiftColors.moved,
    tertiaryContainer = Color(0xFFF3E3F7),
    onTertiaryContainer = Color(0xFF532A65),
    error = Color(0xFF9D3650),
    background = Color(0xFFF0F5F3),
    onBackground = Color(0xFF142725),
    surface = Color(0xFFFBFEFC),
    onSurface = Color(0xFF142725),
    onSurfaceVariant = Color(0xFF4D6562),
    surfaceVariant = Color(0xFFE5EFEB),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF3F8F6),
    surfaceContainer = Color(0xFFE9F1EE),
    surfaceContainerHigh = Color(0xFFE3EEEA),
    surfaceContainerHighest = Color(0xFFDCE9E4),
    outline = Color(0xFF617A75),
    outlineVariant = Color(0xFFCBDDD7)
)

internal val EmeraldDarkScheme = darkColorScheme(
    primary = EmeraldDark.Primary,
    onPrimary = EmeraldDark.Background,
    primaryContainer = EmeraldDark.PrimarySurface,
    onPrimaryContainer = EmeraldDark.Text,
    secondary = EmeraldDark.Secondary,
    onSecondary = EmeraldDark.Background,
    secondaryContainer = EmeraldDark.Raised,
    onSecondaryContainer = EmeraldDark.Text,
    tertiary = DarkShiftColors.moved,
    tertiaryContainer = Color(0xFF362743),
    onTertiaryContainer = DarkShiftColors.moved,
    error = DarkShiftColors.dayOff,
    background = EmeraldDark.Background,
    onBackground = EmeraldDark.Text,
    surface = EmeraldDark.Surface,
    onSurface = EmeraldDark.Text,
    onSurfaceVariant = EmeraldDark.Muted,
    surfaceVariant = EmeraldDark.Border,
    surfaceContainerLowest = EmeraldDark.Background,
    surfaceContainerLow = EmeraldDark.Inset,
    surfaceContainer = EmeraldDark.Raised,
    surfaceContainerHigh = EmeraldDark.Border,
    surfaceContainerHighest = EmeraldDark.PrimarySurface,
    outline = EmeraldDark.ControlOutline,
    outlineVariant = EmeraldDark.Border
)

@Composable
internal fun EscalaDePlantõesTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    identity: BrandIdentity = BrandIdentity.EMERALD,
    content: @Composable () -> Unit
) {
    val palette = identity.palette(darkTheme)
    CompositionLocalProvider(LocalBrandPalette provides palette, LocalShiftColors provides palette.shifts) {
        MaterialTheme(
            colorScheme = palette.colors,
            typography = EmeraldTypography,
            shapes = EmeraldShapes,
            content = content
        )
    }
}
