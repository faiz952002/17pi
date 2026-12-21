package com.seventeenpi.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object PiColors {
    val Green = Color(0xFF1F7A4D)
    val GreenDark = Color(0xFF0F4D30)
    val GreenSoft = Color(0xFFE6F2EB)
    val Leaf = Color(0xFF4FA36F)
    val Surface = Color(0xFFF6F8F6)
    val Ink = Color(0xFF141E19)
    val Muted = Color(0xFF5A645F)
    val Line = Color(0xFFE3E8E4)
    val Warn = Color(0xFFB26A00)
    val Off = Color(0xFF9AA39E)
}

private val Light = lightColorScheme(
    primary = PiColors.Green,
    onPrimary = Color.White,
    primaryContainer = PiColors.GreenSoft,
    onPrimaryContainer = PiColors.GreenDark,
    secondary = PiColors.Leaf,
    background = PiColors.Surface,
    onBackground = PiColors.Ink,
    surface = Color.White,
    onSurface = PiColors.Ink,
    onSurfaceVariant = PiColors.Muted,
    outlineVariant = PiColors.Line,
    error = Color(0xFFB3261E),
)

// Navy / neon (Dec 2026 redesign).
private val Dark = darkColorScheme(
    primary = Color(0xFFB79CFF),
    onPrimary = Color(0xFF1E0B4B),
    primaryContainer = Color(0xFF2E1A6B),
    onPrimaryContainer = Color(0xFFE6DDFF),
    secondary = Color(0xFF22D3EE),
    background = Color(0xFF070A1C),
    onBackground = Color(0xFFF3F4FF),
    surface = Color(0xFF111735),
    onSurface = Color(0xFFF3F4FF),
    surfaceVariant = Color(0xFF1A2048),
    onSurfaceVariant = Color(0xFFA7ABCF),
    outlineVariant = Color(0xFF262C5A),
)

private val Sans = FontFamily.SansSerif

private val PiTypography = Typography(
    displaySmall = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 34.sp, letterSpacing = (-0.5).sp),
    headlineSmall = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, letterSpacing = (-0.2).sp),
    titleLarge = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 20.sp),
    titleMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    bodyLarge = TextStyle(fontFamily = Sans, fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontFamily = Sans, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 15.sp),
    labelMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 12.sp, letterSpacing = 0.4.sp),
)

@Composable
fun SeventeenPiTheme(@Suppress("UNUSED_PARAMETER") systemDark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    // The 17π design is always dark navy.
    val dark = true
    MaterialTheme(colorScheme = if (dark) Dark else Light, typography = PiTypography, content = content)
}
