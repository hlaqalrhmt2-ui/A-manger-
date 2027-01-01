package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.concurrent.Executors
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * Self-contained Built-In Wireless Debugging (NsdManager mDNS) + RSA-2048 ADB Wire Client +
 * Auto-Fill Clipboard/Notification Helper + Bootloader & Root Readiness Inspector.
 * Operates completely stand-alone with zero external Shizuku app dependency.
 */
class BuiltInAdbEngine(private val context: Context) {

    private val nsdManager: NsdManager? =
        runCatching { context.getSystemService(Context.NSD_SERVICE) as? NsdManager }.getOrNull()

    private val clipboardManager: ClipboardManager? =
        runCatching { context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager }.getOrNull()

    val state: StateFlow<BuiltInAdbState> = sharedState.asStateFlow()

    private val resolveExecutor by lazy { Executors.newSingleThreadExecutor() }

    private var pairingDiscoveryListener: NsdManager.DiscoveryListener? = null
    private var connectDiscoveryListener: NsdManager.DiscoveryListener? = null
    private var clipListener: ClipboardManager.OnPrimaryClipChangedListener? = null

    init {
        if (sharedState.value.keyFingerprint.isBlank()) {
            val fp = computeOrLoadFingerprint()
            sharedState.update { it.copy(keyFingerprint = fp) }
        }
        if (sharedClient == null) {
            getOrCreateRsaKeyPair()?.let { kp ->
                sharedClient = AdbProtocolClient(kp)
            }
        }
    }

    fun isConnected(): Boolean = sharedClient?.isConnected == true || sharedState.value.isConnected

    fun execShellCommand(command: String, timeoutMs: Long = 3500L): Pair<Boolean, String> {
        val client = sharedClient ?: getOrCreateRsaKeyPair()?.let { kp ->
            AdbProtocolClient(kp).also { sharedClient = it }
        } ?: return false to ""

        if (!client.isConnected) {
            val cur = sharedState.value
            val endpointHost = cur.connectHost ?: "127.0.0.1"
            val endpointPort = cur.connectPort ?: cur.autoDetectedPort
            if (endpointPort != null) {
                val useTls = endpointPort != 5555
                client.connectAndAuthenticate(endpointHost, endpointPort, useTls = useTls, timeoutMs = 1500)
            } else {
                client.connectAndAuthenticate("127.0.0.1", 5555, useTls = false, timeoutMs = 900)
            }
        }

        if (!client.isConnected) {
            if (sharedState.value.isConnected) {
                sharedState.update { it.copy(isConnected = false, activeEndpointLabel = "") }
            }
            return false to ""
        }
        return client.execShell(command, timeoutMs)
    }

    fun disconnect() {
        sharedClient?.close()
        sharedState.update {
            it.copy(
                isConnected = false,
                activeEndpointLabel = "",
                lastStatusMessageAr = "تم فصل جلسة المحرك اللاسلكي",
                lastStatusMessageEn = "Wireless ADB Engine disconnected"
            )
        }
    }

    fun startAutoClipboardMonitor() {
        val cm = clipboardManager ?: return
        syncFromClipboard()
        if (clipListener != null) return
        val listener = ClipboardManager.OnPrimaryClipChangedListener {
            syncFromClipboard()
        }
        clipListener = listener
        runCatching { cm.addPrimaryClipChangedListener(listener) }
    }

    fun stopAutoClipboardMonitor() {
        val cm = clipboardManager ?: return
        clipListener?.let { listener ->
            runCatching { cm.removePrimaryClipChangedListener(listener) }
        }
        clipListener = null
    }

    fun syncFromClipboard(): Pair<String, Int?> {
        val text = runCatching {
            val clip = clipboardManager?.primaryClip
            if (clip != null && clip.itemCount > 0) {
                clip.getItemAt(0).coerceToText(context)?.toString().orEmpty()
            } else ""
        }.getOrDefault("")
        if (text.isBlank()) return "" to null
        val (code, port) = extractPairingInfoFromText(text)
        if (code.length == 6 || port != null) {
            sharedState.update { cur ->
                cur.copy(
                    autoDetectedCode = if (code.length == 6) code else cur.autoDetectedCode,
                    autoDetectedPort = port ?: cur.autoDetectedPort,
                    pairingPort = port ?: cur.pairingPort,
                    lastClipboardMatchMs = System.currentTimeMillis(),
                    lastStatusMessageAr = buildString {
                        append("تم التعبئة التلقائية من الحافظة")
                        if (code.length == 6) append(" • الرمز: $code")
                        if (port != null) append(" • المنفذ: $port")
                    },
                    lastStatusMessageEn = buildString {
                        append("Auto-filled from clipboard")
                        if (code.length == 6) append(" • Code: $code")
                        if (port != null) append(" • Port: $port")
                    }
                )
            }
        }
        return code to port
    }

    fun applyQuickPairCodeAndPort(code: String, port: Int?) {
        val clean = code.filter { it.isDigit() }.take(6)
        sharedState.update { cur ->
            cur.copy(
                autoDetectedCode = if (clean.length == 6) clean else cur.autoDetectedCode,
                autoDetectedPort = port ?: cur.autoDetectedPort,
                pairingPort = port ?: cur.pairingPort,
                lastClipboardMatchMs = System.currentTimeMillis()
            )
        }
    }

    fun showAutoPairNotificationHelper() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                ADB_HELPER_CHANNEL_ID,
                "مساعد التصحيح اللاسلكي التلقائي",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "إدخال رمز الاقتران من خيارات المطور مباشرة بدون مغادرة الشاشة"
            }
            nm.createNotificationChannel(channel)
        }

        val remoteInput = RemoteInput.Builder(AdbQuickPairReceiver.KEY_PAIRING_INPUT)
            .setLabel("أدخل رمز 6 أرقام (أو رمز:منفذ)")
            .build()

        val receiverIntent = Intent(context, AdbQuickPairReceiver::class.java).apply {
            action = AdbQuickPairReceiver.ACTION_SUBMIT_PAIR_CODE
        }
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        val replyPendingIntent = PendingIntent.getBroadcast(
            context,
            4021,
            receiverIntent,
            pendingFlags
        )

        val replyAction = NotificationCompat.Action.Builder(
            R.drawable.ic_launcher_foreground,
            "إرسال الرمز تلقائياً",
            replyPendingIntent
        ).addRemoteInput(remoteInput).build()

        val notif = NotificationCompat.Builder(context, ADB_HELPER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("مساعد الربط التلقائي (A Manager)")
            .setContentText("انسخ رمز الـ 6 أرقام أو اكتبه هنا ليتم تعبئته وربط المحرك فوراً")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "بعد فتح «تصحيح الأخطاء اللاسلكي» -> «إقران الجهاز برمز اقتران»: انسخ الرمز أو اضغط «إرسال الرمز تلقائياً» وأدخله مباشرة."
                )
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .addAction(replyAction)
            .build()

        runCatching { nm.notify(ADB_HELPER_NOTIF_ID, notif) }
    }

    fun acquireDiscovery() {
        val count = activeDiscoveryConsumers.incrementAndGet()
        syncFromClipboard()
        if (count == 1 || !sharedState.value.isDiscovering) {
            startDiscoveryInternal()
        }
    }

    fun releaseDiscovery() {
        val count = activeDiscoveryConsumers.updateAndGet { (it - 1).coerceAtLeast(0) }
        if (count == 0) {
            stopDiscoveryInternal()
        }
    }

    fun startDiscovery() {
        syncFromClipboard()
        startDiscoveryInternal()
    }

    fun forceRescanDiscovery() {
        syncFromClipboard()
        stopDiscoveryInternal()
        startDiscoveryInternal()
    }

    private fun startDiscoveryInternal() {
        val mgr = nsdManager ?: run {
            sharedState.update {
                it.copy(
                    isDiscovering = false,
                    lastStatusMessageAr = "خدمة البحث المحلي mDNS غير متوفرة — جرب فحص المنفذ المحلي 5555",
                    lastStatusMessageEn = "NsdManager mDNS unavailable — probing local port 5555"
                )
            }
            return
        }
        stopDiscoveryInternal()
        val (diagAr, diagEn) = diagnosePairingEnvironment(
            sharedState.value.pairingPort,
            sharedState.value.connectPort,
            sharedState.value.pairingHost ?: sharedState.value.connectHost
        )
        sharedState.update {
            it.copy(
                isDiscovering = true,
                diagnosticWarningAr = diagAr,
                diagnosticWarningEn = diagEn,
                lastStatusMessageAr = "جاري الرصد التلقائي لمنافذ التصحيح اللاسلكي (_adb-tls-pairing / connect)...",
                lastStatusMessageEn = "Auto-scanning Wireless Debugging mDNS ports..."
            )
        }

        val pairingListener = createDiscoveryListener(isPairing = true)
        val connectListener = createDiscoveryListener(isPairing = false)
        pairingDiscoveryListener = pairingListener
        connectDiscoveryListener = connectListener

        runCatching {
            mgr.discoverServices(PAIRING_SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, pairingListener)
        }
        runCatching {
            mgr.discoverServices(CONNECT_SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, connectListener)
        }
    }

    fun stopDiscovery() {
        if (activeDiscoveryConsumers.get() > 0) return
        stopDiscoveryInternal()
    }

    private fun stopDiscoveryInternal() {
        val mgr = nsdManager ?: return
        pairingDiscoveryListener?.let { listener ->
            runCatching { mgr.stopServiceDiscovery(listener) }
        }
        connectDiscoveryListener?.let { listener ->
            runCatching { mgr.stopServiceDiscovery(listener) }
        }
        pairingDiscoveryListener = null
        connectDiscoveryListener = null
        sharedState.update { it.copy(isDiscovering = false) }
    }

    private fun createDiscoveryListener(isPairing: Boolean): NsdManager.DiscoveryListener {
        return object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) = Unit

            override fun onServiceFound(service: NsdServiceInfo) {
                resolveDiscoveredService(service, isPairing)
            }

            override fun onServiceLost(service: NsdServiceInfo) {
                sharedState.update { cur ->
                    if (isPairing) cur.copy(pairingPort = null) else cur.copy(connectPort = null)
                }
            }

            override fun onDiscoveryStopped(serviceType: String) = Unit

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                sharedState.update {
                    it.copy(
                        isDiscovering = false,
                        lastStatusMessageAr = "تعذر بدء بحث mDNS (رمز $errorCode) — فعّل Wi-Fi والتصحيح اللاسلكي",
                        lastStatusMessageEn = "mDNS scan failed ($errorCode) — enable Wi-Fi & Wireless Debugging"
                    )
                }
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
        }
    }

    private fun resolveDiscoveredService(service: NsdServiceInfo, isPairing: Boolean) {
        val mgr = nsdManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching {
                val cb = object : NsdManager.ServiceInfoCallback {
                    override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) = Unit
                    override fun onServiceUpdated(info: NsdServiceInfo) {
                        val host = info.hostAddresses.firstOrNull()?.hostAddress ?: "127.0.0.1"
                        val port = info.port
                        if (port > 0) applyDiscoveredEndpoint(host, port, isPairing)
                        runCatching { mgr.unregisterServiceInfoCallback(this) }
                    }
                    override fun onServiceLost() = Unit
                    override fun onServiceInfoCallbackUnregistered() = Unit
                }
                mgr.registerServiceInfoCallback(service, resolveExecutor, cb)
            }
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                mgr.resolveService(
                    service,
                    object : NsdManager.ResolveListener {
                        override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
                        override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                            @Suppress("DEPRECATION")
                            val host = serviceInfo.host?.hostAddress ?: "127.0.0.1"
                            val port = serviceInfo.port
                            if (port > 0) applyDiscoveredEndpoint(host, port, isPairing)
                        }
                    }
                )
            }
        }
    }

    private fun applyDiscoveredEndpoint(host: String, port: Int, isPairing: Boolean) {
        sharedState.update { cur ->
            if (isPairing) {
                cur.copy(
                    pairingHost = host,
                    pairingPort = port,
                    autoDetectedPort = cur.autoDetectedPort ?: port,
                    lastStatusMessageAr = "تم رصد منفذ الاقتران تلقائياً: $host:$port",
                    lastStatusMessageEn = "Auto-detected pairing port: $host:$port"
                )
            } else {
                cur.copy(
                    connectHost = host,
                    connectPort = port,
                    lastStatusMessageAr = "تم رصد منفذ الاتصال اللاسلكي: $host:$port — جاهز للمصادقة",
                    lastStatusMessageEn = "Detected Wireless ADB connect port: $host:$port"
                )
            }
        }
    }

    suspend fun tryAutoConnectKnownEndpoints(privilegeBridge: ElevatedPrivilegeBridge): BuiltInAdbState =
        withContext(Dispatchers.IO) {
            val cur = sharedState.value
            attemptPairAndConnect(
                pairingCode = cur.autoDetectedCode,
                manualPort = cur.autoDetectedPort ?: cur.pairingPort,
                privilegeBridge = privilegeBridge
            )
        }

    suspend fun attemptPairAndConnect(
        pairingCode: String,
        manualPort: Int? = null,
        privilegeBridge: ElevatedPrivilegeBridge
    ): BuiltInAdbState = withContext(Dispatchers.IO) {
        syncFromClipboard()
        val cur = sharedState.value
        val cleanCode = pairingCode.filter { it.isDigit() }.ifBlank { cur.autoDetectedCode }
        val targetHost = cur.connectHost ?: cur.pairingHost ?: "127.0.0.1"
        val pairPort = manualPort?.takeIf { it in 1024..65535 } ?: cur.autoDetectedPort ?: cur.pairingPort
        val client = sharedClient ?: getOrCreateRsaKeyPair()?.let { kp ->
            AdbProtocolClient(kp).also { sharedClient = it }
        }

        sharedState.update {
            it.copy(
                isPairingInProgress = pairPort != null,
                isConnectingInProgress = true,
                autoDetectedCode = cleanCode,
                autoDetectedPort = pairPort ?: it.autoDetectedPort,
                lastStatusMessageAr = "جاري المصادقة مع محرك ADB المدمج بمفتاح RSA...",
                lastStatusMessageEn = "Authenticating built-in ADB engine with RSA identity..."
            )
        }

        // 1. Perform genuine Android 11+ Wireless Pairing (TLS 1.3 + SPAKE2+ AES-128-GCM PeerInfo) first if PIN & Port are available
        // CRITICAL: Never pre-probe the pairing port with an empty TCP socket; Android 11-16 adbd resets/closes the ephemeral pairing server on aborted connects!
        var pairAttemptResult: AdbPairingClient.PairingResult? = null
        val kp = getOrCreateRsaKeyPair()
        val connectPortAlreadyActive = cur.connectPort != null
        val resolvedPairPort = pairPort ?: cur.pairingPort
        val (diagAr, diagEn) = diagnosePairingEnvironment(resolvedPairPort, cur.connectPort, cur.pairingHost ?: cur.connectHost)
        if (diagAr.isNotBlank()) {
            sharedState.update { it.copy(diagnosticWarningAr = diagAr, diagnosticWarningEn = diagEn) }
        } else {
            sharedState.update { it.copy(diagnosticWarningAr = "", diagnosticWarningEn = "") }
        }
        if (kp != null && cleanCode.length == 6 && resolvedPairPort != null && resolvedPairPort in 1024..65535) {
            val pairHostCandidates = listOfNotNull(
                "127.0.0.1",
                cur.pairingHost,
                cur.connectHost
            ).distinct()
            val pairingClient = AdbPairingClient(kp)
            for (pHost in pairHostCandidates) {
                val res = pairingClient.pairWithDevice(pHost, resolvedPairPort, cleanCode, timeoutMs = 7000)
                pairAttemptResult = res
                if (res.success) {
                    // Brief pause so adbd persists authorized keys before _adb-tls-connect handshake
                    kotlinx.coroutines.delay(500L)
                    break
                }
                // Stop retrying if TLS connected and adbd rejected the SPAKE2/PIN (retrying only wipes the dialog).
                val rawErr = res.detailEn
                val isConnectFailure = rawErr.contains("ECONNREFUSED", true) ||
                    rawErr.contains("Unreachable", true) ||
                    rawErr.contains("timed out", true) ||
                    rawErr.contains("Timeout", true)
                if (!isConnectFailure) break
            }
        }

        // 2. Authenticate ADB shell connection against discovered TLS connect port or local TCP 5555
        // Connect directly without a throwaway probeTcpPort socket to avoid resetting OEM adbd listeners.
        var authenticatedEndpoint: String? = null
        var authDetail = ""
        val latestState = sharedState.value
        val candidateEndpoints = buildList {
            if (latestState.connectPort != null) {
                add(Triple(latestState.connectHost ?: "127.0.0.1", latestState.connectPort, true))
                add(Triple("127.0.0.1", latestState.connectPort, true))
            }
            add(Triple("127.0.0.1", 5555, false))
            if (targetHost != "127.0.0.1") {
                add(Triple(targetHost, 5555, false))
            }
            // Only test pairPort as connect fallback if it differs from pairing port and was NOT just paired
            if (resolvedPairPort != null && resolvedPairPort in 1024..65535 && pairAttemptResult == null && !connectPortAlreadyActive) {
                add(Triple(latestState.pairingHost ?: "127.0.0.1", resolvedPairPort, true))
                add(Triple("127.0.0.1", resolvedPairPort, true))
            }
        }.distinct()

        if (client != null) {
            for ((host, port, useTls) in candidateEndpoints) {
                val (ok, detail) = client.connectAndAuthenticate(host, port, useTls = useTls, timeoutMs = 3200)
                authDetail = detail
                if (ok) {
                    val (shellOk, idOut) = client.execShell("id", timeoutMs = 2500L)
                    if (shellOk && (idOut.contains("uid=2000") || idOut.contains("uid=0"))) {
                        authenticatedEndpoint = "$host:$port"
                        break
                    } else {
                        client.close()
                    }
                }
            }
        }

        // 3. Check overall privilege bridge snapshot (includes Root if present)
        val privSnap = privilegeBridge.refreshStatus()

        val updated = when {
            authenticatedEndpoint != null -> {
                privilegeBridge.unlockRestrictedSettingsPrivileged()
                privilegeBridge.enableFreeformSupport()
                privilegeBridge.refreshStatus()
                cur.copy(
                    isPairingInProgress = false,
                    isConnectingInProgress = false,
                    isConnected = true,
                    activeEndpointLabel = authenticatedEndpoint,
                    lastStatusMessageAr = "تم الاقتران والاتصال الحقيقي بنجاح عبر المحرك اللاسلكي ($authenticatedEndpoint)!",
                    lastStatusMessageEn = "Paired & Connected! Real ADB shell active on $authenticatedEndpoint."
                )
            }
            privSnap.isRootGranted -> cur.copy(
                isPairingInProgress = false,
                isConnectingInProgress = false,
                isConnected = true,
                activeEndpointLabel = "su (uid=0)",
                lastStatusMessageAr = "صلاحية Root (uid=0) فعّالة وتعمل بالكامل بدون الحاجة لـ ADB",
                lastStatusMessageEn = "Root (uid=0) active — full system control granted"
            )
            pairAttemptResult?.success == true -> cur.copy(
                isPairingInProgress = false,
                isConnectingInProgress = false,
                isConnected = false,
                lastStatusMessageAr = "تم اقتران المفتاح بنجاح! اضغط «فحص المنافذ» أو «إقران وتشغيل» للاتصال بمنفذ التصحيح اللاسلكي النشط.",
                lastStatusMessageEn = "Key paired! Tap Scan Ports or Pair & Run to connect to active Wireless Debugging port."
            )
            pairAttemptResult != null -> cur.copy(
                isPairingInProgress = false,
                isConnectingInProgress = false,
                isConnected = false,
                lastStatusMessageAr = pairAttemptResult.detailAr,
                lastStatusMessageEn = pairAttemptResult.detailEn
            )
            resolvedPairPort != null && cleanCode.length == 6 -> cur.copy(
                isPairingInProgress = false,
                isConnectingInProgress = false,
                isConnected = false,
                lastStatusMessageAr = "منفذ الاقتران $resolvedPairPort مغلق لأن نافذة الرمز ليست مفتوحة — اضغط «شريط الربط العائم» فوق خيارات المطور ليتم الاقتران فوراً قبل إغلاق المنفذ",
                lastStatusMessageEn = "Pairing port $resolvedPairPort closed because Settings pairing dialog wasn't open — use the Floating Quick-Pair Bar over Developer Options."
            )
            cur.connectPort != null -> cur.copy(
                isPairingInProgress = false,
                isConnectingInProgress = false,
                isConnected = false,
                lastStatusMessageAr = "منفذ التصحيح ${cur.connectPort} يتطلب إقران الجهاز أولاً ($authDetail) — افتح «خيارات المطور» + «شريط الربط العائم» لإدخال رمز الـ 6 أرقام وهو مفتوح",
                lastStatusMessageEn = "Connect port ${cur.connectPort} needs pairing first ($authDetail) — open Dev Options with the Floating Quick-Pair Bar."
            )
            else -> cur.copy(
                isPairingInProgress = false,
                isConnectingInProgress = false,
                isConnected = false,
                lastStatusMessageAr = "فعّل «تصحيح الأخطاء اللاسلكي» واستخدم «شريط الربط العائم» أو الشاشة المقسمة لإتمام الاقتران التلقائي",
                lastStatusMessageEn = "Enable Wireless Debugging & use Floating Quick-Pair Bar or Split Screen for auto-pairing"
            )
        }
        sharedState.value = updated
        updated
    }

    private fun probeTcpPort(host: String, port: Int, timeoutMs: Int): Boolean {
        return runCatching {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), timeoutMs)
                true
            }
        }.getOrDefault(false)
    }

    @SuppressLint("TrustAllX509TrustManager", "CustomX509TrustManager")
    private fun probeTlsEndpoint(host: String, port: Int, timeoutMs: Int): Boolean {
        return runCatching {
            val trustAll = arrayOf<TrustManager>(object : X509TrustManager {
                override fun checkClientTrusted(chain: Array<java.security.cert.X509Certificate>?, authType: String?) = Unit
                override fun checkServerTrusted(chain: Array<java.security.cert.X509Certificate>?, authType: String?) = Unit
                override fun getAcceptedIssuers(): Array<java.security.cert.X509Certificate> = emptyArray()
            })
            val ctx = SSLContext.getInstance("TLS")
            ctx.init(null, trustAll, null)
            (ctx.socketFactory.createSocket() as SSLSocket).use { ssl ->
                ssl.connect(InetSocketAddress(host, port), timeoutMs)
                ssl.soTimeout = timeoutMs
                ssl.startHandshake()
                true
            }
        }.getOrDefault(false)
    }

    fun getOrCreateRsaKeyPair(): KeyPair? {
        return runCatching {
            val dir = File(context.filesDir, "adb_identity").apply { mkdirs() }
            val privFile = File(dir, "adb_key.pk8")
            val pubFile = File(dir, "adb_key.pub")
            if (privFile.exists() && pubFile.exists()) {
                val kf = KeyFactory.getInstance("RSA")
                val priv = kf.generatePrivate(PKCS8EncodedKeySpec(privFile.readBytes()))
                val pub = kf.generatePublic(X509EncodedKeySpec(pubFile.readBytes()))
                KeyPair(pub, priv)
            } else {
                val gen = KeyPairGenerator.getInstance("RSA")
                gen.initialize(2048)
                val kp = gen.generateKeyPair()
                privFile.writeBytes(kp.private.encoded)
                pubFile.writeBytes(kp.public.encoded)
                kp
            }
        }.getOrNull()
    }

    private fun computeOrLoadFingerprint(): String {
        val kp = getOrCreateRsaKeyPair() ?: return "RSA-2048 (Pending)"
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256").digest(kp.public.encoded)
            digest.take(8).joinToString(":") { "%02X".format(it) }
        }.getOrDefault("RSA-2048")
    }

    fun inspectRootReadiness(rootAccessManager: RootAccessManager): RootReadinessReport {
        val abi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty().ifBlank { "arm64-v8a" }
        val flashLocked = readSystemProperty("ro.boot.flash.locked", "unknown")
        val verifiedState = readSystemProperty("ro.boot.verifiedbootstate", "unknown")
        val oemAllowed = readSystemProperty("sys.oem_unlock_allowed", "unknown")
        val slotSuffix = readSystemProperty("ro.boot.slot_suffix", "").ifBlank { "A-only" }
        val dynamicParts = readSystemProperty("ro.boot.dynamic_partitions", "false")
            .equals("true", ignoreCase = true)
        val partitionScheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            "init_boot.img (GKI Android 13+)"
        } else {
            "boot.img"
        }

        val diag = rootAccessManager.probeRootDiagnostics(context)
        val managerAr = if (diag.managerType != RootManagerType.NONE) diag.managerType.labelAr else "غير مثبت"
        val managerEn = if (diag.managerType != RootManagerType.NONE) diag.managerType.labelEn else "Not installed"

        val isBootloaderUnlocked = flashLocked == "0" || verifiedState.equals("orange", ignoreCase = true)
        val isBootloaderLocked = flashLocked == "1" || verifiedState.equals("green", ignoreCase = true)

        val summaryAr = when {
            rootAccessManager.rootGranted ->
                "الروت نشط (${diag.managerType.labelAr}) وصلاحية النواة مفتوحة بالكامل."
            diag.managerType != RootManagerType.NONE ->
                "تم رصد ${diag.managerType.labelAr} مثبتاً ($partitionScheme) — افتح التطبيق وامنح A Manager صلاحية Superuser."
            isBootloaderUnlocked ->
                "البوتلودر مفتوح ($verifiedState) وملف الترقيع المطلوب لجهازك هو $partitionScheme ($abi) عبر Magisk أو KernelSU/APatch."
            isBootloaderLocked ->
                "البوتلودر مقفل (flash.locked=1) • يمنع نظام أندرويد أي تطبيق من عمل روت برمجياً دون فتح Bootloader وتمرير $partitionScheme. استخدم «المحرك اللاسلكي المدمج» لصلاحيات النظام بدون روت."
            else ->
                "معمارية $abi • قطاع الإقلاع: $partitionScheme (${if (slotSuffix != "A-only") "نظام A/B: $slotSuffix" else "تخطيط فردي"}). الروت الحقيقي يتطلب بوتلودر مفتوحاً + Magisk/KernelSU."
        }

        val summaryEn = when {
            rootAccessManager.rootGranted ->
                "Root is active (${diag.managerType.labelEn}) with full kernel access."
            diag.managerType != RootManagerType.NONE ->
                "${diag.managerType.labelEn} is installed ($partitionScheme) — open it and grant A Manager Superuser access."
            isBootloaderUnlocked ->
                "Bootloader is unlocked ($verifiedState). Patch $partitionScheme ($abi) via Magisk, KernelSU, or APatch."
            isBootloaderLocked ->
                "Bootloader is locked (flash.locked=1). Android blocks app-level rooting without unlocking bootloader & flashing $partitionScheme. Use Built-In Wireless ADB for no-root privileges."
            else ->
                "ABI $abi • Target image: $partitionScheme ($slotSuffix). Genuine root requires unlocked bootloader + Magisk/KernelSU."
        }

        return RootReadinessReport(
            architectureAbi = abi,
            bootloaderLocked = when {
                isBootloaderUnlocked -> "0 (Unlocked)"
                isBootloaderLocked -> "1 (Locked)"
                else -> flashLocked
            },
            verifiedBootState = verifiedState,
            partitionScheme = partitionScheme,
            abSlotSuffix = slotSuffix,
            dynamicPartitions = dynamicParts,
            oemUnlockAllowed = oemAllowed,
            detectedRootManagerAr = managerAr,
            detectedRootManagerEn = managerEn,
            readinessSummaryAr = summaryAr,
            readinessSummaryEn = summaryEn
        )
    }

    @SuppressLint("PrivateApi")
    private fun readSystemProperty(key: String, defaultValue: String): String {
        val viaReflection = runCatching {
            val cls = Class.forName("android.os.SystemProperties")
            val getMethod = cls.getMethod("get", String::class.java, String::class.java)
            (getMethod.invoke(null, key, defaultValue) as? String)?.takeIf { it.isNotBlank() }
        }.getOrNull()
        if (!viaReflection.isNullOrBlank()) return viaReflection
        return defaultValue
    }

    companion object {
        const val PAIRING_SERVICE_TYPE = "_adb-tls-pairing._tcp."
        const val CONNECT_SERVICE_TYPE = "_adb-tls-connect._tcp."
        private const val ADB_HELPER_CHANNEL_ID = "amanager_adb_helper"
        private const val ADB_HELPER_NOTIF_ID = 4108

        private val sharedState = MutableStateFlow(BuiltInAdbState())
        private val activeDiscoveryConsumers = java.util.concurrent.atomic.AtomicInteger(0)

        @Volatile
        private var sharedClient: AdbProtocolClient? = null

        @Volatile
        var onQuickPairSubmitted: ((String, Int?) -> Unit)? = null

        fun submitQuickPairFromNotification(inputText: String): Pair<String, Int?> {
            val (code, port) = extractPairingInfoFromText(inputText)
            if (code.length == 6 || port != null) {
                sharedState.update { cur ->
                    cur.copy(
                        autoDetectedCode = if (code.length == 6) code else cur.autoDetectedCode,
                        autoDetectedPort = port ?: cur.autoDetectedPort,
                        pairingPort = port ?: cur.pairingPort,
                        lastClipboardMatchMs = System.currentTimeMillis(),
                        lastStatusMessageAr = "تم استلام رمز الإقران ($code) من الإشعار — جاري الربط...",
                        lastStatusMessageEn = "Received pairing code ($code) from notification helper"
                    )
                }
                onQuickPairSubmitted?.invoke(code, port)
            }
            return code to port
        }

        /**
         * Extracts 6-digit Wireless Debugging pairing code and optional 4-5 digit port (`ip:port` or `port`)
         * from any copied notification/dialog text.
         */
        fun extractPairingInfoFromText(text: String): Pair<String, Int?> {
            if (text.isBlank()) return "" to null
            val hostPortMatch = Regex("""(?:\d{1,3}\.){3}\d{1,3}:(\d{4,5})""").find(text)
            val parsedHostPort = hostPortMatch?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it in 1024..65535 }

            val cleanedForCode = hostPortMatch?.let { text.replace(it.value, " ") } ?: text
            val sixDigitCode = Regex("""(?<!\d)(\d{6})(?!\d)""").find(cleanedForCode)?.groupValues?.getOrNull(1).orEmpty()

            val fallbackPort = parsedHostPort ?: Regex("""(?<!\d)(\d{4,5})(?!\d)""")
                .findAll(cleanedForCode)
                .mapNotNull { it.groupValues.getOrNull(1)?.toIntOrNull() }
                .firstOrNull { it in 1024..65535 && it.toString() != sixDigitCode }

            return sixDigitCode to fallbackPort
        }

        fun isHotspotIp(host: String?): Boolean {
            if (host.isNullOrBlank()) return false
            return host.startsWith("172.20.10.") ||
                host.startsWith("192.168.43.") ||
                host.startsWith("192.168.137.") ||
                host.startsWith("192.168.225.")
        }

        fun buildEnvironmentDiagnostic(
            hasVpn: Boolean,
            hasWifi: Boolean,
            detectedHost: String?,
            pairingPort: Int?,
            connectPort: Int?
        ): Pair<String, String> {
            val warningsAr = mutableListOf<String>()
            val warningsEn = mutableListOf<String>()
            if (hasVpn) {
                warningsAr.add("VPN فعّال حالياً: يعطّل الاقتران المحلي في A Manager وTermux — أوقف الـ VPN مؤقتاً.")
                warningsEn.add("VPN is active: blocks local pairing in both A Manager and Termux — pause VPN temporarily.")
            }
            if (!hasWifi) {
                warningsAr.add("الـ Wi-Fi غير متصل: التصحيح اللاسلكي في أندرويد يشترط اتصال Wi-Fi (حتى بدون إنترنت).")
                warningsEn.add("Wi-Fi is disconnected: Android Wireless Debugging requires an active Wi-Fi connection.")
            }
            if (isHotspotIp(detectedHost)) {
                warningsAr.add("تم رصد شبكة نقطة اتصال ($detectedHost): استخدم 127.0.0.1 في Termux أو اتصل بشبكة Wi-Fi حقيقية.")
                warningsEn.add("Hotspot subnet detected ($detectedHost): use 127.0.0.1 in Termux or join a regular Wi-Fi network.")
            }
            if (pairingPort != null && connectPort != null && pairingPort == connectPort) {
                warningsAr.add("خطأ منفذ: أدخلت منفذ الاتصال ($connectPort) بدلاً من منفذ نافذة رمز الاقتران!")
                warningsEn.add("Port mismatch: you entered the Connect port ($connectPort) instead of the Pairing Dialog port!")
            }
            return warningsAr.joinToString("\n• ", prefix = if (warningsAr.isNotEmpty()) "• " else "") to
                warningsEn.joinToString("\n• ", prefix = if (warningsEn.isNotEmpty()) "• " else "")
        }
    }

    private fun diagnosePairingEnvironment(
        pairingPort: Int?,
        connectPort: Int?,
        detectedHost: String?
    ): Pair<String, String> {
        val cm = runCatching {
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        }.getOrNull()
        var hasVpn = false
        var hasWifi = false
        if (cm != null) {
            runCatching {
                @Suppress("DEPRECATION")
                val networks = cm.allNetworks
                for (net in networks) {
                    val caps = cm.getNetworkCapabilities(net) ?: continue
                    if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) hasVpn = true
                    if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) hasWifi = true
                }
            }
        }
        return buildEnvironmentDiagnostic(hasVpn, hasWifi, detectedHost, pairingPort, connectPort)
    }
}
