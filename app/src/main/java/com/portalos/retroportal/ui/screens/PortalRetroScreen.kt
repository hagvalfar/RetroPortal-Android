package com.portalos.retroportal.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.portalos.retroportal.data.BgmStyle
import com.portalos.retroportal.data.IconPackInfo
import com.portalos.retroportal.data.InstalledApp
import com.portalos.retroportal.data.RaUserSummary
import com.portalos.retroportal.data.RetroGame
import com.portalos.retroportal.data.RetroSystemSpec
import com.portalos.retroportal.data.RetroSystems
import com.portalos.retroportal.ui.theme.PixelFontFamily
import com.portalos.retroportal.ui.theme.PortalThemePalette
import com.portalos.retroportal.ui.theme.PortalThemes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class PortalTab(val label: String) {
    RECENT("Recent"),
    GAMES("Games"),
    APPS("Apps"),
    SYSTEM("System"),
}

enum class SystemSection(val title: String, val subtitle: String, val accentIdx: Int) {
    LIBRARY("Library & Storage", "Device-wide scan, ROM folder, cache", 3),
    COLLECTIONS("Collections", "Custom game lists (Must Play, Co-Op...)", 1),
    ACHIEVEMENTS("RetroAchievements", "Connect account, points & rank", 0),
    MEDIA("Covers & Audio", "Boxart scraper, BGM styles, launch sound", 2),
    THEMES("Themes", "17 PortalRetro & iiSU themes", 1),
    ICONS("Custom Icon Packs", "Apply Play Store launcher icon packs", 0),
    EMULATORS("Emulators", "ARMSX2 (PS2), Dolphin, Azahar, RetroArch", 3),
    ABOUT("System Info", "RG477M 4:3 • Cache & storage overview", 2),
}

enum class GameSort(val label: String) {
    AZ("A → Z"),
    ZA("Z → A"),
    FAV("Favorites"),
}

data class DeviceStatus(
    val batteryPercent: Int = 100,
    val charging: Boolean = false,
    val wifiBars: Int = -1,
)

@Composable
fun PortalRetroScreen(
    palette: PortalThemePalette,
    gameGridView: Boolean,
    deviceStatus: DeviceStatus,
    gamesBySystem: Map<String, List<RetroGame>>,
    coverPaths: Map<String, String>,
    favorites: Set<String>,
    hiddenSystems: Set<String>,
    autoHideEmpty: Boolean,
    installedStandaloneIds: Set<String>,
    recentKeys: List<String>,
    playCounts: Map<String, Int>,
    hapticsEnabled: Boolean,
    collections: Map<String, Set<String>>,
    raUsername: String,
    raApiKey: String,
    raSummary: RaUserSummary?,
    raStatus: String?,
    onSaveRaCredentials: (String, String) -> Unit,
    onRefreshRa: () -> Unit,
    onCreateCollection: (String) -> Unit,
    onDeleteCollection: (String) -> Unit,
    onToggleGameInCollection: (String, RetroGame) -> Unit,
    onToggleHaptics: () -> Unit,
    installedApps: List<InstalledApp>,
    iconPacks: List<IconPackInfo>,
    activeIconPackPkg: String?,
    emulatorOverrides: Map<String, String>,
    availableEmulators: Map<String, List<Pair<String, String>>>,
    bgmEnabled: Boolean,
    bgmStyle: BgmStyle,
    bgmVolume: Int,
    launchJingle: Boolean,
    romRootLabel: String?,
    storageRootsCount: Int,
    deviceWideScan: Boolean,
    allFilesGranted: Boolean,
    scanning: Boolean,
    scraping: Boolean,
    scrapeStatus: String?,
    statusMessage: String?,
    onPickRomFolder: () -> Unit,
    onToggleDeviceWideScan: () -> Unit,
    onRescanRoms: () -> Unit,
    onScrapeCovers: () -> Unit,
    onToggleFavorite: (RetroGame) -> Unit,
    onToggleAutoHideEmpty: () -> Unit,
    onToggleHideSystem: (String) -> Unit,
    onOpenSystemApp: (RetroSystemSpec) -> Unit,
    onLaunchGame: (RetroSystemSpec, RetroGame) -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onSelectTheme: (PortalThemePalette) -> Unit,
    onToggleGameView: () -> Unit,
    onSelectIconPack: (String?) -> Unit,
    onCycleEmulator: (RetroSystemSpec) -> Unit,
    onToggleBgm: () -> Unit,
    onCycleBgmStyle: () -> Unit,
    onCycleBgmVolume: () -> Unit,
    onNextBgmTrack: () -> Unit,
    onToggleLaunchJingle: () -> Unit,
) {
    var activeTab by remember { mutableStateOf(PortalTab.GAMES) }
    var selectedSystem by remember { mutableStateOf<RetroSystemSpec?>(null) }
    var systemSection by remember { mutableStateOf<SystemSection?>(null) }
    var showGlobalSearch by remember { mutableStateOf(false) }
    var detailGame by remember { mutableStateOf<Pair<RetroSystemSpec, RetroGame>?>(null) }
    val haptics = LocalHapticFeedback.current
    val tick: () -> Unit = {
        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    var clockText by remember { mutableStateOf(currentClock()) }
    LaunchedEffect(Unit) {
        while (true) {
            clockText = currentClock()
            delay(15_000L)
        }
    }

    val fontFamily = if (palette.pixel) PixelFontFamily else FontFamily.SansSerif
    val radius = palette.radiusDp.dp

    val handleBack: () -> Unit = {
        tick()
        when {
            detailGame != null -> detailGame = null
            showGlobalSearch -> showGlobalSearch = false
            systemSection != null -> systemSection = null
            selectedSystem != null -> selectedSystem = null
            activeTab != PortalTab.GAMES -> activeTab = PortalTab.GAMES
            else -> Unit // Keep launcher open on root screen
        }
    }

    val launchRandomGame: () -> Unit = {
        val pool = gamesBySystem.entries.flatMap { (sysId, list) ->
            val spec = RetroSystems.all.firstOrNull { it.id == sysId }
            if (spec == null) emptyList() else list.map { spec to it }
        }
        if (pool.isNotEmpty()) {
            tick()
            detailGame = pool.random()
        }
    }

    BackHandler(enabled = true) { handleBack() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.bgTop, palette.bgBottom)))
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (ev.key) {
                    Key.ButtonSelect -> {
                        tick()
                        showGlobalSearch = !showGlobalSearch
                        true
                    }
                    Key.ButtonR2 -> {
                        launchRandomGame()
                        true
                    }
                    Key.ButtonL1 -> {
                        tick()
                        val tabs = PortalTab.entries
                        activeTab = tabs[(activeTab.ordinal + tabs.size - 1) % tabs.size]
                        selectedSystem = null
                        systemSection = null
                        true
                    }
                    Key.ButtonR1 -> {
                        tick()
                        val tabs = PortalTab.entries
                        activeTab = tabs[(activeTab.ordinal + 1) % tabs.size]
                        selectedSystem = null
                        systemSection = null
                        true
                    }
                    Key.Back, Key.ButtonB, Key.Escape -> {
                        handleBack()
                        true
                    }
                    else -> false
                }
            }
    ) {
        if (palette.scanlines > 0f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val lineColor = Color.Black.copy(alpha = palette.scanlines)
                var y = 1f
                while (y < size.height) {
                    drawRect(lineColor, topLeft = Offset(0f, y), size = Size(size.width, 1.5f))
                    y += 5f
                }
            }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "PORTAL RETRO",
                    color = palette.text,
                    fontFamily = fontFamily,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp,
                )
                Spacer(Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PortalTab.entries.forEach { tab ->
                        val selected = tab == activeTab
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(radius))
                                .background(if (selected) palette.surfaceSelected else palette.surface)
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) palette.accents[3] else palette.dim.copy(alpha = 0.25f),
                                    shape = RoundedCornerShape(radius),
                                )
                                .clickable {
                                    activeTab = tab
                                    selectedSystem = null
                                    systemSection = null
                                }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = tab.label,
                                color = if (selected) palette.text else palette.sub,
                                fontFamily = fontFamily,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(radius))
                            .background(palette.surface)
                            .border(1.dp, palette.dim.copy(alpha = 0.35f), RoundedCornerShape(radius))
                            .clickable { tick(); showGlobalSearch = true }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("Search", color = palette.sub, fontFamily = fontFamily, fontSize = 12.sp)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(radius))
                            .background(palette.surface)
                            .border(1.dp, palette.dim.copy(alpha = 0.35f), RoundedCornerShape(radius))
                            .clickable(onClick = launchRandomGame)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("Random", color = palette.sub, fontFamily = fontFamily, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.width(12.dp))
                StatusIndicators(palette, deviceStatus, clockText, fontFamily)
            }

            // 4-color accent stripe
            Column(modifier = Modifier.fillMaxWidth()) {
                palette.accents.forEach { color ->
                    Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(color.copy(alpha = 0.85f)))
                }
            }

            // Content
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp)
            ) {
                when (activeTab) {
                    PortalTab.RECENT -> RecentTab(
                        palette = palette,
                        fontFamily = fontFamily,
                        gamesBySystem = gamesBySystem,
                        coverPaths = coverPaths,
                        favorites = favorites,
                        recentKeys = recentKeys,
                        playCounts = playCounts,
                        onLaunchGame = { spec, game -> tick(); onLaunchGame(spec, game) },
                    )

                    PortalTab.GAMES -> GamesTab(
                        palette = palette,
                        fontFamily = fontFamily,
                        gameGridView = gameGridView,
                        onToggleGameView = onToggleGameView,
                        gamesBySystem = gamesBySystem,
                        coverPaths = coverPaths,
                        favorites = favorites,
                        hiddenSystems = hiddenSystems,
                        autoHideEmpty = autoHideEmpty,
                        installedStandaloneIds = installedStandaloneIds,
                        selectedSystem = selectedSystem,
                        onSelectSystem = { selectedSystem = it },
                        onToggleHideSystem = onToggleHideSystem,
                        onOpenSystemApp = onOpenSystemApp,
                        onToggleFavorite = onToggleFavorite,
                        onLaunchGame = onLaunchGame,
                    )

                    PortalTab.APPS -> AppsTab(
                        palette = palette,
                        fontFamily = fontFamily,
                        installedApps = installedApps,
                        onLaunchApp = onLaunchApp,
                    )

                    PortalTab.SYSTEM -> SystemTab(
                        palette = palette,
                        fontFamily = fontFamily,
                        section = systemSection,
                        onOpenSection = { systemSection = it },
                        iconPacks = iconPacks,
                        activeIconPackPkg = activeIconPackPkg,
                        emulatorOverrides = emulatorOverrides,
                        availableEmulators = availableEmulators,
                        bgmEnabled = bgmEnabled,
                        bgmStyle = bgmStyle,
                        bgmVolume = bgmVolume,
                        launchJingle = launchJingle,
                        romRootLabel = romRootLabel,
                        storageRootsCount = storageRootsCount,
                        deviceWideScan = deviceWideScan,
                        allFilesGranted = allFilesGranted,
                        scanning = scanning,
                        scraping = scraping,
                        scrapeStatus = scrapeStatus,
                        coverCount = coverPaths.size,
                        totalGames = gamesBySystem.values.sumOf { it.size },
                        totalSystems = gamesBySystem.size,
                        gameGridView = gameGridView,
                        onToggleGameView = onToggleGameView,
                        hiddenSystems = hiddenSystems,
                        autoHideEmpty = autoHideEmpty,
                        onToggleAutoHideEmpty = onToggleAutoHideEmpty,
                        onToggleHideSystem = onToggleHideSystem,
                        onSelectTheme = onSelectTheme,
                        onSelectIconPack = onSelectIconPack,
                        onCycleEmulator = onCycleEmulator,
                        onToggleBgm = onToggleBgm,
                        onCycleBgmStyle = onCycleBgmStyle,
                        onCycleBgmVolume = onCycleBgmVolume,
                        onNextBgmTrack = onNextBgmTrack,
                        onToggleLaunchJingle = onToggleLaunchJingle,
                        hapticsEnabled = hapticsEnabled,
                        onToggleHaptics = onToggleHaptics,
                        collections = collections,
                        raUsername = raUsername,
                        raApiKey = raApiKey,
                        raSummary = raSummary,
                        raStatus = raStatus,
                        onSaveRaCredentials = onSaveRaCredentials,
                        onRefreshRa = onRefreshRa,
                        onCreateCollection = onCreateCollection,
                        onDeleteCollection = onDeleteCollection,
                        onPickRomFolder = onPickRomFolder,
                        onToggleDeviceWideScan = onToggleDeviceWideScan,
                        onRescanRoms = onRescanRoms,
                        onScrapeCovers = onScrapeCovers,
                    )
                }
            }

            // Bottom button hints
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface.copy(alpha = 0.92f))
                    .padding(horizontal = 24.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("L1/R1: Tab", color = palette.dim, fontFamily = fontFamily, fontSize = 12.sp)
                Text("A: Open / Launch", color = palette.dim, fontFamily = fontFamily, fontSize = 12.sp)
                if (activeTab == PortalTab.GAMES) {
                    Text(if (selectedSystem != null) "X: Favorite" else "X: Hide system", color = palette.dim, fontFamily = fontFamily, fontSize = 12.sp)
                }
                if (activeTab == PortalTab.GAMES && selectedSystem != null) {
                    Text("Y: Sort", color = palette.dim, fontFamily = fontFamily, fontSize = 12.sp)
                }
                Text("SELECT: Search", color = palette.dim, fontFamily = fontFamily, fontSize = 12.sp)
                Text("R2: Random", color = palette.dim, fontFamily = fontFamily, fontSize = 12.sp)
                Text("B: Back", color = palette.dim, fontFamily = fontFamily, fontSize = 12.sp)
                Spacer(Modifier.weight(1f))
                if (!statusMessage.isNullOrBlank()) {
                    Text(
                        statusMessage,
                        color = palette.accents[2],
                        fontFamily = fontFamily,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // iiSU-style Global Search Overlay (ROMs + Apps)
        if (showGlobalSearch) {
            GlobalSearchOverlay(
                palette = palette,
                fontFamily = fontFamily,
                gamesBySystem = gamesBySystem,
                installedApps = installedApps,
                coverPaths = coverPaths,
                onDismiss = { showGlobalSearch = false },
                onPickGame = { spec, game ->
                    tick()
                    showGlobalSearch = false
                    detailGame = spec to game
                },
                onPickApp = { app ->
                    tick()
                    showGlobalSearch = false
                    onLaunchApp(app)
                },
            )
        }

        // Beacon/iiSU-style Game Detail Quick-Sheet
        detailGame?.let { (spec, game) ->
            val isFav = game.key in favorites
            val plays = playCounts[game.key] ?: 0
            GameDetailOverlay(
                palette = palette,
                fontFamily = fontFamily,
                spec = spec,
                game = game,
                coverPath = coverPaths[game.key],
                isFavorite = isFav,
                playCount = plays,
                collections = collections,
                onToggleCollection = { colName ->
                    tick()
                    onToggleGameInCollection(colName, game)
                },
                onLaunch = {
                    tick()
                    detailGame = null
                    onLaunchGame(spec, game)
                },
                onToggleFavorite = {
                    tick()
                    onToggleFavorite(game)
                },
                onDismiss = { detailGame = null },
            )
        }
    }
}

@Composable
private fun StatusIndicators(
    palette: PortalThemePalette,
    status: DeviceStatus,
    clockText: String,
    fontFamily: FontFamily,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(clockText, color = palette.text, fontFamily = fontFamily, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        if (status.wifiBars >= 0) {
            Canvas(modifier = Modifier.size(width = 22.dp, height = 16.dp)) {
                val bw = 3.5.dp.toPx()
                val gap = 2.dp.toPx()
                for (i in 0 until 4) {
                    val h = (4f + i * 3.5f).dp.toPx()
                    val on = i < status.wifiBars
                    drawRect(
                        color = if (on) palette.text else palette.dim.copy(alpha = 0.4f),
                        topLeft = Offset(i * (bw + gap), size.height - h),
                        size = Size(bw, h),
                    )
                }
                if (status.wifiBars == 0) {
                    drawLine(palette.accents[0], Offset(2f, 2f), Offset(size.width - 2f, size.height - 2f), strokeWidth = 2.dp.toPx())
                    drawLine(palette.accents[0], Offset(size.width - 2f, 2f), Offset(2f, size.height - 2f), strokeWidth = 2.dp.toPx())
                }
            }
        }
        val good = Color(0xFF66D980)
        val batColor = when {
            status.batteryPercent <= 20 -> palette.accents[0]
            status.charging -> good
            else -> palette.text
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(
                modifier = Modifier
                    .size(width = 28.dp, height = 13.dp)
                    .border(1.5.dp, palette.text, RoundedCornerShape(if (palette.pixel) 0.dp else 2.dp))
                    .padding(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth((status.batteryPercent.coerceIn(0, 100)) / 100f)
                        .background(batColor)
                )
            }
            Text("${status.batteryPercent}%", color = if (status.charging) good else palette.text, fontFamily = fontFamily, fontSize = 13.sp)
        }
    }
}

@Composable
private fun RecentTab(
    palette: PortalThemePalette,
    fontFamily: FontFamily,
    gamesBySystem: Map<String, List<RetroGame>>,
    coverPaths: Map<String, String>,
    favorites: Set<String>,
    recentKeys: List<String>,
    playCounts: Map<String, Int>,
    onLaunchGame: (RetroSystemSpec, RetroGame) -> Unit,
) {
    val index = remember(gamesBySystem) {
        gamesBySystem.entries.flatMap { (sysId, list) ->
            val spec = RetroSystems.all.first { it.id == sysId }
            list.map { it.key to (spec to it) }
        }.toMap()
    }
    val ordered = remember(index, favorites, recentKeys) {
        val list = mutableListOf<Pair<RetroSystemSpec, RetroGame>>()
        recentKeys.forEach { k -> index[k]?.let { list.add(it) } }
        favorites.forEach { k -> index[k]?.let { pair -> if (list.none { it.second.key == k }) list.add(pair) } }
        if (list.isEmpty()) index.values.take(12).toList() else list
    }

    if (ordered.isEmpty()) {
        EmptyHint(palette, fontFamily, "Open System → Library & Storage to scan your ROMs.")
    } else {
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(ordered) { (spec, game) ->
                val isFav = game.key in favorites
                val plays = playCounts[game.key] ?: 0
                val sub = if (plays > 0) "${spec.name} • Played ${plays}x" else spec.name
                RetroCard(
                    palette = palette,
                    fontFamily = fontFamily,
                    accent = palette.accents[spec.accentIndex % palette.accents.size],
                    title = if (isFav) "★ ${game.title}" else game.title,
                    subtitle = sub,
                    coverPath = coverPaths[game.key],
                    onClick = { onLaunchGame(spec, game) },
                )
            }
        }
    }
}

@Composable
private fun GamesTab(
    palette: PortalThemePalette,
    fontFamily: FontFamily,
    gameGridView: Boolean,
    onToggleGameView: () -> Unit,
    gamesBySystem: Map<String, List<RetroGame>>,
    coverPaths: Map<String, String>,
    favorites: Set<String>,
    hiddenSystems: Set<String>,
    autoHideEmpty: Boolean,
    installedStandaloneIds: Set<String>,
    selectedSystem: RetroSystemSpec?,
    onSelectSystem: (RetroSystemSpec) -> Unit,
    onToggleHideSystem: (String) -> Unit,
    onOpenSystemApp: (RetroSystemSpec) -> Unit,
    onToggleFavorite: (RetroGame) -> Unit,
    onLaunchGame: (RetroSystemSpec, RetroGame) -> Unit,
) {
    var query by remember(selectedSystem) { mutableStateOf("") }
    var sortMode by remember(selectedSystem) { mutableStateOf(GameSort.AZ) }

    val visibleSystems = remember(gamesBySystem, hiddenSystems, autoHideEmpty, installedStandaloneIds) {
        RetroSystems.all.filter { spec ->
            if (spec.id in hiddenSystems) return@filter false
            if (!autoHideEmpty) return@filter true
            val hasGames = (gamesBySystem[spec.id]?.size ?: 0) > 0
            val appReady = spec.showWhenAppInstalled && spec.id in installedStandaloneIds
            hasGames || appReady
        }
    }

    if (selectedSystem == null) {
        if (visibleSystems.isEmpty()) {
            EmptyHint(palette, fontFamily, "No games found yet. Open System → Library & Storage to scan (or disable Auto-Hide).")
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(visibleSystems, key = { it.id }) { spec ->
                    val count = gamesBySystem[spec.id]?.size ?: 0
                    val sub = when {
                        count > 0 -> "${spec.name} • $count"
                        spec.showWhenAppInstalled && spec.id in installedStandaloneIds -> "${spec.name} • App ready"
                        else -> "${spec.name} • 0"
                    }
                    RetroCard(
                        palette = palette,
                        fontFamily = fontFamily,
                        accent = palette.accents[spec.accentIndex % palette.accents.size],
                        title = spec.shortName,
                        subtitle = sub,
                        onKeyEvent = { ev ->
                            if (ev.type == KeyEventType.KeyDown && ev.key == Key.ButtonX) {
                                onToggleHideSystem(spec.id)
                                true
                            } else false
                        },
                        onClick = {
                            if (count == 0 && spec.showWhenAppInstalled && spec.id in installedStandaloneIds) {
                                onOpenSystemApp(spec)
                            } else {
                                onSelectSystem(spec)
                            }
                        },
                    )
                }
            }
        }
    } else {
        val raw = gamesBySystem[selectedSystem.id].orEmpty()
        val filtered = remember(raw, query, sortMode, favorites) {
            val q = query.trim().lowercase()
            val base = if (q.isEmpty()) raw else raw.filter { it.title.lowercase().contains(q) || it.fileName.lowercase().contains(q) }
            when (sortMode) {
                GameSort.AZ -> base.sortedBy { it.title.lowercase() }
                GameSort.ZA -> base.sortedByDescending { it.title.lowercase() }
                GameSort.FAV -> base.sortedWith(compareByDescending<RetroGame> { it.key in favorites }.thenBy { it.title.lowercase() })
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .onPreviewKeyEvent { ev ->
                    if (ev.type == KeyEventType.KeyDown && ev.key == Key.ButtonY) {
                        val all = GameSort.entries
                        sortMode = all[(sortMode.ordinal + 1) % all.size]
                        true
                    } else false
                }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "${selectedSystem.name} (${filtered.size})",
                    color = palette.text,
                    fontFamily = fontFamily,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.weight(1f))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text("Search...", color = palette.dim, fontFamily = fontFamily, fontSize = 12.sp) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = palette.text,
                        unfocusedTextColor = palette.text,
                        focusedBorderColor = palette.accents[3],
                        unfocusedBorderColor = palette.dim.copy(alpha = 0.4f),
                        focusedContainerColor = palette.surface,
                        unfocusedContainerColor = palette.surface,
                    ),
                    modifier = Modifier.width(220.dp).height(48.dp),
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(palette.radiusDp.dp))
                        .background(palette.surfaceSelected)
                        .border(1.dp, palette.accents[3], RoundedCornerShape(palette.radiusDp.dp))
                        .clickable {
                            val all = GameSort.entries
                            sortMode = all[(sortMode.ordinal + 1) % all.size]
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text("Sort: ${sortMode.label}", color = palette.text, fontFamily = fontFamily, fontSize = 12.sp)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(palette.radiusDp.dp))
                        .background(palette.surface)
                        .border(1.dp, palette.dim.copy(alpha = 0.5f), RoundedCornerShape(palette.radiusDp.dp))
                        .clickable(onClick = onToggleGameView)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(if (gameGridView) "View: Tiles" else "View: List", color = palette.text, fontFamily = fontFamily, fontSize = 12.sp)
                }
            }

            if (filtered.isEmpty()) {
                EmptyHint(
                    palette,
                    fontFamily,
                    "No ROMs found in ${selectedSystem.folders.joinToString(" / ")} (including sub-folders).",
                )
            } else if (gameGridView) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    itemsIndexed(filtered, key = { idx, g -> "${g.key}#$idx" }) { _, game ->
                        val isFav = game.key in favorites
                        GameTileCard(
                            palette = palette,
                            fontFamily = fontFamily,
                            accent = palette.accents[selectedSystem.accentIndex % palette.accents.size],
                            title = if (isFav) "★ ${game.title}" else game.title,
                            shortSys = selectedSystem.shortName,
                            coverPath = coverPaths[game.key],
                            onKeyEvent = { ev ->
                                if (ev.type == KeyEventType.KeyDown && ev.key == Key.ButtonX) {
                                    onToggleFavorite(game)
                                    true
                                } else false
                            },
                            onClick = { onLaunchGame(selectedSystem, game) },
                        )
                    }
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(filtered, key = { idx, g -> "${g.key}#$idx" }) { _, game ->
                        val isFav = game.key in favorites
                        RetroListRow(
                            palette = palette,
                            fontFamily = fontFamily,
                            title = if (isFav) "★ ${game.title}" else game.title,
                            subtitle = game.fileName,
                            coverPath = coverPaths[game.key],
                            onKeyEvent = { ev ->
                                if (ev.type == KeyEventType.KeyDown && ev.key == Key.ButtonX) {
                                    onToggleFavorite(game)
                                    true
                                } else false
                            },
                            onClick = { onLaunchGame(selectedSystem, game) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppsTab(
    palette: PortalThemePalette,
    fontFamily: FontFamily,
    installedApps: List<InstalledApp>,
    onLaunchApp: (InstalledApp) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(installedApps, key = { it.packageName }) { app ->
            var focused by remember { mutableStateOf(false) }
            val shape = RoundedCornerShape(palette.radiusDp.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp)
                    .clip(shape)
                    .background(if (focused) palette.surfaceSelected else palette.surface)
                    .border(
                        width = if (focused) 2.5.dp else 1.dp,
                        color = if (focused) palette.accents[3] else palette.dim.copy(alpha = 0.2f),
                        shape = shape,
                    )
                    .onFocusChanged { focused = it.isFocused }
                    .focusable()
                    .clickable { onLaunchApp(app) }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (app.icon != null) {
                    Image(
                        bitmap = app.icon.asImageBitmap(),
                        contentDescription = app.label,
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),
                    )
                }
                Text(
                    app.label,
                    color = palette.text,
                    fontFamily = fontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SystemTab(
    palette: PortalThemePalette,
    fontFamily: FontFamily,
    section: SystemSection?,
    onOpenSection: (SystemSection) -> Unit,
    iconPacks: List<IconPackInfo>,
    activeIconPackPkg: String?,
    emulatorOverrides: Map<String, String>,
    availableEmulators: Map<String, List<Pair<String, String>>>,
    bgmEnabled: Boolean,
    bgmStyle: BgmStyle,
    bgmVolume: Int,
    launchJingle: Boolean,
    romRootLabel: String?,
    storageRootsCount: Int,
    deviceWideScan: Boolean,
    allFilesGranted: Boolean,
    scanning: Boolean,
    scraping: Boolean,
    scrapeStatus: String?,
    coverCount: Int,
    totalGames: Int,
    totalSystems: Int,
    gameGridView: Boolean,
    onToggleGameView: () -> Unit,
    hiddenSystems: Set<String>,
    autoHideEmpty: Boolean,
    onToggleAutoHideEmpty: () -> Unit,
    onToggleHideSystem: (String) -> Unit,
    onSelectTheme: (PortalThemePalette) -> Unit,
    onSelectIconPack: (String?) -> Unit,
    onCycleEmulator: (RetroSystemSpec) -> Unit,
    onToggleBgm: () -> Unit,
    onCycleBgmStyle: () -> Unit,
    onCycleBgmVolume: () -> Unit,
    onNextBgmTrack: () -> Unit,
    onToggleLaunchJingle: () -> Unit,
    hapticsEnabled: Boolean,
    onToggleHaptics: () -> Unit,
    collections: Map<String, Set<String>>,
    raUsername: String,
    raApiKey: String,
    raSummary: RaUserSummary?,
    raStatus: String?,
    onSaveRaCredentials: (String, String) -> Unit,
    onRefreshRa: () -> Unit,
    onCreateCollection: (String) -> Unit,
    onDeleteCollection: (String) -> Unit,
    onPickRomFolder: () -> Unit,
    onToggleDeviceWideScan: () -> Unit,
    onRescanRoms: () -> Unit,
    onScrapeCovers: () -> Unit,
) {
    if (section == null) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(SystemSection.entries) { sec ->
                val dynamicSub = when (sec) {
                    SystemSection.LIBRARY -> "$totalGames games cached • $storageRootsCount storage(s)"
                    SystemSection.COLLECTIONS -> "${collections.size} collection(s)"
                    SystemSection.ACHIEVEMENTS -> raSummary?.let { "${it.totalPoints} pts • #${it.rank}" } ?: "Not connected"
                    SystemSection.MEDIA -> "$coverCount covers • BGM: ${if (bgmEnabled) bgmStyle.label else "Off"}"
                    SystemSection.THEMES -> "Active: ${palette.nameEn}"
                    SystemSection.ICONS -> {
                        val name = iconPacks.firstOrNull { it.packageName == activeIconPackPkg }?.label ?: "Default"
                        "$name (${iconPacks.size} pack(s) found)"
                    }
                    SystemSection.EMULATORS -> "ARMSX2 (PS2), Dolphin, Azahar, RetroArch..."
                    SystemSection.ABOUT -> "Anbernic RG477M • 4:3 • RetroPortal 0.1.0"
                }
                RetroCard(
                    palette = palette,
                    fontFamily = fontFamily,
                    accent = palette.accents[sec.accentIdx % palette.accents.size],
                    title = sec.title,
                    subtitle = dynamicSub,
                    onClick = { onOpenSection(sec) },
                )
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            section.title,
            color = palette.text,
            fontFamily = fontFamily,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        when (section) {
            SystemSection.LIBRARY -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    val sub = when {
                        deviceWideScan && allFilesGranted -> "ON • Scans internal storage + SD card recursively (3 levels)"
                        deviceWideScan -> "Permission needed • Tap/press A to grant All Files Access"
                        else -> "OFF • Tap/press A to scan internal storage & SD card (3 levels)"
                    }
                    RetroListRow(
                        palette = palette,
                        fontFamily = fontFamily,
                        title = "Device-wide ROM Scan (incl. SD Card): ${if (deviceWideScan) "ON" else "OFF"}",
                        subtitle = sub,
                        onClick = onToggleDeviceWideScan,
                    )
                }
                item {
                    RetroListRow(
                        palette = palette,
                        fontFamily = fontFamily,
                        title = "ROMs Folder (Manual / SAF)",
                        subtitle = romRootLabel ?: "Not selected — choose a specific Roms folder",
                        onClick = onPickRomFolder,
                    )
                }
                item {
                    RetroListRow(
                        palette = palette,
                        fontFamily = fontFamily,
                        title = if (scanning) "Scanning ROMs..." else "Rescan ROMs (recursive, 3 levels)",
                        subtitle = "Cached: $totalGames games across $totalSystems systems",
                        onClick = onRescanRoms,
                    )
                }
                item {
                    RetroListRow(
                        palette = palette,
                        fontFamily = fontFamily,
                        title = "Auto-Hide Empty Systems: ${if (autoHideEmpty) "ON" else "OFF"}",
                        subtitle = "Hide emulators with 0 games (EasyRPG/JoiPlay/GameNative/DroidDeck stay visible if installed)",
                        onClick = onToggleAutoHideEmpty,
                    )
                }
                items(RetroSystems.all, key = { "hide_${it.id}" }) { spec ->
                    val hidden = spec.id in hiddenSystems
                    RetroListRow(
                        palette = palette,
                        fontFamily = fontFamily,
                        title = if (hidden) "Hidden: ${spec.name}" else "Visible: ${spec.name}",
                        subtitle = "Tap / press A to ${if (hidden) "show" else "hide"} in Games tab",
                        onClick = { onToggleHideSystem(spec.id) },
                    )
                }
            }

            SystemSection.COLLECTIONS -> {
                var newName by remember { mutableStateOf("") }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it },
                            singleLine = true,
                            placeholder = { Text("New collection name...", color = palette.dim, fontFamily = fontFamily) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = palette.text,
                                unfocusedTextColor = palette.text,
                                focusedBorderColor = palette.accents[3],
                                unfocusedBorderColor = palette.dim.copy(alpha = 0.4f),
                                focusedContainerColor = palette.surface,
                                unfocusedContainerColor = palette.surface,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(palette.radiusDp.dp))
                                .background(palette.accents[3])
                                .clickable {
                                    val trimmed = newName.trim()
                                    if (trimmed.isNotEmpty()) {
                                        onCreateCollection(trimmed)
                                        newName = ""
                                    }
                                }
                                .padding(horizontal = 18.dp, vertical = 14.dp)
                        ) {
                            Text("Create", color = palette.onAccent, fontFamily = fontFamily, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (collections.isEmpty()) {
                            item {
                                Text("No collections yet. Create one above and assign games from the game detail sheet (Search or Random).", color = palette.dim, fontFamily = fontFamily, fontSize = 13.sp)
                            }
                        } else {
                            items(collections.entries.toList(), key = { "col_${it.key}" }) { (colName, keys) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(palette.radiusDp.dp))
                                        .background(palette.surface)
                                        .border(1.dp, palette.dim.copy(alpha = 0.2f), RoundedCornerShape(palette.radiusDp.dp))
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(colName, color = palette.text, fontFamily = fontFamily, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                        Text("${keys.size} game(s)", color = palette.sub, fontFamily = fontFamily, fontSize = 12.sp)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(palette.surfaceSelected)
                                            .border(1.dp, palette.accents[0].copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                            .clickable { onDeleteCollection(colName) }
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Text("Delete", color = palette.accents[0], fontFamily = fontFamily, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            SystemSection.ACHIEVEMENTS -> {
                var userDraft by remember(raUsername) { mutableStateOf(raUsername) }
                var keyDraft by remember(raApiKey) { mutableStateOf(raApiKey) }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(palette.radiusDp.dp))
                                .background(palette.surface)
                                .border(1.dp, palette.dim.copy(alpha = 0.2f), RoundedCornerShape(palette.radiusDp.dp))
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("RetroAchievements Web API", color = palette.text, fontFamily = fontFamily, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text("Enter your username and Web API Key from retroachievements.org/settings.", color = palette.sub, fontFamily = fontFamily, fontSize = 12.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = userDraft,
                                    onValueChange = { userDraft = it },
                                    singleLine = true,
                                    label = { Text("Username", color = palette.sub, fontFamily = fontFamily) },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = palette.text,
                                        unfocusedTextColor = palette.text,
                                        focusedBorderColor = palette.accents[3],
                                        unfocusedBorderColor = palette.dim.copy(alpha = 0.4f),
                                        focusedContainerColor = palette.bgTop,
                                        unfocusedContainerColor = palette.bgTop,
                                    ),
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = keyDraft,
                                    onValueChange = { keyDraft = it },
                                    singleLine = true,
                                    label = { Text("Web API Key", color = palette.sub, fontFamily = fontFamily) },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = palette.text,
                                        unfocusedTextColor = palette.text,
                                        focusedBorderColor = palette.accents[3],
                                        unfocusedBorderColor = palette.dim.copy(alpha = 0.4f),
                                        focusedContainerColor = palette.bgTop,
                                        unfocusedContainerColor = palette.bgTop,
                                    ),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(palette.accents[3])
                                        .clickable { onSaveRaCredentials(userDraft, keyDraft) }
                                        .padding(horizontal = 16.dp, vertical = 10.dp)
                                ) {
                                    Text("Save & Sync", color = palette.onAccent, fontFamily = fontFamily, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(palette.surfaceSelected)
                                        .border(1.dp, palette.dim.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                        .clickable(onClick = onRefreshRa)
                                        .padding(horizontal = 16.dp, vertical = 10.dp)
                                ) {
                                    Text("Refresh", color = palette.text, fontFamily = fontFamily, fontSize = 13.sp)
                                }
                                if (!raStatus.isNullOrBlank()) {
                                    Text(raStatus, color = palette.accents[2], fontFamily = fontFamily, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                    raSummary?.let { sum ->
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(palette.radiusDp.dp))
                                    .background(palette.surfaceSelected)
                                    .border(2.dp, palette.accents[0], RoundedCornerShape(palette.radiusDp.dp))
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(sum.username, color = palette.text, fontFamily = fontFamily, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                    Text(if (sum.rank > 0) "Rank #${sum.rank}" else "Unranked", color = palette.accents[0], fontFamily = fontFamily, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                }
                                if (sum.motto.isNotBlank()) {
                                    Text("\"${sum.motto}\"", color = palette.sub, fontFamily = fontFamily, fontSize = 13.sp)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    Text("Hardcore: ${sum.totalPoints} pts", color = palette.text, fontFamily = fontFamily, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    Text("Softcore: ${sum.totalSoftcorePoints} pts", color = palette.sub, fontFamily = fontFamily, fontSize = 14.sp)
                                    Text("Recent games: ${sum.recentlyPlayedCount}", color = palette.dim, fontFamily = fontFamily, fontSize = 14.sp)
                                }
                            }
                        }
                    }
                }
            }

            SystemSection.MEDIA -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    RetroListRow(
                        palette = palette,
                        fontFamily = fontFamily,
                        title = if (scraping) "Scraping Covers..." else "Scrape Boxart Covers (Multilingual)",
                        subtitle = scrapeStatus ?: "$coverCount covers cached • libretro-thumbnails (DE/EN/FR/ES/IT/PL)",
                        onClick = onScrapeCovers,
                    )
                }
                item {
                    RetroListRow(
                        palette = palette,
                        fontFamily = fontFamily,
                        title = "Background Music: ${if (bgmEnabled) "ON" else "OFF"}",
                        subtitle = "100 original PortalOS tracks + custom /BGM/ folder",
                        onClick = onToggleBgm,
                    )
                }
                item {
                    RetroListRow(
                        palette = palette,
                        fontFamily = fontFamily,
                        title = "Music Style: ${bgmStyle.label}",
                        subtitle = "Tap / press A to cycle (Zen, 16Bit, GB/GBC, PSX, All, Own BGM/)",
                        onClick = onCycleBgmStyle,
                    )
                }
                item {
                    RetroListRow(
                        palette = palette,
                        fontFamily = fontFamily,
                        title = "Music Volume: $bgmVolume / 10",
                        subtitle = "Tap / press A to adjust background music volume",
                        onClick = onCycleBgmVolume,
                    )
                }
                item {
                    RetroListRow(
                        palette = palette,
                        fontFamily = fontFamily,
                        title = "Next Track",
                        subtitle = "Skip to another random track in the current style",
                        onClick = onNextBgmTrack,
                    )
                }
                item {
                    RetroListRow(
                        palette = palette,
                        fontFamily = fontFamily,
                        title = "Game Launch Sound: ${if (launchJingle) "ON" else "OFF"}",
                        subtitle = "Plays PortalRetro retro_launch.wav when starting a game",
                        onClick = onToggleLaunchJingle,
                    )
                }
                item {
                    RetroListRow(
                        palette = palette,
                        fontFamily = fontFamily,
                        title = "Haptic Feedback: ${if (hapticsEnabled) "ON" else "OFF"}",
                        subtitle = "Subtle vibration feedback when navigating tabs & launching games (iiSU-style)",
                        onClick = onToggleHaptics,
                    )
                }
            }

            SystemSection.THEMES -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                RetroListRow(
                    palette = palette,
                    fontFamily = fontFamily,
                    title = "Game List Layout: ${if (gameGridView) "Tiles (Cover Grid)" else "List"}",
                    subtitle = "Tap / press A to switch between big cover tiles and classic list view",
                    onClick = onToggleGameView,
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(PortalThemes.all) { th ->
                        val active = th.id == palette.id
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(th.radiusDp.dp))
                                .background(Brush.verticalGradient(listOf(th.bgTop, th.bgBottom)))
                                .border(
                                    width = if (active) 3.dp else 1.dp,
                                    color = if (active) th.accents[3] else th.dim.copy(alpha = 0.4f),
                                    shape = RoundedCornerShape(th.radiusDp.dp),
                                )
                                .focusable()
                                .clickable { onSelectTheme(th) }
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                if (active) "✓ ${th.nameEn}" else th.nameEn,
                                color = th.text,
                                fontFamily = if (th.pixel) PixelFontFamily else FontFamily.SansSerif,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                th.accents.forEach { a ->
                                    Box(modifier = Modifier.size(width = 26.dp, height = 8.dp).background(a))
                                }
                            }
                        }
                    }
                }
            }

            SystemSection.ICONS -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    RetroListRow(
                        palette = palette,
                        fontFamily = fontFamily,
                        title = if (activeIconPackPkg == null) "✓ Default Android Icons" else "Default Android Icons",
                        subtitle = "Use each app's built-in launcher icon",
                        onClick = { onSelectIconPack(null) },
                    )
                }
                if (iconPacks.isEmpty()) {
                    item {
                        RetroListRow(
                            palette = palette,
                            fontFamily = fontFamily,
                            title = "No icon packs installed yet",
                            subtitle = "Install any ADW / Nova / Lawnchair icon pack (e.g. Whicons, Delta, Viral, CandyCons)",
                            onClick = {},
                        )
                    }
                } else {
                    items(iconPacks) { pack ->
                        val active = pack.packageName == activeIconPackPkg
                        RetroListRow(
                            palette = palette,
                            fontFamily = fontFamily,
                            title = if (active) "✓ ${pack.label}" else pack.label,
                            subtitle = pack.packageName,
                            onClick = { onSelectIconPack(pack.packageName) },
                        )
                    }
                }
            }

            SystemSection.EMULATORS -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(RetroSystems.all) { spec ->
                    val options = availableEmulators[spec.id].orEmpty()
                    val chosenPkg = emulatorOverrides[spec.id]
                    val chosenLabel = options.firstOrNull { it.first == chosenPkg }?.second
                        ?: options.firstOrNull()?.second
                        ?: "Not installed"
                    RetroListRow(
                        palette = palette,
                        fontFamily = fontFamily,
                        title = "${spec.name} → $chosenLabel",
                        subtitle = if (options.size > 1) "Tap/A to switch (${options.size} installed)" else "Installed options: ${options.size}",
                        onClick = { onCycleEmulator(spec) },
                    )
                }
            }

            SystemSection.ABOUT -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    RetroListRow(palette, fontFamily, "RetroPortal Android v0.1.0", "PortalRetro-inspired Android HOME launcher for Anbernic RG477M", onClick = {})
                }
                item {
                    RetroListRow(palette, fontFamily, "Library Cache", "$totalGames games across $totalSystems systems • $coverCount covers cached", onClick = {})
                }
                item {
                    RetroListRow(palette, fontFamily, "Storage Volumes", "$storageRootsCount detected • All Files Access: ${if (allFilesGranted) "Granted" else "Not granted"}", onClick = {})
                }
                item {
                    RetroListRow(palette, fontFamily, "PS2 Default Emulator", "ARMSX2 (come.nanodata.armsx2 / com.emulator.armsx2)", onClick = {})
                }
            }
        }
    }
}

@Composable
private fun GameTileCard(
    palette: PortalThemePalette,
    fontFamily: FontFamily,
    accent: Color,
    title: String,
    shortSys: String,
    coverPath: String? = null,
    onKeyEvent: ((KeyEvent) -> Boolean)? = null,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(palette.radiusDp.dp)
    val coverBitmap by produceState<Bitmap?>(initialValue = null, key1 = coverPath) {
        value = if (coverPath != null) {
            withContext(Dispatchers.IO) {
                runCatching { BitmapFactory.decodeFile(coverPath) }.getOrNull()
            }
        } else null
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (focused) palette.surfaceSelected else palette.surface)
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) accent else palette.dim.copy(alpha = 0.22f),
                shape = shape,
            )
            .onFocusChanged { focused = it.isFocused }
            .let { mod -> if (onKeyEvent != null) mod.onPreviewKeyEvent(onKeyEvent) else mod }
            .focusable()
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .background(palette.bgTop),
            contentAlignment = Alignment.Center,
        ) {
            if (coverBitmap != null) {
                Image(
                    bitmap = coverBitmap!!.asImageBitmap(),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    shortSys,
                    color = accent.copy(alpha = 0.65f),
                    fontFamily = fontFamily,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (focused) palette.surfaceSelected else palette.surface)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                title,
                color = palette.text,
                fontFamily = fontFamily,
                fontSize = 12.sp,
                fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RetroCard(
    palette: PortalThemePalette,
    fontFamily: FontFamily,
    accent: Color,
    title: String,
    subtitle: String,
    coverPath: String? = null,
    onKeyEvent: ((KeyEvent) -> Boolean)? = null,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(palette.radiusDp.dp)
    val coverBitmap by produceState<Bitmap?>(initialValue = null, key1 = coverPath) {
        value = if (coverPath != null) {
            withContext(Dispatchers.IO) {
                runCatching { BitmapFactory.decodeFile(coverPath) }.getOrNull()
            }
        } else null
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(104.dp)
            .clip(shape)
            .background(if (focused) palette.surfaceSelected else palette.surface)
            .border(
                width = if (focused) 2.5.dp else 1.dp,
                color = if (focused) accent else palette.dim.copy(alpha = 0.2f),
                shape = shape,
            )
            .onFocusChanged { focused = it.isFocused }
            .let { mod -> if (onKeyEvent != null) mod.onPreviewKeyEvent(onKeyEvent) else mod }
            .focusable()
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(4.dp).background(accent.copy(alpha = if (focused) 1f else 0.7f)))
        Row(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (coverBitmap != null) {
                Image(
                    bitmap = coverBitmap!!.asImageBitmap(),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(6.dp)),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.SpaceBetween) {
                Text(title, color = palette.text, fontFamily = fontFamily, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Text(subtitle, color = palette.sub, fontFamily = fontFamily, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun RetroListRow(
    palette: PortalThemePalette,
    fontFamily: FontFamily,
    title: String,
    subtitle: String,
    coverPath: String? = null,
    onKeyEvent: ((KeyEvent) -> Boolean)? = null,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(palette.radiusDp.dp)
    val coverBitmap by produceState<Bitmap?>(initialValue = null, key1 = coverPath) {
        value = if (coverPath != null) {
            withContext(Dispatchers.IO) {
                runCatching { BitmapFactory.decodeFile(coverPath) }.getOrNull()
            }
        } else null
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (focused) palette.surfaceSelected else palette.surface)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) palette.accents[3] else palette.dim.copy(alpha = 0.18f),
                shape = shape,
            )
            .onFocusChanged { focused = it.isFocused }
            .let { mod -> if (onKeyEvent != null) mod.onPreviewKeyEvent(onKeyEvent) else mod }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (coverBitmap != null) {
            Image(
                bitmap = coverBitmap!!.asImageBitmap(),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(46.dp).clip(RoundedCornerShape(6.dp)),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = palette.text, fontFamily = fontFamily, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = palette.sub, fontFamily = fontFamily, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun EmptyHint(palette: PortalThemePalette, fontFamily: FontFamily, text: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, color = palette.dim, fontFamily = fontFamily, fontSize = 15.sp)
    }
}

@Composable
private fun GlobalSearchOverlay(
    palette: PortalThemePalette,
    fontFamily: FontFamily,
    gamesBySystem: Map<String, List<RetroGame>>,
    installedApps: List<InstalledApp>,
    coverPaths: Map<String, String>,
    onDismiss: () -> Unit,
    onPickGame: (RetroSystemSpec, RetroGame) -> Unit,
    onPickApp: (InstalledApp) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val q = query.trim().lowercase()

    val gameHits = remember(q, gamesBySystem) {
        if (q.isEmpty()) emptyList()
        else gamesBySystem.entries.flatMap { (sysId, list) ->
            val spec = RetroSystems.all.firstOrNull { it.id == sysId } ?: return@flatMap emptyList()
            list.filter { it.title.lowercase().contains(q) || it.fileName.lowercase().contains(q) }
                .map { spec to it }
        }.take(24)
    }
    val appHits = remember(q, installedApps) {
        if (q.isEmpty()) emptyList()
        else installedApps.filter { it.label.lowercase().contains(q) }.take(8)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(onClick = onDismiss)
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .fillMaxHeight(0.85f)
                .clip(RoundedCornerShape(16.dp))
                .background(palette.bgTop)
                .border(2.dp, palette.accents[3], RoundedCornerShape(16.dp))
                .clickable {}
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("Global Search (Games & Apps)", color = palette.text, fontFamily = fontFamily, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("B: Close", color = palette.dim, fontFamily = fontFamily, fontSize = 12.sp, modifier = Modifier.clickable(onClick = onDismiss))
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text("Type a game or app name...", color = palette.dim, fontFamily = fontFamily) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = palette.text,
                    unfocusedTextColor = palette.text,
                    focusedBorderColor = palette.accents[3],
                    unfocusedBorderColor = palette.dim.copy(alpha = 0.4f),
                    focusedContainerColor = palette.surface,
                    unfocusedContainerColor = palette.surface,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                if (q.isEmpty()) {
                    item {
                        Text("Start typing to search across all systems and installed Android apps.", color = palette.dim, fontFamily = fontFamily, fontSize = 13.sp)
                    }
                }
                itemsIndexed(gameHits, key = { idx, pair -> "gs_${pair.second.key}#$idx" }) { _, (spec, game) ->
                    RetroListRow(
                        palette = palette,
                        fontFamily = fontFamily,
                        title = game.title,
                        subtitle = "${spec.name} • ${game.fileName}",
                        coverPath = coverPaths[game.key],
                        onClick = { onPickGame(spec, game) },
                    )
                }
                items(appHits, key = { "as_${it.packageName}" }) { app ->
                    RetroListRow(
                        palette = palette,
                        fontFamily = fontFamily,
                        title = app.label,
                        subtitle = "Android App • ${app.packageName}",
                        onClick = { onPickApp(app) },
                    )
                }
            }
        }
    }
}

@Composable
private fun GameDetailOverlay(
    palette: PortalThemePalette,
    fontFamily: FontFamily,
    spec: RetroSystemSpec,
    game: RetroGame,
    coverPath: String?,
    isFavorite: Boolean,
    playCount: Int,
    collections: Map<String, Set<String>>,
    onToggleCollection: (String) -> Unit,
    onLaunch: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDismiss: () -> Unit,
) {
    val coverBitmap by produceState<Bitmap?>(initialValue = null, key1 = coverPath) {
        value = if (coverPath != null) {
            withContext(Dispatchers.IO) { runCatching { BitmapFactory.decodeFile(coverPath) }.getOrNull() }
        } else null
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(onClick = onDismiss)
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .clip(RoundedCornerShape(18.dp))
                .background(palette.bgTop)
                .border(2.dp, palette.accents[spec.accentIndex % palette.accents.size], RoundedCornerShape(18.dp))
                .clickable {}
                .padding(22.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(160.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.surface),
                contentAlignment = Alignment.Center,
            ) {
                if (coverBitmap != null) {
                    Image(
                        bitmap = coverBitmap!!.asImageBitmap(),
                        contentDescription = game.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(spec.shortName, color = palette.accents[spec.accentIndex % palette.accents.size], fontFamily = fontFamily, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(game.title, color = palette.text, fontFamily = fontFamily, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${spec.name} • ${game.fileName}", color = palette.sub, fontFamily = fontFamily, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Played: ${playCount}x", color = palette.dim, fontFamily = fontFamily, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.accents[3])
                            .clickable(onClick = onLaunch)
                            .padding(horizontal = 20.dp, vertical = 10.dp)
                    ) {
                        Text("Play", color = palette.onAccent, fontFamily = fontFamily, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.surfaceSelected)
                            .border(1.dp, palette.dim.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                            .clickable(onClick = onToggleFavorite)
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text(if (isFavorite) "★ Unfavorite" else "☆ Favorite", color = palette.text, fontFamily = fontFamily, fontSize = 13.sp)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.surface)
                            .border(1.dp, palette.dim.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text("Close", color = palette.sub, fontFamily = fontFamily, fontSize = 13.sp)
                    }
                }
                if (collections.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text("Collections", color = palette.dim, fontFamily = fontFamily, fontSize = 11.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        collections.forEach { (colName, keys) ->
                            val inCol = game.key in keys
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (inCol) palette.accents[1] else palette.surface)
                                    .border(
                                        1.dp,
                                        if (inCol) palette.accents[1] else palette.dim.copy(alpha = 0.35f),
                                        RoundedCornerShape(8.dp),
                                    )
                                    .clickable { onToggleCollection(colName) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    if (inCol) "✓ $colName" else "+ $colName",
                                    color = if (inCol) palette.onAccent else palette.text,
                                    fontFamily = fontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = if (inCol) FontWeight.Bold else FontWeight.Normal,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun currentClock(): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
