package com.portalos.retroportal

import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.portalos.retroportal.data.AppLauncher
import com.portalos.retroportal.data.BgmPlayer
import com.portalos.retroportal.data.BgmStyle
import com.portalos.retroportal.data.CoverScraper
import com.portalos.retroportal.data.IconPackInfo
import com.portalos.retroportal.data.IconPackManager
import com.portalos.retroportal.data.InstalledApp
import com.portalos.retroportal.data.RaUserSummary
import com.portalos.retroportal.data.RetroAchievements
import com.portalos.retroportal.data.RetroGame
import com.portalos.retroportal.data.RetroSystemSpec
import com.portalos.retroportal.data.RetroSystems
import com.portalos.retroportal.data.RomCache
import com.portalos.retroportal.data.RomScanner
import com.portalos.retroportal.overlay.InGameOverlayService
import com.portalos.retroportal.overlay.Rg477mHardware
import com.portalos.retroportal.overlay.ScreenCaptureHelper
import com.portalos.retroportal.ui.screens.DeviceStatus
import com.portalos.retroportal.ui.screens.PortalRetroScreen
import com.portalos.retroportal.ui.theme.PortalThemePalette
import com.portalos.retroportal.ui.theme.PortalThemes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val prefs by lazy { getSharedPreferences("retroportal", MODE_PRIVATE) }
    private val secretPrefs by lazy { getSharedPreferences("retroportal_secrets", MODE_PRIVATE) }
    private lateinit var bgmPlayer: BgmPlayer
    private var globalKeyHandler: ((KeyEvent) -> Boolean)? = null

    private var romTreeUri = mutableStateOf<Uri?>(null)
    private var deviceWideScan = mutableStateOf(false)
    private var allFilesGranted = mutableStateOf(false)
    private var gamesBySystem = mutableStateOf<Map<String, List<RetroGame>>>(emptyMap())
    private var coverPaths = mutableStateOf<Map<String, String>>(emptyMap())
    private var scraping = mutableStateOf(false)
    private var scrapeStatus = mutableStateOf<String?>(null)
    private var favorites = mutableStateOf<Set<String>>(emptySet())
    private var hiddenSystems = mutableStateOf<Set<String>>(emptySet())
    private var autoHideEmpty = mutableStateOf(true)
    private var installedStandaloneIds = mutableStateOf<Set<String>>(emptySet())
    private var recentKeys = mutableStateOf<List<String>>(emptyList())
    private var playCounts = mutableStateOf<Map<String, Int>>(emptyMap())
    private var hapticsEnabled = mutableStateOf(true)
    private var pinnedHomeKeys = mutableStateOf<Set<String>>(emptySet())
    private var swapButtons = mutableStateOf(false)
    private var l1r1TabSwitch = mutableStateOf(true)
    private var showOnboarding = mutableStateOf(false)
    private var collections = mutableStateOf<Map<String, Set<String>>>(emptyMap())
    private var raUsername = mutableStateOf("")
    private var raApiKey = mutableStateOf("")
    private var raSummary = mutableStateOf<RaUserSummary?>(null)
    private var raStatus = mutableStateOf<String?>(null)
    private var installedApps = mutableStateOf<List<InstalledApp>>(emptyList())
    private var iconPacks = mutableStateOf<List<IconPackInfo>>(emptyList())
    private var activeIconPackPkg = mutableStateOf<String?>(null)
    private var emulatorOverrides = mutableStateOf<Map<String, String>>(emptyMap())
    private var availableEmulators = mutableStateOf<Map<String, List<Pair<String, String>>>>(emptyMap())
    private var deviceStatus = mutableStateOf(DeviceStatus())
    private var storageRootsCount = mutableIntStateOf(0)
    private var scanning = mutableStateOf(false)
    private var statusMessage = mutableStateOf<String?>(null)
    private var activeTheme = mutableStateOf(PortalThemes.all.first())
    private var installedStoreThemes = mutableStateOf<Set<String>>(emptySet())
    private var homeLayout = mutableStateOf("dashboard")
    private var homeShowHero = mutableStateOf(true)
    private var homeShowRa = mutableStateOf(true)
    private var homeShowRescan = mutableStateOf(true)
    private var homeShowPinned = mutableStateOf(true)
    private var homeShowRecent = mutableStateOf(true)
    private var homeShowCollections = mutableStateOf(true)
    private var homeShowSystems = mutableStateOf(true)
    private var homeShowHints = mutableStateOf(true)
    private var homeShowCustomizeBtn = mutableStateOf(true)
    private var scanlinesOverride = mutableFloatStateOf(-1f)
    private var radiusOverride = mutableFloatStateOf(-1f)
    private var gameGridView = mutableStateOf(true)
    private var bgmEnabled = mutableStateOf(true)
    private var bgmStyle = mutableStateOf(BgmStyle.ZEN)
    private var bgmVolume = mutableIntStateOf(5)
    private var launchJingle = mutableStateOf(true)
    private var overlayEnabled = mutableStateOf(false)
    private var overlayHotkey = mutableStateOf("l3_r3")
    private var overlayHudDefault = mutableStateOf(false)
    private var canDrawOverlays = mutableStateOf(false)
    private var canWriteSysSettings = mutableStateOf(false)
    private var hasCapturePerm = mutableStateOf(false)
    private var rgbEnabled = mutableStateOf(true)
    private var rgbEffect = mutableIntStateOf(3)
    private var rgbBrightness = mutableIntStateOf(50)
    private var hasRoot = mutableStateOf(false)
    private var rootChecked = false
    private var pendingQuickScreenshot = false

    private val requestScreenCapture =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
            if (res.resultCode == RESULT_OK && res.data != null) {
                ScreenCaptureHelper.storePermission(res.resultCode, res.data)
                hasCapturePerm.value = true
                if (overlayEnabled.value && Settings.canDrawOverlays(this)) {
                    // Restart so the foreground service also gets the mediaProjection type.
                    InGameOverlayService.start(this)
                }
                if (pendingQuickScreenshot) {
                    InGameOverlayService.screenshot(this)
                } else {
                    statusMessage.value = "Screen Capture ready (Screenshot & Video)"
                }
            } else {
                statusMessage.value = "Screen Capture cancelled"
            }
            pendingQuickScreenshot = false
        }

    private val requestLegacyStorage =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            allFilesGranted.value = granted
            if (granted) {
                deviceWideScan.value = true
                prefs.edit().putBoolean("device_wide_scan", true).apply()
                scanLibrary()
            } else {
                statusMessage.value = "Storage permission denied"
            }
        }

    private val pickRomFolder = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
            prefs.edit().putString("rom_tree_uri", uri.toString()).apply()
            romTreeUri.value = uri
            scanLibrary()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableImmersiveFullscreen()

        bgmPlayer = BgmPlayer(this)
        bgmEnabled.value = prefs.getBoolean("bgm_enabled", true)
        bgmStyle.value = BgmStyle.byId(prefs.getString("bgm_style", BgmStyle.ZEN.id))
        bgmVolume.intValue = prefs.getInt("bgm_volume", 5).coerceIn(1, 10)
        launchJingle.value = prefs.getBoolean("launch_jingle", true)
        bgmPlayer.enabled = bgmEnabled.value
        bgmPlayer.style = bgmStyle.value
        bgmPlayer.volumeLevel = bgmVolume.intValue

        activeTheme.value = PortalThemes.byId(prefs.getString("theme_id", "portal"))
        installedStoreThemes.value = prefs.getStringSet("installed_store_themes", emptySet())?.toSet() ?: emptySet()
        homeLayout.value = prefs.getString("home_layout", "dashboard") ?: "dashboard"
        homeShowHero.value = prefs.getBoolean("home_show_hero", true)
        homeShowRa.value = prefs.getBoolean("home_show_ra", true)
        homeShowRescan.value = prefs.getBoolean("home_show_rescan", true)
        homeShowPinned.value = prefs.getBoolean("home_show_pinned", true)
        homeShowRecent.value = prefs.getBoolean("home_show_recent", true)
        homeShowCollections.value = prefs.getBoolean("home_show_collections", true)
        homeShowSystems.value = prefs.getBoolean("home_show_systems", true)
        homeShowHints.value = prefs.getBoolean("home_show_hints", true)
        homeShowCustomizeBtn.value = prefs.getBoolean("home_show_customize_btn", true)
        scanlinesOverride.floatValue = prefs.getFloat("scanlines_override", -1f)
        radiusOverride.floatValue = prefs.getFloat("radius_override", -1f)
        gameGridView.value = prefs.getBoolean("game_grid_view", true)
        activeIconPackPkg.value = prefs.getString("icon_pack_pkg", null)?.takeIf { it.isNotBlank() }
        favorites.value = prefs.getStringSet("favorites", emptySet())?.toSet() ?: emptySet()
        hiddenSystems.value = prefs.getStringSet("hidden_systems", emptySet())?.toSet() ?: emptySet()
        autoHideEmpty.value = prefs.getBoolean("auto_hide_empty", true)
        recentKeys.value = prefs.getString("recent_keys", "")
            ?.split('\n')?.filter { it.isNotBlank() } ?: emptyList()
        hapticsEnabled.value = prefs.getBoolean("haptics_enabled", true)
        pinnedHomeKeys.value = prefs.getStringSet("pinned_home_keys", emptySet())?.toSet() ?: emptySet()
        swapButtons.value = prefs.getBoolean("swap_buttons", false)
        l1r1TabSwitch.value = prefs.getBoolean("l1r1_tab_switch", true)
        showOnboarding.value = !prefs.getBoolean("onboarding_done", false)
        overlayEnabled.value = prefs.getBoolean("overlay_enabled", false)
        overlayHotkey.value = prefs.getString("overlay_hotkey", "l3_r3") ?: "l3_r3"
        overlayHudDefault.value = prefs.getBoolean("overlay_hud_default", false)
        canDrawOverlays.value = Settings.canDrawOverlays(this)
        canWriteSysSettings.value = Rg477mHardware.canWriteSettings(this)
        hasCapturePerm.value = ScreenCaptureHelper.hasPermission()
        rgbEnabled.value = Rg477mHardware.readRgbEnabled(this)
        rgbEffect.intValue = Rg477mHardware.readRgbEffect(this)
        rgbBrightness.intValue = Rg477mHardware.readRgbBrightness(this)
        playCounts.value = loadPlayCounts()
        collections.value = loadCollections()
        raUsername.value = prefs.getString("ra_user", "") ?: ""
        // Migrate legacy RA API key out of the backed-up prefs file into the backup-excluded file.
        val legacyKey = prefs.getString("ra_key", null)
        if (!legacyKey.isNullOrBlank()) {
            secretPrefs.edit().putString("ra_key", legacyKey).apply()
            prefs.edit().remove("ra_key").apply()
            raApiKey.value = legacyKey
        } else {
            raApiKey.value = secretPrefs.getString("ra_key", "") ?: ""
        }

        val emuMap = mutableMapOf<String, String>()
        for (spec in RetroSystems.all) {
            prefs.getString("emu_${spec.id}", null)?.takeIf { it.isNotBlank() }?.let {
                emuMap[spec.id] = it
            }
        }
        emulatorOverrides.value = emuMap

        deviceWideScan.value = prefs.getBoolean("device_wide_scan", false)
        allFilesGranted.value = hasAllFilesAccess()
        prefs.getString("rom_tree_uri", null)?.let { saved ->
            romTreeUri.value = Uri.parse(saved)
        }

        refreshAppsAndPacks()
        refreshEmulators()
        deviceStatus.value = readDeviceStatus()

        // Load cached ROM library immediately on boot; only scan when cache is empty.
        lifecycleScope.launch {
            val cached = RomCache.load(this@MainActivity)
            if (cached.isNotEmpty()) {
                gamesBySystem.value = cached
                coverPaths.value = CoverScraper.existingCoverPaths(this@MainActivity, cached)
                val total = cached.values.sumOf { it.size }
                statusMessage.value = "Loaded $total cached games"
            } else if ((deviceWideScan.value && allFilesGranted.value) || romTreeUri.value != null) {
                scanLibrary()
            }
        }

        lifecycleScope.launch {
            while (true) {
                deviceStatus.value = readDeviceStatus()
                delay(5_000L)
            }
        }

        setContent {
            PortalRetroScreen(
                palette = activeTheme.value,
                gameGridView = gameGridView.value,
                deviceStatus = deviceStatus.value,
                gamesBySystem = gamesBySystem.value,
                coverPaths = coverPaths.value,
                favorites = favorites.value,
                hiddenSystems = hiddenSystems.value,
                autoHideEmpty = autoHideEmpty.value,
                installedStandaloneIds = installedStandaloneIds.value,
                recentKeys = recentKeys.value,
                playCounts = playCounts.value,
                hapticsEnabled = hapticsEnabled.value,
                pinnedHomeKeys = pinnedHomeKeys.value,
                onTogglePinHome = { pinKey ->
                    val next = pinnedHomeKeys.value.toMutableSet()
                    val added = next.add(pinKey)
                    if (!added) next.remove(pinKey)
                    pinnedHomeKeys.value = next
                    prefs.edit().putStringSet("pinned_home_keys", next).apply()
                    statusMessage.value = if (added) "Pinned to Home" else "Unpinned from Home"
                },
                swapButtons = swapButtons.value,
                onToggleSwapButtons = {
                    val next = !swapButtons.value
                    swapButtons.value = next
                    prefs.edit().putBoolean("swap_buttons", next).apply()
                    statusMessage.value = if (next) "Button layout: Nintendo (A/B & X/Y swapped)" else "Button layout: Standard"
                },
                l1r1TabSwitch = l1r1TabSwitch.value,
                onToggleL1R1TabSwitch = {
                    val next = !l1r1TabSwitch.value
                    l1r1TabSwitch.value = next
                    prefs.edit().putBoolean("l1r1_tab_switch", next).apply()
                    statusMessage.value = "L1/R1 tab switching: ${if (next) "ON" else "OFF"}"
                },
                showOnboarding = showOnboarding.value,
                onCompleteOnboarding = {
                    showOnboarding.value = false
                    prefs.edit().putBoolean("onboarding_done", true).apply()
                    statusMessage.value = "Setup complete — welcome to Portal Retro!"
                },
                onRelaunchOnboarding = {
                    showOnboarding.value = true
                },
                collections = collections.value,
                raUsername = raUsername.value,
                raApiKey = raApiKey.value,
                raSummary = raSummary.value,
                raStatus = raStatus.value,
                onSaveRaCredentials = { user, key ->
                    raUsername.value = user.trim()
                    raApiKey.value = key.trim()
                    prefs.edit().putString("ra_user", raUsername.value).remove("ra_key").apply()
                    secretPrefs.edit().putString("ra_key", raApiKey.value).apply()
                    refreshRetroAchievements()
                },
                onRefreshRa = { refreshRetroAchievements() },
                onCreateCollection = { name ->
                    val clean = name.trim()
                    if (clean.isNotEmpty() && clean !in collections.value) {
                        val next = collections.value.toMutableMap()
                        next[clean] = emptySet()
                        collections.value = next
                        saveCollections(next)
                        statusMessage.value = "Created collection: $clean"
                    }
                },
                onDeleteCollection = { name ->
                    val next = collections.value.toMutableMap()
                    next.remove(name)
                    collections.value = next
                    saveCollections(next)
                    statusMessage.value = "Deleted collection: $name"
                },
                onToggleGameInCollection = { colName, game ->
                    val next = collections.value.toMutableMap()
                    val set = (next[colName] ?: emptySet()).toMutableSet()
                    val added = set.add(game.key)
                    if (!added) set.remove(game.key)
                    next[colName] = set
                    collections.value = next
                    saveCollections(next)
                    statusMessage.value = if (added) "Added to $colName" else "Removed from $colName"
                },
                onToggleHaptics = {
                    val next = !hapticsEnabled.value
                    hapticsEnabled.value = next
                    prefs.edit().putBoolean("haptics_enabled", next).apply()
                    statusMessage.value = "Haptic feedback: ${if (next) "ON" else "OFF"}"
                },
                installedApps = installedApps.value,
                iconPacks = iconPacks.value,
                activeIconPackPkg = activeIconPackPkg.value,
                emulatorOverrides = emulatorOverrides.value,
                availableEmulators = availableEmulators.value,
                bgmEnabled = bgmEnabled.value,
                bgmStyle = bgmStyle.value,
                bgmVolume = bgmVolume.intValue,
                launchJingle = launchJingle.value,
                romRootLabel = romTreeUri.value?.lastPathSegment,
                storageRootsCount = storageRootsCount.intValue,
                deviceWideScan = deviceWideScan.value,
                allFilesGranted = allFilesGranted.value,
                scanning = scanning.value,
                scraping = scraping.value,
                scrapeStatus = scrapeStatus.value,
                statusMessage = statusMessage.value,
                onPickRomFolder = { pickRomFolder.launch(null) },
                onToggleDeviceWideScan = { toggleDeviceWideScan() },
                onRescanRoms = { scanLibrary() },
                onScrapeCovers = { startCoverScrape() },
                onToggleAutoHideEmpty = {
                    val next = !autoHideEmpty.value
                    autoHideEmpty.value = next
                    prefs.edit().putBoolean("auto_hide_empty", next).apply()
                    statusMessage.value = "Auto-hide empty systems: ${if (next) "ON" else "OFF"}"
                },
                onToggleHideSystem = { sysId ->
                    val next = hiddenSystems.value.toMutableSet()
                    val removed = !next.add(sysId)
                    if (removed) next.remove(sysId)
                    hiddenSystems.value = next
                    prefs.edit().putStringSet("hidden_systems", next).apply()
                    statusMessage.value = if (removed) "Shown: $sysId" else "Hidden: $sysId"
                },
                onUnhideAllSystems = {
                    hiddenSystems.value = emptySet()
                    prefs.edit().putStringSet("hidden_systems", emptySet()).apply()
                    statusMessage.value = "All hidden systems restored"
                },
                onOpenSystemApp = { spec ->
                    val preferred = emulatorOverrides.value[spec.id]
                    val pkg = listOfNotNull(preferred).firstOrNull { packageManager.getLaunchIntentForPackage(it) != null }
                        ?: spec.standalonePackages.firstOrNull { packageManager.getLaunchIntentForPackage(it) != null }
                    if (pkg != null && AppLauncher.launchApp(this, pkg)) {
                        bgmPlayer.pause()
                        statusMessage.value = "Launching ${spec.name}..."
                    } else {
                        statusMessage.value = "${spec.name} is not installed"
                    }
                },
                onToggleFavorite = { game ->
                    val next = favorites.value.toMutableSet()
                    if (!next.add(game.key)) next.remove(game.key)
                    favorites.value = next
                    prefs.edit().putStringSet("favorites", next).apply()
                    statusMessage.value = if (game.key in next) "Favorited: ${game.title}" else "Removed favorite: ${game.title}"
                },
                onLaunchGame = { spec, game ->
                    recordRecent(game.key)
                    bgmPlayer.pause()
                    if (launchJingle.value) bgmPlayer.playLaunchJingle()
                    val preferred = emulatorOverrides.value[spec.id]
                    val ok = AppLauncher.launchGame(this, spec, game, preferred)
                    statusMessage.value = if (ok) "Launching ${game.title}..." else "No emulator installed for ${spec.name}"
                    if (!ok && bgmEnabled.value) bgmPlayer.startIfNeeded()
                },
                onLaunchApp = { app ->
                    bgmPlayer.pause()
                    val ok = AppLauncher.launchApp(this, app.packageName)
                    if (!ok) {
                        statusMessage.value = "Could not launch ${app.label}"
                        if (bgmEnabled.value) bgmPlayer.startIfNeeded()
                    }
                },
                onSelectTheme = { theme: PortalThemePalette ->
                    activeTheme.value = theme
                    prefs.edit().putString("theme_id", theme.id).apply()
                    refreshOverlayTheme()
                    statusMessage.value = "Theme: ${theme.nameEn}"
                },
                installedStoreThemes = installedStoreThemes.value,
                onInstallStoreTheme = { themeId ->
                    val next = installedStoreThemes.value.toMutableSet()
                    next.add(themeId)
                    installedStoreThemes.value = next
                    prefs.edit().putStringSet("installed_store_themes", next).apply()
                    val t = PortalThemes.byId(themeId)
                    activeTheme.value = t
                    prefs.edit().putString("theme_id", t.id).apply()
                    refreshOverlayTheme()
                    statusMessage.value = "Installed & applied: ${t.nameEn}"
                },
                homeLayout = homeLayout.value,
                homeShowHero = homeShowHero.value,
                homeShowRa = homeShowRa.value,
                homeShowRescan = homeShowRescan.value,
                homeShowPinned = homeShowPinned.value,
                homeShowRecent = homeShowRecent.value,
                homeShowCollections = homeShowCollections.value,
                homeShowSystems = homeShowSystems.value,
                homeShowHints = homeShowHints.value,
                homeShowCustomizeBtn = homeShowCustomizeBtn.value,
                scanlinesOverride = scanlinesOverride.floatValue,
                radiusOverride = radiusOverride.floatValue,
                onCycleHomeLayout = {
                    val order = listOf("dashboard", "grid", "hero")
                    val idx = order.indexOf(homeLayout.value)
                    val next = order[(idx + 1) % order.size]
                    homeLayout.value = next
                    prefs.edit().putString("home_layout", next).apply()
                    statusMessage.value = "Home layout: ${next.replaceFirstChar { it.uppercase() }}"
                },
                onToggleHomeWidget = { key ->
                    when (key) {
                        "hero" -> { homeShowHero.value = !homeShowHero.value; prefs.edit().putBoolean("home_show_hero", homeShowHero.value).apply() }
                        "ra" -> { homeShowRa.value = !homeShowRa.value; prefs.edit().putBoolean("home_show_ra", homeShowRa.value).apply() }
                        "rescan" -> { homeShowRescan.value = !homeShowRescan.value; prefs.edit().putBoolean("home_show_rescan", homeShowRescan.value).apply() }
                        "pinned" -> { homeShowPinned.value = !homeShowPinned.value; prefs.edit().putBoolean("home_show_pinned", homeShowPinned.value).apply() }
                        "recent" -> { homeShowRecent.value = !homeShowRecent.value; prefs.edit().putBoolean("home_show_recent", homeShowRecent.value).apply() }
                        "collections" -> { homeShowCollections.value = !homeShowCollections.value; prefs.edit().putBoolean("home_show_collections", homeShowCollections.value).apply() }
                        "systems" -> { homeShowSystems.value = !homeShowSystems.value; prefs.edit().putBoolean("home_show_systems", homeShowSystems.value).apply() }
                        "hints" -> { homeShowHints.value = !homeShowHints.value; prefs.edit().putBoolean("home_show_hints", homeShowHints.value).apply() }
                        "customize_btn" -> { homeShowCustomizeBtn.value = !homeShowCustomizeBtn.value; prefs.edit().putBoolean("home_show_customize_btn", homeShowCustomizeBtn.value).apply() }
                    }
                },
                onCycleScanlines = {
                    val opts = listOf(-1f, 0f, 0.08f, 0.16f)
                    val idx = opts.indexOfFirst { it == scanlinesOverride.floatValue }
                    val next = opts[(idx + 1) % opts.size]
                    scanlinesOverride.floatValue = next
                    prefs.edit().putFloat("scanlines_override", next).apply()
                },
                onCycleRadius = {
                    val opts = listOf(-1f, 0f, 10f, 20f)
                    val idx = opts.indexOfFirst { it == radiusOverride.floatValue }
                    val next = opts[(idx + 1) % opts.size]
                    radiusOverride.floatValue = next
                    prefs.edit().putFloat("radius_override", next).apply()
                    refreshOverlayTheme()
                },
                onToggleGameView = {
                    val next = !gameGridView.value
                    gameGridView.value = next
                    prefs.edit().putBoolean("game_grid_view", next).apply()
                    statusMessage.value = "Game view: ${if (next) "Tiles" else "List"}"
                },
                onSelectIconPack = { pkg ->
                    activeIconPackPkg.value = pkg
                    prefs.edit().putString("icon_pack_pkg", pkg ?: "").apply()
                    refreshAppsAndPacks()
                    statusMessage.value = if (pkg == null) "Icons: Default" else "Icons applied"
                },
                onCycleEmulator = { spec ->
                    val options = availableEmulators.value[spec.id].orEmpty()
                    if (options.isEmpty()) {
                        statusMessage.value = "No emulator installed for ${spec.name}"
                    } else {
                        val cur = emulatorOverrides.value[spec.id]
                        val idx = options.indexOfFirst { it.first == cur }
                        val next = options[(idx + 1) % options.size]
                        val map = emulatorOverrides.value.toMutableMap()
                        map[spec.id] = next.first
                        emulatorOverrides.value = map
                        prefs.edit().putString("emu_${spec.id}", next.first).apply()
                        statusMessage.value = "${spec.shortName}: ${next.second}"
                    }
                },
                onToggleBgm = {
                    val next = !bgmEnabled.value
                    bgmEnabled.value = next
                    bgmPlayer.enabled = next
                    prefs.edit().putBoolean("bgm_enabled", next).apply()
                    if (next) bgmPlayer.startIfNeeded() else bgmPlayer.stop()
                },
                onCycleBgmStyle = {
                    val list = BgmStyle.entries
                    val next = list[(bgmStyle.value.ordinal + 1) % list.size]
                    bgmStyle.value = next
                    bgmPlayer.style = next
                    prefs.edit().putString("bgm_style", next.id).apply()
                    if (bgmEnabled.value) bgmPlayer.playNext()
                    statusMessage.value = "Music: ${next.label}"
                },
                onCycleBgmVolume = {
                    val next = (bgmVolume.intValue % 10) + 1
                    bgmVolume.intValue = next
                    bgmPlayer.volumeLevel = next
                    bgmPlayer.applyVolume()
                    prefs.edit().putInt("bgm_volume", next).apply()
                },
                onNextBgmTrack = {
                    if (bgmEnabled.value) {
                        bgmPlayer.playNext()
                        statusMessage.value = "Next track (${bgmStyle.value.label})"
                    }
                },
                bgmTrackTitle = { bgmPlayer.currentTrackTitle },
                onToggleLaunchJingle = {
                    val next = !launchJingle.value
                    launchJingle.value = next
                    prefs.edit().putBoolean("launch_jingle", next).apply()
                },
                overlayEnabled = overlayEnabled.value,
                overlayHotkey = overlayHotkey.value,
                overlayHudDefault = overlayHudDefault.value,
                canDrawOverlays = canDrawOverlays.value,
                canWriteSysSettings = canWriteSysSettings.value,
                hasCapturePerm = hasCapturePerm.value,
                onToggleOverlay = {
                    if (!Settings.canDrawOverlays(this)) {
                        startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                        statusMessage.value = "Grant 'Display over other apps' permission"
                    } else {
                        val next = !overlayEnabled.value
                        overlayEnabled.value = next
                        prefs.edit().putBoolean("overlay_enabled", next).apply()
                        if (next) InGameOverlayService.start(this) else InGameOverlayService.stop(this)
                        statusMessage.value = "In-Game Overlay: ${if (next) "ON" else "OFF"}"
                    }
                },
                onGrantOverlayPerm = {
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                },
                onGrantWriteSettings = {
                    startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName")))
                },
                onOpenHotkeyAccessibility = {
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    statusMessage.value = "Enable 'Portal Retro In-Game Hotkey'"
                },
                onCycleOverlayHotkey = {
                    val order = listOf("l3_r3", "f10", "select_start")
                    val idx = order.indexOf(overlayHotkey.value)
                    val next = order[(idx + 1) % order.size]
                    overlayHotkey.value = next
                    prefs.edit().putString("overlay_hotkey", next).apply()
                    statusMessage.value = "Overlay hotkey: ${
                        when (next) {
                            "f10" -> "F10 (RG Key)"
                            "select_start" -> "SELECT + START"
                            else -> "L3 + R3"
                        }
                    }"
                },
                onToggleOverlayHudDefault = {
                    val next = !overlayHudDefault.value
                    overlayHudDefault.value = next
                    prefs.edit().putBoolean("overlay_hud_default", next).apply()
                    if (InGameOverlayService.isRunning) {
                        startService(Intent(this, InGameOverlayService::class.java).setAction(InGameOverlayService.ACTION_TOGGLE_HUD))
                    }
                    statusMessage.value = "Default HUD: ${if (next) "ON" else "OFF"}"
                },
                onRequestScreenCapture = {
                    val mgr = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                    requestScreenCapture.launch(mgr.createScreenCaptureIntent())
                },
                onTestOpenOverlay = {
                    if (!Settings.canDrawOverlays(this)) {
                        startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                    } else {
                        InGameOverlayService.togglePanel(this)
                    }
                },
                hasRoot = hasRoot.value,
                rgbEnabled = rgbEnabled.value,
                rgbEffect = rgbEffect.intValue,
                rgbBrightness = rgbBrightness.intValue,
                onToggleRgb = {
                    if (!Rg477mHardware.canWriteSettings(this)) {
                        startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName")))
                        statusMessage.value = "Grant 'Modify system settings' for RGB LEDs"
                    } else {
                        val next = !rgbEnabled.value
                        if (Rg477mHardware.writeRgbEnabled(this, next)) {
                            rgbEnabled.value = next
                            statusMessage.value = "RGB Lighting: ${if (next) "ON" else "OFF"}"
                        } else {
                            statusMessage.value = "Could not update RGB LED setting"
                        }
                    }
                },
                onCycleRgbEffect = {
                    if (!Rg477mHardware.canWriteSettings(this)) {
                        startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName")))
                        statusMessage.value = "Grant 'Modify system settings' for RGB LEDs"
                    } else {
                        val list = Rg477mHardware.RGB_EFFECTS
                        val idx = list.indexOfFirst { it.first == rgbEffect.intValue }
                        val next = list[(idx + 1) % list.size]
                        if (Rg477mHardware.writeRgbEffect(this, next.first)) {
                            rgbEffect.intValue = next.first
                            statusMessage.value = "RGB Effect: ${next.second}"
                        } else {
                            statusMessage.value = "Could not update RGB effect"
                        }
                    }
                },
                onCycleRgbBrightness = {
                    if (!Rg477mHardware.canWriteSettings(this)) {
                        startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName")))
                        statusMessage.value = "Grant 'Modify system settings' for RGB LEDs"
                    } else {
                        val levels = Rg477mHardware.RGB_BRIGHTNESS_LEVELS
                        val idx = levels.indexOfFirst { it >= rgbBrightness.intValue }.let { if (it < 0) 0 else it }
                        val next = levels[(idx + 1) % levels.size]
                        if (Rg477mHardware.writeRgbBrightness(this, next)) {
                            rgbBrightness.intValue = next
                            statusMessage.value = "RGB Brightness: $next%"
                        } else {
                            statusMessage.value = "Could not update RGB brightness"
                        }
                    }
                },
                onOpenWifiSettings = {
                    runCatching { startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
                },
                onOpenBluetoothSettings = {
                    runCatching { startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
                },
                onOpenAirplaneSettings = {
                    runCatching { startActivity(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)) }
                },
                onOpenAndroidSettings = {
                    runCatching { startActivity(Intent(Settings.ACTION_SETTINGS)) }
                },
                onCycleCpuMode = {
                    if (!Rg477mHardware.canWriteSettings(this)) {
                        startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName")))
                    } else {
                        val modes = Rg477mHardware.CPU_MODES
                        val cur = Rg477mHardware.readCpuMode(this)
                        val idx = modes.indexOfFirst { it.first == cur }
                        val next = modes[(idx + 1) % modes.size]
                        Rg477mHardware.writeCpuMode(this, next.first)
                        statusMessage.value = "Power profile: ${next.second}"
                    }
                },
                onCycleFanMode = {
                    if (!Rg477mHardware.canWriteSettings(this)) {
                        startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName")))
                    } else {
                        val modes = Rg477mHardware.FAN_MODES
                        val cur = Rg477mHardware.readFanMode(this)
                        val idx = modes.indexOfFirst { it.first == cur }
                        val next = modes[(idx + 1) % modes.size]
                        Rg477mHardware.writeFanMode(this, next.first)
                        statusMessage.value = "Fan speed: ${next.second}"
                    }
                },
                onTakeQuickScreenshot = {
                    // Capture runs inside the overlay foreground service (required for MediaProjection).
                    if (!ScreenCaptureHelper.hasPermission()) {
                        pendingQuickScreenshot = true
                        val mgr = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                        requestScreenCapture.launch(mgr.createScreenCaptureIntent())
                    } else {
                        InGameOverlayService.screenshot(this)
                    }
                },
                onRegisterKeyHandler = { handler -> globalKeyHandler = handler },
            )
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (showOnboarding.value) return super.dispatchKeyEvent(event)
        val code = event.keyCode
        val isL1R1 = (code == KeyEvent.KEYCODE_BUTTON_L1 || code == KeyEvent.KEYCODE_BUTTON_R1) && l1r1TabSwitch.value
        val isOtherGlobal = code == KeyEvent.KEYCODE_BUTTON_START ||
            code == KeyEvent.KEYCODE_BUTTON_SELECT ||
            code == KeyEvent.KEYCODE_BUTTON_R2 ||
            (!swapButtons.value && code == KeyEvent.KEYCODE_BUTTON_B)
        if (isL1R1 || isOtherGlobal) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                if (globalKeyHandler?.invoke(event) == true) return true
            } else if (event.action == KeyEvent.ACTION_UP) {
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onResume() {
        super.onResume()
        enableImmersiveFullscreen()
        refreshAppsAndPacks()
        refreshEmulators()
        deviceStatus.value = readDeviceStatus()
        canDrawOverlays.value = Settings.canDrawOverlays(this)
        canWriteSysSettings.value = Rg477mHardware.canWriteSettings(this)
        hasCapturePerm.value = ScreenCaptureHelper.hasPermission()
        checkRootOnce()
        rgbEnabled.value = Rg477mHardware.readRgbEnabled(this)
        rgbEffect.intValue = Rg477mHardware.readRgbEffect(this)
        rgbBrightness.intValue = Rg477mHardware.readRgbBrightness(this)
        if (overlayEnabled.value && canDrawOverlays.value && !InGameOverlayService.isRunning) {
            InGameOverlayService.start(this)
        }
        if (bgmEnabled.value) bgmPlayer.startIfNeeded()
        val granted = hasAllFilesAccess()
        val wasGranted = allFilesGranted.value
        allFilesGranted.value = granted
        if (deviceWideScan.value && granted && !wasGranted) {
            scanLibrary()
        }
    }

    /** The overlay's edge handle and HUD are drawn once; rebuild them so a new theme shows right away. */
    private fun refreshOverlayTheme() {
        // ACTION_START re-creates the edge handle and HUD with the current palette.
        if (overlayEnabled.value && InGameOverlayService.isRunning) InGameOverlayService.start(this)
    }

    /**
     * Root detection spawns a process, so it runs once per app start and off the main thread
     * (it used to run on every onResume, i.e. every return from a game, and repeat its status message).
     */
    private fun checkRootOnce() {
        if (rootChecked) return
        rootChecked = true
        lifecycleScope.launch {
            val rooted = withContext(Dispatchers.IO) { Rg477mHardware.isDeviceRooted() }
            hasRoot.value = rooted
            if (rooted) statusMessage.value = "Root detected — RGB control enabled in Settings & Control Center"
        }
    }

    override fun onPause() {
        super.onPause()
        bgmPlayer.pause()
    }

    override fun onDestroy() {
        super.onDestroy()
        bgmPlayer.stop()
    }

    private fun refreshAppsAndPacks() {
        val packPkg = activeIconPackPkg.value
        lifecycleScope.launch {
            val (packs, apps) = withContext(Dispatchers.IO) {
                val p = IconPackManager.discoverIconPacks(this@MainActivity)
                val loaded = packPkg?.let { IconPackManager.loadPack(this@MainActivity, it) }
                p to AppLauncher.loadInstalledApps(this@MainActivity, loaded)
            }
            iconPacks.value = packs
            installedApps.value = apps
        }
    }

    private fun refreshEmulators() {
        lifecycleScope.launch {
            val (map, standalone, rootsCount) = withContext(Dispatchers.IO) {
                val emuMap = mutableMapOf<String, List<Pair<String, String>>>()
                val standaloneSet = mutableSetOf<String>()
                for (spec in RetroSystems.all) {
                    emuMap[spec.id] = AppLauncher.availableEmulatorsFor(this@MainActivity, spec)
                    if (AppLauncher.isAnyStandaloneInstalled(this@MainActivity, spec)) standaloneSet.add(spec.id)
                }
                val roots = RomScanner.discoverStorageRoots(this@MainActivity).size
                Triple(emuMap, standaloneSet, roots)
            }
            availableEmulators.value = map
            installedStandaloneIds.value = standalone
            storageRootsCount.intValue = rootsCount
        }
    }

    private fun hasAllFilesAccess(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.READ_EXTERNAL_STORAGE,
            ) == PackageManager.PERMISSION_GRANTED
        }

    private fun toggleDeviceWideScan() {
        if (deviceWideScan.value) {
            deviceWideScan.value = false
            prefs.edit().putBoolean("device_wide_scan", false).apply()
            statusMessage.value = "Device-wide ROM scan turned off"
            if (romTreeUri.value != null) scanLibrary()
            return
        }
        if (hasAllFilesAccess()) {
            deviceWideScan.value = true
            prefs.edit().putBoolean("device_wide_scan", true).apply()
            scanLibrary()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            deviceWideScan.value = true
            prefs.edit().putBoolean("device_wide_scan", true).apply()
            statusMessage.value = "Grant All Files Access to scan internal + SD card"
            val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = Uri.parse("package:$packageName")
            }
            runCatching { startActivity(intent) }.onFailure {
                runCatching { startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
            }
        } else {
            requestLegacyStorage.launch(android.Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    private fun recordRecent(key: String) {
        val next = (listOf(key) + recentKeys.value.filter { it != key }).take(24)
        recentKeys.value = next
        prefs.edit().putString("recent_keys", next.joinToString("\n")).apply()

        val counts = playCounts.value.toMutableMap()
        val updated = (counts[key] ?: 0) + 1
        counts[key] = updated
        playCounts.value = counts
        savePlayCounts(counts)
    }

    private fun loadPlayCounts(): Map<String, Int> {
        val raw = prefs.getString("play_counts", "") ?: return emptyMap()
        return raw.lineSequence()
            .mapNotNull { line ->
                val idx = line.lastIndexOf('=')
                if (idx <= 0) null else line.substring(0, idx) to (line.substring(idx + 1).toIntOrNull() ?: 0)
            }
            .toMap()
    }

    private fun savePlayCounts(map: Map<String, Int>) {
        val encoded = map.entries.joinToString("\n") { "${it.key}=${it.value}" }
        prefs.edit().putString("play_counts", encoded).apply()
    }

    private fun loadCollections(): Map<String, Set<String>> {
        val raw = prefs.getString("collections_json", null)
        if (raw.isNullOrBlank()) {
            return linkedMapOf("Must Play" to emptySet(), "Co-Op" to emptySet(), "Short Sessions" to emptySet())
        }
        return runCatching {
            val obj = org.json.JSONObject(raw)
            val map = linkedMapOf<String, Set<String>>()
            val it = obj.keys()
            while (it.hasNext()) {
                val name = it.next()
                val arr = obj.optJSONArray(name) ?: continue
                val set = mutableSetOf<String>()
                for (i in 0 until arr.length()) {
                    arr.optString(i).takeIf { s -> s.isNotEmpty() }?.let { s -> set.add(s) }
                }
                map[name] = set
            }
            map
        }.getOrElse {
            linkedMapOf("Must Play" to emptySet(), "Co-Op" to emptySet(), "Short Sessions" to emptySet())
        }
    }

    private fun saveCollections(map: Map<String, Set<String>>) {
        val obj = org.json.JSONObject()
        for ((name, set) in map) {
            val arr = org.json.JSONArray()
            for (k in set) arr.put(k)
            obj.put(name, arr)
        }
        prefs.edit().putString("collections_json", obj.toString()).apply()
    }

    private fun refreshRetroAchievements() {
        val u = raUsername.value
        val k = raApiKey.value
        if (u.isBlank() || k.isBlank()) {
            raStatus.value = "Enter username & Web API key first"
            return
        }
        raStatus.value = "Connecting to RetroAchievements..."
        lifecycleScope.launch {
            RetroAchievements.fetchUserSummary(u, k)
                .onSuccess {
                    raSummary.value = it
                    raStatus.value = "Synced: ${it.totalPoints} pts (Rank #${it.rank})"
                }
                .onFailure {
                    raStatus.value = "Failed: ${it.message}"
                }
        }
    }

    private fun readDeviceStatus(): DeviceStatus {
        val batIntent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 100
        val st = batIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL

        val cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        val net = cm.activeNetwork
        val caps = cm.getNetworkCapabilities(net)
        val onWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val wifiBars = if (onWifi) {
            val wm = applicationContext.getSystemService(WIFI_SERVICE) as WifiManager
            @Suppress("DEPRECATION")
            val rssi = wm.connectionInfo?.rssi ?: -60
            when {
                rssi >= -55 -> 4
                rssi >= -65 -> 3
                rssi >= -75 -> 2
                else -> 1
            }
        } else 0
        return DeviceStatus(batteryPercent = pct, charging = charging, wifiBars = wifiBars)
    }

    private fun startCoverScrape() {
        if (scraping.value) return
        val library = gamesBySystem.value
        if (library.isEmpty()) {
            statusMessage.value = "Scan ROMs first before scraping covers"
            return
        }
        scraping.value = true
        scrapeStatus.value = "Starting cover scraper..."
        lifecycleScope.launch {
            val found = CoverScraper.scrapeMissing(this@MainActivity, library) { done, total, got, title ->
                runOnUiThread {
                    scrapeStatus.value = "Scraping $done/$total (found $got): $title"
                }
            }
            coverPaths.value = CoverScraper.existingCoverPaths(this@MainActivity, library)
            scraping.value = false
            val totalCovers = coverPaths.value.size
            scrapeStatus.value = "Done: +$found new covers ($totalCovers total)"
            statusMessage.value = scrapeStatus.value
        }
    }

    private fun scanLibrary() {
        if (deviceWideScan.value && hasAllFilesAccess()) {
            scanning.value = true
            statusMessage.value = "Scanning device & SD card (3 levels)..."
            lifecycleScope.launch {
                val (found, storageCount) = RomScanner.scanDeviceWide(this@MainActivity)
                gamesBySystem.value = found
                RomCache.save(this@MainActivity, found)
                coverPaths.value = CoverScraper.existingCoverPaths(this@MainActivity, found)
                scanning.value = false
                val total = found.values.sumOf { it.size }
                statusMessage.value = "Saved $total games across ${found.size} systems ($storageCount storage${if (storageCount == 1) "" else "s"})"
            }
            return
        }
        val uri = romTreeUri.value ?: return
        scanning.value = true
        statusMessage.value = "Scanning ROMs..."
        lifecycleScope.launch {
            val found = RomScanner.scanRoot(this@MainActivity, uri)
            gamesBySystem.value = found
            RomCache.save(this@MainActivity, found)
            coverPaths.value = CoverScraper.existingCoverPaths(this@MainActivity, found)
            scanning.value = false
            val total = found.values.sumOf { it.size }
            statusMessage.value = "Saved $total games across ${found.size} systems"
        }
    }

    private fun enableImmersiveFullscreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}
