package com.portalos.retroportal

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.portalos.retroportal.data.AppLauncher
import com.portalos.retroportal.data.InstalledApp
import com.portalos.retroportal.data.RetroGame
import com.portalos.retroportal.data.RomScanner
import com.portalos.retroportal.ui.screens.PortalRetroScreen
import com.portalos.retroportal.ui.theme.PortalThemes
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val prefs by lazy { getSharedPreferences("retroportal", MODE_PRIVATE) }

    private var romTreeUri = mutableStateOf<Uri?>(null)
    private var gamesBySystem = mutableStateOf<Map<String, List<RetroGame>>>(emptyMap())
    private var installedApps = mutableStateOf<List<InstalledApp>>(emptyList())
    private var scanning = mutableStateOf(false)
    private var statusMessage = mutableStateOf<String?>(null)
    private var themeIndex = mutableIntStateOf(0)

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

        themeIndex.intValue = prefs.getInt("theme_index", 0) % PortalThemes.all.size
        prefs.getString("rom_tree_uri", null)?.let { saved ->
            romTreeUri.value = Uri.parse(saved)
        }
        installedApps.value = AppLauncher.loadInstalledApps(this)
        if (romTreeUri.value != null) scanLibrary()

        setContent {
            val palette = PortalThemes.all[themeIndex.intValue]
            PortalRetroScreen(
                palette = palette,
                gamesBySystem = gamesBySystem.value,
                installedApps = installedApps.value,
                romRootLabel = romTreeUri.value?.lastPathSegment,
                scanning = scanning.value,
                statusMessage = statusMessage.value,
                onPickRomFolder = { pickRomFolder.launch(null) },
                onRescanRoms = { scanLibrary() },
                onLaunchGame = { spec, game ->
                    val ok = AppLauncher.launchGame(this, spec, game)
                    statusMessage.value = if (ok) "Launching ${game.title}..." else "No emulator installed for ${spec.name}"
                },
                onLaunchApp = { app ->
                    val ok = AppLauncher.launchApp(this, app.packageName)
                    if (!ok) statusMessage.value = "Could not launch ${app.label}"
                },
                onCycleTheme = {
                    val next = (themeIndex.intValue + 1) % PortalThemes.all.size
                    themeIndex.intValue = next
                    prefs.edit().putInt("theme_index", next).apply()
                },
            )
        }
    }

    override fun onResume() {
        super.onResume()
        enableImmersiveFullscreen()
        installedApps.value = AppLauncher.loadInstalledApps(this)
    }

    private fun scanLibrary() {
        val uri = romTreeUri.value ?: return
        scanning.value = true
        statusMessage.value = "Scanning ROMs..."
        lifecycleScope.launch {
            val found = RomScanner.scanRoot(this@MainActivity, uri)
            gamesBySystem.value = found
            scanning.value = false
            val total = found.values.sumOf { it.size }
            statusMessage.value = "Found $total games across ${found.size} systems"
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
