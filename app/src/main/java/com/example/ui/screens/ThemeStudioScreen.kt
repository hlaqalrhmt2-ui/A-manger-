package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppFontPreset
import com.example.data.AppNavStyle
import com.example.data.EmojiStylePack
import com.example.data.GeneratedThemeSpec
import com.example.data.ThemeCatalogEngine
import com.example.data.ThemeUserOverrides
import com.example.launcher.LauncherStyle
import com.example.ui.components.EmojiFontStudioSection
import com.example.ui.components.LauncherStudioSection
import com.example.ui.localization.appText
import com.example.ui.theme.GlassmorphismConfig
import com.example.ui.theme.GlassmorphismControlsCard
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricSmall
import com.example.ui.theme.fontFamilyForPreset
import kotlin.math.roundToInt

/**
 * Clean authentic OS Theme & Launcher Studio.
 * Contains ONLY the real system Launcher Studio, 8 authentic Dark/Light OS themes (iOS 18,
 * Samsung One UI 7, Pixel Material You, Nothing OS, HyperOS), Glassmorphism controls, and
 * 11 real bundled fonts + Unicode emoji studio. The 43,200 procedural catalog was removed.
 */
@Composable
fun ThemeStudioScreen(
    themeOverrides: ThemeUserOverrides,
    glassConfig: GlassmorphismConfig = GlassmorphismConfig(),
    launcherStyle: LauncherStyle = LauncherStyle.IOS,
    isDefaultHome: Boolean = false,
    onSelectLauncherStyle: (LauncherStyle) -> Unit = {},
    onSetDefaultHome: () -> Unit = {},
    onPreviewLauncher: () -> Unit = {},
    onGlassEnabledChange: (Boolean) -> Unit = {},
    onGlassBlurChange: (Float) -> Unit = {},
    onGlassTintChange: (Float) -> Unit = {},
    onGlassSpecularChange: (Boolean) -> Unit = {},
    onApplyTheme: (Int) -> Unit,
    onResetTheme: () -> Unit,
    onSelectFont: (AppFontPreset?) -> Unit,
    onSelectNavStyle: (AppNavStyle?) -> Unit,
    onSelectEmojiPack: (EmojiStylePack?) -> Unit,
    onChangeCornerScale: (Float) -> Unit,
    onChangeGlassAlpha: (Float) -> Unit,
    onToggleFavorite: (Int) -> Unit,
    onExportWallpaper: (GeneratedThemeSpec) -> Unit,
    modifier: Modifier = Modifier
) {
    val tc = LocalTelemetryColors.current
    var showCustomizer by remember { mutableStateOf(true) }

    val activeSpec = remember(themeOverrides.activeThemeId) {
        if (themeOverrides.activeThemeId >= 0) {
            ThemeCatalogEngine.getThemeById(themeOverrides.activeThemeId)
        } else {
            ThemeCatalogEngine.getThemeById(ThemeCatalogEngine.FEATURED_IOS_MIDNIGHT_ID)
        }
    }

    val effectiveFont = themeOverrides.fontOverride ?: activeSpec.fontPreset
    val effectiveNav = themeOverrides.navStyleOverride ?: activeSpec.navStyle
    val effectiveEmoji = themeOverrides.emojiPackOverride ?: activeSpec.emojiPack
    val effectiveCorner = themeOverrides.cornerScaleOverride ?: activeSpec.cornerScale
    val effectiveGlass = themeOverrides.glassAlphaOverride ?: activeSpec.glassAlpha

    val themePairs = remember { ThemeCatalogEngine.CURATED_THEMES.chunked(2) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("theme_studio_screen"),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Real System Home Launcher Picker (authentic iOS 18, One UI 7, Pixel, Nothing, HyperOS)
        item {
            LauncherStudioSection(
                activeStyle = launcherStyle,
                isDefaultHome = isDefaultHome,
                onSelectStyle = onSelectLauncherStyle,
                onSetAsDefaultHome = onSetDefaultHome,
                onPreviewLauncher = onPreviewLauncher
            )
        }

        // 2. 8 Authentic OS Themes Header
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, tc.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = tc.ramAccent.copy(alpha = 0.14f),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Palette,
                                    contentDescription = null,
                                    tint = tc.ramAccent,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = appText("السمات الرسمية للأنظمة (8 أنماط)", "Authentic OS Themes (8 Styles)"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = appText(
                                    "ألوان أصلية مطابقة لـ iOS 18 وOne UI 7 وPixel وNothing — بدون مولدات عشوائية",
                                    "Official palettes matching iOS 18, One UI 7, Pixel & Nothing"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = tc.mutedText
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onResetTheme,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("theme_reset_default_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(appText("الأصلي", "Default"), maxLines = 1)
                    }
                }
            }
        }

        // 3. Curated 8 Authentic OS Theme Cards (2-column flat matte surfaces)
        items(themePairs, key = { pair -> "${pair.first().id}_${pair.last().id}" }) { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                row.forEach { spec ->
                    AuthenticOsThemeCard(
                        spec = spec,
                        isActive = themeOverrides.activeThemeId == spec.id,
                        onApply = { onApplyTheme(spec.id) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        // 4. Customizable Glassmorphism Blur Design Controls
        item {
            GlassmorphismControlsCard(
                config = glassConfig,
                onEnabledChange = onGlassEnabledChange,
                onBlurIntensityChange = onGlassBlurChange,
                onTintOpacityChange = onGlassTintChange,
                onSpecularEdgeChange = onGlassSpecularChange
            )
        }

        // 5. Real 11-Font Engine & Categorized Unicode Emoji Browser
        item {
            EmojiFontStudioSection(
                activeFont = effectiveFont,
                onSelectFont = { onSelectFont(it) }
            )
        }

        // 6. Clean Customizer (Font, Navigation Bar Style, Emoji Style, Corners, Glass Opacity)
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, tc.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { showCustomizer = !showCustomizer },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = tc.cpuAccent)
                            Text(
                                text = appText("تخصيص الخط والشريط والانحناء", "Customize Font, Bar & Corners"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = if (showCustomizer) "▲" else "▼",
                            color = tc.mutedText
                        )
                    }

                    if (showCustomizer) {
                        Text(
                            text = appText("نوع الخط (مدمج محلياً)", "Font Family (Local Bundled)"),
                            style = MaterialTheme.typography.labelMedium,
                            color = tc.mutedText
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppFontPreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = effectiveFont == preset,
                                    onClick = { onSelectFont(preset) },
                                    label = {
                                        Text(
                                            text = appText(preset.labelAr, preset.labelEn),
                                            fontFamily = fontFamilyForPreset(preset)
                                        )
                                    },
                                    modifier = Modifier.testTag("font_preset_${preset.name.lowercase()}")
                                )
                            }
                        }

                        Text(
                            text = appText("شكل شريط التنقل السفلي", "Bottom Navigation Style"),
                            style = MaterialTheme.typography.labelMedium,
                            color = tc.mutedText
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppNavStyle.entries.forEach { style ->
                                FilterChip(
                                    selected = effectiveNav == style,
                                    onClick = { onSelectNavStyle(style) },
                                    label = { Text(appText(style.labelAr, style.labelEn)) },
                                    modifier = Modifier.testTag("nav_style_${style.name.lowercase()}")
                                )
                            }
                        }

                        Text(
                            text = appText("نمط الرموز التعبيرية والأيقونات", "Emoji & Glyph Style Pack"),
                            style = MaterialTheme.typography.labelMedium,
                            color = tc.mutedText
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EmojiStylePack.entries.forEach { pack ->
                                FilterChip(
                                    selected = effectiveEmoji == pack,
                                    onClick = { onSelectEmojiPack(pack) },
                                    label = { Text("${pack.boostGlyph} ${appText(pack.labelAr, pack.labelEn)}") },
                                    modifier = Modifier.testTag("emoji_pack_${pack.name.lowercase()}")
                                )
                            }
                        }

                        var localCorner by remember(effectiveCorner) { mutableFloatStateOf(effectiveCorner) }
                        var localGlass by remember(effectiveGlass) { mutableFloatStateOf(effectiveGlass) }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = appText(
                                    "انحناء الزوايا: ${(localCorner * 100).roundToInt()}%",
                                    "Corner Roundness: ${(localCorner * 100).roundToInt()}%"
                                ),
                                style = MonoMetricSmall,
                                color = tc.cpuAccent
                            )
                            Slider(
                                value = localCorner,
                                onValueChange = { localCorner = it },
                                onValueChangeFinished = { onChangeCornerScale(localCorner) },
                                valueRange = 0.65f..1.45f,
                                modifier = Modifier.testTag("theme_corner_slider")
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = appText(
                                    "شفافية البطاقات: ${(localGlass * 100).roundToInt()}%",
                                    "Surface Opacity: ${(localGlass * 100).roundToInt()}%"
                                ),
                                style = MonoMetricSmall,
                                color = tc.ramAccent
                            )
                            Slider(
                                value = localGlass,
                                onValueChange = { localGlass = it },
                                onValueChangeFinished = { onChangeGlassAlpha(localGlass) },
                                valueRange = 0.70f..0.98f,
                                modifier = Modifier.testTag("theme_glass_slider")
                            )
                        }
                    }
                }
            }
        }

        // Honest Android note
        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = tc.batteryAccent.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, tc.batteryAccent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = appText(
                        "توضيح صادق: تغيير السمة والخط واللانشر يعمل فوراً داخل التطبيق وعلى شاشتك الرئيسية عند تعيين A Manager كلانشر افتراضي. تغيير إيموجي النظام داخل تطبيقات أخرى يتطلب روت أو متجر سمات المصنّع.",
                        "Honest note: Themes, fonts, and the launcher apply immediately inside A Manager and on your Home screen when set as default Home. Changing emojis inside other apps requires root or an OEM theme store."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun AuthenticOsThemeCard(
    spec: GeneratedThemeSpec,
    isActive: Boolean,
    onApply: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onApply,
        shape = RoundedCornerShape(18.dp),
        color = spec.surface,
        border = BorderStroke(
            width = if (isActive) 2.dp else 1.dp,
            color = if (isActive) spec.primary else spec.cardBorder
        ),
        modifier = modifier
            .heightIn(min = 108.dp)
            .testTag("authentic_theme_card_${spec.id}")
    ) {
        Column(
            modifier = Modifier
                .background(spec.background)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(12.dp).clip(CircleShape).background(spec.primary))
                    Box(Modifier.size(12.dp).clip(CircleShape).background(spec.secondary))
                    Box(Modifier.size(12.dp).clip(CircleShape).background(spec.tertiary))
                }
                if (isActive) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = appText("مُطبّق", "Applied"),
                        tint = spec.primary,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Icon(
                        imageVector = if (spec.isDark) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                        contentDescription = if (spec.isDark) appText("داكن", "Dark") else appText("فاتح", "Light"),
                        tint = spec.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Mini clean OS surface preview strip
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = spec.surface,
                border = BorderStroke(0.5.dp, spec.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 36.dp, height = 6.dp)
                            .clip(CircleShape)
                            .background(spec.textPrimary.copy(alpha = 0.72f))
                    )
                    Box(
                        modifier = Modifier
                            .size(width = 18.dp, height = 8.dp)
                            .clip(CircleShape)
                            .background(spec.primary)
                    )
                }
            }

            Text(
                text = appText(spec.family.labelAr, spec.family.labelEn),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = spec.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (spec.isDark) appText("الوضع الداكن الأصلي", "Native Dark") else appText("الوضع الفاتح الأصلي", "Native Light"),
                fontSize = 10.sp,
                color = if (isActive) spec.primary else spec.textSecondary,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1
            )
        }
    }
}
