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
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.example.data.AppFontPreset
import com.example.data.AppNavStyle
import com.example.data.EmojiStylePack
import com.example.data.ThemeCatalogEngine
import com.example.data.ThemeUserOverrides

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

@Immutable
data class ActiveThemeVisualConfig(
    val themeId: Int = -1,
    val themeName: String = "Emerald Pro",
    val isDark: Boolean = true,
    val navStyle: AppNavStyle = AppNavStyle.MATERIAL_CAPSULE,
    val fontPreset: AppFontPreset = AppFontPreset.CAIRO,
    val emojiPack: EmojiStylePack = EmojiStylePack.IOS_STYLE,
    val cornerScale: Float = 1.0f,
    val glassAlpha: Float = 0.96f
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

val LocalThemeVisualConfig = staticCompositionLocalOf { ActiveThemeVisualConfig() }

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

private fun buildAppShapes(cornerScale: Float): Shapes {
    val s = cornerScale.coerceIn(0.65f, 1.45f)
    return Shapes(
        small = RoundedCornerShape((14f * s).dp),
        medium = RoundedCornerShape((20f * s).dp),
        large = RoundedCornerShape((26f * s).dp),
        extraLarge = RoundedCornerShape((30f * s).dp)
    )
}

private fun contrastingForeground(bg: Color): Color {
    return if (bg.luminance() > 0.52f) Color(0xFF0A0F14) else Color.White
}

@Composable
fun SystemPulseTheme(
    themeMode: String = "DARK",
    themeOverrides: ThemeUserOverrides = ThemeUserOverrides(),
    glassConfig: GlassmorphismConfig = GlassmorphismConfig(),
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val customSpec = remember(themeOverrides.activeThemeId) {
        if (themeOverrides.activeThemeId >= 0) {
            ThemeCatalogEngine.getThemeById(themeOverrides.activeThemeId)
        } else null
    }

    val useDark = when {
        customSpec != null -> customSpec.isDark
        themeMode == "LIGHT" -> false
        themeMode == "DARK" -> true
        else -> systemDark
    }

    val fontPreset = themeOverrides.fontOverride ?: customSpec?.fontPreset ?: AppFontPreset.CAIRO
    val navStyle = themeOverrides.navStyleOverride ?: customSpec?.navStyle ?: AppNavStyle.MATERIAL_CAPSULE
    val emojiPack = themeOverrides.emojiPackOverride ?: customSpec?.emojiPack ?: EmojiStylePack.IOS_STYLE
    val cornerScale = themeOverrides.cornerScaleOverride ?: customSpec?.cornerScale ?: 1.0f
    val glassAlpha = themeOverrides.glassAlphaOverride ?: customSpec?.glassAlpha ?: 0.96f

    val colorScheme = remember(customSpec, useDark) {
        if (customSpec == null) {
            if (useDark) DarkColorScheme else LightColorScheme
        } else if (customSpec.isDark) {
            darkColorScheme(
                primary = customSpec.primary,
                onPrimary = contrastingForeground(customSpec.primary),
                primaryContainer = customSpec.primary.copy(alpha = 0.22f),
                onPrimaryContainer = customSpec.primary,
                secondary = customSpec.secondary,
                onSecondary = contrastingForeground(customSpec.secondary),
                secondaryContainer = customSpec.secondary.copy(alpha = 0.20f),
                onSecondaryContainer = customSpec.secondary,
                tertiary = customSpec.tertiary,
                onTertiary = contrastingForeground(customSpec.tertiary),
                tertiaryContainer = customSpec.tertiary.copy(alpha = 0.20f),
                onTertiaryContainer = customSpec.tertiary,
                background = customSpec.background,
                onBackground = customSpec.textPrimary,
                surface = customSpec.surface,
                onSurface = customSpec.textPrimary,
                surfaceVariant = customSpec.surfaceVariant,
                onSurfaceVariant = customSpec.textSecondary,
                outline = customSpec.cardBorder,
                error = CoralError
            )
        } else {
            lightColorScheme(
                primary = customSpec.primary,
                onPrimary = contrastingForeground(customSpec.primary),
                primaryContainer = customSpec.primary.copy(alpha = 0.16f),
                onPrimaryContainer = customSpec.textPrimary,
                secondary = customSpec.secondary,
                onSecondary = contrastingForeground(customSpec.secondary),
                secondaryContainer = customSpec.secondary.copy(alpha = 0.16f),
                onSecondaryContainer = customSpec.textPrimary,
                tertiary = customSpec.tertiary,
                onTertiary = contrastingForeground(customSpec.tertiary),
                background = customSpec.background,
                onBackground = customSpec.textPrimary,
                surface = customSpec.surface,
                onSurface = customSpec.textPrimary,
                surfaceVariant = customSpec.surfaceVariant,
                onSurfaceVariant = customSpec.textSecondary,
                outline = customSpec.cardBorder,
                error = CoralErrorLight
            )
        }
    }

    val telemetryColors = remember(customSpec, useDark) {
        if (customSpec != null) {
            TelemetryColors(
                cpuAccent = customSpec.secondary,
                ramAccent = customSpec.primary,
                storageAccent = VioletAccent,
                batteryAccent = customSpec.tertiary,
                dangerAccent = if (useDark) CoralError else CoralErrorLight,
                cardBorder = customSpec.cardBorder,
                mutedText = customSpec.textSecondary,
                gridLine = customSpec.gridLine
            )
        } else if (useDark) {
            TelemetryColors(
                cpuAccent = CyanSecondary,
                ramAccent = MintPrimary,
                storageAccent = VioletAccent,
                batteryAccent = AmberTertiary,
                dangerAccent = CoralError,
                cardBorder = CockpitBorderDark,
                mutedText = TextSecondaryDark,
                gridLine = Color(0xFF1A2638)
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
    }

    val visualConfig = remember(customSpec, useDark, navStyle, fontPreset, emojiPack, cornerScale, glassAlpha) {
        ActiveThemeVisualConfig(
            themeId = customSpec?.id ?: -1,
            themeName = customSpec?.name ?: "Emerald Pro",
            isDark = useDark,
            navStyle = navStyle,
            fontPreset = fontPreset,
            emojiPack = emojiPack,
            cornerScale = cornerScale,
            glassAlpha = glassAlpha
        )
    }

    val typography = remember(fontPreset) { buildTypographyForFont(fontPreset) }
    val shapes = remember(cornerScale) { buildAppShapes(cornerScale) }

    CompositionLocalProvider(
        LocalTelemetryColors provides telemetryColors,
        LocalThemeVisualConfig provides visualConfig,
        LocalGlassmorphismConfig provides glassConfig
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = shapes,
            content = content
        )
    }
}
