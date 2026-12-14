package com.example.escaladeplantes.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.escaladeplantes.R

internal enum class BrandIdentity(
    val label: String,
    val launcher: LauncherArtwork
) {
    EMERALD("Emerald", LauncherArtwork(R.drawable.revez_launcher_foreground, R.color.revez_launcher_emerald, "LauncherEmerald")),
    AMETHYST("Amethyst", LauncherArtwork(R.drawable.revez_launcher_amethyst, R.color.revez_launcher_amethyst, "LauncherAmethyst")),
    SAPPHIRE("Sapphire", LauncherArtwork(R.drawable.revez_launcher_sapphire, R.color.revez_launcher_sapphire, "LauncherSapphire")),
    GRAPHITE("Graphite", LauncherArtwork(R.drawable.revez_launcher_graphite, R.color.revez_launcher_graphite, "LauncherGraphite"));

    fun palette(dark: Boolean): BrandPalette = palettes.getValue(this).let { if (dark) it.dark else it.light }
}

internal data class LauncherArtwork(val foreground: Int, val background: Int, val alias: String)

internal data class BrandPalette(
    val colors: ColorScheme,
    val shifts: ShiftColors,
    val symbol: Int,
    val pickerTheme: Int
)

internal val LocalBrandPalette = staticCompositionLocalOf { BrandIdentity.EMERALD.palette(false) }

private data class BrandPalettes(val light: BrandPalette, val dark: BrandPalette)

private val palettes: Map<BrandIdentity, BrandPalettes> by lazy {
    mapOf(
        BrandIdentity.EMERALD to BrandPalettes(
            BrandPalette(EmeraldLightScheme, LightShiftColors, R.drawable.revez_symbol_light, R.style.EmeraldPickerLight),
            BrandPalette(EmeraldDarkScheme, DarkShiftColors, R.drawable.revez_symbol_dark, R.style.EmeraldPickerDark)
        ),
        BrandIdentity.AMETHYST to BrandPalettes(
            lightPalette(
                background = 0xF4F0F8, surface = 0xFFFBFF, primary = 0x593796,
                secondary = 0x654B83, container = 0xEDE1FC, border = 0xDACEE9,
                text = 0x241931, muted = 0x5E526D, outline = 0x79678D,
                inset = 0xF8F3FC, raised = 0xEEE6F6, raisedHigh = 0xE8DDF2, raisedHighest = 0xE3D5F1,
                shifts = LightShiftColors.copy(moved = rgb(0x00645F), night = rgb(0x344C98)),
                symbol = R.drawable.revez_symbol_amethyst_light, picker = R.style.AmethystPickerLight
            ),
            darkPalette(
                background = 0x100E17, surface = 0x1C1828, primary = 0xB8A0FF,
                secondary = 0x8B5CF6, container = 0x32264D, border = 0x382F49,
                text = 0xF5F3FA, muted = 0xAAA2BC, outline = 0x9382AE,
                inset = 0x161220, raised = 0x282036,
                shifts = DarkShiftColors.copy(moved = rgb(0x7FE5D8), night = rgb(0xA3C6FF)),
                symbol = R.drawable.revez_symbol_amethyst_dark, picker = R.style.AmethystPickerDark
            )
        ),
        BrandIdentity.SAPPHIRE to BrandPalettes(
            lightPalette(
                background = 0xECF2FA, surface = 0xFAFCFF, primary = 0x15558F,
                secondary = 0x365F85, container = 0xDCEAFF, border = 0xCDDBEC,
                text = 0x15263B, muted = 0x465D76, outline = 0x627B98,
                inset = 0xF1F6FD, raised = 0xE6EEF9, raisedHigh = 0xDFE9F7, raisedHighest = 0xD5E3F3,
                shifts = LightShiftColors.copy(night = rgb(0x574383)),
                symbol = R.drawable.revez_symbol_sapphire_light, picker = R.style.SapphirePickerLight
            ),
            darkPalette(
                background = 0x0D1420, surface = 0x172333, primary = 0x93C5FD,
                secondary = 0x3B82F6, container = 0x1D3554, border = 0x2A405B,
                text = 0xF1F5FC, muted = 0x9EADC4, outline = 0x7D97B7,
                inset = 0x111B29, raised = 0x1C2D43,
                shifts = DarkShiftColors.copy(night = rgb(0xC5B7FF)),
                symbol = R.drawable.revez_symbol_sapphire_dark, picker = R.style.SapphirePickerDark
            )
        ),
        BrandIdentity.GRAPHITE to BrandPalettes(
            lightPalette(
                background = 0xF0F0F2, surface = 0xFCFCFD, primary = 0x3D3D48,
                secondary = 0x565662, container = 0xE5E5EA, border = 0xD6D6DE,
                text = 0x202025, muted = 0x53535D, outline = 0x747480,
                inset = 0xF6F6F8, raised = 0xEEEEF1, raisedHigh = 0xE8E8EC, raisedHighest = 0xDEDEE5,
                shifts = LightShiftColors,
                symbol = R.drawable.revez_symbol_graphite_light, picker = R.style.GraphitePickerLight
            ),
            darkPalette(
                background = 0x111113, surface = 0x202024, primary = 0xE4E4E7,
                secondary = 0xA1A1AA, container = 0x29292E, border = 0x3F3F46,
                text = 0xF4F4F5, muted = 0xA1A1AA, outline = 0x898992,
                inset = 0x19191D, raised = 0x29292F,
                shifts = DarkShiftColors,
                symbol = R.drawable.revez_symbol_graphite_dark, picker = R.style.GraphitePickerDark
            )
        )
    )
}

private fun rgb(value: Int) = Color(value or 0xFF000000.toInt())

private fun lightPalette(
    background: Int, surface: Int, primary: Int, secondary: Int, container: Int, border: Int,
    text: Int, muted: Int, outline: Int, inset: Int, raised: Int, raisedHigh: Int, raisedHighest: Int,
    shifts: ShiftColors, symbol: Int, picker: Int
) = BrandPalette(
    lightColorScheme(
        primary = rgb(primary), onPrimary = Color.White,
        primaryContainer = rgb(container), onPrimaryContainer = rgb(text),
        secondary = rgb(secondary), onSecondary = Color.White,
        secondaryContainer = rgb(raised), onSecondaryContainer = rgb(text),
        tertiary = shifts.moved, onTertiary = Color.White,
        tertiaryContainer = rgb(raised), onTertiaryContainer = shifts.moved,
        error = shifts.dayOff, errorContainer = rgb(0xFBE4E8), onErrorContainer = rgb(0x681A32),
        background = rgb(background), onBackground = rgb(text),
        surface = rgb(surface), onSurface = rgb(text),
        surfaceVariant = rgb(raised), onSurfaceVariant = rgb(muted),
        surfaceContainerLowest = Color.White, surfaceContainerLow = rgb(inset),
        surfaceContainer = rgb(raised), surfaceContainerHigh = rgb(raisedHigh),
        surfaceContainerHighest = rgb(raisedHighest),
        outline = rgb(outline), outlineVariant = rgb(border),
        inverseSurface = rgb(text), inverseOnSurface = rgb(background)
    ), shifts, symbol, picker
)

private fun darkPalette(
    background: Int, surface: Int, primary: Int, secondary: Int, container: Int, border: Int,
    text: Int, muted: Int, outline: Int, inset: Int, raised: Int,
    shifts: ShiftColors, symbol: Int, picker: Int
) = BrandPalette(
    darkColorScheme(
        primary = rgb(primary), onPrimary = rgb(background),
        primaryContainer = rgb(container), onPrimaryContainer = rgb(text),
        secondary = rgb(secondary), onSecondary = rgb(background),
        secondaryContainer = rgb(raised), onSecondaryContainer = rgb(text),
        tertiary = shifts.moved, onTertiary = rgb(background),
        tertiaryContainer = rgb(raised), onTertiaryContainer = shifts.moved,
        error = shifts.dayOff, onError = rgb(0x381019),
        errorContainer = rgb(0x48242E), onErrorContainer = shifts.dayOff,
        background = rgb(background), onBackground = rgb(text),
        surface = rgb(surface), onSurface = rgb(text),
        surfaceVariant = rgb(border), onSurfaceVariant = rgb(muted),
        surfaceContainerLowest = rgb(background), surfaceContainerLow = rgb(inset),
        surfaceContainer = rgb(raised), surfaceContainerHigh = rgb(border),
        surfaceContainerHighest = rgb(container),
        outline = rgb(outline), outlineVariant = rgb(border),
        inverseSurface = rgb(text), inverseOnSurface = rgb(background)
    ), shifts, symbol, picker
)
