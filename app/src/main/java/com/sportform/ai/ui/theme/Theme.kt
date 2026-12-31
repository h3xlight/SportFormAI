package com.sportform.ai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object SportColors {
    val Background = Color(0xFF090D12)
    val Surface = Color(0xFF121821)
    val SurfaceElevated = Color(0xFF1A2230)
    val Border = Color(0xFF253042)
    val TextPrimary = Color(0xFFF3F6FA)
    val TextSecondary = Color(0xFF93A3B8)

    val Good = Color(0xFF2BE082)
    val Warning = Color(0xFFFFB020)
    val Error = Color(0xFFFF4D5A)
    val Accent = Color(0xFF38BDF8)
    val Grass = Color(0xFF4ADE80)
}

private val DarkPalette = darkColorScheme(
    primary = SportColors.Good,
    secondary = SportColors.Accent,
    tertiary = SportColors.Warning,
    background = SportColors.Background,
    surface = SportColors.Surface,
    onPrimary = Color(0xFF051A0F),
    onSecondary = Color(0xFF031926),
    onBackground = SportColors.TextPrimary,
    onSurface = SportColors.TextPrimary,
    surfaceVariant = SportColors.SurfaceElevated,
    onSurfaceVariant = SportColors.TextSecondary,
    error = SportColors.Error,
)

@Composable
fun SportFormTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkPalette,
        content = content,
    )
}
