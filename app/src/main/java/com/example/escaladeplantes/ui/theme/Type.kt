package com.example.escaladeplantes.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.escaladeplantes.R

@OptIn(ExperimentalTextApi::class)
private fun manropeFont(weight: FontWeight) = Font(
    resId = R.font.manrope_variable,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
)

private val Manrope = FontFamily(
    manropeFont(FontWeight.Normal),
    manropeFont(FontWeight.Medium),
    manropeFont(FontWeight.SemiBold)
)

private fun emeraldType(
    size: Int,
    line: Int,
    weight: FontWeight = FontWeight.Normal,
    tracking: Double = 0.0,
    numeric: Boolean = false
) = TextStyle(
    fontFamily = Manrope,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.sp,
    fontWeight = weight,
    fontFeatureSettings = if (numeric) "tnum" else null
)

internal val EmeraldTypography = Typography(
    displaySmall = emeraldType(36, 42, FontWeight.SemiBold, -1.2, numeric = true),
    headlineMedium = emeraldType(28, 34, FontWeight.SemiBold, -0.7),
    headlineSmall = emeraldType(23, 29, FontWeight.SemiBold, -0.45),
    titleLarge = emeraldType(20, 26, FontWeight.SemiBold, -0.35),
    titleMedium = emeraldType(16, 22, FontWeight.SemiBold),
    titleSmall = emeraldType(14, 20, FontWeight.SemiBold),
    bodyLarge = emeraldType(16, 24),
    bodyMedium = emeraldType(14, 20),
    bodySmall = emeraldType(12, 17, tracking = 0.1),
    labelLarge = emeraldType(14, 19, FontWeight.Medium, 0.1),
    labelMedium = emeraldType(12, 16, FontWeight.Medium, 0.15),
    labelSmall = emeraldType(11, 15, FontWeight.SemiBold, 0.3)
)
