package com.example.daylens.cloud

import com.example.daylens.BuildConfig
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI

enum class LeaderboardPeriod(val query: String) { TODAY("today"), WEEK("week") }
data class LeaderboardEntry(
    val deviceId: String, val deviceName: String, val rank: Int, val screenTime: Long
)

object LeaderboardApi {
    suspend fun load(period: LeaderboardPeriod, deviceId: String): List<LeaderboardEntry> = withContext(Dispatchers.IO) {
        if (!CloudSync.configured) throw IOException("Cloud API is not configured.")
        val endpoint = BuildConfig.CLOUD_API_URL.trimEnd('/')
        val connection = URI("$endpoint/v1/leaderboard?period=${period.query}&deviceId=${Uri.encode(deviceId)}").toURL()
            .openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 15_000
            connection.readTimeout = 20_000
            connection.setRequestProperty("Authorization", "Bearer ${BuildConfig.CLOUD_API_TOKEN}")
            val status = connection.responseCode
            if (status == 403) throw IOException("Sync this device to access the leaderboard.")
            if (status == 401) throw IOException("Cloud API rejected the credentials.")
            if (status !in 200..299) throw IOException("Leaderboard unavailable (HTTP $status).")
            val body = connection.inputStream.bufferedReader().use { JSONObject(it.readText()) }
            if (body.getString("period") != period.query) throw IOException("Unexpected leaderboard response.")
            val entries = body.getJSONArray("entries")
            List(entries.length()) { index ->
                val entry = entries.getJSONObject(index)
                LeaderboardEntry(entry.getString("deviceId"), entry.getString("deviceName"), entry.getInt("rank"),
                    entry.getLong("screenTime"))
            }
        } finally {
            connection.disconnect()
        }
    }
}
