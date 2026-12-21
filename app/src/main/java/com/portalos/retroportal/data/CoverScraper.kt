package com.portalos.retroportal.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.Normalizer

/**
 * Multilingual boxart scraper using the official libretro-thumbnails archive on GitHub.
 * Mirrors PortalOS psp_scanner.cpp:
 * - Caches each system's Named_Boxarts file list for 14 days
 * - Matches English/German/French/Spanish/Italian/Polish ROM names
 * - Stores downloaded covers in filesDir/covers/<systemId>/<safeKey>.png
 */
object CoverScraper {
    private val systemToRepo: Map<String, String> = mapOf(
        "GB" to "Nintendo_-_Game_Boy",
        "GBC" to "Nintendo_-_Game_Boy_Color",
        "GBA" to "Nintendo_-_Game_Boy_Advance",
        "NES" to "Nintendo_-_Nintendo_Entertainment_System",
        "SNES" to "Nintendo_-_Super_Nintendo_Entertainment_System",
        "N64" to "Nintendo_-_Nintendo_64",
        "GC" to "Nintendo_-_GameCube",
        "WII" to "Nintendo_-_Wii",
        "NDS" to "Nintendo_-_Nintendo_DS",
        "3DS" to "Nintendo_-_Nintendo_3DS",
        "PSX" to "Sony_-_PlayStation",
        "PS2" to "Sony_-_PlayStation_2",
        "PSP" to "Sony_-_PlayStation_Portable",
        "DC" to "Sega_-_Dreamcast",
        "SATURN" to "Sega_-_Saturn",
        "MD" to "Sega_-_Mega_Drive_-_Genesis",
        "MS" to "Sega_-_Master_System_-_Mark_III",
        "GG" to "Sega_-_Game_Gear",
        "PCE" to "NEC_-_PC_Engine_-_TurboGrafx_16",
    )

    private val colorWords: Map<String, String> = mapOf(
        // DE / FR / ES / IT / PL -> EN
        "rot" to "red", "rote" to "red", "roten" to "red", "rouge" to "red", "rojo" to "red", "rossa" to "red", "czerwona" to "red",
        "blau" to "blue", "blaue" to "blue", "bleu" to "blue", "azul" to "blue", "blu" to "blue", "niebieska" to "blue",
        "gelb" to "yellow", "gelbe" to "yellow", "jaune" to "yellow", "amarillo" to "yellow", "gialla" to "yellow",
        "gruen" to "green", "grun" to "green", "vert" to "green", "verde" to "green",
        "gold" to "gold", "goldene" to "gold", "or" to "gold", "oro" to "gold",
        "silber" to "silver", "silberne" to "silver", "argent" to "silver", "plata" to "silver", "argento" to "silver",
        "kristall" to "crystal", "cristal" to "crystal", "cristallo" to "crystal",
        "rubin" to "ruby", "rubi" to "ruby", "rubino" to "ruby",
        "saphir" to "sapphire", "zafiro" to "sapphire", "zaffiro" to "sapphire",
        "smaragd" to "emerald", "emeraude" to "emerald", "esmeralda" to "emerald", "smeraldo" to "emerald",
        "feuerrot" to "firered", "blattgruen" to "leafgreen", "feuer" to "fire", "blatt" to "leaf",
        "schwarz" to "black", "schwarze" to "black", "noir" to "black", "negro" to "black", "nera" to "black",
        "weiss" to "white", "weisse" to "white", "blanc" to "white", "blanco" to "white", "bianca" to "white",
        "diamant" to "diamond", "perle" to "pearl", "platin" to "platinum",
        "edition" to "version", "edicion" to "version", "edizione" to "version",
    )

    private const val INDEX_TTL_MS = 14L * 24L * 60L * 60L * 1000L

    fun coverFile(context: Context, game: RetroGame): File {
        val safe = game.key.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(context.filesDir, "covers/${game.systemId}/$safe.png")
    }

    fun existingCoverPaths(context: Context, gamesBySystem: Map<String, List<RetroGame>>): Map<String, String> {
        val map = mutableMapOf<String, String>()
        for (list in gamesBySystem.values) {
            for (g in list) {
                val f = coverFile(context, g)
                if (f.exists() && f.length() > 500L) {
                    map[g.key] = f.absolutePath
                }
            }
        }
        return map
    }

    suspend fun scrapeMissing(
        context: Context,
        gamesBySystem: Map<String, List<RetroGame>>,
        onProgress: (done: Int, total: Int, found: Int, current: String) -> Unit,
    ): Int = withContext(Dispatchers.IO) {
        val targets = gamesBySystem.entries.flatMap { (sysId, list) ->
            if (sysId !in systemToRepo) emptyList()
            else list.filter { !coverFile(context, it).let { f -> f.exists() && f.length() > 500L } }
        }
        if (targets.isEmpty()) return@withContext 0

        val indexCache = mutableMapOf<String, List<String>>()
        var done = 0
        var found = 0

        for (game in targets) {
            done++
            onProgress(done, targets.size, found, game.title)
            val repo = systemToRepo[game.systemId] ?: continue
            val names = indexCache.getOrPut(repo) { loadIndex(context, repo) }
            val match = findBestMatch(game.fileName, game.title, names)
                ?: if (game.systemId == "GB") {
                    val alt = indexCache.getOrPut("Nintendo_-_Game_Boy_Color") {
                        loadIndex(context, "Nintendo_-_Game_Boy_Color")
                    }
                    findBestMatch(game.fileName, game.title, alt)?.let {
                        if (downloadCover(context, game, "Nintendo_-_Game_Boy_Color", it)) found++
                        null
                    }
                } else if (game.systemId == "GBC") {
                    val alt = indexCache.getOrPut("Nintendo_-_Game_Boy") {
                        loadIndex(context, "Nintendo_-_Game_Boy")
                    }
                    findBestMatch(game.fileName, game.title, alt)?.let {
                        if (downloadCover(context, game, "Nintendo_-_Game_Boy", it)) found++
                        null
                    }
                } else null

            if (match != null && downloadCover(context, game, repo, match)) {
                found++
            }
        }
        found
    }

    private fun loadIndex(context: Context, repo: String): List<String> {
        val dir = File(context.filesDir, "thumb_index").apply { mkdirs() }
        val cache = File(dir, "$repo.txt")
        if (cache.exists() && System.currentTimeMillis() - cache.lastModified() < INDEX_TTL_MS && cache.length() > 0) {
            return cache.readLines().filter { it.isNotBlank() }
        }
        return runCatching {
            val rootJson = httpGetString("https://api.github.com/repos/libretro-thumbnails/$repo/git/trees/master")
            val treeArr = JSONObject(rootJson).optJSONArray("tree") ?: return emptyList()
            var sha: String? = null
            for (i in 0 until treeArr.length()) {
                val item = treeArr.optJSONObject(i) ?: continue
                if (item.optString("path") == "Named_Boxarts") {
                    sha = item.optString("sha")
                    break
                }
            }
            if (sha.isNullOrBlank()) return emptyList()
            val boxJson = httpGetString("https://api.github.com/repos/libretro-thumbnails/$repo/git/trees/$sha")
            val boxes = JSONObject(boxJson).optJSONArray("tree") ?: return emptyList()
            val names = mutableListOf<String>()
            for (i in 0 until boxes.length()) {
                val p = boxes.optJSONObject(i)?.optString("path") ?: continue
                if (p.endsWith(".png", ignoreCase = true)) names.add(p)
            }
            if (names.isNotEmpty()) cache.writeText(names.joinToString("\n"))
            names
        }.getOrElse { emptyList() }
    }

    private fun findBestMatch(fileName: String, title: String, candidates: List<String>): String? {
        if (candidates.isEmpty()) return null
        val qTokens = tokenize(title, translateColors = false)
        val qTranslated = tokenize(title, translateColors = true)
        if (qTokens.isEmpty()) return null
        val lowFile = fileName.lowercase()

        var bestName: String? = null
        var bestScore = -1
        for (cand in candidates) {
            val stem = cand.removeSuffix(".png")
            val cTokens = tokenize(stem, translateColors = false)
            if (cTokens.isEmpty()) continue
            val directHit = qTokens.count { it in cTokens }
            val transHit = qTranslated.count { it in cTokens }
            val overlap = maxOf(directHit, transHit)
            if (overlap == 0) continue

            val minRequired = minOf(qTokens.size, 2)
            if (overlap < minRequired && overlap.toDouble() / qTokens.size < 0.7) continue

            var score = overlap * 100 - kotlin.math.abs(cTokens.size - qTokens.size) * 12
            if (directHit == qTokens.size) score += 60
            val lowCand = stem.lowercase()
            if (lowCand.contains("beta") || lowCand.contains("proto") || lowCand.contains("demo")) score -= 80
            if ((lowFile.contains("(germany)") || lowFile.contains("(g)")) && lowCand.contains("(germany)")) score += 40
            if ((lowFile.contains("(europe)") || lowFile.contains("(e)")) && lowCand.contains("(europe)")) score += 30
            if ((lowFile.contains("(usa)") || lowFile.contains("(u)")) && lowCand.contains("(usa)")) score += 25
            if (lowCand.contains("(world)")) score += 10

            if (score > bestScore) {
                bestScore = score
                bestName = cand
            }
        }
        return if (bestScore >= 60) bestName else null
    }

    private fun tokenize(input: String, translateColors: Boolean): Set<String> {
        val stripped = input
            .replace(Regex("\\([^)]*\\)"), " ")
            .replace(Regex("\\[[^]]*]"), " ")
        val normalized = Normalizer.normalize(stripped, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
        if (normalized.isEmpty()) return emptySet()
        return normalized.split(' ')
            .filter { it.isNotEmpty() }
            .map { tok -> if (translateColors) colorWords[tok] ?: tok else tok }
            .toSet()
    }

    private fun downloadCover(context: Context, game: RetroGame, repo: String, remoteFile: String): Boolean {
        val encoded = URLEncoder.encode(remoteFile, "UTF-8").replace("+", "%20")
        val url = "https://raw.githubusercontent.com/libretro-thumbnails/$repo/master/Named_Boxarts/$encoded"
        val out = coverFile(context, game)
        out.parentFile?.mkdirs()
        val tmp = File(out.parentFile, "${out.name}.part")
        return runCatching {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 20_000
                setRequestProperty("User-Agent", "RetroPortal-Android")
            }
            if (conn.responseCode != 200) return false
            conn.inputStream.use { inp -> tmp.outputStream().use { inp.copyTo(it) } }
            if (tmp.length() > 500L) {
                tmp.renameTo(out)
                true
            } else {
                tmp.delete()
                false
            }
        }.getOrElse {
            tmp.delete()
            false
        }
    }

    private fun httpGetString(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 20_000
            setRequestProperty("User-Agent", "RetroPortal-Android")
            setRequestProperty("Accept", "application/vnd.github+json")
        }
        return conn.inputStream.bufferedReader().use { it.readText() }
    }
}
