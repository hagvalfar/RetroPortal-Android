package com.portalos.retroportal.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build

data class RetroSystemSpec(
    val id: String,
    val name: String,
    val shortName: String,
    val folders: List<String>,
    val extensions: Set<String>,
    val retroArchCore: String? = null,
    val standalonePackages: List<String> = emptyList(),
)

data class RetroGame(
    val title: String,
    val systemId: String,
    val uri: Uri,
    val fileName: String,
)

data class InstalledApp(
    val label: String,
    val packageName: String,
)

object RetroSystems {
    val all: List<RetroSystemSpec> = listOf(
        RetroSystemSpec("GB", "Game Boy", "GB", listOf("GB"), setOf(".gb", ".zip", ".7z"), "gambatte_libretro_android.so"),
        RetroSystemSpec("GBC", "Game Boy Color", "GBC", listOf("GBC"), setOf(".gbc", ".zip", ".7z"), "gambatte_libretro_android.so"),
        RetroSystemSpec("GBA", "Game Boy Advance", "GBA", listOf("GBA"), setOf(".gba", ".zip", ".7z"), "mgba_libretro_android.so"),
        RetroSystemSpec("NES", "NES / Famicom", "NES", listOf("NES", "FC"), setOf(".nes", ".fds", ".zip", ".7z"), "fceumm_libretro_android.so"),
        RetroSystemSpec("SNES", "Super Nintendo", "SNES", listOf("SNES", "SFC"), setOf(".sfc", ".smc", ".zip", ".7z"), "snes9x_libretro_android.so"),
        RetroSystemSpec("NDS", "Nintendo DS", "NDS", listOf("NDS"), setOf(".nds", ".zip", ".7z"), null, listOf("com.dsemu.drastic", "me.magma.melonds")),
        RetroSystemSpec("PSX", "PlayStation", "PSX", listOf("PSX", "PS"), setOf(".chd", ".pbp", ".cue", ".m3u", ".iso"), "pcsx_rearmed_libretro_android.so", listOf("com.github.stenzek.duckstation")),
        RetroSystemSpec("PSP", "PlayStation Portable", "PSP", listOf("PSP", "ISO"), setOf(".iso", ".cso", ".chd", ".pbp"), null, listOf("org.ppsspp.ppsspp", "org.ppsspp.ppssppgold")),
        RetroSystemSpec("DC", "Sega Dreamcast", "DC", listOf("DC"), setOf(".chd", ".cdi", ".gdi", ".cue", ".zip"), null, listOf("com.flycast.emulator")),
        RetroSystemSpec("MD", "Sega Mega Drive", "MD", listOf("MD", "GENESIS"), setOf(".md", ".gen", ".smd", ".bin", ".zip", ".7z"), "genesis_plus_gx_libretro_android.so"),
        RetroSystemSpec("MS", "Sega Master System", "SMS", listOf("MS", "SMS"), setOf(".sms", ".zip", ".7z"), "genesis_plus_gx_libretro_android.so"),
        RetroSystemSpec("GG", "Sega Game Gear", "GG", listOf("GG"), setOf(".gg", ".zip", ".7z"), "genesis_plus_gx_libretro_android.so"),
        RetroSystemSpec("PCE", "PC Engine", "PCE", listOf("PCE"), setOf(".pce", ".chd", ".cue", ".zip"), "mednafen_pce_fast_libretro_android.so"),
        RetroSystemSpec("ARCADE", "Arcade / Neo Geo", "ARCADE", listOf("ARCADE", "FBNEO", "NEOGEO"), setOf(".zip", ".7z"), "fbneo_libretro_android.so"),
    )

    val skippedDirs = setOf("imgs", "images", "media", "boxart", "covers", "saves", "states", "bios")
    const val MAX_ROM_DEPTH = 3
}

object AppLauncher {
    fun loadInstalledApps(context: Context): List<InstalledApp> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val selfPkg = context.packageName
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        return resolved
            .asSequence()
            .filter { it.activityInfo.packageName != selfPkg }
            .map {
                InstalledApp(
                    label = it.loadLabel(pm).toString(),
                    packageName = it.activityInfo.packageName,
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    fun launchApp(context: Context, packageName: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    fun launchGame(context: Context, spec: RetroSystemSpec, game: RetroGame): Boolean {
        // 1. Prefer standalone emulator if installed
        for (pkg in spec.standalonePackages) {
            val standalone = context.packageManager.getLaunchIntentForPackage(pkg) ?: continue
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(game.uri, "*/*")
                setPackage(pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            if (runCatching { context.startActivity(intent) }.isSuccess) return true
            if (runCatching { context.startActivity(standalone.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return true
        }
        // 2. Fallback to RetroArch
        val raPackages = listOf("com.retroarch.aarch64", "com.retroarch")
        for (ra in raPackages) {
            if (context.packageManager.getLaunchIntentForPackage(ra) == null) continue
            val intent = Intent(Intent.ACTION_MAIN).apply {
                setClassName(ra, "com.retroarch.browser.retroactivity.RetroActivityFuture")
                putExtra("ROM", game.uri.toString())
                spec.retroArchCore?.let { putExtra("LIBRETRO", "/data/data/$ra/cores/$it") }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            if (runCatching { context.startActivity(intent) }.isSuccess) return true
        }
        return false
    }
}
