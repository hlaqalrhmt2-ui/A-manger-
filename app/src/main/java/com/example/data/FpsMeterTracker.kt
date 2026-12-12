package com.example.data

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Choreographer
import android.view.Display
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.ArrayDeque
import kotlin.math.roundToInt

/**
 * Real-time compositor frame pacing and FPS analyzer backed by Choreographer.FrameCallback.
 * Computes live FPS, frame time in ms, 1% Low FPS, frame drop count, and stability percentage.
 */
class FpsMeterTracker(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val _stats = MutableStateFlow(FpsLiveStats())
    val stats: StateFlow<FpsLiveStats> = _stats.asStateFlow()

    private val frameIntervalsMs = ArrayDeque<Float>(90)
    private val historyBuffer = ArrayDeque<Float>(30).apply {
        repeat(30) { add(60f) }
    }

    @Volatile
    private var running = false
    private var lastFrameNs = 0L
    private var windowStartNs = 0L
    private var framesInWindow = 0
    private var droppedInWindow = 0

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!running) return

            val targetHz = readRefreshRateHz()
            val targetBudgetMs = 1000f / targetHz.coerceAtLeast(30)

            if (lastFrameNs != 0L) {
                val deltaMs = ((frameTimeNanos - lastFrameNs) / 1_000_000f).coerceIn(1f, 250f)
                frameIntervalsMs.addLast(deltaMs)
                if (frameIntervalsMs.size > 90) frameIntervalsMs.removeFirst()

                if (deltaMs > targetBudgetMs * 1.48f) {
                    droppedInWindow++
                }
            }
            lastFrameNs = frameTimeNanos

            if (windowStartNs == 0L) {
                windowStartNs = frameTimeNanos
            }
            framesInWindow++

            val elapsedNs = frameTimeNanos - windowStartNs
            if (elapsedNs >= 650_000_000L) {
                val elapsedSec = (elapsedNs / 1_000_000_000f).coerceAtLeast(0.1f)
                val currentFps = (framesInWindow / elapsedSec).roundToInt().coerceIn(1, targetHz.coerceAtLeast(60))
                val avgFrameMs = if (frameIntervalsMs.isNotEmpty()) {
                    frameIntervalsMs.average().toFloat()
                } else {
                    1000f / currentFps.coerceAtLeast(1)
                }

                // 1% Low FPS computed from slowest frame durations in recent window
                val sortedDesc = frameIntervalsMs.sortedDescending()
                val worstSliceCount = (sortedDesc.size / 10).coerceAtLeast(1)
                val worstAvgMs = sortedDesc.take(worstSliceCount).average().toFloat().coerceAtLeast(1f)
                val onePercentLow = (1000f / worstAvgMs).roundToInt().coerceIn(1, currentFps)

                val stability = ((onePercentLow.toFloat() / currentFps.toFloat()) * 100f)
                    .roundToInt()
                    .coerceIn(35, 100)

                historyBuffer.addLast(currentFps.toFloat())
                if (historyBuffer.size > 30) historyBuffer.removeFirst()

                _stats.value = FpsLiveStats(
                    currentFps = currentFps,
                    targetHz = targetHz,
                    frameTimeMs = avgFrameMs,
                    onePercentLowFps = onePercentLow,
                    droppedFrames = droppedInWindow,
                    stabilityPercent = stability,
                    fpsHistory = historyBuffer.toList()
                )

                windowStartNs = frameTimeNanos
                framesInWindow = 0
                droppedInWindow = 0
            }

            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    fun start() {
        if (running) return
        running = true
        mainHandler.post {
            lastFrameNs = 0L
            windowStartNs = 0L
            framesInWindow = 0
            droppedInWindow = 0
            Choreographer.getInstance().postFrameCallback(frameCallback)
        }
    }

    fun stop() {
        running = false
        mainHandler.post {
            runCatching { Choreographer.getInstance().removeFrameCallback(frameCallback) }
        }
    }

    private fun readRefreshRateHz(): Int {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val hz = dm?.getDisplay(Display.DEFAULT_DISPLAY)?.refreshRate ?: 60f
        return hz.roundToInt().coerceIn(30, 240)
    }
}
