package com.example.escaladeplantes

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.example.escaladeplantes.ui.theme.BrandIdentity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearancePreferencesTest {
    @Test
    fun keepsEachExistingDisplayModeWhenIdentityKeysAreAbsent() {
        ThemePreference.entries.forEach { mode ->
            assertEquals(AppearancePreferences(mode = mode), AppearancePreferences.fromStored(mode.name, null, null, null))
        }
    }

    @Test
    fun invalidOrMismatchedValuesUseDefaultsIndependently() {
        assertEquals(
            AppearancePreferences(identity = BrandIdentity.GRAPHITE),
            AppearancePreferences.fromStored(7, "GRAPHITE", "true", "unavailable")
        )
        assertEquals(
            AppearancePreferences(mode = ThemePreference.DARK),
            AppearancePreferences.fromStored("DARK", "unknown", 1, true)
        )
        assertEquals(AppearancePreferences(), AppearancePreferences.fromStored(null, null, null, null))
    }

    @Test
    fun modeFollowsSystemOnlyInSystemAndDoesNotReplacePalette() {
        BrandIdentity.entries.forEach { identity ->
            val system = AppearancePreferences(identity = identity)
            assertTrue(system.mode.isDark(true))
            assertFalse(system.mode.isDark(false))
            assertTrue(system.copy(mode = ThemePreference.DARK).mode.isDark(false))
            assertFalse(system.copy(mode = ThemePreference.LIGHT).mode.isDark(true))
            assertEquals(identity, system.copy(mode = ThemePreference.LIGHT).identity)
            assertNotEquals(identity.palette(false).colors.background, identity.palette(true).colors.background)
        }
    }

    @Test
    fun validatesTextAndInteractiveStrokeContrastAcrossEightPalettes() {
        BrandIdentity.entries.forEach { identity ->
            listOf(false, true).forEach { dark ->
                val palette = identity.palette(dark)
                val colors = palette.colors
                val tag = "${identity.label} dark=$dark"
                listOf(
                    colors.onBackground to colors.background,
                    colors.onSurface to colors.surface,
                    colors.onSurfaceVariant to colors.surface,
                    colors.onSurfaceVariant to colors.primaryContainer,
                    colors.onPrimary to colors.primary,
                    colors.onSecondary to colors.secondary,
                    colors.onPrimaryContainer to colors.primaryContainer,
                    colors.primary to colors.surface,
                    colors.primary to colors.primaryContainer,
                    colors.error to colors.surface
                ).forEach { (foreground, background) ->
                    assertContrast(tag, foreground, background, 4.5f)
                }
                val shifts = palette.shifts
                listOf(shifts.moved, shifts.extra, shifts.dayOff, shifts.day, shifts.night).forEach { tint ->
                    val badgeBackground = tint.copy(alpha = 0.09f).compositeOver(colors.surfaceContainerLow)
                    assertContrast("$tag badge", tint, badgeBackground, 4.5f)
                    assertContrast("$tag marker", tint, colors.primaryContainer, 3f)
                }
                assertContrast("$tag outline", colors.outline, colors.surface, 3f)
                assertContrast("$tag today", colors.outline, colors.primaryContainer, 3f)
                assertContrast("$tag selected", colors.primary, colors.primaryContainer, 3f)
            }
        }
    }

    private fun assertContrast(label: String, foreground: Color, background: Color, minimum: Float) {
        val a = foreground.luminance()
        val b = background.luminance()
        val ratio = (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
        assertTrue("$label: $foreground against $background has contrast $ratio (minimum $minimum)", ratio >= minimum)
    }
}
