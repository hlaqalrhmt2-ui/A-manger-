package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class TelemetryColors(
    val cpuAccent: Color,
    val ramAccent: Color,
    val storageAccent: Color,
    val batteryAccent: Color,
    val dangerAccent: Color,
    val cardBorder: Color,
    val mutedText: Color,
    val gridLine: Color
)

val LocalTelemetryColors = staticCompositionLocalOf {
    TelemetryColors(
        cpuAccent = CyanSecondary,
        ramAccent = MintPrimary,
        storageAccent = VioletAccent,
        batteryAccent = AmberTertiary,
        dangerAccent = CoralError,
        cardBorder = CockpitBorderDark,
        mutedText = TextSecondaryDark,
        gridLine = Color(0xFF1E293B)
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = MintPrimary,
    onPrimary = MintOnPrimary,
    primaryContainer = MintContainerDark,
    onPrimaryContainer = MintPrimary,
    secondary = CyanSecondary,
    onSecondary = CyanOnSecondary,
    secondaryContainer = CyanContainerDark,
    onSecondaryContainer = CyanSecondary,
    tertiary = AmberTertiary,
    tertiaryContainer = AmberContainerDark,
    onTertiaryContainer = AmberTertiary,
    background = CockpitBgDark,
    onBackground = TextPrimaryDark,
    surface = CockpitSurfaceDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = CockpitSurfaceVariantDark,
    onSurfaceVariant = TextSecondaryDark,
    outline = CockpitBorderDark,
    error = CoralError
)

private val LightColorScheme = lightColorScheme(
    primary = MintPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = MintContainerLight,
    onPrimaryContainer = MintOnPrimary,
    secondary = CyanSecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = CyanContainerLight,
    onSecondaryContainer = CyanOnSecondary,
    tertiary = AmberTertiaryLight,
    background = CockpitBgLight,
    onBackground = TextPrimaryLight,
    surface = CockpitSurfaceLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = CockpitSurfaceVariantLight,
    onSurfaceVariant = TextSecondaryLight,
    outline = CockpitBorderLight,
    error = CoralErrorLight
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SystemPulseTheme(
    themeMode: String = "DARK",
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        "LIGHT" -> false
        "DARK" -> true
        else -> isSystemInDarkTheme()
    }

    val colorScheme = if (useDark) DarkColorScheme else LightColorScheme
    val telemetryColors = if (useDark) {
        TelemetryColors(
            cpuAccent = CyanSecondary,
            ramAccent = MintPrimary,
            storageAccent = VioletAccent,
            batteryAccent = AmberTertiary,
            dangerAccent = CoralError,
            cardBorder = CockpitBorderDark,
            mutedText = TextSecondaryDark,
            gridLine = Color(0xFF1E293B)
        )
    } else {
        TelemetryColors(
            cpuAccent = CyanSecondaryLight,
            ramAccent = MintPrimaryLight,
            storageAccent = VioletAccentLight,
            batteryAccent = AmberTertiaryLight,
            dangerAccent = CoralErrorLight,
            cardBorder = CockpitBorderLight,
            mutedText = TextSecondaryLight,
            gridLine = Color(0xFFE2E8F0)
        )
    }

    CompositionLocalProvider(LocalTelemetryColors provides telemetryColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}
