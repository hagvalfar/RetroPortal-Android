package com.portalos.retroportal.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class RaUserSummary(
    val username: String,
    val totalPoints: Int,
    val totalSoftcorePoints: Int,
    val rank: Int,
    val motto: String,
    val recentlyPlayedCount: Int,
)

/**
 * Lightweight RetroAchievements Web API client (zero extra dependencies).
 * Uses user's own Username + Web API Key from retroachievements.org/settings.
 */
object RetroAchievements {
    suspend fun fetchUserSummary(username: String, apiKey: String): Result<RaUserSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(username.isNotBlank() && apiKey.isNotBlank()) { "Username and API key required" }
                val u = URLEncoder.encode(username.trim(), "UTF-8")
                val k = URLEncoder.encode(apiKey.trim(), "UTF-8")
                val url = "https://retroachievements.org/API/API_GetUserSummary.php?z=$u&y=$k&u=$u&g=5&a=3"
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    setRequestProperty("User-Agent", "RetroPortal-Android")
                }
                val code = conn.responseCode
                val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader()?.use { it.readText() } ?: ""
                if (code !in 200..299) error("HTTP $code")
                val obj = JSONObject(body)
                RaUserSummary(
                    username = obj.optString("User", username.trim()),
                    totalPoints = obj.optInt("TotalPoints", 0),
                    totalSoftcorePoints = obj.optInt("TotalSoftcorePoints", 0),
                    rank = obj.optInt("Rank", 0),
                    motto = obj.optString("Motto", ""),
                    recentlyPlayedCount = obj.optInt("RecentlyPlayedCount", 0),
                )
            }
        }
}
