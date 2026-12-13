package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.localization.AppLanguage
import com.example.ui.localization.LocalAppLanguage
import com.example.ui.localization.appText
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.TelemetryColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private data class GitHubReleaseCheck(
    val tagName: String,
    val releasePageUrl: String,
    val apkDownloadUrl: String?,
    val notes: String
)

@Composable
fun AppUpdateDialog(
    isOpen: Boolean,
    onDismiss: () -> Unit,
    tc: TelemetryColors = LocalTelemetryColors.current,
    currentVersion: String = "v1.5.0 (Build 15)"
) {
    if (!isOpen) return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var repoSlug by remember { mutableStateOf("") }
    var isChecking by remember { mutableStateOf(false) }
    var releaseResult by remember { mutableStateOf<GitHubReleaseCheck?>(null) }
    var checkError by remember { mutableStateOf<String?>(null) }

    val changelogItemsAr = listOf(
        "• مركز الصلاحيات المتقدمة (Shizuku + إمكانية الوصول + Root + أوامر ADB).",
        "• نافذة منبثقة عائمة مدمجة (Instagram/YouTube/Web) تفتح فوق اللعبة بدون الخروج منها.",
        "• ضبط حقيقي لدقة الرندر، تثبيت أقصى تردد مدعوم (Hz)، ومنع التقطيع الخلفي.",
        "• تنظيف الكاش الفعلي عبر Shizuku أو الأتمتة الآلية بنقرة واحدة + فحص SAF.",
        "• كاشف تلقائي للألعاب والتطبيقات مع أنيميشن دخول وشريط أدوات جانبي."
    )

    val changelogItemsEn = listOf(
        "• Elevated System Access Hub (Shizuku + Accessibility + Root + ADB).",
        "• Built-in floating mini-window (Instagram/YouTube/Web) directly over games.",
        "• Genuine Android render-scale tuning, max display Hz lock & anti-lag intervention.",
        "• Real storage cache trimming via Shizuku or 1-tap automated cleaner + SAF.",
        "• Automatic game/app detector with entry animations and side mini-tools dock."
    )

    AlertDialog(
        onDismissRequest = {
            if (!isChecking) onDismiss()
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("app_update_dialog"),
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(tc.cpuAccent.copy(alpha = 0.16f))
                        .border(1.dp, tc.cpuAccent.copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = "Update Icon",
                        tint = tc.cpuAccent,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column {
                    Text(
                        text = appText("تحديث التطبيق من GitHub", "GitHub App Updates"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = appText("النسخة المثبتة: $currentVersion", "Installed: $currentVersion"),
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.mutedText
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = repoSlug,
                    onValueChange = {
                        repoSlug = it
                        checkError = null
                    },
                    label = { Text(appText("مستودع GitHub (owner/repo)", "GitHub Repository (owner/repo)")) },
                    placeholder = { Text("username/SystemPulse") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("github_repo_input")
                )

                val result = releaseResult
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (checkError != null) tc.dangerAccent.copy(alpha = 0.1f) else tc.cpuAccent.copy(alpha = 0.08f),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (checkError != null) tc.dangerAccent.copy(alpha = 0.35f) else tc.cpuAccent.copy(alpha = 0.22f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = when {
                                checkError != null -> Icons.Rounded.ErrorOutline
                                result != null -> Icons.Rounded.CheckCircle
                                else -> Icons.Rounded.NewReleases
                            },
                            contentDescription = null,
                            tint = when {
                                checkError != null -> tc.dangerAccent
                                result != null -> tc.ramAccent
                                else -> tc.cpuAccent
                            },
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    checkError != null -> checkError!!
                                    result != null -> appText(
                                        "تم العثور على الإصدار ${result.tagName}",
                                        "Found release ${result.tagName}"
                                    )
                                    else -> appText(
                                        "أدخل اسم المستودع لفحص ملفات APK في Releases",
                                        "Enter your GitHub repo to fetch latest APK release"
                                    )
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (result != null) {
                                Text(
                                    text = if (result.apkDownloadUrl != null) {
                                        appText("ملف APK جاهز للتنزيل المباشر", "APK asset ready for direct download")
                                    } else {
                                        appText("افتح صفحة الإصدار أو Actions لتحميل APK", "Open release or Actions page for APK")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tc.ramAccent
                                )
                            }
                        }
                    }
                }

                Text(
                    text = appText("أبرز ميزات هذا الإصدار:", "Highlights in this release:"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(tc.cardBorder.copy(alpha = 0.25f))
                        .padding(12.dp)
                ) {
                    val items = if (LocalAppLanguage.current == AppLanguage.ENGLISH) {
                        changelogItemsEn
                    } else {
                        changelogItemsAr
                    }
                    items.forEach { item ->
                        Text(
                            text = item,
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (isChecking) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = tc.cpuAccent,
                            strokeWidth = 2.5.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = appText("جاري الاتصال بـ GitHub Releases...", "Fetching GitHub Releases..."),
                            style = MaterialTheme.typography.bodySmall,
                            color = tc.mutedText
                        )
                    }
                }
            }
        },
        confirmButton = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = {
                        val cleaned = repoSlug.trim().removePrefix("https://github.com/").trim('/')
                        if (!cleaned.contains('/') || cleaned.split('/').size != 2) {
                            checkError = if (context.resources.configuration.locales[0]?.language == "en") {
                                "Enter repository as owner/repo"
                            } else {
                                "أدخل اسم المستودع بصيغة: owner/repo"
                            }
                            return@FilledTonalButton
                        }
                        if (!isChecking) {
                            scope.launch {
                                isChecking = true
                                checkError = null
                                val (res, err) = fetchLatestGitHubRelease(cleaned)
                                isChecking = false
                                releaseResult = res
                                checkError = err
                            }
                        }
                    },
                    modifier = Modifier.testTag("check_updates_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(appText("فحص الآن", "Check Now"))
                }

                val targetUrl = releaseResult?.apkDownloadUrl
                    ?: releaseResult?.releasePageUrl
                    ?: repoSlug.trim()
                        .removePrefix("https://github.com/")
                        .trim('/')
                        .takeIf { it.contains('/') }
                        ?.let { "https://github.com/$it/releases/latest" }

                Button(
                    onClick = {
                        val url = targetUrl ?: return@Button
                        val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { context.startActivity(browserIntent) }
                    },
                    enabled = targetUrl != null,
                    modifier = Modifier.testTag("download_apk_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = tc.cpuAccent)
                ) {
                    Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(appText("تنزيل APK", "Download APK"))
                }
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("dismiss_update_dialog_button")
            ) {
                Text(appText("إغلاق", "Close"))
            }
        }
    )
}

private suspend fun fetchLatestGitHubRelease(repoSlug: String): Pair<GitHubReleaseCheck?, String?> {
    return withContext(Dispatchers.IO) {
        runCatching {
            val apiUrl = URL("https://api.github.com/repos/$repoSlug/releases/latest")
            val conn = (apiUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            val code = conn.responseCode
            if (code == 404) {
                return@runCatching null to "لم يتم العثور على إصدار منشور في $repoSlug/releases"
            }
            if (code !in 200..299) {
                return@runCatching null to "فشل الاتصال بـ GitHub (HTTP $code)"
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tag = json.optString("tag_name", "latest")
            val htmlUrl = json.optString("html_url", "https://github.com/$repoSlug/releases")
            val notes = json.optString("body", "")
            val assets = json.optJSONArray("assets")
            var apkUrl: String? = null
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url", "").takeIf { it.isNotBlank() }
                        break
                    }
                }
            }
            GitHubReleaseCheck(tagName = tag, releasePageUrl = htmlUrl, apkDownloadUrl = apkUrl, notes = notes) to null
        }.getOrElse { ex ->
            null to ("تعذر جلب الإصدار: ${ex.message ?: "تحقق من الإنترنت"}")
        }
    }
}
