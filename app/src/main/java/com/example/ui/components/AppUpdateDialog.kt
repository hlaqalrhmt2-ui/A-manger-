package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.BuildConfig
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
    val apkDownloadUrl: String?
)

fun normalizeGitHubRepoSlug(raw: String): String? {
    val cleaned = raw.trim()
        .removePrefix("https://github.com/")
        .removePrefix("http://github.com/")
        .removePrefix("github.com/")
        .substringBefore("/releases")
        .substringBefore("/actions")
        .trim('/')
    val parts = cleaned.split('/').filter { it.isNotBlank() }
    return if (parts.size >= 2) "${parts[0]}/${parts[1]}" else null
}

@Composable
fun AppUpdateDialog(
    isOpen: Boolean,
    savedRepoSlug: String,
    onSaveRepoSlug: (String) -> Unit,
    onDismiss: () -> Unit,
    tc: TelemetryColors = LocalTelemetryColors.current,
    currentVersion: String = "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})"
) {
    if (!isOpen) return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val defaultRepo = remember(savedRepoSlug) {
        savedRepoSlug.ifBlank { BuildConfig.GITHUB_REPO }.trim()
    }
    var repoInput by remember(defaultRepo) { mutableStateOf(defaultRepo) }
    var showRepoEditor by remember(defaultRepo) { mutableStateOf(defaultRepo.isBlank()) }
    var isChecking by remember { mutableStateOf(false) }
    var releaseResult by remember { mutableStateOf<GitHubReleaseCheck?>(null) }
    var checkError by remember { mutableStateOf<String?>(null) }

    suspend fun runCheck(slug: String) {
        val normalized = normalizeGitHubRepoSlug(slug) ?: return
        onSaveRepoSlug(normalized)
        isChecking = true
        checkError = null
        val (res, err) = fetchLatestGitHubRelease(normalized)
        isChecking = false
        releaseResult = res
        checkError = err
        if (res != null) showRepoEditor = false
    }

    // Automatically check as soon as dialog opens if repo is already configured
    LaunchedEffect(isOpen, defaultRepo) {
        if (isOpen && normalizeGitHubRepoSlug(defaultRepo) != null && releaseResult == null && !isChecking) {
            runCheck(defaultRepo)
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isChecking) onDismiss() },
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = appText("تحديث A Manager", "A Manager Updates"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = appText("الإصدار الحالي: $currentVersion", "Current: $currentVersion"),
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
                val result = releaseResult
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (checkError != null) tc.dangerAccent.copy(alpha = 0.1f) else tc.cpuAccent.copy(alpha = 0.08f),
                    border = BorderStroke(
                        1.dp,
                        if (checkError != null) tc.dangerAccent.copy(alpha = 0.35f) else tc.cpuAccent.copy(alpha = 0.25f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (isChecking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = tc.cpuAccent,
                                strokeWidth = 2.5.dp
                            )
                        } else {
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
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    isChecking -> appText("جاري فحص التحديثات تلقائياً...", "Checking for updates...")
                                    checkError != null -> checkError!!
                                    result != null -> appText("نسخة ${result.tagName} جاهزة للتنزيل المباشر", "Release ${result.tagName} ready")
                                    else -> appText("الصق رابط GitHub لمرة واحدة فقط لتحديثه بضغطة واحدة دائماً", "Paste your GitHub URL once for 1-tap updates")
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            val activeRepo = normalizeGitHubRepoSlug(repoInput)
                            if (activeRepo != null && !showRepoEditor) {
                                Text(
                                    text = activeRepo,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tc.mutedText
                                )
                            }
                        }
                        if (!showRepoEditor) {
                            TextButton(onClick = { showRepoEditor = true }) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                if (showRepoEditor) {
                    OutlinedTextField(
                        value = repoInput,
                        onValueChange = {
                            repoInput = it
                            checkError = null
                        },
                        label = { Text(appText("رابط المستودع أو owner/repo", "GitHub URL or owner/repo")) },
                        placeholder = { Text("https://github.com/user/A-Manager") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("github_repo_input")
                    )
                    OutlinedButton(
                        onClick = {
                            val normalized = normalizeGitHubRepoSlug(repoInput)
                            if (normalized == null) {
                                checkError = "أدخل رابط المستودع الصحيح أو owner/repo"
                            } else if (!isChecking) {
                                scope.launch { runCheck(normalized) }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("check_updates_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(appText("حفظ وفحص التحديث الآن", "Save & Check Now"))
                    }
                }
            }
        },
        confirmButton = {
            val activeSlug = normalizeGitHubRepoSlug(repoInput)
            val directDownloadUrl = releaseResult?.apkDownloadUrl
                ?: releaseResult?.releasePageUrl
                ?: activeSlug?.let { "https://github.com/$it/releases/latest/download/AManager-latest.apk" }

            Button(
                onClick = {
                    val url = directDownloadUrl ?: return@Button
                    val normalized = activeSlug
                    if (normalized != null) onSaveRepoSlug(normalized)
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    runCatching { context.startActivity(intent) }
                },
                enabled = directDownloadUrl != null && !isChecking,
                modifier = Modifier.testTag("download_apk_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = tc.cpuAccent)
            ) {
                Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text(appText("تنزيل وتحديث APK", "Update APK"))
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
                connectTimeout = 7000
                readTimeout = 7000
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            val code = conn.responseCode
            if (code == 404) {
                return@runCatching null to "لم يتم نشر Release بعد — اضغط الزر بالأسفل لفتح صفحة الإصدارات"
            }
            if (code !in 200..299) {
                return@runCatching null to "تعذر التحقق الآن (HTTP $code)"
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tag = json.optString("tag_name", "latest")
            val htmlUrl = json.optString("html_url", "https://github.com/$repoSlug/releases")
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
            GitHubReleaseCheck(tagName = tag, releasePageUrl = htmlUrl, apkDownloadUrl = apkUrl) to null
        }.getOrElse {
            null to "تحقق من اتصال الإنترنت ثم حاول مجدداً"
        }
    }
}
