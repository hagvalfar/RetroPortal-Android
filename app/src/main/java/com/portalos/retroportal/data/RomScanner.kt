package com.portalos.retroportal.data

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Recursive ROM scanner mirroring PortalOS retro_scanner.cpp:
 * - scanRoot(): scans a user-picked SAF folder (up to MAX_ROM_DEPTH = 3 levels deep).
 * - scanDeviceWide(): scans internal storage + all mounted SD cards recursively (3 levels deep).
 */
object RomScanner {
    private val deviceSkippedDirs = RetroSystems.skippedDirs + setOf(
        "android", "dcim", "pictures", "movies", "music", "podcasts",
        "notifications", "alarms", "ringtones", "audiobooks", "recordings",
        "lost.dir", "system volume information", "\$recycle.bin",
    )

    // Unique extensions that can safely be identified without a matching system folder name.
    // Note: ".md" is intentionally excluded here because Markdown docs (README.md, etc.) use it too!
    private val uniqueExtToSystem: Map<String, String> = mapOf(
        ".gb" to "GB",
        ".gbc" to "GBC",
        ".gba" to "GBA",
        ".nes" to "NES",
        ".fds" to "NES",
        ".sfc" to "SNES",
        ".smc" to "SNES",
        ".n64" to "N64",
        ".z64" to "N64",
        ".v64" to "N64",
        ".rvz" to "GC",
        ".gcm" to "GC",
        ".wbfs" to "WII",
        ".nds" to "NDS",
        ".3ds" to "3DS",
        ".cci" to "3DS",
        ".cxi" to "3DS",
        ".vpk" to "VITA",
        ".cdi" to "DC",
        ".gdi" to "DC",
        ".gen" to "MD",
        ".smd" to "MD",
        ".sms" to "MS",
        ".gg" to "GG",
        ".pce" to "PCE",
    )

    private val ignoredDocNames = setOf(
        "readme.md", "changelog.md", "license.md", "contributing.md", "todo.md",
        "security.md", "notice.md", "history.md", "notes.md", "agents.md", "claude.md",
    )

    private val folderToSystem: Map<String, RetroSystemSpec> = buildMap {
        for (spec in RetroSystems.all) {
            for (f in spec.folders) put(f.lowercase(), spec)
        }
    }

    suspend fun scanRoot(context: Context, treeUri: Uri): Map<String, List<RetroGame>> =
        withContext(Dispatchers.IO) {
            val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
                ?: return@withContext emptyMap()
            val topChildren = querySafChildren(context, treeUri, rootDocId)
            val results = mutableMapOf<String, MutableList<RetroGame>>()

            for (spec in RetroSystems.all) {
                val games = mutableListOf<RetroGame>()
                for (folderName in spec.folders) {
                    val sysDir = topChildren.firstOrNull {
                        it.isDir && it.name.equals(folderName, ignoreCase = true)
                    } ?: continue
                    scanSafDirFast(context, treeUri, sysDir.docId, spec, depth = 0, out = games)
                }
                if (games.isNotEmpty()) {
                    // Folder aliases of one system (e.g. "GB" and "gb") can resolve to the same
                    // directory; duplicates would also break the UI's lazy-list keys.
                    results[spec.id] = games.distinctBy { it.uri }.sortedBy { it.title.lowercase() }.toMutableList()
                }
            }
            results
        }

    /**
     * Discovers internal storage + mounted removable SD card root directories.
     */
    fun discoverStorageRoots(context: Context): List<File> {
        val roots = linkedMapOf<String, File>()
        fun addIfValid(f: File?) {
            if (f == null || !f.exists() || !f.isDirectory || !f.canRead()) return
            val key = runCatching { f.canonicalPath }.getOrDefault(f.absolutePath)
            roots.putIfAbsent(key, f)
        }

        addIfValid(Environment.getExternalStorageDirectory())

        // Derive removable SD card roots from app-specific external dirs: /storage/XXXX-XXXX/Android/data/...
        for (extDir in context.getExternalFilesDirs(null)) {
            val path = extDir?.absolutePath ?: continue
            val idx = path.indexOf("/Android/")
            if (idx > 0) addIfValid(File(path.substring(0, idx)))
        }

        // Also check /storage directly for any other mounted SD volumes (skip self/emulated)
        File("/storage").listFiles()?.forEach { child ->
            val n = child.name.lowercase()
            if (n != "emulated" && n != "self" && child.isDirectory && child.canRead()) {
                addIfValid(child)
            }
        }
        return roots.values.toList()
    }

    /**
     * Device-wide recursive scan (up to MAX_ROM_DEPTH = 3 levels) across internal storage & SD cards.
     */
    suspend fun scanDeviceWide(context: Context): Pair<Map<String, List<RetroGame>>, Int> =
        withContext(Dispatchers.IO) {
            val roots = discoverStorageRoots(context)
            val results = mutableMapOf<String, MutableList<RetroGame>>()
            val seenPaths = mutableSetOf<String>()

            for (root in roots) {
                scanFileDir(
                    dir = root,
                    activeSpec = null,
                    depth = 0,
                    maxDepth = RetroSystems.MAX_ROM_DEPTH,
                    results = results,
                    seenPaths = seenPaths,
                )
            }

            for (list in results.values) {
                list.sortBy { it.title.lowercase() }
            }
            results to roots.size
        }

    private fun scanFileDir(
        dir: File,
        activeSpec: RetroSystemSpec?,
        depth: Int,
        maxDepth: Int,
        results: MutableMap<String, MutableList<RetroGame>>,
        seenPaths: MutableSet<String>,
    ) {
        val children = dir.listFiles() ?: return
        for (entry in children) {
            val name = entry.name
            if (name.isEmpty() || name.startsWith(".")) continue
            val lowName = name.lowercase()

            val matchedSpec = folderToSystem[lowName]
            if (entry.isDirectory) {
                if (lowName in deviceSkippedDirs) continue
                // Folder-based game detection for EasyRPG (RPG_RT.ldb) & JoiPlay (Game.exe / Game.ini)
                if (activeSpec?.id == "EASYRPG" || activeSpec?.id == "JOIPLAY") {
                    val hasEasyRpg = activeSpec.id == "EASYRPG" &&
                        (File(entry, "RPG_RT.ldb").exists() || File(entry, "rpg_rt.ldb").exists())
                    val hasJoiPlay = activeSpec.id == "JOIPLAY" &&
                        (File(entry, "Game.exe").exists() || File(entry, "Game.ini").exists() ||
                         File(entry, "game.ini").exists() || File(entry, "index.html").exists())
                    if (hasEasyRpg || hasJoiPlay) {
                        val canon = runCatching { entry.canonicalPath }.getOrDefault(entry.absolutePath)
                        if (seenPaths.add(canon)) {
                            val marker = when {
                                File(entry, "RPG_RT.ldb").exists() -> File(entry, "RPG_RT.ldb")
                                File(entry, "Game.exe").exists() -> File(entry, "Game.exe")
                                File(entry, "Game.ini").exists() -> File(entry, "Game.ini")
                                File(entry, "index.html").exists() -> File(entry, "index.html")
                                else -> entry
                            }
                            results.getOrPut(activeSpec.id) { mutableListOf() }.add(
                                RetroGame(
                                    title = cleanTitle(name),
                                    systemId = activeSpec.id,
                                    uri = Uri.fromFile(marker),
                                    fileName = name,
                                )
                            )
                        }
                        continue
                    }
                }
                when {
                    // Entering a known system folder (e.g. /Roms/GBA or /GBA): scan up to 3 levels inside it
                    matchedSpec != null -> {
                        scanFileDir(entry, matchedSpec, depth = 0, maxDepth = maxDepth, results, seenPaths)
                    }
                    depth < maxDepth -> {
                        scanFileDir(entry, activeSpec, depth + 1, maxDepth, results, seenPaths)
                    }
                }
            } else if (entry.isFile) {
                val dot = name.lastIndexOf('.')
                val ext = if (dot >= 0) name.substring(dot).lowercase() else ""
                if (ext.isEmpty()) continue
                if (ext == ".md" && lowName in ignoredDocNames) continue

                val specId = when {
                    activeSpec != null && ext in activeSpec.extensions -> activeSpec.id
                    else -> uniqueExtToSystem[ext]
                } ?: continue

                val canon = runCatching { entry.canonicalPath }.getOrDefault(entry.absolutePath)
                if (!seenPaths.add(canon)) continue

                val stem = if (dot > 0) name.substring(0, dot) else name
                results.getOrPut(specId) { mutableListOf() }.add(
                    RetroGame(
                        title = cleanTitle(stem),
                        systemId = specId,
                        uri = Uri.fromFile(entry),
                        fileName = name,
                    )
                )
            }
        }
    }

    private data class SafEntry(val docId: String, val name: String, val isDir: Boolean)

    private val safProjection = arrayOf(
        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        DocumentsContract.Document.COLUMN_MIME_TYPE,
    )

    private fun querySafChildren(context: Context, treeUri: Uri, parentDocId: String): List<SafEntry> {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val out = mutableListOf<SafEntry>()
        runCatching {
            context.contentResolver.query(childrenUri, safProjection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (cursor.moveToNext()) {
                    val docId = if (idIdx >= 0) cursor.getString(idIdx) else null
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) else null
                    if (docId.isNullOrEmpty() || name.isNullOrEmpty()) continue
                    out.add(SafEntry(docId, name, mime == DocumentsContract.Document.MIME_TYPE_DIR))
                }
            }
        }
        return out
    }

    private fun scanSafDirFast(
        context: Context,
        treeUri: Uri,
        parentDocId: String,
        spec: RetroSystemSpec,
        depth: Int,
        out: MutableList<RetroGame>,
    ) {
        for (entry in querySafChildren(context, treeUri, parentDocId)) {
            val name = entry.name
            if (name.startsWith(".")) continue
            if (entry.isDir) {
                if (depth < RetroSystems.MAX_ROM_DEPTH && name.lowercase() !in RetroSystems.skippedDirs) {
                    scanSafDirFast(context, treeUri, entry.docId, spec, depth + 1, out)
                }
            } else {
                val dot = name.lastIndexOf('.')
                val ext = if (dot >= 0) name.substring(dot).lowercase() else ""
                if (ext in spec.extensions) {
                    val stem = if (dot > 0) name.substring(0, dot) else name
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, entry.docId)
                    out.add(
                        RetroGame(
                            title = cleanTitle(stem),
                            systemId = spec.id,
                            uri = docUri,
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
