package com.example.audio

import android.util.Log
import com.example.data.MusicTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "ItunesPreviewResolver"

data class TrackPreviewInfo(
    val previewUrl: String,
    val artworkUrl: String?
)

/**
 * Fetches official licensed 30-second AAC preview streams from Apple's public iTunes Search API.
 * Requires no API key and caches results in memory per session.
 */
class ItunesPreviewResolver {
    private val cache = ConcurrentHashMap<String, TrackPreviewInfo?>()

    suspend fun resolvePreview(track: MusicTrack): TrackPreviewInfo? {
        if (cache.containsKey(track.id)) {
            return cache[track.id]
        }
        return withContext(Dispatchers.IO) {
            try {
                val query = URLEncoder.encode("${track.title} ${track.artist}", "UTF-8")
                val endpoint = "https://itunes.apple.com/search?term=$query&entity=song&limit=5"
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8_000
                    readTimeout = 8_000
                    setRequestProperty("Accept", "application/json")
                }

                val info = try {
                    if (conn.responseCode !in 200..299) {
                        Log.w(TAG, "iTunes API returned HTTP ${conn.responseCode} for ${track.title}")
                        null
                    } else {
                        val body = conn.inputStream.bufferedReader().use { it.readText() }
                        val json = JSONObject(body)
                        val results = json.optJSONArray("results")
                        var picked: TrackPreviewInfo? = null
                        if (results != null) {
                            val targetTitle = track.title.lowercase()
                            val targetArtist = track.artist.lowercase()

                            for (i in 0 until results.length()) {
                                val item = results.optJSONObject(i) ?: continue
                                val preview = item.optString("previewUrl", "")
                                if (preview.isBlank()) continue
                                val itemTitle = item.optString("trackName", "").lowercase()
                                val itemArtist = item.optString("artistName", "").lowercase()
                                val artwork = item.optString("artworkUrl100", "").ifBlank { null }

                                if (picked == null) {
                                    picked = TrackPreviewInfo(preview, artwork)
                                }
                                if (targetTitle in itemTitle || itemArtist.contains(targetArtist.substringBefore(" "))) {
                                    picked = TrackPreviewInfo(preview, artwork)
                                    break
                                }
                            }
                        }
                        picked
                    }
                } finally {
                    conn.disconnect()
                }

                cache[track.id] = info
                info
            } catch (e: Exception) {
                Log.e(TAG, "Failed to resolve preview for ${track.title}", e)
                null
            }
        }
    }
}
