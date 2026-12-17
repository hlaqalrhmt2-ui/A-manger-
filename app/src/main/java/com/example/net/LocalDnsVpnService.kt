package com.example.net

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.WifiDnsPreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import java.util.Collections
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

data class DnsVpnRuntimeStatus(
    val isRunning: Boolean = false,
    val preset: WifiDnsPreset = WifiDnsPreset.CLOUDFLARE,
    val upstreamIp: String = "1.1.1.1",
    val queriesResolved: Long = 0L
)

/**
 * Reliable Split-Tunnel DNS-Only Local VpnService (no Root required):
 * 1) Excludes this app (`addDisallowedApplication`) and binds physical `underlyingNetworks`
 *    so OS internet validation & app sockets never loop or drop connectivity.
 * 2) Routes ONLY virtual DNS endpoint `10.111.222.2/32` (`allowBypass()`), leaving all
 *    game/video/browser traffic directly on the fast physical Wi-Fi / 5G interface.
 * 3) Resolves via Protected UDP-53 + Direct DNS-over-HTTPS (RFC 8484 over port 443) fallback
 *    + in-memory TTL response cache so carrier UDP-53 blocks never disconnect the internet.
 */
class LocalDnsVpnService : VpnService() {

    private var vpnInterface: ParcelFileDescriptor? = null
    private val running = AtomicBoolean(false)
    private var readerThread: Thread? = null
    private var queryExecutor: ExecutorService? = null
    private val writeLock = Any()
    private val queryCounter = AtomicLong(0L)

    @Volatile
    private var activePreset: WifiDnsPreset = WifiDnsPreset.CLOUDFLARE

    @Volatile
    private var activeUpstreamIp: String = WifiDnsPreset.CLOUDFLARE.ipPrimary

    @Volatile
    private var activePhysicalNetwork: Network? = null

    private data class CachedDnsEntry(
        val responseWithoutTxId: ByteArray,
        val expiresAtMs: Long
    )

    private val dnsCache: MutableMap<String, CachedDnsEntry> = Collections.synchronizedMap(
        object : LinkedHashMap<String, CachedDnsEntry>(128, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedDnsEntry>?): Boolean {
                return size > 256
            }
        }
    )

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopTunnel()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START, null -> {
                val presetName = intent?.getStringExtra(EXTRA_DNS_PRESET)
                val preset = presetName?.let {
                    runCatching { WifiDnsPreset.valueOf(it) }.getOrNull()
                } ?: WifiDnsPreset.CLOUDFLARE
                activePreset = preset
                activeUpstreamIp = preset.ipPrimary
                dnsCache.clear()
                startForegroundNotification(preset)
                startOrRestartTunnel()
            }
        }
        return START_STICKY
    }

    override fun onRevoke() {
        stopTunnel()
        stopSelf()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopTunnel()
        super.onDestroy()
    }

    private fun startForegroundNotification(preset: WifiDnsPreset) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "A Manager DNS Shield",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "DNS-only local accelerator with DoH fallback"
                setShowBadge(false)
            }
            nm.createNotificationChannel(ch)
        }

        val openIntent = PendingIntent.getActivity(
            this,
            101,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            102,
            Intent(this, LocalDnsVpnService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("A Manager • DNS ${preset.badge}")
            .setContentText("مسرّع DNS المحلي نشط (${preset.ipPrimary}) عبر UDP + DoH الآمن")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openIntent)
            .addAction(0, "إيقاف DNS", stopIntent)
            .build()

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIF_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIF_ID, notification)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun findActivePhysicalNetwork(): Network? {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return null
        val candidates = cm.allNetworks.filter { net ->
            val caps = cm.getNetworkCapabilities(net) ?: return@filter false
            !caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }
        return candidates.firstOrNull { net ->
            cm.getNetworkCapabilities(net)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        } ?: candidates.firstOrNull()
    }

    private fun startOrRestartTunnel() {
        val physNet = findActivePhysicalNetwork()
        activePhysicalNetwork = physNet

        if (running.get() && vpnInterface != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1 && physNet != null) {
                runCatching { setUnderlyingNetworks(arrayOf(physNet)) }
            }
            _runtimeStatus.value = DnsVpnRuntimeStatus(
                isRunning = true,
                preset = activePreset,
                upstreamIp = activeUpstreamIp,
                queriesResolved = queryCounter.get()
            )
            return
        }

        stopTunnel()
        activePhysicalNetwork = physNet

        val pfd = runCatching {
            Builder().apply {
                setSession("A Manager DNS")
                addAddress(VIRTUAL_LOCAL_IP, 30)
                addRoute(VIRTUAL_DNS_IP, 32)
                addDnsServer(VIRTUAL_DNS_IP)
                setMtu(1500)
                allowBypass()
                // Critical: exclude own app so DoH/UDP upstream forwarding uses physical network directly
                runCatching { addDisallowedApplication(packageName) }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1 && physNet != null) {
                    runCatching { setUnderlyingNetworks(arrayOf(physNet)) }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    setMetered(false)
                }
            }.establish()
        }.getOrNull()

        if (pfd == null) {
            _runtimeStatus.value = DnsVpnRuntimeStatus(isRunning = false)
            stopSelf()
            return
        }

        vpnInterface = pfd
        running.set(true)
        queryExecutor = Executors.newCachedThreadPool()
        _runtimeStatus.value = DnsVpnRuntimeStatus(
            isRunning = true,
            preset = activePreset,
            upstreamIp = activeUpstreamIp,
            queriesResolved = queryCounter.get()
        )

        readerThread = Thread({
            runPacketLoop(pfd)
        }, "amanager-dns-tun").apply {
            isDaemon = true
            start()
        }
    }

    private fun runPacketLoop(pfd: ParcelFileDescriptor) {
        val input = FileInputStream(pfd.fileDescriptor)
        val output = FileOutputStream(pfd.fileDescriptor)
        val buffer = ByteArray(2048)

        while (running.get()) {
            val len = runCatching { input.read(buffer) }.getOrDefault(-1)
            if (len < 0) break
            if (len < 28) continue

            val version = (buffer[0].toInt() ushr 4) and 0x0F
            if (version != 4) continue
            val ihl = (buffer[0].toInt() and 0x0F) * 4
            if (ihl < 20 || len < ihl + 8) continue

            val protocol = buffer[9].toInt() and 0xFF
            if (protocol != 17) continue // UDP only

            val dstPort = ((buffer[ihl + 2].toInt() and 0xFF) shl 8) or (buffer[ihl + 3].toInt() and 0xFF)
            if (dstPort != 53) continue

            val requestCopy = buffer.copyOf(len)
            queryExecutor?.execute {
                handleDnsUdpPacket(requestCopy, ihl, output)
            }
        }
    }

    private fun handleDnsUdpPacket(reqPacket: ByteArray, ihl: Int, tunOut: FileOutputStream) {
        if (!running.get()) return
        val payloadOffset = ihl + 8
        val payloadLen = reqPacket.size - payloadOffset
        if (payloadLen < 12) return

        val queryPayload = reqPacket.copyOfRange(payloadOffset, reqPacket.size)
        val dnsResponse = resolveDnsWithCacheAndDohFallback(queryPayload)
            ?: buildFastServfailPayload(queryPayload)
            ?: return

        val respPacket = buildIpv4UdpResponse(reqPacket, ihl, dnsResponse) ?: return

        synchronized(writeLock) {
            if (running.get()) {
                runCatching { tunOut.write(respPacket) }
            }
        }

        val count = queryCounter.incrementAndGet()
        _runtimeStatus.value = DnsVpnRuntimeStatus(
            isRunning = true,
            preset = activePreset,
            upstreamIp = activeUpstreamIp,
            queriesResolved = count
        )
    }

    private fun resolveDnsWithCacheAndDohFallback(queryPayload: ByteArray): ByteArray? {
        val cacheKey = extractDnsCacheKey(queryPayload)
        val now = System.currentTimeMillis()
        if (cacheKey != null) {
            val hit = dnsCache[cacheKey]
            if (hit != null && hit.expiresAtMs > now && hit.responseWithoutTxId.size >= 12) {
                val cloned = hit.responseWithoutTxId.copyOf()
                cloned[0] = queryPayload[0]
                cloned[1] = queryPayload[1]
                return cloned
            }
        }

        val (secondaryIp, dohUrl, secondaryDohUrl) = when (activePreset) {
            WifiDnsPreset.CLOUDFLARE -> Triple("1.0.0.1", "https://1.1.1.1/dns-query", "https://1.0.0.1/dns-query")
            WifiDnsPreset.GOOGLE -> Triple("8.8.4.4", "https://dns.google/dns-query", "https://8.8.8.8/dns-query")
            WifiDnsPreset.ADGUARD -> Triple("94.140.15.15", "https://dns.adguard-dns.com/dns-query", "https://1.1.1.1/dns-query")
            WifiDnsPreset.QUAD9 -> Triple("149.112.112.112", "https://dns.quad9.net:5053/dns-query", "https://1.1.1.1/dns-query")
        }

        val resolved =
            querySingleUdpResolver(activeUpstreamIp, queryPayload)
                ?: queryViaDoh(dohUrl, queryPayload)
                ?: querySingleUdpResolver(secondaryIp, queryPayload)
                ?: queryViaDoh(secondaryDohUrl, queryPayload)
                ?: querySingleUdpResolver("8.8.8.8", queryPayload)

        if (resolved != null && resolved.size >= 12 && cacheKey != null) {
            val rcode = resolved[3].toInt() and 0x0F
            if (rcode == 0 || rcode == 3) {
                dnsCache[cacheKey] = CachedDnsEntry(
                    responseWithoutTxId = resolved.copyOf(),
                    expiresAtMs = now + 45_000L
                )
            }
        }
        return resolved
    }

    private fun querySingleUdpResolver(resolverIp: String, queryPayload: ByteArray): ByteArray? {
        return runCatching {
            val addr = parseNumericIpv4(resolverIp) ?: InetAddress.getByName(resolverIp)
            DatagramSocket().use { socket ->
                val phys = activePhysicalNetwork ?: findActivePhysicalNetwork()
                if (phys != null) {
                    runCatching { phys.bindSocket(socket) }
                }
                if (!protect(socket)) return@use null
                socket.soTimeout = 1100
                val outDgram = DatagramPacket(queryPayload, 0, queryPayload.size, addr, 53)
                socket.send(outDgram)

                val recvBuf = ByteArray(1500)
                val inDgram = DatagramPacket(recvBuf, recvBuf.size)
                socket.receive(inDgram)
                if (inDgram.length >= 12) recvBuf.copyOf(inDgram.length) else null
            }
        }.getOrNull()
    }

    private fun queryViaDoh(dohEndpoint: String, queryPayload: ByteArray): ByteArray? {
        return runCatching {
            val url = URL(dohEndpoint)
            val phys = activePhysicalNetwork ?: findActivePhysicalNetwork()
            val conn = (if (phys != null) phys.openConnection(url) else url.openConnection()) as HttpURLConnection
            conn.apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 2000
                readTimeout = 2200
                useCaches = false
                setRequestProperty("Content-Type", "application/dns-message")
                setRequestProperty("Accept", "application/dns-message")
                setFixedLengthStreamingMode(queryPayload.size)
            }
            conn.outputStream.use { out ->
                out.write(queryPayload)
                out.flush()
            }
            if (conn.responseCode in 200..299) {
                val bytes = conn.inputStream.use { it.readBytes() }
                conn.disconnect()
                if (bytes.size >= 12) bytes else null
            } else {
                conn.disconnect()
                null
            }
        }.getOrNull()
    }

    private fun parseNumericIpv4(ip: String): InetAddress? {
        val parts = ip.split('.')
        if (parts.size != 4) return null
        val bytes = ByteArray(4)
        for (i in 0 until 4) {
            val v = parts[i].toIntOrNull() ?: return null
            if (v !in 0..255) return null
            bytes[i] = v.toByte()
        }
        return runCatching { InetAddress.getByAddress(bytes) }.getOrNull()
    }

    private fun extractDnsCacheKey(queryPayload: ByteArray): String? {
        if (queryPayload.size <= 16) return null
        val qdCount = ((queryPayload[4].toInt() and 0xFF) shl 8) or (queryPayload[5].toInt() and 0xFF)
        if (qdCount != 1) return null
        val sb = StringBuilder(48)
        var pos = 12
        while (pos < queryPayload.size) {
            val labelLen = queryPayload[pos].toInt() and 0xFF
            pos++
            if (labelLen == 0) break
            if (labelLen > 63 || pos + labelLen > queryPayload.size) return null
            if (sb.isNotEmpty()) sb.append('.')
            for (k in 0 until labelLen) {
                sb.append((queryPayload[pos + k].toInt() and 0xFF).toChar().lowercaseChar())
            }
            pos += labelLen
        }
        if (pos + 4 > queryPayload.size) return null
        val qType = ((queryPayload[pos].toInt() and 0xFF) shl 8) or (queryPayload[pos + 1].toInt() and 0xFF)
        val qClass = ((queryPayload[pos + 2].toInt() and 0xFF) shl 8) or (queryPayload[pos + 3].toInt() and 0xFF)
        sb.append('#').append(qType).append('#').append(qClass)
        return sb.toString()
    }

    private fun buildFastServfailPayload(queryPayload: ByteArray): ByteArray? {
        if (queryPayload.size < 12) return null
        val resp = queryPayload.copyOf()
        resp[2] = ((queryPayload[2].toInt() and 0x01) or 0x80).toByte() // QR=1, preserve RD
        resp[3] = 0x82.toByte() // RA=1, RCODE=2 (SERVFAIL)
        // Clear Answer/Authority/Additional counts
        for (i in 6 until 12) resp[i] = 0
        return resp
    }

    private fun stopTunnel() {
        running.set(false)
        runCatching { vpnInterface?.close() }
        vpnInterface = null
        runCatching { queryExecutor?.shutdownNow() }
        queryExecutor = null
        readerThread?.interrupt()
        readerThread = null
        _runtimeStatus.value = DnsVpnRuntimeStatus(
            isRunning = false,
            preset = activePreset,
            upstreamIp = activeUpstreamIp,
            queriesResolved = queryCounter.get()
        )
        @Suppress("DEPRECATION")
        runCatching { stopForeground(true) }
    }

    companion object {
        const val ACTION_START = "com.example.net.START_DNS_VPN"
        const val ACTION_STOP = "com.example.net.STOP_DNS_VPN"
        const val EXTRA_DNS_PRESET = "extra_dns_preset"
        private const val VIRTUAL_LOCAL_IP = "10.111.222.1"
        private const val VIRTUAL_DNS_IP = "10.111.222.2"
        private const val CHANNEL_ID = "a_manager_dns_vpn"
        private const val NOTIF_ID = 4109

        private val _runtimeStatus = MutableStateFlow(DnsVpnRuntimeStatus())
        val runtimeStatus: StateFlow<DnsVpnRuntimeStatus> = _runtimeStatus.asStateFlow()

        fun start(context: Context, preset: WifiDnsPreset) {
            val intent = Intent(context, LocalDnsVpnService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_DNS_PRESET, preset.name)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching { context.startForegroundService(intent) }
            } else {
                runCatching { context.startService(intent) }
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, LocalDnsVpnService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }

        /**
         * Builds a valid IPv4 + UDP DNS response packet with swapped src/dst IPs & ports
         * and computed IPv4 + UDP checksums. Exposed internal for Robolectric unit tests.
         */
        internal fun buildIpv4UdpResponse(
            reqPacket: ByteArray,
            reqIhl: Int,
            dnsPayload: ByteArray
        ): ByteArray? {
            if (reqPacket.size < reqIhl + 8) return null
            val ipHeaderLen = 20
            val udpLen = 8 + dnsPayload.size
            val totalLen = ipHeaderLen + udpLen
            if (totalLen > 65535) return null

            val pkt = ByteArray(totalLen)
            pkt[0] = 0x45.toByte()
            pkt[1] = 0x00
            pkt[2] = ((totalLen ushr 8) and 0xFF).toByte()
            pkt[3] = (totalLen and 0xFF).toByte()
            pkt[4] = reqPacket[4]
            pkt[5] = reqPacket[5]
            pkt[6] = 0x40
            pkt[7] = 0x00
            pkt[8] = 64
            pkt[9] = 17
            pkt[10] = 0
            pkt[11] = 0
            System.arraycopy(reqPacket, 16, pkt, 12, 4)
            System.arraycopy(reqPacket, 12, pkt, 16, 4)

            val ipCsum = computeChecksum(pkt, 0, ipHeaderLen)
            pkt[10] = ((ipCsum ushr 8) and 0xFF).toByte()
            pkt[11] = (ipCsum and 0xFF).toByte()

            pkt[20] = reqPacket[reqIhl + 2]
            pkt[21] = reqPacket[reqIhl + 3]
            pkt[22] = reqPacket[reqIhl]
            pkt[23] = reqPacket[reqIhl + 1]
            pkt[24] = ((udpLen ushr 8) and 0xFF).toByte()
            pkt[25] = (udpLen and 0xFF).toByte()
            pkt[26] = 0
            pkt[27] = 0

            System.arraycopy(dnsPayload, 0, pkt, 28, dnsPayload.size)

            val udpCsum = computeUdpChecksum(pkt, 12, 16, 20, udpLen)
            pkt[26] = ((udpCsum ushr 8) and 0xFF).toByte()
            pkt[27] = (udpCsum and 0xFF).toByte()
            return pkt
        }

        private fun computeChecksum(buf: ByteArray, offset: Int, length: Int): Int {
            var sum = 0L
            var i = offset
            val end = offset + length
            while (i + 1 < end) {
                val word = ((buf[i].toInt() and 0xFF) shl 8) or (buf[i + 1].toInt() and 0xFF)
                sum += word
                i += 2
            }
            if (i < end) {
                sum += ((buf[i].toInt() and 0xFF) shl 8)
            }
            while ((sum ushr 16) != 0L) {
                sum = (sum and 0xFFFF) + (sum ushr 16)
            }
            return (sum.inv() and 0xFFFF).toInt()
        }

        private fun computeUdpChecksum(
            pkt: ByteArray,
            srcIpOffset: Int,
            dstIpOffset: Int,
            udpOffset: Int,
            udpLen: Int
        ): Int {
            var sum = 0L
            for (i in 0 until 4 step 2) {
                sum += ((pkt[srcIpOffset + i].toInt() and 0xFF) shl 8) or (pkt[srcIpOffset + i + 1].toInt() and 0xFF)
                sum += ((pkt[dstIpOffset + i].toInt() and 0xFF) shl 8) or (pkt[dstIpOffset + i + 1].toInt() and 0xFF)
            }
            sum += 17L
            sum += udpLen.toLong()

            var i = udpOffset
            val end = udpOffset + udpLen
            while (i + 1 < end) {
                val word = ((pkt[i].toInt() and 0xFF) shl 8) or (pkt[i + 1].toInt() and 0xFF)
                sum += word
                i += 2
            }
            if (i < end) {
                sum += ((pkt[i].toInt() and 0xFF) shl 8)
            }
            while ((sum ushr 16) != 0L) {
                sum = (sum and 0xFFFF) + (sum ushr 16)
            }
            val result = (sum.inv() and 0xFFFF).toInt()
            return if (result == 0) 0xFFFF else result
        }
    }
}
