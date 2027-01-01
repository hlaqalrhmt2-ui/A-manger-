package com.example.data

enum class ExternalAdbBridgeType(
    val labelAr: String,
    val labelEn: String,
    val appPackage: String? = null
) {
    TERMUX("Termux (بدون كمبيوتر)", "Termux (No PC)", "com.termux"),
    LADB("LADB المحلي", "LADB Local", "com.draco.ladb"),
    PC_USB("الكمبيوتر / USB", "PC / USB", null)
}

data class ExternalBridgeStep(
    val titleAr: String,
    val titleEn: String,
    val command: String
)

data class ExternalBridgeGuide(
    val type: ExternalAdbBridgeType,
    val titleAr: String,
    val titleEn: String,
    val summaryAr: String,
    val summaryEn: String,
    val primaryCommand: String,
    val freeformGrantCommand: String,
    val steps: List<ExternalBridgeStep> = emptyList(),
    val targetAppPackage: String? = type.appPackage
)

object ExternalAdbBridgeHelper {

    fun buildGuide(
        type: ExternalAdbBridgeType,
        packageName: String,
        detectedHost: String?,
        detectedPairPort: Int?,
        detectedConnectPort: Int?
    ): ExternalBridgeGuide {
        val host = detectedHost?.takeIf { it.isNotBlank() } ?: "127.0.0.1"
        val isHotspotIp = host.startsWith("172.20.10.") ||
            host.startsWith("192.168.43.") ||
            host.startsWith("192.168.137.")
        // On-device Termux must always pair/connect over loopback 127.0.0.1 — hotspot IPs fail on Android 14-16.
        val termuxHost = "127.0.0.1"
        val pairPort = detectedPairPort?.toString() ?: "PAIR_PORT"
        val connectPort = detectedConnectPort?.toString() ?: "CONNECT_PORT"
        val rawShellGrants = buildRawShellPermissionsCommand(packageName)
        val freeformCmd = buildFreeformAndPermissionsCommand(packageName)

        return when (type) {
            ExternalAdbBridgeType.TERMUX -> ExternalBridgeGuide(
                type = type,
                titleAr = "التفعيل العملي عبر Termux (بدون كمبيوتر)",
                titleEn = "Practical Termux Setup (No PC Needed)",
                summaryAr = buildString {
                    append("استخدم دائماً 127.0.0.1 داخل Termux مع إبقاء نافذة رمز الاقتران مفتوحة في شاشة مقسمة. أوقف أي VPN/نقطة اتصال قبل الاقتران. ")
                    if (isHotspotIp) {
                        append("تم اكتشاف IP نقطة اتصال ($host) — استُبدل تلقائياً بـ 127.0.0.1 لتجنب فشل الاقتران.")
                    } else {
                        append("إذا ظهر «فشل الاقتران» شغّل خطوة إعادة تشغيل خادم ADB أولاً.")
                    }
                },
                summaryEn = buildString {
                    append("Always use 127.0.0.1 in Termux while keeping the pairing dialog open in Split Screen. Disable any VPN before pairing. ")
                    if (isHotspotIp) {
                        append("Hotspot IP ($host) detected — replaced with 127.0.0.1 automatically.")
                    } else {
                        append("If pairing fails, run the server reset step first.")
                    }
                },
                primaryCommand = "adb pair $termuxHost:$pairPort",
                freeformGrantCommand = freeformCmd,
                steps = listOf(
                    ExternalBridgeStep(
                        titleAr = "1. تثبيت أدوات ADB (مرة واحدة)",
                        titleEn = "1. Install ADB tools (once)",
                        command = "pkg update -y && pkg install -y android-tools"
                    ),
                    ExternalBridgeStep(
                        titleAr = "2. إعادة تشغيل خادم ADB (إذا فشل الاقتران سابقاً)",
                        titleEn = "2. Reset ADB server (fixes stale pairing errors)",
                        command = "adb kill-server && adb start-server"
                    ),
                    ExternalBridgeStep(
                        titleAr = "3. إقران الجهاز (أدخل منفذ نافذة الرمز وليس منفذ التصحيح!)",
                        titleEn = "3. Pair device (use Pairing Dialog port, NOT Connect port!)",
                        command = "adb pair $termuxHost:$pairPort"
                    ),
                    ExternalBridgeStep(
                        titleAr = "4. الاتصال وفتح المنفذ 5555 ومنح الأذونات",
                        titleEn = "4. Connect, enable port 5555 & unlock permissions",
                        command = "adb connect $termuxHost:$connectPort && adb tcpip 5555 && $freeformCmd"
                    )
                ),
                targetAppPackage = "com.termux"
            )
            ExternalAdbBridgeType.LADB -> ExternalBridgeGuide(
                type = type,
                titleAr = "التفعيل عبر تطبيق LADB (أوامر Shell مباشرة)",
                titleEn = "Local Bridge via LADB (Direct Shell Commands)",
                summaryAr = "LADB يعمل مباشرة داخل بيئة Shell (لا يحتاج كلمة adb في أوامر النظام). بعد إقران LADB الصق الأوامر التالية ثم اضغط «اتصال 5555».",
                summaryEn = "LADB runs directly inside ADB shell (no 'adb' prefix needed). After pairing LADB, paste these commands and tap Connect 5555.",
                primaryCommand = rawShellGrants,
                freeformGrantCommand = rawShellGrants,
                steps = listOf(
                    ExternalBridgeStep(
                        titleAr = "1. تفعيل النوافذ الحرة وفك الإعدادات المحظورة",
                        titleEn = "1. Enable Freeform & unlock restricted settings",
                        command = rawShellGrants
                    ),
                    ExternalBridgeStep(
                        titleAr = "2. التحقق من هوية Shell (uid=2000)",
                        titleEn = "2. Verify shell identity (uid=2000)",
                        command = "id && settings get global enable_freeform_support"
                    )
                ),
                targetAppPackage = "com.draco.ladb"
            )
            ExternalAdbBridgeType.PC_USB -> ExternalBridgeGuide(
                type = type,
                titleAr = "التفعيل المضمون عبر الكمبيوتر (USB)",
                titleEn = "Most Reliable Setup via PC (USB)",
                summaryAr = "وصّل الهاتف بالكمبيوتر مع تفعيل «تصحيح أخطاء USB» وشغّل الأمر التالي مرة واحدة بعد كل إعادة تشغيل ليعمل المحرك لاسلكياً عبر 127.0.0.1:5555.",
                summaryEn = "Connect via USB with USB Debugging enabled and run this once per reboot — A Manager connects instantly over localhost:5555.",
                primaryCommand = "adb tcpip 5555 && $freeformCmd",
                freeformGrantCommand = freeformCmd,
                steps = listOf(
                    ExternalBridgeStep(
                        titleAr = "1. فتح المنفذ المحلي 5555 + النوافذ الحرة + فك القيود",
                        titleEn = "1. Open port 5555 + Freeform + Restricted Settings",
                        command = "adb tcpip 5555 && $freeformCmd"
                    )
                ),
                targetAppPackage = null
            )
        }
    }

    fun buildRawShellPermissionsCommand(packageName: String): String {
        return "settings put global enable_freeform_support 1; settings put global force_resizable_activities 1; appops set $packageName SYSTEM_ALERT_WINDOW allow; appops set $packageName ACCESS_RESTRICTED_SETTINGS allow; appops set $packageName GET_USAGE_STATS allow"
    }

    fun buildFreeformAndPermissionsCommand(packageName: String): String {
        return "adb shell settings put global enable_freeform_support 1 && adb shell settings put global force_resizable_activities 1 && adb shell appops set $packageName SYSTEM_ALERT_WINDOW allow && adb shell appops set $packageName ACCESS_RESTRICTED_SETTINGS allow && adb shell appops set $packageName GET_USAGE_STATS allow"
    }
}

