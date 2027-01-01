package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.launcher.LauncherStyle
import com.example.ui.localization.appText
import com.example.ui.theme.LocalGlassmorphismConfig
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.glassSurface

/**
 * Top section of Theme Studio presenting 5 structurally distinct System Home Launchers
 * (iPhone iOS, Samsung One UI, Pixel Android, Nothing OS, HyperOS) with visual mini wireframes
 * and one-tap Default Home App activation.
 */
@Composable
fun LauncherStudioSection(
    activeStyle: LauncherStyle,
    isDefaultHome: Boolean,
    onSelectStyle: (LauncherStyle) -> Unit,
    onSetAsDefaultHome: () -> Unit,
    onPreviewLauncher: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val tc = LocalTelemetryColors.current
    val glass = LocalGlassmorphismConfig.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .glassSurface(
                shape = RoundedCornerShape(22.dp),
                baseColor = cs.surface,
                config = glass,
                accentGlow = cs.primary
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = appText("لانشر النظام الحقيقي (5 تخطيطات)", "System Home Launcher (5 Layouts)"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface
                )
                Text(
                    text = appText(
                        "يغيّر شاشة هاتفك الرئيسية بالكامل إلى آيفون أو سامسونج أو بيكسل بدون روت",
                        "Transforms your actual phone Home Screen into iOS, One UI, or Pixel without root"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = tc.mutedText
                )
            }
            if (isDefaultHome) {
                Surface(
                    shape = CircleShape,
                    color = tc.ramAccent.copy(alpha = 0.16f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = tc.ramAccent, modifier = Modifier.size(14.dp))
                        Text(appText("مفعّل", "Active"), style = MaterialTheme.typography.labelSmall, color = tc.ramAccent)
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LauncherStyle.entries.forEach { style ->
                val selected = style == activeStyle
                Column(
                    modifier = Modifier
                        .width(136.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            if (selected) cs.primary.copy(alpha = 0.16f) else cs.surfaceVariant.copy(alpha = 0.45f)
                        )
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) cs.primary else tc.cardBorder,
                            shape = RoundedCornerShape(18.dp)
                        )
                        .clickable { onSelectStyle(style) }
                        .padding(10.dp)
                        .testTag("launcher_style_card_${style.name}"),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LauncherMiniWireframe(style = style)
                    Text(
                        text = appText(style.labelAr, style.labelEn),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${style.columns}×${style.rows} • ${style.dockMaxItems} Dock",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) cs.primary else tc.mutedText
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onSetAsDefaultHome,
                colors = ButtonDefaults.buttonColors(containerColor = cs.primary),
                modifier = Modifier
                    .weight(1.3f)
                    .height(48.dp)
                    .testTag("set_default_home_button")
            ) {
                Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = appText(
                        if (isDefaultHome) "تبديل اللانشر" else "تعيين كلانشر للهاتف",
                        if (isDefaultHome) "Switch Home" else "Set as Home"
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = onPreviewLauncher,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("preview_launcher_button")
            ) {
                Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(appText("معاينة حية", "Preview"), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun LauncherMiniWireframe(style: LauncherStyle) {
    val bgBrush = when (style) {
        LauncherStyle.IOS -> Brush.verticalGradient(listOf(Color(0xFF0A1E3D), Color(0xFF1A437A)))
        LauncherStyle.ONE_UI -> Brush.verticalGradient(listOf(Color(0xFF0B1120), Color(0xFF15294B)))
        LauncherStyle.PIXEL -> Brush.verticalGradient(listOf(Color(0xFF14211D), Color(0xFF213A30)))
        LauncherStyle.NOTHING -> Brush.verticalGradient(listOf(Color(0xFF050505), Color(0xFF111114)))
        LauncherStyle.HYPER_OS -> Brush.verticalGradient(listOf(Color(0xFF19132E), Color(0xFF2E1E4A)))
    }
    val dotShape = if (style == LauncherStyle.PIXEL || style == LauncherStyle.NOTHING) CircleShape else RoundedCornerShape(4.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgBrush)
            .padding(7.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        when (style) {
            LauncherStyle.IOS -> Box(Modifier.width(34.dp).height(7.dp).clip(CircleShape).background(Color.Black))
            LauncherStyle.ONE_UI -> Box(Modifier.width(36.dp).height(14.dp).clip(RoundedCornerShape(4.dp)).background(Color.White.copy(0.22f)))
            LauncherStyle.PIXEL -> Row(Modifier.fillMaxWidth()) {
                Box(Modifier.width(48.dp).height(10.dp).clip(CircleShape).background(Color(0xFF86EFAC).copy(0.45f)))
            }
            LauncherStyle.NOTHING -> Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.size(18.dp).clip(CircleShape).border(1.dp, Color.White.copy(0.45f), CircleShape))
                Box(Modifier.size(18.dp).clip(CircleShape).border(1.dp, Color(0xFFEF4444), CircleShape))
            }
            LauncherStyle.HYPER_OS -> Box(
                Modifier.fillMaxWidth().height(18.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFFF59E0B).copy(0.35f))
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(2) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(style.columns.coerceAtMost(5)) {
                        Box(
                            Modifier
                                .size(if (style.columns == 5) 11.dp else 13.dp)
                                .clip(dotShape)
                                .background(
                                    if (style == LauncherStyle.NOTHING) Color.White.copy(0.30f)
                                    else Color.White.copy(0.62f)
                                )
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (style == LauncherStyle.ONE_UI) {
                Box(Modifier.fillMaxWidth(0.85f).height(5.dp).clip(CircleShape).background(Color.White.copy(0.35f)))
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(if (style == LauncherStyle.HYPER_OS) CircleShape else RoundedCornerShape(6.dp))
                    .background(Color.White.copy(0.24f))
            )
            if (style == LauncherStyle.PIXEL) {
                Box(Modifier.fillMaxWidth(0.85f).height(5.dp).clip(CircleShape).background(Color(0xFFBBF7D0).copy(0.55f)))
            }
        }
    }
}

/**
 * Prominent disclosure dialog required before directing users to Android Accessibility Settings
 * to enable device-wide split-screen toggling.
 */
@Composable
fun SplitAccessibilityDisclosureDialog(
    isOpen: Boolean,
    onConfirmOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    if (!isOpen) return
    val cs = MaterialTheme.colorScheme
    val tc = LocalTelemetryColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Splitscreen, contentDescription = null, tint = cs.primary) },
        title = {
            Text(
                appText("تقسيم الشاشة والنوافذ الحرة (آمن لـ Play Protect)", "Play-Protect-Safe Split & Freeform"),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    appText(
                        "تم إزالة صلاحية إمكانية الوصول عمداً حتى لا تحظر خدمة Google Play للحماية تثبيت التطبيق. يمكنك استخدام الشاشة المزدوجة المدمجة فوراً أو تفعيل «النوافذ الحرة» (Freeform) من خيارات المطور.",
                        "Accessibility permission is intentionally omitted so Google Play Protect allows clean installation. Use the built-in Dual-Pane workspace instantly, or enable Freeform windows in Developer Options."
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = tc.ramAccent.copy(alpha = 0.12f)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = tc.ramAccent, modifier = Modifier.size(18.dp))
                        Text(
                            appText(
                                "أفضل طريقة لتقسيم تطبيقين على أندرويد بدون روت: افتح «التطبيقات الحديثة» -> اضغط أيقونة التطبيق -> اختر «تقسيم الشاشة».",
                                "Best root-free OS split: open Recents -> tap the app icon -> choose Split Screen."
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurface
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmOpenSettings,
                modifier = Modifier.height(48.dp).testTag("confirm_open_dev_freeform_settings")
            ) {
                Text(appText("فتح خيارات المطور", "Open Developer Options"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text(appText("المتابعة هنا", "Stay Here"))
            }
        }
    )
}
