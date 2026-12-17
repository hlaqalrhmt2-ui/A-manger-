package com.example.net

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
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
import java.net.InetAddress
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
 * Lightweight DNS-only Local VpnService (no Root required):
 * Routes ONLY virtual DNS endpoint (`10.111.222.2/32`) through the TUN interface so regular
 * game/video TCP & UDP packets bypass VPN overhead completely while all DNS queries resolve
 * directly via Cloudflare (1.1.1.1), Google (8.8.8.8), AdGuard, or Quad9.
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
                description = "DNS-only local accelerator for lower latency"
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
            .setContentText("مسرّع DNS المحلي نشط (${preset.ipPrimary}) بدون إبطاء السرعة")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openIntent)
            .addAction(0, "إيقاف DNS", stopIntent)
            .build()

        runCatching { startForeground(NOTIF_ID, notification) }
    }

    private fun startOrRestartTunnel() {
        if (running.get() && vpnInterface != null) {
            _runtimeStatus.value = DnsVpnRuntimeStatus(
                isRunning = true,
                preset = activePreset,
                upstreamIp = activeUpstreamIp,
                queriesResolved = queryCounter.get()
            )
            return
        }

        stopTunnel()
        val pfd = runCatching {
            Builder().apply {
                setSession("A Manager DNS")
                addAddress(VIRTUAL_LOCAL_IP, 30)
                addRoute(VIRTUAL_DNS_IP, 32)
                addDnsServer(VIRTUAL_DNS_IP)
                setMtu(1500)
                allowBypass()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    setMetered(false)
                }
            }.establish()
        }.getOrNull()

        if (pfd == null) {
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
        val udpOffset = ihl
        val payloadOffset = udpOffset + 8
        val payloadLen = reqPacket.size - payloadOffset
        if (payloadLen <= 0) return

        val dnsResponse = forwardDnsQuery(reqPacket, payloadOffset, payloadLen) ?: return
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

    private fun forwardDnsQuery(reqPacket: ByteArray, payloadOffset: Int, payloadLen: Int): ByteArray? {
        val primaryIp = activeUpstreamIp
        val fallbackIp = when (activePreset) {
            WifiDnsPreset.CLOUDFLARE -> "1.0.0.1"
            WifiDnsPreset.GOOGLE -> "8.8.4.4"
            WifiDnsPreset.ADGUARD -> "94.140.15.15"
            WifiDnsPreset.QUAD9 -> "149.112.112.112"
        }
        return querySingleResolver(primaryIp, reqPacket, payloadOffset, payloadLen)
            ?: querySingleResolver(fallbackIp, reqPacket, payloadOffset, payloadLen)
    }

    private fun querySingleResolver(
        resolverIp: String,
        reqPacket: ByteArray,
        payloadOffset: Int,
        payloadLen: Int
    ): ByteArray? {
        return runCatching {
            DatagramSocket().use { socket ->
                if (!protect(socket)) return@use null
                socket.soTimeout = 2400
                val upstreamAddr = InetAddress.getByName(resolverIp)
                val outDgram = DatagramPacket(reqPacket, payloadOffset, payloadLen, upstreamAddr, 53)
                socket.send(outDgram)

                val recvBuf = ByteArray(1500)
                val inDgram = DatagramPacket(recvBuf, recvBuf.size)
                socket.receive(inDgram)
                recvBuf.copyOf(inDgram.length)
            }
        }.getOrNull()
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
            // IPv4 header
            pkt[0] = 0x45.toByte() // Version 4, IHL 5 (20 bytes)
            pkt[1] = 0x00
            pkt[2] = ((totalLen ushr 8) and 0xFF).toByte()
            pkt[3] = (totalLen and 0xFF).toByte()
            pkt[4] = reqPacket[4]
            pkt[5] = reqPacket[5]
            pkt[6] = 0x40 // Don't Fragment
            pkt[7] = 0x00
            pkt[8] = 64 // TTL
            pkt[9] = 17 // UDP
            pkt[10] = 0
            pkt[11] = 0
            // Swap src (12..15) and dst (16..19) IPv4 addresses
            System.arraycopy(reqPacket, 16, pkt, 12, 4)
            System.arraycopy(reqPacket, 12, pkt, 16, 4)

            val ipCsum = computeChecksum(pkt, 0, ipHeaderLen)
            pkt[10] = ((ipCsum ushr 8) and 0xFF).toByte()
            pkt[11] = (ipCsum and 0xFF).toByte()

            // UDP header: swap src port and dst port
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
            // Pseudo-header: srcIP + dstIP + proto(17) + udpLen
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
