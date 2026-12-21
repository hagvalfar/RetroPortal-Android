package com.portalos.retroportal.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Downsampled in-memory LRU cache for game cover art.
 * Avoids decoding full-resolution PNG/JPG files on every scroll frame.
 */
object CoverBitmapCache {
    private val maxCacheBytes: Int =
        (Runtime.getRuntime().maxMemory() / 8L).coerceAtMost(32L * 1024L * 1024L).toInt()

    private val cache = object : LruCache<String, Bitmap>(maxCacheBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun get(path: String?, maxPx: Int): Bitmap? {
        if (path.isNullOrBlank()) return null
        return cache.get("$path@$maxPx")
    }

    suspend fun load(path: String?, maxPx: Int): Bitmap? {
        if (path.isNullOrBlank()) return null
        val key = "$path@$maxPx"
        cache.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            cache.get(key)?.let { return@withContext it }
            val decoded = decodeSampled(path, maxPx)
            if (decoded != null) {
                cache.put(key, decoded)
            }
            decoded
        }
    }

    private fun decodeSampled(path: String, maxPx: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val w = bounds.outWidth
        val h = bounds.outHeight
        if (w <= 0 || h <= 0) return null

        var sample = 1
        while ((w / sample) > maxPx * 2 || (h / sample) > maxPx * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        BitmapFactory.decodeFile(path, opts)
    }.getOrNull()
}
