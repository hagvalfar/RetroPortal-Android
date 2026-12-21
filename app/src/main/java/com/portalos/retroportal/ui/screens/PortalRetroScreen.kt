package com.portalos.retroportal.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.portalos.retroportal.R
import com.portalos.retroportal.data.BgmStyle
import com.portalos.retroportal.data.IconPackInfo
import com.portalos.retroportal.data.InstalledApp
import com.portalos.retroportal.data.RaUserSummary
import com.portalos.retroportal.data.RetroGame
import com.portalos.retroportal.data.RetroSystemSpec
import com.portalos.retroportal.data.RetroSystems
import com.portalos.retroportal.overlay.DeviceControls
import com.portalos.retroportal.overlay.Rg477mHardware
import com.portalos.retroportal.ui.theme.PixelFontFamily
import com.portalos.retroportal.ui.theme.PortalThemePalette
import com.portalos.retroportal.ui.theme.PortalThemes
import com.portalos.retroportal.ui.theme.ThemeCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class PortalTab(val label: String) {
    HOME("Home"),
    GAMES("Systems"),
    COLLECTIONS("Collections"),
    APPS("Apps"),
    SYSTEM("Settings"),
}

enum class SystemSection(val title: String, val badge: String, val accentIdx: Int) {
    HOME_LAYOUT("Customize Home", "LAY", 2),
    THEME_STORE("Theme Store", "STR", 1),
    APPEARANCE("Appearance", "UI", 1),
    LIBRARY("Library & Storage", "ROM", 3),
    COLLECTIONS("Collections", "COL", 2),
    ACHIEVEMENTS("RetroAchievements", "RA", 0),
    MEDIA("Covers & Audio", "SFX", 2),
    OVERLAY("Overlay & HUD", "HUD", 0),
    RGB("RGB Lighting", "RGB", 1),
    INPUT("Input & Controls", "PAD", 2),
    EMULATORS("Emulators", "EMU", 3),
    ABOUT("System Info", "INF", 0),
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
    pinnedHomeKeys: Set<String>,
    onTogglePinHome: (String) -> Unit,
    swapButtons: Boolean,
    onToggleSwapButtons: () -> Unit,
    l1r1TabSwitch: Boolean,
    onToggleL1R1TabSwitch: () -> Unit,
    showOnboarding: Boolean,
    onCompleteOnboarding: () -> Unit,
    onRelaunchOnboarding: () -> Unit,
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
    onUnhideAllSystems: () -> Unit,
    onOpenSystemApp: (RetroSystemSpec) -> Unit,
    onLaunchGame: (RetroSystemSpec, RetroGame) -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onSelectTheme: (PortalThemePalette) -> Unit,
    installedStoreThemes: Set<String>,
    onInstallStoreTheme: (String) -> Unit,
    homeLayout: String,
    homeShowHero: Boolean,
    homeShowRa: Boolean,
    homeShowRescan: Boolean,
    homeShowPinned: Boolean,
    homeShowRecent: Boolean,
    homeShowCollections: Boolean,
    homeShowSystems: Boolean,
    homeShowHints: Boolean,
    homeShowCustomizeBtn: Boolean,
    scanlinesOverride: Float,
    radiusOverride: Float,
    onCycleHomeLayout: () -> Unit,
    onToggleHomeWidget: (String) -> Unit,
    onCycleScanlines: () -> Unit,
    onCycleRadius: () -> Unit,
    onToggleGameView: () -> Unit,
    onSelectIconPack: (String?) -> Unit,
    onCycleEmulator: (RetroSystemSpec) -> Unit,
    onToggleBgm: () -> Unit,
    onCycleBgmStyle: () -> Unit,
    onCycleBgmVolume: () -> Unit,
    onNextBgmTrack: () -> Unit,
    onToggleLaunchJingle: () -> Unit,
    overlayEnabled: Boolean,
    overlayHotkey: String,
    overlayHudDefault: Boolean,
    canDrawOverlays: Boolean,
    canWriteSysSettings: Boolean,
    hasCapturePerm: Boolean,
    onToggleOverlay: () -> Unit,
    onGrantOverlayPerm: () -> Unit,
    onGrantWriteSettings: () -> Unit,
    onOpenHotkeyAccessibility: () -> Unit,
    onCycleOverlayHotkey: () -> Unit,
    onToggleOverlayHudDefault: () -> Unit,
    onRequestScreenCapture: () -> Unit,
    onTestOpenOverlay: () -> Unit,
    hasRoot: Boolean,
    rgbEnabled: Boolean,
    rgbEffect: Int,
    rgbBrightness: Int,
    onToggleRgb: () -> Unit,
    onCycleRgbEffect: () -> Unit,
    onCycleRgbBrightness: () -> Unit,
    onOpenWifiSettings: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onOpenAirplaneSettings: () -> Unit,
    onOpenAndroidSettings: () -> Unit,
    onCycleCpuMode: () -> Unit,
    onCycleFanMode: () -> Unit,
    onTakeQuickScreenshot: () -> Unit,
    onRegisterKeyHandler: ((android.view.KeyEvent) -> Boolean) -> Unit = {},
) {
    var activeTab by remember { mutableStateOf(PortalTab.HOME) }
    var selectedSystem by remember { mutableStateOf<RetroSystemSpec?>(null) }
    var showAndroidGames by remember { mutableStateOf(false) }
    var selectedCollection by remember { mutableStateOf<String?>(null) }
    var systemSection by remember { mutableStateOf<SystemSection?>(null) }
    var showGlobalSearch by remember { mutableStateOf(false) }
    var showQuickSettings by remember { mutableStateOf(false) }
    var detailGame by remember { mutableStateOf<Pair<RetroSystemSpec, RetroGame>?>(null) }
    val focusManager = LocalFocusManager.current
    // The last focused tile of the screen content (header, tabs) — overlays don't report here.
    val lastFocusedTile = remember { LastFocusedTile() }
    // Plain holder (not state): what the previous run of the focus effect saw.
    val focusMemo = remember { FocusMemo() }
    LaunchedEffect(
        activeTab,
        selectedSystem,
        systemSection,
        showAndroidGames,
        showQuickSettings,
        showGlobalSearch,
        detailGame,
        showOnboarding,
    ) {
        val overlayOpen = showQuickSettings || showGlobalSearch || detailGame != null
        val nav = listOf(activeTab, selectedSystem, systemSection, showAndroidGames)
        val navChanged = nav != focusMemo.nav
        val overlayWasOpen = focusMemo.overlayOpen
        focusMemo.nav = nav
        focusMemo.overlayOpen = overlayOpen
        if (showOnboarding) return@LaunchedEffect

        if (overlayOpen) {
            // Overlays place their own initial focus (Modifier.overlayFocusTrap). Snapshot the tile the
            // overlay was opened from now: when the overlay closes, Compose briefly moves focus to the
            // first tile on its own, which would overwrite lastFocusedTile before we restore.
            if (!overlayWasOpen) focusMemo.restoreTarget = lastFocusedTile.requester
            return@LaunchedEffect
        }
        delay(60L)
        // Closing an overlay without navigating: go back to that tile instead of the first item.
        if (overlayWasOpen && !navChanged) {
            // A tile that scrolled out of composition has a detached requester: requestFocus() throws.
            val restored = focusMemo.restoreTarget?.let { runCatching { it.requestFocus() }.isSuccess } ?: false
            if (restored) return@LaunchedEffect
        }
        focusManager.clearFocus(force = true)
        focusManager.moveFocus(FocusDirection.Next)
    }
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
    val effPalette = remember(palette, scanlinesOverride, radiusOverride) {
        palette.copy(
            scanlines = if (scanlinesOverride >= 0f) scanlinesOverride else palette.scanlines,
            radiusDp = if (radiusOverride >= 0f) radiusOverride else palette.radiusDp,
        )
    }
    val radius = effPalette.radiusDp.dp
    val pillRadius = if (effPalette.pixel) 0.dp else 999.dp

    val handleBack: () -> Unit = {
        tick()
        when {
            detailGame != null -> detailGame = null
            showQuickSettings -> showQuickSettings = false
            showGlobalSearch -> showGlobalSearch = false
            systemSection != null -> systemSection = null
            selectedSystem != null -> selectedSystem = null
            showAndroidGames -> showAndroidGames = false
            activeTab != PortalTab.HOME -> activeTab = PortalTab.HOME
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

    /** Single way to switch tabs (header tap and L1/R1): always starts the tab at its root. */
    val navigateToTab: (PortalTab) -> Unit = { tab ->
        tick()
        activeTab = tab
        selectedSystem = null
        showAndroidGames = false
        systemSection = null
        detailGame = null
        showGlobalSearch = false
        showQuickSettings = false
    }

    val backKey = if (swapButtons) Key.ButtonA else Key.ButtonB

    val keyHandlerState = rememberUpdatedState<(android.view.KeyEvent) -> Boolean> { ev ->
        when (ev.keyCode) {
            android.view.KeyEvent.KEYCODE_BUTTON_SELECT -> {
                tick()
                showQuickSettings = false
                detailGame = null
                showGlobalSearch = !showGlobalSearch
                true
            }
            android.view.KeyEvent.KEYCODE_BUTTON_START -> {
                if (!showOnboarding) {
                    tick()
                    showGlobalSearch = false
                    detailGame = null
                    showQuickSettings = !showQuickSettings
                    true
                } else false
            }
            android.view.KeyEvent.KEYCODE_BUTTON_R2 -> {
                showQuickSettings = false
                showGlobalSearch = false
                launchRandomGame()
                true
            }
            android.view.KeyEvent.KEYCODE_BUTTON_L1 -> {
                if (!showOnboarding && l1r1TabSwitch) {
                    val tabs = PortalTab.entries
                    navigateToTab(tabs[(activeTab.ordinal + tabs.size - 1) % tabs.size])
                    true
                } else false
            }
            android.view.KeyEvent.KEYCODE_BUTTON_R1 -> {
                if (!showOnboarding && l1r1TabSwitch) {
                    val tabs = PortalTab.entries
                    navigateToTab(tabs[(activeTab.ordinal + 1) % tabs.size])
                    true
                } else false
            }
            android.view.KeyEvent.KEYCODE_BUTTON_B -> {
                if (!swapButtons) {
                    handleBack()
                    true
                } else false
            }
            else -> false
        }
    }
    DisposableEffect(Unit) {
        onRegisterKeyHandler { ev -> keyHandlerState.value(ev) }
        onDispose { onRegisterKeyHandler { false } }
    }

    BackHandler(enabled = true) { handleBack() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.bgTop, palette.bgBottom)))
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                // The setup wizard handles Back/B itself (step back instead of leaving).
                if (showOnboarding) return@onPreviewKeyEvent false
                when (ev.key) {
                    Key.Back, Key.Escape, backKey -> {
                        handleBack()
                        true
                    }
                    else -> false
                }
            }
    ) {
        if (effPalette.scanlines > 0f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val lineColor = Color.Black.copy(alpha = effPalette.scanlines)
                var y = 1f
                while (y < size.height) {
                    drawRect(lineColor, topLeft = Offset(0f, y), size = Size(size.width, 1.5f))
                    y += 5f
                }
            }
        }

        CompositionLocalProvider(LocalLastFocusedTile provides lastFocusedTile) {
        Column(modifier = Modifier.fillMaxSize()) {
            // iiSU-inspired Top Pill Header sized cleanly for 4:3 handhelds (731dp wide)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(11.dp)
                            .clip(RoundedCornerShape(if (palette.pixel) 0.dp else 3.dp))
                            .background(palette.accents[3])
                    )
                    Text(
                        text = "PORTAL",
                        color = palette.text,
                        fontFamily = fontFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                Spacer(Modifier.weight(1f))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(pillRadius))
                        .background(palette.surface.copy(alpha = 0.85f))
                        .border(1.dp, palette.dim.copy(alpha = 0.22f), RoundedCornerShape(pillRadius))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    PortalTab.entries.forEach { tab ->
                        val selected = tab == activeTab
                        val shortLabel = if (tab == PortalTab.COLLECTIONS) "Lists" else tab.label
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(pillRadius))
                                .background(if (selected) palette.accents[3] else Color.Transparent)
                                .focusProperties { canFocus = false }
                                .clickable { navigateToTab(tab) }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = shortLabel,
                                color = if (selected) palette.onAccent else palette.sub,
                                fontFamily = fontFamily,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                Box(modifier = Modifier.focusProperties { canFocus = false }.clickable { tick(); showQuickSettings = true }) {
                    StatusIndicators(effPalette, deviceStatus, clockText, fontFamily)
                }
            }

            // Classic PortalRetro 4-color accent stripe
            Column(modifier = Modifier.fillMaxWidth()) {
                palette.accents.forEach { color ->
                    Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(color.copy(alpha = 0.85f)))
                }
            }

            // Main Content
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 14.dp)
            ) {
                when (activeTab) {
                    PortalTab.HOME -> HomeTab(
                        palette = effPalette,
                        fontFamily = fontFamily,
                        homeLayout = homeLayout,
                        showHero = homeShowHero,
                        showRa = homeShowRa,
                        showRescan = homeShowRescan,
                        showPinned = homeShowPinned,
                        showRecent = homeShowRecent,
                        showCollections = homeShowCollections,
                        showSystems = homeShowSystems,
                        showCustomizeBtn = homeShowCustomizeBtn,
                        gamesBySystem = gamesBySystem,
                        installedApps = installedApps,
                        coverPaths = coverPaths,
                        favorites = favorites,
                        recentKeys = recentKeys,
                        playCounts = playCounts,
                        pinnedHomeKeys = pinnedHomeKeys,
                        collections = collections,
                        raSummary = raSummary,
                        scanning = scanning,
                        onRescanRoms = { tick(); onRescanRoms() },
                        onCustomizeHome = {
                            tick()
                            activeTab = PortalTab.SYSTEM
                            systemSection = SystemSection.HOME_LAYOUT
                        },
                        onOpenGame = { spec, game -> tick(); detailGame = spec to game },
                        onLaunchApp = { app -> tick(); onLaunchApp(app) },
                        onOpenCollection = { colName ->
                            tick()
                            selectedCollection = colName
                            activeTab = PortalTab.COLLECTIONS
                        },
                        onOpenSystems = { tick(); activeTab = PortalTab.GAMES },
                        onOpenAchievements = {
                            tick()
                            activeTab = PortalTab.SYSTEM
                            systemSection = SystemSection.ACHIEVEMENTS
                        },
                    )

                    PortalTab.GAMES -> GamesTab(
                        palette = effPalette,  // includes the user's radius/scanline overrides
                        fontFamily = fontFamily,
                        gameGridView = gameGridView,
                        onToggleGameView = onToggleGameView,
                        gamesBySystem = gamesBySystem,
                        installedApps = installedApps,
                        pinnedHomeKeys = pinnedHomeKeys,
                        showAndroidGames = showAndroidGames,
                        onShowAndroidGames = { tick(); showAndroidGames = it },
                        onLaunchApp = { app -> tick(); onLaunchApp(app) },
                        onTogglePinApp = { app -> tick(); onTogglePinHome("app:${app.packageName}") },
                        coverPaths = coverPaths,
                        favorites = favorites,
                        hiddenSystems = hiddenSystems,
                        autoHideEmpty = autoHideEmpty,
                        installedStandaloneIds = installedStandaloneIds,
                        selectedSystem = selectedSystem,
                        onSelectSystem = { tick(); selectedSystem = it },
                        onToggleHideSystem = { tick(); onToggleHideSystem(it) },
                        onUnhideAllSystems = { tick(); onUnhideAllSystems() },
                        onOpenSystemApp = { tick(); onOpenSystemApp(it) },
                        onToggleFavorite = { tick(); onToggleFavorite(it) },
                        onOpenGame = { spec, game -> tick(); detailGame = spec to game },
                    )

                    PortalTab.COLLECTIONS -> CollectionsTab(
                        palette = effPalette,  // includes the user's radius/scanline overrides
                        fontFamily = fontFamily,
                        gameGridView = gameGridView,
                        gamesBySystem = gamesBySystem,
                        coverPaths = coverPaths,
                        favorites = favorites,
                        collections = collections,
                        selectedCollection = selectedCollection,
                        onSelectCollection = { tick(); selectedCollection = it },
                        onManageCollections = {
                            tick()
                            activeTab = PortalTab.SYSTEM
                            systemSection = SystemSection.COLLECTIONS
                        },
                        onToggleFavorite = { tick(); onToggleFavorite(it) },
                        onOpenGame = { spec, game -> tick(); detailGame = spec to game },
                    )

                    PortalTab.APPS -> AppsTab(
                        palette = effPalette,  // includes the user's radius/scanline overrides
                        fontFamily = fontFamily,
                        installedApps = installedApps,
                        pinnedHomeKeys = pinnedHomeKeys,
                        onTogglePinApp = { app ->
                            tick()
                            onTogglePinHome("app:${app.packageName}")
                        },
                        onLaunchApp = { app -> tick(); onLaunchApp(app) },
                    )

                    PortalTab.SYSTEM -> SystemTab(
                        palette = effPalette,  // includes the user's radius/scanline overrides
                        fontFamily = fontFamily,
                        section = systemSection,
                        onOpenSection = { tick(); systemSection = it },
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
                        onUnhideAllSystems = onUnhideAllSystems,
                        onSelectTheme = onSelectTheme,
                        installedStoreThemes = installedStoreThemes,
                        onInstallStoreTheme = onInstallStoreTheme,
                        homeLayout = homeLayout,
                        homeShowHero = homeShowHero,
                        homeShowRa = homeShowRa,
                        homeShowRescan = homeShowRescan,
                        homeShowPinned = homeShowPinned,
                        homeShowRecent = homeShowRecent,
                        homeShowCollections = homeShowCollections,
                        homeShowSystems = homeShowSystems,
                        homeShowHints = homeShowHints,
                        homeShowCustomizeBtn = homeShowCustomizeBtn,
                        scanlinesOverride = scanlinesOverride,
                        radiusOverride = radiusOverride,
                        onCycleHomeLayout = onCycleHomeLayout,
                        onToggleHomeWidget = onToggleHomeWidget,
                        onCycleScanlines = onCycleScanlines,
                        onCycleRadius = onCycleRadius,
                        onSelectIconPack = onSelectIconPack,
                        onCycleEmulator = onCycleEmulator,
                        onToggleBgm = onToggleBgm,
                        onCycleBgmStyle = onCycleBgmStyle,
                        onCycleBgmVolume = onCycleBgmVolume,
                        onNextBgmTrack = onNextBgmTrack,
                        onToggleLaunchJingle = onToggleLaunchJingle,
                        overlayEnabled = overlayEnabled,
                        overlayHotkey = overlayHotkey,
                        overlayHudDefault = overlayHudDefault,
                        canDrawOverlays = canDrawOverlays,
                        canWriteSysSettings = canWriteSysSettings,
                        hasCapturePerm = hasCapturePerm,
                        onToggleOverlay = onToggleOverlay,
                        onGrantOverlayPerm = onGrantOverlayPerm,
                        onGrantWriteSettings = onGrantWriteSettings,
                        onOpenHotkeyAccessibility = onOpenHotkeyAccessibility,
                        onCycleOverlayHotkey = onCycleOverlayHotkey,
                        onToggleOverlayHudDefault = onToggleOverlayHudDefault,
                        onRequestScreenCapture = onRequestScreenCapture,
                        onTestOpenOverlay = onTestOpenOverlay,
                        hasRoot = hasRoot,
                        rgbEnabled = rgbEnabled,
                        rgbEffect = rgbEffect,
                        rgbBrightness = rgbBrightness,
                        onToggleRgb = onToggleRgb,
                        onCycleRgbEffect = onCycleRgbEffect,
                        onCycleRgbBrightness = onCycleRgbBrightness,
                        hapticsEnabled = hapticsEnabled,
                        onToggleHaptics = onToggleHaptics,
                        swapButtons = swapButtons,
                        onToggleSwapButtons = onToggleSwapButtons,
                        l1r1TabSwitch = l1r1TabSwitch,
                        onToggleL1R1TabSwitch = onToggleL1R1TabSwitch,
                        onRelaunchOnboarding = onRelaunchOnboarding,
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

            // Bottom Controller Hint Bar (hideable via Customize Home)
            if (homeShowHints) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(effPalette.surface.copy(alpha = 0.94f))
                    .border(1.dp, effPalette.dim.copy(alpha = 0.14f), RoundedCornerShape(0.dp))
                    .padding(horizontal = 22.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val okBtn = if (swapButtons) "B" else "A"
                val backBtn = if (swapButtons) "A" else "B"
                val xBtn = if (swapButtons) "Y" else "X"
                val yBtn = if (swapButtons) "X" else "Y"
                if (l1r1TabSwitch) {
                    HintPill(effPalette, fontFamily, "L1/R1", "Tab")
                }
                HintPill(effPalette, fontFamily, okBtn, "Open")
                if (activeTab == PortalTab.GAMES) {
                    HintPill(effPalette, fontFamily, xBtn, if (selectedSystem != null) "Fav" else "Hide")
                } else if (activeTab == PortalTab.APPS) {
                    HintPill(effPalette, fontFamily, xBtn, "Pin Home")
                }
                if (activeTab == PortalTab.GAMES && selectedSystem != null) {
                    HintPill(effPalette, fontFamily, yBtn, "Sort")
                }
                HintPill(effPalette, fontFamily, "SELECT", "Search", onClick = { tick(); showGlobalSearch = true })
                HintPill(effPalette, fontFamily, "START", "Quick", onClick = { tick(); showQuickSettings = true })
                HintPill(effPalette, fontFamily, "R2", "Random", onClick = launchRandomGame)
                HintPill(effPalette, fontFamily, backBtn, "Back")
                Spacer(Modifier.weight(1f))
                if (!statusMessage.isNullOrBlank()) {
                    Text(
                        statusMessage,
                        color = effPalette.accents[2],
                        fontFamily = fontFamily,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            }
        }
        } // CompositionLocalProvider(LocalLastFocusedTile)

        // Theme-adaptive Quick Settings Control Center (START or tap Status Pill)
        if (showQuickSettings) {
            QuickSettingsOverlay(
                palette = effPalette,
                fontFamily = fontFamily,
                hasRoot = hasRoot,
                rgbEnabled = rgbEnabled,
                rgbEffect = rgbEffect,
                hapticsEnabled = hapticsEnabled,
                bgmEnabled = bgmEnabled,
                bgmStyle = bgmStyle,
                overlayEnabled = overlayEnabled,
                onToggleRgb = { tick(); onToggleRgb() },
                onCycleRgbEffect = { tick(); onCycleRgbEffect() },
                onToggleHaptics = { tick(); onToggleHaptics() },
                onToggleBgm = { tick(); onToggleBgm() },
                onNextBgmTrack = { tick(); onNextBgmTrack() },
                onOpenWifi = { showQuickSettings = false; onOpenWifiSettings() },
                onOpenBluetooth = { showQuickSettings = false; onOpenBluetoothSettings() },
                onOpenAirplane = { showQuickSettings = false; onOpenAirplaneSettings() },
                onOpenSettings = { showQuickSettings = false; onOpenAndroidSettings() },
                onCycleCpu = { tick(); onCycleCpuMode() },
                onCycleFan = { tick(); onCycleFanMode() },
                onRescanRoms = { tick(); onRescanRoms() },
                onOpenThemeStore = {
                    tick()
                    showQuickSettings = false
                    activeTab = PortalTab.SYSTEM
                    systemSection = SystemSection.THEME_STORE
                },
                onOpenOverlay = {
                    tick()
                    showQuickSettings = false
                    onTestOpenOverlay()
                },
                onTakeScreenshot = {
                    tick()
                    showQuickSettings = false
                    onTakeQuickScreenshot()
                },
                onDismiss = { showQuickSettings = false },
            )
        }

        // Global Search Overlay (SELECT)
        if (showGlobalSearch) {
            GlobalSearchOverlay(
                palette = effPalette,  // includes the user's radius/scanline overrides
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

        // iiSU-style Game Detail Quick-Sheet
        detailGame?.let { (spec, game) ->
            val isFav = game.key in favorites
            val isPinned = game.key in pinnedHomeKeys
            val plays = playCounts[game.key] ?: 0
            GameDetailOverlay(
                palette = effPalette,  // includes the user's radius/scanline overrides
                fontFamily = fontFamily,
                spec = spec,
                game = game,
                coverPath = coverPaths[game.key],
                isFavorite = isFav,
                isPinnedHome = isPinned,
                playCount = plays,
                collections = collections,
                onTogglePinHome = {
                    tick()
                    onTogglePinHome(game.key)
                },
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

        // First-launch / Relaunchable Setup Wizard (iiSU-inspired, PortalRetro aesthetic)
        if (showOnboarding) {
            SetupWizardOverlay(
                palette = effPalette,  // includes the user's radius/scanline overrides
                fontFamily = fontFamily,
                gameGridView = gameGridView,
                swapButtons = swapButtons,
                deviceWideScan = deviceWideScan,
                allFilesGranted = allFilesGranted,
                romRootLabel = romRootLabel,
                scanning = scanning,
                totalGames = gamesBySystem.values.sumOf { it.size },
                totalSystems = gamesBySystem.size,
                installedApps = installedApps,
                pinnedHomeKeys = pinnedHomeKeys,
                raUsername = raUsername,
                raApiKey = raApiKey,
                raSummary = raSummary,
                raStatus = raStatus,
                onSelectTheme = onSelectTheme,
                onToggleGameView = onToggleGameView,
                onToggleSwapButtons = onToggleSwapButtons,
                onToggleDeviceWideScan = onToggleDeviceWideScan,
                onPickRomFolder = onPickRomFolder,
                onRescanRoms = onRescanRoms,
                onTogglePinApp = { app -> tick(); onTogglePinHome("app:${app.packageName}") },
                onSaveRaCredentials = onSaveRaCredentials,
                onFinish = { tick(); onCompleteOnboarding() },
            )
        }
    }
}

@Composable
private fun HeaderPill(
    palette: PortalThemePalette,
    fontFamily: FontFamily,
    pillRadius: androidx.compose.ui.unit.Dp,
    label: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(pillRadius))
            .background(palette.surface)
            .border(1.dp, palette.dim.copy(alpha = 0.35f), RoundedCornerShape(pillRadius))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp)
    ) {
        Text(label, color = palette.sub, fontFamily = fontFamily, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun HintPill(
    palette: PortalThemePalette,
    fontFamily: FontFamily,
    keyLabel: String,
    action: String,
    onClick: (() -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = if (onClick != null) Modifier.focusProperties { canFocus = false }.clickable(onClick = onClick) else Modifier,
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(if (palette.pixel) 0.dp else 5.dp))
                .background(palette.surfaceSelected)
                .border(1.dp, palette.dim.copy(alpha = 0.35f), RoundedCornerShape(if (palette.pixel) 0.dp else 5.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(keyLabel, color = palette.text, fontFamily = fontFamily, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        Text(action, color = palette.dim, fontFamily = fontFamily, fontSize = 11.sp)
    }
}

@Composable
private fun StatusIndicators(
    palette: PortalThemePalette,
    status: DeviceStatus,
    clockText: String,
    fontFamily: FontFamily,
) {
    val pillRadius = if (palette.pixel) 0.dp else 999.dp
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(pillRadius))
            .background(palette.surface.copy(alpha = 0.9f))
            .border(1.dp, palette.dim.copy(alpha = 0.25f), RoundedCornerShape(pillRadius))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            clockText,
            color = palette.text,
            fontFamily = fontFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
        )
        if (status.wifiBars >= 0) {
            Canvas(modifier = Modifier.size(width = 18.dp, height = 13.dp)) {
                val bw = 3.dp.toPx()
                val gap = 1.6.dp.toPx()
                for (i in 0 until 4) {
                    val h = (3.5f + i * 2.9f).dp.toPx()
                    val on = i < status.wifiBars
                    drawRect(
                        color = if (on) palette.text else palette.dim.copy(alpha = 0.4f),
                        topLeft = Offset(i * (bw + gap), size.height - h),
                        size = Size(bw, h),
                    )
                }
                if (status.wifiBars == 0) {
                    drawLine(palette.accents[0], Offset(1f, 1f), Offset(size.width - 1f, size.height - 1f), strokeWidth = 1.8.dp.toPx())
                    drawLine(palette.accents[0], Offset(size.width - 1f, 1f), Offset(1f, size.height - 1f), strokeWidth = 1.8.dp.toPx())
                }
            }
        }
        val good = Color(0xFF66D980)
        val batColor = when {
            status.batteryPercent <= 20 -> palette.accents[0]
            status.charging -> good
            else -> palette.text
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(width = 24.dp, height = 12.dp)
                        .border(1.5.dp, palette.text, RoundedCornerShape(if (palette.pixel) 0.dp else 3.dp))
                        .padding(2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth((status.batteryPercent.coerceIn(0, 100)) / 100f)
                            .background(batColor)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(width = 2.5.dp, height = 6.dp)
                        .background(palette.text)
                )
            }
            Text(
                "${status.batteryPercent}%",
                color = if (status.charging) good else palette.text,
                fontFamily = fontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun HomeTab(
    palette: PortalThemePalette,
    fontFamily: FontFamily,
    homeLayout: String,
    showHero: Boolean,
    showRa: Boolean,
    showRescan: Boolean,
    showPinned: Boolean,
    showRecent: Boolean,
    showCollections: Boolean,
    showSystems: Boolean,
    showCustomizeBtn: Boolean,
    gamesBySystem: Map<String, List<RetroGame>>,
    installedApps: List<InstalledApp>,
    coverPaths: Map<String, String>,
    favorites: Set<String>,
    recentKeys: List<String>,
    playCounts: Map<String, Int>,
    pinnedHomeKeys: Set<String>,
    collections: Map<String, Set<String>>,
    raSummary: RaUserSummary?,
    scanning: Boolean,
    onRescanRoms: () -> Unit,
    onCustomizeHome: () -> Unit,
    onOpenGame: (RetroSystemSpec, RetroGame) -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onOpenCollection: (String) -> Unit,
    onOpenSystems: () -> Unit,
    onOpenAchievements: () -> Unit,
) {
    val gameIndex = remember(gamesBySystem) {
        gamesBySystem.entries.flatMap { (sysId, list) ->
            val spec = RetroSystems.all.firstOrNull { it.id == sysId } ?: return@flatMap emptyList()
            list.map { it.key to (spec to it) }
        }.toMap()
    }
    val appIndex = remember(installedApps) { installedApps.associateBy { "app:${it.packageName}" } }
    val totalGames = remember(gamesBySystem) { gamesBySystem.values.sumOf { it.size } }

    val pinnedGames = remember(pinnedHomeKeys, gameIndex) {
        pinnedHomeKeys.mapNotNull { gameIndex[it] }
    }
    val pinnedApps = remember(pinnedHomeKeys, appIndex) {
        pinnedHomeKeys.mapNotNull { appIndex[it] }
    }

    val continuePlaying = remember(gameIndex, favorites, recentKeys) {
        val list = mutableListOf<Pair<RetroSystemSpec, RetroGame>>()
        recentKeys.forEach { k -> gameIndex[k]?.let { list.add(it) } }
        favorites.forEach { k -> gameIndex[k]?.let { pair -> if (list.none { it.second.key == k }) list.add(pair) } }
        if (list.isEmpty()) gameIndex.values.take(10).toList() else list.take(12)
    }

    val shape = RoundedCornerShape(palette.radiusDp.dp)

    if (homeLayout == "grid") {
        // JukaHub-inspired Compact Grid home layout
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (showPinned) {
                items(pinnedApps, key = { "hg_a_${it.packageName}" }) { app ->
                    AppTileCard(palette, fontFamily, app, isPinned = true, onClick = { onLaunchApp(app) })
                }
            }
            items(continuePlaying.take(12), key = { pair -> "hg_g_${pair.second.key}" }) { (spec, game) ->
                val isFav = game.key in favorites
                GameTileCard(
                    palette = palette,
                    fontFamily = fontFamily,
                    accent = palette.accents[spec.accentIndex % palette.accents.size],
                    title = if (isFav) "★ ${game.title}" else game.title,
                    shortSys = spec.shortName,
                    coverPath = coverPaths[game.key],
                    onClick = { onOpenGame(spec, game) },
                )
            }
            item(key = "hg_customize") {
                SystemTileCard(
                    palette = palette,
                    fontFamily = fontFamily,
                    accent = palette.accents[2],
                    shortName = "EDIT",
                    fullName = "Customize Home",
                    subtitle = "Layout & widgets",
                    onClick = onCustomizeHome,
                )
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (homeLayout == "hero" && continuePlaying.isNotEmpty()) {
            val (featSpec, featGame) = continuePlaying.first()
            item {
                var featFocused by remember { mutableStateOf(false) }
                val featScale by animateFloatAsState(if (featFocused) 1.02f else 1f, tween(100), label = "featScale")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .graphicsLayer { scaleX = featScale; scaleY = featScale }
                        .clip(shape)
                        .background(Brush.horizontalGradient(listOf(palette.surfaceSelected, palette.surface)))
                        .border(
                            width = if (featFocused) 3.dp else 1.5.dp,
                            color = palette.accents[3],
                            shape = shape,
                        )
                        .onFocusChanged { featFocused = it.isFocused }
                        .clickable { onOpenGame(featSpec, featGame) }
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("FEATURED • ${featSpec.name.uppercase()}", color = palette.accents[3], fontFamily = fontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(featGame.title, color = palette.text, fontFamily = fontFamily, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Tap / press A to open details & launch", color = palette.sub, fontFamily = fontFamily, fontSize = 12.sp)
                    }
                    FocusableChip(palette, fontFamily, "Customize", palette.surface, palette.text, onClick = onCustomizeHome)
                }
            }
        }

        // Hero Summary Strip
        if (showHero) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Library Hero Card
                var libFocused by remember { mutableStateOf(false) }
                val libScale by animateFloatAsState(if (libFocused) 1.035f else 1f, tween(100), label = "libScale")
                Box(
                    modifier = Modifier
                        .weight(1.4f)
                        .height(92.dp)
                        .graphicsLayer { scaleX = libScale; scaleY = libScale }
                        .clip(shape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(palette.surfaceSelected, palette.surface)
                            )
                        )
                        .border(
                            width = if (libFocused) 3.dp else 1.5.dp,
                            color = if (libFocused) palette.accents[3] else palette.accents[3].copy(alpha = 0.55f),
                            shape = shape,
                        )
                        .onFocusChanged { libFocused = it.isFocused }
                        .clickable(onClick = onOpenSystems)
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxSize()) {
                        Text("LIBRARY", color = palette.accents[3], fontFamily = fontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                        Text(
                            if (totalGames > 0) "$totalGames Games • ${gamesBySystem.size} Systems" else "Ready to scan ROMs",
                            color = palette.text,
                            fontFamily = fontFamily,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            if (scanning) "Scanning storage..." else "Tap to browse systems",
                            color = palette.sub,
                            fontFamily = fontFamily,
                            fontSize = 11.sp,
                        )
                    }
                }

                // RetroAchievements Mini Card
                if (showRa) {
                var raFocused by remember { mutableStateOf(false) }
                val raScale by animateFloatAsState(if (raFocused) 1.035f else 1f, tween(100), label = "raScale")
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(92.dp)
                        .graphicsLayer { scaleX = raScale; scaleY = raScale }
                        .clip(shape)
                        .background(if (raFocused) palette.surfaceSelected else palette.surface)
                        .border(
                            width = if (raFocused) 3.dp else 1.5.dp,
                            color = if (raFocused) palette.accents[3] else palette.accents[0].copy(alpha = 0.55f),
                            shape = shape,
                        )
                        .onFocusChanged { raFocused = it.isFocused }
                        .clickable(onClick = onOpenAchievements)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxSize()) {
                        Text("RETROACHIEVEMENTS", color = palette.accents[0], fontFamily = fontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                        if (raSummary != null) {
                            Text("${raSummary.totalPoints} pts", color = palette.text, fontFamily = fontFamily, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                            Text("${raSummary.username} • Rank #${raSummary.rank}", color = palette.sub, fontFamily = fontFamily, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        } else {
                            Text("Connect Account", color = palette.text, fontFamily = fontFamily, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            Text("Track score & rank", color = palette.sub, fontFamily = fontFamily, fontSize = 11.sp)
                        }
                    }
                }

                // Quick Rescan Card
                if (showRescan) {
                var scanFocused by remember { mutableStateOf(false) }
                val scanScale by animateFloatAsState(if (scanFocused) 1.035f else 1f, tween(100), label = "scanScale")
                Box(
                    modifier = Modifier
                        .width(150.dp)
                        .height(92.dp)
                        .graphicsLayer { scaleX = scanScale; scaleY = scanScale }
                        .clip(shape)
                        .background(if (scanFocused) palette.surfaceSelected else palette.surface)
                        .border(
                            width = if (scanFocused) 3.dp else 1.5.dp,
                            color = if (scanFocused) palette.accents[3] else palette.accents[2].copy(alpha = 0.55f),
                            shape = shape,
                        )
                        .onFocusChanged { scanFocused = it.isFocused }
                        .clickable(onClick = onRescanRoms)
                        .padding(14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(if (scanning) "..." else "↻", color = palette.accents[2], fontFamily = fontFamily, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text(if (scanning) "Scanning" else "Rescan", color = palette.text, fontFamily = fontFamily, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                }
                }
            }
        }
        }

        // Pinned Quick Access (Games + Apps)
        if (showPinned && (pinnedGames.isNotEmpty() || pinnedApps.isNotEmpty())) {
            item {
                SectionHeader(palette, fontFamily, "Pinned to Home", "${pinnedGames.size + pinnedApps.size} item(s)")
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(pinnedGames, key = { "pin_g_${it.second.key}" }) { (spec, game) ->
                        Box(modifier = Modifier.width(148.dp)) {
                            GameTileCard(
                                palette = palette,
                                fontFamily = fontFamily,
                                accent = palette.accents[spec.accentIndex % palette.accents.size],
                                title = "★ ${game.title}",
                                shortSys = spec.shortName,
                                coverPath = coverPaths[game.key],
                                onClick = { onOpenGame(spec, game) },
                            )
                        }
                    }
                    items(pinnedApps, key = { "pin_a_${it.packageName}" }) { app ->
                        Box(modifier = Modifier.width(158.dp)) {
                            AppTileCard(
                                palette = palette,
                                fontFamily = fontFamily,
                                app = app,
                                isPinned = true,
                                onClick = { onLaunchApp(app) },
                            )
                        }
                    }
                }
            }
        }

        // Continue Playing Row
        if (showRecent) {
        item {
            SectionHeader(palette, fontFamily, "Continue Playing", if (continuePlaying.isEmpty()) "No games yet" else "${continuePlaying.size} game(s)")
            Spacer(Modifier.height(8.dp))
            if (continuePlaying.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                        .clip(shape)
                        .background(palette.surface)
                        .border(1.dp, palette.dim.copy(alpha = 0.25f), shape)
                        .clickable(onClick = onRescanRoms),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "Open Settings → Library & Storage to scan your ROMs.",
                        color = palette.dim,
                        fontFamily = fontFamily,
                        fontSize = 14.sp,
                    )
                }
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(continuePlaying, key = { pair -> "cp_${pair.second.key}" }) { (spec, game) ->
                        val isFav = game.key in favorites
                        val plays = playCounts[game.key] ?: 0
                        val badge = if (plays > 0) "${spec.shortName} • ${plays}x" else spec.shortName
                        Box(modifier = Modifier.width(146.dp)) {
                            GameTileCard(
                                palette = palette,
                                fontFamily = fontFamily,
                                accent = palette.accents[spec.accentIndex % palette.accents.size],
                                title = if (isFav) "★ ${game.title}" else game.title,
                                shortSys = badge,
                                coverPath = coverPaths[game.key],
                                onClick = { onOpenGame(spec, game) },
                            )
                        }
                    }
                }
            }
        }
        }

        // Collections Quick Strip
        if (showCollections && collections.isNotEmpty()) {
            item {
                SectionHeader(palette, fontFamily, "Collections", "${collections.size} list(s)")
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(collections.entries.toList(), key = { "hc_${it.key}" }) { (colName, keys) ->
                        var focused by remember { mutableStateOf(false) }
                        val scale by animateFloatAsState(if (focused) 1.035f else 1f, tween(100), label = "colScale")
                        Column(
                            modifier = Modifier
                                .width(170.dp)
                                .graphicsLayer { scaleX = scale; scaleY = scale }
                                .clip(shape)
                                .background(if (focused) palette.surfaceSelected else palette.surface)
                                .border(
                                    width = if (focused) 3.dp else 1.dp,
                                    color = if (focused) palette.accents[3] else palette.dim.copy(alpha = 0.25f),
                                    shape = shape,
                                )
                                .restorableFocus()
            .onFocusChanged { focused = it.isFocused }
                                .clickable { onOpenCollection(colName) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Text(colName, color = palette.text, fontFamily = fontFamily, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(2.dp))
                            Text("${keys.size} game(s)", color = palette.sub, fontFamily = fontFamily, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        // Quick Systems Row
        if (showSystems && gamesBySystem.isNotEmpty()) {
            item {
                SectionHeader(palette, fontFamily, "Quick Systems", "${gamesBySystem.size} system(s)")
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val activeSpecs = RetroSystems.all.filter { (gamesBySystem[it.id]?.size ?: 0) > 0 }.take(10)
                    items(activeSpecs, key = { "qs_${it.id}" }) { spec ->
                        Box(modifier = Modifier.width(160.dp)) {
                            SystemTileCard(
                                palette = palette,
                                fontFamily = fontFamily,
                                accent = palette.accents[spec.accentIndex % palette.accents.size],
                                shortName = spec.shortName,
                                fullName = spec.name,
                                subtitle = "${gamesBySystem[spec.id]?.size ?: 0} game(s)",
                                onClick = onOpenSystems,
                            )
                        }
                    }
                }
            }
        }

        if (showCustomizeBtn) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                FocusableChip(
                    palette = palette,
                    fontFamily = fontFamily,
                    label = "✎ Customize Home",
                    bgColor = palette.surface,
                    textColor = palette.sub,
                    fontSize = 12,
                    horizontalPad = 14,
                    verticalPad = 7,
                    onClick = onCustomizeHome,
                )
            }
        }
        }
    }
}

@Composable
private fun SectionHeader(
    palette: PortalThemePalette,
    fontFamily: FontFamily,
    title: String,
    rightText: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            title.uppercase(),
            color = palette.text,
            fontFamily = fontFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.1.sp,
        )
        Text(
            rightText,
            color = palette.dim,
            fontFamily = fontFamily,
            fontSize = 11.sp,
        )
    }
}

@Composable
private fun GamesTab(
    palette: PortalThemePalette,
    fontFamily: FontFamily,
    gameGridView: Boolean,
    onToggleGameView: () -> Unit,
    gamesBySystem: Map<String, List<RetroGame>>,
    installedApps: List<InstalledApp>,
    pinnedHomeKeys: Set<String>,
    showAndroidGames: Boolean,
    onShowAndroidGames: (Boolean) -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onTogglePinApp: (InstalledApp) -> Unit,
    coverPaths: Map<String, String>,
    favorites: Set<String>,
    hiddenSystems: Set<String>,
    autoHideEmpty: Boolean,
    installedStandaloneIds: Set<String>,
    selectedSystem: RetroSystemSpec?,
    onSelectSystem: (RetroSystemSpec) -> Unit,
    onToggleHideSystem: (String) -> Unit,
    onUnhideAllSystems: () -> Unit,
    onOpenSystemApp: (RetroSystemSpec) -> Unit,
    onToggleFavorite: (RetroGame) -> Unit,
    onOpenGame: (RetroSystemSpec, RetroGame) -> Unit,
) {
    var sortMode by remember(selectedSystem) { mutableStateOf(GameSort.AZ) }
    val androidGames = remember(installedApps) { installedApps.filter { it.isGame } }

    if (showAndroidGames) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Android Games (${androidGames.size})",
                    color = palette.text,
                    fontFamily = fontFamily,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "X: Pin to Home • B: Back",
                    color = palette.dim,
                    fontFamily = fontFamily,
                    fontSize = 12.sp,
                )
            }
            if (androidGames.isEmpty()) {
                EmptyHint(palette, fontFamily, "No Android games detected on this device.")
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(androidGames, key = { "ag_${it.packageName}" }) { app ->
                        val isPinned = "app:${app.packageName}" in pinnedHomeKeys
                        AppTileCard(
                            palette = palette,
                            fontFamily = fontFamily,
                            app = app,
                            isPinned = isPinned,
                            onKeyEvent = { ev ->
                                if (ev.type == KeyEventType.KeyDown && ev.key == Key.ButtonX) {
                                    onTogglePinApp(app)
                                    true
                                } else false
                            },
                            onClick = { onLaunchApp(app) },
                        )
                    }
                }
            }
        }
        return
    }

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
        val showAndroidTile = androidGames.isNotEmpty() && "ANDROID_GAMES" !in hiddenSystems
        if (visibleSystems.isEmpty() && !showAndroidTile && hiddenSystems.isEmpty()) {
            EmptyHint(palette, fontFamily, "No games found yet. Open Settings → Library & Storage to scan.")
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (showAndroidTile) {
                    item(key = "ANDROID_GAMES") {
                        SystemTileCard(
                            palette = palette,
                            fontFamily = fontFamily,
                            accent = palette.accents[2],
                            shortName = "ANDROID",
                            fullName = "Android Games",
                            subtitle = "${androidGames.size} game(s)",
                            onKeyEvent = { ev ->
                                if (ev.type == KeyEventType.KeyDown && ev.key == Key.ButtonX) {
                                    onToggleHideSystem("ANDROID_GAMES")
                                    true
                                } else false
                            },
                            onClick = { onShowAndroidGames(true) },
                        )
                    }
                }
                items(visibleSystems, key = { it.id }) { spec ->
                    val count = gamesBySystem[spec.id]?.size ?: 0
                    val sub = when {
                        count > 0 -> "$count game(s)"
                        spec.showWhenAppInstalled && spec.id in installedStandaloneIds -> "App ready"
                        else -> "0 games"
                    }
                    SystemTileCard(
                        palette = palette,
                        fontFamily = fontFamily,
                        accent = palette.accents[spec.accentIndex % palette.accents.size],
                        shortName = spec.shortName,
                        fullName = spec.name,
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
                if (hiddenSystems.isNotEmpty()) {
                    item(key = "UNHIDE_ALL") {
                        SystemTileCard(
                            palette = palette,
                            fontFamily = fontFamily,
                            accent = palette.accents[1],
                            shortName = "HIDDEN",
                            fullName = "Show Hidden (${hiddenSystems.size})",
                            subtitle = "Restore all hidden",
                            onClick = onUnhideAllSystems,
                        )
                    }
                }
            }
        }
    } else {
        val raw = gamesBySystem[selectedSystem.id].orEmpty()
        val filtered = remember(raw, sortMode, favorites) {
            when (sortMode) {
                GameSort.AZ -> raw.sortedBy { it.title.lowercase() }
                GameSort.ZA -> raw.sortedByDescending { it.title.lowercase() }
                GameSort.FAV -> raw.sortedWith(compareByDescending<RetroGame> { it.key in favorites }.thenBy { it.title.lowercase() })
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
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "${selectedSystem.name} (${filtered.size})",
                    color = palette.text,
                    fontFamily = fontFamily,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.weight(1f))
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
                    Text(if (gameGridView) "Tiles" else "List", color = palette.text, fontFamily = fontFamily, fontSize = 12.sp)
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
                    items(filtered, key = { g -> "${g.key}" }) { game ->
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
                            onClick = { onOpenGame(selectedSystem, game) },
                        )
                    }
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filtered, key = { g -> "${g.key}" }) { game ->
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
                            onClick = { onOpenGame(selectedSystem, game) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CollectionsTab(
    palette: PortalThemePalette,
    fontFamily: FontFamily,
    gameGridView: Boolean,
    gamesBySystem: Map<String, List<RetroGame>>,
    coverPaths: Map<String, String>,
    favorites: Set<String>,
    collections: Map<String, Set<String>>,
    selectedCollection: String?,
    onSelectCollection: (String) -> Unit,
    onManageCollections: () -> Unit,
    onToggleFavorite: (RetroGame) -> Unit,
    onOpenGame: (RetroSystemSpec, RetroGame) -> Unit,
) {
    val activeCol = selectedCollection?.takeIf { it in collections } ?: collections.keys.firstOrNull()
    val gameIndex = remember(gamesBySystem) {
        gamesBySystem.entries.flatMap { (sysId, list) ->
            val spec = RetroSystems.all.firstOrNull { it.id == sysId } ?: return@flatMap emptyList()
            list.map { it.key to (spec to it) }
        }.toMap()
    }
    val colGames = remember(activeCol, collections, gameIndex) {
        if (activeCol == null) emptyList()
        else collections[activeCol].orEmpty().mapNotNull { gameIndex[it] }
    }
    val pillRadius = if (palette.pixel) 0.dp else 999.dp

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            collections.forEach { (colName, keys) -> key(colName) { // keeps per-item focus state attached to the right item
                val active = colName == activeCol
                var focused by remember { mutableStateOf(false) }
                val scale by animateFloatAsState(if (focused) 1.035f else 1f, tween(100), label = "colPill")
                Box(
                    modifier = Modifier
                        .graphicsLayer { scaleX = scale; scaleY = scale }
                        .clip(RoundedCornerShape(pillRadius))
                        .background(if (active) palette.accents[1] else if (focused) palette.surfaceSelected else palette.surface)
                        .border(
                            width = if (focused) 3.dp else 1.5.dp,
                            color = if (focused) palette.accents[3] else if (active) palette.accents[1] else palette.dim.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(pillRadius),
                        )
                        .restorableFocus()
            .onFocusChanged { focused = it.isFocused }
                        .clickable { onSelectCollection(colName) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        "$colName (${keys.size})",
                        color = if (active) palette.onAccent else palette.text,
                        fontFamily = fontFamily,
                        fontSize = 13.sp,
                        fontWeight = if (active || focused) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
            }
            var mngFocused by remember { mutableStateOf(false) }
            val mngScale by animateFloatAsState(if (mngFocused) 1.035f else 1f, tween(100), label = "mngPill")
            Box(
                modifier = Modifier
                    .graphicsLayer { scaleX = mngScale; scaleY = mngScale }
                    .clip(RoundedCornerShape(pillRadius))
                    .background(palette.surfaceSelected)
                    .border(
                        width = if (mngFocused) 3.dp else 1.dp,
                        color = palette.accents[3],
                        shape = RoundedCornerShape(pillRadius),
                    )
                    .onFocusChanged { mngFocused = it.isFocused }
                    .clickable(onClick = onManageCollections)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text("+ Manage", color = palette.text, fontFamily = fontFamily, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        if (activeCol == null || colGames.isEmpty()) {
            EmptyHint(
                palette,
                fontFamily,
                "No games in this collection yet. Open any game and tap a collection chip to add it.",
            )
        } else if (gameGridView) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(colGames, key = { pair -> "cg_${pair.second.key}" }) { (spec, game) ->
                    val isFav = game.key in favorites
                    GameTileCard(
                        palette = palette,
                        fontFamily = fontFamily,
                        accent = palette.accents[spec.accentIndex % palette.accents.size],
                        title = if (isFav) "★ ${game.title}" else game.title,
                        shortSys = spec.shortName,
                        coverPath = coverPaths[game.key],
                        onKeyEvent = { ev ->
                            if (ev.type == KeyEventType.KeyDown && ev.key == Key.ButtonX) {
                                onToggleFavorite(game)
                                true
                            } else false
                        },
                        onClick = { onOpenGame(spec, game) },
                    )
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(colGames, key = { pair -> "cl_${pair.second.key}" }) { (spec, game) ->
                    val isFav = game.key in favorites
                    RetroListRow(
                        palette = palette,
                        fontFamily = fontFamily,
                        title = if (isFav) "★ ${game.title}" else game.title,
                        subtitle = "${spec.name} • ${game.fileName}",
                        coverPath = coverPaths[game.key],
                        onKeyEvent = { ev ->
                            if (ev.type == KeyEventType.KeyDown && ev.key == Key.ButtonX) {
                                onToggleFavorite(game)
                                true
                            } else false
                        },
                        onClick = { onOpenGame(spec, game) },
                    )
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
    pinnedHomeKeys: Set<String>,
    onTogglePinApp: (InstalledApp) -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(installedApps, key = { it.packageName }) { app ->
            val isPinned = "app:${app.packageName}" in pinnedHomeKeys
            AppTileCard(
                palette = palette,
                fontFamily = fontFamily,
                app = app,
                isPinned = isPinned,
                onKeyEvent = { ev ->
                    if (ev.type == KeyEventType.KeyDown && ev.key == Key.ButtonX) {
                        onTogglePinApp(app)
                        true
                    } else false
                },
                onClick = { onLaunchApp(app) },
            )
        }
    }
}

@Composable
private fun AppTileCard(
    palette: PortalThemePalette,
    fontFamily: FontFamily,
    app: InstalledApp,
    isPinned: Boolean,
    onKeyEvent: ((KeyEvent) -> Boolean)? = null,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.035f else 1f, tween(100), label = "appScale")
    val shape = RoundedCornerShape(palette.radiusDp.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(82.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(if (focused) palette.surfaceSelected else palette.surface)
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) palette.accents[3] else palette.dim.copy(alpha = 0.2f),
                shape = shape,
            )
            .restorableFocus()
            .onFocusChanged { focused = it.isFocused }
            .let { mod -> if (onKeyEvent != null) mod.onPreviewKeyEvent(onKeyEvent) else mod }
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (app.icon != null) {
            Image(
                bitmap = app.icon.asImageBitmap(),
                contentDescription = app.label,
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(if (palette.pixel) 0.dp else 10.dp)),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                if (isPinned) "★ ${app.label}" else app.label,
                color = palette.text,
                fontFamily = fontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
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
    onUnhideAllSystems: () -> Unit,
    onSelectTheme: (PortalThemePalette) -> Unit,
    installedStoreThemes: Set<String>,
    onInstallStoreTheme: (String) -> Unit,
    homeLayout: String,
    homeShowHero: Boolean,
    homeShowRa: Boolean,
    homeShowRescan: Boolean,
    homeShowPinned: Boolean,
    homeShowRecent: Boolean,
    homeShowCollections: Boolean,
    homeShowSystems: Boolean,
    homeShowHints: Boolean,
    homeShowCustomizeBtn: Boolean,
    scanlinesOverride: Float,
    radiusOverride: Float,
    onCycleHomeLayout: () -> Unit,
    onToggleHomeWidget: (String) -> Unit,
    onCycleScanlines: () -> Unit,
    onCycleRadius: () -> Unit,
    onSelectIconPack: (String?) -> Unit,
    onCycleEmulator: (RetroSystemSpec) -> Unit,
    onToggleBgm: () -> Unit,
    onCycleBgmStyle: () -> Unit,
    onCycleBgmVolume: () -> Unit,
    onNextBgmTrack: () -> Unit,
    onToggleLaunchJingle: () -> Unit,
    overlayEnabled: Boolean,
    overlayHotkey: String,
    overlayHudDefault: Boolean,
    canDrawOverlays: Boolean,
    canWriteSysSettings: Boolean,
    hasCapturePerm: Boolean,
    onToggleOverlay: () -> Unit,
    onGrantOverlayPerm: () -> Unit,
    onGrantWriteSettings: () -> Unit,
    onOpenHotkeyAccessibility: () -> Unit,
    onCycleOverlayHotkey: () -> Unit,
    onToggleOverlayHudDefault: () -> Unit,
    onRequestScreenCapture: () -> Unit,
    onTestOpenOverlay: () -> Unit,
    hasRoot: Boolean,
    rgbEnabled: Boolean,
    rgbEffect: Int,
    rgbBrightness: Int,
    onToggleRgb: () -> Unit,
    onCycleRgbEffect: () -> Unit,
    onCycleRgbBrightness: () -> Unit,
    hapticsEnabled: Boolean,
    onToggleHaptics: () -> Unit,
    swapButtons: Boolean,
    onToggleSwapButtons: () -> Unit,
    l1r1TabSwitch: Boolean,
    onToggleL1R1TabSwitch: () -> Unit,
    onRelaunchOnboarding: () -> Unit,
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
        val visibleSections = remember(hasRoot) {
            SystemSection.entries.filter { it != SystemSection.RGB || hasRoot }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(visibleSections) { sec ->
                val dynamicSub = when (sec) {
                    SystemSection.HOME_LAYOUT -> "Layout: ${homeLayout.replaceFirstChar { it.uppercase() }}"
                    SystemSection.THEME_STORE -> "${PortalThemes.store.size} store packs • ${installedStoreThemes.size} installed"
                    SystemSection.APPEARANCE -> "${palette.nameEn} • ${if (gameGridView) "Tiles" else "List"} • ${iconPacks.size} icon pack(s)"
                    SystemSection.LIBRARY -> "$totalGames games • $storageRootsCount storage(s)"
                    SystemSection.COLLECTIONS -> "${collections.size} custom collection(s)"
                    SystemSection.ACHIEVEMENTS -> raSummary?.let { "${it.totalPoints} pts • #${it.rank}" } ?: "Not connected"
                    SystemSection.MEDIA -> "$coverCount covers • BGM: ${if (bgmEnabled) bgmStyle.label else "Off"}"
                    SystemSection.OVERLAY -> "${if (overlayEnabled) "ON" else "OFF"} • Hotkey: ${
                        when (overlayHotkey) {
                            "f10" -> "F10"
                            "select_start" -> "SEL+ST"
                            else -> "L3+R3"
                        }
                    }"
                    SystemSection.RGB -> "${if (rgbEnabled) "ON" else "OFF"} • ${Rg477mHardware.rgbEffectLabel(rgbEffect)} • $rgbBrightness%"
                    SystemSection.INPUT -> "${if (swapButtons) "Nintendo A/B" else "Standard"} • Haptics: ${if (hapticsEnabled) "ON" else "OFF"}"
                    SystemSection.EMULATORS -> "ARMSX2 (PS2), Dolphin, Azahar, RetroArch..."
                    SystemSection.ABOUT -> "${Rg477mHardware.deviceDisplayName()} • RetroPortal 0.2.0"
                }
                SettingsTileCard(
                    palette = palette,
                    fontFamily = fontFamily,
                    accent = palette.accents[sec.accentIdx % palette.accents.size],
                    badge = sec.badge,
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
            SystemSection.HOME_LAYOUT -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    RetroListRow(
                        palette = palette,
                        fontFamily = fontFamily,
                        title = "Home Layout Style: ${homeLayout.replaceFirstChar { it.uppercase() }}",
                        subtitle = "Tap / A to cycle (Dashboard / Compact Grid / Hero Focus)",
                        onClick = onCycleHomeLayout,
                    )
                }
                item {
                    RetroListRow(
                        palette = palette,
                        fontFamily = fontFamily,
                        title = "Corner Radius: ${if (radiusOverride < 0f) "Theme Default" else "${radiusOverride.toInt()} dp"}",
                        subtitle = "Tap / A to cycle (Theme Default / Sharp 0dp / Retro 10dp / Rounded 20dp)",
                        onClick = onCycleRadius,
                    )
                }
                item {
                    val scanLabel = when {
                        scanlinesOverride < 0f -> "Theme Default"
                        scanlinesOverride == 0f -> "Off"
                        scanlinesOverride < 0.12f -> "Subtle"
                        else -> "CRT Strong"
                    }
                    RetroListRow(
                        palette = palette,
                        fontFamily = fontFamily,
                        title = "Scanlines Overlay: $scanLabel",
                        subtitle = "Tap / A to cycle global CRT scanlines intensity",
                        onClick = onCycleScanlines,
                    )
                }
                item { Text("HOME SCREEN WIDGETS", color = palette.sub, fontFamily = fontFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                item { RetroListRow(palette, fontFamily, "Hero Summary Strip: ${if (homeShowHero) "ON" else "OFF"}", "Library count & rescan banner at top", onClick = { onToggleHomeWidget("hero") }) }
                item { RetroListRow(palette, fontFamily, "RetroAchievements Card: ${if (homeShowRa) "ON" else "OFF"}", "Score & rank widget in Hero strip", onClick = { onToggleHomeWidget("ra") }) }
                item { RetroListRow(palette, fontFamily, "Rescan Button Card: ${if (homeShowRescan) "ON" else "OFF"}", "Quick Rescan tile in Hero strip", onClick = { onToggleHomeWidget("rescan") }) }
                item { RetroListRow(palette, fontFamily, "Pinned Row: ${if (homeShowPinned) "ON" else "OFF"}", "Games & apps pinned to Home", onClick = { onToggleHomeWidget("pinned") }) }
                item { RetroListRow(palette, fontFamily, "Continue Playing Row: ${if (homeShowRecent) "ON" else "OFF"}", "Recently played & favorite games", onClick = { onToggleHomeWidget("recent") }) }
                item { RetroListRow(palette, fontFamily, "Collections Strip: ${if (homeShowCollections) "ON" else "OFF"}", "Quick access to custom collections", onClick = { onToggleHomeWidget("collections") }) }
                item { RetroListRow(palette, fontFamily, "Quick Systems Row: ${if (homeShowSystems) "ON" else "OFF"}", "Horizontal console shortcuts on Home", onClick = { onToggleHomeWidget("systems") }) }
                item { RetroListRow(palette, fontFamily, "Bottom Hint Bar: ${if (homeShowHints) "ON" else "OFF"}", "Controller button hints along the bottom edge", onClick = { onToggleHomeWidget("hints") }) }
                item { RetroListRow(palette, fontFamily, "Customize Home Button: ${if (homeShowCustomizeBtn) "ON" else "OFF"}", "Quick edit button at bottom of Dashboard", onClick = { onToggleHomeWidget("customize_btn") }) }
            }

            SystemSection.THEME_STORE -> {
                var filter by remember { mutableStateOf("All") }
                val filters = listOf("All", "Store", "Console", "Modern", "OLED", "Cozy")
                val catalog = remember(filter, installedStoreThemes) {
                    val all = PortalThemes.all + PortalThemes.store
                    when (filter) {
                        "Store" -> PortalThemes.store
                        "Console" -> all.filter { it.category == ThemeCategory.CONSOLE }
                        "Modern" -> all.filter { it.category == ThemeCategory.MODERN }
                        "OLED" -> all.filter { it.category == ThemeCategory.OLED }
                        "Cozy" -> all.filter { it.category == ThemeCategory.COZY }
                        else -> all
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        filters.forEach { f ->
                            FocusableChip(
                                palette = palette,
                                fontFamily = fontFamily,
                                label = f,
                                bgColor = if (filter == f) palette.accents[3] else palette.surface,
                                textColor = if (filter == f) palette.onAccent else palette.text,
                                bold = filter == f,
                                horizontalPad = 12,
                                verticalPad = 6,
                                fontSize = 12,
                                onClick = { filter = f },
                            )
                        }
                    }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(catalog, key = { "st_${it.id}" }) { th ->
                            val isActive = th.id == palette.id
                            val isInstalled = !th.isStoreItem || th.id in installedStoreThemes
                            var focused by remember { mutableStateOf(false) }
                            val scale by animateFloatAsState(if (focused) 1.018f else 1f, tween(100), label = "stScale")
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer { scaleX = scale; scaleY = scale }
                                    .clip(RoundedCornerShape(th.radiusDp.dp.coerceAtLeast(4.dp)))
                                    .background(Brush.horizontalGradient(listOf(th.bgTop, th.bgBottom)))
                                    .border(
                                        width = if (focused) 3.dp else if (isActive) 2.5.dp else 1.dp,
                                        color = if (focused) palette.accents[3] else if (isActive) th.accents[3] else th.dim.copy(alpha = 0.45f),
                                        shape = RoundedCornerShape(th.radiusDp.dp.coerceAtLeast(4.dp)),
                                    )
                                    .restorableFocus()
            .onFocusChanged { focused = it.isFocused }
                                    .clickable {
                                        if (isInstalled) onSelectTheme(th) else onInstallStoreTheme(th.id)
                                    }
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(th.radiusDp.dp.coerceAtLeast(4.dp)))
                                        .background(th.surface)
                                        .border(1.5.dp, th.accents[3], RoundedCornerShape(th.radiusDp.dp.coerceAtLeast(4.dp))),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        "Aa",
                                        color = th.text,
                                        fontFamily = if (th.pixel) PixelFontFamily else FontFamily.SansSerif,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        "${th.nameEn} • ${th.category.label}",
                                        color = th.text,
                                        fontFamily = if (th.pixel) PixelFontFamily else FontFamily.SansSerif,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(th.description, color = th.sub, fontFamily = fontFamily, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        th.accents.forEach { a ->
                                            Box(modifier = Modifier.size(width = 18.dp, height = 5.dp).background(a))
                                        }
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isActive) th.accents[3] else th.surfaceSelected)
                                        .border(1.dp, th.accents[3], RoundedCornerShape(8.dp))
                                        .padding(horizontal = 12.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        when {
                                            isActive -> "✓ Active"
                                            isInstalled -> "Apply"
                                            else -> "Install"
                                        },
                                        color = if (isActive) th.onAccent else th.text,
                                        fontFamily = fontFamily,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            SystemSection.APPEARANCE -> LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    RetroListRow(
                        palette = palette,
                        fontFamily = fontFamily,
                        title = "Game List Layout: ${if (gameGridView) "Tiles (Cover Grid)" else "List"}",
                        subtitle = "Switch between cover tiles and compact list rows",
                        onClick = onToggleGameView,
                    )
                }
                item {
                    Text("THEMES (${PortalThemes.all.size})", color = palette.sub, fontFamily = fontFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        PortalThemes.allWithInstalled(installedStoreThemes).chunked(3).forEach { rowThemes ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                rowThemes.forEach { th -> key(th.id) { // keeps per-item focus state attached to the right item
                                    val active = th.id == palette.id
                                    var focused by remember { mutableStateOf(false) }
                                    val scale by animateFloatAsState(if (focused) 1.045f else 1f, tween(110), label = "themeScale")
                                    val borderColor = when {
                                        focused -> palette.text
                                        active -> th.accents[3]
                                        else -> th.dim.copy(alpha = 0.4f)
                                    }
                                    val borderWidth = when {
                                        focused -> 4.dp
                                        active -> 2.5.dp
                                        else -> 1.dp
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .graphicsLayer { scaleX = scale; scaleY = scale }
                                            .clip(RoundedCornerShape(th.radiusDp.dp))
                                            .background(Brush.verticalGradient(listOf(th.bgTop, th.bgBottom)))
                                            .border(
                                                width = borderWidth,
                                                color = borderColor,
                                                shape = RoundedCornerShape(th.radiusDp.dp),
                                            )
                                            .restorableFocus()
            .onFocusChanged { focused = it.isFocused }
                                            .clickable { onSelectTheme(th) }
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                if (active) "✓ ${th.nameEn}" else th.nameEn,
                                                color = th.text,
                                                fontFamily = if (th.pixel) PixelFontFamily else FontFamily.SansSerif,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (focused) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .clip(RoundedCornerShape(if (th.pixel) 0.dp else 4.dp))
                                                        .background(palette.accents[3])
                                                )
                                            }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                            th.accents.forEach { a ->
                                                Box(modifier = Modifier.size(width = 22.dp, height = 7.dp).background(a))
                                            }
                                        }
                                    }
                                }
                                }
                                repeat(3 - rowThemes.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
                item {
                    Spacer(Modifier.height(4.dp))
                    Text("CUSTOM ICON PACKS", color = palette.sub, fontFamily = fontFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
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
                            subtitle = "Install any ADW / Nova / Lawnchair icon pack (Whicons, Delta, Viral, CandyCons...)",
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
                if (hiddenSystems.isNotEmpty()) {
                    item {
                        RetroListRow(
                            palette = palette,
                            fontFamily = fontFamily,
                            title = "Restore Hidden Systems (${hiddenSystems.size})",
                            subtitle = "Tap / press A to make all hidden systems visible again",
                            onClick = onUnhideAllSystems,
                        )
                    }
                }
                items(RetroSystems.all, key = { "hide_${it.id}" }) { spec ->
                    val hidden = spec.id in hiddenSystems
                    RetroListRow(
                        palette = palette,
                        fontFamily = fontFamily,
                        title = if (hidden) "Hidden: ${spec.name}" else "Visible: ${spec.name}",
                        subtitle = "Tap / press A to ${if (hidden) "show" else "hide"} in Systems tab",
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
                                Text("No collections yet. Create one above and assign games from the game detail sheet.", color = palette.dim, fontFamily = fontFamily, fontSize = 13.sp)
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
                                    // The key grants account access: keep it off screen and out of screenshots.
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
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
            }

            SystemSection.OVERLAY -> {
                val ovCtx = LocalContext.current
                val hasAnbernic = remember { Rg477mHardware.hasAnbernicHardware(ovCtx) }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    RetroListRow(
                        palette = palette,
                        fontFamily = fontFamily,
                        title = "In-Game Overlay: ${if (overlayEnabled) "ON" else "OFF"}",
                        subtitle = if (canDrawOverlays) "Right-edge swipe handle + quick panel active over emulators" else "Tap / A to grant 'Display over other apps' permission",
                        onClick = onToggleOverlay,
                    )
                }
                item {
                    RetroListRow(
                        palette = palette,
                        fontFamily = fontFamily,
                        title = "Test / Open Overlay Now",
                        subtitle = "Opens the floating right-side drawer immediately",
                        onClick = onTestOpenOverlay,
                    )
                }
                item {
                    val hkLabel = when (overlayHotkey) {
                        "f10" -> "F10 (Function Key)"
                        "select_start" -> "SELECT + START"
                        else -> "L3 + R3 (Recommended)"
                    }
                    RetroListRow(
                        palette = palette,
                        fontFamily = fontFamily,
                        title = "In-Game Hotkey: $hkLabel",
                        subtitle = "Tap / A to cycle hotkey combo",
                        onClick = onCycleOverlayHotkey,
                    )
                }
                item {
                    RetroListRow(
                        palette = palette,
                        fontFamily = fontFamily,
                        title = "Enable Hotkey Accessibility Service",
                        subtitle = "Required so Android lets your hotkey open the overlay inside emulators",
                        onClick = onOpenHotkeyAccessibility,
                    )
                }
                if (hasAnbernic) {
                    item {
                        RetroListRow(
                            palette = palette,
                            fontFamily = fontFamily,
                            title = "Anbernic Hardware Control: ${if (canWriteSysSettings) "Granted" else "Tap to Grant"}",
                            subtitle = "Enables real cpu_mode, fan_mode & scaling tweaks via WRITE_SETTINGS (no root)",
                            onClick = onGrantWriteSettings,
                        )
                    }
                }
                item {
                    RetroListRow(
                        palette = palette,
                        fontFamily = fontFamily,
                        title = "Screen Capture (Screenshot & Video): ${if (hasCapturePerm) "Ready" else "Tap to Enable"}",
                        subtitle = "Grants MediaProjection for PNG screenshots & MP4 recording inside the overlay",
                        onClick = onRequestScreenCapture,
                    )
                }
                item {
                    RetroListRow(
                        palette = palette,
                        fontFamily = fontFamily,
                        title = "Show HUD on Start: ${if (overlayHudDefault) "ON" else "OFF"}",
                        subtitle = "Shows top-left Hz / RAM% / Temp°C / Power mode pill",
                        onClick = onToggleOverlayHudDefault,
                    )
                }
                item {
                    RetroListRow(
                        palette = palette,
                        fontFamily = fontFamily,
                        title = "Display Over Other Apps: ${if (canDrawOverlays) "Granted" else "Tap to Grant"}",
                        subtitle = "Required system permission for the right-edge swipe handle",
                        onClick = onGrantOverlayPerm,
                    )
                }
            }
            }

            SystemSection.RGB -> {
                val rgbCtx = LocalContext.current
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        RetroListRow(
                            palette = palette,
                            fontFamily = fontFamily,
                            title = "Open Anbernic Control Center (Native RGB)",
                            subtitle = "Opens RG477M's signed system panel to directly toggle the physical joystick LEDs",
                            onClick = { Rg477mHardware.openAnbernicControlCenter(rgbCtx) },
                        )
                    }
                    if (!canWriteSysSettings) {
                        item {
                            RetroListRow(
                                palette = palette,
                                fontFamily = fontFamily,
                                title = "Grant Hardware Control (WRITE_SETTINGS)",
                                subtitle = "Required once for cpu_mode, fan_mode & brightness tweaks (no root)",
                                onClick = onGrantWriteSettings,
                            )
                        }
                    }
                    item {
                        RetroListRow(
                            palette = palette,
                            fontFamily = fontFamily,
                            title = "RGB System Flag: ${if (rgbEnabled) "ON" else "OFF"}",
                            subtitle = "Writes led_enable & KEY_LIGHT_SWITCH (note: stock firmware only updates LEDs via native panel)",
                            onClick = onToggleRgb,
                        )
                    }
                    item {
                        RetroListRow(
                            palette = palette,
                            fontFamily = fontFamily,
                            title = "RGB Effect Flag: ${Rg477mHardware.rgbEffectLabel(rgbEffect)}",
                            subtitle = "Writes led_effect (Static / Breathing / Rainbow / Pulse / Gradient / Marquee)",
                            onClick = onCycleRgbEffect,
                        )
                    }
                    item {
                        RetroListRow(
                            palette = palette,
                            fontFamily = fontFamily,
                            title = "RGB Brightness Flag: $rgbBrightness%",
                            subtitle = "Writes KEY_LIGHT_RELEASE_LEVEL (10% / 25% / 50% / 75% / 100%)",
                            onClick = onCycleRgbBrightness,
                        )
                    }
                }
            }

            SystemSection.INPUT -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    RetroListRow(
                        palette = palette,
                        fontFamily = fontFamily,
                        title = "L1/R1 Always Switch Tabs: ${if (l1r1TabSwitch) "ON" else "OFF"}",
                        subtitle = "When ON, pressing L1 or R1 switches pages immediately from anywhere",
                        onClick = onToggleL1R1TabSwitch,
                    )
                }
                item {
                    RetroListRow(
                        palette = palette,
                        fontFamily = fontFamily,
                        title = "Swap A/B and X/Y (Nintendo Layout): ${if (swapButtons) "ON" else "OFF"}",
                        subtitle = "Swaps confirm/back button hints and controller back key",
                        onClick = onToggleSwapButtons,
                    )
                }
                item {
                    RetroListRow(
                        palette = palette,
                        fontFamily = fontFamily,
                        title = "Haptic Feedback: ${if (hapticsEnabled) "ON" else "OFF"}",
                        subtitle = "Subtle vibration when navigating tabs, pinning, and launching games",
                        onClick = onToggleHaptics,
                    )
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
                    RetroListRow(palette, fontFamily, "RetroPortal Android v0.2.0", "Visuals-first retro launcher • ${Rg477mHardware.deviceDisplayName()}", onClick = {})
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
                item {
                    RetroListRow(
                        palette,
                        fontFamily,
                        "Relaunch Setup Wizard",
                        "Run the guided first-start setup again (Theme, ROMs, Apps, RetroAchievements)",
                        onClick = onRelaunchOnboarding,
                    )
                }
            }
        }
    }
}

@Composable
private fun SystemTileCard(
    palette: PortalThemePalette,
    fontFamily: FontFamily,
    accent: Color,
    shortName: String,
    fullName: String,
    subtitle: String,
    onKeyEvent: ((KeyEvent) -> Boolean)? = null,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.035f else 1f, tween(100), label = "sysScale")
    val shape = RoundedCornerShape(palette.radiusDp.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(112.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(if (focused) palette.surfaceSelected else palette.surface)
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) palette.accents[3] else palette.dim.copy(alpha = 0.22f),
                shape = shape,
            )
            .restorableFocus()
            .onFocusChanged { focused = it.isFocused }
            .let { mod -> if (onKeyEvent != null) mod.onPreviewKeyEvent(onKeyEvent) else mod }
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(5.dp).background(accent.copy(alpha = if (focused) 1f else 0.78f)))
        Column(
            modifier = Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(if (palette.pixel) 0.dp else 8.dp))
                    .background(accent.copy(alpha = 0.2f))
                    .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(if (palette.pixel) 0.dp else 8.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(shortName, color = accent, fontFamily = fontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Column {
                Text(fullName, color = palette.text, fontFamily = fontFamily, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, color = palette.sub, fontFamily = fontFamily, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun SettingsTileCard(
    palette: PortalThemePalette,
    fontFamily: FontFamily,
    accent: Color,
    badge: String,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.035f else 1f, tween(100), label = "setScale")
    val shape = RoundedCornerShape(palette.radiusDp.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(if (focused) palette.surfaceSelected else palette.surface)
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) palette.accents[3] else palette.dim.copy(alpha = 0.22f),
                shape = shape,
            )
            .restorableFocus()
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(if (palette.pixel) 0.dp else 12.dp))
                .background(accent.copy(alpha = 0.2f))
                .border(1.5.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(if (palette.pixel) 0.dp else 12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(badge, color = accent, fontFamily = fontFamily, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = palette.text, fontFamily = fontFamily, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = palette.sub, fontFamily = fontFamily, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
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
    val scale by animateFloatAsState(if (focused) 1.035f else 1f, tween(100), label = "tileScale")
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
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(if (focused) palette.surfaceSelected else palette.surface)
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) palette.accents[3] else palette.dim.copy(alpha = 0.22f),
                shape = shape,
            )
            .restorableFocus()
            .onFocusChanged { focused = it.isFocused }
            .let { mod -> if (onKeyEvent != null) mod.onPreviewKeyEvent(onKeyEvent) else mod }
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
                    color = accent.copy(alpha = 0.72f),
                    fontFamily = fontFamily,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(8.dp),
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (focused) palette.surfaceSelected else palette.surface)
                .padding(horizontal = 8.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                title,
                color = palette.text,
                fontFamily = fontFamily,
                fontSize = 11.sp,
                fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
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
    val scale by animateFloatAsState(if (focused) 1.018f else 1f, tween(100), label = "rowScale")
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
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(if (focused) palette.surfaceSelected else palette.surface)
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) palette.accents[3] else palette.dim.copy(alpha = 0.18f),
                shape = shape,
            )
            .restorableFocus()
            .onFocusChanged { focused = it.isFocused }
            .let { mod -> if (onKeyEvent != null) mod.onPreviewKeyEvent(onKeyEvent) else mod }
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
            Text(title, color = palette.text, fontFamily = fontFamily, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = palette.sub, fontFamily = fontFamily, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun EmptyHint(palette: PortalThemePalette, fontFamily: FontFamily, text: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, color = palette.dim, fontFamily = fontFamily, fontSize = 14.sp, textAlign = TextAlign.Center)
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
    val searchFieldFocus = remember { FocusRequester() }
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
            .focusProperties { canFocus = false }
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
                .overlayFocusTrap(searchFieldFocus)
                .focusProperties { canFocus = false }
                .clickable {}
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("Global Search (Games & Apps)", color = palette.text, fontFamily = fontFamily, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("Close", color = palette.dim, fontFamily = fontFamily, fontSize = 12.sp, modifier = Modifier.focusProperties { canFocus = false }.clickable(onClick = onDismiss))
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
                modifier = Modifier.fillMaxWidth().focusRequester(searchFieldFocus),
            )
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                if (q.isEmpty()) {
                    item {
                        Text("Start typing to search across all systems and installed Android apps.", color = palette.dim, fontFamily = fontFamily, fontSize = 13.sp)
                    }
                }
                items(gameHits, key = { pair -> "gs_${pair.second.key}" }) { (spec, game) ->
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
    isPinnedHome: Boolean,
    playCount: Int,
    collections: Map<String, Set<String>>,
    onTogglePinHome: () -> Unit,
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
    val playFocus = remember { FocusRequester() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.74f))
            .focusProperties { canFocus = false }
            .clickable(onClick = onDismiss)
            .padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .clip(RoundedCornerShape(18.dp))
                .background(palette.bgTop)
                .border(2.5.dp, palette.accents[spec.accentIndex % palette.accents.size], RoundedCornerShape(18.dp))
                .overlayFocusTrap(playFocus)
                .focusProperties { canFocus = false }
                .clickable {}
                .padding(22.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(164.dp)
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
                    Text(spec.shortName, color = palette.accents[spec.accentIndex % palette.accents.size], fontFamily = fontFamily, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(game.title, color = palette.text, fontFamily = fontFamily, fontSize = 21.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${spec.name} • ${game.fileName}", color = palette.sub, fontFamily = fontFamily, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Played: ${playCount}x", color = palette.dim, fontFamily = fontFamily, fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    FocusableChip(
                        palette = palette,
                        fontFamily = fontFamily,
                        label = "Play",
                        bgColor = palette.accents[3],
                        textColor = palette.onAccent,
                        bold = true,
                        horizontalPad = 20,
                        verticalPad = 10,
                        modifier = Modifier.focusRequester(playFocus),
                        onClick = onLaunch,
                    )
                    FocusableChip(
                        palette = palette,
                        fontFamily = fontFamily,
                        label = if (isFavorite) "★ Fav" else "☆ Fav",
                        bgColor = if (isFavorite) palette.accents[0] else palette.surfaceSelected,
                        textColor = if (isFavorite) palette.onAccent else palette.text,
                        onClick = onToggleFavorite,
                    )
                    FocusableChip(
                        palette = palette,
                        fontFamily = fontFamily,
                        label = if (isPinnedHome) "✓ Pinned" else "+ Home",
                        bgColor = if (isPinnedHome) palette.accents[2] else palette.surfaceSelected,
                        textColor = if (isPinnedHome) palette.onAccent else palette.text,
                        onClick = onTogglePinHome,
                    )
                    FocusableChip(
                        palette = palette,
                        fontFamily = fontFamily,
                        label = "Close",
                        bgColor = palette.surface,
                        textColor = palette.sub,
                        onClick = onDismiss,
                    )
                }
                if (collections.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text("Collections", color = palette.dim, fontFamily = fontFamily, fontSize = 11.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        collections.forEach { (colName, keys) ->
                            val inCol = game.key in keys
                            FocusableChip(
                                palette = palette,
                                fontFamily = fontFamily,
                                label = if (inCol) "✓ $colName" else "+ $colName",
                                bgColor = if (inCol) palette.accents[1] else palette.surface,
                                textColor = if (inCol) palette.onAccent else palette.text,
                                bold = inCol,
                                horizontalPad = 12,
                                verticalPad = 6,
                                fontSize = 12,
                                onClick = { onToggleCollection(colName) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusableChip(
    palette: PortalThemePalette,
    fontFamily: FontFamily,
    label: String,
    bgColor: Color,
    textColor: Color,
    bold: Boolean = false,
    horizontalPad: Int = 14,
    verticalPad: Int = 10,
    fontSize: Int = 13,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.035f else 1f, tween(100), label = "chipScale")
    val shape = RoundedCornerShape(palette.radiusDp.dp.coerceAtMost(10.dp))
    // On an accent-colored chip (e.g. "Play") an accent focus frame would be invisible.
    val focusColor = if (bgColor == palette.accents[3]) palette.text else palette.accents[3]
    Box(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(bgColor)
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) focusColor else palette.dim.copy(alpha = 0.35f),
                shape = shape,
            )
            .restorableFocus()
            .onFocusChanged { focused = it.isFocused }
            // clickable is focusable itself; a separate .focusable() would be a second, outer focus
            // target that takes requestFocus() but never sees the A/Enter press.
            .clickable(onClick = onClick)
            .padding(horizontal = horizontalPad.dp, vertical = verticalPad.dp)
    ) {
        Text(
            label,
            color = textColor,
            fontFamily = fontFamily,
            fontSize = fontSize.sp,
            fontWeight = if (bold || focused) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** The requester of the most recently focused tile, so focus can return to it after an overlay closes. */
private class LastFocusedTile {
    var requester: FocusRequester? = null
}

private val LocalLastFocusedTile = staticCompositionLocalOf<LastFocusedTile?> { null }

/** Reports this tile to [LocalLastFocusedTile] whenever it gains focus (no-op inside overlays). */
@Composable
private fun Modifier.restorableFocus(): Modifier {
    val holder = LocalLastFocusedTile.current ?: return this
    val requester = remember { FocusRequester() }
    return this
        .focusRequester(requester)
        .onFocusChanged { if (it.isFocused) holder.requester = requester }
}

/** Remembers, between runs of the screen's focus effect, the last navigation state and overlay state. */
private class FocusMemo {
    var nav: List<Any?>? = null
    var overlayOpen = false
    var restoreTarget: FocusRequester? = null
}

/**
 * Keeps D-pad focus inside an overlay card (it can't wander to the screen behind the scrim)
 * and moves focus to [initialFocus] when the overlay opens.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun Modifier.overlayFocusTrap(initialFocus: FocusRequester): Modifier {
    LaunchedEffect(initialFocus) {
        // Let the overlay finish its first layout before focusing.
        delay(50L)
        runCatching { initialFocus.requestFocus() }
    }
    return this
        .focusProperties { exit = { FocusRequester.Cancel } }
        .focusGroup()
}

private fun currentClock(): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

@Composable
private fun SetupWizardOverlay(
    palette: PortalThemePalette,
    fontFamily: FontFamily,
    gameGridView: Boolean,
    swapButtons: Boolean,
    deviceWideScan: Boolean,
    allFilesGranted: Boolean,
    romRootLabel: String?,
    scanning: Boolean,
    totalGames: Int,
    totalSystems: Int,
    installedApps: List<InstalledApp>,
    pinnedHomeKeys: Set<String>,
    raUsername: String,
    raApiKey: String,
    raSummary: RaUserSummary?,
    raStatus: String?,
    onSelectTheme: (PortalThemePalette) -> Unit,
    onToggleGameView: () -> Unit,
    onToggleSwapButtons: () -> Unit,
    onToggleDeviceWideScan: () -> Unit,
    onPickRomFolder: () -> Unit,
    onRescanRoms: () -> Unit,
    onTogglePinApp: (InstalledApp) -> Unit,
    onSaveRaCredentials: (String, String) -> Unit,
    onFinish: () -> Unit,
) {
    val steps = listOf("Welcome", "Style", "ROMs", "Apps", "RA", "Done")
    var step by remember { mutableIntStateOf(0) }
    var userDraft by remember(raUsername) { mutableStateOf(raUsername) }
    var keyDraft by remember(raApiKey) { mutableStateOf(raApiKey) }
    val shape = RoundedCornerShape(palette.radiusDp.dp)
    val pillRadius = if (palette.pixel) 0.dp else 999.dp

    // Back/B goes one step back; on the first step it does nothing so setup isn't skipped by accident.
    val wizardBackKey = if (swapButtons) Key.ButtonA else Key.ButtonB
    BackHandler(enabled = true) {
        if (step > 0) step--
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.bgTop, palette.bgBottom)))
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (ev.key) {
                    Key.Back, Key.Escape, wizardBackKey -> {
                        if (step > 0) step--
                        true
                    }
                    else -> false
                }
            }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Wizard Top Stepper Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "SETUP",
                    color = palette.accents[3],
                    fontFamily = fontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                )
                Spacer(Modifier.width(6.dp))
                steps.forEachIndexed { idx, label ->
                    val active = idx == step
                    val done = idx < step
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(pillRadius))
                            .background(
                                when {
                                    active -> palette.accents[3]
                                    done -> palette.surfaceSelected
                                    else -> palette.surface
                                }
                            )
                            .border(
                                1.dp,
                                when {
                                    active -> palette.accents[3]
                                    done -> palette.accents[2]
                                    else -> palette.dim.copy(alpha = 0.25f)
                                },
                                RoundedCornerShape(pillRadius),
                            )
                            .clickable { step = idx }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            label,
                            color = if (active) palette.onAccent else if (done) palette.text else palette.dim,
                            fontFamily = fontFamily,
                            fontSize = 11.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Text(
                    "Skip",
                    color = palette.sub,
                    fontFamily = fontFamily,
                    fontSize = 12.sp,
                    modifier = Modifier.clickable(onClick = onFinish).padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }

            // Classic 4-color PortalRetro accent stripe
            Column(modifier = Modifier.fillMaxWidth()) {
                palette.accents.forEach { c ->
                    Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(c.copy(alpha = 0.85f)))
                }
            }

            // Step Body
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
            ) {
                when (step) {
                    0 -> Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            "PORTAL RETRO",
                            color = palette.text,
                            fontFamily = fontFamily,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Your retro-styled, visuals-first launcher for ${Rg477mHardware.deviceDisplayName()}.",
                            color = palette.sub,
                            fontFamily = fontFamily,
                            fontSize = 15.sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            palette.accents.forEach { c ->
                                Box(modifier = Modifier.size(width = 40.dp, height = 8.dp).clip(RoundedCornerShape(4.dp)).background(c))
                            }
                        }
                        Spacer(Modifier.height(22.dp))
                        Text(
                            "This quick setup configures your theme, ROM library, Quick-Access apps and optional RetroAchievements.",
                            color = palette.dim,
                            fontFamily = fontFamily,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                        )
                    }

                    1 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            Text("Choose Your Look & Controls", color = palette.text, fontFamily = fontFamily, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Box(modifier = Modifier.weight(1f)) {
                                    RetroListRow(
                                        palette,
                                        fontFamily,
                                        "Layout: ${if (gameGridView) "Tiles (Cover Grid)" else "List"}",
                                        "Tap / A to switch",
                                        onClick = onToggleGameView,
                                    )
                                }
                                Box(modifier = Modifier.weight(1f)) {
                                    RetroListRow(
                                        palette,
                                        fontFamily,
                                        "Buttons: ${if (swapButtons) "Nintendo (A/B)" else "Standard"}",
                                        "Swap A/B & X/Y hints",
                                        onClick = onToggleSwapButtons,
                                    )
                                }
                            }
                        }
                        item {
                            val featured = remember {
                                listOf("portal", "pixel", "portal_clean", "sky_breeze", "lcd", "amber", "super", "neon")
                                    .mapNotNull { id -> PortalThemes.all.firstOrNull { it.id == id } }
                                    .ifEmpty { PortalThemes.all.take(8) }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                featured.chunked(4).forEach { row ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        row.forEach { th -> key(th.id) { // keeps per-item focus state attached to the right item
                                            val active = th.id == palette.id
                                            var focused by remember { mutableStateOf(false) }
                                            val scale by animateFloatAsState(if (focused) 1.04f else 1f, tween(110), label = "wizTh")
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .graphicsLayer { scaleX = scale; scaleY = scale }
                                                    .clip(RoundedCornerShape(th.radiusDp.dp))
                                                    .background(Brush.verticalGradient(listOf(th.bgTop, th.bgBottom)))
                                                    .border(
                                                        width = if (focused) 3.5.dp else if (active) 2.5.dp else 1.dp,
                                                        color = if (focused) palette.text else if (active) th.accents[3] else th.dim.copy(alpha = 0.4f),
                                                        shape = RoundedCornerShape(th.radiusDp.dp),
                                                    )
                                                    .restorableFocus()
            .onFocusChanged { focused = it.isFocused }
                                                    .clickable { onSelectTheme(th) }
                                                    .padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                            ) {
                                                Text(
                                                    if (active) "✓ ${th.nameEn}" else th.nameEn,
                                                    color = th.text,
                                                    fontFamily = if (th.pixel) PixelFontFamily else FontFamily.SansSerif,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    th.accents.forEach { a ->
                                                        Box(modifier = Modifier.size(width = 16.dp, height = 6.dp).background(a))
                                                    }
                                                }
                                            }
                                        }
                                        }
                                        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }
                    }

                    2 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            Text("Import Your ROM Library", color = palette.text, fontFamily = fontFamily, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                            Text("Choose automatic device-wide scanning (internal + SD card, 3 levels deep) or pick a folder.", color = palette.sub, fontFamily = fontFamily, fontSize = 12.sp)
                        }
                        item {
                            RetroListRow(
                                palette,
                                fontFamily,
                                "Device-wide ROM Scan: ${if (deviceWideScan) "ON" else "OFF"}",
                                if (allFilesGranted) "All Files Access granted" else "Tap / A to enable and grant All Files Access",
                                onClick = onToggleDeviceWideScan,
                            )
                        }
                        item {
                            RetroListRow(
                                palette,
                                fontFamily,
                                "Manual ROMs Folder (SAF)",
                                romRootLabel ?: "Not selected",
                                onClick = onPickRomFolder,
                            )
                        }
                        item {
                            RetroListRow(
                                palette,
                                fontFamily,
                                if (scanning) "Scanning ROMs..." else "Scan Now",
                                "Currently found: $totalGames game(s) across $totalSystems system(s)",
                                onClick = onRescanRoms,
                            )
                        }
                    }

                    3 -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Pin Quick-Access Apps to Home", color = palette.text, fontFamily = fontFamily, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Text("Tap any emulator or app to pin it directly on your Home screen (${pinnedHomeKeys.count { it.startsWith("app:") }} pinned).", color = palette.sub, fontFamily = fontFamily, fontSize = 12.sp)
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(4),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            items(installedApps, key = { "wiz_app_${it.packageName}" }) { app ->
                                val pinned = "app:${app.packageName}" in pinnedHomeKeys
                                AppTileCard(
                                    palette = palette,
                                    fontFamily = fontFamily,
                                    app = app,
                                    isPinned = pinned,
                                    onClick = { onTogglePinApp(app) },
                                )
                            }
                        }
                    }

                    4 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            Text("RetroAchievements (Optional)", color = palette.text, fontFamily = fontFamily, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                            Text("Enter your Username and Web API Key from retroachievements.org/settings.", color = palette.sub, fontFamily = fontFamily, fontSize = 12.sp)
                        }
                        item {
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
                                        focusedContainerColor = palette.surface,
                                        unfocusedContainerColor = palette.surface,
                                    ),
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = keyDraft,
                                    onValueChange = { keyDraft = it },
                                    // The key grants account access: keep it off screen and out of screenshots.
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    singleLine = true,
                                    label = { Text("Web API Key", color = palette.sub, fontFamily = fontFamily) },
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
                            }
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .clip(shape)
                                        .background(palette.accents[3])
                                        .clickable { onSaveRaCredentials(userDraft, keyDraft) }
                                        .padding(horizontal = 16.dp, vertical = 10.dp)
                                ) {
                                    Text("Save & Sync", color = palette.onAccent, fontFamily = fontFamily, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                                if (!raStatus.isNullOrBlank()) {
                                    Text(raStatus, color = palette.accents[2], fontFamily = fontFamily, fontSize = 12.sp)
                                }
                            }
                        }
                        raSummary?.let { sum ->
                            item {
                                Text(
                                    "Connected as ${sum.username} • ${sum.totalPoints} pts • Rank #${sum.rank}",
                                    color = palette.accents[2],
                                    fontFamily = fontFamily,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    else -> Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("You're All Set!", color = palette.text, fontFamily = fontFamily, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(14.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth(0.75f)
                                .clip(shape)
                                .background(palette.surface)
                                .border(1.5.dp, palette.accents[3].copy(alpha = 0.6f), shape)
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text("Theme: ${palette.nameEn} • ${if (gameGridView) "Tiles" else "List"}", color = palette.text, fontFamily = fontFamily, fontSize = 14.sp)
                            Text("Buttons: ${if (swapButtons) "Nintendo (A/B & X/Y swapped)" else "Standard"}", color = palette.text, fontFamily = fontFamily, fontSize = 14.sp)
                            Text("Library: $totalGames game(s) across $totalSystems system(s)", color = palette.text, fontFamily = fontFamily, fontSize = 14.sp)
                            Text("Pinned Apps: ${pinnedHomeKeys.count { it.startsWith("app:") }}", color = palette.text, fontFamily = fontFamily, fontSize = 14.sp)
                            Text("RetroAchievements: ${raSummary?.let { "${it.username} (${it.totalPoints} pts)" } ?: "Not connected"}", color = palette.sub, fontFamily = fontFamily, fontSize = 14.sp)
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Tip: Set Portal Retro as your Default Home App in Android Settings to replace the stock launcher.",
                            color = palette.dim,
                            fontFamily = fontFamily,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            // Bottom Navigation Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface.copy(alpha = 0.94f))
                    .padding(horizontal = 24.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(shape)
                        .background(if (step > 0) palette.surfaceSelected else Color.Transparent)
                        .border(1.dp, if (step > 0) palette.dim.copy(alpha = 0.4f) else Color.Transparent, shape)
                        .clickable { if (step > 0) step-- }
                        .padding(horizontal = 16.dp, vertical = 9.dp)
                ) {
                    Text(if (step > 0) "← Back" else "", color = palette.text, fontFamily = fontFamily, fontSize = 13.sp)
                }
                Text("Step ${step + 1} / ${steps.size}", color = palette.dim, fontFamily = fontFamily, fontSize = 12.sp)
                Box(
                    modifier = Modifier
                        .clip(shape)
                        .background(palette.accents[3])
                        .clickable { if (step < steps.lastIndex) step++ else onFinish() }
                        .padding(horizontal = 22.dp, vertical = 9.dp)
                ) {
                    Text(
                        when (step) {
                            0 -> "Start Setup →"
                            steps.lastIndex -> "Launch Portal ✓"
                            else -> "Next →"
                        },
                        color = palette.onAccent,
                        fontFamily = fontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickSettingsOverlay(
    palette: PortalThemePalette,
    fontFamily: FontFamily,
    hasRoot: Boolean,
    rgbEnabled: Boolean,
    rgbEffect: Int,
    hapticsEnabled: Boolean,
    bgmEnabled: Boolean,
    bgmStyle: BgmStyle,
    overlayEnabled: Boolean,
    onToggleRgb: () -> Unit,
    onCycleRgbEffect: () -> Unit,
    onToggleHaptics: () -> Unit,
    onToggleBgm: () -> Unit,
    onNextBgmTrack: () -> Unit,
    onOpenWifi: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onOpenAirplane: () -> Unit,
    onOpenSettings: () -> Unit,
    onCycleCpu: () -> Unit,
    onCycleFan: () -> Unit,
    onRescanRoms: () -> Unit,
    onOpenThemeStore: () -> Unit,
    onOpenOverlay: () -> Unit,
    onTakeScreenshot: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val hasAnbernic = remember { Rg477mHardware.hasAnbernicHardware(context) }
    var wifiLabel by remember { mutableStateOf(DeviceControls.readWifiLabel(context)) }
    var wifiOn by remember { mutableStateOf(DeviceControls.isWifiOn(context)) }
    var btOn by remember { mutableStateOf(DeviceControls.isBluetoothOn(context)) }
    var autoBright by remember { mutableStateOf(DeviceControls.isAutoBrightness(context)) }
    var brightness by remember { mutableIntStateOf(DeviceControls.readBrightnessPercent(context)) }
    var volume by remember { mutableIntStateOf(DeviceControls.readVolumePercent(context)) }
    // Follow the hardware volume keys while the Control Center is open.
    LaunchedEffect(Unit) {
        while (true) {
            delay(400L)
            val now = DeviceControls.readVolumePercent(context)
            if (now != volume) volume = now
        }
    }
    var fanMode by remember { mutableIntStateOf(Rg477mHardware.readFanMode(context)) }
    var cpuMode by remember { mutableIntStateOf(Rg477mHardware.readCpuMode(context)) }

    val cardShape = RoundedCornerShape(palette.radiusDp.dp)
    val pillShape = RoundedCornerShape(if (palette.pixel) 0.dp else 999.dp)
    val firstTileFocus = remember { FocusRequester() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.68f))
            .focusProperties { canFocus = false }
            .clickable(onClick = onDismiss)
            .padding(horizontal = 22.dp, vertical = 14.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(Brush.verticalGradient(listOf(palette.bgTop, palette.bgBottom)))
                .border(2.5.dp, palette.accents[3], cardShape)
                .overlayFocusTrap(firstTileFocus)
                .focusProperties { canFocus = false }
                .clickable {}
        ) {
            // RetroPortal-styled Control Center Header
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(if (palette.pixel) 0.dp else 3.dp))
                            .background(palette.accents[3])
                    )
                    Text(
                        "CONTROL CENTER",
                        color = palette.text,
                        fontFamily = fontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                    )
                }
                val closeShape = RoundedCornerShape(palette.radiusDp.dp.coerceAtMost(10.dp))
                Box(
                    modifier = Modifier
                        .clip(closeShape)
                        .background(palette.surface)
                        .border(1.dp, palette.dim.copy(alpha = 0.35f), closeShape)
                        .focusProperties { canFocus = false }
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        "Close",
                        color = palette.sub,
                        fontFamily = fontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            // Classic 4-color PortalRetro stripe
            Row(modifier = Modifier.fillMaxWidth().height(3.dp)) {
                palette.accents.forEach { c ->
                    Box(modifier = Modifier.weight(1f).fillMaxHeight().background(c))
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Row 1: 3 wide connectivity / native panel pills
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QsWideTile(
                        palette = palette,
                        fontFamily = fontFamily,
                        iconRes = R.drawable.ic_ui_wifi,
                        label = wifiLabel,
                        active = wifiOn,
                        modifier = Modifier.weight(1f).focusRequester(firstTileFocus),
                        onClick = onOpenWifi,
                    )
                    QsWideTile(
                        palette = palette,
                        fontFamily = fontFamily,
                        iconRes = R.drawable.ic_ui_bluetooth,
                        label = if (btOn) "On" else "Off",
                        active = btOn,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenBluetooth,
                    )
                    if (hasRoot) {
                        QsWideTile(
                            palette = palette,
                            fontFamily = fontFamily,
                            iconRes = R.drawable.ic_ui_rgb,
                            label = if (rgbEnabled) "RGB On" else "Off",
                            active = rgbEnabled,
                            modifier = Modifier.weight(1f),
                            onClick = onToggleRgb,
                        )
                    }
                }

                // Row 2: 4 clean labeled hardware toggles
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QsLabelTile(
                        palette = palette,
                        fontFamily = fontFamily,
                        iconRes = if (volume > 0) R.drawable.ic_ui_volume_on else R.drawable.ic_ui_volume_off,
                        title = "AUDIO",
                        value = if (volume > 0) "ON" else "MUTED",
                        active = volume > 0,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            DeviceControls.toggleMute(context)
                            volume = DeviceControls.readVolumePercent(context)
                        },
                    )
                    QsLabelTile(
                        palette = palette,
                        fontFamily = fontFamily,
                        iconRes = R.drawable.ic_ui_auto_brightness,
                        title = "AUTO BRT",
                        value = if (autoBright) "ON" else "OFF",
                        active = autoBright,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            DeviceControls.toggleAutoBrightness(context)
                            autoBright = DeviceControls.isAutoBrightness(context)
                        },
                    )
                    if (hasAnbernic) {
                        QsLabelTile(
                            palette = palette,
                            fontFamily = fontFamily,
                            iconRes = R.drawable.ic_ui_fan,
                            title = "FAN",
                            value = Rg477mHardware.fanLabel(fanMode).uppercase(),
                            active = fanMode > 0,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onCycleFan()
                                fanMode = Rg477mHardware.readFanMode(context)
                            },
                        )
                        QsLabelTile(
                            palette = palette,
                            fontFamily = fontFamily,
                            iconRes = R.drawable.ic_ui_power,
                            title = "POWER",
                            value = Rg477mHardware.cpuLabel(cpuMode).uppercase(),
                            active = cpuMode >= 2,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onCycleCpu()
                                cpuMode = Rg477mHardware.readCpuMode(context)
                            },
                        )
                    } else {
                        QsLabelTile(
                            palette = palette,
                            fontFamily = fontFamily,
                            iconRes = R.drawable.ic_ui_haptics,
                            title = "HAPTICS",
                            value = if (hapticsEnabled) "ON" else "OFF",
                            active = hapticsEnabled,
                            modifier = Modifier.weight(1f),
                            onClick = onToggleHaptics,
                        )
                        QsLabelTile(
                            palette = palette,
                            fontFamily = fontFamily,
                            iconRes = R.drawable.ic_ui_airplane,
                            title = "AIRPLANE",
                            value = "OPEN",
                            active = false,
                            modifier = Modifier.weight(1f),
                            onClick = onOpenAirplane,
                        )
                    }
                }

                // Row 3: 4 clean quick actions
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QsLabelTile(palette, fontFamily, R.drawable.ic_ui_rescan, "LIBRARY", "RESCAN", false, Modifier.weight(1f), onRescanRoms)
                    QsLabelTile(palette, fontFamily, R.drawable.ic_ui_themes, "STORE", "THEMES", false, Modifier.weight(1f), onOpenThemeStore)
                    QsLabelTile(palette, fontFamily, R.drawable.ic_ui_overlay, "IN-GAME", if (overlayEnabled) "OVERLAY ON" else "OVERLAY", overlayEnabled, Modifier.weight(1f), onOpenOverlay)
                    QsLabelTile(palette, fontFamily, R.drawable.ic_ui_camera, "CAPTURE", "SHOT", false, Modifier.weight(1f), onTakeScreenshot)
                }

                // Brightness Pill Slider
                QsPillSlider(
                    palette = palette,
                    fontFamily = fontFamily,
                    iconRes = R.drawable.ic_ui_brightness,
                    value = brightness / 100f,
                    rightLabel = "$brightness%",
                    onValueChange = { v ->
                        val pct = (v * 100f).toInt().coerceIn(5, 100)
                        brightness = pct
                        DeviceControls.writeBrightnessPercent(context, pct)
                    },
                )

                // Volume Pill Slider
                QsPillSlider(
                    palette = palette,
                    fontFamily = fontFamily,
                    iconRes = if (volume > 0) R.drawable.ic_ui_volume_on else R.drawable.ic_ui_volume_off,
                    value = volume / 100f,
                    rightLabel = if (volume == 0) "MUTE" else "$volume%",
                    onValueChange = { v ->
                        val pct = (v * 100f).toInt().coerceIn(0, 100)
                        volume = pct
                        DeviceControls.writeVolumePercent(context, pct)
                    },
                )

                // Bottom row: Music Mini-Player + Android Settings
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(palette.surface)
                        .border(1.dp, palette.dim.copy(alpha = 0.25f), cardShape)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(if (palette.pixel) 0.dp else 8.dp))
                            .background(palette.accents[3].copy(alpha = 0.2f))
                            .border(1.dp, palette.accents[3].copy(alpha = 0.6f), RoundedCornerShape(if (palette.pixel) 0.dp else 8.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_ui_music),
                            contentDescription = "Music",
                            colorFilter = ColorFilter.tint(palette.accents[3]),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (bgmEnabled) "Playing • ${bgmStyle.label}" else "Music Paused",
                            color = palette.text,
                            fontFamily = fontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "Haptics: ${if (hapticsEnabled) "ON" else "OFF"} • Theme: ${palette.nameEn}",
                            color = palette.sub,
                            fontFamily = fontFamily,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    FocusableChip(
                        palette = palette,
                        fontFamily = fontFamily,
                        label = if (bgmEnabled) "Next" else "Play",
                        bgColor = palette.surfaceSelected,
                        textColor = palette.text,
                        horizontalPad = 12,
                        verticalPad = 6,
                        fontSize = 11,
                        onClick = if (bgmEnabled) onNextBgmTrack else onToggleBgm,
                    )
                    FocusableChip(
                        palette = palette,
                        fontFamily = fontFamily,
                        label = if (bgmEnabled) "Off" else "Sys",
                        bgColor = palette.surfaceSelected,
                        textColor = palette.accents[3],
                        horizontalPad = 12,
                        verticalPad = 6,
                        fontSize = 11,
                        onClick = if (bgmEnabled) onToggleBgm else onOpenSettings,
                    )
                }

                // Bottom Handle
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(width = 48.dp, height = 4.dp)
                            .clip(pillShape)
                            .background(palette.dim.copy(alpha = 0.45f))
                            .focusProperties { canFocus = false }
                            .clickable(onClick = onDismiss)
                    )
                }
            }
        }
    }
}

@Composable
private fun QsWideTile(
    palette: PortalThemePalette,
    fontFamily: FontFamily,
    @DrawableRes iconRes: Int,
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.035f else 1f, tween(100), label = "qswScale")
    val shape = RoundedCornerShape(palette.radiusDp.dp)
    Row(
        modifier = modifier
            .height(48.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(if (active) palette.accents[3] else palette.surface)
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) palette.text else palette.dim.copy(alpha = 0.25f),
                shape = shape,
            )
            .restorableFocus()
            .onFocusChanged { focused = it.isFocused }
            // clickable is focusable itself; a separate .focusable() would be a second, outer focus
            // target that takes requestFocus() but never sees the A/Enter press.
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(if (palette.pixel) 0.dp else 8.dp))
                .background(if (active) palette.onAccent.copy(alpha = 0.2f) else palette.surfaceSelected),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(iconRes),
                contentDescription = label,
                colorFilter = ColorFilter.tint(if (active) palette.onAccent else palette.accents[3]),
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            label,
            color = if (active) palette.onAccent else palette.text,
            fontFamily = fontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun QsLabelTile(
    palette: PortalThemePalette,
    fontFamily: FontFamily,
    @DrawableRes iconRes: Int,
    title: String,
    value: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.035f else 1f, tween(100), label = "qslScale")
    val shape = RoundedCornerShape(palette.radiusDp.dp)
    Column(
        modifier = modifier
            .height(60.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(if (active) palette.accents[3] else palette.surface)
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) palette.text else palette.dim.copy(alpha = 0.25f),
                shape = shape,
            )
            .restorableFocus()
            .onFocusChanged { focused = it.isFocused }
            // clickable is focusable itself; a separate .focusable() would be a second, outer focus
            // target that takes requestFocus() but never sees the A/Enter press.
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = title,
            colorFilter = ColorFilter.tint(if (active) palette.onAccent else palette.accents[3]),
            modifier = Modifier.size(17.dp),
        )
        Text(
            title,
            color = if (active) palette.onAccent.copy(alpha = 0.8f) else palette.dim,
            fontFamily = fontFamily,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
        )
        Text(
            value,
            color = if (active) palette.onAccent else palette.text,
            fontFamily = fontFamily,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun QsPillSlider(
    palette: PortalThemePalette,
    fontFamily: FontFamily,
    @DrawableRes iconRes: Int,
    value: Float,
    rightLabel: String,
    onValueChange: (Float) -> Unit,
) {
    val shape = RoundedCornerShape(palette.radiusDp.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(shape)
            .background(palette.surface)
            .border(1.dp, palette.dim.copy(alpha = 0.25f), shape)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(if (palette.pixel) 0.dp else 8.dp))
                .background(palette.accents[3]),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(iconRes),
                contentDescription = null,
                colorFilter = ColorFilter.tint(palette.onAccent),
                modifier = Modifier.size(16.dp),
            )
        }
        Slider(
            value = value.coerceIn(0f, 1f),
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(
                thumbColor = palette.accents[3],
                activeTrackColor = palette.accents[3],
                inactiveTrackColor = palette.surfaceSelected,
            ),
        )
        Text(
            rightLabel,
            color = palette.text,
            fontFamily = fontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.widthIn(min = 42.dp),
            textAlign = TextAlign.End,
        )
    }
}
