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
    surfaceVariant = com.seventeenpi.ui.components.Neon.Track,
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

// Light version of the neon design (chosen in Settings → Appearance).
private val LightNeon = lightColorScheme(
    primary = Color(0xFF6D28D9),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE5FF),
    onPrimaryContainer = Color(0xFF2E1065),
    secondary = Color(0xFF0E7490),
    background = Color(0xFFF3F4FA),
    onBackground = Color(0xFF14172E),
    surface = Color.White,
    onSurface = Color(0xFF14172E),
    surfaceVariant = Color(0xFFE9EAF5),
    onSurfaceVariant = Color(0xFF5B5F80),
    outlineVariant = Color(0xFFD7D9EA),
)

@Composable
fun SeventeenPiTheme(@Suppress("UNUSED_PARAMETER") systemDark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    // Dark navy by default; light when the person chooses it.
    val light = com.seventeenpi.ui.components.Appearance.light
    MaterialTheme(colorScheme = if (light) LightNeon else Dark, typography = PiTypography, content = content)
}

/** Light colours with see-through white cards, for pages drawn on a picture (Protection). */
@Composable
fun LightPageTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightNeon.copy(surface = Color.White.copy(alpha = 0.86f), background = Color(0xFFE7F0EC), onSurface = Color(0xFF17205C), onBackground = Color(0xFF17205C)),
        typography = PiTypography, content = content,
    )
}
