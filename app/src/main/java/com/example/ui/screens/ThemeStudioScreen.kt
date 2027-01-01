package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppFontPreset
import com.example.data.AppNavStyle
import com.example.data.EmojiStylePack
import com.example.data.GeneratedThemeSpec
import com.example.data.ThemeCatalogEngine
import com.example.data.ThemeFamily
import com.example.data.ThemeUserOverrides
import com.example.launcher.LauncherStyle
import com.example.ui.components.EmojiFontStudioSection
import com.example.ui.components.LauncherStudioSection
import com.example.ui.localization.appText
import com.example.ui.theme.GlassmorphismConfig
import com.example.ui.theme.GlassmorphismControlsCard
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricSmall
import com.example.ui.theme.fontFamilyForPreset
import kotlin.math.roundToInt
import kotlin.random.Random

@Composable
fun ThemeStudioScreen(
    themeOverrides: ThemeUserOverrides,
    glassConfig: GlassmorphismConfig = GlassmorphismConfig(),
    launcherStyle: LauncherStyle = LauncherStyle.IOS,
    isDefaultHome: Boolean = false,
    onSelectLauncherStyle: (LauncherStyle) -> Unit = {},
    onSetDefaultHome: () -> Unit = {},
    onPreviewLauncher: () -> Unit = {},
    onGlassEnabledChange: (Boolean) -> Unit = {},
    onGlassBlurChange: (Float) -> Unit = {},
    onGlassTintChange: (Float) -> Unit = {},
    onGlassSpecularChange: (Boolean) -> Unit = {},
    onApplyTheme: (Int) -> Unit,
    onResetTheme: () -> Unit,
    onSelectFont: (AppFontPreset?) -> Unit,
    onSelectNavStyle: (AppNavStyle?) -> Unit,
    onSelectEmojiPack: (EmojiStylePack?) -> Unit,
    onChangeCornerScale: (Float) -> Unit,
    onChangeGlassAlpha: (Float) -> Unit,
    onToggleFavorite: (Int) -> Unit,
    onExportWallpaper: (GeneratedThemeSpec) -> Unit,
    modifier: Modifier = Modifier
) {
    val tc = LocalTelemetryColors.current
    var searchQuery by remember { mutableStateOf("") }
    var moodFilter by remember { mutableStateOf("ALL") } // ALL, IOS, DARK, LIGHT, FAV
    var selectedFamily by remember { mutableStateOf<ThemeFamily?>(null) }
    var loadedCount by remember { mutableIntStateOf(24) }
    var showCustomizer by remember { mutableStateOf(true) }

    val activeSpec = remember(themeOverrides.activeThemeId) {
        ThemeCatalogEngine.getThemeById(
            if (themeOverrides.activeThemeId >= 0) themeOverrides.activeThemeId
            else ThemeCatalogEngine.FEATURED_IOS_MIDNIGHT_ID
        )
    }

    val effectiveFont = themeOverrides.fontOverride ?: activeSpec.fontPreset
    val effectiveNav = themeOverrides.navStyleOverride ?: activeSpec.navStyle
    val effectiveEmoji = themeOverrides.emojiPackOverride ?: activeSpec.emojiPack
    val effectiveCorner = themeOverrides.cornerScaleOverride ?: activeSpec.cornerScale
    val effectiveGlass = themeOverrides.glassAlphaOverride ?: activeSpec.glassAlpha

    val (pageThemes, totalMatches) = remember(
        searchQuery, selectedFamily, moodFilter, themeOverrides.favoriteThemeIds, loadedCount
    ) {
        ThemeCatalogEngine.searchThemes(
            query = searchQuery,
            familyFilter = selectedFamily,
            moodFilter = moodFilter,
            favorites = themeOverrides.favoriteThemeIds,
            offset = 0,
            limit = loadedCount
        )
    }

    val themePairs = remember(pageThemes) { pageThemes.chunked(2) }
    val featuredSpecs = remember {
        ThemeCatalogEngine.FEATURED_IDS.map { ThemeCatalogEngine.getThemeById(it) }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("theme_studio_screen"),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Real System Home Launcher Picker (5 structurally distinct layouts)
        item {
            LauncherStudioSection(
                activeStyle = launcherStyle,
                isDefaultHome = isDefaultHome,
                onSelectStyle = onSelectLauncherStyle,
                onSetAsDefaultHome = onSetDefaultHome,
                onPreviewLauncher = onPreviewLauncher
            )
        }

        // 2. Customizable Glassmorphism Blur Design Controls
        item {
            GlassmorphismControlsCard(
                config = glassConfig,
                onEnabledChange = onGlassEnabledChange,
                onBlurIntensityChange = onGlassBlurChange,
                onTintOpacityChange = onGlassTintChange,
                onSpecularEdgeChange = onGlassSpecularChange
            )
        }

        // Header + Stats
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, tc.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = tc.ramAccent.copy(alpha = 0.16f),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Palette,
                                        contentDescription = null,
                                        tint = tc.ramAccent,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = appText("أستوديو السمات (+43,200)", "Theme Studio (43,200+)"),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = appText(
                                        "طابع iPhone / iOS، خطوط محلية، خلفيات وزجاج",
                                        "iPhone / iOS styles, local fonts, glass & wallpapers"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tc.mutedText
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                val randomId = Random.nextInt(0, ThemeCatalogEngine.TOTAL_THEMES)
                                onApplyTheme(randomId)
                            },
                            modifier = Modifier.testTag("theme_random_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = appText("سمة عشوائية", "Random Theme"),
                                tint = tc.cpuAccent
                            )
                        }
                    }

                    // Honest note on Android system-wide emojis
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = tc.batteryAccent.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, tc.batteryAccent.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = appText(
                                "ملاحظة: يغيّر المحرك كامل واجهة التطبيق والخطوط والرموز فوراً ويحفظ خلفية الهاتف. تغيير إيموجي النظام في تطبيقات أخرى يتطلب روت أو متجر سمات المصنّع.",
                                "Note: Transforms the entire A Manager UI, fonts, icon glyphs, and exports wallpapers. System-wide emojis in other apps require root or OEM theme store."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        // Live Mini Phone Preview Card (clean real theme preview, no generated wallpaper button)
        item {
            LiveThemePhonePreview(
                spec = activeSpec,
                fontPreset = effectiveFont,
                navStyle = effectiveNav,
                emojiPack = effectiveEmoji,
                cornerScale = effectiveCorner,
                glassAlpha = effectiveGlass,
                onApplyRandom = {
                    val randomId = Random.nextInt(0, ThemeCatalogEngine.TOTAL_THEMES)
                    onApplyTheme(randomId)
                },
                onResetTheme = onResetTheme
            )
        }

        // Real 11-Font Engine & Categorized Unicode Emoji Browser
        item {
            EmojiFontStudioSection(
                activeFont = effectiveFont,
                onSelectFont = { onSelectFont(it) }
            )
        }

        // Featured iPhone / iOS & Pro Presets Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = appText("سمات مميزة (iPhone / iOS والمحترفين)", "Featured (iPhone / iOS & Pro)"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    featuredSpecs.forEach { spec ->
                        val isSelected = themeOverrides.activeThemeId == spec.id
                        Surface(
                            onClick = { onApplyTheme(spec.id) },
                            shape = RoundedCornerShape(16.dp),
                            color = spec.surface,
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) spec.primary else spec.cardBorder
                            ),
                            modifier = Modifier
                                .width(152.dp)
                                .heightIn(min = 82.dp)
                                .testTag("featured_theme_${spec.id}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                spec.background,
                                                spec.primary.copy(alpha = 0.25f)
                                            )
                                        )
                                    )
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = spec.emojiPack.previewGlyphs.take(4),
                                        fontSize = 12.sp
                                    )
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = spec.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = appText(spec.family.labelAr, spec.family.labelEn),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = spec.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Box(Modifier.size(12.dp).clip(CircleShape).background(spec.primary))
                                    Box(Modifier.size(12.dp).clip(CircleShape).background(spec.secondary))
                                    Box(Modifier.size(12.dp).clip(CircleShape).background(spec.tertiary))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Interactive Customizer (Fonts, Nav Bar Style, Emojis, Corner, Glass)
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, tc.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { showCustomizer = !showCustomizer },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = tc.cpuAccent)
                            Text(
                                text = appText("تخصيص الخط، الأيقونات، الشريط والزجاج", "Customize Font, Glyphs, Bar & Glass"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = if (showCustomizer) "▲" else "▼",
                            color = tc.mutedText
                        )
                    }

                    if (showCustomizer) {
                        Text(
                            text = appText("نوع الخط (مدمج محلياً)", "Font Family (Local Bundled)"),
                            style = MaterialTheme.typography.labelMedium,
                            color = tc.mutedText
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppFontPreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = effectiveFont == preset,
                                    onClick = { onSelectFont(preset) },
                                    label = {
                                        Text(
                                            text = appText(preset.labelAr, preset.labelEn),
                                            fontFamily = fontFamilyForPreset(preset)
                                        )
                                    },
                                    modifier = Modifier.testTag("font_preset_${preset.name.lowercase()}")
                                )
                            }
                        }

                        Text(
                            text = appText("شكل شريط التنقل السفلي", "Bottom Navigation Style"),
                            style = MaterialTheme.typography.labelMedium,
                            color = tc.mutedText
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppNavStyle.entries.forEach { style ->
                                FilterChip(
                                    selected = effectiveNav == style,
                                    onClick = { onSelectNavStyle(style) },
                                    label = { Text(appText(style.labelAr, style.labelEn)) },
                                    modifier = Modifier.testTag("nav_style_${style.name.lowercase()}")
                                )
                            }
                        }

                        Text(
                            text = appText("نمط الرموز التعبيرية والأيقونات", "Emoji & Glyph Style Pack"),
                            style = MaterialTheme.typography.labelMedium,
                            color = tc.mutedText
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EmojiStylePack.entries.forEach { pack ->
                                FilterChip(
                                    selected = effectiveEmoji == pack,
                                    onClick = { onSelectEmojiPack(pack) },
                                    label = { Text("${pack.boostGlyph} ${appText(pack.labelAr, pack.labelEn)}") },
                                    modifier = Modifier.testTag("emoji_pack_${pack.name.lowercase()}")
                                )
                            }
                        }

                        var localCorner by remember(effectiveCorner) { mutableFloatStateOf(effectiveCorner) }
                        var localGlass by remember(effectiveGlass) { mutableFloatStateOf(effectiveGlass) }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = appText(
                                    "انحناء الزوايا: ${(localCorner * 100).roundToInt()}%",
                                    "Corner Roundness: ${(localCorner * 100).roundToInt()}%"
                                ),
                                style = MonoMetricSmall,
                                color = tc.cpuAccent
                            )
                            Slider(
                                value = localCorner,
                                onValueChange = { localCorner = it },
                                onValueChangeFinished = { onChangeCornerScale(localCorner) },
                                valueRange = 0.65f..1.45f,
                                modifier = Modifier.testTag("theme_corner_slider")
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = appText(
                                    "شفافية الزجاج: ${(localGlass * 100).roundToInt()}%",
                                    "Glass Opacity: ${(localGlass * 100).roundToInt()}%"
                                ),
                                style = MonoMetricSmall,
                                color = tc.ramAccent
                            )
                            Slider(
                                value = localGlass,
                                onValueChange = { localGlass = it },
                                onValueChangeFinished = { onChangeGlassAlpha(localGlass) },
                                valueRange = 0.70f..0.98f,
                                modifier = Modifier.testTag("theme_glass_slider")
                            )
                        }
                    }
                }
            }
        }

        // Search & Filter Bar
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                        loadedCount = 24
                    },
                    label = { Text(appText("ابحث بالاسم أو رقم السمة (#1 - #43200)", "Search by name or #ID (#1 - #43200)")) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("theme_search_input")
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val moods = listOf(
                        "ALL" to appText("الكل (43,200)", "All (43,200)"),
                        "IOS" to "iPhone / iOS",
                        "DARK" to appText("داكن", "Dark"),
                        "LIGHT" to appText("فاتح", "Light"),
                        "FAV" to appText("المفضلة (${themeOverrides.favoriteThemeIds.size})", "Favs (${themeOverrides.favoriteThemeIds.size})")
                    )
                    moods.forEach { (key, label) ->
                        FilterChip(
                            selected = moodFilter == key,
                            onClick = {
                                moodFilter = key
                                loadedCount = 24
                            },
                            label = { Text(label) },
                            modifier = Modifier.testTag("theme_mood_${key.lowercase()}")
                        )
                    }
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedFamily == null,
                        onClick = {
                            selectedFamily = null
                            loadedCount = 24
                        },
                        label = { Text(appText("كل العائلات", "All Families")) }
                    )
                    ThemeFamily.entries.forEach { fam ->
                        FilterChip(
                            selected = selectedFamily == fam,
                            onClick = {
                                selectedFamily = if (selectedFamily == fam) null else fam
                                loadedCount = 24
                            },
                            label = { Text(appText(fam.labelAr, fam.labelEn)) }
                        )
                    }
                }

                Text(
                    text = appText(
                        "النتائج المتاحة: $totalMatches سمة",
                        "Matching themes: $totalMatches"
                    ),
                    style = MonoMetricSmall,
                    color = tc.mutedText
                )
            }
        }

        // 2-Column Paginated Theme Grid
        if (themePairs.isEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, tc.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = appText(
                            "لا توجد سمات مطابقة للبحث الحالي.",
                            "No themes match your current filter."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = tc.mutedText,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(themePairs, key = { pair -> "${pair.first().id}_${pair.last().id}" }) { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    row.forEach { spec ->
                        ThemeCatalogCard(
                            spec = spec,
                            isActive = themeOverrides.activeThemeId == spec.id,
                            isFavorite = spec.id in themeOverrides.favoriteThemeIds,
                            onApply = { onApplyTheme(spec.id) },
                            onToggleFav = { onToggleFavorite(spec.id) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }

            if (loadedCount < totalMatches) {
                item {
                    OutlinedButton(
                        onClick = { loadedCount += 30 },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("theme_load_more_button")
                    ) {
                        Text(
                            text = appText(
                                "عرض المزيد (${totalMatches - loadedCount} سمة متبقية)",
                                "Load More (${totalMatches - loadedCount} remaining)"
                            )
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun LiveThemePhonePreview(
    spec: GeneratedThemeSpec,
    fontPreset: AppFontPreset,
    navStyle: AppNavStyle,
    emojiPack: EmojiStylePack,
    cornerScale: Float,
    glassAlpha: Float,
    onApplyRandom: () -> Unit,
    onResetTheme: () -> Unit
) {
    val radius = (18f * cornerScale).dp
    val fontFamily = fontFamilyForPreset(fontPreset)

    Surface(
        shape = RoundedCornerShape(radius),
        color = spec.background,
        border = BorderStroke(1.5.dp, spec.primary.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("theme_live_preview_card")
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        listOf(
                            spec.background,
                            spec.primary.copy(alpha = 0.16f),
                            spec.secondary.copy(alpha = 0.12f)
                        )
                    )
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Dynamic Island Preview Top Bar
            Box(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "9:41",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = spec.textPrimary,
                    modifier = Modifier.align(Alignment.CenterStart)
                )
                Surface(
                    shape = CircleShape,
                    color = Color.Black,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .width(86.dp)
                        .height(22.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "${emojiPack.boostGlyph} A Manager",
                            color = spec.primary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Text(
                    text = "${emojiPack.batteryGlyph} 100%",
                    fontSize = 11.sp,
                    color = spec.textPrimary,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }

            // Sample glass card with selected font + emoji glyphs
            Surface(
                shape = RoundedCornerShape((14f * cornerScale).dp),
                color = spec.surface.copy(alpha = glassAlpha),
                border = BorderStroke(1.dp, spec.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = spec.name,
                            fontFamily = fontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = spec.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${emojiPack.previewGlyphs} • ${appText(navStyle.labelAr, navStyle.labelEn)}",
                            fontFamily = fontFamily,
                            fontSize = 11.sp,
                            color = spec.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = spec.primary
                    ) {
                        Text(
                            text = appText("نشط", "Active"),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (spec.isDark) Color(0xFF07110D) else Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Action Buttons: Shuffle Theme + Reset Default (no AI-generated wallpaper export)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onApplyRandom,
                    colors = ButtonDefaults.buttonColors(containerColor = spec.primary),
                    modifier = Modifier
                        .weight(1.2f)
                        .height(48.dp)
                        .testTag("theme_shuffle_preview_button")
                ) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(appText("تجربة سمة أخرى", "Try Another Theme"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onResetTheme,
                    modifier = Modifier
                        .weight(0.8f)
                        .height(48.dp)
                        .testTag("theme_reset_default_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(appText("الأصلي", "Default"), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun ThemeCatalogCard(
    spec: GeneratedThemeSpec,
    isActive: Boolean,
    isFavorite: Boolean,
    onApply: () -> Unit,
    onToggleFav: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onApply,
        shape = RoundedCornerShape((16f * spec.cornerScale.coerceIn(0.8f, 1.25f)).dp),
        color = spec.surface,
        border = BorderStroke(if (isActive) 2.dp else 1.dp, if (isActive) spec.primary else spec.cardBorder),
        modifier = modifier
            .heightIn(min = 112.dp)
            .testTag("theme_card_${spec.id}")
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        listOf(spec.background, spec.surface)
                    )
                )
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.size(12.dp).clip(CircleShape).background(spec.primary))
                    Box(Modifier.size(12.dp).clip(CircleShape).background(spec.secondary))
                    Box(Modifier.size(12.dp).clip(CircleShape).background(spec.tertiary))
                }
                IconButton(
                    onClick = onToggleFav,
                    modifier = Modifier.testTag("theme_fav_${spec.id}")
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = appText("مفضلة", "Favorite"),
                        tint = if (isFavorite) Color(0xFFFF4D6D) else spec.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = appText(spec.family.labelAr, spec.family.labelEn),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = spec.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "#${spec.id + 1} • ${if (spec.isDark) appText("داكن", "Dark") else appText("فاتح", "Light")}",
                fontSize = 10.sp,
                color = spec.textSecondary,
                maxLines = 1
            )
            if (isActive) {
                Text(
                    text = appText("✓ مُطبّق", "✓ Applied"),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = spec.primary
                )
            }
        }
    }
}
