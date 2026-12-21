package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.util.Log
import com.example.data.LocalAudioTrack
import com.example.data.MusicTrack
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val TAG = "InAppAudioController"

enum class PlaybackMode {
    NONE,
    AMBIENT,
    TRACK_PREVIEW,
    LOCAL_TRACK
}

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

data class AudioPlayerState(
    val mode: PlaybackMode = PlaybackMode.NONE,
    val currentTrack: MusicTrack? = null,
    val currentLocalTrack: LocalAudioTrack? = null,
    val isPlaying: Boolean = false,
    val isLoading: Boolean = false,
    val progressMs: Long = 0L,
    val durationMs: Long = 0L,
    val repeatMode: RepeatMode = RepeatMode.ALL,
    val errorMessage: String? = null
) {
    val hasActiveSession: Boolean
        get() = mode != PlaybackMode.NONE
    val autoAdvance: Boolean
        get() = repeatMode == RepeatMode.ALL
}

/**
 * Coordinates in-app playback across all screens while the user browses quotes:
 * 1) Full-length user-selected local audio files (SAF URIs, zero broad storage permissions).
 * 2) Official 30-second licensed previews via Android MediaPlayer + iTunes Search API.
 * 3) Uninterrupted copyright-free nocturnal ambience (soft chords + rain) via AudioTrack.
 */
class InAppAudioController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val catalog: List<MusicTrack>,
    private val previewResolver: ItunesPreviewResolver = ItunesPreviewResolver()
) {
    private val ambientEngine = AmbientSoundEngine(scope)
    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null
    private var loadJob: Job? = null
    private var localPlaylist: List<LocalAudioTrack> = emptyList()

    private val _state = MutableStateFlow(AudioPlayerState())
    val state: StateFlow<AudioPlayerState> = _state.asStateFlow()

    fun updateLocalPlaylist(tracks: List<LocalAudioTrack>) {
        localPlaylist = tracks
        val activeLocal = _state.value.currentLocalTrack
        if (_state.value.mode == PlaybackMode.LOCAL_TRACK && activeLocal != null &&
            tracks.none { it.id == activeLocal.id }
        ) {
            dismissPlayer()
        }
    }

    fun toggleAmbient() {
        val current = _state.value
        if (current.mode == PlaybackMode.AMBIENT && current.isPlaying) {
            ambientEngine.stop()
            _state.value = current.copy(isPlaying = false, errorMessage = null)
        } else {
            stopMediaPlayer()
            loadJob?.cancel()
            ambientEngine.start()
            _state.value = AudioPlayerState(
                mode = PlaybackMode.AMBIENT,
                isPlaying = true,
                isLoading = false,
                repeatMode = current.repeatMode
            )
        }
    }

    fun playLocalTrack(
        track: LocalAudioTrack,
        playlist: List<LocalAudioTrack> = localPlaylist,
        loopSingle: Boolean = false
    ) {
        localPlaylist = playlist
        val current = _state.value
        if (current.mode == PlaybackMode.LOCAL_TRACK && current.currentLocalTrack?.id == track.id && !loopSingle) {
            togglePlayPause()
            return
        }

        ambientEngine.stop()
        stopMediaPlayer()
        loadJob?.cancel()

        val shouldLoopOne = loopSingle || current.repeatMode == RepeatMode.ONE
        val nextRepeat = if (loopSingle) RepeatMode.ONE else current.repeatMode

        _state.value = current.copy(
            mode = PlaybackMode.LOCAL_TRACK,
            currentTrack = null,
            currentLocalTrack = track,
            isPlaying = false,
            isLoading = true,
            progressMs = 0L,
            durationMs = track.durationMs,
            repeatMode = nextRepeat,
            errorMessage = null
        )

        try {
            val uri = Uri.parse(track.uriString)
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                isLooping = shouldLoopOne
                setDataSource(context.applicationContext, uri)
                setOnPreparedListener { mp ->
                    mp.start()
                    _state.value = _state.value.copy(
                        mode = PlaybackMode.LOCAL_TRACK,
                        currentLocalTrack = track,
                        isLoading = false,
                        isPlaying = true,
                        progressMs = 0L,
                        durationMs = mp.duration.coerceAtLeast(0).toLong(),
                        errorMessage = null
                    )
                    startProgressTicker()
                }
                setOnCompletionListener { mp ->
                    handleTrackCompletion(mp)
                }
                setOnErrorListener { _, what, extra ->
                    Log.e(TAG, "Local MediaPlayer error what=$what extra=$extra")
                    progressJob?.cancel()
                    _state.value = _state.value.copy(
                        isLoading = false,
                        isPlaying = false,
                        errorMessage = "No se pudo leer este archivo. Vuelve a seleccionarlo desde tu dispositivo."
                    )
                    true
                }
            }
            mediaPlayer = player
            player.prepareAsync()
        } catch (e: Exception) {
            Log.e(TAG, "Failed opening local track ${track.title}", e)
            stopMediaPlayer()
            _state.value = _state.value.copy(
                isLoading = false,
                isPlaying = false,
                errorMessage = "El permiso para este archivo expiró. Vuelve a añadirlo desde «Mis canciones»."
            )
        }
    }

    fun playTrack(track: MusicTrack) {
        val current = _state.value
        if (current.mode == PlaybackMode.TRACK_PREVIEW && current.currentTrack?.id == track.id) {
            togglePlayPause()
            return
        }

        ambientEngine.stop()
        stopMediaPlayer()
        loadJob?.cancel()

        _state.value = current.copy(
            mode = PlaybackMode.TRACK_PREVIEW,
            currentTrack = track,
            currentLocalTrack = null,
            isPlaying = false,
            isLoading = true,
            progressMs = 0L,
            durationMs = 0L,
            errorMessage = null
        )

        loadJob = scope.launch {
            try {
                val preview = previewResolver.resolvePreview(track)
                if (preview == null || preview.previewUrl.isBlank()) {
                    _state.value = _state.value.copy(
                        isLoading = false,
                        isPlaying = false,
                        errorMessage = "No hay adelanto disponible para «${track.title}». Añade tu MP3 o activa el ambiente nocturno."
                    )
                    return@launch
                }

                startStreamingPreview(track, preview.previewUrl)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error preparing track ${track.title}", e)
                _state.value = _state.value.copy(
                    isLoading = false,
                    isPlaying = false,
                    errorMessage = "No se pudo reproducir «${track.title}». Revisa tu conexión."
                )
            }
        }
    }

    fun togglePlayPause() {
        val current = _state.value
        when (current.mode) {
            PlaybackMode.NONE -> {
                val firstLocal = localPlaylist.firstOrNull()
                if (firstLocal != null) {
                    playLocalTrack(firstLocal, localPlaylist)
                } else {
                    val first = catalog.firstOrNull()
                    if (first != null) playTrack(first) else toggleAmbient()
                }
            }
            PlaybackMode.AMBIENT -> toggleAmbient()
            PlaybackMode.TRACK_PREVIEW, PlaybackMode.LOCAL_TRACK -> {
                val player = mediaPlayer
                if (player == null) {
                    current.currentLocalTrack?.let { playLocalTrack(it, localPlaylist) }
                        ?: current.currentTrack?.let { playTrack(it) }
                    return
                }
                if (player.isPlaying) {
                    player.pause()
                    progressJob?.cancel()
                    _state.value = current.copy(isPlaying = false)
                } else {
                    player.start()
                    startProgressTicker()
                    _state.value = current.copy(isPlaying = true, errorMessage = null)
                }
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val player = mediaPlayer ?: return
        val maxDuration = player.duration.coerceAtLeast(0).toLong()
        if (maxDuration <= 0L) return
        val target = positionMs.coerceIn(0L, maxDuration)
        try {
            player.seekTo(target.toInt())
            _state.value = _state.value.copy(progressMs = target)
        } catch (_: Exception) {
        }
    }

    fun playNext() {
        when (_state.value.mode) {
            PlaybackMode.LOCAL_TRACK -> {
                if (localPlaylist.isEmpty()) return
                val idx = localPlaylist.indexOfFirst { it.id == _state.value.currentLocalTrack?.id }
                val nextIdx = if (idx == -1) 0 else (idx + 1) % localPlaylist.size
                playLocalTrack(localPlaylist[nextIdx], localPlaylist)
            }
            else -> {
                if (catalog.isEmpty()) return
                val idx = catalog.indexOfFirst { it.id == _state.value.currentTrack?.id }
                val nextIdx = if (idx == -1) 0 else (idx + 1) % catalog.size
                playTrack(catalog[nextIdx])
            }
        }
    }

    fun playPrevious() {
        when (_state.value.mode) {
            PlaybackMode.LOCAL_TRACK -> {
                if (localPlaylist.isEmpty()) return
                val idx = localPlaylist.indexOfFirst { it.id == _state.value.currentLocalTrack?.id }
                val prevIdx = if (idx <= 0) localPlaylist.lastIndex else idx - 1
                playLocalTrack(localPlaylist[prevIdx], localPlaylist)
            }
            else -> {
                if (catalog.isEmpty()) return
                val idx = catalog.indexOfFirst { it.id == _state.value.currentTrack?.id }
                val prevIdx = if (idx <= 0) catalog.lastIndex else idx - 1
                playTrack(catalog[prevIdx])
            }
        }
    }

    fun setRepeatMode(mode: RepeatMode) {
        _state.value = _state.value.copy(repeatMode = mode)
        try {
            mediaPlayer?.isLooping = (mode == RepeatMode.ONE)
        } catch (_: Exception) {
        }
    }

    fun cycleRepeatMode() {
        val next = when (_state.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        setRepeatMode(next)
    }

    fun toggleAutoAdvance() {
        val next = if (_state.value.repeatMode == RepeatMode.ALL) RepeatMode.OFF else RepeatMode.ALL
        setRepeatMode(next)
    }

    fun dismissPlayer() {
        loadJob?.cancel()
        ambientEngine.stop()
        stopMediaPlayer()
        _state.value = AudioPlayerState(repeatMode = _state.value.repeatMode)
    }

    fun release() {
        loadJob?.cancel()
        progressJob?.cancel()
        ambientEngine.stop()
        stopMediaPlayer()
    }

    private fun startStreamingPreview(track: MusicTrack, url: String) {
        stopMediaPlayer()
        val player = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            setDataSource(url)
            isLooping = (_state.value.repeatMode == RepeatMode.ONE)
            setOnPreparedListener { mp ->
                mp.start()
                _state.value = _state.value.copy(
                    mode = PlaybackMode.TRACK_PREVIEW,
                    currentTrack = track,
                    currentLocalTrack = null,
                    isLoading = false,
                    isPlaying = true,
                    progressMs = 0L,
                    durationMs = mp.duration.coerceAtLeast(0).toLong(),
                    errorMessage = null
                )
                startProgressTicker()
            }
            setOnCompletionListener { mp ->
                handleTrackCompletion(mp)
            }
            setOnErrorListener { _, what, extra ->
                Log.e(TAG, "MediaPlayer error what=$what extra=$extra")
                progressJob?.cancel()
                _state.value = _state.value.copy(
                    isLoading = false,
                    isPlaying = false,
                    errorMessage = "Error de reproducción. Intenta de nuevo o activa el ambiente continuo."
                )
                true
            }
        }
        mediaPlayer = player
        player.prepareAsync()
    }

    private fun handleTrackCompletion(mp: MediaPlayer) {
        progressJob?.cancel()
        when (_state.value.repeatMode) {
            RepeatMode.ONE -> {
                try {
                    mp.seekTo(0)
                    mp.start()
                    _state.value = _state.value.copy(isPlaying = true, progressMs = 0L)
                    startProgressTicker()
                } catch (_: Exception) {
                }
            }
            RepeatMode.ALL -> playNext()
            RepeatMode.OFF -> {
                _state.value = _state.value.copy(
                    isPlaying = false,
                    progressMs = _state.value.durationMs
                )
            }
        }
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val player = mediaPlayer
                if (player != null && player.isPlaying) {
                    _state.value = _state.value.copy(
                        progressMs = player.currentPosition.coerceAtLeast(0).toLong(),
                        durationMs = player.duration.coerceAtLeast(0).toLong()
                    )
                }
                delay(400L)
            }
        }
    }

    private fun stopMediaPlayer() {
        progressJob?.cancel()
        progressJob = null
        try {
            mediaPlayer?.apply {
                if (isPlaying) stop()
                reset()
                release()
            }
        } catch (_: Exception) {
        } finally {
            mediaPlayer = null
        }
    }
}
