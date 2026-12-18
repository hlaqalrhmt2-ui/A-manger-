package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.localization.AppLanguage
import com.example.ui.localization.appText
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricSmall
import kotlinx.coroutines.delay

@Composable
fun AppSplashScreen(
    statusLabel: String,
    onSplashFinished: () -> Unit
) {
    val tc = LocalTelemetryColors.current
    val logoScale = remember { Animatable(0.74f) }
    val contentAlpha = remember { Animatable(0f) }
    val sweepAngle = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        logoScale.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
        contentAlpha.animateTo(1f, tween(350))
        sweepAngle.animateTo(360f, tween(600, easing = FastOutSlowInEasing))
        delay(220L)
        onSplashFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF3DDC84).copy(alpha = 0.22f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("app_splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(136.dp)
                    .scale(logoScale.value)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawArc(
                        color = Color(0xFF3DDC84).copy(alpha = 0.20f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = Color(0xFF3DDC84),
                        startAngle = -90f,
                        sweepAngle = sweepAngle.value,
                        useCenter = false,
                        style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = Color(0xFF0B1512),
                    border = BorderStroke(1.5.dp, Color(0xFF3DDC84).copy(alpha = 0.8f)),
                    shadowElevation = 14.dp,
                    modifier = Modifier.size(104.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.amanager_modern_logo_1797522302476),
                        contentDescription = appText("شعار A Manager", "A Manager Logo"),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.alpha(contentAlpha.value)
            ) {
                Text(
                    text = "A Manager PRO",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = appText(
                        "التحكم الفائق بالنظام • محرك تنزيل 128x • 240Hz",
                        "System Telemetry • 128x Downloader • 240Hz Overdrive"
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = tc.ramAccent
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = statusLabel,
                    style = MonoMetricSmall,
                    color = tc.mutedText
                )
            }
        }
    }
}

@Composable
fun FirstTimeSetupWizardScreen(
    currentLanguage: AppLanguage,
    themeMode: String,
    liteAnimations: Boolean,
    hasOverlayPermission: Boolean,
    hasUsagePermission: Boolean,
    hasNotificationPermission: Boolean,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectThemeMode: (String) -> Unit,
    onToggleLiteAnimations: (Boolean) -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestUsagePermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onFinishSetup: () -> Unit
) {
    val tc = LocalTelemetryColors.current
    var step by remember { mutableIntStateOf(0) }
    val totalSteps = 4

    BackHandler(enabled = step > 0) {
        step--
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .testTag("setup_wizard_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Wizard Header & Skip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF0B1512),
                    border = BorderStroke(1.dp, Color(0xFF3DDC84)),
                    modifier = Modifier.size(38.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.amanager_modern_logo_1797522302476),
                        contentDescription = null,
                        contentScale = ContentScale.Crop
                    )
                }
                Column {
                    Text(
                        text = appText("مرحباً بك في A Manager", "Welcome to A Manager"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${step + 1} / $totalSteps",
                        style = MonoMetricSmall,
                        color = tc.ramAccent
                    )
                }
            }
            TextButton(
                onClick = onFinishSetup,
                modifier = Modifier.testTag("setup_skip_button")
            ) {
                Text(appText("تخطي", "Skip"))
            }
        }

        LinearProgressIndicator(
            progress = { (step + 1).toFloat() / totalSteps.toFloat() },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = tc.ramAccent,
            trackColor = tc.gridLine
        )

        AnimatedContent(
            targetState = step,
            modifier = Modifier.weight(1f),
            label = "setup_step_anim"
        ) { activeStep ->
            when (activeStep) {
                0 -> {
                    // Step 1: World Languages Picker (All 16 Languages)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = appText("اختر لغتك المفضلة (جميع لغات العالم):", "Choose Your Language:"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = appText(
                                "يدعم التطبيق 16 لغة عالمية مع عكس الواجهة تلقائياً (RTL / LTR). يمكنك تغييرها لاحقاً من أعلى الشاشة.",
                                "Supports 16 global languages with automatic RTL / LTR layout adaptation."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = tc.mutedText
                        )
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(AppLanguage.entries, key = { it.code }) { lang ->
                                val selected = lang == currentLanguage
                                Surface(
                                    onClick = { onSelectLanguage(lang) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) tc.ramAccent.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.2.dp, if (selected) tc.ramAccent else tc.cardBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .testTag("setup_lang_${lang.code.lowercase()}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = lang.nativeName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = lang.displayName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = tc.mutedText
                                            )
                                        }
                                        if (selected) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = tc.ramAccent, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // Step 2: Capabilities Tour
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            Text(
                                text = appText("أدوات قوية في تطبيق واحد:", "Flagship Features Ready For You:"),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        item {
                            SetupFeatureCard(
                                icon = Icons.Rounded.Download,
                                title = appText("محرك التنزيل السريع (128 اتصال) + صائد الوسائط", "IDM 128x Download Engine + Sniffer"),
                                desc = appText(
                                    "تنزيل الفيديوهات والصور والملفات حتى 128 اتصالاً متزامناً مع متصفح مدمج يلتقط الوسائط أثناء التشغيل.",
                                    "Segmented downloader supporting up to 128 threads plus built-in WebView video/image sniffer."
                                ),
                                accent = tc.ramAccent
                            )
                        }
                        item {
                            SetupFeatureCard(
                                icon = Icons.Rounded.VerifiedUser,
                                title = appText("المحرك اللاسلكي المدمج (SPAKE2+)", "Built-In Wireless ADB Engine"),
                                desc = appText(
                                    "ربط وتفعيل الصلاحيات المتقدمة (240Hz، Freeform، تنظيف الكاش، ومراقبة البطارية) مع شريط ربط عائم فوق الإعدادات.",
                                    "Self-contained pairing protocol with Floating Quick-Pair Bar over Developer Options."
                                ),
                                accent = tc.cpuAccent
                            )
                        }
                        item {
                            SetupFeatureCard(
                                icon = Icons.Rounded.PictureInPictureAlt,
                                title = appText("النافذة العائمة وتقسيم الشاشة", "Semi-Circle Floating Dock & Split Screen"),
                                desc = appText(
                                    "كبسولة جانبية نصف دائرية حرة السحب لتشغيل التطبيقات والرام وتنزيل الروابط وتقسيم الشاشة فوراً.",
                                    "Ergonomic semi-circle edge handle for quick apps, RAM purge, split-screen, and clipboard downloads."
                                ),
                                accent = tc.batteryAccent
                            )
                        }
                    }
                }

                2 -> {
                    // Step 3: Theme & Smoothness Tuning
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = appText("مظهر التطبيق والأداء:", "Appearance & Smoothness:"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                onClick = { onSelectThemeMode("DARK") },
                                shape = RoundedCornerShape(16.dp),
                                color = if (themeMode == "DARK") tc.cpuAccent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.5.dp, if (themeMode == "DARK") tc.cpuAccent else tc.cardBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 84.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(appText("الوضع الداكن", "Dark AMOLED"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(appText("مريح للعين وموفر للبطارية", "Crisp telemetry contrast"), style = MaterialTheme.typography.labelSmall, color = tc.mutedText)
                                }
                            }
                            Surface(
                                onClick = { onSelectThemeMode("LIGHT") },
                                shape = RoundedCornerShape(16.dp),
                                color = if (themeMode == "LIGHT") tc.ramAccent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.5.dp, if (themeMode == "LIGHT") tc.ramAccent else tc.cardBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 84.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(appText("الوضع الفاتح", "Daylight Mode"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(appText("وضوح عالٍ تحت الشمس", "Clean bright workspace"), style = MaterialTheme.typography.labelSmall, color = tc.mutedText)
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, tc.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = tc.ramAccent)
                                    Column {
                                        Text(appText("وضع الأجهزة الخفيفة", "Lite Mode"), style = MaterialTheme.typography.titleSmall)
                                        Text(appText("تقليل حركات الخلفية لأقصى استجابة", "Reduce animations for zero overhead"), style = MaterialTheme.typography.bodySmall, color = tc.mutedText)
                                    }
                                }
                                Switch(checked = liteAnimations, onCheckedChange = onToggleLiteAnimations)
                            }
                        }
                    }
                }

                else -> {
                    // Step 4: Quick Permissions Checklist
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            Text(
                                text = appText("أذونات التجربة الكاملة (اختياري الآن):", "Optional Pro Permissions:"),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = appText(
                                    "تستطيع تفعيلها الآن أو لاحقاً في أي وقت من لوحة التحكم الرئيسية.",
                                    "You can enable these right now or anytime later from Dashboard."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = tc.mutedText
                            )
                        }
                        item {
                            SetupPermissionRow(
                                icon = Icons.Rounded.Layers,
                                title = appText("الظهور فوق التطبيقات", "Display Over Other Apps"),
                                subtitle = appText("للشريط العائم نصف الدائري وشريط الربط فوق خيارات المطور", "For Semi-Circle Side Dock & Floating ADB Pair Bar"),
                                granted = hasOverlayPermission,
                                onAction = onRequestOverlayPermission
                            )
                        }
                        item {
                            SetupPermissionRow(
                                icon = Icons.Rounded.Speed,
                                title = appText("إحصاءات الاستخدام", "Usage Access"),
                                subtitle = appText("لرصد الألعاب وحجم كاش التطبيقات تلقائياً", "Auto-detect active games and app cache size"),
                                granted = hasUsagePermission,
                                onAction = onRequestUsagePermission
                            )
                        }
                        item {
                            SetupPermissionRow(
                                icon = Icons.Rounded.NotificationsActive,
                                title = appText("الإشعارات", "Notifications"),
                                subtitle = appText("لمتابعة تنزيلات 128x وتنبيهات حرارة البطارية", "Live 128x download & thermal safety alerts"),
                                granted = hasNotificationPermission,
                                onAction = onRequestNotificationPermission
                            )
                        }
                    }
                }
            }
        }

        // Bottom Wizard Action Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (step > 0) {
                OutlinedButton(
                    onClick = { step-- },
                    modifier = Modifier
                        .weight(0.8f)
                        .height(50.dp)
                ) {
                    Text(appText("السابق", "Back"))
                }
            }
            Button(
                onClick = {
                    if (step < totalSteps - 1) step++ else onFinishSetup()
                },
                colors = ButtonDefaults.buttonColors(containerColor = tc.ramAccent),
                modifier = Modifier
                    .weight(1.2f)
                    .height(50.dp)
                    .testTag("setup_next_finish_button")
            ) {
                Text(
                    text = if (step < totalSteps - 1) {
                        appText("التالي", "Next")
                    } else {
                        appText("ابدأ الاستخدام", "Get Started")
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun SetupFeatureCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    desc: String,
    accent: Color
) {
    val tc = LocalTelemetryColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.42f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(text = desc, style = MaterialTheme.typography.bodySmall, color = tc.mutedText)
            }
        }
    }
}

@Composable
private fun SetupPermissionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    onAction: () -> Unit
) {
    val tc = LocalTelemetryColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (granted) tc.ramAccent else tc.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else icon,
                contentDescription = null,
                tint = if (granted) tc.ramAccent else tc.cpuAccent
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall)
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = tc.mutedText)
            }
            Button(
                onClick = onAction,
                enabled = !granted,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (granted) tc.ramAccent.copy(alpha = 0.2f) else tc.cpuAccent
                ),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(if (granted) appText("مفعل", "Active") else appText("تفعيل", "Enable"))
            }
        }
    }
}
