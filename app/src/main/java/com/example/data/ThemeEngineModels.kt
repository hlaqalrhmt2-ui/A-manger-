package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs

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
    val basePrimaryHue: Float,
    val baseSecondaryHue: Float,
    val baseTertiaryHue: Float,
    val defaultFont: AppFontPreset,
    val defaultNav: AppNavStyle,
    val defaultEmoji: EmojiStylePack,
    val prefersDark: Boolean,
    val cornerScale: Float
) {
    IOS_LIQUID_GLASS("iPhone زجاجي", "iOS Liquid Glass", 211f, 198f, 340f, AppFontPreset.PLUS_JAKARTA, AppNavStyle.IOS_GLASS_PILL, EmojiStylePack.IOS_STYLE, false, 1.30f),
    IOS_MIDNIGHT_PRO("iPhone منتصف الليل", "iOS Midnight Pro", 214f, 165f, 36f, AppFontPreset.PLUS_JAKARTA, AppNavStyle.IOS_GLASS_PILL, EmojiStylePack.IOS_STYLE, true, 1.30f),
    IOS_TITANIUM("iPhone تيتانيوم", "iOS Titanium", 36f, 210f, 152f, AppFontPreset.OUTFIT, AppNavStyle.IOS_GLASS_PILL, EmojiStylePack.IOS_STYLE, true, 1.25f),
    DYNAMIC_ISLAND("الجزيرة التفاعلية", "Dynamic Island", 142f, 200f, 348f, AppFontPreset.PLUS_JAKARTA, AppNavStyle.IOS_GLASS_PILL, EmojiStylePack.IOS_STYLE, true, 1.38f),
    ONE_UI("سامسونج One UI", "One UI", 218f, 175f, 26f, AppFontPreset.OUTFIT, AppNavStyle.MATERIAL_CAPSULE, EmojiStylePack.IOS_STYLE, true, 1.22f),
    PIXEL_YOU("بيكسل Material You", "Pixel Material You", 160f, 210f, 45f, AppFontPreset.OUTFIT, AppNavStyle.MATERIAL_CAPSULE, EmojiStylePack.MINIMAL_CLEAN, false, 1.28f),
    NOTHING_OS("Nothing تقني", "Nothing OS", 4f, 0f, 210f, AppFontPreset.JETBRAINS_MONO, AppNavStyle.FLOATING_DOCK, EmojiStylePack.MINIMAL_CLEAN, true, 0.80f),
    HYPER_OS("شاومي HyperOS", "HyperOS", 24f, 205f, 150f, AppFontPreset.PLUS_JAKARTA, AppNavStyle.FLOATING_DOCK, EmojiStylePack.IOS_STYLE, true, 1.18f),
    AMOLED_PITCH("AMOLED أسود مطلق", "AMOLED Pure", 150f, 192f, 42f, AppFontPreset.JETBRAINS_MONO, AppNavStyle.IOS_GLASS_PILL, EmojiStylePack.CYBER_TECH, true, 1.10f),
    CYBER_NEON("سايبربانك نيون", "Cyber Neon", 308f, 185f, 52f, AppFontPreset.JETBRAINS_MONO, AppNavStyle.FLOATING_DOCK, EmojiStylePack.CYBER_TECH, true, 0.90f),
    GAMING_RGB("ألعاب RGB", "Gaming RGB", 130f, 285f, 12f, AppFontPreset.JETBRAINS_MONO, AppNavStyle.FLOATING_DOCK, EmojiStylePack.CYBER_TECH, true, 0.95f),
    PASTEL_DREAM("باستيل هادئ", "Pastel Dream", 325f, 200f, 45f, AppFontPreset.OUTFIT, AppNavStyle.IOS_GLASS_PILL, EmojiStylePack.IOS_STYLE, false, 1.35f),
    LUXURY_GOLD("فخامة ذهبية", "Luxury Gold", 43f, 28f, 190f, AppFontPreset.PLAYFAIR, AppNavStyle.IOS_GLASS_PILL, EmojiStylePack.LUXURY_GOLD, true, 1.12f),
    NATURE_FOREST("غابة طبيعية", "Nature Forest", 140f, 88f, 35f, AppFontPreset.CAIRO, AppNavStyle.MATERIAL_CAPSULE, EmojiStylePack.MINIMAL_CLEAN, true, 1.16f),
    ARCTIC_ICE("جليد قطبي", "Arctic Ice", 198f, 224f, 165f, AppFontPreset.PLUS_JAKARTA, AppNavStyle.IOS_GLASS_PILL, EmojiStylePack.IOS_STYLE, false, 1.24f),
    SUNSET_GLOW("غروب دافئ", "Sunset Glow", 16f, 342f, 48f, AppFontPreset.PLAYFAIR, AppNavStyle.FLOATING_DOCK, EmojiStylePack.LUXURY_GOLD, true, 1.20f),
    RETRO_SYNTH("ريترو كلاسيك", "Retro Synth", 272f, 336f, 182f, AppFontPreset.JETBRAINS_MONO, AppNavStyle.MATERIAL_CAPSULE, EmojiStylePack.CYBER_TECH, true, 0.85f),
    ANIME_VIBRANT("أنمي مشرق", "Anime Vibrant", 345f, 195f, 50f, AppFontPreset.OUTFIT, AppNavStyle.IOS_GLASS_PILL, EmojiStylePack.IOS_STYLE, false, 1.32f),
    MINIMAL_SLATE("بسيط رمادي", "Minimal Slate", 215f, 180f, 30f, AppFontPreset.PLUS_JAKARTA, AppNavStyle.MATERIAL_CAPSULE, EmojiStylePack.MINIMAL_CLEAN, true, 1.05f),
    EMERALD_PRO("A Manager الأصلي", "Emerald Pro", 152f, 192f, 38f, AppFontPreset.CAIRO, AppNavStyle.MATERIAL_CAPSULE, EmojiStylePack.IOS_STYLE, true, 1.0f)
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

object ThemeCatalogEngine {
    // 20 families * 36 hue steps * 6 saturation/lightness moods * 10 surface variants = 43,200 unique themes!
    private const val HUE_STEPS = 36
    private const val MOOD_STEPS = 6
    private const val SURFACE_VARIANTS = 10
    const val TOTAL_THEMES: Int = 20 * HUE_STEPS * MOOD_STEPS * SURFACE_VARIANTS // 43,200

    const val FEATURED_IOS_GLASS_LIGHT_ID = 0
    const val FEATURED_IOS_MIDNIGHT_ID = 2160
    const val FEATURED_IOS_TITANIUM_ID = 4320
    const val FEATURED_DYNAMIC_ISLAND_ID = 6480
    const val FEATURED_AMOLED_ID = 17280
    const val FEATURED_CYBER_ID = 19440
    const val FEATURED_LUXURY_GOLD_ID = 25920
    const val FEATURED_NOTHING_ID = 12960

    val FEATURED_IDS: List<Int> = listOf(
        FEATURED_IOS_GLASS_LIGHT_ID,
        FEATURED_IOS_MIDNIGHT_ID,
        FEATURED_IOS_TITANIUM_ID,
        FEATURED_DYNAMIC_ISLAND_ID,
        FEATURED_NOTHING_ID,
        FEATURED_AMOLED_ID,
        FEATURED_CYBER_ID,
        FEATURED_LUXURY_GOLD_ID
    )

    private val MOOD_SUFFIXES = arrayOf("Core", "Aura", "Prism", "Silk", "Pulse", "Pro")
    private val SURFACE_SUFFIXES = arrayOf(
        "Pure", "Glass", "Frost", "Velvet", "Matte",
        "Mist", "Glow", "Edge", "Deep", "Max"
    )

    fun getThemeById(rawId: Int): GeneratedThemeSpec {
        val safeId = ((rawId % TOTAL_THEMES) + TOTAL_THEMES) % TOTAL_THEMES
        val perFamily = HUE_STEPS * MOOD_STEPS * SURFACE_VARIANTS
        val familyIdx = (safeId / perFamily).coerceIn(0, ThemeFamily.entries.lastIndex)
        val rem1 = safeId % perFamily
        val hueStep = rem1 / (MOOD_STEPS * SURFACE_VARIANTS)
        val rem2 = rem1 % (MOOD_STEPS * SURFACE_VARIANTS)
        val moodIdx = rem2 / SURFACE_VARIANTS
        val surfaceIdx = rem2 % SURFACE_VARIANTS

        val family = ThemeFamily.entries[familyIdx]
        val hueShift = ((hueStep - 18) * 10f)
        val primaryHue = normalizeHue(family.basePrimaryHue + hueShift * 0.55f)
        val secondaryHue = normalizeHue(family.baseSecondaryHue + hueShift * 0.8f)
        val tertiaryHue = normalizeHue(family.baseTertiaryHue + hueShift * 0.65f)

        val isDark = when {
            family == ThemeFamily.AMOLED_PITCH -> true
            family == ThemeFamily.IOS_LIQUID_GLASS -> moodIdx % 3 != 2
            family == ThemeFamily.IOS_MIDNIGHT_PRO -> true
            moodIdx == 0 || moodIdx == 1 || moodIdx == 3 -> family.prefersDark
            moodIdx == 2 -> !family.prefersDark
            else -> family.prefersDark
        }

        val satBoost = 0.58f + (moodIdx * 0.06f).coerceAtMost(0.32f)
        val primarySat = if (family == ThemeFamily.NOTHING_OS && moodIdx % 2 == 0) 0.85f else satBoost
        val primaryLight = if (isDark) 0.56f + (surfaceIdx % 3) * 0.05f else 0.42f + (surfaceIdx % 3) * 0.03f

        val primary = hslColor(primaryHue, primarySat, primaryLight)
        val secondary = hslColor(secondaryHue, (satBoost + 0.05f).coerceAtMost(0.92f), if (isDark) 0.62f else 0.40f)
        val tertiary = hslColor(tertiaryHue, (satBoost + 0.02f).coerceAtMost(0.90f), if (isDark) 0.66f else 0.45f)

        val isTrueBlack = family == ThemeFamily.AMOLED_PITCH || (isDark && surfaceIdx == 8)
        val background = when {
            isTrueBlack -> Color(0xFF000000)
            isDark -> hslColor(primaryHue, 0.22f + (surfaceIdx % 4) * 0.04f, 0.05f + (surfaceIdx % 4) * 0.015f)
            else -> hslColor(primaryHue, 0.20f + (surfaceIdx % 4) * 0.04f, 0.965f - (surfaceIdx % 3) * 0.012f)
        }
        val surface = when {
            isTrueBlack -> hslColor(primaryHue, 0.16f, 0.07f)
            isDark -> hslColor(primaryHue, 0.20f + (surfaceIdx % 3) * 0.04f, 0.10f + (surfaceIdx % 4) * 0.016f)
            else -> Color.White
        }
        val surfaceVariant = when {
            isDark -> hslColor(primaryHue, 0.18f, 0.15f + (surfaceIdx % 3) * 0.02f)
            else -> hslColor(primaryHue, 0.18f, 0.92f - (surfaceIdx % 3) * 0.015f)
        }
        val border = if (isDark) {
            hslColor(primaryHue, 0.28f, 0.24f + (surfaceIdx % 3) * 0.04f)
        } else {
            hslColor(primaryHue, 0.22f, 0.84f - (surfaceIdx % 3) * 0.02f)
        }
        val textPrimary = if (isDark) Color(0xFFF3F6FA) else Color(0xFF0F172A)
        val textSecondary = if (isDark) Color(0xFF9FB0C4) else Color(0xFF475569)
        val gridLine = if (isDark) hslColor(primaryHue, 0.18f, 0.18f) else Color(0xFFE2E8F0)

        val fontPreset = if (surfaceIdx % 5 == 0) {
            family.defaultFont
        } else {
            AppFontPreset.entries[(familyIdx + moodIdx + surfaceIdx) % AppFontPreset.entries.size]
        }
        val navStyle = if (surfaceIdx % 3 == 0) family.defaultNav else AppNavStyle.entries[(familyIdx + surfaceIdx) % AppNavStyle.entries.size]
        val emojiPack = family.defaultEmoji
        val cornerScale = (family.cornerScale + ((surfaceIdx - 4) * 0.03f)).coerceIn(0.65f, 1.45f)
        val glassAlpha = (0.78f + (surfaceIdx % 5) * 0.045f).coerceIn(0.70f, 0.98f)

        val label = "${family.labelEn} ${MOOD_SUFFIXES[moodIdx]} ${SURFACE_SUFFIXES[surfaceIdx]} #${safeId + 1}"
        return GeneratedThemeSpec(
            id = safeId,
            name = label,
            family = family,
            isDark = isDark,
            primary = primary,
            secondary = secondary,
            tertiary = tertiary,
            background = background,
            surface = surface,
            surfaceVariant = surfaceVariant,
            cardBorder = border,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            gridLine = gridLine,
            fontPreset = fontPreset,
            navStyle = navStyle,
            emojiPack = emojiPack,
            cornerScale = cornerScale,
            glassAlpha = glassAlpha
        )
    }

    fun searchThemes(
        query: String,
        familyFilter: ThemeFamily?,
        moodFilter: String, // "ALL", "IOS", "DARK", "LIGHT", "FAV"
        favorites: Set<Int>,
        offset: Int,
        limit: Int
    ): Pair<List<GeneratedThemeSpec>, Int> {
        val trimmed = query.trim().removePrefix("#")
        val directId = trimmed.toIntOrNull()?.minus(1)
        if (directId != null && directId in 0 until TOTAL_THEMES) {
            return listOf(getThemeById(directId)) to 1
        }

        if (moodFilter == "FAV") {
            val favSpecs = favorites.sorted().map { getThemeById(it) }.filter { spec ->
                (familyFilter == null || spec.family == familyFilter) &&
                    (trimmed.isBlank() || spec.name.contains(trimmed, ignoreCase = true) ||
                        spec.family.labelAr.contains(trimmed, ignoreCase = true))
            }
            val page = favSpecs.drop(offset).take(limit)
            return page to favSpecs.size
        }

        val matchingFamilies = ThemeFamily.entries.filter { fam ->
            val famMatch = familyFilter == null || fam == familyFilter
            val moodMatch = when (moodFilter) {
                "IOS" -> fam in setOf(
                    ThemeFamily.IOS_LIQUID_GLASS,
                    ThemeFamily.IOS_MIDNIGHT_PRO,
                    ThemeFamily.IOS_TITANIUM,
                    ThemeFamily.DYNAMIC_ISLAND
                )
                "DARK" -> fam.prefersDark
                "LIGHT" -> !fam.prefersDark
                else -> true
            }
            val queryMatch = trimmed.isBlank() ||
                fam.labelEn.contains(trimmed, ignoreCase = true) ||
                fam.labelAr.contains(trimmed, ignoreCase = true)
            famMatch && moodMatch && queryMatch
        }

        if (matchingFamilies.isEmpty()) {
            // Fall back to scanning suffix matches across featured stride
            val fallback = (0 until TOTAL_THEMES step 7).asSequence()
                .map { getThemeById(it) }
                .filter { it.name.contains(trimmed, ignoreCase = true) }
                .drop(offset)
                .take(limit)
                .toList()
            return fallback to fallback.size
        }

        val perFamily = HUE_STEPS * MOOD_STEPS * SURFACE_VARIANTS
        val totalCount = matchingFamilies.size * perFamily
        val results = ArrayList<GeneratedThemeSpec>(limit)
        val start = offset.coerceAtLeast(0)
        val end = minOf(totalCount, start + limit)
        for (i in start until end) {
            val famSlot = i / perFamily
            val inFam = i % perFamily
            val famOrdinal = matchingFamilies[famSlot].ordinal
            val realId = famOrdinal * perFamily + inFam
            results.add(getThemeById(realId))
        }
        return results to totalCount
    }

    /**
     * Generates and saves a crisp 1080x2400 gradient wallpaper PNG matching the active theme
     * into `Pictures/A_Manager_Themes` using MediaStore (zero broad storage permissions).
     */
    fun exportThemeWallpaperToGallery(context: Context, spec: GeneratedThemeSpec): Uri? {
        return runCatching {
            val w = 1080
            val h = 2400
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, w.toFloat(), h.toFloat(),
                    intArrayOf(
                        spec.background.toArgb(),
                        spec.surfaceVariant.toArgb(),
                        spec.background.toArgb()
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

            val glow1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    w * 0.25f, h * 0.28f, w * 0.72f,
                    intArrayOf(spec.primary.copy(alpha = 0.55f).toArgb(), Color.Transparent.toArgb()),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(w * 0.25f, h * 0.28f, w * 0.72f, glow1)

            val glow2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    w * 0.78f, h * 0.68f, w * 0.68f,
                    intArrayOf(spec.secondary.copy(alpha = 0.45f).toArgb(), Color.Transparent.toArgb()),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(w * 0.78f, h * 0.68f, w * 0.68f, glow2)

            val glow3 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    w * 0.50f, h * 0.12f, w * 0.45f,
                    intArrayOf(spec.tertiary.copy(alpha = 0.32f).toArgb(), Color.Transparent.toArgb()),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(w * 0.50f, h * 0.12f, w * 0.45f, glow3)

            val fileName = "AManager_Theme_${spec.id + 1}.png"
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

    private fun normalizeHue(h: Float): Float {
        var out = h % 360f
        if (out < 0f) out += 360f
        return out
    }

    private fun hslColor(h: Float, s: Float, l: Float): Color {
        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = l - c / 2f
        val (r1, g1, b1) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return Color(
            red = (r1 + m).coerceIn(0f, 1f),
            green = (g1 + m).coerceIn(0f, 1f),
            blue = (b1 + m).coerceIn(0f, 1f),
            alpha = 1f
        )
    }
}
