package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Calendar
import java.util.Locale

data class BatteryThermalHourBucket(
    val hourOfDay: Int, // 0..23
    val hourEpochKey: Long, // floor(timestampMs / 3_600_000L)
    val tempSum: Double = 0.0,
    val tempMin: Float = 0f,
    val tempMax: Float = 0f,
    val cpuTempSum: Double = 0.0,
    val cpuTempCount: Int = 0,
    val batteryPctSum: Double = 0.0,
    val healthPctSum: Double = 0.0,
    val voltageMvSum: Double = 0.0,
    val chargingCount: Int = 0,
    val sampleCount: Int = 0
) {
    val hasData: Boolean get() = sampleCount > 0
    val avgBatteryTempC: Float? get() = if (sampleCount > 0) (tempSum / sampleCount).toFloat() else null
    val avgCpuTempC: Float? get() = if (cpuTempCount > 0) (cpuTempSum / cpuTempCount).toFloat() else null
    val avgBatteryPct: Int? get() = if (sampleCount > 0) (batteryPctSum / sampleCount).toInt().coerceIn(0, 100) else null
    val avgHealthPct: Int? get() = if (sampleCount > 0) (healthPctSum / sampleCount).toInt().coerceIn(0, 100) else null
    val avgVoltageMv: Int? get() = if (sampleCount > 0) (voltageMvSum / sampleCount).toInt() else null
    val wasMostlyCharging: Boolean get() = sampleCount > 0 && chargingCount * 2 >= sampleCount
}

/**
 * Real persisted 24-hour hourly telemetry heatmap store.
 * Saves genuine sensor readings into `filesDir/battery_thermal_24h.json`.
 * Never fabricates or backfills missing hours — unrecorded hours remain `sampleCount == 0`.
 */
class BatteryThermal24hStore(private val context: Context) {

    private val lock = Any()
    private val storeFile: File
        get() = File(context.filesDir, STORE_FILE_NAME)

    @Volatile
    private var cachedBuckets: MutableMap<Long, BatteryThermalHourBucket>? = null

    @Volatile
    private var lastAutoRecordMs: Long = 0L

    fun recordIfDue(
        batteryTempC: Float,
        cpuTempC: Float?,
        batteryPct: Int,
        healthPct: Int,
        voltageMv: Int,
        isCharging: Boolean,
        minIntervalMs: Long = DEFAULT_RECORD_INTERVAL_MS,
        nowMs: Long = System.currentTimeMillis()
    ): List<BatteryThermalHourBucket>? {
        if (lastAutoRecordMs > 0L && (nowMs - lastAutoRecordMs) < minIntervalMs) {
            return null
        }
        return recordSample(
            batteryTempC = batteryTempC,
            cpuTempC = cpuTempC,
            batteryPct = batteryPct,
            healthPct = healthPct,
            voltageMv = voltageMv,
            isCharging = isCharging,
            nowMs = nowMs
        )
    }

    fun recordSample(
        batteryTempC: Float,
        cpuTempC: Float?,
        batteryPct: Int,
        healthPct: Int,
        voltageMv: Int,
        isCharging: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): List<BatteryThermalHourBucket> = synchronized(lock) {
        val map = ensureLoaded(nowMs)
        val epochHour = nowMs / HOUR_MS
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val hourOfDay = cal.get(Calendar.HOUR_OF_DAY).coerceIn(0, 23)

        val validTemp = batteryTempC.coerceIn(-20f, 95f)
        val validCpu = cpuTempC?.takeIf { !it.isNaN() && it in 0f..130f }
        val validPct = batteryPct.coerceIn(0, 100)
        val validHealth = healthPct.coerceIn(0, 100)
        val validVoltage = voltageMv.coerceIn(0, 10_000)

        val existing = map[epochHour]
        val updated = if (existing == null) {
            BatteryThermalHourBucket(
                hourOfDay = hourOfDay,
                hourEpochKey = epochHour,
                tempSum = validTemp.toDouble(),
                tempMin = validTemp,
                tempMax = validTemp,
                cpuTempSum = validCpu?.toDouble() ?: 0.0,
                cpuTempCount = if (validCpu != null) 1 else 0,
                batteryPctSum = validPct.toDouble(),
                healthPctSum = validHealth.toDouble(),
                voltageMvSum = validVoltage.toDouble(),
                chargingCount = if (isCharging) 1 else 0,
                sampleCount = 1
            )
        } else {
            existing.copy(
                tempSum = existing.tempSum + validTemp.toDouble(),
                tempMin = minOf(existing.tempMin, validTemp),
                tempMax = maxOf(existing.tempMax, validTemp),
                cpuTempSum = existing.cpuTempSum + (validCpu?.toDouble() ?: 0.0),
                cpuTempCount = existing.cpuTempCount + if (validCpu != null) 1 else 0,
                batteryPctSum = existing.batteryPctSum + validPct.toDouble(),
                healthPctSum = existing.healthPctSum + validHealth.toDouble(),
                voltageMvSum = existing.voltageMvSum + validVoltage.toDouble(),
                chargingCount = existing.chargingCount + if (isCharging) 1 else 0,
                sampleCount = existing.sampleCount + 1
            )
        }
        map[epochHour] = updated
        pruneOldBuckets(map, nowMs)
        lastAutoRecordMs = nowMs
        persistToDisk(map)
        buildOrdered24Hours(map, nowMs)
    }

    fun readLast24Hours(nowMs: Long = System.currentTimeMillis()): List<BatteryThermalHourBucket> = synchronized(lock) {
        val map = ensureLoaded(nowMs)
        val before = map.size
        pruneOldBuckets(map, nowMs)
        if (map.size != before) persistToDisk(map)
        buildOrdered24Hours(map, nowMs)
    }

    fun clearAll(): List<BatteryThermalHourBucket> = synchronized(lock) {
        cachedBuckets = mutableMapOf()
        lastAutoRecordMs = 0L
        runCatching { storeFile.delete() }
        buildOrdered24Hours(emptyMap(), System.currentTimeMillis())
    }

    private fun ensureLoaded(nowMs: Long): MutableMap<Long, BatteryThermalHourBucket> {
        cachedBuckets?.let { return it }
        val loaded = mutableMapOf<Long, BatteryThermalHourBucket>()
        runCatching {
            val file = storeFile
            if (file.exists() && file.length() > 2L) {
                val arr = JSONArray(file.readText())
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val epochKey = o.optLong("k", -1L)
                    val sampleCount = o.optInt("n", 0)
                    if (epochKey < 0L || sampleCount <= 0) continue
                    loaded[epochKey] = BatteryThermalHourBucket(
                        hourOfDay = o.optInt("h", 0).coerceIn(0, 23),
                        hourEpochKey = epochKey,
                        tempSum = o.optDouble("ts", 0.0),
                        tempMin = o.optDouble("tmin", 0.0).toFloat(),
                        tempMax = o.optDouble("tmax", 0.0).toFloat(),
                        cpuTempSum = o.optDouble("cs", 0.0),
                        cpuTempCount = o.optInt("cn", 0),
                        batteryPctSum = o.optDouble("ps", 0.0),
                        healthPctSum = o.optDouble("hs", 0.0),
                        voltageMvSum = o.optDouble("vs", 0.0),
                        chargingCount = o.optInt("ch", 0),
                        sampleCount = sampleCount
                    )
                }
            }
        }
        pruneOldBuckets(loaded, nowMs)
        cachedBuckets = loaded
        return loaded
    }

    private fun persistToDisk(map: Map<Long, BatteryThermalHourBucket>) {
        runCatching {
            val arr = JSONArray()
            map.values.sortedBy { it.hourEpochKey }.forEach { b ->
                val o = JSONObject().apply {
                    put("k", b.hourEpochKey)
                    put("h", b.hourOfDay)
                    put("ts", b.tempSum)
                    put("tmin", b.tempMin.toDouble())
                    put("tmax", b.tempMax.toDouble())
                    put("cs", b.cpuTempSum)
                    put("cn", b.cpuTempCount)
                    put("ps", b.batteryPctSum)
                    put("hs", b.healthPctSum)
                    put("vs", b.voltageMvSum)
                    put("ch", b.chargingCount)
                    put("n", b.sampleCount)
                }
                arr.put(o)
            }
            storeFile.writeText(arr.toString())
        }
    }

    companion object {
        const val HOUR_MS = 3_600_000L
        const val DEFAULT_RECORD_INTERVAL_MS = 60_000L
        private const val STORE_FILE_NAME = "battery_thermal_24h.json"

        private fun pruneOldBuckets(map: MutableMap<Long, BatteryThermalHourBucket>, nowMs: Long) {
            val currentHour = nowMs / HOUR_MS
            val minKeepHour = currentHour - 23L
            val maxKeepHour = currentHour + 1L
            map.entries.removeAll { it.key < minKeepHour || it.key > maxKeepHour }
        }

        /**
         * Returns a fixed-size 24-slot list ordered chronologically from oldest hour (23h ago)
         * to current hour (index 23). Slots without recorded samples keep `sampleCount == 0`.
         */
        fun buildOrdered24Hours(
            buckets: Map<Long, BatteryThermalHourBucket>,
            nowMs: Long
        ): List<BatteryThermalHourBucket> {
            val currentHourEpoch = nowMs / HOUR_MS
            val result = ArrayList<BatteryThermalHourBucket>(24)
            for (offset in 23 downTo 0) {
                val epochKey = currentHourEpoch - offset
                val existing = buckets[epochKey]
                if (existing != null) {
                    result.add(existing)
                } else {
                    val cal = Calendar.getInstance().apply { timeInMillis = epochKey * HOUR_MS }
                    result.add(
                        BatteryThermalHourBucket(
                            hourOfDay = cal.get(Calendar.HOUR_OF_DAY).coerceIn(0, 23),
                            hourEpochKey = epochKey
                        )
                    )
                }
            }
            return result
        }

        fun formatHourLabel(hourOfDay: Int): String = String.format(Locale.US, "%02d", hourOfDay.coerceIn(0, 23))
    }
}
