package com.portalos.retroportal.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File

data class RetroSystemSpec(
    val id: String,
    val name: String,
    val shortName: String,
    val folders: List<String>,
    val extensions: Set<String>,
    val accentIndex: Int = 3,
    val retroArchCore: String? = null,
    val standalonePackages: List<String> = emptyList(),
    val showWhenAppInstalled: Boolean = false,
)

data class RetroGame(
    val title: String,
    val systemId: String,
    val uri: Uri,
    val fileName: String,
) {
    val key: String get() = "$systemId::$uri"
}

data class InstalledApp(
    val label: String,
    val packageName: String,
    val icon: Bitmap? = null,
    val isGame: Boolean = false,
)

/**
 * Full system roster tailored for the Anbernic RG477M (Dimensity 8300, 1280x960 4:3 @ 120 Hz).
 * PS2 uses ARMSX2 (come.nanodata.armsx2 / com.emulator.armsx2) as primary emulator.
 */
object RetroSystems {
    val all: List<RetroSystemSpec> = listOf(
        RetroSystemSpec("GB", "Game Boy", "GB", listOf("GB"), setOf(".gb", ".zip", ".7z"), 2, "gambatte_libretro_android.so"),
        RetroSystemSpec("GBC", "Game Boy Color", "GBC", listOf("GBC"), setOf(".gbc", ".zip", ".7z"), 1, "gambatte_libretro_android.so"),
        RetroSystemSpec("GBA", "Game Boy Advance", "GBA", listOf("GBA"), setOf(".gba", ".zip", ".7z"), 3, "mgba_libretro_android.so"),
        RetroSystemSpec("NES", "NES / Famicom", "NES", listOf("NES", "FC"), setOf(".nes", ".fds", ".zip", ".7z"), 0, "fceumm_libretro_android.so"),
        RetroSystemSpec("SNES", "Super Nintendo", "SNES", listOf("SNES", "SFC"), setOf(".sfc", ".smc", ".zip", ".7z"), 3, "snes9x_libretro_android.so"),
        RetroSystemSpec("N64", "Nintendo 64", "N64", listOf("N64"), setOf(".n64", ".z64", ".v64", ".zip", ".7z"), 2, "mupen64plus_next_gles3_libretro_android.so", listOf("org.mupen64plusae.v3.fzurita.pro", "org.mupen64plusae.v3.fzurita")),
        RetroSystemSpec("GC", "GameCube", "GC", listOf("GC", "GAMECUBE"), setOf(".iso", ".rvz", ".gcm", ".ciso", ".gcz", ".chd"), 3, null, listOf("org.dolphinemu.dolphinemu")),
        RetroSystemSpec("WII", "Nintendo Wii", "WII", listOf("WII"), setOf(".iso", ".rvz", ".wbfs", ".ciso", ".gcz"), 3, null, listOf("org.dolphinemu.dolphinemu")),
        RetroSystemSpec("NDS", "Nintendo DS", "NDS", listOf("NDS"), setOf(".nds", ".zip", ".7z"), 1, null, listOf("com.dsemu.drastic", "me.magma.melonds")),
        RetroSystemSpec("3DS", "Nintendo 3DS", "3DS", listOf("3DS", "N3DS"), setOf(".3ds", ".cci", ".cxi", ".cia", ".zip"), 0, null, listOf("org.azahar_emu.azahar", "io.github.lime3ds.android", "org.citra.citra_emu")),
        RetroSystemSpec("PSX", "PlayStation", "PSX", listOf("PSX", "PS"), setOf(".chd", ".pbp", ".cue", ".m3u", ".iso"), 3, "pcsx_rearmed_libretro_android.so", listOf("com.github.stenzek.duckstation")),
        RetroSystemSpec("PS2", "PlayStation 2 (ARMSX2)", "PS2", listOf("PS2"), setOf(".iso", ".chd", ".cso", ".gz", ".bin"), 3, null, listOf("come.nanodata.armsx2", "com.emulator.armsx2")),
        RetroSystemSpec("PSP", "PlayStation Portable", "PSP", listOf("PSP", "ISO"), setOf(".iso", ".cso", ".chd", ".pbp"), 0, null, listOf("org.ppsspp.ppsspp", "org.ppsspp.ppssppgold")),
        RetroSystemSpec("VITA", "PS Vita", "VITA", listOf("VITA", "PSV"), setOf(".vpk", ".zip"), 3, null, listOf("org.vita3k.emulator")),
        RetroSystemSpec("DC", "Sega Dreamcast", "DC", listOf("DC", "DREAMCAST"), setOf(".chd", ".cdi", ".gdi", ".cue", ".zip"), 1, null, listOf("com.flycast.emulator")),
        RetroSystemSpec("SATURN", "Sega Saturn", "SAT", listOf("SATURN", "SS"), setOf(".chd", ".cue", ".iso", ".m3u"), 3, "yabasanshiro_libretro_android.so", listOf("org.devmiyax.yabasanshioro2.pro", "org.devmiyax.yabasanshioro2")),
        RetroSystemSpec("MD", "Sega Mega Drive", "MD", listOf("MD", "GENESIS"), setOf(".md", ".gen", ".smd", ".bin", ".zip", ".7z"), 0, "genesis_plus_gx_libretro_android.so"),
        RetroSystemSpec("MS", "Sega Master System", "SMS", listOf("MS", "SMS"), setOf(".sms", ".zip", ".7z"), 2, "genesis_plus_gx_libretro_android.so"),
        RetroSystemSpec("GG", "Sega Game Gear", "GG", listOf("GG"), setOf(".gg", ".zip", ".7z"), 1, "genesis_plus_gx_libretro_android.so"),
        RetroSystemSpec("PCE", "PC Engine", "PCE", listOf("PCE", "TG16"), setOf(".pce", ".chd", ".cue", ".zip"), 1, "mednafen_pce_fast_libretro_android.so"),
        RetroSystemSpec("ARCADE", "Arcade / Neo Geo", "ARCADE", listOf("ARCADE", "FBNEO", "NEOGEO"), setOf(".zip", ".7z"), 0, "fbneo_libretro_android.so"),
        RetroSystemSpec("EASYRPG", "EasyRPG (RM2k/2k3)", "RM2K", listOf("EASYRPG", "RPG2000", "RPG2003", "RM2K", "RM2K3"), setOf(".ldb", ".zip", ".easyrpg"), 2, "easyrpg_libretro_android.so", listOf("org.easyrpg.player"), showWhenAppInstalled = true),
        RetroSystemSpec("JOIPLAY", "JoiPlay (RPG Maker)", "JOI", listOf("JOIPLAY", "RPGMAKER", "RPGXP", "RPGVX", "RPGVXACE", "RENPY"), setOf(".exe", ".ini", ".rxdata", ".rvdata", ".rvdata2", ".rpa"), 1, null, listOf("cyou.joiplay.joiplay"), showWhenAppInstalled = true),
        RetroSystemSpec("GAMENATIVE", "GameNative (PC / Steam)", "PC", listOf("GAMENATIVE", "PC"), setOf(".exe", ".lnk", ".desktop", ".sh"), 3, null, listOf("app.gamenative"), showWhenAppInstalled = true),
        RetroSystemSpec("DROIDDECK", "DroidDeck (SteamOS)", "DECK", listOf("DROIDDECK", "STEAM"), setOf(".exe", ".lnk", ".desktop", ".sh"), 3, null, listOf("com.droiddeck.launcher", "com.antutu.benchmark.full", "com.tencent.ig", "com.ludashi.benchmark"), showWhenAppInstalled = true),
    )

    val skippedDirs = setOf("imgs", "images", "media", "boxart", "covers", "saves", "states", "bios")
    const val MAX_ROM_DEPTH = 3
}

object AppLauncher {
    private fun drawableToBitmap(drawable: Drawable, sizePx: Int = 96): Bitmap? = runCatching {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return@runCatching Bitmap.createScaledBitmap(drawable.bitmap, sizePx, sizePx, true)
        }
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        bmp
    }.getOrNull()

    fun loadInstalledApps(
        context: Context,
        iconPack: IconPackManager.LoadedPack? = null,
    ): List<InstalledApp> {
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
            .map { ri ->
                val pkg = ri.activityInfo.packageName
                val comp = "$pkg/${ri.activityInfo.name}"
                val customIcon = iconPack?.loadIconFor(comp, pkg)
                val icon = customIcon ?: drawableToBitmap(ri.loadIcon(pm))
                val appInfo = ri.activityInfo.applicationInfo
                val isEmulatorPkg = RetroSystems.all.any { pkg in it.standalonePackages } ||
                    pkg == "com.retroarch" || pkg == "com.retroarch.aarch64"
                @Suppress("DEPRECATION")
                val isAndroidGame = !isEmulatorPkg && (
                    appInfo.category == ApplicationInfo.CATEGORY_GAME ||
                        (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
                )
                InstalledApp(
                    label = ri.loadLabel(pm).toString(),
                    packageName = pkg,
                    icon = icon,
                    isGame = isAndroidGame,
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    fun isAnyStandaloneInstalled(context: Context, spec: RetroSystemSpec): Boolean =
        spec.standalonePackages.any { context.packageManager.getLaunchIntentForPackage(it) != null }

    fun availableEmulatorsFor(context: Context, spec: RetroSystemSpec): List<Pair<String, String>> {
        val pm = context.packageManager
        val candidates = spec.standalonePackages + listOf("com.retroarch.aarch64", "com.retroarch")
        val out = mutableListOf<Pair<String, String>>()
        for (pkg in candidates.distinct()) {
            val info = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull() ?: continue
            val label = pm.getApplicationLabel(info).toString()
            out.add(pkg to label)
        }
        return out
    }

    fun launchApp(context: Context, packageName: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    /**
     * A URI another app may open. Device-wide scans produce file:// URIs, and handing those to
     * another app throws FileUriExposedException on Android 7+, so they are wrapped by our FileProvider.
     */
    private fun shareableUri(context: Context, uri: Uri): Uri {
        if (uri.scheme != "file") return uri
        val path = uri.path ?: return uri
        return runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(path))
        }.getOrDefault(uri)
    }

    /**
     * RetroArch's ROM extra expects a plain filesystem path: it can't open file:// URI strings
     * or content:// URIs. SAF URIs from the external-storage provider are mapped back to their path
     * ("primary:Roms/x.smc" → internal storage, "1234-ABCD:Roms/x.smc" → that SD card).
     */
    private fun retroArchRomArg(uri: Uri): String {
        if (uri.scheme == "file") return uri.path ?: uri.toString()
        if (uri.scheme == "content" && uri.authority == "com.android.externalstorage.documents") {
            val docId = runCatching { android.provider.DocumentsContract.getDocumentId(uri) }.getOrNull()
            if (docId != null) {
                val volume = docId.substringBefore(':')
                val relPath = docId.substringAfter(':', "")
                val root = if (volume.equals("primary", ignoreCase = true)) {
                    android.os.Environment.getExternalStorageDirectory().absolutePath
                } else {
                    "/storage/$volume"
                }
                return if (relPath.isEmpty()) root else "$root/$relPath"
            }
        }
        return uri.toString()
    }

    /** The config RetroArch itself uses when opened from its own icon. */
    private fun retroArchConfigPath(pkg: String): String =
        "${android.os.Environment.getExternalStorageDirectory().absolutePath}/Android/data/$pkg/files/retroarch.cfg"

    fun launchGame(
        context: Context,
        spec: RetroSystemSpec,
        game: RetroGame,
        preferredPackage: String? = null,
    ): Boolean {
        val ordered = buildList {
            if (!preferredPackage.isNullOrBlank()) add(preferredPackage)
            addAll(spec.standalonePackages)
        }.distinct()
        val romUri = shareableUri(context, game.uri)

        // 1. Prefer user choice or standalone emulator (e.g. ARMSX2 for PS2, Dolphin for GC/Wii, PPSSPP for PSP)
        for (pkg in ordered) {
            if (pkg == "com.retroarch.aarch64" || pkg == "com.retroarch") continue
            val standalone = context.packageManager.getLaunchIntentForPackage(pkg) ?: continue
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(romUri, "*/*")
                setPackage(pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            if (runCatching { context.startActivity(intent) }.isSuccess) return true
            if (runCatching { context.startActivity(standalone.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return true
        }
        // 2. Fallback to RetroArch (or chosen RetroArch package)
        val raPackages = if (preferredPackage == "com.retroarch" || preferredPackage == "com.retroarch.aarch64") {
            listOf(preferredPackage)
        } else {
            listOf("com.retroarch.aarch64", "com.retroarch")
        }
        for (ra in raPackages) {
            if (context.packageManager.getLaunchIntentForPackage(ra) == null) continue
            val intent = Intent(Intent.ACTION_MAIN).apply {
                setClassName(ra, "com.retroarch.browser.retroactivity.RetroActivityFuture")
                putExtra("ROM", retroArchRomArg(game.uri))
                spec.retroArchCore?.let { putExtra("LIBRETRO", "/data/data/$ra/cores/$it") }
                // Without CONFIGFILE RetroArch starts with a different, empty config: controller
                // binds/autoconfig, hotkeys and settings from the user's normal setup are missing.
                putExtra("CONFIGFILE", retroArchConfigPath(ra))
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            if (runCatching { context.startActivity(intent) }.isSuccess) return true
        }
        return false
    }
}
