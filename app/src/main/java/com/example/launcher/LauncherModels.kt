package com.example.launcher

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import com.example.data.AppFontPreset

enum class LauncherIconShape {
    SQUIRCLE_GLOSS,
    ONE_UI_ROUND,
    CIRCLE,
    MONO_CIRCLE,
    SUPER_ELLIPSE
}

/**
 * Five genuinely distinct system Home Launcher architectures selectable as the phone's default Home app.
 * Each changes grid geometry, icon shape, widget architecture, search placement, dock layout, and drawer ergonomics.
 */
enum class LauncherStyle(
    val labelAr: String,
    val labelEn: String,
    val subtitleAr: String,
    val subtitleEn: String,
    val columns: Int,
    val rows: Int,
    val iconShape: LauncherIconShape,
    val dockMaxItems: Int,
    val preferredFont: AppFontPreset
) {
    IOS(
        labelAr = "لانشر آيفون iOS",
        labelEn = "iPhone iOS",
        subtitleAr = "جزيرة تفاعلية + أيقونات لامعة 4×5 + شريط سفلي زجاجي + مركز تحكم",
        subtitleEn = "Dynamic Island + glossy 4x5 squircles + glass dock + Control Center",
        columns = 4,
        rows = 5,
        iconShape = LauncherIconShape.SQUIRCLE_GLOSS,
        dockMaxItems = 4,
        preferredFont = AppFontPreset.PLUS_JAKARTA
    ),
    ONE_UI(
        labelAr = "لانشر سامسونج One UI",
        labelEn = "Samsung One UI",
        subtitleAr = "توزيع بيد واحدة + ساعة علوية + شبكة 5×5 + بحث فوق الشريط",
        subtitleEn = "One-handed clock header + 5x5 rounded icons + search above dock",
        columns = 5,
        rows = 5,
        iconShape = LauncherIconShape.ONE_UI_ROUND,
        dockMaxItems = 5,
        preferredFont = AppFontPreset.OUTFIT
    ),
    PIXEL(
        labelAr = "لانشر أندرويد Pixel",
        labelEn = "Pixel Android",
        subtitleAr = "ويدجت At a Glance + أيقونات دائرية Material You + بحث أسفل الشريط",
        subtitleEn = "At a Glance header + circular icons + search pill below dock",
        columns = 4,
        rows = 5,
        iconShape = LauncherIconShape.CIRCLE,
        dockMaxItems = 4,
        preferredFont = AppFontPreset.OUTFIT
    ),
    NOTHING(
        labelAr = "لانشر Nothing OS",
        labelEn = "Nothing OS",
        subtitleAr = "خط نقطي أحادي اللون + ويدجات دائرية + نقطة حمراء تقنية",
        subtitleEn = "Monochrome dot-matrix widgets + stark minimal circles + crimson dot",
        columns = 4,
        rows = 5,
        iconShape = LauncherIconShape.MONO_CIRCLE,
        dockMaxItems = 4,
        preferredFont = AppFontPreset.JETBRAINS_MONO
    ),
    HYPER_OS(
        labelAr = "لانشر شاومي HyperOS",
        labelEn = "Xiaomi HyperOS",
        subtitleAr = "ساعة عريضة + بطاقة أداء زجاجية + مجلدات كبيرة + كبسولة سفلية",
        subtitleEn = "Bold split clock + live telemetry card + super-ellipse capsule dock",
        columns = 4,
        rows = 6,
        iconShape = LauncherIconShape.SUPER_ELLIPSE,
        dockMaxItems = 5,
        preferredFont = AppFontPreset.PLUS_JAKARTA
    )
}

data class LaunchableAppEntry(
    val packageName: String,
    val label: String,
    val isSystem: Boolean
)

object LauncherHelper {

    fun queryLaunchableApps(context: Context): List<LaunchableAppEntry> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
        }.getOrDefault(emptyList())

        val seen = HashSet<String>()
        val list = ArrayList<LaunchableAppEntry>(resolved.size)
        for (ri in resolved) {
            val pkg = ri.activityInfo?.packageName ?: continue
            if (!seen.add(pkg)) continue
            val label = runCatching { ri.loadLabel(pm).toString() }.getOrDefault(pkg)
            val isSys = ((ri.activityInfo.applicationInfo.flags) and ApplicationInfo.FLAG_SYSTEM) != 0
            list.add(LaunchableAppEntry(pkg, label, isSys))
        }
        return list.sortedBy { it.label.lowercase() }
    }

    fun isDefaultHomeLauncher(context: Context): Boolean {
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.resolveActivity(
                    homeIntent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            }
        }.getOrNull()
        return resolved?.activityInfo?.packageName == context.packageName
    }

    fun buildDefaultHomePickerIntent(context: Context): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                return rm.createRequestRoleIntent(RoleManager.ROLE_HOME)
            }
        }
        return Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun launchApp(context: Context, packageName: String): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(launchIntent)
            true
        }.getOrDefault(false)
    }

    fun pickDefaultDockPackages(apps: List<LaunchableAppEntry>, maxCount: Int): List<String> {
        val preferredKeywords = listOf(
            "dialer", "phone", "contacts", "messaging", "mms", "whatsapp",
            "chrome", "browser", "camera", "gallery", "photos", "settings"
        )
        val matched = mutableListOf<String>()
        for (kw in preferredKeywords) {
            val found = apps.firstOrNull {
                it.packageName.contains(kw, ignoreCase = true) && it.packageName !in matched
            }
            if (found != null) {
                matched.add(found.packageName)
                if (matched.size >= maxCount) return matched
            }
        }
        for (app in apps) {
            if (app.packageName !in matched) {
                matched.add(app.packageName)
                if (matched.size >= maxCount) break
            }
        }
        return matched
    }
}
