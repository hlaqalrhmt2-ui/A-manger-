package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.launcher.LauncherStyle
import com.example.ui.theme.GlassmorphismConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "system_pulse_prefs")

class AppPreferencesRepository(private val context: Context) {

    private object Keys {
        val PROTECTED_PACKAGES = stringSetPreferencesKey("protected_packages")
        val RESTRICTED_PACKAGES = stringSetPreferencesKey("restricted_packages")
        val CUSTOM_GAME_PACKAGES = stringSetPreferencesKey("custom_game_packages")
        val GAME_MODE_ACTIVE = booleanPreferencesKey("game_mode_active")
        val GAME_PROFILE = stringPreferencesKey("game_profile")
        val GAME_AUTO_DND = booleanPreferencesKey("game_auto_dnd")
        val GAME_AUTO_TRIM = booleanPreferencesKey("game_auto_trim")
        val GAME_AUTO_CACHE = booleanPreferencesKey("game_auto_cache")
        val GAME_KEEP_SCREEN_ON = booleanPreferencesKey("game_keep_screen_on")
        val GAME_BOOST_BRIGHTNESS = booleanPreferencesKey("game_boost_brightness")
        val DARK_MODE_OVERRIDE = stringPreferencesKey("theme_mode") // SYSTEM, DARK, LIGHT
        val LITE_ANIMATIONS = booleanPreferencesKey("lite_animations")
        val THERMAL_ALERTS_ENABLED = booleanPreferencesKey("thermal_alerts_enabled")
        val THERMAL_MONITOR_IN_GAMES = booleanPreferencesKey("thermal_monitor_in_games")
        val THERMAL_PRESET = stringPreferencesKey("thermal_preset")
        val THERMAL_CPU_THRESHOLD = intPreferencesKey("thermal_cpu_threshold")
        val THERMAL_BATTERY_THRESHOLD = intPreferencesKey("thermal_battery_threshold")
        val ANTILAG_PERSISTENT = booleanPreferencesKey("antilag_persistent")
        val ANTILAG_MODE = stringPreferencesKey("antilag_mode")
        val ANTILAG_PERIODIC_TRIM = booleanPreferencesKey("antilag_periodic_trim")
        val ANTILAG_ROOT_TURBO = booleanPreferencesKey("antilag_root_turbo")
        val ANTILAG_SAVED_GOV = stringPreferencesKey("antilag_saved_gov")
        val HUD_OVERLAY_ENABLED = booleanPreferencesKey("hud_overlay_enabled")
        val HUD_OVERLAY_COMPACT = booleanPreferencesKey("hud_overlay_compact")
        val HUD_OVERLAY_PINNED = booleanPreferencesKey("hud_overlay_pinned")
        val HUD_IN_GAMES_ONLY = booleanPreferencesKey("hud_in_games_only")
        val AUTO_DETECT_APPS_GAMES = booleanPreferencesKey("auto_detect_apps_games")
        val SHOW_ENTRY_ANIMATIONS = booleanPreferencesKey("show_entry_animations")
        val SHOW_SIDE_MINI_TOOLS_BAR = booleanPreferencesKey("show_side_mini_tools_bar")
        val SHOW_MINI_FLOATING_TOOLS = booleanPreferencesKey("show_mini_floating_tools")
        val FRAME_GEN_LEVEL = stringPreferencesKey("frame_gen_level")
        val UPSCALE_TECH_MODE = stringPreferencesKey("upscale_tech_mode")
        val RENDER_SCALE_PERCENT = intPreferencesKey("render_scale_percent")
        val SHARPNESS_PERCENT = intPreferencesKey("sharpness_percent")
        val ANTI_FRAME_DROP_SHIELD = booleanPreferencesKey("anti_frame_drop_shield")
        val TOUCH_BOOST_ENABLED = booleanPreferencesKey("touch_boost_enabled")
        val MOTION_TRACE_BOOST_ENABLED = booleanPreferencesKey("motion_trace_boost_enabled")
        val PINNED_OVERLAY_APPS = stringSetPreferencesKey("pinned_overlay_apps")
        val OVERLAY_OPACITY = floatPreferencesKey("overlay_opacity")
        val OVERLAY_POSITION_PRESET = stringPreferencesKey("overlay_position_preset")
        val OVERLAY_POS_X = intPreferencesKey("overlay_pos_x")
        val OVERLAY_POS_Y = intPreferencesKey("overlay_pos_y")
        val OVERLAY_TOUCH_THROUGH = booleanPreferencesKey("overlay_touch_through")
        val WIFI_LOW_LATENCY_LOCK = booleanPreferencesKey("wifi_low_latency_lock")
        val WIFI_DNS_PRESET = stringPreferencesKey("wifi_dns_preset")
        val CHARGE_BOOSTER_ENABLED = booleanPreferencesKey("charge_booster_enabled")
        val CPU_BOOST_PROFILE = stringPreferencesKey("cpu_boost_profile")
        val APP_LANGUAGE = stringPreferencesKey("app_language") // ARABIC, ENGLISH
        val GITHUB_REPO_SLUG = stringPreferencesKey("github_repo_slug")
        val ROOT_WAS_GRANTED = booleanPreferencesKey("root_was_granted")
        val FLOATING_DOCK_EDGE_START = booleanPreferencesKey("floating_dock_edge_start")
        val FLOATING_DOCK_POS_Y = intPreferencesKey("floating_dock_pos_y")
        val SETUP_COMPLETED = booleanPreferencesKey("setup_completed")
        val ACTIVE_THEME_ID = intPreferencesKey("active_theme_id")
        val THEME_FONT_OVERRIDE = stringPreferencesKey("theme_font_override")
        val THEME_NAV_OVERRIDE = stringPreferencesKey("theme_nav_override")
        val THEME_EMOJI_OVERRIDE = stringPreferencesKey("theme_emoji_override")
        val THEME_CORNER_SCALE = floatPreferencesKey("theme_corner_scale")
        val THEME_GLASS_ALPHA = floatPreferencesKey("theme_glass_alpha")
        val FAVORITE_THEME_IDS = stringSetPreferencesKey("favorite_theme_ids")
        val GLASS_ENABLED = booleanPreferencesKey("glass_enabled")
        val GLASS_BLUR_INTENSITY = floatPreferencesKey("glass_blur_intensity")
        val GLASS_TINT_OPACITY = floatPreferencesKey("glass_tint_opacity")
        val GLASS_SPECULAR_EDGE = booleanPreferencesKey("glass_specular_edge")
        val LAUNCHER_STYLE = stringPreferencesKey("launcher_style")
        val LAUNCHER_DOCK_CSV = stringPreferencesKey("launcher_dock_csv")
    }

    val appLanguage: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.APP_LANGUAGE] ?: "ARABIC"
    }

    val protectedPackages: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[Keys.PROTECTED_PACKAGES] ?: emptySet()
    }

    val restrictedPackages: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[Keys.RESTRICTED_PACKAGES] ?: emptySet()
    }

    val customGamePackages: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[Keys.CUSTOM_GAME_PACKAGES] ?: emptySet()
    }

    val gameModeConfig: Flow<GameModeConfig> = context.dataStore.data.map { prefs ->
        val profileName = prefs[Keys.GAME_PROFILE] ?: GameModeProfile.PERFORMANCE.name
        val profile = runCatching { GameModeProfile.valueOf(profileName) }
            .getOrDefault(GameModeProfile.PERFORMANCE)
        GameModeConfig(
            isActive = prefs[Keys.GAME_MODE_ACTIVE] ?: false,
            profile = profile,
            autoDnd = prefs[Keys.GAME_AUTO_DND] ?: true,
            autoTrimBackground = prefs[Keys.GAME_AUTO_TRIM] ?: true,
            autoClearCache = prefs[Keys.GAME_AUTO_CACHE] ?: true,
            keepScreenOn = prefs[Keys.GAME_KEEP_SCREEN_ON] ?: true,
            boostBrightness = prefs[Keys.GAME_BOOST_BRIGHTNESS] ?: false
        )
    }

    val themeMode: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.DARK_MODE_OVERRIDE] ?: "DARK"
    }

    val liteAnimations: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.LITE_ANIMATIONS] ?: false
    }

    val thermalAlertConfig: Flow<ThermalAlertConfig> = context.dataStore.data.map { prefs ->
        val presetName = prefs[Keys.THERMAL_PRESET] ?: ThermalPreset.BALANCED.name
        val preset = runCatching { ThermalPreset.valueOf(presetName) }.getOrDefault(ThermalPreset.BALANCED)
        ThermalAlertConfig(
            alertsEnabled = prefs[Keys.THERMAL_ALERTS_ENABLED] ?: true,
            monitorDuringGames = prefs[Keys.THERMAL_MONITOR_IN_GAMES] ?: true,
            preset = preset,
            cpuThresholdC = prefs[Keys.THERMAL_CPU_THRESHOLD] ?: preset.cpuThresholdC,
            batteryThresholdC = prefs[Keys.THERMAL_BATTERY_THRESHOLD] ?: preset.batteryThresholdC
        )
    }

    val antiLagConfig: Flow<AntiLagConfig> = context.dataStore.data.map { prefs ->
        val modeName = prefs[Keys.ANTILAG_MODE] ?: AntiLagMode.FRAME_PACING.name
        val mode = runCatching { AntiLagMode.valueOf(modeName) }.getOrDefault(AntiLagMode.FRAME_PACING)
        AntiLagConfig(
            persistentBackground = prefs[Keys.ANTILAG_PERSISTENT] ?: false,
            mode = mode,
            periodicTrimEnabled = prefs[Keys.ANTILAG_PERIODIC_TRIM] ?: true,
            rootTurboEnabled = prefs[Keys.ANTILAG_ROOT_TURBO] ?: true,
            savedOriginalGovernor = prefs[Keys.ANTILAG_SAVED_GOV] ?: ""
        )
    }

    val gameGraphicsConfig: Flow<GameGraphicsConfig> = context.dataStore.data.map { prefs ->
        val fgName = prefs[Keys.FRAME_GEN_LEVEL] ?: FrameGenLevel.X2_SMOOTH.name
        val fg = runCatching { FrameGenLevel.valueOf(fgName) }.getOrDefault(FrameGenLevel.X2_SMOOTH)
        val upName = prefs[Keys.UPSCALE_TECH_MODE] ?: UpscaleTechMode.FSR_QUALITY.name
        val up = runCatching { UpscaleTechMode.valueOf(upName) }.getOrDefault(UpscaleTechMode.FSR_QUALITY)
        val posName = prefs[Keys.OVERLAY_POSITION_PRESET] ?: OverlayPositionPreset.TOP_START.name
        val posPreset = runCatching { OverlayPositionPreset.valueOf(posName) }
            .getOrDefault(OverlayPositionPreset.TOP_START)
        GameGraphicsConfig(
            fpsOverlayEnabled = prefs[Keys.HUD_OVERLAY_ENABLED] ?: false,
            fpsOverlayCompact = prefs[Keys.HUD_OVERLAY_COMPACT] ?: false,
            fpsOverlayPinned = prefs[Keys.HUD_OVERLAY_PINNED] ?: false,
            fpsHudInGamesOnly = prefs[Keys.HUD_IN_GAMES_ONLY] ?: true,
            autoDetectAppsAndGames = prefs[Keys.AUTO_DETECT_APPS_GAMES] ?: true,
            showEntryAnimations = prefs[Keys.SHOW_ENTRY_ANIMATIONS] ?: true,
            showSideMiniToolsBar = prefs[Keys.SHOW_SIDE_MINI_TOOLS_BAR] ?: true,
            frameGenLevel = fg,
            upscaleTech = up,
            renderScalePercent = prefs[Keys.RENDER_SCALE_PERCENT] ?: 85,
            sharpnessPercent = prefs[Keys.SHARPNESS_PERCENT] ?: 75,
            antiFrameDropShield = prefs[Keys.ANTI_FRAME_DROP_SHIELD] ?: true,
            touchBoostEnabled = prefs[Keys.TOUCH_BOOST_ENABLED] ?: true,
            motionTraceBoostEnabled = prefs[Keys.MOTION_TRACE_BOOST_ENABLED] ?: true,
            pinnedOverlayApps = prefs[Keys.PINNED_OVERLAY_APPS] ?: emptySet(),
            showMiniFloatingTools = prefs[Keys.SHOW_MINI_FLOATING_TOOLS] ?: true,
            overlayOpacity = (prefs[Keys.OVERLAY_OPACITY] ?: 0.90f).coerceIn(0.25f, 1.0f),
            overlayPositionPreset = posPreset,
            overlayPosX = (prefs[Keys.OVERLAY_POS_X] ?: 24).coerceAtLeast(0),
            overlayPosY = (prefs[Keys.OVERLAY_POS_Y] ?: 140).coerceAtLeast(0),
            overlayTouchThrough = prefs[Keys.OVERLAY_TOUCH_THROUGH] ?: false,
            floatingDockEdgeStart = prefs[Keys.FLOATING_DOCK_EDGE_START] ?: false,
            floatingDockPosY = (prefs[Keys.FLOATING_DOCK_POS_Y] ?: 360).coerceAtLeast(48)
        )
    }

    suspend fun setOverlayOpacity(opacity: Float) {
        context.dataStore.edit { it[Keys.OVERLAY_OPACITY] = opacity.coerceIn(0.25f, 1.0f) }
    }

    suspend fun setOverlayPositionPreset(preset: OverlayPositionPreset) {
        context.dataStore.edit { it[Keys.OVERLAY_POSITION_PRESET] = preset.name }
    }

    suspend fun setOverlayCustomCoordinates(x: Int, y: Int) {
        context.dataStore.edit {
            it[Keys.OVERLAY_POSITION_PRESET] = OverlayPositionPreset.CUSTOM.name
            it[Keys.OVERLAY_POS_X] = x.coerceAtLeast(0)
            it[Keys.OVERLAY_POS_Y] = y.coerceAtLeast(0)
        }
    }

    suspend fun setOverlayTouchThrough(enabled: Boolean) {
        context.dataStore.edit { it[Keys.OVERLAY_TOUCH_THROUGH] = enabled }
    }

    suspend fun setFloatingDockPlacement(edgeStart: Boolean, posY: Int) {
        context.dataStore.edit {
            it[Keys.FLOATING_DOCK_EDGE_START] = edgeStart
            it[Keys.FLOATING_DOCK_POS_Y] = posY.coerceAtLeast(48)
        }
    }

    suspend fun setMotionTraceBoostEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.MOTION_TRACE_BOOST_ENABLED] = enabled }
    }

    suspend fun setFpsHudInGamesOnly(gamesOnly: Boolean) {
        context.dataStore.edit { it[Keys.HUD_IN_GAMES_ONLY] = gamesOnly }
    }

    suspend fun setAutoDetectAppsAndGames(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_DETECT_APPS_GAMES] = enabled }
    }

    suspend fun setShowEntryAnimations(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_ENTRY_ANIMATIONS] = enabled }
    }

    suspend fun setShowSideMiniToolsBar(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_SIDE_MINI_TOOLS_BAR] = enabled }
    }

    val wifiLowLatencyEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.WIFI_LOW_LATENCY_LOCK] ?: false
    }

    val wifiDnsPreset: Flow<WifiDnsPreset> = context.dataStore.data.map { prefs ->
        val name = prefs[Keys.WIFI_DNS_PRESET] ?: WifiDnsPreset.CLOUDFLARE.name
        runCatching { WifiDnsPreset.valueOf(name) }.getOrDefault(WifiDnsPreset.CLOUDFLARE)
    }

    val chargeBoosterEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.CHARGE_BOOSTER_ENABLED] ?: false
    }

    val cpuBoostProfile: Flow<CpuBoostProfile> = context.dataStore.data.map { prefs ->
        val name = prefs[Keys.CPU_BOOST_PROFILE] ?: CpuBoostProfile.BALANCED.name
        runCatching { CpuBoostProfile.valueOf(name) }.getOrDefault(CpuBoostProfile.BALANCED)
    }

    suspend fun toggleProtectedPackage(packageName: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.PROTECTED_PACKAGES]?.toMutableSet() ?: mutableSetOf()
            val restricted = prefs[Keys.RESTRICTED_PACKAGES]?.toMutableSet() ?: mutableSetOf()
            if (current.contains(packageName)) {
                current.remove(packageName)
            } else {
                current.add(packageName)
                restricted.remove(packageName)
            }
            prefs[Keys.PROTECTED_PACKAGES] = current
            prefs[Keys.RESTRICTED_PACKAGES] = restricted
        }
    }

    suspend fun toggleRestrictedPackage(packageName: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.RESTRICTED_PACKAGES]?.toMutableSet() ?: mutableSetOf()
            val protectedSet = prefs[Keys.PROTECTED_PACKAGES]?.toMutableSet() ?: mutableSetOf()
            if (current.contains(packageName)) {
                current.remove(packageName)
            } else {
                current.add(packageName)
                protectedSet.remove(packageName)
            }
            prefs[Keys.RESTRICTED_PACKAGES] = current
            prefs[Keys.PROTECTED_PACKAGES] = protectedSet
        }
    }

    suspend fun toggleCustomGamePackage(packageName: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.CUSTOM_GAME_PACKAGES]?.toMutableSet() ?: mutableSetOf()
            if (current.contains(packageName)) {
                current.remove(packageName)
            } else {
                current.add(packageName)
            }
            prefs[Keys.CUSTOM_GAME_PACKAGES] = current
        }
    }

    suspend fun setGameModeActive(active: Boolean) {
        context.dataStore.edit { it[Keys.GAME_MODE_ACTIVE] = active }
    }

    suspend fun setGameProfile(profile: GameModeProfile) {
        context.dataStore.edit { it[Keys.GAME_PROFILE] = profile.name }
    }

    suspend fun updateGameSetting(
        autoDnd: Boolean? = null,
        autoTrimBackground: Boolean? = null,
        autoClearCache: Boolean? = null,
        keepScreenOn: Boolean? = null,
        boostBrightness: Boolean? = null
    ) {
        context.dataStore.edit { prefs ->
            autoDnd?.let { prefs[Keys.GAME_AUTO_DND] = it }
            autoTrimBackground?.let { prefs[Keys.GAME_AUTO_TRIM] = it }
            autoClearCache?.let { prefs[Keys.GAME_AUTO_CACHE] = it }
            keepScreenOn?.let { prefs[Keys.GAME_KEEP_SCREEN_ON] = it }
            boostBrightness?.let { prefs[Keys.GAME_BOOST_BRIGHTNESS] = it }
        }
    }

    suspend fun setThemeMode(mode: String) {
        context.dataStore.edit { it[Keys.DARK_MODE_OVERRIDE] = mode }
    }

    suspend fun setLiteAnimations(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LITE_ANIMATIONS] = enabled }
    }

    suspend fun setThermalAlertsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.THERMAL_ALERTS_ENABLED] = enabled }
    }

    suspend fun setThermalMonitorDuringGames(enabled: Boolean) {
        context.dataStore.edit { it[Keys.THERMAL_MONITOR_IN_GAMES] = enabled }
    }

    suspend fun setThermalPreset(preset: ThermalPreset) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THERMAL_PRESET] = preset.name
            if (preset != ThermalPreset.CUSTOM) {
                prefs[Keys.THERMAL_CPU_THRESHOLD] = preset.cpuThresholdC
                prefs[Keys.THERMAL_BATTERY_THRESHOLD] = preset.batteryThresholdC
            }
        }
    }

    suspend fun setCustomThermalThresholds(cpuC: Int, batteryC: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THERMAL_PRESET] = ThermalPreset.CUSTOM.name
            prefs[Keys.THERMAL_CPU_THRESHOLD] = cpuC.coerceIn(48, 82)
            prefs[Keys.THERMAL_BATTERY_THRESHOLD] = batteryC.coerceIn(36, 48)
        }
    }

    suspend fun setAntiLagPersistent(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ANTILAG_PERSISTENT] = enabled }
    }

    suspend fun setAntiLagMode(mode: AntiLagMode) {
        context.dataStore.edit { it[Keys.ANTILAG_MODE] = mode.name }
    }

    suspend fun setAntiLagPeriodicTrim(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ANTILAG_PERIODIC_TRIM] = enabled }
    }

    suspend fun setAntiLagRootTurbo(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ANTILAG_ROOT_TURBO] = enabled }
    }

    suspend fun setSavedOriginalGovernor(governor: String) {
        context.dataStore.edit { it[Keys.ANTILAG_SAVED_GOV] = governor }
    }

    suspend fun setFpsOverlayEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HUD_OVERLAY_ENABLED] = enabled }
    }

    suspend fun setFpsOverlayCompact(compact: Boolean) {
        context.dataStore.edit { it[Keys.HUD_OVERLAY_COMPACT] = compact }
    }

    suspend fun setFpsOverlayPinned(pinned: Boolean) {
        context.dataStore.edit { it[Keys.HUD_OVERLAY_PINNED] = pinned }
    }

    suspend fun setFrameGenLevel(level: FrameGenLevel) {
        context.dataStore.edit { it[Keys.FRAME_GEN_LEVEL] = level.name }
    }

    suspend fun setUpscaleTech(mode: UpscaleTechMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.UPSCALE_TECH_MODE] = mode.name
            prefs[Keys.RENDER_SCALE_PERCENT] = when (mode) {
                UpscaleTechMode.OFF -> 100
                UpscaleTechMode.FSR_QUALITY -> 85
                UpscaleTechMode.DLSS_PERFORMANCE -> 75
                UpscaleTechMode.ULTRA_FSR_PLUS -> 65
                UpscaleTechMode.SUPER_RES_150 -> 150
                UpscaleTechMode.SUPER_RES_2X -> 200
            }
        }
    }

    suspend fun setRenderScalePercent(scale: Int) {
        context.dataStore.edit { it[Keys.RENDER_SCALE_PERCENT] = scale.coerceIn(60, 200) }
    }

    suspend fun setSharpnessPercent(sharpness: Int) {
        context.dataStore.edit { it[Keys.SHARPNESS_PERCENT] = sharpness.coerceIn(0, 100) }
    }

    suspend fun setAntiFrameDropShield(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ANTI_FRAME_DROP_SHIELD] = enabled }
    }

    suspend fun setTouchBoostEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.TOUCH_BOOST_ENABLED] = enabled }
    }

    suspend fun togglePinnedOverlayApp(packageName: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.PINNED_OVERLAY_APPS]?.toMutableSet() ?: mutableSetOf()
            if (current.contains(packageName)) {
                current.remove(packageName)
            } else {
                if (current.size >= 12) {
                    current.remove(current.first())
                }
                current.add(packageName)
            }
            prefs[Keys.PINNED_OVERLAY_APPS] = current
        }
    }

    suspend fun setWifiLowLatencyEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.WIFI_LOW_LATENCY_LOCK] = enabled }
    }

    suspend fun setWifiDnsPreset(preset: WifiDnsPreset) {
        context.dataStore.edit { it[Keys.WIFI_DNS_PRESET] = preset.name }
    }

    suspend fun setChargeBoosterEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CHARGE_BOOSTER_ENABLED] = enabled }
    }

    suspend fun setCpuBoostProfile(profile: CpuBoostProfile) {
        context.dataStore.edit { it[Keys.CPU_BOOST_PROFILE] = profile.name }
    }

    suspend fun setAppLanguage(language: String) {
        context.dataStore.edit { it[Keys.APP_LANGUAGE] = language }
    }

    val githubRepoSlug: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.GITHUB_REPO_SLUG] ?: ""
    }

    suspend fun setGithubRepoSlug(repoSlug: String) {
        context.dataStore.edit { it[Keys.GITHUB_REPO_SLUG] = repoSlug.trim() }
    }

    val rootWasGranted: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.ROOT_WAS_GRANTED] ?: false
    }

    suspend fun setRootWasGranted(granted: Boolean) {
        context.dataStore.edit { it[Keys.ROOT_WAS_GRANTED] = granted }
    }

    val setupCompleted: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.SETUP_COMPLETED] ?: false
    }

    suspend fun setSetupCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.SETUP_COMPLETED] = completed }
    }

    val themeOverrides: Flow<ThemeUserOverrides> = context.dataStore.data.map { prefs ->
        val font = prefs[Keys.THEME_FONT_OVERRIDE]?.let { name ->
            runCatching { AppFontPreset.valueOf(name) }.getOrNull()
        }
        val nav = prefs[Keys.THEME_NAV_OVERRIDE]?.let { name ->
            runCatching { AppNavStyle.valueOf(name) }.getOrNull()
        }
        val emoji = prefs[Keys.THEME_EMOJI_OVERRIDE]?.let { name ->
            runCatching { EmojiStylePack.valueOf(name) }.getOrNull()
        }
        val favs = prefs[Keys.FAVORITE_THEME_IDS]?.mapNotNull { it.toIntOrNull() }?.toSet() ?: emptySet()
        ThemeUserOverrides(
            activeThemeId = prefs[Keys.ACTIVE_THEME_ID] ?: -1,
            fontOverride = font,
            navStyleOverride = nav,
            emojiPackOverride = emoji,
            cornerScaleOverride = prefs[Keys.THEME_CORNER_SCALE],
            glassAlphaOverride = prefs[Keys.THEME_GLASS_ALPHA],
            favoriteThemeIds = favs
        )
    }

    suspend fun setActiveThemeId(themeId: Int) {
        context.dataStore.edit { it[Keys.ACTIVE_THEME_ID] = themeId }
    }

    suspend fun setThemeFontOverride(preset: AppFontPreset?) {
        context.dataStore.edit { prefs ->
            if (preset == null) prefs.remove(Keys.THEME_FONT_OVERRIDE)
            else prefs[Keys.THEME_FONT_OVERRIDE] = preset.name
        }
    }

    suspend fun setThemeNavOverride(style: AppNavStyle?) {
        context.dataStore.edit { prefs ->
            if (style == null) prefs.remove(Keys.THEME_NAV_OVERRIDE)
            else prefs[Keys.THEME_NAV_OVERRIDE] = style.name
        }
    }

    suspend fun setThemeEmojiOverride(pack: EmojiStylePack?) {
        context.dataStore.edit { prefs ->
            if (pack == null) prefs.remove(Keys.THEME_EMOJI_OVERRIDE)
            else prefs[Keys.THEME_EMOJI_OVERRIDE] = pack.name
        }
    }

    suspend fun setThemeCornerScale(scale: Float?) {
        context.dataStore.edit { prefs ->
            if (scale == null) prefs.remove(Keys.THEME_CORNER_SCALE)
            else prefs[Keys.THEME_CORNER_SCALE] = scale.coerceIn(0.65f, 1.45f)
        }
    }

    suspend fun setThemeGlassAlpha(alpha: Float?) {
        context.dataStore.edit { prefs ->
            if (alpha == null) prefs.remove(Keys.THEME_GLASS_ALPHA)
            else prefs[Keys.THEME_GLASS_ALPHA] = alpha.coerceIn(0.70f, 0.98f)
        }
    }

    suspend fun toggleFavoriteTheme(themeId: Int) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_THEME_IDS] ?: emptySet()
            val key = themeId.toString()
            prefs[Keys.FAVORITE_THEME_IDS] = if (key in current) current - key else current + key
        }
    }

    val glassmorphismConfig: Flow<GlassmorphismConfig> = context.dataStore.data.map { prefs ->
        GlassmorphismConfig(
            enabled = prefs[Keys.GLASS_ENABLED] ?: true,
            blurIntensity = (prefs[Keys.GLASS_BLUR_INTENSITY] ?: 0.65f).coerceIn(0f, 1f),
            tintOpacity = (prefs[Keys.GLASS_TINT_OPACITY] ?: 0.58f).coerceIn(0.15f, 0.92f),
            specularEdgeEnabled = prefs[Keys.GLASS_SPECULAR_EDGE] ?: true
        )
    }

    suspend fun setGlassmorphismEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.GLASS_ENABLED] = enabled }
    }

    suspend fun setGlassBlurIntensity(intensity: Float) {
        context.dataStore.edit { it[Keys.GLASS_BLUR_INTENSITY] = intensity.coerceIn(0f, 1f) }
    }

    suspend fun setGlassTintOpacity(opacity: Float) {
        context.dataStore.edit { it[Keys.GLASS_TINT_OPACITY] = opacity.coerceIn(0.15f, 0.92f) }
    }

    suspend fun setGlassSpecularEdge(enabled: Boolean) {
        context.dataStore.edit { it[Keys.GLASS_SPECULAR_EDGE] = enabled }
    }

    val launcherStyle: Flow<LauncherStyle> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.LAUNCHER_STYLE] ?: LauncherStyle.IOS.name
        runCatching { LauncherStyle.valueOf(raw) }.getOrDefault(LauncherStyle.IOS)
    }

    suspend fun setLauncherStyle(style: LauncherStyle) {
        context.dataStore.edit { it[Keys.LAUNCHER_STYLE] = style.name }
    }

    val launcherDockPackages: Flow<List<String>> = context.dataStore.data.map { prefs ->
        prefs[Keys.LAUNCHER_DOCK_CSV]
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            ?: emptyList()
    }

    suspend fun setLauncherDockPackages(packages: List<String>) {
        context.dataStore.edit {
            it[Keys.LAUNCHER_DOCK_CSV] = packages.filter { p -> p.isNotBlank() }.distinct().take(5).joinToString(",")
        }
    }
}
