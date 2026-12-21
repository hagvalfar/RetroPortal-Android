package com.portalos.retroportal

import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.portalos.retroportal.data.AppLauncher
import com.portalos.retroportal.data.CoverScraper
import com.portalos.retroportal.data.InstalledApp
import com.portalos.retroportal.data.RetroGame
import com.portalos.retroportal.data.RomCache
import com.portalos.retroportal.data.RomScanner
import com.portalos.retroportal.ui.screens.DeviceStatus
import com.portalos.retroportal.ui.screens.PortalRetroScreen
import com.portalos.retroportal.ui.theme.PortalThemePalette
import com.portalos.retroportal.ui.theme.PortalThemes
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val prefs by lazy { getSharedPreferences("retroportal", MODE_PRIVATE) }

    private var romTreeUri = mutableStateOf<Uri?>(null)
    private var deviceWideScan = mutableStateOf(false)
    private var allFilesGranted = mutableStateOf(false)
    private var gamesBySystem = mutableStateOf<Map<String, List<RetroGame>>>(emptyMap())
    private var coverPaths = mutableStateOf<Map<String, String>>(emptyMap())
    private var scraping = mutableStateOf(false)
    private var scrapeStatus = mutableStateOf<String?>(null)
    private var favorites = mutableStateOf<Set<String>>(emptySet())
    private var recentKeys = mutableStateOf<List<String>>(emptyList())
    private var installedApps = mutableStateOf<List<InstalledApp>>(emptyList())
    private var deviceStatus = mutableStateOf(DeviceStatus())
    private var scanning = mutableStateOf(false)
    private var statusMessage = mutableStateOf<String?>(null)
    private var activeTheme = mutableStateOf(PortalThemes.all.first())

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

        activeTheme.value = PortalThemes.byId(prefs.getString("theme_id", "portal"))
        favorites.value = prefs.getStringSet("favorites", emptySet())?.toSet() ?: emptySet()
        recentKeys.value = prefs.getString("recent_keys", "")
            ?.split('\n')?.filter { it.isNotBlank() } ?: emptyList()

        deviceWideScan.value = prefs.getBoolean("device_wide_scan", false)
        allFilesGranted.value = hasAllFilesAccess()
        prefs.getString("rom_tree_uri", null)?.let { saved ->
            romTreeUri.value = Uri.parse(saved)
        }
        installedApps.value = AppLauncher.loadInstalledApps(this)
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
                deviceStatus = deviceStatus.value,
                gamesBySystem = gamesBySystem.value,
                coverPaths = coverPaths.value,
                favorites = favorites.value,
                recentKeys = recentKeys.value,
                installedApps = installedApps.value,
                romRootLabel = romTreeUri.value?.lastPathSegment,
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
                onToggleFavorite = { game ->
                    val next = favorites.value.toMutableSet()
                    if (!next.add(game.key)) next.remove(game.key)
                    favorites.value = next
                    prefs.edit().putStringSet("favorites", next).apply()
                    statusMessage.value = if (game.key in next) "Favorited: ${game.title}" else "Removed favorite: ${game.title}"
                },
                onLaunchGame = { spec, game ->
                    recordRecent(game.key)
                    val ok = AppLauncher.launchGame(this, spec, game)
                    statusMessage.value = if (ok) "Launching ${game.title}..." else "No emulator installed for ${spec.name}"
                },
                onLaunchApp = { app ->
                    val ok = AppLauncher.launchApp(this, app.packageName)
                    if (!ok) statusMessage.value = "Could not launch ${app.label}"
                },
                onSelectTheme = { theme: PortalThemePalette ->
                    activeTheme.value = theme
                    prefs.edit().putString("theme_id", theme.id).apply()
                    statusMessage.value = "Theme: ${theme.nameEn}"
                },
            )
        }
    }

    override fun onResume() {
        super.onResume()
        enableImmersiveFullscreen()
        installedApps.value = AppLauncher.loadInstalledApps(this)
        deviceStatus.value = readDeviceStatus()
        val granted = hasAllFilesAccess()
        val wasGranted = allFilesGranted.value
        allFilesGranted.value = granted
        if (deviceWideScan.value && granted && !wasGranted) {
            scanLibrary()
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
