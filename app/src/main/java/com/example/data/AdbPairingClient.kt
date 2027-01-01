package com.example.data

import android.annotation.SuppressLint
import android.net.ssl.SSLSockets
import android.os.Build
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.IOException
import java.math.BigInteger
import java.net.InetSocketAddress
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyPair
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.Arrays
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.net.ssl.KeyManager
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManager
import javax.net.ssl.X509KeyManager
import javax.net.ssl.X509TrustManager

/**
 * Android 11+ Wireless Debugging Pairing Client (`_adb-tls-pairing._tcp.`):
 * - Mutual TLS 1.3 + `exportKeyingMaterial("adb-label", 64)` concatenated with 6-digit PIN
 * - Pure-Kotlin BoringSSL-compatible Ed25519 SPAKE2 (`"adb pair client"` / `"adb pair server"`)
 * - HKDF-SHA256 -> AES-128-GCM encrypted 8192-byte `PeerInfo` (`ADB_RSA_PUB_KEY`) exchange
 */
class AdbPairingClient(private val keyPair: KeyPair) {

    data class PairingResult(
        val success: Boolean,
        val detailAr: String,
        val detailEn: String,
        val peerGuid: String = ""
    )

    @SuppressLint("TrustAllX509TrustManager", "CustomX509TrustManager")
    fun pairWithDevice(
        host: String,
        port: Int,
        pairingCode: String,
        timeoutMs: Int = 5000
    ): PairingResult {
        val cleanPin = pairingCode.trim()
        if (cleanPin.length != 6 || !cleanPin.all { it.isDigit() }) {
            return PairingResult(
                success = false,
                detailAr = "رمز الاقتران يجب أن يتكون من 6 أرقام بالضبط",
                detailEn = "Pairing code must be exactly 6 digits"
            )
        }

        val cert = AdbProtocolClient.buildSelfSignedX509Cert(keyPair)
        val km = object : X509KeyManager {
            override fun getClientAliases(keyType: String?, issuers: Array<out java.security.Principal>?) = arrayOf("adb")
            override fun chooseClientAlias(keyType: Array<out String>?, issuers: Array<out java.security.Principal>?, socket: java.net.Socket?) = "adb"
            override fun getServerAliases(keyType: String?, issuers: Array<out java.security.Principal>?): Array<String>? = null
            override fun chooseServerAlias(keyType: String?, issuers: Array<out java.security.Principal>?, socket: java.net.Socket?): String? = null
            override fun getCertificateChain(alias: String?): Array<X509Certificate> = arrayOf(cert)
            override fun getPrivateKey(alias: String?): PrivateKey = keyPair.private
        }
        val trustAll = arrayOf<TrustManager>(object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<X509Certificate>?, authType: String?) = Unit
            override fun checkServerTrusted(chain: Array<X509Certificate>?, authType: String?) = Unit
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        })

        return runCatching {
            val sslCtx = SSLContext.getInstance("TLS")
            sslCtx.init(arrayOf<KeyManager>(km), trustAll, SecureRandom())
            (sslCtx.socketFactory.createSocket() as SSLSocket).use { ssl ->
                // Prefer TLS 1.3 for Android 11+ adbd pairing
                runCatching {
                    val supported = ssl.supportedProtocols.orEmpty()
                    if (supported.contains("TLSv1.3")) {
                        ssl.enabledProtocols = arrayOf("TLSv1.3", "TLSv1.2")
                    }
                }
                ssl.connect(InetSocketAddress(host, port), timeoutMs)
                ssl.soTimeout = timeoutMs
                ssl.startHandshake()

                val ekm = exportTlsKeyingMaterial(ssl, "adb-label", null, 64)
                    ?: return@runCatching PairingResult(
                        success = false,
                        detailAr = "تعذر تصدير مفتاح TLS (adb-label) على هذا الإصدار أثناء الاقتران",
                        detailEn = "Failed to export TLS keying material (adb-label) on this OS build"
                    )

                val pinBytes = cleanPin.toByteArray(Charsets.UTF_8)
                val combinedSecret = ByteArray(pinBytes.size + ekm.size)
                System.arraycopy(pinBytes, 0, combinedSecret, 0, pinBytes.size)
                System.arraycopy(ekm, 0, combinedSecret, pinBytes.size, ekm.size)

                val spake = Spake25519Role.createClient(combinedSecret)
                val ourMsg = spake.generateMessage()

                val out = ssl.getOutputStream()
                val dis = DataInputStream(ssl.getInputStream())

                // 1. Exchange SPAKE2_MSG packets
                writePairingPacket(out, PACKET_TYPE_SPAKE2_MSG, ourMsg)
                val serverSpakePkt = readPairingPacket(dis)
                if (serverSpakePkt.type != PACKET_TYPE_SPAKE2_MSG) {
                    return@runCatching PairingResult(
                        success = false,
                        detailAr = "استجابة اقتران غير متوقعة من النظام",
                        detailEn = "Unexpected pairing packet type ${serverSpakePkt.type}"
                    )
                }

                val sharedKey = spake.processPeerMessage(serverSpakePkt.payload)
                val gcmCipher = PairingAes128Gcm(sharedKey)

                // 2. Exchange encrypted PeerInfo (8192 bytes plaintext struct)
                val ourPubPayload = AdbProtocolClient.encodeAdbPublicKeyBase64(keyPair.public, "AManager@android")
                val ourPeerInfo = ByteArray(PEER_INFO_SIZE)
                ourPeerInfo[0] = PEER_INFO_ADB_RSA_PUB_KEY
                val copyLen = minOf(ourPubPayload.size, PEER_INFO_SIZE - 1)
                System.arraycopy(ourPubPayload, 0, ourPeerInfo, 1, copyLen)

                val encryptedOurPeerInfo = gcmCipher.encrypt(ourPeerInfo)
                writePairingPacket(out, PACKET_TYPE_PEER_INFO, encryptedOurPeerInfo)

                val serverPeerPkt = readPairingPacket(dis)
                if (serverPeerPkt.type != PACKET_TYPE_PEER_INFO) {
                    return@runCatching PairingResult(
                        success = false,
                        detailAr = "لم يرسل الجهاز بيانات الاقتران المتبادلة (PeerInfo)",
                        detailEn = "Device did not return PeerInfo packet"
                    )
                }
                val decryptedServerPeer = gcmCipher.decrypt(serverPeerPkt.payload)
                val peerGuid = if (decryptedServerPeer.size > 1) {
                    val endIdx = decryptedServerPeer.indexOf(0.toByte()).let { idx ->
                        if (idx in 1 until decryptedServerPeer.size) idx else minOf(decryptedServerPeer.size, 64)
                    }
                    String(decryptedServerPeer, 1, (endIdx - 1).coerceAtLeast(0), Charsets.UTF_8)
                } else ""

                PairingResult(
                    success = true,
                    detailAr = "تم إقران المفتاح مع الجهاز بنجاح على المنفذ $port!",
                    detailEn = "Device paired successfully on $host:$port!",
                    peerGuid = peerGuid
                )
            }
        }.getOrElse { err ->
            val raw = err.message.orEmpty()
            val closed = raw.contains("ECONNREFUSED", true) ||
                raw.contains("closed", true) ||
                raw.contains("reset", true) ||
                raw.contains("EOF", true)
            PairingResult(
                success = false,
                detailAr = if (closed) {
                    "المنفذ $port أغلق الاتصال ($raw) — أبقِ نافذة رمز الاقتران مفتوحة في خيارات المطور أثناء الإرسال عبر الشريط العائم أو تقسيم الشاشة"
                } else {
                    "فشل اقتران TLS/SPAKE2 على المنفذ $port: $raw"
                },
                detailEn = "Pairing failed on $host:$port ($raw)"
            )
        }
    }

    private fun exportTlsKeyingMaterial(
        sslSocket: SSLSocket,
        label: String,
        context: ByteArray?,
        length: Int
    ): ByteArray? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val res = runCatching {
                SSLSockets.exportKeyingMaterial(sslSocket, label, context, length)
            }.getOrNull()
            if (res != null && res.size == length) return res
        }
        val conscryptClasses = listOf(
            "com.android.org.conscrypt.Conscrypt",
            "org.conscrypt.Conscrypt"
        )
        for (clsName in conscryptClasses) {
            val exported = runCatching {
                val cls = Class.forName(clsName)
                val method = cls.getMethod(
                    "exportKeyingMaterial",
                    SSLSocket::class.java,
                    String::class.java,
                    ByteArray::class.java,
                    Int::class.javaPrimitiveType
                )
                method.invoke(null, sslSocket, label, context, length) as? ByteArray
            }.getOrNull()
            if (exported != null && exported.size == length) return exported
        }
        return null
    }

    data class PairingPacket(val version: Int, val type: Int, val payload: ByteArray)

    private fun writePairingPacket(out: java.io.OutputStream, type: Int, payload: ByteArray) {
        val hdr = ByteBuffer.allocate(6).order(ByteOrder.BIG_ENDIAN)
        hdr.put(PROTOCOL_VERSION.toByte())
        hdr.put(type.toByte())
        hdr.putInt(payload.size)
        out.write(hdr.array())
        out.write(payload)
        out.flush()
    }

    private fun readPairingPacket(dis: DataInputStream): PairingPacket {
        val hdr = ByteArray(6)
        dis.readFully(hdr)
        val bb = ByteBuffer.wrap(hdr).order(ByteOrder.BIG_ENDIAN)
        val version = bb.get().toInt() and 0xFF
        val type = bb.get().toInt() and 0xFF
        val size = bb.int
        if (size < 0 || size > MAX_PAYLOAD_SIZE) {
            throw IOException("Invalid pairing packet size: $size")
        }
        val payload = ByteArray(size)
        dis.readFully(payload)
        return PairingPacket(version, type, payload)
    }

    /**
     * AES-128-GCM session cipher matching AOSP `packages/modules/adb/pairing_auth/aes_128_gcm.cpp`.
     */
    class PairingAes128Gcm(sharedSecret: ByteArray) {
        private val aesKeyBytes: ByteArray = hkdfSha256(
            ikm = sharedSecret,
            salt = null,
            info = "adb pairing_auth aes-128-gcm key".toByteArray(Charsets.US_ASCII),
            length = 16
        )
        private val secretKey = SecretKeySpec(aesKeyBytes, "AES")
        private var encSeq: Long = 0L
        private var decSeq: Long = 0L

        fun encrypt(plaintext: ByteArray): ByteArray {
            val nonce = sequenceNonce(encSeq++)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(128, nonce))
            return cipher.doFinal(plaintext)
        }

        fun decrypt(ciphertext: ByteArray): ByteArray {
            val nonce = sequenceNonce(decSeq++)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, nonce))
            return cipher.doFinal(ciphertext)
        }

        private fun sequenceNonce(seq: Long): ByteArray {
            val buf = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
            buf.putLong(seq)
            buf.putInt(0)
            return buf.array()
        }
    }

    /**
     * Pure-Kotlin BoringSSL-compatible Ed25519 SPAKE2 role (`spake25519.c`).
     * Supports both Alice ("adb pair client") and Bob ("adb pair server") for self-testing.
     */
    class Spake25519Role private constructor(
        private val isAlice: Boolean,
        private val myName: ByteArray,
        private val theirName: ByteArray,
        passwordBytes: ByteArray,
        private val rng: SecureRandom = SecureRandom()
    ) {
        private val passwordScalar: BigInteger
        private val passwordScalarBytes: ByteArray
        private var privateKeyScalar: BigInteger = BigInteger.ZERO
        private var myMessage: ByteArray? = null

        init {
            val sha512 = MessageDigest.getInstance("SHA-512").digest(passwordBytes)
            // Interpret 64-byte hash as 512-bit unsigned little-endian integer mod L
            val fullVal = leBytesToBigInt(sha512)
            passwordScalar = fullVal.mod(ED25519_L)
            passwordScalarBytes = bigIntToLe32(passwordScalar)
        }

        fun generateMessage(): ByteArray {
            val randBytes = ByteArray(64).also { rng.nextBytes(it) }
            privateKeyScalar = leBytesToBigInt(randBytes).mod(ED25519_L)
            if (privateKeyScalar == BigInteger.ZERO) {
                privateKeyScalar = BigInteger.ONE
            }
            val maskPoint = if (isAlice) POINT_M else POINT_N
            val xG = scalarMult(ED25519_B, privateKeyScalar)
            val wMask = scalarMult(maskPoint, passwordScalar)
            val pubPoint = pointAdd(xG, wMask)
            val encoded = encodePoint(pubPoint)
            myMessage = encoded
            return encoded
        }

        fun processPeerMessage(theirMsg: ByteArray): ByteArray {
            val ourMsg = myMessage ?: throw IllegalStateException("Call generateMessage() first")
            if (theirMsg.size != 32) throw IOException("SPAKE2 peer message must be 32 bytes")
            val peerPoint = decodePoint(theirMsg)
            val peerMaskPoint = if (isAlice) POINT_N else POINT_M
            val wPeerMask = scalarMult(peerMaskPoint, passwordScalar)
            val unmasked = pointSub(peerPoint, wPeerMask)
            // Clear cofactor h = 8 directly on the curve point BEFORE multiplying by privateKeyScalar.
            // Reducing (8 * x) mod L breaks cofactor clearing whenever 8 * x >= L, leaving torsion error
            // that causes BoringSSL/adbd PeerInfo decryption to fail.
            val unmasked2 = pointAdd(unmasked, unmasked)
            val unmasked4 = pointAdd(unmasked2, unmasked2)
            val unmasked8 = pointAdd(unmasked4, unmasked4)
            val kPoint = scalarMult(unmasked8, privateKeyScalar)
            val kBytes = encodePoint(kPoint)

            val sha = MessageDigest.getInstance("SHA-512")
            if (isAlice) {
                updateLenPrefixed(sha, myName)
                updateLenPrefixed(sha, theirName)
                updateLenPrefixed(sha, ourMsg)
                updateLenPrefixed(sha, theirMsg)
            } else {
                updateLenPrefixed(sha, theirName)
                updateLenPrefixed(sha, myName)
                updateLenPrefixed(sha, theirMsg)
                updateLenPrefixed(sha, ourMsg)
            }
            updateLenPrefixed(sha, kBytes)
            updateLenPrefixed(sha, passwordScalarBytes)
            return sha.digest().copyOf(32)
        }

        private fun updateLenPrefixed(md: MessageDigest, data: ByteArray) {
            val lenBuf = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
            lenBuf.putLong(data.size.toLong())
            md.update(lenBuf.array())
            md.update(data)
        }

        companion object {
            fun createClient(passwordBytes: ByteArray): Spake25519Role = Spake25519Role(
                isAlice = true,
                myName = "adb pair client".toByteArray(Charsets.US_ASCII),
                theirName = "adb pair server".toByteArray(Charsets.US_ASCII),
                passwordBytes = passwordBytes
            )

            fun createServerForTest(passwordBytes: ByteArray): Spake25519Role = Spake25519Role(
                isAlice = false,
                myName = "adb pair server".toByteArray(Charsets.US_ASCII),
                theirName = "adb pair client".toByteArray(Charsets.US_ASCII),
                passwordBytes = passwordBytes
            )
        }
    }

    companion object {
        private const val PROTOCOL_VERSION = 1
        private const val PACKET_TYPE_SPAKE2_MSG = 0
        private const val PACKET_TYPE_PEER_INFO = 1
        private const val PEER_INFO_SIZE = 8192
        private const val PEER_INFO_ADB_RSA_PUB_KEY: Byte = 0
        private const val MAX_PAYLOAD_SIZE = 16384

        private val ED25519_P = BigInteger.ONE.shiftLeft(255).subtract(BigInteger.valueOf(19L))
        private val ED25519_L = BigInteger.ONE.shiftLeft(252)
            .add(BigInteger("27742317777372353535851937790883648493"))
        private val ED25519_D = BigInteger.valueOf(-121665L)
            .multiply(BigInteger.valueOf(121666L).modInverse(ED25519_P))
            .mod(ED25519_P)
        private val SQRT_M1 = BigInteger.valueOf(2L)
            .modPow(ED25519_P.subtract(BigInteger.ONE).shiftRight(2), ED25519_P)

        private data class EdPoint(
            val x: BigInteger,
            val y: BigInteger,
            val z: BigInteger = BigInteger.ONE,
            val t: BigInteger = x.multiply(y).mod(ED25519_P)
        )

        private val ED25519_NEUTRAL = EdPoint(BigInteger.ZERO, BigInteger.ONE, BigInteger.ONE, BigInteger.ZERO)

        private val ED25519_B = EdPoint(
            x = BigInteger("15112221349535400772501151409588531511454012693041857206046113283949847762202"),
            y = BigInteger("46316835694926478169428394003475163141307993866256225615783033603165251855960")
        )

        // BoringSSL compressed M & N points
        private val POINT_M = decodePoint(
            byteArrayOf(
                0x5a, 0xda.toByte(), 0x7e, 0x4b, 0xf6.toByte(), 0xdd.toByte(), 0xd9.toByte(), 0xad.toByte(),
                0xb6.toByte(), 0x62, 0x6d, 0x32, 0x13, 0x1c, 0x6b, 0x5c,
                0x51, 0xa1.toByte(), 0xe3.toByte(), 0x47, 0xa3.toByte(), 0x47, 0x8f.toByte(), 0x53,
                0xcf.toByte(), 0xcf.toByte(), 0x44, 0x1b, 0x88.toByte(), 0xee.toByte(), 0xd1.toByte(), 0x2e
            )
        )

        private val POINT_N = decodePoint(
            byteArrayOf(
                0x10, 0xe3.toByte(), 0xdf.toByte(), 0x0a, 0xe3.toByte(), 0x7d, 0x8e.toByte(), 0x7a,
                0x99.toByte(), 0xb5.toByte(), 0xfe.toByte(), 0x74, 0xb4.toByte(), 0x46, 0x72, 0x10,
                0x3d, 0xbd.toByte(), 0xdc.toByte(), 0xbd.toByte(), 0x06, 0xaf.toByte(), 0x68, 0x0d,
                0x71, 0x32, 0x9a.toByte(), 0x11, 0x69, 0x3b, 0xc7.toByte(), 0x78
            )
        )

        private fun pointAdd(p: EdPoint, q: EdPoint): EdPoint {
            val a = p.y.subtract(p.x).multiply(q.y.subtract(q.x)).mod(ED25519_P)
            val b = p.y.add(p.x).multiply(q.y.add(q.x)).mod(ED25519_P)
            val c = p.t.multiply(BigInteger.valueOf(2L)).multiply(ED25519_D).multiply(q.t).mod(ED25519_P)
            val d = p.z.multiply(BigInteger.valueOf(2L)).multiply(q.z).mod(ED25519_P)
            val e = b.subtract(a).mod(ED25519_P)
            val f = d.subtract(c).mod(ED25519_P)
            val g = d.add(c).mod(ED25519_P)
            val h = b.add(a).mod(ED25519_P)
            return EdPoint(
                x = e.multiply(f).mod(ED25519_P),
                y = g.multiply(h).mod(ED25519_P),
                z = f.multiply(g).mod(ED25519_P),
                t = e.multiply(h).mod(ED25519_P)
            )
        }

        private fun pointSub(p: EdPoint, q: EdPoint): EdPoint {
            val negQ = EdPoint(
                x = ED25519_P.subtract(q.x).mod(ED25519_P),
                y = q.y,
                z = q.z,
                t = ED25519_P.subtract(q.t).mod(ED25519_P)
            )
            return pointAdd(p, negQ)
        }

        private fun scalarMult(point: EdPoint, scalar: BigInteger): EdPoint {
            var res = ED25519_NEUTRAL
            var cur = point
            val bits = scalar.bitLength()
            for (i in 0 until bits) {
                if (scalar.testBit(i)) {
                    res = pointAdd(res, cur)
                }
                cur = pointAdd(cur, cur)
            }
            return res
        }

        private fun encodePoint(p: EdPoint): ByteArray {
            val zInv = p.z.modInverse(ED25519_P)
            val x = p.x.multiply(zInv).mod(ED25519_P)
            val y = p.y.multiply(zInv).mod(ED25519_P)
            val out = bigIntToLe32(y)
            if (x.testBit(0)) {
                out[31] = (out[31].toInt() or 0x80).toByte()
            }
            return out
        }

        private fun decodePoint(encoded: ByteArray): EdPoint {
            val copy = Arrays.copyOf(encoded, 32)
            val signBit = (copy[31].toInt() and 0x80) != 0
            copy[31] = (copy[31].toInt() and 0x7F).toByte()
            val y = leBytesToBigInt(copy)
            if (y >= ED25519_P) throw IOException("Invalid Ed25519 y coordinate")

            val y2 = y.multiply(y).mod(ED25519_P)
            val u = y2.subtract(BigInteger.ONE).mod(ED25519_P)
            val v = ED25519_D.multiply(y2).add(BigInteger.ONE).mod(ED25519_P)
            val v3 = v.pow(3).mod(ED25519_P)
            val v7 = v3.multiply(v3).multiply(v).mod(ED25519_P)
            val uv7 = u.multiply(v7).mod(ED25519_P)
            val exp = ED25519_P.subtract(BigInteger.valueOf(5L)).shiftRight(3)
            var x = u.multiply(v3).multiply(uv7.modPow(exp, ED25519_P)).mod(ED25519_P)
            val vx2 = v.multiply(x).multiply(x).mod(ED25519_P)
            if (vx2 != u) {
                if (vx2 == ED25519_P.subtract(u).mod(ED25519_P)) {
                    x = x.multiply(SQRT_M1).mod(ED25519_P)
                } else {
                    throw IOException("Invalid Ed25519 curve point")
                }
            }
            if (x == BigInteger.ZERO && signBit) throw IOException("Invalid Ed25519 zero sign")
            if (x.testBit(0) != signBit) {
                x = ED25519_P.subtract(x).mod(ED25519_P)
            }
            return EdPoint(x, y)
        }

        private fun leBytesToBigInt(bytes: ByteArray): BigInteger {
            val be = ByteArray(bytes.size)
            for (i in bytes.indices) {
                be[bytes.size - 1 - i] = bytes[i]
            }
            return BigInteger(1, be)
        }

        private fun bigIntToLe32(v: BigInteger): ByteArray {
            val be = v.mod(ED25519_P).toByteArray()
            val out = ByteArray(32)
            for (i in be.indices) {
                val destIdx = be.size - 1 - i
                if (destIdx in 0 until 32) {
                    out[destIdx] = be[i]
                }
            }
            return out
        }

        fun hkdfSha256(ikm: ByteArray, salt: ByteArray?, info: ByteArray, length: Int): ByteArray {
            val mac = Mac.getInstance("HmacSHA256")
            val effectiveSalt = salt ?: ByteArray(32)
            mac.init(SecretKeySpec(effectiveSalt, "HmacSHA256"))
            val prk = mac.doFinal(ikm)

            val out = ByteArrayOutputStream()
            var t = ByteArray(0)
            var counter = 1
            while (out.size() < length) {
                mac.init(SecretKeySpec(prk, "HmacSHA256"))
                mac.update(t)
                mac.update(info)
                mac.update(counter.toByte())
                t = mac.doFinal()
                out.write(t)
                counter++
            }
            return out.toByteArray().copyOf(length)
        }
    }
}
