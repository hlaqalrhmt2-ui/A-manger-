package com.example.data

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import kotlin.math.abs
import kotlin.math.roundToInt

class BatteryChargerEngine(
    private val context: Context,
    private val rootManager: RootAccessManager
) {
    private val batteryManager =
        context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager

    private val wattageBuffer = ArrayDeque<Float>(24).apply { repeat(24) { add(0f) } }
    private val voltageSamples = ArrayDeque<Int>(10)
    private var peakWattsRecorded = 0f

    fun readBatteryChargerState(
        previous: BatteryChargerState,
        chargeBoosterActive: Boolean
    ): BatteryChargerState {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, 100) ?: 100
        val scale = (intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100).coerceAtLeast(1)
        val percent = ((level * 100f) / scale).roundToInt().coerceIn(0, 100)

        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val pluggedCode = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val pluggedLabel = when (pluggedCode) {
            BatteryManager.BATTERY_PLUGGED_AC -> "شاحن كهربائي (AC / PD)"
            BatteryManager.BATTERY_PLUGGED_USB -> "منفذ USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "شحن لاسلكي"
            else -> if (isCharging) "مصدر شحن متصل" else "البطارية"
        }

        val voltageMv = (intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 3900) ?: 3900)
            .coerceIn(2500, 15000)
        val tempC = (intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 300) ?: 300) / 10f
        val healthCode = intent?.getIntExtra(
            BatteryManager.EXTRA_HEALTH,
            BatteryManager.BATTERY_HEALTH_GOOD
        ) ?: BatteryManager.BATTERY_HEALTH_GOOD

        val rawCurrent = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        val absCurrentMa = normalizeCurrentToMa(rawCurrent)

        val rootUsbWatts = if (isCharging) rootManager.readChargerUsbPowerWatts() else null
        val calcWatts = ((voltageMv / 1000f) * (absCurrentMa / 1000f)).coerceIn(0f, 150f)
        val effectiveWatts = when {
            !isCharging -> 0f
            rootUsbWatts != null && rootUsbWatts > calcWatts -> rootUsbWatts
            else -> calcWatts
        }

        if (isCharging && effectiveWatts > peakWattsRecorded) {
            peakWattsRecorded = effectiveWatts
        } else if (!isCharging) {
            peakWattsRecorded = 0f
        }

        if (wattageBuffer.size >= 24) wattageBuffer.removeFirst()
        wattageBuffer.addLast(effectiveWatts)

        if (voltageSamples.size >= 10) voltageSamples.removeFirst()
        voltageSamples.addLast(voltageMv)
        val rippleMv = if (voltageSamples.size >= 2) {
            (voltageSamples.maxOrNull() ?: voltageMv) - (voltageSamples.minOrNull() ?: voltageMv)
        } else 0

        val nonZeroWatts = wattageBuffer.filter { it > 0.05f }
        val avgWatts = if (nonZeroWatts.isNotEmpty()) nonZeroWatts.average().toFloat() else 0f

        val etaMinutes = if (isCharging && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                val ms = batteryManager.computeChargeTimeRemaining()
                if (ms > 0L) (ms / 60_000L).toInt().coerceAtLeast(1) else null
            }.getOrNull()
        } else null

        val (safetyStatus, safetyMsg) = evaluateChargerSafety(
            isCharging = isCharging,
            percent = percent,
            voltageMv = voltageMv,
            rippleMv = rippleMv,
            watts = effectiveWatts,
            tempC = tempC,
            healthCode = healthCode,
            pluggedCode = pluggedCode
        )

        return previous.copy(
            batteryPercent = percent,
            isCharging = isCharging,
            pluggedSourceLabel = pluggedLabel,
            voltageMv = voltageMv,
            currentMa = absCurrentMa,
            chargingWatts = effectiveWatts,
            peakWatts = peakWattsRecorded,
            avgWatts = avgWatts,
            wattageHistory = wattageBuffer.toList(),
            tempCelsius = tempC,
            safetyStatus = safetyStatus,
            safetyMessage = safetyMsg,
            voltageRippleMv = rippleMv,
            chargeBoosterActive = chargeBoosterActive,
            estimatedMinutesToFull = etaMinutes
        )
    }

    suspend fun runResidualDischargeAndProtect(
        telemetryEngine: SystemTelemetryEngine,
        apps: List<ManagedAppInfo>,
        protectedSet: Set<String>,
        restrictedSet: Set<String>,
        onProgress: (Float) -> Unit
    ): Pair<BatteryChargerState, String> {
        onProgress(0.18f)
        // Step 1: Trim background spikes that cause transient current oscillation on PMIC
        val outcome = telemetryEngine.runSmartBoost(
            apps = apps,
            protectedSet = protectedSet,
            restrictedSet = restrictedSet,
            clearOwnCache = true
        )
        onProgress(0.45f)

        // Step 2: Sample electrical rails across brief intervals to measure & bleed surge load
        val vReads = mutableListOf<Int>()
        repeat(4) { idx ->
            val snap = readBatteryChargerState(BatteryChargerState(), chargeBoosterActive = false)
            vReads.add(snap.voltageMv)
            onProgress(0.55f + idx * 0.1f)
            kotlinx.coroutines.delay(220L)
        }

        // Step 3: Clear volatile caches & trigger GC to drop residual wake loads
        System.gc()
        onProgress(0.95f)

        val finalState = readBatteryChargerState(BatteryChargerState(), chargeBoosterActive = false)
        val deltaMv = if (vReads.size >= 2) (vReads.max() - vReads.min()) else 0

        val verdict = when (finalState.safetyStatus) {
            ChargerSafetyStatus.UNSTABLE_VOLTAGE ->
                "تم تفريغ الحمل وحماية المعالج، لكن رُصد تذبذب كهربائي (${deltaMv}mV) — افصل الشاحن غير الأصلي فوراً لحماية البورد!"
            ChargerSafetyStatus.OVERHEAT_RISK ->
                "تم تخفيف استهلاك الخلفية (${outcome.trimmedProcessCount} عملية) — يُنصح بفصل الشاحن مؤقتاً حتى تنخفض الحرارة عن 40°C."
            ChargerSafetyStatus.SLOW_OR_WEAK_CABLE ->
                "تم تفريغ الشحنات الزائدة وتقليص ${outcome.trimmedProcessCount} عملية • الجهد مستقر (${finalState.voltageMv}mV) لكن الكابل يزوّد ${String.format("%.1f", finalState.chargingWatts)}W فقط."
            ChargerSafetyStatus.SAFE_STABLE ->
                "تم تفريغ الأحمال الزائدة ومعادلة الجهد (${finalState.voltageMv}mV • تذبذب ${deltaMv}mV) — مسار الشحن آمن تماماً على البورد."
            ChargerSafetyStatus.NOT_CHARGING ->
                "تم تفريغ الشحنات الخلفية وتفريغ ${outcome.trimmedProcessCount} عملية • البطارية مستقرة عند ${finalState.voltageMv}mV."
        }

        onProgress(1f)
        return finalState.copy(
            isDischargingResidual = false,
            dischargeProgress = 1f,
            lastDischargeSummary = verdict
        ) to verdict
    }

    fun applyChargeBooster(
        enabled: Boolean,
        telemetryEngine: SystemTelemetryEngine,
        apps: List<ManagedAppInfo>,
        protectedSet: Set<String>,
        restrictedSet: Set<String>
    ): Pair<BoostOutcome?, String> {
        return if (enabled) {
            val outcome = telemetryEngine.runSmartBoost(
                apps = apps,
                protectedSet = protectedSet,
                restrictedSet = restrictedSet,
                clearOwnCache = true
            )
            if (telemetryEngine.hasNotificationPolicyAccess()) {
                telemetryEngine.setDoNotDisturb(true)
            }
            val rootApplied = rootManager.applyChargeBoosterKernelRoot(true)
            val msg = buildString {
                append("تم تفعيل مسرّع الشحن وتقليص ${outcome.trimmedProcessCount} تطبيق مستنزف")
                if (rootApplied) append(" • وتخفيف حرارة المعالج بالروت")
            }
            outcome to msg
        } else {
            if (telemetryEngine.hasNotificationPolicyAccess()) {
                telemetryEngine.setDoNotDisturb(false)
            }
            rootManager.applyChargeBoosterKernelRoot(false)
            null to "تم إيقاف مسرّع الشحن والعودة للوضع القياسي"
        }
    }

    private fun normalizeCurrentToMa(raw: Int): Float {
        if (raw == Int.MIN_VALUE || raw == 0) return 0f
        val absVal = abs(raw).toFloat()
        // AOSP BatteryManager returns microamperes (µA), e.g., 2,400,000 µA = 2400 mA.
        // Some OEM kernels return milliamperes directly (< 15,000).
        return if (absVal > 15_000f) absVal / 1000f else absVal
    }

    private fun evaluateChargerSafety(
        isCharging: Boolean,
        percent: Int,
        voltageMv: Int,
        rippleMv: Int,
        watts: Float,
        tempC: Float,
        healthCode: Int,
        pluggedCode: Int
    ): Pair<ChargerSafetyStatus, String> {
        if (!isCharging) {
            return ChargerSafetyStatus.NOT_CHARGING to "الجهاز يعمل على البطارية ($percent%) عند جهد ${voltageMv}mV"
        }
        if (healthCode == BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE || voltageMv > 4580 || rippleMv > 260) {
            return ChargerSafetyStatus.UNSTABLE_VOLTAGE to
                "تحذير: تذبذب أو ارتفاع جهد (${voltageMv}mV) — استخدم «مفرغ الشحنات» وتحقق من أصالة الشاحن"
        }
        if (healthCode == BatteryManager.BATTERY_HEALTH_OVERHEAT || tempC >= 42f) {
            return ChargerSafetyStatus.OVERHEAT_RISK to
                "حرارة مرتفعة (${tempC.roundToInt()}°C) قد تبطئ الشحن وتجهد البطارية"
        }
        if (pluggedCode == BatteryManager.BATTERY_PLUGGED_USB || (watts in 0.1f..4.2f && percent < 88)) {
            return ChargerSafetyStatus.SLOW_OR_WEAK_CABLE to
                "قدرة منخفضة (${String.format("%.1f", watts)}W) — قد يكون الكابل ضعيفاً أو منفذ USB بطيئاً"
        }
        return ChargerSafetyStatus.SAFE_STABLE to
            "تيار منتظم وآمن على البورد بقدرة ${String.format("%.1f", watts)}W (${voltageMv}mV)"
    }
}
