package com.example.data

import android.annotation.SuppressLint
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.math.BigInteger
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyPair
import java.security.PrivateKey
import java.security.PublicKey
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import java.util.Arrays
import java.util.Date
import javax.net.ssl.KeyManager
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManager
import javax.net.ssl.X509KeyManager
import javax.net.ssl.X509TrustManager

/**
 * Pure-Kotlin Android ADB Wire Protocol & Mutual-TLS Client:
 * - Constructs real ADB transport frames (`CNXN`, `AUTH`, `OPEN`, `WRTE`, `OKAY`, `CLSE`)
 * - Encodes AOSP 524-byte `RSAPublicKey` payload + Base64 `" AManager@android\u0000"`
 * - Signs 20-byte ADB AUTH tokens using standard SHA-1 DigestInfo PKCS#1 v1.5 RSA signature
 * - Builds a pure Kotlin ASN.1 DER self-signed X.509 certificate for Android 11+ mutual-TLS `_adb-tls-connect._tcp.`
 */
class AdbProtocolClient(private val keyPair: KeyPair) {

    data class AdbPacket(
        val command: Int,
        val arg0: Int,
        val arg1: Int,
        val data: ByteArray
    )

    private val lock = Any()
    private var activeSocket: Socket? = null
    private var input: DataInputStream? = null
    private var output: OutputStream? = null
    private var maxPayloadSize: Int = 256 * 1024
    private var nextStreamId: Int = 1

    val isConnected: Boolean
        get() = synchronized(lock) {
            val s = activeSocket
            s != null && s.isConnected && !s.isClosed
        }

    fun close() {
        synchronized(lock) {
            runCatching { activeSocket?.close() }
            activeSocket = null
            input = null
            output = null
        }
    }

    /**
     * Connects to an ADB daemon on [host]:[port] (either plain TCP like 127.0.0.1:5555 or
     * TLS-wrapped Android 11+ Wireless Debugging connect port) and performs full `CNXN`/`AUTH` handshake.
     */
    fun connectAndAuthenticate(
        host: String,
        port: Int,
        useTls: Boolean,
        timeoutMs: Int = 3500
    ): Pair<Boolean, String> = synchronized(lock) {
        if (!useTls) {
            return performHandshake(host, port, directTls = false, allowStlsUpgrade = true, timeoutMs = timeoutMs)
        }
        // Android 11-16 Wireless Debugging (`_adb-tls-connect._tcp.`) expects plain CNXN first, then STLS upgrade.
        val stlsAttempt = performHandshake(host, port, directTls = false, allowStlsUpgrade = true, timeoutMs = timeoutMs)
        if (stlsAttempt.first) return stlsAttempt
        // Fallback for OEM daemons expecting immediate TLS wrapper before CNXN.
        return performHandshake(host, port, directTls = true, allowStlsUpgrade = false, timeoutMs = timeoutMs)
    }

    private fun performHandshake(
        host: String,
        port: Int,
        directTls: Boolean,
        allowStlsUpgrade: Boolean,
        timeoutMs: Int
    ): Pair<Boolean, String> {
        close()
        return runCatching {
            var socket: Socket = if (directTls) {
                createMutualTlsSocket(host, port, timeoutMs)
            } else {
                Socket().apply {
                    connect(InetSocketAddress(host, port), timeoutMs)
                    soTimeout = timeoutMs
                }
            }
            activeSocket = socket
            var dis = DataInputStream(socket.getInputStream())
            var os = socket.getOutputStream()
            input = dis
            output = os

            // Send CNXN banner
            val banner = "host::features=shell_v2,cmd,stat_v2,ls_v2\u0000".toByteArray(Charsets.UTF_8)
            writePacket(os, CMD_CNXN, ADB_VERSION, MAX_DATA, banner)

            var sentSignature = false
            var sentPubKey = false
            var didStlsUpgrade = false

            // Loop up to 8 handshake frames (supports STLS + AUTH + CNXN)
            for (step in 0 until 8) {
                val pkt = readPacket(dis)
                when (pkt.command) {
                    CMD_STLS -> {
                        if (!allowStlsUpgrade || didStlsUpgrade) {
                            close()
                            return@runCatching false to "Unexpected STLS frame from adbd"
                        }
                        didStlsUpgrade = true
                        // Echo STLS frame to confirm StartTLS upgrade before wrapping socket in mutual TLS
                        writePacket(os, CMD_STLS, STLS_VERSION, 0, ByteArray(0))
                        val tlsSocket = wrapSocketWithMutualTls(socket, host, port, timeoutMs.coerceAtLeast(5000))
                        socket = tlsSocket
                        activeSocket = tlsSocket
                        dis = DataInputStream(tlsSocket.getInputStream())
                        os = tlsSocket.getOutputStream()
                        input = dis
                        output = os
                        // Android 11-16 adbd sends CNXN over the mutual TLS stream after TLS handshake completes
                        socket.soTimeout = 10_000
                    }
                    CMD_CNXN -> {
                        maxPayloadSize = pkt.arg1.coerceIn(4096, MAX_DATA)
                        val modeTag = if (didStlsUpgrade) "STLS" else if (directTls) "TLS" else "TCP"
                        return@runCatching true to "ADB handshake authenticated ($host:$port via $modeTag)"
                    }
                    CMD_AUTH -> {
                        if (pkt.arg0 == AUTH_TYPE_TOKEN) {
                            if (!sentSignature) {
                                sentSignature = true
                                val sig = signAdbToken(pkt.data, keyPair.private)
                                writePacket(os, CMD_AUTH, AUTH_TYPE_SIGNATURE, 0, sig)
                            } else if (!sentPubKey) {
                                sentPubKey = true
                                val pubBlob = encodeAdbPublicKeyBase64(keyPair.public, "AManager@android")
                                writePacket(os, CMD_AUTH, AUTH_TYPE_RSAPUBLICKEY, 0, pubBlob)
                                // Give user up to 12s to tap "Allow" if device pops up wireless trust dialog
                                socket.soTimeout = 12_000
                            } else {
                                close()
                                return@runCatching false to "ADB key rejected by device"
                            }
                        } else {
                            close()
                            return@runCatching false to "Unexpected ADB AUTH subtype ${pkt.arg0}"
                        }
                    }
                    else -> {
                        // Ignore unexpected frame while waiting
                    }
                }
            }
            close()
            false to "ADB authentication timed out"
        }.getOrElse { err ->
            close()
            false to (err.message ?: "ADB connection error")
        }
    }

    /**
     * Executes a shell command over the authenticated ADB session using `OPEN("shell:<cmd>")`.
     */
    fun execShell(command: String, timeoutMs: Long = 3500L): Pair<Boolean, String> = synchronized(lock) {
        val dis = input ?: return false to ""
        val os = output ?: return false to ""
        val sock = activeSocket ?: return false to ""
        if (sock.isClosed || !sock.isConnected) {
            close()
            return false to ""
        }

        val localId = nextStreamId++
        var remoteId = 0
        val outBuf = ByteArrayOutputStream()

        return runCatching {
            sock.soTimeout = timeoutMs.toInt().coerceIn(800, 15_000)
            val svc = "shell:$command\u0000".toByteArray(Charsets.UTF_8)
            writePacket(os, CMD_OPEN, localId, 0, svc)

            val deadlineMs = System.currentTimeMillis() + timeoutMs.coerceIn(800L, 15_000L)
            while (System.currentTimeMillis() < deadlineMs) {
                val pkt = readPacket(dis)
                when (pkt.command) {
                    CMD_OKAY -> {
                        if (pkt.arg1 == localId && remoteId == 0) {
                            remoteId = pkt.arg0
                        }
                    }
                    CMD_WRTE -> {
                        if (pkt.arg1 == localId) {
                            if (remoteId == 0) remoteId = pkt.arg0
                            if (outBuf.size() < 512_000) {
                                outBuf.write(pkt.data)
                            }
                            writePacket(os, CMD_OKAY, localId, remoteId, ByteArray(0))
                        }
                    }
                    CMD_CLSE -> {
                        if (pkt.arg1 == localId || (remoteId != 0 && pkt.arg0 == remoteId)) {
                            writePacket(os, CMD_CLSE, localId, remoteId, ByteArray(0))
                            break
                        }
                    }
                    CMD_CNXN -> {
                        maxPayloadSize = pkt.arg1.coerceIn(4096, MAX_DATA)
                    }
                }
            }
            true to outBuf.toString("UTF-8")
        }.getOrElse { err ->
            if (err !is java.net.SocketTimeoutException) {
                close()
            }
            val partial = outBuf.toString("UTF-8")
            (partial.isNotBlank()) to partial
        }
    }

    @SuppressLint("TrustAllX509TrustManager", "CustomX509TrustManager")
    private fun buildMutualTlsContext(): SSLContext {
        val cert = buildSelfSignedX509Cert(keyPair)
        val km = object : X509KeyManager {
            override fun getClientAliases(keyType: String?, issuers: Array<out java.security.Principal>?) = arrayOf("adb")
            override fun chooseClientAlias(keyType: Array<out String>?, issuers: Array<out java.security.Principal>?, socket: Socket?) = "adb"
            override fun getServerAliases(keyType: String?, issuers: Array<out java.security.Principal>?) = null
            override fun chooseServerAlias(keyType: String?, issuers: Array<out java.security.Principal>?, socket: Socket?) = null
            override fun getCertificateChain(alias: String?) = arrayOf(cert)
            override fun getPrivateKey(alias: String?): PrivateKey = keyPair.private
        }
        val trustAll = arrayOf<TrustManager>(object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<X509Certificate>?, authType: String?) = Unit
            override fun checkServerTrusted(chain: Array<X509Certificate>?, authType: String?) = Unit
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        })
        return SSLContext.getInstance("TLS").apply {
            init(arrayOf<KeyManager>(km), trustAll, java.security.SecureRandom())
        }
    }

    private fun configureTlsProtocols(sock: SSLSocket) {
        runCatching {
            val supported = sock.supportedProtocols.orEmpty()
            if (supported.contains("TLSv1.3")) {
                sock.enabledProtocols = arrayOf("TLSv1.3", "TLSv1.2")
            }
        }
    }

    private fun wrapSocketWithMutualTls(existing: Socket, host: String, port: Int, timeoutMs: Int): SSLSocket {
        val sslCtx = buildMutualTlsContext()
        val sock = sslCtx.socketFactory.createSocket(existing, host, port, true) as SSLSocket
        configureTlsProtocols(sock)
        sock.soTimeout = timeoutMs.coerceAtLeast(4000)
        sock.startHandshake()
        return sock
    }

    private fun createMutualTlsSocket(host: String, port: Int, timeoutMs: Int): SSLSocket {
        val sslCtx = buildMutualTlsContext()
        val sock = sslCtx.socketFactory.createSocket() as SSLSocket
        configureTlsProtocols(sock)
        sock.connect(InetSocketAddress(host, port), timeoutMs)
        sock.soTimeout = timeoutMs
        sock.startHandshake()
        return sock
    }

    private fun writePacket(os: OutputStream, cmd: Int, arg0: Int, arg1: Int, data: ByteArray) {
        val header = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
        header.putInt(cmd)
        header.putInt(arg0)
        header.putInt(arg1)
        header.putInt(data.size)
        header.putInt(checksumBytes(data))
        header.putInt(cmd xor -1)
        os.write(header.array())
        if (data.isNotEmpty()) {
            os.write(data)
        }
        os.flush()
    }

    private fun readPacket(dis: DataInputStream): AdbPacket {
        val hdr = ByteArray(24)
        dis.readFully(hdr)
        val bb = ByteBuffer.wrap(hdr).order(ByteOrder.LITTLE_ENDIAN)
        val cmd = bb.int
        val arg0 = bb.int
        val arg1 = bb.int
        val len = bb.int.coerceIn(0, MAX_DATA)
        bb.int // crc
        val magic = bb.int
        if (magic != (cmd xor -1)) {
            throw IOException("Invalid ADB packet magic")
        }
        val payload = if (len > 0) {
            ByteArray(len).also { dis.readFully(it) }
        } else {
            ByteArray(0)
        }
        return AdbPacket(cmd, arg0, arg1, payload)
    }

    companion object {
        const val CMD_CNXN = 0x4E584E43 // "CNXN"
        const val CMD_AUTH = 0x48545541 // "AUTH"
        const val CMD_OPEN = 0x4E45504F // "OPEN"
        const val CMD_OKAY = 0x59414B4F // "OKAY"
        const val CMD_CLSE = 0x45534C43 // "CLSE"
        const val CMD_WRTE = 0x45545257 // "WRTE"
        const val CMD_STLS = 0x534C5453 // "STLS" (Android 11+ StartTLS upgrade)

        const val AUTH_TYPE_TOKEN = 1
        const val AUTH_TYPE_SIGNATURE = 2
        const val AUTH_TYPE_RSAPUBLICKEY = 3

        const val ADB_VERSION = 0x01000001
        const val STLS_VERSION = 0x01000000
        const val MAX_DATA = 1024 * 1024

        // Standard ADB SHA-1 DigestInfo prefix prepended before RSA PKCS#1 v1.5 signing
        private val ADB_SHA1_PADDING_PREFIX = byteArrayOf(
            0x00, 0x01,
            // 218 bytes of 0xFF filled programmatically below (total 256 bytes = 2048-bit RSA)
            0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e,
            0x03, 0x02, 0x1a, 0x05, 0x00, 0x04, 0x14
        )

        fun checksumBytes(data: ByteArray): Int {
            var sum = 0
            for (b in data) {
                sum += (b.toInt() and 0xFF)
            }
            return sum
        }

        fun signAdbToken(token: ByteArray, privateKey: PrivateKey): ByteArray {
            // Standard ADB signs the raw 20-byte token wrapped in SHA-1 DigestInfo using NONEwithRSA (raw PKCS1)
            val digestInfoHeader = byteArrayOf(
                0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e,
                0x03, 0x02, 0x1a, 0x05, 0x00, 0x04, 0x14
            )
            val payload = ByteArray(digestInfoHeader.size + token.size)
            System.arraycopy(digestInfoHeader, 0, payload, 0, digestInfoHeader.size)
            System.arraycopy(token, 0, payload, digestInfoHeader.size, token.size)
            val sig = Signature.getInstance("NONEwithRSA")
            sig.initSign(privateKey)
            sig.update(payload)
            return sig.sign()
        }

        /**
         * Encodes an RSA-2048 public key into AOSP `RSAPublicKey` 524-byte struct + Base64 `" <label>\u0000"`.
         */
        fun encodeAdbPublicKeyBase64(publicKey: PublicKey, label: String = "AManager@android"): ByteArray {
            val rsa = publicKey as RSAPublicKey
            val modWords = 64 // 2048 / 32
            val modulus = rsa.modulus
            val r32 = BigInteger.ONE.shiftLeft(32)
            val r = BigInteger.ONE.shiftLeft(2048)
            val rr = r.multiply(r).mod(modulus)
            val n0inv = modulus.remainder(r32).modInverse(r32).negate().toLong().toInt()

            val structBuf = ByteBuffer.allocate(524).order(ByteOrder.LITTLE_ENDIAN)
            structBuf.putInt(modWords)
            structBuf.putInt(n0inv)
            structBuf.put(bigIntToLittleEndianWords(modulus, modWords))
            structBuf.put(bigIntToLittleEndianWords(rr, modWords))
            structBuf.putInt(rsa.publicExponent.toInt())

            val b64 = Base64.encodeToString(structBuf.array(), Base64.NO_WRAP)
            return "$b64 $label\u0000".toByteArray(Charsets.UTF_8)
        }

        private fun bigIntToLittleEndianWords(value: BigInteger, words: Int): ByteArray {
            var rem = value
            val base = BigInteger.ONE.shiftLeft(32)
            val buf = ByteBuffer.allocate(words * 4).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until words) {
                val divRem = rem.divideAndRemainder(base)
                buf.putInt(divRem[1].toInt())
                rem = divRem[0]
            }
            return buf.array()
        }

        /**
         * Minimal pure-Kotlin ASN.1 DER self-signed X.509 v3 certificate generator for Mutual-TLS ADB.
         */
        fun buildSelfSignedX509Cert(keyPair: KeyPair): X509Certificate {
            val cnRdn = derSeq(derSet(derSeq(derOid(byteArrayOf(0x55, 0x04, 0x03)), derUtf8("AManagerADB"))))
            val now = System.currentTimeMillis()
            val notBefore = derUtcTime(Date(now - 86_400_000L))
            val notAfter = derUtcTime(Date(now + 10L * 365L * 86_400_000L))
            val validity = derSeq(notBefore, notAfter)
            val sha256WithRsaAlg = derSeq(
                derOid(byteArrayOf(0x2A, 0x86.toByte(), 0x48, 0x86.toByte(), 0xF7.toByte(), 0x0D, 0x01, 0x01, 0x0B)),
                derNull()
            )
            val spki = keyPair.public.encoded // already X.509 SubjectPublicKeyInfo DER

            val versionTag = derContextExplicit(0, derInteger(BigInteger.valueOf(2)))
            val serial = derInteger(BigInteger.valueOf((now and 0x7FFF_FFFFL).coerceAtLeast(1L)))
            val tbsCert = derSeq(versionTag, serial, sha256WithRsaAlg, cnRdn, validity, cnRdn, spki)

            val signer = Signature.getInstance("SHA256withRSA")
            signer.initSign(keyPair.private)
            signer.update(tbsCert)
            val signatureBytes = signer.sign()

            val fullCertDer = derSeq(tbsCert, sha256WithRsaAlg, derBitString(signatureBytes))
            val cf = CertificateFactory.getInstance("X.509")
            return cf.generateCertificate(fullCertDer.inputStream()) as X509Certificate
        }

        private fun derTag(tag: Int, vararg chunks: ByteArray): ByteArray {
            val totalLen = chunks.sumOf { it.size }
            val out = ByteArrayOutputStream()
            out.write(tag)
            when {
                totalLen < 128 -> out.write(totalLen)
                totalLen < 256 -> { out.write(0x81); out.write(totalLen) }
                else -> { out.write(0x82); out.write((totalLen shr 8) and 0xFF); out.write(totalLen and 0xFF) }
            }
            chunks.forEach { out.write(it) }
            return out.toByteArray()
        }

        private fun derSeq(vararg items: ByteArray) = derTag(0x30, *items)
        private fun derSet(vararg items: ByteArray) = derTag(0x31, *items)
        private fun derOid(oidBytes: ByteArray) = derTag(0x06, oidBytes)
        private fun derNull() = byteArrayOf(0x05, 0x00)
        private fun derUtf8(s: String) = derTag(0x0C, s.toByteArray(Charsets.UTF_8))
        private fun derInteger(v: BigInteger) = derTag(0x02, v.toByteArray())
        private fun derBitString(b: ByteArray) = derTag(0x03, byteArrayOf(0x00), b)
        private fun derContextExplicit(idx: Int, inner: ByteArray) = derTag(0xA0 or idx, inner)
        private fun derUtcTime(date: Date): ByteArray {
            val fmt = java.text.SimpleDateFormat("yyMMddHHmmss'Z'", java.util.Locale.US).apply {
                timeZone = java.util.TimeZone.getTimeZone("UTC")
            }
            return derTag(0x17, fmt.format(date).toByteArray(Charsets.US_ASCII))
        }
    }
}
