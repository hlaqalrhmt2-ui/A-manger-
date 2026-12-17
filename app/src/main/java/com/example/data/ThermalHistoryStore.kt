package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.roundToInt

/**
 * Local rolling 24-hour thermal & throttling breakdown store.
 * Persists real timestamped battery/CPU temperature and OS thermal status readings to
 * `filesDir/thermal_history_24h.json` and computes peak/avg/min & throttling zone breakdowns.
 */
class ThermalHistoryStore(private val context: Context) {

    private val lock = Any()
    private val historyFile: File
        get() = File(context.filesDir, HISTORY_FILE_NAME)

    @Volatile
    private var cachedSamples: MutableList<ThermalHistorySample>? = null

    @Volatile
    private var lastRecordedMs: Long = 0L

    @Volatile
    private var lastRecordedThermalStatus: Int = -1

    @Volatile
    private var lastRecordedThrottled: Boolean = false

    fun recordIfDue(
        batteryTempC: Float,
        cpuTempC: Float?,
        osThermalStatus: Int,
        isThrottled: Boolean? = null,
        minIntervalMs: Long = DEFAULT_INTERVAL_MS,
        nowMs: Long = System.currentTimeMillis()
    ): Thermal24hSummary? {
        val computedThrottled = isThrottled ?: (
            osThermalStatus >= 2 ||
                batteryTempC >= 41f ||
                (cpuTempC != null && cpuTempC >= 68f)
            )
        val enteredThrottleTransition = lastRecordedThermalStatus != -1 &&
            ((osThermalStatus != lastRecordedThermalStatus && osThermalStatus >= 2) ||
                (computedThrottled && !lastRecordedThrottled))
        if (!enteredThrottleTransition && lastRecordedMs > 0L && (nowMs - lastRecordedMs) < minIntervalMs) {
            return null
        }
        lastRecordedThrottled = computedThrottled
        return appendSample(
            ThermalHistorySample(
                timestampMs = nowMs,
                batteryTempC = batteryTempC,
                cpuTempC = cpuTempC,
                osThermalStatus = osThermalStatus,
                isThrottled = computedThrottled
            ),
            nowMs = nowMs
        )
    }

    fun appendSample(
        sample: ThermalHistorySample,
        nowMs: Long = sample.timestampMs
    ): Thermal24hSummary = synchronized(lock) {
        val list = ensureLoaded(nowMs)
        list.add(sample)
        pruneAndCap(list, nowMs)
        lastRecordedMs = sample.timestampMs
        lastRecordedThermalStatus = sample.osThermalStatus
        persistToDisk(list)
        summarize24h(list, nowMs)
    }

    fun readSummary(nowMs: Long = System.currentTimeMillis()): Thermal24hSummary = synchronized(lock) {
        val list = ensureLoaded(nowMs)
        if (list.isNotEmpty()) {
            val before = list.size
            pruneAndCap(list, nowMs)
            if (list.size != before) persistToDisk(list)
        }
        summarize24h(list, nowMs)
    }

    fun clearHistory(): Thermal24hSummary = synchronized(lock) {
        cachedSamples = mutableListOf()
        lastRecordedMs = 0L
        lastRecordedThermalStatus = -1
        runCatching { historyFile.delete() }
        Thermal24hSummary()
    }

    private fun ensureLoaded(nowMs: Long): MutableList<ThermalHistorySample> {
        cachedSamples?.let { return it }
        val loaded = mutableListOf<ThermalHistorySample>()
        runCatching {
            val file = historyFile
            if (file.exists() && file.length() > 2L) {
                val arr = JSONArray(file.readText())
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val ts = obj.optLong("t", 0L)
                    val bat = obj.optDouble("b", Double.NaN).toFloat()
                    if (ts <= 0L || bat.isNaN()) continue
                    val cpu = if (obj.has("c") && !obj.isNull("c")) {
                        obj.optDouble("c", Double.NaN).toFloat().takeIf { !it.isNaN() }
                    } else null
                    val thermalStatus = obj.optInt("s", 0)
                    val throttled = obj.optBoolean("h", false)
                    loaded.add(
                        ThermalHistorySample(
                            timestampMs = ts,
                            batteryTempC = bat,
                            cpuTempC = cpu,
                            osThermalStatus = thermalStatus,
                            isThrottled = throttled
                        )
                    )
                }
            }
        }
        pruneAndCap(loaded, nowMs)
        lastRecordedMs = loaded.lastOrNull()?.timestampMs ?: 0L
        lastRecordedThermalStatus = loaded.lastOrNull()?.osThermalStatus ?: -1
        cachedSamples = loaded
        return loaded
    }

    private fun persistToDisk(list: List<ThermalHistorySample>) {
        runCatching {
            val arr = JSONArray()
            list.forEach { s ->
                val obj = JSONObject().apply {
                    put("t", s.timestampMs)
                    put("b", s.batteryTempC.toDouble())
                    if (s.cpuTempC != null) put("c", s.cpuTempC.toDouble())
                    put("s", s.osThermalStatus)
                    put("h", s.isThrottled)
                }
                arr.put(obj)
            }
            historyFile.writeText(arr.toString())
        }
    }

    companion object {
        const val WINDOW_24H_MS = 86_400_000L
        const val DEFAULT_INTERVAL_MS = 60_000L
        private const val MAX_SAMPLES = 1_440
        private const val HISTORY_FILE_NAME = "thermal_history_24h.json"

        fun pruneAndCap(list: MutableList<ThermalHistorySample>, nowMs: Long) {
            val cutoff = nowMs - WINDOW_24H_MS
            list.removeAll { it.timestampMs < cutoff || it.timestampMs > nowMs + 60_000L }
            list.sortBy { it.timestampMs }
            if (list.size > MAX_SAMPLES) {
                val trim = list.size - MAX_SAMPLES
                repeat(trim) { list.removeAt(0) }
            }
        }

        fun summarize24h(
            samples: List<ThermalHistorySample>,
            nowMs: Long = System.currentTimeMillis(),
            warmBatThresholdC: Float = 37f,
            overheatBatThresholdC: Float = 41f
        ): Thermal24hSummary {
            val cutoff = nowMs - WINDOW_24H_MS
            val valid = samples.filter { it.timestampMs >= cutoff }.sortedBy { it.timestampMs }
            if (valid.isEmpty()) return Thermal24hSummary()

            val batTemps = valid.map { it.batteryTempC }
            val cpuTemps = valid.mapNotNull { it.cpuTempC }

            var normalCount = 0
            var warmCount = 0
            var throttledCount = 0
            var throttleEvents = 0
            var prevThrottled = false

            valid.forEach { s ->
                val isThrottled = s.isThrottled ||
                    s.osThermalStatus >= 2 ||
                    s.batteryTempC >= overheatBatThresholdC ||
                    (s.cpuTempC != null && s.cpuTempC >= 68f)
                val isWarm = !isThrottled && (
                    s.osThermalStatus == 1 ||
                        s.batteryTempC >= warmBatThresholdC ||
                        (s.cpuTempC != null && s.cpuTempC >= 58f)
                    )
                when {
                    isThrottled -> throttledCount++
                    isWarm -> warmCount++
                    else -> normalCount++
                }
                if (isThrottled && !prevThrottled) {
                    throttleEvents++
                }
                prevThrottled = isThrottled
            }

            val total = valid.size.coerceAtLeast(1)
            val normPct = ((normalCount * 100f) / total).roundToInt().coerceIn(0, 100)
            val warmPct = ((warmCount * 100f) / total).roundToInt().coerceIn(0, 100 - normPct)
            val throtPct = (100 - normPct - warmPct).coerceIn(0, 100)

            val spanHrs = if (valid.size >= 2) {
                ((valid.last().timestampMs - valid.first().timestampMs).coerceAtLeast(0L) / 3_600_000f)
            } else 0f

            return Thermal24hSummary(
                samples = valid,
                peakBatteryTempC = batTemps.maxOrNull() ?: 0f,
                avgBatteryTempC = batTemps.average().toFloat(),
                minBatteryTempC = batTemps.minOrNull() ?: 0f,
                peakCpuTempC = cpuTemps.maxOrNull(),
                avgCpuTempC = if (cpuTemps.isNotEmpty()) cpuTemps.average().toFloat() else null,
                throttlingEventCount = throttleEvents,
                normalPercent = normPct,
                warmPercent = warmPct,
                throttledPercent = throtPct,
                spanHours = spanHrs
            )
        }
    }
}
