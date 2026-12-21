package com.portalos.retroportal.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Persists scanned ROM libraries to filesDir/rom_cache.json so RetroPortal
 * boots instantly without re-scanning storage on every launch.
 */
object RomCache {
    private const val CACHE_FILE = "rom_cache.json"

    suspend fun load(context: Context): Map<String, List<RetroGame>> = withContext(Dispatchers.IO) {
        val file = File(context.filesDir, CACHE_FILE)
        if (!file.exists()) return@withContext emptyMap()
        runCatching {
            val root = JSONObject(file.readText())
            val out = mutableMapOf<String, List<RetroGame>>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val sysId = keys.next()
                val arr = root.optJSONArray(sysId) ?: continue
                val list = mutableListOf<RetroGame>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val title = obj.optString("title")
                    val uriStr = obj.optString("uri")
                    val fileName = obj.optString("fileName")
                    if (title.isNotEmpty() && uriStr.isNotEmpty()) {
                        list.add(RetroGame(title, sysId, Uri.parse(uriStr), fileName))
                    }
                }
                if (list.isNotEmpty()) out[sysId] = list.distinctBy { it.uri }
            }
            out
        }.getOrDefault(emptyMap())
    }

    suspend fun save(context: Context, gamesBySystem: Map<String, List<RetroGame>>) =
        withContext(Dispatchers.IO) {
            val root = JSONObject()
            for ((sysId, games) in gamesBySystem) {
                val arr = JSONArray()
                for (g in games) {
                    arr.put(
                        JSONObject()
                            .put("title", g.title)
                            .put("uri", g.uri.toString())
                            .put("fileName", g.fileName)
                    )
                }
                root.put(sysId, arr)
            }
            val tmp = File(context.filesDir, "$CACHE_FILE.tmp")
            val dst = File(context.filesDir, CACHE_FILE)
            tmp.writeText(root.toString())
            tmp.renameTo(dst)
        }
}
