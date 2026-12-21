package com.portalos.retroportal.data

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Recursive ROM scanner mirroring PortalOS retro_scanner.cpp:
 * searches up to MAX_ROM_DEPTH sub-folder levels (e.g. Roms/GBA/Pokemon/...)
 * while skipping hidden folders and asset/cover directories.
 */
object RomScanner {
    suspend fun scanRoot(context: Context, treeUri: Uri): Map<String, List<RetroGame>> =
        withContext(Dispatchers.IO) {
            val root = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext emptyMap()
            val results = mutableMapOf<String, MutableList<RetroGame>>()

            for (spec in RetroSystems.all) {
                val games = mutableListOf<RetroGame>()
                for (folderName in spec.folders) {
                    val sysDir = findChildIgnoreCase(root, folderName) ?: continue
                    scanDir(sysDir, spec, depth = 0, out = games)
                }
                if (games.isNotEmpty()) {
                    games.sortBy { it.title.lowercase() }
                    results[spec.id] = games
                }
            }
            results
        }

    private fun findChildIgnoreCase(parent: DocumentFile, name: String): DocumentFile? =
        parent.listFiles().firstOrNull { it.isDirectory && it.name.equals(name, ignoreCase = true) }

    private fun scanDir(
        dir: DocumentFile,
        spec: RetroSystemSpec,
        depth: Int,
        out: MutableList<RetroGame>,
    ) {
        for (entry in dir.listFiles()) {
            val name = entry.name ?: continue
            if (name.startsWith(".")) continue
            if (entry.isDirectory) {
                if (depth < RetroSystems.MAX_ROM_DEPTH && name.lowercase() !in RetroSystems.skippedDirs) {
                    scanDir(entry, spec, depth + 1, out)
                }
            } else if (entry.isFile) {
                val dot = name.lastIndexOf('.')
                val ext = if (dot >= 0) name.substring(dot).lowercase() else ""
                if (ext in spec.extensions) {
                    val stem = if (dot > 0) name.substring(0, dot) else name
                    out.add(
                        RetroGame(
                            title = cleanTitle(stem),
                            systemId = spec.id,
                            uri = entry.uri,
                            fileName = name,
                        )
                    )
                }
            }
        }
    }

    private fun cleanTitle(stem: String): String {
        val sb = StringBuilder()
        var paren = 0
        var bracket = 0
        for (c in stem) {
            when (c) {
                '(' -> paren++
                ')' -> if (paren > 0) paren--
                '[' -> bracket++
                ']' -> if (bracket > 0) bracket--
                else -> if (paren == 0 && bracket == 0) sb.append(if (c == '_') ' ' else c)
            }
        }
        return sb.toString().trim().trimEnd('-').trim().ifEmpty { stem }
    }
}
