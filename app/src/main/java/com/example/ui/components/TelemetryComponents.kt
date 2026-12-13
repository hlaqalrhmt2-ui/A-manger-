package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricLarge
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.MonoMetricSmall
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight

/**
 * Pro Windows Task Manager style live telemetry chart with smooth Cubic Bezier curves,
 * glowing dual-stroke line, dashed peak line, and gradient fill.
 */
@Composable
fun TaskManagerSparkline(
    points: List<Float>,
    accentColor: Color,
    modifier: Modifier = Modifier,
    maxValue: Float = 100f,
    showGrid: Boolean = true,
    showPeakGuide: Boolean = false
) {
    val gridColor = LocalTelemetryColors.current.gridLine
    val safePoints = if (points.size >= 2) points else listOf(0f, 0f)
    val safeMax = maxValue.coerceAtLeast(1f)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val topPad = 4.dp.toPx()
        val bottomPad = 4.dp.toPx()
        val usableH = (h - topPad - bottomPad).coerceAtLeast(1f)

        if (showGrid) {
            val rows = 4
            val cols = 6
            for (r in 1 until rows) {
                val y = topPad + usableH * (r.toFloat() / rows.toFloat())
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 0.8.dp.toPx()
                )
            }
            for (c in 1 until cols) {
                val x = w * (c.toFloat() / cols.toFloat())
                drawLine(
                    color = gridColor,
                    start = Offset(x, 0f),
                    end = Offset(x, h),
                    strokeWidth = 0.8.dp.toPx()
                )
            }
        }

        val stepX = w / (safePoints.size - 1).coerceAtLeast(1)
        val coords = safePoints.mapIndexed { index, rawVal ->
            val ratio = (rawVal / safeMax).coerceIn(0f, 1f)
            val x = index * stepX
            val y = topPad + usableH * (1f - ratio)
            Offset(x, y)
        }

        if (showPeakGuide) {
            val peakVal = safePoints.maxOrNull() ?: 0f
            val peakRatio = (peakVal / safeMax).coerceIn(0f, 1f)
            val peakY = topPad + usableH * (1f - peakRatio)
            drawLine(
                color = accentColor.copy(alpha = 0.45f),
                start = Offset(0f, peakY),
                end = Offset(w, peakY),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            )
        }

        val linePath = Path()
        val fillPath = Path()

        coords.forEachIndexed { index, pt ->
            if (index == 0) {
                linePath.moveTo(pt.x, pt.y)
                fillPath.moveTo(pt.x, h)
                fillPath.lineTo(pt.x, pt.y)
            } else {
                val prev = coords[index - 1]
                val midX = (prev.x + pt.x) / 2f
                linePath.cubicTo(midX, prev.y, midX, pt.y, pt.x, pt.y)
                fillPath.cubicTo(midX, prev.y, midX, pt.y, pt.x, pt.y)
            }
        }
        fillPath.lineTo(coords.last().x, h)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.40f),
                    accentColor.copy(alpha = 0.12f),
                    accentColor.copy(alpha = 0.01f)
                ),
                startY = 0f,
                endY = h
            )
        )
        // Outer glow stroke
        drawPath(
            path = linePath,
            color = accentColor.copy(alpha = 0.24f),
            style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // Crisp main Bezier curve
        drawPath(
            path = linePath,
            color = accentColor,
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        val lastPt = coords.last()
        drawCircle(
            color = accentColor.copy(alpha = 0.28f),
            radius = 7.dp.toPx(),
            center = Offset((lastPt.x - 2.dp.toPx()).coerceAtLeast(0f), lastPt.y)
        )
        drawCircle(
            color = accentColor,
            radius = 3.2.dp.toPx(),
            center = Offset((lastPt.x - 2.dp.toPx()).coerceAtLeast(0f), lastPt.y)
        )
    }
}

/**
 * Upgraded Performance Tab chart container with Y-axis scale ticks, smooth Bezier graph,
 * and live Current / Average / Peak telemetry footer.
 */
@Composable
fun PerformanceChartPanel(
    points: List<Float>,
    accentColor: Color,
    maxValue: Float = 100f,
    maxLabel: String = "100%",
    midLabel: String = "50%",
    minLabel: String = "0%",
    formatStat: (Float) -> String,
    modifier: Modifier = Modifier,
    chartHeight: Dp = 132.dp
) {
    val tc = LocalTelemetryColors.current
    val currentVal = points.lastOrNull() ?: 0f
    val avgVal = if (points.isNotEmpty()) points.average().toFloat() else 0f
    val peakVal = points.maxOrNull() ?: 0f

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
        border = BorderStroke(1.dp, tc.cardBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(chartHeight),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    modifier = Modifier.height(chartHeight),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    Text(maxLabel, style = MonoMetricSmall, color = tc.mutedText)
                    Text(midLabel, style = MonoMetricSmall, color = tc.mutedText)
                    Text(minLabel, style = MonoMetricSmall, color = tc.mutedText)
                }

                TaskManagerSparkline(
                    points = points,
                    accentColor = accentColor,
                    maxValue = maxValue,
                    showGrid = true,
                    showPeakGuide = true,
                    modifier = Modifier
                        .weight(1f)
                        .height(chartHeight)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.65f))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChartStatChip("الحالي", formatStat(currentVal), accentColor)
                ChartStatChip("المتوسط", formatStat(avgVal), MaterialTheme.colorScheme.onSurface)
                ChartStatChip("الذروة", formatStat(peakVal), tc.batteryAccent)
            }
        }
    }
}

@Composable
private fun ChartStatChip(label: String, value: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelSmall,
            color = LocalTelemetryColors.current.mutedText
        )
        Text(
            text = value,
            style = MonoMetricSmall,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

/**
 * Precision Tachometer Cockpit Health Gauge with radial tick marks and glowing arc.
 */
@Composable
fun HealthRadialGauge(
    score: Int,
    accentColor: Color,
    isBusy: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 148.dp
) {
    val animatedScore by animateFloatAsState(
        targetValue = score.toFloat().coerceIn(0f, 100f),
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "health_gauge"
    )
    val trackColor = LocalTelemetryColors.current.gridLine

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 10.dp.toPx()
            val inset = strokePx / 2f + 6.dp.toPx()
            val arcSize = Size(this.size.width - inset * 2f, this.size.height - inset * 2f)
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val outerRadius = this.size.width / 2f - 2.dp.toPx()

            // Outer precision tick marks
            val tickCount = 24
            for (i in 0..tickCount) {
                val angleDeg = 135f + (270f * i / tickCount)
                val rad = angleDeg * (PI / 180.0)
                val isMajor = i % 4 == 0
                val innerR = outerRadius - if (isMajor) 6.dp.toPx() else 3.dp.toPx()
                val p1 = Offset(
                    x = center.x + (innerR * cos(rad)).toFloat(),
                    y = center.y + (innerR * sin(rad)).toFloat()
                )
                val p2 = Offset(
                    x = center.x + (outerRadius * cos(rad)).toFloat(),
                    y = center.y + (outerRadius * sin(rad)).toFloat()
                )
                val lit = (i.toFloat() / tickCount) <= (animatedScore / 100f)
                drawLine(
                    color = if (lit) accentColor.copy(alpha = 0.8f) else trackColor,
                    start = p1,
                    end = p2,
                    strokeWidth = if (isMajor) 2.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Track arc
            drawArc(
                color = trackColor,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            // Soft outer glow arc
            val sweep = (animatedScore / 100f) * 270f
            drawArc(
                color = accentColor.copy(alpha = 0.18f),
                startAngle = 135f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx + 6.dp.toPx(), cap = StrokeCap.Round)
            )
            // Crisp active arc
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(accentColor.copy(alpha = 0.7f), accentColor, accentColor)
                ),
                startAngle = 135f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (isBusy) "..." else "$score",
                style = MonoMetricLarge,
                color = accentColor
            )
            Text(
                text = "كفاءة النظام",
                style = MaterialTheme.typography.labelSmall,
                color = LocalTelemetryColors.current.mutedText
            )
        }
    }
}

@Composable
fun TelemetryBentoCard(
    title: String,
    primaryMetric: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    history: List<Float>,
    modifier: Modifier = Modifier,
    maxGraphValue: Float = 100f,
    onClick: (() -> Unit)? = null
) {
    val border = LocalTelemetryColors.current.cardBorder
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, border),
        shadowElevation = 4.dp,
        onClick = onClick ?: {},
        enabled = onClick != null
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.12f),
                            accentColor.copy(alpha = 0.03f),
                            Color.Transparent
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(accentColor.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = title,
                                tint = accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accentColor.copy(alpha = 0.14f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(accentColor)
                            )
                            Text(
                                text = primaryMetric,
                                style = MonoMetricSmall,
                                fontWeight = FontWeight.Bold,
                                color = accentColor,
                                maxLines = 1
                            )
                        }
                    }
                }

                TaskManagerSparkline(
                    points = history,
                    accentColor = accentColor,
                    maxValue = maxGraphValue,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                )

                Text(
                    text = subtitle,
                    style = MonoMetricSmall,
                    color = LocalTelemetryColors.current.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun AppIconImage(
    drawable: Drawable?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp
) {
    val bitmap = remember(drawable) {
        drawable?.let { drawableToBitmap(it) }?.asImageBitmap()
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(12.dp))
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Apps,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

private fun drawableToBitmap(drawable: Drawable): Bitmap {
    if (drawable is BitmapDrawable && drawable.bitmap != null) {
        return drawable.bitmap
    }
    val width = drawable.intrinsicWidth.coerceIn(48, 128)
    val height = drawable.intrinsicHeight.coerceIn(48, 128)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bitmap
}
