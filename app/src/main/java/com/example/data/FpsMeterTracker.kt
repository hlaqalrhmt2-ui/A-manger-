package com.example.data

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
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
 * Lightweight, zero-allocation-per-frame FPS & frame-pacing meter backed by Choreographer.
 * Caches display refresh rates per reporting window so 120Hz+ UI threads never allocate on every frame.
 */
class FpsMeterTracker(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val displayManager by lazy {
        context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
    }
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

    @Volatile
    private var cachedTargetHz = 60

    @Volatile
    private var cachedMaxHz = 60

    @Volatile
    private var isPacingActive: Boolean = true

    @Volatile
    private var lastPrivilegedSampleMs: Long = 0L

    fun setFrameGenMode(active: Boolean, @Suppress("UNUSED_PARAMETER") multiplier: Float = 1.0f) {
        isPacingActive = active
    }

    /**
     * Ingests a real compositor/gfxinfo FPS sample from Built-In ADB Engine/Root when monitoring external games.
     * Prevents Choreographer overlay callbacks from overwriting external game FPS measurements.
     */
    fun ingestPrivilegedSample(sample: ElevatedPrivilegeBridge.PrivilegedFpsSample) {
        lastPrivilegedSampleMs = System.currentTimeMillis()
        val (targetHz, maxHz) = readDisplayRates()
        cachedTargetHz = targetHz
        cachedMaxHz = maxHz

        val clampedFps = sample.measuredFps.coerceIn(1, maxHz.coerceAtLeast(60))
        val clampedLow = sample.onePercentLowFps.coerceIn(1, clampedFps)
        val stability = ((clampedLow.toFloat() / clampedFps.coerceAtLeast(1).toFloat()) * 100f)
            .roundToInt()
            .coerceIn(10, 100)

        synchronized(historyBuffer) {
            historyBuffer.addLast(clampedFps.toFloat())
            if (historyBuffer.size > 30) historyBuffer.removeFirst()
        }

        _stats.value = FpsLiveStats(
            currentFps = clampedFps,
            baseFps = clampedFps,
            targetHz = targetHz,
            maxSupportedHz = maxHz,
            frameTimeMs = sample.avgFrameTimeMs.coerceIn(1f, 250f),
            onePercentLowFps = clampedLow,
            droppedFrames = sample.droppedFrames.coerceAtLeast(0),
            stabilityPercent = stability,
            isFrameGenActive = isPacingActive,
            frameGenMultiplier = 1.0f,
            fpsSourceLabel = sample.sourceLabel,
            fpsHistory = synchronized(historyBuffer) { historyBuffer.toList() }
        )
    }

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!running) return

            val targetBudgetMs = 1000f / cachedTargetHz.coerceAtLeast(30)

            if (lastFrameNs != 0L) {
                val deltaMs = ((frameTimeNanos - lastFrameNs) / 1_000_000f).coerceIn(1f, 250f)
                frameIntervalsMs.addLast(deltaMs)
                if (frameIntervalsMs.size > 90) frameIntervalsMs.removeFirst()

                if (deltaMs > targetBudgetMs * 1.45f) {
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
                val usingPrivilegedFeed = (System.currentTimeMillis() - lastPrivilegedSampleMs) < 2800L
                if (!usingPrivilegedFeed) {
                    val (targetHz, maxHz) = readDisplayRates()
                    cachedTargetHz = targetHz
                    cachedMaxHz = maxHz

                    val elapsedSec = (elapsedNs / 1_000_000_000f).coerceAtLeast(0.1f)
                    val measuredFps = (framesInWindow / elapsedSec).roundToInt().coerceIn(1, maxHz.coerceAtLeast(60))

                    val avgFrameMs = if (frameIntervalsMs.isNotEmpty()) {
                        frameIntervalsMs.average().toFloat()
                    } else {
                        1000f / measuredFps.coerceAtLeast(1)
                    }

                    val sortedDesc = frameIntervalsMs.sortedDescending()
                    val worstSliceCount = (sortedDesc.size / 10).coerceAtLeast(1)
                    val worstAvgMs = sortedDesc.take(worstSliceCount).average().toFloat().coerceAtLeast(1f)
                    val onePercentLow = (1000f / worstAvgMs).roundToInt().coerceIn(1, measuredFps)

                    val stability = ((onePercentLow.toFloat() / measuredFps.coerceAtLeast(1).toFloat()) * 100f)
                        .roundToInt()
                        .coerceIn(10, 100)

                    synchronized(historyBuffer) {
                        historyBuffer.addLast(measuredFps.toFloat())
                        if (historyBuffer.size > 30) historyBuffer.removeFirst()
                    }

                    _stats.value = FpsLiveStats(
                        currentFps = measuredFps,
                        baseFps = measuredFps,
                        targetHz = targetHz,
                        maxSupportedHz = maxHz,
                        frameTimeMs = avgFrameMs,
                        onePercentLowFps = onePercentLow,
                        droppedFrames = droppedInWindow.coerceAtLeast(0),
                        stabilityPercent = stability,
                        isFrameGenActive = isPacingActive,
                        frameGenMultiplier = 1.0f,
                        fpsSourceLabel = "Choreographer",
                        fpsHistory = synchronized(historyBuffer) { historyBuffer.toList() }
                    )
                }

                windowStartNs = frameTimeNanos
                framesInWindow = 0
                droppedInWindow = 0
            }

            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    fun start() {
        val (cur, max) = readDisplayRates()
        cachedTargetHz = cur
        cachedMaxHz = max
        if (_stats.value.maxSupportedHz != max || _stats.value.targetHz != cur) {
            _stats.value = _stats.value.copy(targetHz = cur, maxSupportedHz = max)
        }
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

    fun readBestDisplayModeId(): Int? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return null
        val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY) ?: return null
        val current = display.mode
        return display.supportedModes
            .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
            .maxByOrNull { it.refreshRate }
            ?.modeId
    }

    private fun readDisplayRates(): Pair<Int, Int> {
        val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
        val curHz = (display?.refreshRate ?: 60f).roundToInt().coerceIn(30, 240)
        val maxHz = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && display != null) {
            (display.supportedModes.maxOfOrNull { it.refreshRate } ?: curHz.toFloat())
                .roundToInt().coerceIn(curHz, 240)
        } else {
            curHz
        }
        return curHz to maxHz
    }
}
