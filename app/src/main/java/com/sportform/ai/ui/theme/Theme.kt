package com.sportform.ai.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * PulseForm by hexlight — Technical Instrument × Editorial Athlete palette.
 * Deliberate tonal depth (Void -> Carbon -> Graphite -> Slate) with restrained,
 * high-signal accents: Vermilion Coral (action/brand), Ice Violet (AI telemetry),
 * Mint Verified (clean form), and Solar Amber (coaching nudge).
 */
@Immutable
data class PulseTokens(
    val voidBg: Color = Color(0xFF0A0A0D),
    val carbon: Color = Color(0xFF111116),
    val graphite: Color = Color(0xFF181820),
    val slate: Color = Color(0xFF22222D),
    val hairline: Color = Color(0xFF2D2D3B),
    val boneWhite: Color = Color(0xFFF5F5F7),
    val mutedAsh: Color = Color(0xFF8E8EA3),
    val coral: Color = Color(0xFFFF5C38),
    val coralSoft: Color = Color(0x29FF5C38),
    val violet: Color = Color(0xFF8F7BFF),
    val violetSoft: Color = Color(0x248F7BFF),
    val mint: Color = Color(0xFF1CE0A0),
    val amber: Color = Color(0xFFFFB830),
    val grass: Color = Color(0xFF34D399),
)

val LocalPulseTokens = staticCompositionLocalOf { PulseTokens() }

object SportColors {
    val Background = Color(0xFF111116)
    val Void = Color(0xFF0A0A0D)
    val Surface = Color(0xFF181820)
    val SurfaceElevated = Color(0xFF22222D)
    val Border = Color(0xFF2D2D3B)
    val TextPrimary = Color(0xFFF5F5F7)
    val TextSecondary = Color(0xFF8E8EA3)

    val Brand = Color(0xFFFF5C38)       // Vermilion Coral
    val Accent = Color(0xFF8F7BFF)      // Ice Violet (AI telemetry)
    val Good = Color(0xFF1CE0A0)        // Mint Verified
    val Warning = Color(0xFFFFB830)     // Solar Amber
    val Error = Color(0xFFFF5C38)       // Coral alert
    val Grass = Color(0xFF34D399)
}

private val PulseDarkColorScheme = darkColorScheme(
    primary = SportColors.Brand,
    onPrimary = Color(0xFF1A0703),
    secondary = SportColors.Accent,
    onSecondary = Color(0xFF120D2A),
    tertiary = SportColors.Good,
    background = SportColors.Background,
    onBackground = SportColors.TextPrimary,
    surface = SportColors.Surface,
    onSurface = SportColors.TextPrimary,
    surfaceVariant = SportColors.SurfaceElevated,
    onSurfaceVariant = SportColors.TextSecondary,
    outline = SportColors.Border,
    error = SportColors.Error,
)

/**
 * High-contrast editorial & telemetry type scale.
 * Tabular figures (tnum) prevent numeric jitter on live rep counts, angles, and timers.
 */
val PulseTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = 52.sp,
        lineHeight = 52.sp,
        letterSpacing = (-1.5).sp,
        fontFeatureSettings = "tnum",
    ),
    displayMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 32.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.8).sp,
        fontFeatureSettings = "tnum",
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.5).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.2).sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        letterSpacing = 1.4.sp,
        fontFeatureSettings = "tnum",
    ),
)

/**
 * Deliberate multi-radius shape language: sharp technical small cards, soft editorial large heroes.
 */
val PulseShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun SportFormTheme(content: @Composable () -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(LocalPulseTokens provides PulseTokens()) {
        MaterialTheme(
            colorScheme = PulseDarkColorScheme,
            typography = PulseTypography,
            shapes = PulseShapes,
            content = content,
        )
    }
}
