package com.example.ui.localization

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.LayoutDirection

enum class AppLanguage(val code: String, val displayName: String, val nativeName: String) {
    ARABIC("ARABIC", "العربية", "عربي"),
    ENGLISH("ENGLISH", "English", "EN");

    companion object {
        fun fromString(value: String): AppLanguage {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) || it.code.equals(value, ignoreCase = true) }
                ?: ARABIC
        }
    }
}

val LocalAppLanguage = compositionLocalOf { AppLanguage.ARABIC }

@Composable
fun appText(ar: String, en: String): String {
    return if (LocalAppLanguage.current == AppLanguage.ENGLISH) en else ar
}

fun appTextForLang(language: String, ar: String, en: String): String {
    return if (language.equals("ENGLISH", ignoreCase = true)) en else ar
}

fun getLayoutDirectionForLanguage(language: String): LayoutDirection {
    return if (language.equals("ENGLISH", ignoreCase = true)) {
        LayoutDirection.Ltr
    } else {
        LayoutDirection.Rtl
    }
}

object AppStrings {
    // Nav items
    val navDashboard = "الرئيسية" to "Dashboard"
    val navPerformance = "الأداء" to "Performance"
    val navGaming = "الألعاب" to "Gaming"
    val navWifi = "الواي فاي" to "Wi-Fi"
    val navTools = "الأدوات" to "Tools"

    // App Header & Top Bar
    val appTitle = "نبض النظام" to "SystemPulse"
    val appSubtitle = "تحكم فائق • أداء متطور" to "Pro Telemetry • High Performance"
    val switchLanguage = "تغيير اللغة" to "Switch Language"
    val updateApp = "تحديث التطبيق" to "Update App"
    val versionLabel = "الإصدار" to "Version"

    // CPU Telemetry
    val cpuFrequency = "سرعة المعالج" to "CPU Frequency"
    val cpuSpeedGhz = "غيغاهيرتز" to "GHz"
    val cpuAvgClock = "متوسط التردد" to "Avg Frequency"
    val cpuPeakClock = "التردد الأقصى" to "Peak Frequency"
    val cpuBoostTitle = "تسريع تردد المعالج" to "CPU Clock Booster"
    val cpuBoostSubtitle = "رفع تردد الأنوية وتقليل زمن استجابة المهام" to "Boost core clocks and reduce task latency"

    // Battery & Charger
    val batteryDischarger = "مفرغ الشحنات وحماية البورد" to "Surge Protector & Discharger"
    val chargerWattage = "قدرة الشحن" to "Charging Power"
    val batteryHealth = "صحة البطارية" to "Battery Health"
    val fastCharge = "مسرع الشحن الذكي" to "Smart Charge Booster"

    // Wi-Fi
    val wifiDoctor = "إصلاح ومسرع الواي فاي" to "Wi-Fi Repair & Booster"
    val pingSpeed = "فحص السرعة والبينج" to "Speed & Ping Test"

    // App Update
    val checkForUpdates = "فحص التحديثات الآن" to "Check for Updates"
    val updateAvailable = "يتوفر تحديث جديد!" to "New Update Available!"
    val appUpToDate = "أنت تستخدم أحدث إصدار" to "You have the latest version"
    val downloadApk = "تنزيل أحدث نسخة APK" to "Download Latest APK"
    val updateChangelog = "سجل التغييرات" to "Changelog"
    val dismiss = "إغلاق" to "Dismiss"
}
