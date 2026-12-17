package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.localization.appText
import com.example.ui.theme.LocalTelemetryColors
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

private data class BurstParticle(
    val angleRad: Float,
    val speedScale: Float,
    val sizeDp: Float,
    val isStar: Boolean,
    val colorIndex: Int,
    val spinSpeed: Float,
    val startDelay: Float
)

@Composable
fun TurboBoostButton(
    isBoosting: Boolean,
    isRootGranted: Boolean,
    liteAnimations: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tc = LocalTelemetryColors.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val tertiaryColor = tc.ramAccent
    val cpuColor = tc.cpuAccent
    val energyColor = tc.batteryAccent

    var lastTapOffset by remember { mutableStateOf<Offset?>(null) }
    var burstSeed by remember { mutableIntStateOf(0) }

    val burstAnim = remember { Animatable(0f) }
    val pressScale = remember { Animatable(1f) }
    val flashAnim = remember { Animatable(0f) }

    val particlePalette = remember(primaryColor, tertiaryColor, cpuColor, energyColor, onPrimaryColor) {
        listOf(primaryColor, tertiaryColor, cpuColor, energyColor, onPrimaryColor)
    }

    val particles = remember(burstSeed) {
        val rng = Random(burstSeed * 7919 + 104729)
        List(28) { idx ->
            val baseAngle = (idx.toFloat() / 28f) * (2f * PI.toFloat())
            val jitter = (rng.nextFloat() - 0.5f) * 0.28f
            BurstParticle(
                angleRad = baseAngle + jitter,
                speedScale = 0.55f + rng.nextFloat() * 0.70f,
                sizeDp = 2.8f + rng.nextFloat() * 4.2f,
                isStar = idx % 3 == 0,
                colorIndex = idx % 5,
                spinSpeed = (rng.nextFloat() - 0.5f) * 4.5f,
                startDelay = rng.nextFloat() * 0.08f
            )
        }
    }

    LaunchedEffect(burstSeed) {
        if (burstSeed > 0) {
            burstAnim.snapTo(0f)
            flashAnim.snapTo(1f)
            launch {
                flashAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 360, easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f))
                )
            }
            burstAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = if (liteAnimations) 380 else 740,
                    easing = CubicBezierEasing(0.12f, 0.92f, 0.24f, 1f)
                )
            )
        }
    }

    val buttonLabel = when {
        isBoosting -> appText("جاري التحسين والتنظيف...", "Boosting & Freeing RAM...")
        isRootGranted -> appText(
            "تيربو بوست Mem Reduct (Root)",
            "Turbo Boost Mem Reduct (Root)"
        )
        else -> appText(
            "تيربو بوست وتنظيف Mem Reduct",
            "Turbo Boost & Mem Reduct"
        )
    }

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                burstSeed += 1
                scope.launch {
                    pressScale.snapTo(0.94f)
                    pressScale.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
                onClick()
            },
            enabled = !isBoosting,
            shape = RoundedCornerShape(16.dp),
            color = primaryColor,
            contentColor = onPrimaryColor,
            shadowElevation = if (isBoosting) 2.dp else 8.dp,
            border = BorderStroke(
                width = 1.dp,
                color = onPrimaryColor.copy(alpha = 0.22f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .height(52.dp)
                .graphicsLayer {
                    scaleX = pressScale.value
                    scaleY = pressScale.value
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        lastTapOffset = down.position
                    }
                }
                .semantics { role = Role.Button }
                .testTag("smart_boost_button")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                primaryColor,
                                primaryColor.copy(alpha = 0.88f),
                                tertiaryColor.copy(alpha = 0.35f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (isBoosting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.5.dp,
                            color = onPrimaryColor
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = buttonLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.RocketLaunch,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = buttonLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Expanding ripple shockwaves + radial particle burst overlay (unclipped)
        val progress = burstAnim.value
        val flash = flashAnim.value
        if (burstSeed > 0 && progress < 0.999f) {
            Canvas(
                modifier = Modifier.matchParentSize()
            ) {
                val origin = lastTapOffset?.let { tap ->
                    Offset(
                        x = tap.x.coerceIn(0f, size.width),
                        y = tap.y.coerceIn(0f, size.height)
                    )
                } ?: Offset(size.width / 2f, size.height / 2f)

                val maxRippleRadius = size.width * 0.68f
                val t = progress.coerceIn(0f, 1f)

                // Core radial glow flash at click point
                if (flash > 0.01f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                onPrimaryColor.copy(alpha = 0.55f * flash),
                                tertiaryColor.copy(alpha = 0.25f * flash),
                                Color.Transparent
                            ),
                            center = origin,
                            radius = (size.height * 1.4f).coerceAtLeast(12f)
                        ),
                        radius = (size.height * 1.4f).coerceAtLeast(12f),
                        center = origin
                    )
                }

                // Primary expanding shockwave ring
                val ring1Radius = maxRippleRadius * t
                val ring1Alpha = (1f - t).pow(1.4f) * 0.72f
                if (ring1Radius > 2f && ring1Alpha > 0.01f) {
                    drawCircle(
                        color = primaryColor.copy(alpha = ring1Alpha),
                        radius = ring1Radius,
                        center = origin,
                        style = Stroke(width = (3.5.dp.toPx() * (1f - t * 0.6f)).coerceAtLeast(1f))
                    )
                }

                // Secondary delayed emerald energy wave + radial particles
                if (!liteAnimations) {
                    val t2 = ((t - 0.10f) / 0.90f).coerceIn(0f, 1f)
                    if (t2 > 0f) {
                        val ring2Radius = maxRippleRadius * 0.85f * t2
                        val ring2Alpha = (1f - t2).pow(1.5f) * 0.65f
                        drawCircle(
                            color = tertiaryColor.copy(alpha = ring2Alpha),
                            radius = ring2Radius,
                            center = origin,
                            style = Stroke(width = (2.4.dp.toPx() * (1f - t2 * 0.5f)).coerceAtLeast(1f))
                        )
                    }

                    val maxBurstDist = (size.width * 0.44f).coerceAtLeast(110.dp.toPx())
                    particles.forEach { p ->
                        val localT = ((t - p.startDelay) / (1f - p.startDelay)).coerceIn(0f, 1f)
                        if (localT <= 0f) return@forEach

                        val dist = maxBurstDist * p.speedScale * localT
                        val px = origin.x + cos(p.angleRad) * dist
                        val py = origin.y + sin(p.angleRad) * dist - (16.dp.toPx() * localT * localT) // subtle lift
                        val alpha = (1f - localT).pow(1.35f)
                        val color = particlePalette[p.colorIndex].copy(alpha = alpha)
                        val radius = p.sizeDp.dp.toPx() * (1f - localT * 0.45f)

                        if (alpha > 0.02f && radius > 0.5f) {
                            // Speed streak tail
                            val tailDist = (dist - 14.dp.toPx() * (1f - localT)).coerceAtLeast(0f)
                            val tx = origin.x + cos(p.angleRad) * tailDist
                            val ty = origin.y + sin(p.angleRad) * tailDist - (16.dp.toPx() * localT * localT)
                            drawLine(
                                color = color.copy(alpha = alpha * 0.45f),
                                start = Offset(tx, ty),
                                end = Offset(px, py),
                                strokeWidth = (radius * 0.65f).coerceAtLeast(1f),
                                cap = StrokeCap.Round
                            )

                            if (p.isStar) {
                                drawFourPointSpark(
                                    center = Offset(px, py),
                                    outerRadius = radius * 1.45f,
                                    rotationRad = p.spinSpeed * localT * PI.toFloat(),
                                    color = color
                                )
                            } else {
                                drawCircle(
                                    color = color,
                                    radius = radius,
                                    center = Offset(px, py)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFourPointSpark(
    center: Offset,
    outerRadius: Float,
    rotationRad: Float,
    color: Color
) {
    val innerRadius = outerRadius * 0.34f
    val path = Path()
    for (i in 0 until 8) {
        val r = if (i % 2 == 0) outerRadius else innerRadius
        val angle = rotationRad + i * (PI.toFloat() / 4f)
        val x = center.x + cos(angle) * r
        val y = center.y + sin(angle) * r
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path = path, color = color)
}
