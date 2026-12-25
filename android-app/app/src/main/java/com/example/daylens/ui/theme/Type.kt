package com.example.daylens.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Android's system sans-serif uses Roboto on standard Android devices.
private fun typeStyle(size: Int, lineHeight: Int, weight: FontWeight, tracking: Double = 0.0) =
    TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = size.sp,
        lineHeight = lineHeight.sp,
        fontWeight = weight,
        letterSpacing = tracking.sp
    )

val Typography = Typography(
    displayLarge = typeStyle(57, 64, FontWeight.Normal, -0.25),
    displayMedium = typeStyle(45, 52, FontWeight.Normal),
    displaySmall = typeStyle(36, 44, FontWeight.Normal),
    headlineLarge = typeStyle(32, 40, FontWeight.Normal),
    headlineMedium = typeStyle(28, 36, FontWeight.Normal),
    headlineSmall = typeStyle(24, 32, FontWeight.Normal),
    titleLarge = typeStyle(22, 28, FontWeight.Normal),
    titleMedium = typeStyle(16, 24, FontWeight.Medium, 0.15),
    titleSmall = typeStyle(14, 20, FontWeight.Medium, 0.1),
    bodyLarge = typeStyle(16, 24, FontWeight.Normal, 0.5),
    bodyMedium = typeStyle(14, 20, FontWeight.Normal, 0.25),
    bodySmall = typeStyle(12, 16, FontWeight.Normal, 0.4),
    labelLarge = typeStyle(14, 20, FontWeight.Medium, 0.1),
    labelMedium = typeStyle(12, 16, FontWeight.Medium, 0.5),
    labelSmall = typeStyle(11, 16, FontWeight.Medium, 0.5)
)
