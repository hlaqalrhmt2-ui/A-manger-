package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

enum class AppFontPreset(val labelAr: String, val labelEn: String) {
    CAIRO("Cairo عصري", "Cairo Modern"),
    TAJAWAL("Tajawal أنيق", "Tajawal Clean"),
    ALMARAI("Almarai واضح", "Almarai Sharp"),
    READEX_PRO("Readex Pro حديث", "Readex Pro Modern"),
    IBM_PLEX_ARABIC("IBM Plex عربي", "IBM Plex Arabic"),
    PLUS_JAKARTA("Jakarta (نمط iOS)", "Jakarta (iOS Clean)"),
    DM_SANS("DM Sans ناعم", "DM Sans Soft"),
    SPACE_GROTESK("Space Grotesk هندسي", "Space Grotesk"),
    OUTFIT("Outfit مستدير", "Outfit Rounded"),
    PLAYFAIR("Playfair فاخر", "Playfair Editorial"),
    JETBRAINS_MONO("JetBrains تقني", "JetBrains Tech")
}

enum class AppNavStyle(val labelAr: String, val labelEn: String) {
    IOS_GLASS_PILL("شريط iOS الزجاجي", "iOS Glass Bar"),
    MATERIAL_CAPSULE("كبسولة Material 3", "M3 Capsule"),
    FLOATING_DOCK("منصة عائمة", "Floating Dock")
}

enum class EmojiStylePack(
    val labelAr: String,
    val labelEn: String,
    val previewGlyphs: String,
    val boostGlyph: String,
    val gameGlyph: String,
    val batteryGlyph: String,
    val downloadGlyph: String,
    val themeGlyph: String,
    val splitGlyph: String
) {
    IOS_STYLE(
        "أسلوب iPhone", "iPhone Style",
        "🍎 ✨ 🚀 🔋 🎨 📱",
        "⚡️", "🎮", "🔋", "⬇️", "🎨", "🪟"
    ),
    MINIMAL_CLEAN(
        "بسيط ناعم", "Minimal Clean",
        "◉ ◇ ▲ ⚡ ● □",
        "▲", "◈", "●", "↓", "◇", "⊞"
    ),
    CYBER_TECH(
        "تقني نيون", "Cyber Tech",
        "🤖 💠 🛰️ ☢️ 🔥 🛸",
        "💠", "🛸", "☢️", "🛰️", "🔥", "⚡"
    ),
    LUXURY_GOLD(
        "ذهبي فاخر", "Luxury Gold",
        "👑 💎 🏆 ⭐ 🌟 ✨",
        "👑", "🏆", "⭐", "💎", "🌟", "✨"
    )
}

enum class ThemeFamily(
    val labelAr: String,
    val labelEn: String,
    val defaultFont: AppFontPreset,
    val defaultNav: AppNavStyle,
    val defaultEmoji: EmojiStylePack,
    val prefersDark: Boolean,
    val cornerScale: Float
) {
    IOS_18_LIGHT("iOS 18 فاتح", "iOS 18 Light", AppFontPreset.DM_SANS, AppNavStyle.IOS_GLASS_PILL, EmojiStylePack.IOS_STYLE, false, 1.18f),
    IOS_18_DARK("iOS 18 داكن", "iOS 18 Dark", AppFontPreset.DM_SANS, AppNavStyle.IOS_GLASS_PILL, EmojiStylePack.IOS_STYLE, true, 1.18f),
    ONE_UI_LIGHT("سامسونج One UI 7 فاتح", "One UI 7 Light", AppFontPreset.PLUS_JAKARTA, AppNavStyle.MATERIAL_CAPSULE, EmojiStylePack.IOS_STYLE, false, 1.24f),
    ONE_UI_DARK("سامسونج One UI 7 داكن", "One UI 7 Dark", AppFontPreset.PLUS_JAKARTA, AppNavStyle.MATERIAL_CAPSULE, EmojiStylePack.IOS_STYLE, true, 1.24f),
    PIXEL_LIGHT("بيكسل Material You فاتح", "Pixel Light", AppFontPreset.OUTFIT, AppNavStyle.MATERIAL_CAPSULE, EmojiStylePack.MINIMAL_CLEAN, false, 1.20f),
    PIXEL_DARK("بيكسل Material You داكن", "Pixel Dark", AppFontPreset.OUTFIT, AppNavStyle.MATERIAL_CAPSULE, EmojiStylePack.MINIMAL_CLEAN, true, 1.20f),
    NOTHING_OS("Nothing OS", "Nothing OS", AppFontPreset.JETBRAINS_MONO, AppNavStyle.FLOATING_DOCK, EmojiStylePack.MINIMAL_CLEAN, true, 0.85f),
    HYPER_OS("شاومي HyperOS داكن", "HyperOS Dark", AppFontPreset.PLUS_JAKARTA, AppNavStyle.FLOATING_DOCK, EmojiStylePack.IOS_STYLE, true, 1.15f)
}

data class GeneratedThemeSpec(
    val id: Int,
    val name: String,
    val family: ThemeFamily,
    val isDark: Boolean,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val cardBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val gridLine: Color,
    val fontPreset: AppFontPreset,
    val navStyle: AppNavStyle,
    val emojiPack: EmojiStylePack,
    val cornerScale: Float,
    val glassAlpha: Float
)

data class ThemeUserOverrides(
    val activeThemeId: Int = -1, // -1 = Classic A Manager default
    val fontOverride: AppFontPreset? = null,
    val navStyleOverride: AppNavStyle? = null,
    val emojiPackOverride: EmojiStylePack? = null,
    val cornerScaleOverride: Float? = null,
    val glassAlphaOverride: Float? = null,
    val favoriteThemeIds: Set<Int> = emptySet()
)

/**
 * Curated catalog of 8 authentic mobile OS themes using exact system surface/accent palettes.
 * The previous 43,200 procedural hue-shift generator was intentionally removed.
 */
object ThemeCatalogEngine {
    const val FEATURED_IOS_GLASS_LIGHT_ID = 0
    const val FEATURED_IOS_MIDNIGHT_ID = 1
    const val FEATURED_ONE_UI_LIGHT_ID = 2
    const val FEATURED_ONE_UI_DARK_ID = 3
    const val FEATURED_PIXEL_LIGHT_ID = 4
    const val FEATURED_PIXEL_DARK_ID = 5
    const val FEATURED_NOTHING_ID = 6
    const val FEATURED_HYPER_OS_ID = 7

    val CURATED_THEMES: List<GeneratedThemeSpec> = listOf(
        // 0: iOS 18 Light (Apple HIG system colors)
        GeneratedThemeSpec(
            id = 0,
            name = "iOS 18 Light",
            family = ThemeFamily.IOS_18_LIGHT,
            isDark = false,
            primary = Color(0xFF007AFF),      // systemBlue
            secondary = Color(0xFF34C759),    // systemGreen
            tertiary = Color(0xFFFF9500),     // systemOrange
            background = Color(0xFFF2F2F7),   // systemGroupedBackground
            surface = Color(0xFFFFFFFF),      // secondarySystemGroupedBackground
            surfaceVariant = Color(0xFFE5E5EA),
            cardBorder = Color(0xFFD1D1D6),
            textPrimary = Color(0xFF000000),
            textSecondary = Color(0xFF6E6E73),
            gridLine = Color(0xFFE5E5EA),
            fontPreset = AppFontPreset.DM_SANS,
            navStyle = AppNavStyle.IOS_GLASS_PILL,
            emojiPack = EmojiStylePack.IOS_STYLE,
            cornerScale = 1.18f,
            glassAlpha = 0.90f
        ),
        // 1: iOS 18 Dark (Apple HIG true OLED dark colors)
        GeneratedThemeSpec(
            id = 1,
            name = "iOS 18 Dark",
            family = ThemeFamily.IOS_18_DARK,
            isDark = true,
            primary = Color(0xFF0A84FF),      // systemBlue dark
            secondary = Color(0xFF30D158),    // systemGreen dark
            tertiary = Color(0xFFFF9F0A),     // systemOrange dark
            background = Color(0xFF000000),   // systemBackground OLED
            surface = Color(0xFF1C1C1E),      // secondarySystemGroupedBackground dark
            surfaceVariant = Color(0xFF2C2C2E),
            cardBorder = Color(0xFF38383A),
            textPrimary = Color(0xFFFFFFFF),
            textSecondary = Color(0xFF8E8E93),
            gridLine = Color(0xFF2C2C2E),
            fontPreset = AppFontPreset.DM_SANS,
            navStyle = AppNavStyle.IOS_GLASS_PILL,
            emojiPack = EmojiStylePack.IOS_STYLE,
            cornerScale = 1.18f,
            glassAlpha = 0.88f
        ),
        // 2: Samsung One UI 7 Light
        GeneratedThemeSpec(
            id = 2,
            name = "One UI 7 Light",
            family = ThemeFamily.ONE_UI_LIGHT,
            isDark = false,
            primary = Color(0xFF0381FE),
            secondary = Color(0xFF14A85B),
            tertiary = Color(0xFFF58A07),
            background = Color(0xFFF6F6F8),
            surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFECECF1),
            cardBorder = Color(0xFFDFDFE5),
            textPrimary = Color(0xFF111111),
            textSecondary = Color(0xFF636369),
            gridLine = Color(0xFFE4E4EA),
            fontPreset = AppFontPreset.PLUS_JAKARTA,
            navStyle = AppNavStyle.MATERIAL_CAPSULE,
            emojiPack = EmojiStylePack.IOS_STYLE,
            cornerScale = 1.24f,
            glassAlpha = 0.94f
        ),
        // 3: Samsung One UI 7 Dark
        GeneratedThemeSpec(
            id = 3,
            name = "One UI 7 Dark",
            family = ThemeFamily.ONE_UI_DARK,
            isDark = true,
            primary = Color(0xFF3E91FF),
            secondary = Color(0xFF2ECC71),
            tertiary = Color(0xFFFFB020),
            background = Color(0xFF010101),
            surface = Color(0xFF17171A),
            surfaceVariant = Color(0xFF252529),
            cardBorder = Color(0xFF323238),
            textPrimary = Color(0xFFF4F4F6),
            textSecondary = Color(0xFF9A9AA3),
            gridLine = Color(0xFF27272C),
            fontPreset = AppFontPreset.PLUS_JAKARTA,
            navStyle = AppNavStyle.MATERIAL_CAPSULE,
            emojiPack = EmojiStylePack.IOS_STYLE,
            cornerScale = 1.24f,
            glassAlpha = 0.92f
        ),
        // 4: Pixel Material You Light
        GeneratedThemeSpec(
            id = 4,
            name = "Pixel Material You Light",
            family = ThemeFamily.PIXEL_LIGHT,
            isDark = false,
            primary = Color(0xFF0B57D0),
            secondary = Color(0xFF146C2E),
            tertiary = Color(0xFFE37400),
            background = Color(0xFFF8F9FA),
            surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFEEF1F5),
            cardBorder = Color(0xFFDADCE0),
            textPrimary = Color(0xFF1F1F1F),
            textSecondary = Color(0xFF5F6368),
            gridLine = Color(0xFFE8EAED),
            fontPreset = AppFontPreset.OUTFIT,
            navStyle = AppNavStyle.MATERIAL_CAPSULE,
            emojiPack = EmojiStylePack.MINIMAL_CLEAN,
            cornerScale = 1.20f,
            glassAlpha = 0.95f
        ),
        // 5: Pixel Material You Dark
        GeneratedThemeSpec(
            id = 5,
            name = "Pixel Material You Dark",
            family = ThemeFamily.PIXEL_DARK,
            isDark = true,
            primary = Color(0xFFA8C7FA),
            secondary = Color(0xFF81C995),
            tertiary = Color(0xFFFDD663),
            background = Color(0xFF111318),
            surface = Color(0xFF1B1E24),
            surfaceVariant = Color(0xFF262A33),
            cardBorder = Color(0xFF353A46),
            textPrimary = Color(0xFFE3E5EA),
            textSecondary = Color(0xFF9EA4B0),
            gridLine = Color(0xFF2B303A),
            fontPreset = AppFontPreset.OUTFIT,
            navStyle = AppNavStyle.MATERIAL_CAPSULE,
            emojiPack = EmojiStylePack.MINIMAL_CLEAN,
            cornerScale = 1.20f,
            glassAlpha = 0.94f
        ),
        // 6: Nothing OS (authentic monochrome + crimson)
        GeneratedThemeSpec(
            id = 6,
            name = "Nothing OS",
            family = ThemeFamily.NOTHING_OS,
            isDark = true,
            primary = Color(0xFFD71921),      // Nothing red
            secondary = Color(0xFFFFFFFF),
            tertiary = Color(0xFFB0B0B0),
            background = Color(0xFF000000),
            surface = Color(0xFF141414),
            surfaceVariant = Color(0xFF202020),
            cardBorder = Color(0xFF303030),
            textPrimary = Color(0xFFFFFFFF),
            textSecondary = Color(0xFF9E9E9E),
            gridLine = Color(0xFF262626),
            fontPreset = AppFontPreset.JETBRAINS_MONO,
            navStyle = AppNavStyle.FLOATING_DOCK,
            emojiPack = EmojiStylePack.MINIMAL_CLEAN,
            cornerScale = 0.85f,
            glassAlpha = 0.96f
        ),
        // 7: Xiaomi HyperOS Dark
        GeneratedThemeSpec(
            id = 7,
            name = "HyperOS Dark",
            family = ThemeFamily.HYPER_OS,
            isDark = true,
            primary = Color(0xFF007DFF),
            secondary = Color(0xFF2ED573),
            tertiary = Color(0xFFFF6900),     // Xiaomi orange
            background = Color(0xFF0B0C10),
            surface = Color(0xFF171920),
            surfaceVariant = Color(0xFF232630),
            cardBorder = Color(0xFF303442),
            textPrimary = Color(0xFFF2F4F8),
            textSecondary = Color(0xFF9399A8),
            gridLine = Color(0xFF252936),
            fontPreset = AppFontPreset.PLUS_JAKARTA,
            navStyle = AppNavStyle.FLOATING_DOCK,
            emojiPack = EmojiStylePack.IOS_STYLE,
            cornerScale = 1.15f,
            glassAlpha = 0.90f
        )
    )

    val TOTAL_THEMES: Int = CURATED_THEMES.size
    val FEATURED_IDS: List<Int> = CURATED_THEMES.map { it.id }

    fun getThemeById(rawId: Int): GeneratedThemeSpec {
        val safeId = ((rawId % TOTAL_THEMES) + TOTAL_THEMES) % TOTAL_THEMES
        return CURATED_THEMES[safeId]
    }

    /**
     * Optional clean matte gradient export matching the selected OS theme (zero AI blobs/orbs).
     */
    fun exportThemeWallpaperToGallery(context: Context, spec: GeneratedThemeSpec): Uri? {
        return runCatching {
            val w = 1080
            val h = 2400
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, h.toFloat(),
                    intArrayOf(spec.background.toArgb(), spec.surfaceVariant.toArgb(), spec.background.toArgb()),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

            val fileName = "AManager_${spec.name.replace(' ', '_')}.png"
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/A_Manager_Themes")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            bitmap.recycle()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        }.getOrNull()
    }
}
