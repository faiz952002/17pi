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

private val Dark = darkColorScheme(
    primary = Color(0xFF7CCB9C),
    onPrimary = Color(0xFF00391F),
    primaryContainer = Color(0xFF14432C),
    onPrimaryContainer = Color(0xFFCDEBD8),
    secondary = Color(0xFF8FD1A8),
    background = Color(0xFF0E1411),
    onBackground = Color(0xFFE3EAE5),
    surface = Color(0xFF151C18),
    onSurface = Color(0xFFE3EAE5),
    onSurfaceVariant = Color(0xFFA9B4AD),
    outlineVariant = Color(0xFF2A332E),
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
fun SeventeenPiTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) Dark else Light, typography = PiTypography, content = content)
}
