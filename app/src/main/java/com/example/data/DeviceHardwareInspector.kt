package com.example.data

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.camera2.CameraManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.nfc.NfcAdapter
import android.os.BatteryManager
import android.os.Build
import android.view.WindowManager
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLContext
import javax.microedition.khronos.opengles.GL10

data class DeviceComponentSpecs(
    val deviceName: String = "",
    val boardAndHardware: String = "",
    val cpuModel: String = "",
    val cpuArch: String = "",
    val cpuCoresSummary: String = "",
    val gpuRenderer: String = "غير معروف",
    val gpuVendor: String = "",
    val gpuGlVersion: String = "",
    val displayResolution: String = "",
    val displayRefreshRates: String = "",
    val displayHdr: Boolean = false,
    val batteryTechnology: String = "Li-ion",
    val chargingSource: String = "بطارية",
    val cameraCount: Int = 0,
    val hasNfc: Boolean = false,
    val hasFingerprint: Boolean = false,
    val hasBluetooth: Boolean = false,
    val networkType: String = "غير متصل",
    val sensorCount: Int = 0,
    val keySensorsSummary: String = "",
    val androidSecurityPatch: String = ""
)

class DeviceHardwareInspector(private val context: Context) {

    fun inspectAllComponents(): DeviceComponentSpecs {
        val (gpuRenderer, gpuVendor, gpuVersion) = queryOpenGlInfo()
        val pm = context.packageManager

        val dm = context.resources.displayMetrics
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        @Suppress("DEPRECATION")
        val display = wm.defaultDisplay
        val supportedHz = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && display != null) {
            display.supportedModes
                .map { it.refreshRate.toInt() }
                .distinct()
                .sorted()
                .joinToString(" / ") { "${it}Hz" }
        } else {
            "${display?.refreshRate?.toInt() ?: 60}Hz"
        }
        val isHdr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && display != null) {
            runCatching { display.isHdr }.getOrDefault(false)
        } else false

        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val tech = batteryIntent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)?.ifBlank { "Li-ion" } ?: "Li-ion"
        val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val chargeSource = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "شاحن حائط AC"
            BatteryManager.BATTERY_PLUGGED_USB -> "منفذ USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "شحن لاسلكي"
            else -> "على البطارية"
        }

        val cameraCount = runCatching {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            cm.cameraIdList.size
        }.getOrDefault(0)

        val hasNfc = runCatching { NfcAdapter.getDefaultAdapter(context) != null }.getOrDefault(false)
        val hasFingerprint = pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
        val hasBluetooth = pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH)

        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val allSensors = sm.getSensorList(Sensor.TYPE_ALL)
        val keySensors = buildList {
            if (sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null) add("التسارع")
            if (sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null) add("الجيروسكوب")
            if (sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD) != null) add("البوصلة")
            if (sm.getDefaultSensor(Sensor.TYPE_LIGHT) != null) add("الإضاءة")
            if (sm.getDefaultSensor(Sensor.TYPE_PROXIMITY) != null) add("القرب")
            if (sm.getDefaultSensor(Sensor.TYPE_PRESSURE) != null) add("الضغط الجوي")
        }.joinToString(" • ").ifBlank { "المستشعرات الأساسية" }

        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val minMaxClusters = readCpuClusterSummary(cores)
        val socName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !Build.SOC_MODEL.isNullOrBlank()) {
            Build.SOC_MODEL
        } else {
            readCpuInfoHardware() ?: Build.HARDWARE
        }

        return DeviceComponentSpecs(
            deviceName = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL} (${Build.DEVICE})",
            boardAndHardware = "Board: ${Build.BOARD} • Hardware: ${Build.HARDWARE}",
            cpuModel = socName,
            cpuArch = Build.SUPPORTED_ABIS.joinToString(", "),
            cpuCoresSummary = "$cores أنوية ($minMaxClusters)",
            gpuRenderer = gpuRenderer,
            gpuVendor = gpuVendor,
            gpuGlVersion = gpuVersion,
            displayResolution = "${dm.widthPixels}×${dm.heightPixels} • ${dm.densityDpi} DPI",
            displayRefreshRates = supportedHz.ifBlank { "60Hz" },
            displayHdr = isHdr,
            batteryTechnology = tech,
            chargingSource = chargeSource,
            cameraCount = cameraCount,
            hasNfc = hasNfc,
            hasFingerprint = hasFingerprint,
            hasBluetooth = hasBluetooth,
            networkType = readActiveNetworkType(),
            sensorCount = allSensors.size,
            keySensorsSummary = keySensors,
            androidSecurityPatch = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) Build.VERSION.SECURITY_PATCH else "—"
        )
    }

    fun readActiveNetworkType(): String {
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val network = cm.activeNetwork ?: return "غير متصل"
            val caps = cm.getNetworkCapabilities(network) ?: return "غير متصل"
            when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi متصل"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "بيانات الهاتف"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "شبكة سلكية Ethernet"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "شبكة VPN"
                else -> "متصل"
            }
        }.getOrDefault("غير متاح")
    }

    fun measureNetworkLatencyMs(): Int? {
        return runCatching {
            val start = System.nanoTime()
            Socket().use { socket ->
                socket.connect(InetSocketAddress("1.1.1.1", 443), 1800)
            }
            ((System.nanoTime() - start) / 1_000_000L).toInt().coerceAtLeast(1)
        }.getOrNull()
    }

    private fun readCpuInfoHardware(): String? {
        return runCatching {
            val file = File("/proc/cpuinfo")
            if (!file.exists() || !file.canRead()) return null
            file.useLines { lines ->
                lines.firstOrNull { it.startsWith("Hardware", ignoreCase = true) }
                    ?.substringAfter(':')
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
            }
        }.getOrNull()
    }

    private fun readCpuClusterSummary(cores: Int): String {
        val maxFreqs = (0 until cores).mapNotNull { i ->
            runCatching {
                val f = File("/sys/devices/system/cpu/cpu$i/cpufreq/cpuinfo_max_freq")
                if (f.exists() && f.canRead()) f.readText().trim().toIntOrNull()?.div(1000) else null
            }.getOrNull()
        }.distinct().sorted()
        return if (maxFreqs.isNotEmpty()) {
            maxFreqs.joinToString("/") { "${it}MHz" }
        } else {
            "توزيع ذكي للأنوية"
        }
    }

    private fun queryOpenGlInfo(): Triple<String, String, String> {
        return runCatching {
            val egl = EGLContext.getEGL() as EGL10
            val display = egl.eglGetDisplay(EGL10.EGL_DEFAULT_DISPLAY)
            val version = IntArray(2)
            egl.eglInitialize(display, version)

            val configSpec = intArrayOf(
                EGL10.EGL_RENDERABLE_TYPE, 4,
                EGL10.EGL_SURFACE_TYPE, EGL10.EGL_PBUFFER_BIT,
                EGL10.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfig = IntArray(1)
            egl.eglChooseConfig(display, configSpec, configs, 1, numConfig)
            val config = configs[0] ?: return Triple("Android GPU", "System", "OpenGL ES")

            val attribList = intArrayOf(0x3098, 2, EGL10.EGL_NONE)
            val eglContext = egl.eglCreateContext(display, config, EGL10.EGL_NO_CONTEXT, attribList)
            val surfaceAttribs = intArrayOf(EGL10.EGL_WIDTH, 1, EGL10.EGL_HEIGHT, 1, EGL10.EGL_NONE)
            val surface = egl.eglCreatePbufferSurface(display, config, surfaceAttribs)

            egl.eglMakeCurrent(display, surface, surface, eglContext)
            val gl = eglContext.gl as GL10
            val renderer = gl.glGetString(GL10.GL_RENDERER) ?: "Android GPU"
            val vendor = gl.glGetString(GL10.GL_VENDOR) ?: ""
            val glVersion = gl.glGetString(GL10.GL_VERSION) ?: "OpenGL ES"

            egl.eglMakeCurrent(display, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_CONTEXT)
            egl.eglDestroySurface(display, surface)
            egl.eglDestroyContext(display, eglContext)
            egl.eglTerminate(display)

            Triple(renderer, vendor, glVersion)
        }.getOrDefault(Triple("Android Hardware GPU", "System", "OpenGL ES"))
    }
}
