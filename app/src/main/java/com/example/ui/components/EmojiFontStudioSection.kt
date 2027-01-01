package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AppFontPreset
import com.example.ui.localization.appText
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.fontFamilyForPreset

private data class EmojiCategory(
    val titleAr: String,
    val titleEn: String,
    val iconGlyph: String,
    val emojis: List<String>
)

private val EMOJI_CATEGORIES: List<EmojiCategory> = listOf(
    EmojiCategory(
        "وجوه وتعابير", "Smileys", "😀",
        listOf(
            "😀", "😃", "😄", "😁", "😆", "😅", "🤣", "😂", "🙂", "🙃", "😉", "😊", "😇", "🥰", "😍", "🤩",
            "😘", "😗", "😚", "😙", "🥲", "😋", "😛", "😜", "🤪", "😝", "🤑", "🤗", "🤭", "🤫", "🤔", "🫡",
            "🤐", "🤨", "😐", "😑", "😶", "😏", "😒", "🙄", "😬", "😌", "😔", "😪", "🤤", "😴", "😷", "🤒",
            "🤕", "🤢", "🤮", "🤧", "🥵", "🥶", "🥴", "😵", "🤯", "🤠", "🥳", "🥸", "😎", "🤓", "🧐", "😕",
            "😟", "🙁", "😮", "😯", "😲", "😳", "🥺", "🥹", "😦", "😧", "😨", "😰", "😥", "😢", "😭", "😱",
            "😖", "😣", "😞", "😓", "😩", "😫", "🥱", "😤", "😡", "😠", "🤬", "😈", "👿", "💀", "🤡", "👻"
        )
    ),
    EmojiCategory(
        "قلوب وأيادي", "Hearts & Hands", "❤️",
        listOf(
            "❤️", "🧡", "💛", "💚", "💙", "💜", "🖤", "🤍", "🤎", "🩷", "🩵", "🩶", "💔", "❤️‍🔥", "💕", "💞",
            "💓", "💗", "💖", "💘", "💝", "💟", "🫶", "👍", "👎", "👌", "🤌", "🤏", "✌️", "🤞", "🫰", "🤟",
            "🤘", "🤙", "👈", "👉", "👆", "👇", "☝️", "✋", "🤚", "🖐️", "🖖", "👋", "👏", "🙌", "🤝", "🙏",
            "💪", "🦾", "✍️", "💅", "🤳", "🫡", "🫂", "👑", "💎", "✨", "⭐", "🌟", "🔥", "💯", "🎉", "🎊"
        )
    ),
    EmojiCategory(
        "طبيعة وطقس", "Nature", "🌿",
        listOf(
            "🌞", "🌝", "🌚", "⭐", "🌟", "🌠", "☁️", "⛅", "⛈️", "🌤️", "🌧️", "🌨️", "🌩️", "🌪️", "🌫️", "🌈",
            "⚡", "❄️", "☃️", "🔥", "💧", "🌊", "🌍", "🌎", "🌏", "🌙", "🌑", "🌒", "🌓", "🌔", "🌕", "🌸",
            "🌺", "🌻", "🌹", "🌷", "🌼", "🌿", "☘️", "🍀", "🍁", "🍂", "🍃", "🌴", "🌲", "🌳", "🌵", "🌱",
            "🦁", "🐯", "🐺", "🦊", "🐻", "🐼", "🐨", "🐶", "🐱", "🐰", "🦄", "🦅", "🦉", "🦋", "🐬", "🦈"
        )
    ),
    EmojiCategory(
        "ألعاب وتقنية", "Tech & Gaming", "🎮",
        listOf(
            "🎮", "🕹️", "🎯", "🎲", "♟️", "🏆", "🥇", "🥈", "🥉", "🏅", "🎖️", "⚽", "🏀", "🏈", "⚾", "🎾",
            "📱", "📲", "💻", "🖥️", "🖨️", "⌨️", "🖱️", "🖲️", "💾", "💿", "📀", "📷", "📸", "📹", "🎥", "🎧",
            "🎤", "🔊", "🔋", "🪫", "🔌", "💡", "🔦", "🛰️", "📡", "🚀", "🛸", "🤖", "⚙️", "🔧", "🔨", "🛠️",
            "🛡️", "🔒", "🔓", "🔑", "🗝️", "🔔", "🔕", "📶", "🌐", "⏱️", "⏰", "📊", "📈", "📉", "🧠", "⚡"
        )
    ),
    EmojiCategory(
        "طعام وسفر", "Food & Travel", "🚀",
        listOf(
            "🍎", "🍏", "🍊", "🍋", "🍌", "🍉", "🍇", "🍓", "🫐", "🍒", "🍑", "🥭", "🍍", "🥥", "🥝", "🥑",
            "🍕", "🍔", "🍟", "🌭", "🌮", "🌯", "🥙", "🍗", "🍖", "🍝", "🍜", "🍣", "🍤", "🍩", "🍪", "🎂",
            "🍰", "🧁", "🍫", "🍬", "☕", "🍵", "🧃", "🥤", "🧋", "🧊", "🚗", "🚕", "🚙", "🏎️", "🚓", "🚑",
            "✈️", "🛫", "🛬", "🚁", "🚢", "🚆", "🚇", "🚲", "🛵", "🏍️", "🏖️", "🏔️", "🏝️", "🕌", "🕋", "🏙️"
        )
    ),
    EmojiCategory(
        "رموز وعلامات", "Symbols", "✨",
        listOf(
            "✅", "☑️", "✔️", "❌", "❎", "➕", "➖", "✖️", "➗", "♾️", "‼️", "⁉️", "❓", "❔", "❗", "⚠️",
            "🚫", "⛔", "♻️", "🔰", "⭕", "🔴", "🟠", "🟡", "🟢", "🔵", "🟣", "⚫", "⚪", "🟤", "🔶", "🔷",
            "🔸", "🔹", "🔺", "🔻", "💠", "🔘", "🔲", "🔳", "▪️", "▫️", "▶️", "⏸️", "⏹️", "⏺️", "⏭️", "⏮️",
            "🔀", "🔁", "🔂", "⬆️", "⬇️", "⬅️", "➡️", "↗️", "↘️", "↙️", "↖️", "↕️", "↔️", "🔄", "🆕", "🆒"
        )
    )
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EmojiFontStudioSection(
    activeFont: AppFontPreset,
    onSelectFont: (AppFontPreset) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tc = LocalTelemetryColors.current
    var selectedCategoryIdx by remember { mutableIntStateOf(0) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var recentCopied by remember { mutableStateOf(listOf<String>()) }

    val activeCategory = EMOJI_CATEGORIES[selectedCategoryIdx.coerceIn(0, EMOJI_CATEGORIES.lastIndex)]
    val copiedPrefix = appText("تم نسخ:", "Copied:")
    val fontSavedText = appText("تم حفظ ملف الخط في مجلد Downloads!", "Font .ttf saved to Downloads!")
    val fontSaveErrorText = appText("تعذر حفظ الخط", "Failed to save font")

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, tc.cardBorder),
        modifier = modifier
            .fillMaxWidth()
            .testTag("emoji_font_studio_section")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Fonts Studio Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.FontDownload, contentDescription = null, tint = tc.cpuAccent)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = appText("محرك الخطوط الحقيقية (11 خط مدمج)", "Real Fonts Engine (11 Local TTF)"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = appText(
                            "معاينة مباشرة للغة العربية والإنجليزية والأرقام مع إمكانية حفظ ملف الخط",
                            "Live Arabic/Latin preview — apply across the entire app or export .ttf"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = tc.mutedText
                    )
                }
            }

            // Live Font Cards Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppFontPreset.entries.forEach { preset ->
                    val isSelected = activeFont == preset
                    val family = fontFamilyForPreset(preset)
                    Surface(
                        onClick = { onSelectFont(preset) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) tc.cpuAccent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) tc.cpuAccent else tc.cardBorder),
                        modifier = Modifier
                            .width(148.dp)
                            .testTag("font_card_${preset.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = appText(preset.labelAr, preset.labelEn),
                                    fontFamily = family,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isSelected) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = tc.cpuAccent, modifier = Modifier.size(16.dp))
                                }
                            }
                            Text(
                                text = "أبجد هوز • Abc 123",
                                fontFamily = family,
                                fontSize = 12.sp,
                                color = tc.mutedText,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    val saved = exportBundledFontToDownloads(context, activeFont)
                    feedbackMessage = if (saved) fontSavedText else fontSaveErrorText
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("export_font_ttf_button")
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = appText(
                        "حفظ خط «${activeFont.labelAr}» (.ttf) في Downloads",
                        "Export '${activeFont.labelEn}' (.ttf) to Downloads"
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Real Unicode Emoji Browser
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Mood, contentDescription = null, tint = tc.ramAccent)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = appText("متصفح الإيموجيات الحقيقية (${EMOJI_CATEGORIES.sumOf { it.emojis.size }}+)", "Real Unicode Emoji Picker (${EMOJI_CATEGORIES.sumOf { it.emojis.size }}+)"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = appText(
                            "اضغط على أي إيموجي لنسخه فوراً. (استبدال إيموجي النظام في التطبيقات الأخرى يتطلب روت أو متجر سمات المصنّع).",
                            "Tap any emoji to copy instantly. (Replacing system-wide emojis in other apps requires root or OEM theme store)."
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = tc.mutedText
                    )
                }
            }

            if (feedbackMessage != null) {
                Text(
                    text = feedbackMessage.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = tc.ramAccent
                )
            }

            // Category Filter Chips
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                EMOJI_CATEGORIES.forEachIndexed { idx, cat ->
                    FilterChip(
                        selected = selectedCategoryIdx == idx,
                        onClick = { selectedCategoryIdx = idx },
                        label = { Text("${cat.iconGlyph} ${appText(cat.titleAr, cat.titleEn)}") },
                        modifier = Modifier.testTag("emoji_cat_$idx")
                    )
                }
            }

            // Recently Copied Row
            if (recentCopied.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = appText("الأخيرة:", "Recent:"),
                        style = MaterialTheme.typography.labelSmall,
                        color = tc.mutedText
                    )
                    recentCopied.forEach { emoji ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = tc.ramAccent.copy(alpha = 0.14f),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    copyText(context, emoji)
                                    feedbackMessage = "$copiedPrefix $emoji"
                                }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Text(text = emoji, fontSize = 20.sp)
                            }
                        }
                    }
                }
            }

            // Emoji Grid
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                activeCategory.emojis.forEach { emoji ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.40f),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clickable {
                                copyText(context, emoji)
                                recentCopied = (listOf(emoji) + recentCopied).distinct().take(12)
                                feedbackMessage = "$copiedPrefix $emoji"
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(text = emoji, fontSize = 22.sp)
                        }
                    }
                }
            }
        }
    }
}

private fun copyText(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("emoji", text))
}

private fun exportBundledFontToDownloads(context: Context, preset: AppFontPreset): Boolean {
    val resId = when (preset) {
        AppFontPreset.CAIRO -> R.font.cairo
        AppFontPreset.TAJAWAL -> R.font.tajawal
        AppFontPreset.ALMARAI -> R.font.almarai
        AppFontPreset.READEX_PRO -> R.font.readex_pro
        AppFontPreset.IBM_PLEX_ARABIC -> R.font.ibm_plex_sans_arabic
        AppFontPreset.PLUS_JAKARTA -> R.font.plus_jakarta_sans
        AppFontPreset.DM_SANS -> R.font.dm_sans
        AppFontPreset.SPACE_GROTESK -> R.font.space_grotesk
        AppFontPreset.OUTFIT -> R.font.outfit
        AppFontPreset.PLAYFAIR -> R.font.playfair_display
        AppFontPreset.JETBRAINS_MONO -> R.font.jetbrains_mono
    }
    val fileName = "AManager_${preset.name.lowercase()}.ttf"
    return runCatching {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "font/ttf")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
        }
        val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: return false
        context.resources.openRawResource(resId).use { input ->
            context.contentResolver.openOutputStream(uri)?.use { output ->
                input.copyTo(output)
            } ?: return false
        }
        true
    }.getOrDefault(false)
}
