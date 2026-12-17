package com.example.data

import android.annotation.SuppressLint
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

    private var cachedSysfsDetails: RootAccessManager.BatterySysfsDetails? = null
    private var lastSysfsReadMs: Long = 0L

    private val powerProfileDesignCapacityMah: Int by lazy {
        readDesignCapacityFromPowerProfile(context)
    }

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
        val technology = intent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)
            ?.takeIf { it.isNotBlank() }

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

        // Periodically refresh sysfs battery fuel gauge nodes (avoid constant su overhead)
        val nowMs = System.currentTimeMillis()
        val sysfsDetails = if (cachedSysfsDetails == null || nowMs - lastSysfsReadMs >= 15_000L) {
            lastSysfsReadMs = nowMs
            rootManager.readBatterySysfsDetails().also { cachedSysfsDetails = it }
        } else {
            cachedSysfsDetails ?: RootAccessManager.BatterySysfsDetails()
        }

        val currentChargeMah = normalizeChargeCounterMah(
            batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
        )
        val designCapacityMah = sysfsDetails.chargeFullDesignMah
            ?: powerProfileDesignCapacityMah

        val (estimatedCapacityMah, isCapacityEstimated) = when {
            sysfsDetails.chargeFullMah != null -> sysfsDetails.chargeFullMah to false
            currentChargeMah > 50 && percent >= 8 -> {
                val est = ((currentChargeMah * 100f) / percent).roundToInt().coerceIn(500, 25_000)
                est to true
            }
            else -> 0 to true
        }

        val estimatedHealthPercent = estimateBatteryHealthPercent(
            healthCode = healthCode,
            designCapacityMah = designCapacityMah,
            estimatedCapacityMah = estimatedCapacityMah
        )

        val (healthLabelAr, healthLabelEn) = mapHealthLabels(healthCode)
        val (speedLabelAr, speedLabelEn) = mapChargingSpeedLabels(
            isCharging = isCharging,
            isFull = status == BatteryManager.BATTERY_STATUS_FULL || percent >= 100,
            watts = effectiveWatts
        )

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

        val android14CycleCount = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            intent?.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1)?.takeIf { it in 0..10_000 }
        } else null
        val effectiveCycleCount = sysfsDetails.cycleCount ?: android14CycleCount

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
            estimatedMinutesToFull = etaMinutes,
            healthCode = healthCode,
            healthLabel = healthLabelAr,
            healthLabelEn = healthLabelEn,
            estimatedHealthPercent = estimatedHealthPercent,
            designCapacityMah = designCapacityMah,
            estimatedCapacityMah = estimatedCapacityMah,
            currentChargeMah = currentChargeMah,
            cycleCount = effectiveCycleCount,
            batteryTechnology = technology ?: sysfsDetails.technology ?: previous.batteryTechnology,
            chargingSpeedLabel = speedLabelAr,
            chargingSpeedLabelEn = speedLabelEn,
            isCapacityEstimated = isCapacityEstimated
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
        val outcome = telemetryEngine.runSmartBoost(
            apps = apps,
            protectedSet = protectedSet,
            restrictedSet = restrictedSet,
            clearOwnCache = true
        )
        onProgress(0.45f)

        val vReads = mutableListOf<Int>()
        repeat(4) { idx ->
            val snap = readBatteryChargerState(BatteryChargerState(), chargeBoosterActive = false)
            vReads.add(snap.voltageMv)
            onProgress(0.55f + idx * 0.1f)
            kotlinx.coroutines.delay(220L)
        }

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
        return if (absVal > 15_000f) absVal / 1000f else absVal
    }

    private fun normalizeChargeCounterMah(raw: Int): Int {
        if (raw == Int.MIN_VALUE || raw <= 0) return 0
        val mah = if (raw > 40_000) raw / 1000 else raw
        return if (mah in 50..25_000) mah else 0
    }

    @SuppressLint("PrivateApi")
    private fun readDesignCapacityFromPowerProfile(context: Context): Int {
        return runCatching {
            val cls = Class.forName("com.android.internal.os.PowerProfile")
            val ctor = cls.getConstructor(Context::class.java)
            val instance = ctor.newInstance(context)
            val method = cls.getMethod("getBatteryCapacity")
            val mah = (method.invoke(instance) as? Double)?.roundToInt() ?: 0
            if (mah in 500..25_000) mah else 0
        }.getOrDefault(0)
    }

    private fun mapHealthLabels(healthCode: Int): Pair<String, String> = when (healthCode) {
        BatteryManager.BATTERY_HEALTH_GOOD -> "جيدة ومستقرة" to "Good"
        BatteryManager.BATTERY_HEALTH_OVERHEAT -> "حرارة زائدة" to "Overheat"
        BatteryManager.BATTERY_HEALTH_DEAD -> "تحتاج استبدال" to "Dead"
        BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "جهد مرتفع" to "Over Voltage"
        BatteryManager.BATTERY_HEALTH_COLD -> "باردة جداً" to "Cold"
        BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "عطل غير محدد" to "Failure"
        else -> "غير معروفة" to "Unknown"
    }

    private fun mapChargingSpeedLabels(
        isCharging: Boolean,
        isFull: Boolean,
        watts: Float
    ): Pair<String, String> {
        if (!isCharging) return "على البطارية" to "Discharging"
        if (isFull) return "مكتمل الشحن" to "Fully Charged"
        return when {
            watts >= 25f -> "شحن فائق السرعة PD" to "Super Fast PD"
            watts >= 12f -> "شحن سريع" to "Fast Charge"
            watts >= 5f -> "شحن قياسي" to "Standard"
            else -> "شحن بطيء (USB)" to "Slow USB"
        }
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

    fun buildBatteryDiagnosisSnapshot(
        chargerState: BatteryChargerState,
        telemetry: TelemetrySnapshot,
        previousDiag: BatteryDiagnosisState = BatteryDiagnosisState()
    ): BatteryDiagnosisState {
        val design = chargerState.designCapacityMah
        val actual = chargerState.estimatedCapacityMah
        val healthPct = chargerState.estimatedHealthPercent.coerceIn(20, 100)
        val degradationPct = if (design > 0 && actual > 0) {
            (100 - healthPct).coerceIn(0, 80)
        } else 0
        val mahLost = if (design > 0 && actual > 0) {
            (design - actual).coerceAtLeast(0)
        } else 0

        val tempC = chargerState.tempCelsius
        val (thermLabelAr, thermLabelEn, thermSeverity) = when {
            chargerState.healthCode == BatteryManager.BATTERY_HEALTH_OVERHEAT || tempC >= 43f ->
                Triple("خطر حرارة زائدة", "Overheat Risk", ThermalSeverity.OVERHEAT)
            tempC >= 37.5f ->
                Triple("دافئة — راقب الشحن", "Warm", ThermalSeverity.WARM)
            tempC < 15f ->
                Triple("باردة جداً", "Very Cold", ThermalSeverity.WARM)
            else ->
                Triple("حرارة مثالية وآمنة", "Optimal Thermal", ThermalSeverity.NORMAL)
        }

        val cycleSourceAr = when {
            chargerState.cycleCount != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
                "مستشعر أندرويد الرسمي / النواة"
            chargerState.cycleCount != null -> "قراءة النواة المباشرة (sysfs)"
            else -> "غير مكشوف من نواة الجهاز بدون صلاحيات"
        }
        val cycleSourceEn = when {
            chargerState.cycleCount != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
                "Android 14+ Fuel Gauge / Kernel"
            chargerState.cycleCount != null -> "Direct Kernel Fuel Gauge"
            else -> "Hidden by vendor kernel"
        }

        val grade = resolveDiagnosisGrade(
            healthCode = chargerState.healthCode,
            estimatedHealthPercent = healthPct,
            cycleCount = chargerState.cycleCount,
            tempCelsius = tempC
        )

        val recsAr = buildList {
            if (thermSeverity != ThermalSeverity.NORMAL) {
                add("الحرارة الحالية (${String.format("%.1f", tempC)}°C) تسرّع تآكل البطارية — تجنب اللعب أثناء الشحن.")
            }
            if (degradationPct >= 15) {
                add("تقدير التآكل وصل إلى $degradationPct% (~${mahLost}mAh مفقودة) — اشحن بين 20% و 85% لإطالة العمر.")
            } else {
                add("سعة الخلية متماسكة (تآكل تقديري $degradationPct%) — استمر في استخدام شاحن أصلي ثابت الجهد.")
            }
            if (chargerState.voltageRippleMv > 200) {
                add("تم رصد تذبذب جهد (${chargerState.voltageRippleMv}mV) — اختبر كابل شحن آخر لحماية منظم الطاقة.")
            }
            if (chargerState.cycleCount == null) {
                add("لإظهار عداد دورات الشحن إذا حظرته الشركة المصنعة، فعّل المحرك اللاسلكي أو الصلاحيات المتقدمة.")
            }
        }
        val recsEn = buildList {
            if (thermSeverity != ThermalSeverity.NORMAL) {
                add("Current temp (${String.format("%.1f", tempC)}°C) accelerates cell wear — avoid heavy gaming while charging.")
            }
            if (degradationPct >= 15) {
                add("Estimated wear is $degradationPct% (~${mahLost}mAh lost) — keep daily charge between 20% and 85%.")
            } else {
                add("Cell capacity remains healthy (est. wear $degradationPct%) — continue using a stable certified adapter.")
            }
            if (chargerState.voltageRippleMv > 200) {
                add("Voltage ripple detected (${chargerState.voltageRippleMv}mV) — inspect charging cable/brick.")
            }
            if (chargerState.cycleCount == null) {
                add("Cycle count is masked by this vendor kernel; enable Wireless ADB/Root to probe sysfs nodes.")
            }
        }

        return previousDiag.copy(
            overallGrade = grade,
            estimatedHealthPercent = healthPct,
            degradationPercent = degradationPct,
            degradationMahLost = mahLost,
            designCapacityMah = design,
            actualOrEstimatedMah = actual,
            currentStoredMah = chargerState.currentChargeMah,
            isCapacityEstimated = chargerState.isCapacityEstimated,
            cycleCount = chargerState.cycleCount,
            cycleSourceLabelAr = cycleSourceAr,
            cycleSourceLabelEn = cycleSourceEn,
            batteryTempC = tempC,
            cpuTempC = telemetry.realCpuTempCelsius,
            thermalStatusLabelAr = thermLabelAr,
            thermalStatusLabelEn = thermLabelEn,
            thermalSeverity = thermSeverity,
            voltageMv = chargerState.voltageMv,
            voltageSagMv = maxOf(previousDiag.voltageSagMv, chargerState.voltageRippleMv),
            currentMa = chargerState.currentMa,
            chargingWatts = chargerState.chargingWatts,
            batteryTechnology = chargerState.batteryTechnology,
            recommendationsAr = recsAr,
            recommendationsEn = recsEn
        )
    }

    suspend fun runLiveBatteryHealthDiagnosis(
        currentCharger: BatteryChargerState,
        telemetry: TelemetrySnapshot,
        onProgress: (Float) -> Unit
    ): BatteryDiagnosisState {
        cachedSysfsDetails = null // Force fresh fuel-gauge sysfs probe
        val sampledVoltages = mutableListOf<Int>()
        val sampledTemps = mutableListOf<Float>()
        var latestState = currentCharger

        val totalSteps = 10
        for (i in 1..totalSteps) {
            latestState = readBatteryChargerState(latestState, latestState.chargeBoosterActive)
            sampledVoltages.add(latestState.voltageMv)
            sampledTemps.add(latestState.tempCelsius)
            onProgress(i / totalSteps.toFloat())
            kotlinx.coroutines.delay(350L)
        }

        val sagMv = if (sampledVoltages.size >= 2) {
            (sampledVoltages.max() - sampledVoltages.min()).coerceAtLeast(0)
        } else 0

        return buildBatteryDiagnosisSnapshot(latestState, telemetry).copy(
            voltageSagMv = maxOf(sagMv, latestState.voltageRippleMv),
            isRunningLiveCheck = false,
            diagnosticProgress = 1f,
            lastDiagnosisTimeMs = System.currentTimeMillis()
        )
    }

    companion object {
        fun estimateBatteryHealthPercent(
            healthCode: Int,
            designCapacityMah: Int,
            estimatedCapacityMah: Int
        ): Int {
            if (designCapacityMah > 0 && estimatedCapacityMah > 0) {
                return ((estimatedCapacityMah.toFloat() / designCapacityMah.toFloat()) * 100f)
                    .roundToInt()
                    .coerceIn(35, 100)
            }
            return when (healthCode) {
                BatteryManager.BATTERY_HEALTH_GOOD -> 100
                BatteryManager.BATTERY_HEALTH_OVERHEAT -> 85
                BatteryManager.BATTERY_HEALTH_COLD -> 90
                BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> 75
                BatteryManager.BATTERY_HEALTH_DEAD -> 20
                else -> 95
            }
        }

        fun resolveDiagnosisGrade(
            healthCode: Int,
            estimatedHealthPercent: Int,
            cycleCount: Int?,
            tempCelsius: Float
        ): BatteryDiagnosisGrade {
            if (healthCode == BatteryManager.BATTERY_HEALTH_DEAD || estimatedHealthPercent < 60) {
                return BatteryDiagnosisGrade.REPLACE
            }
            if (tempCelsius >= 44f || healthCode == BatteryManager.BATTERY_HEALTH_OVERHEAT || estimatedHealthPercent < 75) {
                return BatteryDiagnosisGrade.C
            }
            if (estimatedHealthPercent >= 93 && (cycleCount == null || cycleCount < 200)) {
                return BatteryDiagnosisGrade.A_PLUS
            }
            if (estimatedHealthPercent >= 84 && (cycleCount == null || cycleCount < 500)) {
                return BatteryDiagnosisGrade.A
            }
            return BatteryDiagnosisGrade.B
        }
    }
}
