package com.example.launcher

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.localization.appText
import com.example.ui.theme.GlassmorphismConfig
import com.example.ui.theme.MonoMetricSmall
import com.example.ui.theme.glassSurface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun HomeLauncherScreen(
    style: LauncherStyle,
    apps: List<LaunchableAppEntry>,
    dockPackages: List<String>,
    batteryPercent: Int,
    isCharging: Boolean,
    glassConfig: GlassmorphismConfig,
    onLaunchApp: (String) -> Unit,
    onOpenAManager: (String?) -> Unit,
    onSelectLauncherStyle: (LauncherStyle) -> Unit,
    onBlurIntensityChange: (Float) -> Unit,
    onToggleDockPin: (String) -> Unit,
    onRefreshApps: () -> Unit,
    onSwitchSystemHome: () -> Unit
) {
    var showDrawer by remember { mutableStateOf(false) }
    var showControlCenter by remember { mutableStateOf(false) }
    var showStyleSheet by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var currentPage by remember { mutableIntStateOf(0) }

    BackHandler(enabled = showDrawer || showControlCenter || showStyleSheet) {
        when {
            showDrawer -> { showDrawer = false; searchQuery = "" }
            showControlCenter -> showControlCenter = false
            showStyleSheet -> showStyleSheet = false
        }
    }

    val backgroundBrush = remember(style) {
        when (style) {
            LauncherStyle.IOS -> Brush.verticalGradient(
                listOf(Color(0xFF0A1E3D), Color(0xFF1A437A), Color(0xFF0E1D34))
            )
            LauncherStyle.ONE_UI -> Brush.verticalGradient(
                listOf(Color(0xFF0B1120), Color(0xFF15294B), Color(0xFF0F172A))
            )
            LauncherStyle.PIXEL -> Brush.verticalGradient(
                listOf(Color(0xFF14211D), Color(0xFF213A30), Color(0xFF0F1815))
            )
            LauncherStyle.NOTHING -> Brush.verticalGradient(
                listOf(Color(0xFF050505), Color(0xFF0D0D0F), Color(0xFF020202))
            )
            LauncherStyle.HYPER_OS -> Brush.verticalGradient(
                listOf(Color(0xFF19132E), Color(0xFF2E1E4A), Color(0xFF101829))
            )
        }
    }

    var liveClockMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000L)
            liveClockMs = System.currentTimeMillis()
        }
    }
    val now = remember(liveClockMs) { Date(liveClockMs) }
    val timeText = remember(now) { SimpleDateFormat("HH:mm", Locale.US).format(now) }
    val dateText = remember(now) { SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(now) }

    val pageApps = remember(apps, dockPackages, style, currentPage) {
        val mainPool = apps.filter { it.packageName !in dockPackages }
        val perPage = (style.columns * (if (style == LauncherStyle.ONE_UI) 4 else style.rows - 1)).coerceAtLeast(8)
        val totalPages = ((mainPool.size + perPage - 1) / perPage).coerceAtLeast(1)
        val safePage = currentPage.coerceIn(0, totalPages - 1)
        Triple(mainPool.drop(safePage * perPage).take(perPage), safePage, totalPages)
    }

    val dockApps = remember(apps, dockPackages, style) {
        dockPackages.mapNotNull { pkg -> apps.firstOrNull { it.packageName == pkg } }.take(style.dockMaxItems)
    }

    val glassBaseColor = if (style == LauncherStyle.NOTHING) Color(0xFF121214) else Color(0xFF101827)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Subtle ambient orbs to showcase frosted glassmorphism depth
        if (style != LauncherStyle.NOTHING) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 60.dp, end = 24.dp)
                    .size(180.dp)
                    .clip(CircleShape)
                    .background(
                        when (style) {
                            LauncherStyle.IOS -> Color(0xFF38BDF8).copy(alpha = 0.20f)
                            LauncherStyle.ONE_UI -> Color(0xFF60A5FA).copy(alpha = 0.18f)
                            LauncherStyle.PIXEL -> Color(0xFF4ADE80).copy(alpha = 0.16f)
                            LauncherStyle.HYPER_OS -> Color(0xFFF59E0B).copy(alpha = 0.18f)
                            else -> Color.Transparent
                        }
                    )
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = 90.dp, start = 16.dp)
                    .size(190.dp)
                    .clip(CircleShape)
                    .background(
                        when (style) {
                            LauncherStyle.IOS -> Color(0xFFA78BFA).copy(alpha = 0.18f)
                            LauncherStyle.HYPER_OS -> Color(0xFFEC4899).copy(alpha = 0.16f)
                            LauncherStyle.PIXEL -> Color(0xFFFACC15).copy(alpha = 0.14f)
                            else -> Color(0xFF34D399).copy(alpha = 0.12f)
                        }
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 1. DISTINCT HEADER / WIDGET ZONE PER LAUNCHER ARCHITECTURE
            when (style) {
                LauncherStyle.IOS -> {
                    // Dynamic Island + Quick Control Center Pill
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(timeText, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Surface(
                            color = Color.Black,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                            modifier = Modifier
                                .height(34.dp)
                                .clickable { showControlCenter = true }
                                .testTag("launcher_dynamic_island")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (isCharging) Color(0xFF22C55E) else Color(0xFF38BDF8))
                                )
                                Text(
                                    text = "$batteryPercent%",
                                    style = MonoMetricSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(Icons.Rounded.Tune, contentDescription = "Control Center", tint = Color.White, modifier = Modifier.size(15.dp))
                            }
                        }
                        IconButton(onClick = { showStyleSheet = true }) {
                            Icon(Icons.Rounded.Palette, contentDescription = "Switch Launcher", tint = Color.White)
                        }
                    }
                }

                LauncherStyle.ONE_UI -> {
                    // Samsung One UI one-handed upper spacer with large centered clock & quick switcher
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 18.dp, bottom = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = timeText,
                            color = Color.White,
                            fontSize = 48.sp,
                            fontWeight = FontWeight.Light,
                            letterSpacing = (-1).sp
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(dateText, color = Color.White.copy(alpha = 0.80f), style = MaterialTheme.typography.bodyMedium)
                            Text("•", color = Color.White.copy(alpha = 0.4f))
                            Text("$batteryPercent%", color = Color(0xFF60A5FA), style = MonoMetricSmall, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { showStyleSheet = true }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Rounded.Palette, contentDescription = "Launcher Style", tint = Color.White)
                            }
                        }
                    }
                }

                LauncherStyle.PIXEL -> {
                    // Pixel "At a Glance" left-aligned editorial header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(dateText, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Medium)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = Color(0xFFFDE047), modifier = Modifier.size(16.dp))
                                Text(
                                    text = "$timeText • $batteryPercent%" + if (isCharging) " ⚡" else "",
                                    color = Color(0xFFBBF7D0),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        IconButton(onClick = { showStyleSheet = true }) {
                            Icon(Icons.Rounded.Palette, contentDescription = "Launcher Style", tint = Color.White)
                        }
                    }
                }

                LauncherStyle.NOTHING -> {
                    // Nothing OS stark monochrome dot-matrix dual circles + crimson dot
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF141414))
                                .border(1.5.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                                .clickable { showControlCenter = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(timeText, color = Color.White, style = MonoMetricSmall, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFEF4444)))
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF141414))
                                .border(1.5.dp, Color(0xFFEF4444).copy(alpha = 0.55f), CircleShape)
                                .clickable { onOpenAManager(null) },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("$batteryPercent%", color = Color.White, style = MonoMetricSmall, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                Text(if (isCharging) "CHG" else "BAT", color = Color(0xFFEF4444), fontSize = 10.sp)
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(
                            onClick = { showStyleSheet = true },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF18181B))
                        ) {
                            Icon(Icons.Rounded.Palette, contentDescription = "Switch Launcher", tint = Color.White)
                        }
                    }
                }

                LauncherStyle.HYPER_OS -> {
                    // Xiaomi HyperOS bold split clock + frosted telemetry control card
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .glassSurface(
                                shape = RoundedCornerShape(26.dp),
                                baseColor = glassBaseColor,
                                config = glassConfig,
                                accentGlow = Color(0xFFF59E0B)
                            )
                            .clickable { showControlCenter = true }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = timeText,
                                color = Color.White,
                                fontSize = 36.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(dateText, color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.bodySmall)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text("HyperOS", color = Color(0xFFFBBF24), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Text("$batteryPercent%" + if (isCharging) " ⚡" else "", color = Color.White, style = MonoMetricSmall)
                            }
                            IconButton(onClick = { showStyleSheet = true }) {
                                Icon(Icons.Rounded.Palette, contentDescription = "Launcher Style", tint = Color.White)
                            }
                        }
                    }
                }
            }

            // 2. MAIN APP ICON GRID (UNIQUE COLUMNS & ICON SHAPES)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(style.columns),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(if (style == LauncherStyle.ONE_UI) 12.dp else 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(pageApps.first, key = { it.packageName }) { app ->
                        LauncherAppTile(
                            app = app,
                            style = style,
                            glassConfig = glassConfig,
                            onClick = { onLaunchApp(app.packageName) },
                            onLongClick = { onToggleDockPin(app.packageName) }
                        )
                    }
                }

                // Page switcher dots + quick Drawer trigger
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val (_, activePage, totalPages) = pageApps
                    for (p in 0 until totalPages.coerceAtMost(6)) {
                        val selected = p == activePage
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .height(48.dp)
                                .clickable { currentPage = p },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = if (selected) 18.dp else 7.dp, height = 7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            selected && style == LauncherStyle.NOTHING -> Color(0xFFEF4444)
                                            selected -> Color.White
                                            else -> Color.White.copy(alpha = 0.35f)
                                        }
                                    )
                            )
                        }
                    }
                }
            }

            // 3. DISTINCT BOTTOM DOCK & SEARCH PLACEMENT PER LAUNCHER
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // One UI places search pill ABOVE the dock
                if (style == LauncherStyle.ONE_UI) {
                    LauncherSearchPill(
                        text = appText("ابحث في التطبيقات...", "Search apps..."),
                        glassConfig = glassConfig,
                        baseColor = glassBaseColor,
                        onClick = { showDrawer = true }
                    )
                }

                // Frosted Glass Dock
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassSurface(
                            shape = when (style) {
                                LauncherStyle.IOS -> RoundedCornerShape(30.dp)
                                LauncherStyle.HYPER_OS -> CircleShape
                                LauncherStyle.NOTHING -> RoundedCornerShape(18.dp)
                                else -> RoundedCornerShape(24.dp)
                            },
                            baseColor = glassBaseColor,
                            config = glassConfig,
                            accentGlow = if (style == LauncherStyle.NOTHING) Color(0xFFEF4444) else Color.White
                        )
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    dockApps.forEach { app ->
                        LauncherAppTile(
                            app = app,
                            style = style,
                            glassConfig = glassConfig,
                            showLabel = false,
                            iconSize = 50.dp,
                            onClick = { onLaunchApp(app.packageName) },
                            onLongClick = { onToggleDockPin(app.packageName) }
                        )
                    }
                    // All Apps Drawer trigger
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(launcherIconShapeFor(style.iconShape))
                            .background(Color.White.copy(alpha = if (style == LauncherStyle.NOTHING) 0.14f else 0.18f))
                            .clickable { showDrawer = true }
                            .testTag("launcher_open_drawer_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Apps,
                            contentDescription = appText("كل التطبيقات", "All Apps"),
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                // Pixel places Google-style search capsule BELOW the dock
                if (style == LauncherStyle.PIXEL) {
                    LauncherSearchPill(
                        text = appText("بحث سريع وتطبيقات...", "Search phone & apps..."),
                        glassConfig = glassConfig,
                        baseColor = glassBaseColor,
                        onClick = { showDrawer = true },
                        showMic = true
                    )
                }
            }
        }

        // Control Center Glass Sheet (iOS / HyperOS / Nothing)
        AnimatedVisibility(
            visible = showControlCenter,
            enter = fadeIn() + slideInVertically { -it / 3 },
            exit = fadeOut() + slideOutVertically { -it / 3 }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable { showControlCenter = false }
                    .padding(16.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassSurface(
                            shape = RoundedCornerShape(28.dp),
                            baseColor = Color(0xFF0F172A),
                            config = glassConfig,
                            accentGlow = Color.White
                        )
                        .clickable(enabled = false) {}
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            appText("مركز التحكم الزجاجي", "Glass Control Center"),
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = { showControlCenter = false }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ControlCenterTile(
                            icon = if (isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                            title = "$batteryPercent%",
                            subtitle = if (isCharging) appText("يشحن", "Charging") else appText("بطارية", "Battery"),
                            tint = Color(0xFF22C55E),
                            modifier = Modifier.weight(1f),
                            onClick = { showControlCenter = false; onOpenAManager("BATTERY") }
                        )
                        ControlCenterTile(
                            icon = Icons.Rounded.Splitscreen,
                            title = appText("تقسيم", "Split"),
                            subtitle = appText("الشاشة", "Screen"),
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.weight(1f),
                            onClick = { showControlCenter = false; onOpenAManager("SPLIT_SCREEN") }
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ControlCenterTile(
                            icon = Icons.Rounded.Bolt,
                            title = "A Manager",
                            subtitle = appText("تسريع", "Boost"),
                            tint = Color(0xFFF59E0B),
                            modifier = Modifier.weight(1f),
                            onClick = { showControlCenter = false; onOpenAManager(null) }
                        )
                        ControlCenterTile(
                            icon = Icons.Rounded.Palette,
                            title = style.labelEn,
                            subtitle = appText("تغيير اللانشر", "Switch"),
                            tint = Color(0xFFA78BFA),
                            modifier = Modifier.weight(1f),
                            onClick = { showControlCenter = false; showStyleSheet = true }
                        )
                    }

                    Column {
                        var localBlur by remember(glassConfig.blurIntensity) {
                            mutableFloatStateOf(glassConfig.blurIntensity)
                        }
                        Text(
                            appText(
                                "شدة تمويه الزجاج: ${(localBlur.coerceIn(0f, 1f) * 100f).toInt()}%",
                                "Glass Blur: ${(localBlur.coerceIn(0f, 1f) * 100f).toInt()}%"
                            ),
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.labelMedium
                        )
                        Slider(
                            value = localBlur,
                            onValueChange = { localBlur = it },
                            onValueChangeFinished = { onBlurIntensityChange(localBlur) },
                            valueRange = 0f..1f
                        )
                    }
                }
            }
        }

        // App Drawer Overlay
        AnimatedVisibility(
            visible = showDrawer,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 }
        ) {
            val filtered = remember(apps, searchQuery) {
                if (searchQuery.isBlank()) apps
                else apps.filter {
                    it.label.contains(searchQuery, true) || it.packageName.contains(searchQuery, true)
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .glassSurface(
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                        baseColor = glassBaseColor,
                        config = glassConfig.copy(tintOpacity = 0.80f),
                        accentGlow = Color.White
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        appText("جميع التطبيقات (${filtered.size})", "All Apps (${filtered.size})"),
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row {
                        IconButton(onClick = onRefreshApps) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = Color.White)
                        }
                        IconButton(onClick = { showDrawer = false; searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }
                }
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(appText("ابحث باسم التطبيق...", "Search by app name...")) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    appText("اضغط مطولاً على أي تطبيق لتثبيته/إزالته من الشريط السفلي", "Long-press any app to pin/unpin it on the bottom dock"),
                    color = Color.White.copy(alpha = 0.65f),
                    style = MaterialTheme.typography.labelSmall
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(style.columns),
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { "drawer_${it.packageName}" }) { app ->
                        LauncherAppTile(
                            app = app,
                            style = style,
                            glassConfig = glassConfig,
                            isPinned = app.packageName in dockPackages,
                            onClick = {
                                showDrawer = false
                                searchQuery = ""
                                onLaunchApp(app.packageName)
                            },
                            onLongClick = { onToggleDockPin(app.packageName) }
                        )
                    }
                }
            }
        }

        // Quick Launcher Style Switcher Sheet
        AnimatedVisibility(
            visible = showStyleSheet,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .clickable { showStyleSheet = false }
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassSurface(
                            shape = RoundedCornerShape(26.dp),
                            baseColor = Color(0xFF0F172A),
                            config = glassConfig,
                            accentGlow = MaterialTheme.colorScheme.primary
                        )
                        .clickable(enabled = false) {}
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            appText("تبديل تخطيط اللانشر", "Switch Launcher Layout"),
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = { showStyleSheet = false }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LauncherStyle.entries.forEach { option ->
                            FilterChip(
                                selected = option == style,
                                onClick = { onSelectLauncherStyle(option) },
                                label = { Text(appText(option.labelAr, option.labelEn)) },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }

                    Button(
                        onClick = { showStyleSheet = false; onOpenAManager("THEMES") },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(appText("فتح استوديو السمات والزجاج الضبابي", "Open Theme & Glass Studio"))
                    }
                    OutlinedButton(
                        onClick = { showStyleSheet = false; onSwitchSystemHome() },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(appText("تغيير اللانشر الافتراضي في النظام", "Change Default Home App"), color = Color.White)
                    }
                }
            }
        }
    }
}

private fun launcherIconShapeFor(kind: LauncherIconShape): Shape {
    return when (kind) {
        LauncherIconShape.SQUIRCLE_GLOSS -> RoundedCornerShape(16.dp)
        LauncherIconShape.ONE_UI_ROUND -> RoundedCornerShape(19.dp)
        LauncherIconShape.CIRCLE -> CircleShape
        LauncherIconShape.MONO_CIRCLE -> CircleShape
        LauncherIconShape.SUPER_ELLIPSE -> RoundedCornerShape(14.dp)
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun LauncherAppTile(
    app: LaunchableAppEntry,
    style: LauncherStyle,
    glassConfig: GlassmorphismConfig,
    showLabel: Boolean = true,
    isPinned: Boolean = false,
    iconSize: Dp = 54.dp,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val context = LocalContext.current
    val bitmap = remember(app.packageName) {
        LauncherIconCache.get(app.packageName) ?: runCatching {
            val d = context.packageManager.getApplicationIcon(app.packageName)
            drawableToBitmap(d, 128).also { LauncherIconCache.put(app.packageName, it) }
        }.getOrNull()
    }
    val shape = launcherIconShapeFor(style.iconShape)
    val monoFilter = remember(style.iconShape) {
        if (style.iconShape == LauncherIconShape.MONO_CIRCLE) {
            ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
        } else null
    }

    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(iconSize)
                .clip(shape)
                .background(
                    if (style == LauncherStyle.NOTHING) Color(0xFF1E1E22)
                    else Color.White.copy(alpha = 0.14f)
                )
                .then(
                    if (style == LauncherStyle.IOS && glassConfig.specularEdgeEnabled) {
                        Modifier.border(0.8.dp, Color.White.copy(alpha = 0.35f), shape)
                    } else if (style == LauncherStyle.NOTHING) {
                        Modifier.border(0.8.dp, Color.White.copy(alpha = 0.20f), shape)
                    } else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = app.label,
                    colorFilter = monoFilter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().padding(if (style.iconShape == LauncherIconShape.MONO_CIRCLE) 6.dp else 0.dp)
                )
            } else {
                Text(
                    app.label.take(1).uppercase(),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )
            }
            if (isPinned) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF22C55E)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.PushPin, contentDescription = null, tint = Color.Black, modifier = Modifier.size(10.dp))
                }
            }
        }
        if (showLabel) {
            Text(
                text = app.label,
                color = Color.White.copy(alpha = if (style == LauncherStyle.NOTHING) 0.78f else 0.94f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun LauncherSearchPill(
    text: String,
    glassConfig: GlassmorphismConfig,
    baseColor: Color,
    onClick: () -> Unit,
    showMic: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .glassSurface(shape = CircleShape, baseColor = baseColor, config = glassConfig, accentGlow = Color.White)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(Icons.Rounded.Search, contentDescription = null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(20.dp))
        Text(text, color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        if (showMic) {
            Icon(Icons.Rounded.Mic, contentDescription = null, tint = Color(0xFF86EFAC), modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun ControlCenterTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = tint.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
        modifier = modifier.height(68.dp).clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
            Column {
                Text(title, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                Text(subtitle, color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
    }
}

private object LauncherIconCache {
    private val cache = android.util.LruCache<String, Bitmap>(160)
    fun get(packageName: String): Bitmap? = cache.get(packageName)
    fun put(packageName: String, bitmap: Bitmap) {
        cache.put(packageName, bitmap)
    }
}

private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    drawable.setBounds(0, 0, sizePx, sizePx)
    drawable.draw(canvas)
    return bmp
}
