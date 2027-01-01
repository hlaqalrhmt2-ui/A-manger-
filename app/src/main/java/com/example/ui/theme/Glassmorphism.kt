package com.example.ui.theme

import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.localization.appText
import kotlin.math.roundToInt

/**
 * Shared customizable Glassmorphism configuration applied across:
 * - Floating system overlays (Android 12+ real WindowManager blurBehindRadius + frosted layer)
 * - Opt-in System Home Launcher (dock, Dynamic Island, Control Center, drawers, widgets)
 * - Main app dashboard and feature panels
 */
@Immutable
data class GlassmorphismConfig(
    val enabled: Boolean = true,
    val blurIntensity: Float = 0.65f,       // 0.0 (sharp glass) -> 1.0 (deep frosted blur)
    val tintOpacity: Float = 0.58f,         // 0.15 (ultra clear) -> 0.92 (opaque frost)
    val specularEdgeEnabled: Boolean = true
) {
    /** Maps normalized blur intensity [0..1] to real Android 12+ blur radius in pixels (0..72px). */
    fun toBlurRadiusPx(): Int {
        if (!enabled) return 0
        return (blurIntensity.coerceIn(0f, 1f) * 72f).roundToInt()
    }

    /** Maps normalized blur intensity [0..1] to display percentage (0..100%). */
    fun blurPercent(): Int = (blurIntensity.coerceIn(0f, 1f) * 100f).roundToInt()

    /** Effective alpha for frosted glass surfaces combining enabled flag, tint, and blur depth. */
    fun effectiveSurfaceAlpha(defaultSolidAlpha: Float = 0.96f): Float {
        if (!enabled) return defaultSolidAlpha
        val blurBoost = blurIntensity.coerceIn(0f, 1f) * 0.18f
        return (tintOpacity.coerceIn(0.15f, 0.92f) + blurBoost).coerceIn(0.18f, 0.94f)
    }

    /** Subtle edge sheen alpha for specular glass rim stroke. */
    fun specularRimAlpha(isDark: Boolean): Float {
        if (!enabled || !specularEdgeEnabled) return if (isDark) 0.16f else 0.12f
        return if (isDark) {
            (0.18f + blurIntensity * 0.22f).coerceIn(0.18f, 0.42f)
        } else {
            (0.45f + blurIntensity * 0.35f).coerceIn(0.45f, 0.82f)
        }
    }
}

val LocalGlassmorphismConfig = staticCompositionLocalOf { GlassmorphismConfig() }

/**
 * Applies genuine Android 12+ (API 31+) hardware blur behind floating overlay windows.
 * Safe no-op on Android 11 and below where Compose translucent glass frosting provides the effect.
 */
fun applyWindowBlurCompat(params: WindowManager.LayoutParams, config: GlassmorphismConfig) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val radiusPx = config.toBlurRadiusPx()
        if (config.enabled && radiusPx > 0) {
            params.flags = params.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
            runCatching { params.blurBehindRadius = radiusPx }
        } else {
            params.flags = params.flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND.inv()
            runCatching { params.blurBehindRadius = 0 }
        }
    }
}

/**
 * Reusable Compose frosted glass surface modifier that creates multi-layer depth:
 * 1. Tinted translucent frost fill scaled by [GlassmorphismConfig.blurIntensity] & [tintOpacity]
 * 2. Subtle top-light sheen gradient mimicking frosted acrylic/glass refraction
 * 3. Optional crisp specular highlight rim stroke
 */
fun Modifier.glassSurface(
    shape: Shape = RoundedCornerShape(22.dp),
    baseColor: Color,
    config: GlassmorphismConfig,
    borderWidth: Dp = 1.dp,
    accentGlow: Color? = null
): Modifier {
    val isDark = baseColor.luminance() < 0.45f
    if (!config.enabled) {
        return this
            .clip(shape)
            .background(baseColor, shape)
            .border(
                borderWidth,
                (accentGlow ?: if (isDark) Color.White else Color.Black).copy(alpha = 0.14f),
                shape
            )
    }

    val effectiveAlpha = config.effectiveSurfaceAlpha()
    val topSheenColor = if (isDark) Color.White else Color.White
    val bottomTintColor = if (isDark) Color.Black else Color(0xFF94A3B8)
    val rimAlpha = config.specularRimAlpha(isDark)

    val fillBrush = Brush.verticalGradient(
        colors = listOf(
            baseColor.copy(alpha = (effectiveAlpha + 0.06f).coerceAtMost(0.95f)),
            baseColor.copy(alpha = (effectiveAlpha - 0.06f).coerceAtLeast(0.16f)),
            bottomTintColor.copy(alpha = if (isDark) 0.14f + config.blurIntensity * 0.12f else 0.06f)
        )
    )
    val rimBrush = Brush.verticalGradient(
        colors = listOf(
            (accentGlow ?: topSheenColor).copy(alpha = rimAlpha),
            topSheenColor.copy(alpha = rimAlpha * 0.35f),
            (accentGlow ?: topSheenColor).copy(alpha = rimAlpha * 0.14f)
        )
    )

    return this
        .clip(shape)
        .background(fillBrush, shape)
        .border(BorderStroke(borderWidth, rimBrush), shape)
}

/**
 * Interactive control card allowing real-time customization of Glassmorphism blur intensity,
 * frost tint opacity, and specular edge glow with a live atmospheric preview.
 */
@Composable
fun GlassmorphismControlsCard(
    config: GlassmorphismConfig,
    onEnabledChange: (Boolean) -> Unit,
    onBlurIntensityChange: (Float) -> Unit,
    onTintOpacityChange: (Float) -> Unit,
    onSpecularEdgeChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val tc = LocalTelemetryColors.current
    val shape = RoundedCornerShape(22.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .glassSurface(
                shape = shape,
                baseColor = cs.surface,
                config = config,
                accentGlow = cs.primary
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(cs.primary.copy(alpha = 0.30f), cs.secondary.copy(alpha = 0.22f))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BlurOn,
                        contentDescription = null,
                        tint = cs.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = appText("الزجاج الضبابي (Glassmorphism)", "Glassmorphism Blur"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface
                    )
                    Text(
                        text = appText(
                            "تمويه ${config.blurPercent()}% • نوافذ عائمة ولانشر ولوحات",
                            "${config.blurPercent()}% blur • Overlays, launcher & panels"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.mutedText
                    )
                }
            }
            Switch(
                checked = config.enabled,
                onCheckedChange = onEnabledChange,
                modifier = Modifier.testTag("glassmorphism_enabled_switch")
            )
        }

        // Live frosted orb preview
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            cs.primary.copy(alpha = 0.65f),
                            cs.secondary.copy(alpha = 0.55f),
                            cs.tertiary.copy(alpha = 0.55f)
                        )
                    )
                )
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 18.dp)
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.45f))
            )
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 22.dp)
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(cs.primary.copy(alpha = 0.72f))
            )
            Surface(
                color = Color.Transparent,
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth(0.76f)
                    .height(44.dp)
                    .glassSurface(
                        shape = RoundedCornerShape(14.dp),
                        baseColor = cs.surface,
                        config = config,
                        accentGlow = Color.White
                    )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = cs.onSurface,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = appText(
                            if (config.enabled) "معاينة زجاج (${config.toBlurRadiusPx()}px)" else "زجاج معطّل",
                            if (config.enabled) "Glass Preview (${config.toBlurRadiusPx()}px)" else "Glass Off"
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface
                    )
                }
            }
        }

        if (config.enabled) {
            var localBlur by remember(config.blurIntensity) { mutableFloatStateOf(config.blurIntensity) }
            var localTint by remember(config.tintOpacity) { mutableFloatStateOf(config.tintOpacity) }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.BlurOn, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
                        Text(
                            appText("شدة التمويه الضبابي", "Blur Intensity"),
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurface
                        )
                    }
                    Text(
                        "${(localBlur.coerceIn(0f, 1f) * 100f).roundToInt()}% (${(localBlur.coerceIn(0f, 1f) * 72f).roundToInt()}px)",
                        style = MonoMetricSmall,
                        color = cs.primary
                    )
                }
                Slider(
                    value = localBlur,
                    onValueChange = { localBlur = it },
                    onValueChangeFinished = { onBlurIntensityChange(localBlur) },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(thumbColor = cs.primary, activeTrackColor = cs.primary),
                    modifier = Modifier.testTag("glass_blur_slider")
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Opacity, contentDescription = null, tint = cs.secondary, modifier = Modifier.size(16.dp))
                        Text(
                            appText("شفافية طبقة الزجاج", "Frost Tint Opacity"),
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurface
                        )
                    }
                    Text(
                        "${(localTint * 100f).roundToInt()}%",
                        style = MonoMetricSmall,
                        color = cs.secondary
                    )
                }
                Slider(
                    value = localTint,
                    onValueChange = { localTint = it },
                    onValueChangeFinished = { onTintOpacityChange(localTint) },
                    valueRange = 0.15f..0.92f,
                    colors = SliderDefaults.colors(thumbColor = cs.secondary, activeTrackColor = cs.secondary),
                    modifier = Modifier.testTag("glass_tint_slider")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    appText("حافة إضاءة زجاجية لامعة", "Specular Edge Highlight"),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurface
                )
                Switch(
                    checked = config.specularEdgeEnabled,
                    onCheckedChange = onSpecularEdgeChange,
                    modifier = Modifier.testTag("glass_specular_switch")
                )
            }

            Text(
                text = appText(
                    "ملاحظة: التمويه الخلفي الحقيقي للنوافذ العائمة يعمل على أندرويد 12+ تلقائياً، وعلى الإصدارات الأقدم يُستخدم التعتيم الزجاجي المتدرج.",
                    "Note: Hardware backdrop blur for overlays runs natively on Android 12+, with smooth frosted translucency on older versions."
                ),
                style = MaterialTheme.typography.labelSmall,
                color = tc.mutedText
            )
        }
    }
}
