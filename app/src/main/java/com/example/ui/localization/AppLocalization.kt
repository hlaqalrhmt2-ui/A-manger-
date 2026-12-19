package com.example.ui.localization

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricSmall

enum class AppLanguage(
    val code: String,
    val displayName: String,
    val nativeName: String,
    val shortBadge: String,
    val isRtl: Boolean
) {
    ARABIC("ARABIC", "Arabic", "العربية", "عربي", true),
    ENGLISH("ENGLISH", "English", "English", "EN", false),
    FRENCH("FRENCH", "French", "Français", "FR", false),
    SPANISH("SPANISH", "Spanish", "Español", "ES", false),
    GERMAN("GERMAN", "German", "Deutsch", "DE", false),
    TURKISH("TURKISH", "Turkish", "Türkçe", "TR", false),
    RUSSIAN("RUSSIAN", "Russian", "Русский", "RU", false),
    CHINESE("CHINESE", "Chinese", "中文", "中文", false),
    JAPANESE("JAPANESE", "Japanese", "日本語", "日", false),
    KOREAN("KOREAN", "Korean", "한국어", "한", false),
    PORTUGUESE("PORTUGUESE", "Portuguese", "Português", "PT", false),
    ITALIAN("ITALIAN", "Italian", "Italiano", "IT", false),
    HINDI("HINDI", "Hindi", "हिन्दी", "HI", false),
    INDONESIAN("INDONESIAN", "Indonesian", "Bahasa Indonesia", "ID", false),
    PERSIAN("PERSIAN", "Persian", "فارسی", "FA", true),
    URDU("URDU", "Urdu", "اردو", "UR", true);

    companion object {
        fun fromString(value: String): AppLanguage {
            return entries.firstOrNull {
                it.name.equals(value, ignoreCase = true) ||
                    it.code.equals(value, ignoreCase = true)
            } ?: ARABIC
        }
    }
}

val LocalAppLanguage = compositionLocalOf { AppLanguage.ARABIC }

@Composable
fun appText(ar: String, en: String): String {
    val lang = LocalAppLanguage.current
    return appTextForEnum(lang, ar, en)
}

fun appTextForLang(language: String, ar: String, en: String): String {
    return appTextForEnum(AppLanguage.fromString(language), ar, en)
}

fun appTextForEnum(lang: AppLanguage, ar: String, en: String): String {
    return when (lang) {
        AppLanguage.ARABIC -> ar
        AppLanguage.ENGLISH -> en
        else -> MULTI_LANG_TRANSLATIONS[en]?.get(lang)
            ?: EXTENDED_LANG_TRANSLATIONS[en]?.get(lang)
            ?: translateDynamicPattern(lang, en)
            ?: translatePhraseFallback(lang, en)
    }
}

fun getLayoutDirectionForLanguage(language: String): LayoutDirection {
    return if (AppLanguage.fromString(language).isRtl) {
        LayoutDirection.Rtl
    } else {
        LayoutDirection.Ltr
    }
}

@Composable
fun LanguagePickerDialog(
    isOpen: Boolean,
    selectedLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    if (!isOpen) return
    val tc = LocalTelemetryColors.current
    var query by remember { mutableStateOf("") }
    val filtered = remember(query) {
        if (query.isBlank()) AppLanguage.entries
        else AppLanguage.entries.filter {
            it.displayName.contains(query, ignoreCase = true) ||
                it.nativeName.contains(query, ignoreCase = true) ||
                it.code.contains(query, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Rounded.Language, contentDescription = null, tint = tc.cpuAccent)
                Text(
                    text = appText("اختر لغة التطبيق (${AppLanguage.entries.size} لغة)", "Choose Language (${AppLanguage.entries.size})"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(appText("ابحث عن لغة...", "Search language...")) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("language_search_input")
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { it.code }) { lang ->
                        val isSelected = lang == selectedLanguage
                        Surface(
                            onClick = {
                                onSelectLanguage(lang)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) tc.ramAccent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            border = BorderStroke(1.dp, if (isSelected) tc.ramAccent else tc.cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("lang_option_${lang.code.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isSelected) tc.ramAccent.copy(alpha = 0.24f) else tc.cpuAccent.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = lang.shortBadge,
                                            style = MonoMetricSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) tc.ramAccent else tc.cpuAccent,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = lang.nativeName,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = lang.displayName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tc.mutedText
                                        )
                                    }
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = tc.ramAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(appText("إغلاق", "Close"))
            }
        }
    )
}

/**
 * Multi-language dictionary covering navigation, core controls, download engine,
 * splash/setup wizard, tools, and diagnostics across all 16 supported world languages.
 */
private val MULTI_LANG_TRANSLATIONS: Map<String, Map<AppLanguage, String>> = mapOf(
    "Home" to mapOf(
        AppLanguage.FRENCH to "Accueil", AppLanguage.SPANISH to "Inicio", AppLanguage.GERMAN to "Start",
        AppLanguage.TURKISH to "Ana Sayfa", AppLanguage.RUSSIAN to "Главная", AppLanguage.CHINESE to "首页",
        AppLanguage.JAPANESE to "ホーム", AppLanguage.KOREAN to "홈", AppLanguage.PORTUGUESE to "Início",
        AppLanguage.ITALIAN to "Home", AppLanguage.HINDI to "होम", AppLanguage.INDONESIAN to "Beranda",
        AppLanguage.PERSIAN to "خانه", AppLanguage.URDU to "ہوم"
    ),
    "Perf" to mapOf(
        AppLanguage.FRENCH to "Perf", AppLanguage.SPANISH to "Rend", AppLanguage.GERMAN to "Leistung",
        AppLanguage.TURKISH to "Perf", AppLanguage.RUSSIAN to "Мощь", AppLanguage.CHINESE to "性能",
        AppLanguage.JAPANESE to "性能", AppLanguage.KOREAN to "성능", AppLanguage.PORTUGUESE to "Desemp",
        AppLanguage.ITALIAN to "Prestaz", AppLanguage.HINDI to "प्रदर्शन", AppLanguage.INDONESIAN to "Kinerja",
        AppLanguage.PERSIAN to "عملکرد", AppLanguage.URDU to "کارکردگی"
    ),
    "Battery" to mapOf(
        AppLanguage.FRENCH to "Batterie", AppLanguage.SPANISH to "Batería", AppLanguage.GERMAN to "Akku",
        AppLanguage.TURKISH to "Pil", AppLanguage.RUSSIAN to "Батарея", AppLanguage.CHINESE to "电池",
        AppLanguage.JAPANESE to "バッテリー", AppLanguage.KOREAN to "배터리", AppLanguage.PORTUGUESE to "Bateria",
        AppLanguage.ITALIAN to "Batteria", AppLanguage.HINDI to "बैटरी", AppLanguage.INDONESIAN to "Baterai",
        AppLanguage.PERSIAN to "باتری", AppLanguage.URDU to "بیٹری"
    ),
    "Tasks" to mapOf(
        AppLanguage.FRENCH to "Tâches", AppLanguage.SPANISH to "Tareas", AppLanguage.GERMAN to "Tasks",
        AppLanguage.TURKISH to "Görevler", AppLanguage.RUSSIAN to "Задачи", AppLanguage.CHINESE to "任务",
        AppLanguage.JAPANESE to "タスク", AppLanguage.KOREAN to "작업", AppLanguage.PORTUGUESE to "Tarefas",
        AppLanguage.ITALIAN to "Attività", AppLanguage.HINDI to "कार्य", AppLanguage.INDONESIAN to "Tugas",
        AppLanguage.PERSIAN to "وظایف", AppLanguage.URDU to "ٹاسکس"
    ),
    "Games" to mapOf(
        AppLanguage.FRENCH to "Jeux", AppLanguage.SPANISH to "Juegos", AppLanguage.GERMAN to "Spiele",
        AppLanguage.TURKISH to "Oyun", AppLanguage.RUSSIAN to "Игры", AppLanguage.CHINESE to "游戏",
        AppLanguage.JAPANESE to "ゲーム", AppLanguage.KOREAN to "게임", AppLanguage.PORTUGUESE to "Jogos",
        AppLanguage.ITALIAN to "Giochi", AppLanguage.HINDI to "गेम्स", AppLanguage.INDONESIAN to "Game",
        AppLanguage.PERSIAN to "بازی‌ها", AppLanguage.URDU to "گیمز"
    ),
    "Downloads" to mapOf(
        AppLanguage.FRENCH to "Téléch.", AppLanguage.SPANISH to "Descarg", AppLanguage.GERMAN to "Downl.",
        AppLanguage.TURKISH to "İndir", AppLanguage.RUSSIAN to "Загрузки", AppLanguage.CHINESE to "下载",
        AppLanguage.JAPANESE to "ダウン", AppLanguage.KOREAN to "다운로드", AppLanguage.PORTUGUESE to "Baixar",
        AppLanguage.ITALIAN to "Scarica", AppLanguage.HINDI to "डाउनलोड", AppLanguage.INDONESIAN to "Unduh",
        AppLanguage.PERSIAN to "دانلودها", AppLanguage.URDU to "ڈاؤن لوڈز"
    ),
    "Tools" to mapOf(
        AppLanguage.FRENCH to "Outils", AppLanguage.SPANISH to "Herram", AppLanguage.GERMAN to "Tools",
        AppLanguage.TURKISH to "Araçlar", AppLanguage.RUSSIAN to "Утилиты", AppLanguage.CHINESE to "工具",
        AppLanguage.JAPANESE to "ツール", AppLanguage.KOREAN to "도구", AppLanguage.PORTUGUESE to "Ferram",
        AppLanguage.ITALIAN to "Strum", AppLanguage.HINDI to "उपकरण", AppLanguage.INDONESIAN to "Alat",
        AppLanguage.PERSIAN to "ابزارها", AppLanguage.URDU to "ٹولز"
    ),
    "Clean" to mapOf(
        AppLanguage.FRENCH to "Nettoyer", AppLanguage.SPANISH to "Limpiar", AppLanguage.GERMAN to "Berein.",
        AppLanguage.TURKISH to "Temizle", AppLanguage.RUSSIAN to "Очистка", AppLanguage.CHINESE to "清理",
        AppLanguage.JAPANESE to "掃除", AppLanguage.KOREAN to "정리", AppLanguage.PORTUGUESE to "Limpar",
        AppLanguage.ITALIAN to "Pulisci", AppLanguage.HINDI to "क्लीन", AppLanguage.INDONESIAN to "Bersih",
        AppLanguage.PERSIAN to "پاکسازی", AppLanguage.URDU to "صفائی"
    ),
    "Live Performance" to mapOf(
        AppLanguage.FRENCH to "Performance en direct", AppLanguage.SPANISH to "Rendimiento en vivo",
        AppLanguage.GERMAN to "Echtzeit-Leistung", AppLanguage.TURKISH to "Canlı Performans",
        AppLanguage.RUSSIAN to "Мониторинг", AppLanguage.CHINESE to "实时性能",
        AppLanguage.JAPANESE to "リアルタイム性能", AppLanguage.KOREAN to "실시간 성능",
        AppLanguage.PORTUGUESE to "Desempenho ao vivo", AppLanguage.ITALIAN to "Prestazioni live",
        AppLanguage.HINDI to "लाइव प्रदर्शन", AppLanguage.INDONESIAN to "Performa Langsung",
        AppLanguage.PERSIAN to "عملکرد زنده", AppLanguage.URDU to "براہ راست کارکردگی"
    ),
    "Game Mode" to mapOf(
        AppLanguage.FRENCH to "Mode Jeu", AppLanguage.SPANISH to "Modo Juego",
        AppLanguage.GERMAN to "Spielmodus", AppLanguage.TURKISH to "Oyun Modu",
        AppLanguage.RUSSIAN to "Игровой режим", AppLanguage.CHINESE to "游戏模式",
        AppLanguage.JAPANESE to "ゲームモード", AppLanguage.KOREAN to "게임 모드",
        AppLanguage.PORTUGUESE to "Modo Jogo", AppLanguage.ITALIAN to "Modalità Gioco",
        AppLanguage.HINDI to "गेम मोड", AppLanguage.INDONESIAN to "Mode Game",
        AppLanguage.PERSIAN to "حالت بازی", AppLanguage.URDU to "گیم موڈ"
    ),
    "Lite Mode" to mapOf(
        AppLanguage.FRENCH to "Mode Léger", AppLanguage.SPANISH to "Modo Ligero",
        AppLanguage.GERMAN to "Lite-Modus", AppLanguage.TURKISH to "Hafif Mod",
        AppLanguage.RUSSIAN to "Облегчённый режим", AppLanguage.CHINESE to "轻量模式",
        AppLanguage.JAPANESE to "ライトモード", AppLanguage.KOREAN to "라이트 모드",
        AppLanguage.PORTUGUESE to "Modo Leve", AppLanguage.ITALIAN to "Modalità Leggera",
        AppLanguage.HINDI to "लाइट मोड", AppLanguage.INDONESIAN to "Mode Ringan",
        AppLanguage.PERSIAN to "حالت سبک", AppLanguage.URDU to "لائٹ موڈ"
    ),
    "System Tools & Control" to mapOf(
        AppLanguage.FRENCH to "Outils Système", AppLanguage.SPANISH to "Herramientas del Sistema",
        AppLanguage.GERMAN to "Systemwerkzeuge", AppLanguage.TURKISH to "Sistem Araçları",
        AppLanguage.RUSSIAN to "Системные утилиты", AppLanguage.CHINESE to "系统工具与控制",
        AppLanguage.JAPANESE to "システムツール", AppLanguage.KOREAN to "시스템 도구",
        AppLanguage.PORTUGUESE to "Ferramentas do Sistema", AppLanguage.ITALIAN to "Strumenti di Sistema",
        AppLanguage.HINDI to "सिस्टम टूल्स", AppLanguage.INDONESIAN to "Alat Sistem",
        AppLanguage.PERSIAN to "ابزارهای سیستم", AppLanguage.URDU to "سسٹم ٹولز"
    ),
    "Background" to mapOf(
        AppLanguage.FRENCH to "Arrière-plan", AppLanguage.SPANISH to "Fondo", AppLanguage.GERMAN to "Hintergrund",
        AppLanguage.TURKISH to "Arka Plan", AppLanguage.RUSSIAN to "Фоновые", AppLanguage.CHINESE to "后台",
        AppLanguage.JAPANESE to "バック", AppLanguage.KOREAN to "백그라운드", AppLanguage.PORTUGUESE to "Fundo",
        AppLanguage.ITALIAN to "Sfondo", AppLanguage.HINDI to "बैकग्राउंड", AppLanguage.INDONESIAN to "Latar",
        AppLanguage.PERSIAN to "پس‌زمینه", AppLanguage.URDU to "پس منظر"
    ),
    "Smart" to mapOf(
        AppLanguage.FRENCH to "Avancé", AppLanguage.SPANISH to "Avanzado", AppLanguage.GERMAN to "Erweitert",
        AppLanguage.TURKISH to "Akıllı", AppLanguage.RUSSIAN to "Утилиты", AppLanguage.CHINESE to "智能工具",
        AppLanguage.JAPANESE to "スマート", AppLanguage.KOREAN to "스마트", AppLanguage.PORTUGUESE to "Intelig.",
        AppLanguage.ITALIAN to "Smart", AppLanguage.HINDI to "स्मार्ट", AppLanguage.INDONESIAN to "Pintar",
        AppLanguage.PERSIAN to "هوشمند", AppLanguage.URDU to "اسمارٹ"
    ),
    "Wi-Fi" to mapOf(
        AppLanguage.RUSSIAN to "Wi-Fi", AppLanguage.CHINESE to "网络", AppLanguage.JAPANESE to "Wi-Fi",
        AppLanguage.KOREAN to "와이파이", AppLanguage.PERSIAN to "وای‌فای", AppLanguage.URDU to "وائی فائی"
    ),
    "Charging" to mapOf(
        AppLanguage.FRENCH to "Charge", AppLanguage.SPANISH to "Carga", AppLanguage.GERMAN to "Laden",
        AppLanguage.TURKISH to "Şarj", AppLanguage.RUSSIAN to "Зарядка", AppLanguage.CHINESE to "充电",
        AppLanguage.JAPANESE to "充電", AppLanguage.KOREAN to "충전", AppLanguage.PORTUGUESE to "Carga",
        AppLanguage.ITALIAN to "Ricarica", AppLanguage.HINDI to "चार्जिंग", AppLanguage.INDONESIAN to "Pengisian",
        AppLanguage.PERSIAN to "شارژ", AppLanguage.URDU to "چارجنگ"
    ),
    "IDM 128x Download Engine" to mapOf(
        AppLanguage.FRENCH to "Téléchargeur IDM 128x", AppLanguage.SPANISH to "Descargador IDM 128x",
        AppLanguage.GERMAN to "IDM 128x Downloader", AppLanguage.TURKISH to "IDM 128x İndirme Motoru",
        AppLanguage.RUSSIAN to "Менеджер загрузок 128x", AppLanguage.CHINESE to "IDM 128线程下载引擎",
        AppLanguage.JAPANESE to "IDM 128並列ダウンロード", AppLanguage.KOREAN to "IDM 128스레드 다운로더",
        AppLanguage.PORTUGUESE to "Gerenciador IDM 128x", AppLanguage.ITALIAN to "Download Manager 128x",
        AppLanguage.HINDI to "IDM 128x डाउनलोड इंजन", AppLanguage.INDONESIAN to "Mesin Unduh IDM 128x",
        AppLanguage.PERSIAN to "موتور دانلود IDM 128x", AppLanguage.URDU to "IDM 128x ڈاؤن لوڈ انجن"
    ),
    "Browser & Sniffer" to mapOf(
        AppLanguage.FRENCH to "Navigateur & Détecteur", AppLanguage.SPANISH to "Navegador y Detector",
        AppLanguage.GERMAN to "Browser & Sniffer", AppLanguage.TURKISH to "Tarayıcı & Medya Yakalayıcı",
        AppLanguage.RUSSIAN to "Браузер и перехватчик", AppLanguage.CHINESE to "浏览器与媒体嗅探",
        AppLanguage.JAPANESE to "ブラウザ＆メディア検出", AppLanguage.KOREAN to "브라우저 & 미디어 추출기",
        AppLanguage.PORTUGUESE to "Navegador & Captura", AppLanguage.ITALIAN to "Browser & Cattura",
        AppLanguage.HINDI to "ब्राउज़र और मीडिया डिटेक्टर", AppLanguage.INDONESIAN to "Browser & Sniffer Media",
        AppLanguage.PERSIAN to "مرورگر و ردیاب رسانه", AppLanguage.URDU to "براؤزر اور میڈیا سنیفر"
    ),
    "Welcome to A Manager" to mapOf(
        AppLanguage.FRENCH to "Bienvenue dans A Manager", AppLanguage.SPANISH to "Bienvenido a A Manager",
        AppLanguage.GERMAN to "Willkommen bei A Manager", AppLanguage.TURKISH to "A Manager'a Hoş Geldiniz",
        AppLanguage.RUSSIAN to "Добро пожаловать в A Manager", AppLanguage.CHINESE to "欢迎使用 A Manager",
        AppLanguage.JAPANESE to "A Manager へようこそ", AppLanguage.KOREAN to "A Manager에 오신 것을 환영합니다",
        AppLanguage.PORTUGUESE to "Bem-vindo ao A Manager", AppLanguage.ITALIAN to "Benvenuto in A Manager",
        AppLanguage.HINDI to "A Manager में आपका स्वागत है", AppLanguage.INDONESIAN to "Selamat Datang di A Manager",
        AppLanguage.PERSIAN to "به A Manager خوش آمدید", AppLanguage.URDU to "A Manager میں خوش آمدید"
    ),
    "Get Started" to mapOf(
        AppLanguage.FRENCH to "Commencer", AppLanguage.SPANISH to "Comenzar", AppLanguage.GERMAN to "Loslegen",
        AppLanguage.TURKISH to "Başla", AppLanguage.RUSSIAN to "Начать", AppLanguage.CHINESE to "立即开始",
        AppLanguage.JAPANESE to "はじめる", AppLanguage.KOREAN to "시작하기", AppLanguage.PORTUGUESE to "Começar",
        AppLanguage.ITALIAN to "Inizia", AppLanguage.HINDI to "शुरू करें", AppLanguage.INDONESIAN to "Mulai",
        AppLanguage.PERSIAN to "شروع کنید", AppLanguage.URDU to "شروع کریں"
    ),
    "Next" to mapOf(
        AppLanguage.FRENCH to "Suivant", AppLanguage.SPANISH to "Siguiente", AppLanguage.GERMAN to "Weiter",
        AppLanguage.TURKISH to "İleri", AppLanguage.RUSSIAN to "Далее", AppLanguage.CHINESE to "下一步",
        AppLanguage.JAPANESE to "次へ", AppLanguage.KOREAN to "다음", AppLanguage.PORTUGUESE to "Próximo",
        AppLanguage.ITALIAN to "Avanti", AppLanguage.HINDI to "आगे", AppLanguage.INDONESIAN to "Lanjut",
        AppLanguage.PERSIAN to "بعدی", AppLanguage.URDU to "اگلا"
    ),
    "Skip" to mapOf(
        AppLanguage.FRENCH to "Ignorer", AppLanguage.SPANISH to "Omitir", AppLanguage.GERMAN to "Überspringen",
        AppLanguage.TURKISH to "Atla", AppLanguage.RUSSIAN to "Пропустить", AppLanguage.CHINESE to "跳过",
        AppLanguage.JAPANESE to "スキップ", AppLanguage.KOREAN to "건너뛰기", AppLanguage.PORTUGUESE to "Pular",
        AppLanguage.ITALIAN to "Salta", AppLanguage.HINDI to "छोड़ें", AppLanguage.INDONESIAN to "Lewati",
        AppLanguage.PERSIAN to "رد کردن", AppLanguage.URDU to "چھوڑیں"
    ),
    "Close" to mapOf(
        AppLanguage.FRENCH to "Fermer", AppLanguage.SPANISH to "Cerrar", AppLanguage.GERMAN to "Schließen",
        AppLanguage.TURKISH to "Kapat", AppLanguage.RUSSIAN to "Закрыть", AppLanguage.CHINESE to "关闭",
        AppLanguage.JAPANESE to "閉じる", AppLanguage.KOREAN to "닫기", AppLanguage.PORTUGUESE to "Fechar",
        AppLanguage.ITALIAN to "Chiudi", AppLanguage.HINDI to "बंद करें", AppLanguage.INDONESIAN to "Tutup",
        AppLanguage.PERSIAN to "بستن", AppLanguage.URDU to "بند کریں"
    )
)

object AppStrings {
    val navDashboard = "الرئيسية" to "Dashboard"
    val navPerformance = "الأداء" to "Performance"
    val navGaming = "الألعاب" to "Gaming"
    val navWifi = "الواي فاي" to "Wi-Fi"
    val navTools = "الأدوات" to "Tools"

    val appTitle = "A Manager" to "A Manager"
    val appSubtitle = "تحكم فائق • أداء متطور" to "Pro Telemetry • High Performance"
    val switchLanguage = "تغيير اللغة" to "Switch Language"
    val updateApp = "تحديث التطبيق" to "Update App"
    val versionLabel = "الإصدار" to "Version"

    val cpuFrequency = "سرعة المعالج" to "CPU Frequency"
    val cpuSpeedGhz = "غيغاهيرتز" to "GHz"
    val cpuAvgClock = "متوسط التردد" to "Avg Frequency"
    val cpuPeakClock = "التردد الأقصى" to "Peak Frequency"
    val cpuBoostTitle = "تسريع تردد المعالج" to "CPU Clock Booster"
    val cpuBoostSubtitle = "رفع تردد الأنوية وتقليل زمن استجابة المهام" to "Boost core clocks and reduce task latency"

    val batteryDischarger = "مفرغ الشحنات وحماية البورد" to "Surge Protector & Discharger"
    val chargerWattage = "قدرة الشحن" to "Charging Power"
    val batteryHealth = "صحة البطارية" to "Battery Health"
    val fastCharge = "مسرع الشحن الذكي" to "Smart Charge Booster"

    val wifiDoctor = "إصلاح ومسرع الواي فاي" to "Wi-Fi Repair & Booster"
    val pingSpeed = "فحص السرعة والبينج" to "Speed & Ping Test"

    val checkForUpdates = "فحص التحديثات الآن" to "Check for Updates"
    val updateAvailable = "يتوفر تحديث جديد!" to "New Update Available!"
    val appUpToDate = "أنت تستخدم أحدث إصدار" to "You have the latest version"
    val downloadApk = "تنزيل أحدث نسخة APK" to "Download Latest APK"
    val updateChangelog = "سجل التغييرات" to "Changelog"
    val dismiss = "إغلاق" to "Dismiss"
}
