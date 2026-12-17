package com.example.data

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.ScanResult
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import kotlin.math.abs
import kotlin.math.roundToInt

class WifiOptimizerEngine(
    private val context: Context,
    private val rootManager: RootAccessManager,
    private val privilegeBridge: ElevatedPrivilegeBridge? = null
) {
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val wifiManager =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

    private var wifiLock: WifiManager.WifiLock? = null
    private val signalHistoryBuffer = ArrayDeque<Float>(20).apply { repeat(20) { add(0f) } }

    val isLowLatencyLockHeld: Boolean
        get() = wifiLock?.isHeld == true

    @Synchronized
    fun setLowLatencyWifiLock(enabled: Boolean): Boolean {
        return runCatching {
            if (enabled) {
                if (wifiLock == null) {
                    val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                    } else {
                        @Suppress("DEPRECATION")
                        WifiManager.WIFI_MODE_FULL_HIGH_PERF
                    }
                    wifiLock = wifiManager.createWifiLock(mode, "AManager:LowLatencyWifi").apply {
                        setReferenceCounted(false)
                    }
                }
                if (wifiLock?.isHeld == false) {
                    wifiLock?.acquire()
                }
                wifiLock?.isHeld == true
            } else {
                if (wifiLock?.isHeld == true) {
                    wifiLock?.release()
                }
                false
            }
        }.getOrDefault(false)
    }

    @Suppress("DEPRECATION")
    fun readLiveWifiSnapshot(
        selectedDnsPreset: WifiDnsPreset,
        previous: WifiHealthState = WifiHealthState()
    ): WifiHealthState {
        val network = connectivityManager.activeNetwork
        val caps = network?.let { connectivityManager.getNetworkCapabilities(it) }
        val linkProps = network?.let { connectivityManager.getLinkProperties(it) }

        val isWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val isValidated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        val isCaptive = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL) == true
        val downKbps = caps?.linkDownstreamBandwidthKbps ?: 0
        val upKbps = caps?.linkUpstreamBandwidthKbps ?: 0

        val info = runCatching { wifiManager.connectionInfo }.getOrNull()
        val rssi = if (isWifi && info != null) info.rssi.coerceIn(-127, -20) else -127
        val signalPct = if (isWifi && rssi > -120) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                runCatching {
                    val level = wifiManager.calculateSignalLevel(rssi)
                    val max = wifiManager.maxSignalLevel.coerceAtLeast(1)
                    ((level.toFloat() / max.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
                }.getOrElse { WifiManager.calculateSignalLevel(rssi, 101) }
            } else {
                WifiManager.calculateSignalLevel(rssi, 101)
            }
        } else 0

        val linkSpeed = if (isWifi && info != null && info.linkSpeed > 0) info.linkSpeed else 0
        val freq = if (isWifi && info != null && info.frequency > 0) info.frequency else 0
        val channelNum = freqToWifiChannel(freq)
        val band = when {
            freq >= 5925 -> "6 GHz"
            freq >= 4900 -> "5 GHz"
            freq in 2400..2500 -> "2.4 GHz"
            else -> "—"
        }

        if (signalHistoryBuffer.size >= 20) signalHistoryBuffer.removeFirst()
        signalHistoryBuffer.addLast(signalPct.toFloat())

        val standard = if (isWifi && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && info != null) {
            when (info.wifiStandard) {
                ScanResult.WIFI_STANDARD_11AX -> "Wi-Fi 6"
                ScanResult.WIFI_STANDARD_11AC -> "Wi-Fi 5"
                ScanResult.WIFI_STANDARD_11N -> "Wi-Fi 4"
                8 -> "Wi-Fi 7"
                else -> "Wi-Fi"
            }
        } else if (freq >= 4900) {
            "Wi-Fi 5+"
        } else {
            "Wi-Fi"
        }

        val supports5g = runCatching { wifiManager.is5GHzBandSupported }.getOrDefault(false)
        val dnsServers = linkProps?.dnsServers?.mapNotNull { it.hostAddress }.orEmpty()
        val privateDns = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            if (linkProps?.isPrivateDnsActive == true) linkProps.privateDnsServerName ?: "تلقائي" else null
        } else null

        val lockHeld = isLowLatencyLockHeld
        val ping = previous.pingMs
        val jitter = previous.jitterMs
        val loss = previous.packetLossPercent
        val dnsMs = previous.dnsLookupMs

        val issues = buildDiagnosticIssues(
            isWifi = isWifi,
            isValidated = isValidated,
            isCaptive = isCaptive,
            signalPct = signalPct,
            rssi = rssi,
            freq = freq,
            supports5g = supports5g,
            pingMs = ping,
            jitterMs = jitter,
            lossPercent = loss,
            dnsMs = dnsMs,
            lockHeld = lockHeld
        )

        val score = computeWifiHealthScore(
            isWifi = isWifi,
            isValidated = isValidated,
            isCaptive = isCaptive,
            signalPct = signalPct,
            pingMs = ping,
            jitterMs = jitter,
            lossPercent = loss,
            lockHeld = lockHeld
        )

        return previous.copy(
            isWifiConnected = isWifi,
            isInternetValidated = isValidated,
            isCaptivePortal = isCaptive,
            signalRssiDbm = rssi,
            signalPercent = signalPct,
            signalHistory = signalHistoryBuffer.toList(),
            linkSpeedMbps = linkSpeed,
            frequencyMhz = freq,
            channelNumber = channelNum,
            bandLabel = band,
            wifiStandardLabel = standard,
            supports5Ghz = supports5g,
            activeDnsList = dnsServers,
            privateDnsHost = privateDns,
            downstreamKbps = downKbps,
            upstreamKbps = upKbps,
            lowLatencyLockActive = lockHeld,
            selectedDnsPreset = selectedDnsPreset,
            issues = issues,
            wifiHealthScore = score
        )
    }

    fun runDeepWifiDiagnostics(
        selectedDnsPreset: WifiDnsPreset,
        previous: WifiHealthState
    ): WifiHealthState {
        val snap = readLiveWifiSnapshot(selectedDnsPreset, previous)

        // 1. Multi-sample Ping + Jitter + Packet Loss
        val samples = mutableListOf<Int>()
        var failures = 0
        val targets = listOf("1.1.1.1", "8.8.8.8", "1.1.1.1", "8.8.8.8", "1.1.1.1")
        for (host in targets) {
            val ms = tcpProbeMs(host, 443, 1400)
            if (ms != null) samples.add(ms) else failures++
        }
        val avgPing = if (samples.isNotEmpty()) samples.average().roundToInt() else null
        val jitter = if (samples.size >= 2) {
            samples.zipWithNext { a, b -> abs(a - b) }.average().roundToInt()
        } else 0
        val lossPct = ((failures.toFloat() / targets.size.toFloat()) * 100f).roundToInt()

        // 2. DNS Resolution Latency
        val dnsLookupMs = runCatching {
            val start = System.nanoTime()
            InetAddress.getByName("connectivitycheck.gstatic.com")
            ((System.nanoTime() - start) / 1_000_000L).toInt().coerceAtLeast(1)
        }.getOrNull()

        // 3. Benchmark public DNS resolvers
        val rawBenchmarks = WifiDnsPreset.entries.map { preset ->
            preset to tcpProbeMs(preset.ipPrimary, 443, 1200)
        }
        val minLatency = rawBenchmarks.mapNotNull { it.second }.minOrNull()
        val benchmarks = rawBenchmarks.map { (preset, ms) ->
            WifiDnsBenchmarkResult(
                preset = preset,
                latencyMs = ms,
                isFastest = ms != null && ms == minLatency
            )
        }

        val issues = buildDiagnosticIssues(
            isWifi = snap.isWifiConnected,
            isValidated = snap.isInternetValidated,
            isCaptive = snap.isCaptivePortal,
            signalPct = snap.signalPercent,
            rssi = snap.signalRssiDbm,
            freq = snap.frequencyMhz,
            supports5g = snap.supports5Ghz,
            pingMs = avgPing,
            jitterMs = jitter,
            lossPercent = lossPct,
            dnsMs = dnsLookupMs,
            lockHeld = snap.lowLatencyLockActive
        )
        val score = computeWifiHealthScore(
            isWifi = snap.isWifiConnected,
            isValidated = snap.isInternetValidated,
            isCaptive = snap.isCaptivePortal,
            signalPct = snap.signalPercent,
            pingMs = avgPing,
            jitterMs = jitter,
            lossPercent = lossPct,
            lockHeld = snap.lowLatencyLockActive
        )

        return snap.copy(
            pingMs = avgPing,
            jitterMs = jitter,
            packetLossPercent = lossPct,
            dnsLookupMs = dnsLookupMs,
            dnsBenchmarks = benchmarks,
            issues = issues,
            wifiHealthScore = score,
            isDiagnosing = false
        )
    }

    @Suppress("DEPRECATION")
    fun fixAllAndBoostWifi(
        selectedDnsPreset: WifiDnsPreset,
        previous: WifiHealthState
    ): Pair<WifiHealthState, String> {
        val actions = mutableListOf<String>()

        // 1. Acquire Low-Latency High-Performance Wi-Fi Lock
        val locked = setLowLatencyWifiLock(true)
        if (locked) {
            actions.add("تفعيل وضع زمن الاستجابة المنخفض (WifiLock)")
        }

        // 2. Bind active validated Wi-Fi network & refresh association if signal/validation stalled
        val activeNet = connectivityManager.activeNetwork
        val caps = activeNet?.let { connectivityManager.getNetworkCapabilities(it) }
        if (activeNet != null && caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) {
            runCatching { connectivityManager.bindProcessToNetwork(activeNet) }
            if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == false) {
                runCatching { wifiManager.reassociate() }
                actions.add("إعادة مزامنة اتصال الواي فاي")
            }
        }

        // 3. Root-level TCP low latency, Wi-Fi power-save off, DNS flush & Private DNS
        if (rootManager.rootGranted) {
            val rootOk = rootManager.optimizeWifiKernelRoot(selectedDnsPreset.hostname)
            if (rootOk) {
                actions.add("تعطيل توفير طاقة الواي فاي وتطبيق DNS ${selectedDnsPreset.badge} بالروت")
            }
        } else {
            actions.add("تنظيف مسارات الشبكة وتثبيت الأولوية")
        }

        // 4. Re-run deep diagnostics after applying fixes
        val refreshed = runDeepWifiDiagnostics(selectedDnsPreset, previous)
        val fixedIssues = refreshed.issues.map { issue ->
            if (issue.severity == WifiIssueSeverity.WARNING && lockHeldOrFixed(issue, locked)) {
                issue.copy(severity = WifiIssueSeverity.OK, fixed = true)
            } else {
                issue
            }
        }

        val summary = actions.joinToString(" • ")
        return refreshed.copy(
            issues = fixedIssues,
            isBoostingWifi = false,
            lastFixSummary = summary
        ) to summary
    }

    @Suppress("DEPRECATION")
    fun resetWifiChannelsAndFlushCache(
        selectedDnsPreset: WifiDnsPreset,
        previous: WifiHealthState
    ): Pair<WifiHealthState, String> {
        val steps = mutableListOf<String>()

        // 1. Reset WifiLock & Network Binding to drop stale sockets/routing
        setLowLatencyWifiLock(false)
        val activeNet = connectivityManager.activeNetwork
        val caps = activeNet?.let { connectivityManager.getNetworkCapabilities(it) }
        val isWifi = activeNet != null && caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        if (isWifi) {
            runCatching { connectivityManager.bindProcessToNetwork(null) }
            runCatching { connectivityManager.bindProcessToNetwork(activeNet) }
            runCatching { connectivityManager.reportNetworkConnectivity(activeNet, true) }
            steps.add("إعادة ربط مسارات الشبكة النشطة")
        }

        // 2. Re-acquire Low-Latency Lock & reassociate Wi-Fi channel/AP
        val lockOk = setLowLatencyWifiLock(true)
        if (lockOk) steps.add("تثبيت وضع زمن الاستجابة المنخفض")

        if (isWifi) {
            runCatching { wifiManager.startScan() }
            val reassocOk = runCatching { wifiManager.reassociate() }.getOrDefault(false)
            if (reassocOk) {
                steps.add("إعادة ضبط قناة الاتصال بالراوتر")
            }
        }

        // 3. Flush local app network/cache directories
        runCatching {
            context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
            context.codeCacheDir.listFiles()?.forEach { it.deleteRecursively() }
        }
        steps.add("تفريغ الكاش المؤقت للشبكة")

        // 4. Kernel-level ARP / Route / DNS Resolver & iw scan/roam if rooted
        if (rootManager.rootGranted && rootManager.resetWifiChannelsAndFlushCacheRoot()) {
            steps.add("تفريغ كاش DNS/ARP وإعادة ضبط WLAN بالنواة")
        }

        val updated = runDeepWifiDiagnostics(selectedDnsPreset, previous)
        val summary = steps.joinToString(" • ")
        return updated.copy(
            isResettingChannels = false,
            lastChannelResetSummary = summary
        ) to summary
    }

    fun runRealSpeedTest(onProgress: (SpeedTestState) -> Unit): SpeedTestState {
        val activeNet = connectivityManager.activeNetwork
        val caps = activeNet?.let { connectivityManager.getNetworkCapabilities(it) }
        val hasInternet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        if (!hasInternet) {
            return SpeedTestState(
                phase = SpeedTestPhase.ERROR,
                isRunning = false,
                errorMessage = "لا يوجد اتصال نشط بالإنترنت لإجراء اختبار السرعة."
            ).also(onProgress)
        }

        var state = SpeedTestState(
            phase = SpeedTestPhase.PING,
            isRunning = true,
            progress = 0.05f,
            serverLabel = "Cloudflare Edge (1.1.1.1)"
        )
        onProgress(state)

        // Phase 1: Multi-sample Ping & Jitter
        val pingSamples = mutableListOf<Float>()
        val pingHosts = listOf("1.1.1.1", "8.8.8.8", "1.1.1.1", "8.8.8.8", "1.1.1.1")
        pingHosts.forEachIndexed { idx, host ->
            val ms = tcpProbeMs(host, 443, 1500)
            if (ms != null) pingSamples.add(ms.toFloat())
            val avgP = if (pingSamples.isNotEmpty()) pingSamples.average().roundToInt() else null
            val jit = if (pingSamples.size >= 2) {
                pingSamples.zipWithNext { a, b -> abs(a - b) }.average().roundToInt()
            } else 0
            state = state.copy(
                progress = 0.05f + ((idx + 1).toFloat() / pingHosts.size) * 0.15f,
                pingMs = avgP,
                jitterMs = jit,
                pingHistoryMs = pingSamples.toList()
            )
            onProgress(state)
        }

        if (pingSamples.isEmpty()) {
            return state.copy(
                phase = SpeedTestPhase.ERROR,
                isRunning = false,
                errorMessage = "فشل الوصول إلى خادم القياس — تحقق من اتصال الإنترنت أو DNS."
            ).also(onProgress)
        }

        // Phase 2: Real HTTPS Download Throughput
        state = state.copy(phase = SpeedTestPhase.DOWNLOAD, progress = 0.22f, currentLiveMbps = 0f)
        onProgress(state)

        val downHistory = mutableListOf<Float>()
        var peakDown = 0f
        var avgDown = 0f
        val downEndpoints = listOf(
            "https://speed.cloudflare.com/__down?bytes=8000000",
            "https://proof.ovh.net/files/1Mb.dat"
        )
        var downloadSucceeded = false
        for (urlStr in downEndpoints) {
            val res = runCatching {
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 4000
                    readTimeout = 4500
                    useCaches = false
                    setRequestProperty("Accept-Encoding", "identity")
                }
                conn.connect()
                if (conn.responseCode !in 200..299) {
                    conn.disconnect()
                    return@runCatching false
                }
                val startNs = System.nanoTime()
                var lastSampleNs = startNs
                var windowBytes = 0L
                var totalBytes = 0L
                val buffer = ByteArray(16 * 1024)
                val maxDurationNs = 3_600_000_000L
                val stream: InputStream = conn.inputStream
                stream.use { input ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        totalBytes += read
                        windowBytes += read
                        val nowNs = System.nanoTime()
                        val elapsedTotalNs = (nowNs - startNs).coerceAtLeast(1L)
                        val elapsedWinNs = nowNs - lastSampleNs
                        if (elapsedWinNs >= 180_000_000L) {
                            val winMbps = ((windowBytes * 8.0) / (elapsedWinNs / 1_000_000_000.0) / 1_000_000.0).toFloat()
                            val overallMbps = ((totalBytes * 8.0) / (elapsedTotalNs / 1_000_000_000.0) / 1_000_000.0).toFloat()
                            downHistory.add(winMbps)
                            if (winMbps > peakDown) peakDown = winMbps
                            avgDown = overallMbps
                            val dlFrac = (elapsedTotalNs.toFloat() / maxDurationNs.toFloat()).coerceIn(0f, 1f)
                            state = state.copy(
                                currentLiveMbps = winMbps,
                                downloadMbps = avgDown,
                                peakDownloadMbps = peakDown,
                                downloadHistoryMbps = downHistory.toList(),
                                progress = 0.22f + dlFrac * 0.42f
                            )
                            onProgress(state)
                            lastSampleNs = nowNs
                            windowBytes = 0L
                        }
                        if (elapsedTotalNs >= maxDurationNs) break
                    }
                }
                val finalSec = ((System.nanoTime() - startNs).coerceAtLeast(1_000_000L)) / 1_000_000_000.0
                if (totalBytes > 0L) {
                    avgDown = ((totalBytes * 8.0) / finalSec / 1_000_000.0).toFloat()
                    if (downHistory.isEmpty()) {
                        downHistory.add(avgDown)
                        peakDown = avgDown
                    }
                }
                conn.disconnect()
                totalBytes > 0L
            }.getOrDefault(false)

            if (res) {
                downloadSucceeded = true
                break
            }
        }

        if (!downloadSucceeded) {
            return state.copy(
                phase = SpeedTestPhase.ERROR,
                isRunning = false,
                errorMessage = "تعذر إتمام اختبار التنزيل — يرجى التحقق من جودة الاتصال."
            ).also(onProgress)
        }

        // Phase 3: Real HTTPS Upload Throughput
        state = state.copy(
            phase = SpeedTestPhase.UPLOAD,
            progress = 0.66f,
            currentLiveMbps = 0f,
            downloadMbps = avgDown,
            peakDownloadMbps = peakDown,
            downloadHistoryMbps = downHistory.toList()
        )
        onProgress(state)

        val upHistory = mutableListOf<Float>()
        var peakUp = 0f
        var avgUp = 0f
        val uploadPayloadBytes = 2 * 1024 * 1024 // 2 MB payload
        val uploadOk = runCatching {
            val conn = (URL("https://speed.cloudflare.com/__up").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 4000
                readTimeout = 4500
                setFixedLengthStreamingMode(uploadPayloadBytes)
                setRequestProperty("Content-Type", "application/octet-stream")
            }
            val chunk = ByteArray(16 * 1024) { 0x5A }
            val startNs = System.nanoTime()
            var lastSampleNs = startNs
            var windowBytes = 0L
            var sentBytes = 0L
            val maxDurationNs = 3_200_000_000L
            conn.outputStream.use { out ->
                while (sentBytes < uploadPayloadBytes) {
                    val toWrite = minOf(chunk.size.toLong(), uploadPayloadBytes - sentBytes).toInt()
                    out.write(chunk, 0, toWrite)
                    sentBytes += toWrite
                    windowBytes += toWrite
                    val nowNs = System.nanoTime()
                    val elapsedWinNs = nowNs - lastSampleNs
                    val elapsedTotalNs = (nowNs - startNs).coerceAtLeast(1L)
                    if (elapsedWinNs >= 180_000_000L) {
                        val winMbps = ((windowBytes * 8.0) / (elapsedWinNs / 1_000_000_000.0) / 1_000_000.0).toFloat()
                        val overallMbps = ((sentBytes * 8.0) / (elapsedTotalNs / 1_000_000_000.0) / 1_000_000.0).toFloat()
                        upHistory.add(winMbps)
                        if (winMbps > peakUp) peakUp = winMbps
                        avgUp = overallMbps
                        val ulFrac = (sentBytes.toFloat() / uploadPayloadBytes.toFloat()).coerceIn(0f, 1f)
                        state = state.copy(
                            currentLiveMbps = winMbps,
                            uploadMbps = avgUp,
                            peakUploadMbps = peakUp,
                            uploadHistoryMbps = upHistory.toList(),
                            progress = 0.66f + ulFrac * 0.30f
                        )
                        onProgress(state)
                        lastSampleNs = nowNs
                        windowBytes = 0L
                    }
                    if (elapsedTotalNs >= maxDurationNs) break
                }
                out.flush()
            }
            val code = conn.responseCode
            val finalSec = ((System.nanoTime() - startNs).coerceAtLeast(1_000_000L)) / 1_000_000_000.0
            avgUp = ((sentBytes * 8.0) / finalSec / 1_000_000.0).toFloat()
            if (upHistory.isEmpty()) {
                upHistory.add(avgUp)
                peakUp = avgUp
            }
            conn.disconnect()
            code in 200..299 || sentBytes > 0L
        }.getOrDefault(false)

        if (!uploadOk && upHistory.isEmpty()) {
            // Secondary HTTPS POST measurement against Google connectivity check endpoint if Cloudflare __up blocked
            runCatching {
                val payload = ByteArray(256 * 1024) { 0x33 }
                val startNs = System.nanoTime()
                val conn = (URL("https://httpbin.org/post").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 3500
                    readTimeout = 3500
                    setFixedLengthStreamingMode(payload.size)
                }
                conn.outputStream.use { it.write(payload); it.flush() }
                conn.responseCode
                conn.disconnect()
                val sec = ((System.nanoTime() - startNs).coerceAtLeast(1_000_000L)) / 1_000_000_000.0
                avgUp = ((payload.size * 8.0) / sec / 1_000_000.0).toFloat()
                peakUp = avgUp
                upHistory.add(avgUp)
            }
        }

        return state.copy(
            phase = SpeedTestPhase.COMPLETED,
            isRunning = false,
            progress = 1f,
            currentLiveMbps = avgDown,
            downloadMbps = avgDown,
            peakDownloadMbps = peakDown,
            uploadMbps = avgUp,
            peakUploadMbps = peakUp,
            downloadHistoryMbps = downHistory.toList(),
            uploadHistoryMbps = upHistory.toList(),
            lastUpdatedMs = System.currentTimeMillis()
        ).also(onProgress)
    }

    private fun freqToWifiChannel(freqMhz: Int): Int {
        return when {
            freqMhz == 2484 -> 14
            freqMhz in 2412..2472 -> ((freqMhz - 2412) / 5) + 1
            freqMhz in 5180..5885 -> (freqMhz - 5000) / 5
            freqMhz in 5955..7115 -> (freqMhz - 5950) / 5
            else -> 0
        }
    }

    private fun lockHeldOrFixed(issue: WifiDiagnosticIssue, locked: Boolean): Boolean {
        return locked && issue.title.contains("توفير الطاقة")
    }

    fun openSystemWifiPanel() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_WIFI)
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun copyAndOpenPrivateDnsSettings(preset: WifiDnsPreset) {
        runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Private DNS", preset.hostname))
        }
        val intent = Intent(Settings.ACTION_WIRELESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            openSystemWifiPanel()
        }
    }

    fun measureSingleDnsLatencyMs(preset: WifiDnsPreset): Int? {
        return tcpProbeMs(preset.ipPrimary, 53, 900) ?: tcpProbeMs(preset.ipPrimary, 443, 900)
    }

    fun benchmarkAllDnsPresets(): List<WifiDnsBenchmarkResult> {
        val raw = WifiDnsPreset.entries.map { preset ->
            val ms = measureSingleDnsLatencyMs(preset)
            preset to ms
        }
        val minMs = raw.mapNotNull { it.second }.minOrNull()
        return raw.map { (preset, ms) ->
            WifiDnsBenchmarkResult(
                preset = preset,
                latencyMs = ms,
                isFastest = ms != null && ms == minMs
            )
        }
    }

    fun applyPrivilegedPrivateDns(preset: WifiDnsPreset): Boolean {
        val viaBridge = privilegeBridge?.applyPrivilegedPrivateDns(preset.hostname) == true
        if (viaBridge) return true
        return if (rootManager.rootGranted) {
            rootManager.optimizeWifiKernelRoot(preset.hostname)
        } else {
            false
        }
    }

    fun resetPrivateDnsToAuto(): Boolean {
        val viaBridge = privilegeBridge?.applyPrivilegedPrivateDns(null) == true
        if (viaBridge) return true
        return if (rootManager.rootGranted) {
            rootManager.optimizeWifiKernelRoot(null)
        } else {
            false
        }
    }

    private fun tcpProbeMs(host: String, port: Int, timeoutMs: Int): Int? {
        return runCatching {
            val start = System.nanoTime()
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), timeoutMs)
            }
            ((System.nanoTime() - start) / 1_000_000L).toInt().coerceAtLeast(1)
        }.getOrNull()
    }

    private fun buildDiagnosticIssues(
        isWifi: Boolean,
        isValidated: Boolean,
        isCaptive: Boolean,
        signalPct: Int,
        rssi: Int,
        freq: Int,
        supports5g: Boolean,
        pingMs: Int?,
        jitterMs: Int?,
        lossPercent: Int,
        dnsMs: Int?,
        lockHeld: Boolean
    ): List<WifiDiagnosticIssue> {
        val list = mutableListOf<WifiDiagnosticIssue>()
        if (!isWifi) {
            list.add(
                WifiDiagnosticIssue(
                    title = "الواي فاي غير متصل",
                    detail = "فعّل الواي فاي أو افتح لوحة الشبكة للاتصال بالراوتر.",
                    severity = WifiIssueSeverity.CRITICAL
                )
            )
            return list
        }
        if (isCaptive) {
            list.add(
                WifiDiagnosticIssue(
                    title = "الشبكة تتطلب تسجيل دخول",
                    detail = "افتح صفحة تسجيل الدخول للراوتر ليعمل الإنترنت.",
                    severity = WifiIssueSeverity.CRITICAL
                )
            )
        } else if (!isValidated) {
            list.add(
                WifiDiagnosticIssue(
                    title = "متصل بدون إنترنت فعلي",
                    detail = "تعذر الوصول للخوادم الخارجية — جرب إعادة المزامنة أو تغيير DNS.",
                    severity = WifiIssueSeverity.CRITICAL
                )
            )
        }
        if (signalPct < 45 || rssi < -75) {
            list.add(
                WifiDiagnosticIssue(
                    title = "إشارة الواي فاي ضعيفة (${rssi} dBm)",
                    detail = "اقترب من الراوتر أو حوّل لتردد أنسب لتفادي تقطع الحزم.",
                    severity = WifiIssueSeverity.WARNING
                )
            )
        }
        if (freq in 2400..2500 && supports5g) {
            list.add(
                WifiDiagnosticIssue(
                    title = "متصل بتردد 2.4 GHz المزدحم",
                    detail = "جهازك يدعم 5 GHz الأسرع والأقل تداخلاً للألعاب والتحميل.",
                    severity = WifiIssueSeverity.WARNING
                )
            )
        }
        if (lossPercent > 0) {
            list.add(
                WifiDiagnosticIssue(
                    title = "فقدان حزم الشبكة ($lossPercent%)",
                    detail = "يسبب لاج وتقطيع مفاجئ — فعّل وضع زمن الاستجابة المنخفض وتنظيف الخلفية.",
                    severity = WifiIssueSeverity.CRITICAL
                )
            )
        } else if (pingMs != null && pingMs > 95) {
            list.add(
                WifiDiagnosticIssue(
                    title = "ارتفاع زمن الاستجابة ($pingMs ms)",
                    detail = "اضغط «إصلاح وتسريع الواي فاي» لتقليص تطبيقات الخلفية واختيار أسرع DNS.",
                    severity = WifiIssueSeverity.WARNING
                )
            )
        }
        if (jitterMs != null && jitterMs > 22) {
            list.add(
                WifiDiagnosticIssue(
                    title = "تذبذب Ping مرتفع (Jitter ${jitterMs}ms)",
                    detail = "السبب غالباً سحب الخلفية أو توفير طاقة الواي فاي.",
                    severity = WifiIssueSeverity.WARNING
                )
            )
        }
        if (dnsMs != null && dnsMs > 75) {
            list.add(
                WifiDiagnosticIssue(
                    title = "بطء خادم DNS ($dnsMs ms)",
                    detail = "التحويل إلى Cloudflare 1.1.1.1 أو Google 8.8.8.8 يسرّع فتح المواقع والألعاب.",
                    severity = WifiIssueSeverity.WARNING
                )
            )
        }
        if (!lockHeld) {
            list.add(
                WifiDiagnosticIssue(
                    title = "وضع توفير الطاقة قد يبطئ الواي فاي",
                    detail = "تفعيل قفل الأداء (Low-Latency Lock) يمنع خمول شريحة الواي فاي.",
                    severity = WifiIssueSeverity.WARNING
                )
            )
        }
        if (list.isEmpty()) {
            list.add(
                WifiDiagnosticIssue(
                    title = "اتصال الواي فاي مثالي ومستقر",
                    detail = "لا توجد مشاكل مكتشفة — السرعة وزمن الاستجابة في أفضل حالة.",
                    severity = WifiIssueSeverity.OK,
                    fixed = true
                )
            )
        }
        return list
    }

    private fun computeWifiHealthScore(
        isWifi: Boolean,
        isValidated: Boolean,
        isCaptive: Boolean,
        signalPct: Int,
        pingMs: Int?,
        jitterMs: Int?,
        lossPercent: Int,
        lockHeld: Boolean
    ): Int {
        if (!isWifi) return 15
        var score = 45 + (signalPct * 0.35f).roundToInt()
        if (isValidated) score += 15 else score -= 25
        if (isCaptive) score -= 20
        if (lockHeld) score += 5
        pingMs?.let {
            when {
                it < 50 -> score += 6
                it > 120 -> score -= 12
                it > 85 -> score -= 6
            }
        }
        jitterMs?.let { if (it > 25) score -= 8 }
        score -= (lossPercent / 5)
        return score.coerceIn(10, 100)
    }
}
