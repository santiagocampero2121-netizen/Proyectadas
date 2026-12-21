package com.example.data

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "LocalMusicStore"

data class LocalAudioTrack(
    val id: String,
    val uriString: String,
    val title: String,
    val artist: String,
    val durationMs: Long
)

class LocalMusicStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun readTracks(): List<LocalAudioTrack> {
        val raw = prefs.getString(KEY_TRACKS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val uri = obj.optString("uri", "")
                    if (uri.isBlank()) continue
                    add(
                        LocalAudioTrack(
                            id = obj.optString("id", uri),
                            uriString = uri,
                            title = obj.optString("title", "Audio local"),
                            artist = obj.optString("artist", "Tu biblioteca"),
                            durationMs = obj.optLong("durationMs", 0L)
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse stored local tracks", e)
            emptyList()
        }
    }

    suspend fun addUris(uris: List<Uri>): List<LocalAudioTrack> = withContext(Dispatchers.IO) {
        val existing = readTracks().toMutableList()
        val seenUris = existing.mapTo(mutableSetOf()) { it.uriString }

        for (uri in uris) {
            val uriStr = uri.toString()
            if (uriStr in seenUris) continue

            try {
                appContext.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (e: Exception) {
                Log.w(TAG, "Persistable read permission not granted for $uriStr", e)
            }

            val track = extractMetadata(uri)
            existing.add(0, track)
            seenUris.add(uriStr)
        }

        saveTracks(existing)
        existing
    }

    fun readBackgroundTrackId(): String? =
        prefs.getString(KEY_BACKGROUND_TRACK_ID, null)?.takeIf { it.isNotBlank() }

    fun setBackgroundTrackId(trackId: String?) {
        prefs.edit().apply {
            if (trackId.isNullOrBlank()) {
                remove(KEY_BACKGROUND_TRACK_ID)
            } else {
                putString(KEY_BACKGROUND_TRACK_ID, trackId)
            }
        }.apply()
    }

    fun removeTrack(trackId: String): List<LocalAudioTrack> {
        val updated = readTracks().filterNot { it.id == trackId }
        if (readBackgroundTrackId() == trackId) {
            setBackgroundTrackId(null)
        }
        saveTracks(updated)
        return updated
    }

    private fun extractMetadata(uri: Uri): LocalAudioTrack {
        var title: String? = null
        var artist: String? = null
        var durationMs = 0L

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(appContext, uri)
            title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
            artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(0L) ?: 0L
        } catch (e: Exception) {
            Log.w(TAG, "Metadata retriever failed for $uri", e)
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }

        if (title == null) {
            title = resolveDisplayName(uri)
                ?.substringBeforeLast('.')
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: "Canción sin título"
        }

        return LocalAudioTrack(
            id = "local_${uri.toString().hashCode()}_${System.currentTimeMillis()}",
            uriString = uri.toString(),
            title = title,
            artist = artist ?: "Archivo local",
            durationMs = durationMs
        )
    }

    private fun resolveDisplayName(uri: Uri): String? = try {
        appContext.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else {
                null
            }
        }
    } catch (_: Exception) {
        null
    }

    private fun saveTracks(tracks: List<LocalAudioTrack>) {
        val array = JSONArray()
        for (track in tracks) {
            val obj = JSONObject().apply {
                put("id", track.id)
                put("uri", track.uriString)
                put("title", track.title)
                put("artist", track.artist)
                put("durationMs", track.durationMs)
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_TRACKS, array.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "ecos_local_music"
        private const val KEY_TRACKS = "tracks_json"
        private const val KEY_BACKGROUND_TRACK_ID = "background_track_id"
    }
}

fun formatDurationMs(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSec = ms / 1000L
    val minutes = totalSec / 60L
    val seconds = totalSec % 60L
    return "%d:%02d".format(minutes, seconds)
}
