package com.example.data

enum class ExternalAdbBridgeType(val labelAr: String, val labelEn: String) {
    TERMUX("Termux (بدون كمبيوتر)", "Termux (No PC)"),
    LADB("LADB المحلي", "LADB Local"),
    PC_USB("الكمبيوتر / USB", "PC / USB")
}

data class ExternalBridgeGuide(
    val type: ExternalAdbBridgeType,
    val titleAr: String,
    val titleEn: String,
    val summaryAr: String,
    val summaryEn: String,
    val primaryCommand: String,
    val freeformGrantCommand: String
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
        val pairPort = detectedPairPort?.toString() ?: "PORT"
        val connectPort = detectedConnectPort?.toString() ?: "CONNECT_PORT"
        val freeformCmd = buildFreeformAndPermissionsCommand(packageName)

        return when (type) {
            ExternalAdbBridgeType.TERMUX -> ExternalBridgeGuide(
                type = type,
                titleAr = "التفعيل العملي عبر Termux (بدون كمبيوتر)",
                titleEn = "Practical Termux Setup (No PC Needed)",
                summaryAr = "1) ثبّت Termux من F-Droid. 2) شغّل الأمر الأول بجانب خيارات المطور في تقسيم الشاشة. 3) بعد فتح المنفذ 5555 اضغط «اتصال فوري 127.0.0.1:5555» هنا.",
                summaryEn = "1) Install Termux from F-Droid. 2) Run this in split-screen beside Developer Options. 3) Once port 5555 opens, tap Connect Local 127.0.0.1:5555.",
                primaryCommand = "pkg install -y android-tools && adb pair $host:$pairPort && adb connect $host:$connectPort && adb tcpip 5555",
                freeformGrantCommand = freeformCmd
            )
            ExternalAdbBridgeType.LADB -> ExternalBridgeGuide(
                type = type,
                titleAr = "التفعيل عبر تطبيق LADB",
                titleEn = "Local Bridge via LADB",
                summaryAr = "بعد إقران LADB بخيارات المطور، الصق هذه الأوامر داخله لتفعيل المنفذ المحلي 5555 وفتح النوافذ الحرة المنبثقة ثم ارجع واضغط اتصال.",
                summaryEn = "After pairing LADB with Wireless Debugging, paste these commands to unlock local port 5555 and Freeform mini-windows, then reconnect.",
                primaryCommand = "adb tcpip 5555\n$freeformCmd",
                freeformGrantCommand = freeformCmd
            )
            ExternalAdbBridgeType.PC_USB -> ExternalBridgeGuide(
                type = type,
                titleAr = "التفعيل المضمون عبر الكمبيوتر (USB)",
                titleEn = "Most Reliable Setup via PC (USB)",
                summaryAr = "وصّل الهاتف بالكمبيوتر مع تفعيل «تصحيح أخطاء USB» وشغّل الأمر التالي مرة واحدة بعد كل إعادة تشغيل ليشتغل المحرك لاسلكياً فوراً.",
                summaryEn = "Connect via USB with USB Debugging enabled and run this once per reboot — A Manager will connect instantly over localhost:5555.",
                primaryCommand = "adb tcpip 5555 && adb shell settings put global enable_freeform_support 1 && adb shell settings put global force_resizable_activities 1 && adb shell appops set $packageName SYSTEM_ALERT_WINDOW allow",
                freeformGrantCommand = freeformCmd
            )
        }
    }

    fun buildFreeformAndPermissionsCommand(packageName: String): String {
        return "adb shell settings put global enable_freeform_support 1 && adb shell settings put global force_resizable_activities 1 && adb shell appops set $packageName SYSTEM_ALERT_WINDOW allow && adb shell appops set $packageName ACCESS_RESTRICTED_SETTINGS allow"
    }
}
