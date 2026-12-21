package com.portalos.retroportal.data

import android.content.Context
import android.media.MediaPlayer
import android.os.Environment
import com.portalos.retroportal.R
import java.io.File
import kotlin.random.Random

enum class BgmStyle(val id: String, val label: String, val folder: String?) {
    ALL("all", "All Mixed", null),
    ZEN("zen", "16Bit Zen", "zen"),
    SNES("snes", "Retro Games 16Bit", "snes"),
    GB("gb", "GB / GBC Retro", "gb"),
    PSX("psx", "PSX Retro", "psx"),
    CUSTOM("custom", "Own Music (BGM/)", "custom");

    companion object {
        fun byId(id: String?): BgmStyle = entries.firstOrNull { it.id == id } ?: ZEN
    }
}

/**
 * Plays PortalOS's 100 original retro background music tracks (or user tracks in /BGM/)
 * and the PortalRetro launch jingle (retro_launch.wav).
 */
class BgmPlayer(private val context: Context) {
    private var musicPlayer: MediaPlayer? = null
    private var lastTrack: String? = null
    var enabled: Boolean = true
    var style: BgmStyle = BgmStyle.ZEN
    var volumeLevel: Int = 5 // 1..10

    /** Readable name of the track that is loaded right now, or null when nothing plays. */
    val currentTrackTitle: String?
        get() = if (musicPlayer == null) null else lastTrack
            ?.substringAfterLast('/')
            ?.substringBeforeLast('.')
            ?.replace('_', ' ')
            ?.replace('-', ' ')
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

    private val audioExts = setOf(".ogg", ".mp3", ".wav", ".flac", ".m4a")

    private fun listAssetTracks(folder: String): List<String> = runCatching {
        context.assets.list("retro_bgm/$folder")
            ?.filter { name -> audioExts.any { name.endsWith(it, ignoreCase = true) } }
            ?.map { "retro_bgm/$folder/$it" }
            ?: emptyList()
    }.getOrDefault(emptyList())

    private fun listCustomTracks(): List<File> {
        val out = mutableListOf<File>()
        val roots = RomScanner.discoverStorageRoots(context).ifEmpty {
            listOf(Environment.getExternalStorageDirectory())
        }
        for (root in roots) {
            val bgmDir = File(root, "BGM")
            if (!bgmDir.isDirectory) continue
            bgmDir.walkTopDown().maxDepth(3).forEach { f ->
                if (f.isFile && audioExts.any { f.name.endsWith(it, ignoreCase = true) }) {
                    out.add(f)
                }
            }
        }
        return out
    }

    fun startIfNeeded() {
        if (!enabled) {
            stop()
            return
        }
        if (musicPlayer?.isPlaying == true) return
        playNext()
    }

    fun applyVolume() {
        val v = (volumeLevel.coerceIn(0, 10)) / 10f
        musicPlayer?.setVolume(v, v)
    }

    fun playNext() {
        stop()
        if (!enabled) return
        if (style == BgmStyle.CUSTOM) {
            val files = listCustomTracks()
            if (files.isEmpty()) return
            val pool = if (files.size > 1) files.filter { it.absolutePath != lastTrack } else files
            val pick = pool[Random.nextInt(pool.size)]
            lastTrack = pick.absolutePath
            runCatching {
                musicPlayer = MediaPlayer().apply {
                    setDataSource(pick.absolutePath)
                    setOnCompletionListener { playNext() }
                    setOnErrorListener { _, _, _ -> playNext(); true }
                    prepare()
                    val v = (volumeLevel.coerceIn(0, 10)) / 10f
                    setVolume(v, v)
                    start()
                }
            }
            return
        }

        val tracks = if (style == BgmStyle.ALL) {
            listOf("zen", "snes", "gb", "psx").flatMap { listAssetTracks(it) }
        } else {
            listAssetTracks(style.folder ?: "zen")
        }
        if (tracks.isEmpty()) return
        val pool = if (tracks.size > 1) tracks.filter { it != lastTrack } else tracks
        val pick = pool[Random.nextInt(pool.size)]
        lastTrack = pick
        runCatching {
            val afd = context.assets.openFd(pick)
            musicPlayer = MediaPlayer().apply {
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                setOnCompletionListener { playNext() }
                setOnErrorListener { _, _, _ -> playNext(); true }
                prepare()
                val v = (volumeLevel.coerceIn(0, 10)) / 10f
                setVolume(v, v)
                start()
            }
        }
    }

    fun pause() {
        runCatching {
            if (musicPlayer?.isPlaying == true) musicPlayer?.pause()
        }
    }

    fun stop() {
        runCatching {
            musicPlayer?.stop()
            musicPlayer?.release()
        }
        musicPlayer = null
    }

    fun playLaunchJingle() {
        runCatching {
            val mp = MediaPlayer.create(context, R.raw.retro_launch) ?: return
            mp.setOnCompletionListener { it.release() }
            mp.start()
        }
    }
}
