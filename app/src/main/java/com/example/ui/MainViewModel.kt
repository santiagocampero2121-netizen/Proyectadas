package com.example.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioPlayerState
import com.example.audio.InAppAudioController
import com.example.audio.RepeatMode
import com.example.data.AppDatabase
import com.example.data.LocalAudioTrack
import com.example.data.LocalMusicStore
import com.example.data.MarvelSoundtrackCatalog
import com.example.data.MusicPreferences
import com.example.data.MusicTrack
import com.example.data.QuoteEmotion
import com.example.data.QuoteEntity
import com.example.data.QuoteRepository
import com.example.data.WidgetPreferences
import com.example.data.WidgetSnapshot
import com.example.data.WidgetTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "MainViewModel"

enum class AppTab {
    TODAY, ARCHIVE, MUSIC, WIDGET
}

sealed interface AiGenerationState {
    data object Idle : AiGenerationState
    data object Loading : AiGenerationState
    data class Success(val quote: QuoteEntity) : AiGenerationState
    data class Error(val message: String) : AiGenerationState
}

data class DetailSelection(
    val quoteId: Long,
    val fromWidget: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = QuoteRepository(
        context = application,
        quoteDao = AppDatabase.getInstance(application).quoteDao(),
        widgetPreferences = WidgetPreferences(application)
    )
    private val musicPreferences = MusicPreferences(application)
    private val localMusicStore = LocalMusicStore(application)

    val musicTracks: List<MusicTrack> = MarvelSoundtrackCatalog.tracks

    private val _localTracks = MutableStateFlow(localMusicStore.readTracks())
    val localTracks: StateFlow<List<LocalAudioTrack>> = _localTracks.asStateFlow()

    private val _backgroundTrackId = MutableStateFlow(localMusicStore.readBackgroundTrackId())
    val backgroundTrackId: StateFlow<String?> = _backgroundTrackId.asStateFlow()

    private val audioController = InAppAudioController(
        context = application,
        scope = viewModelScope,
        catalog = musicTracks
    ).also { controller ->
        controller.updateLocalPlaylist(_localTracks.value)
    }
    val audioState: StateFlow<AudioPlayerState> = audioController.state

    fun playTrack(track: MusicTrack) = audioController.playTrack(track)
    fun playLocalTrack(track: LocalAudioTrack) = audioController.playLocalTrack(
        track = track,
        playlist = _localTracks.value,
        loopSingle = track.id == _backgroundTrackId.value
    )
    fun toggleBackgroundTrack(track: LocalAudioTrack, onUpdated: (Boolean) -> Unit) {
        val nextId = if (_backgroundTrackId.value == track.id) null else track.id
        localMusicStore.setBackgroundTrackId(nextId)
        _backgroundTrackId.value = nextId
        if (nextId != null) {
            audioController.playLocalTrack(track, _localTracks.value, loopSingle = true)
            onUpdated(true)
        } else {
            onUpdated(false)
        }
    }
    fun toggleAmbient() = audioController.toggleAmbient()
    fun toggleAudioPlayPause() = audioController.togglePlayPause()
    fun playNextTrack() = audioController.playNext()
    fun playPreviousTrack() = audioController.playPrevious()
    fun toggleAutoAdvance() = audioController.toggleAutoAdvance()
    fun setRepeatMode(mode: RepeatMode) = audioController.setRepeatMode(mode)
    fun cycleRepeatMode() = audioController.cycleRepeatMode()
    fun dismissAudioPlayer() = audioController.dismissPlayer()

    fun addLocalAudioUris(uris: List<Uri>, onDone: (Int) -> Unit) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val previousCount = _localTracks.value.size
            val updated = localMusicStore.addUris(uris)
            _localTracks.value = updated
            audioController.updateLocalPlaylist(updated)
            val addedCount = (updated.size - previousCount).coerceAtLeast(0)
            onDone(addedCount)
            if (addedCount > 0 && !audioState.value.isPlaying) {
                val addedTrack = updated.first()
                // If user picked California, automatically make it the looping offline background!
                if ("california" in addedTrack.title.lowercase() && _backgroundTrackId.value == null) {
                    localMusicStore.setBackgroundTrackId(addedTrack.id)
                    _backgroundTrackId.value = addedTrack.id
                    audioController.playLocalTrack(addedTrack, updated, loopSingle = true)
                } else {
                    audioController.playLocalTrack(addedTrack, updated)
                }
            }
        }
    }

    fun removeLocalTrack(track: LocalAudioTrack) {
        val updated = localMusicStore.removeTrack(track.id)
        _localTracks.value = updated
        _backgroundTrackId.value = localMusicStore.readBackgroundTrackId()
        audioController.updateLocalPlaylist(updated)
    }

    override fun onCleared() {
        audioController.release()
        super.onCleared()
    }

    private val _favoriteTrackIds = MutableStateFlow(musicPreferences.readFavoriteIds())
    val favoriteTrackIds: StateFlow<Set<String>> = _favoriteTrackIds.asStateFlow()

    fun toggleTrackFavorite(trackId: String) {
        _favoriteTrackIds.value = musicPreferences.toggleFavorite(trackId)
    }

    val allQuotes: StateFlow<List<QuoteEntity>> = repository.allQuotes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteQuotes: StateFlow<List<QuoteEntity>> = repository.favoriteQuotes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _currentTab = MutableStateFlow(AppTab.TODAY)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    private val _detailSelection = MutableStateFlow<DetailSelection?>(null)
    val detailSelection: StateFlow<DetailSelection?> = _detailSelection.asStateFlow()

    val selectedDetailQuote: StateFlow<QuoteEntity?> = combine(
        _detailSelection,
        allQuotes
    ) { selection, quotes ->
        if (selection == null) null
        else quotes.firstOrNull { it.id == selection.quoteId }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _widgetSnapshot = MutableStateFlow(repository.getWidgetSnapshot())
    val widgetSnapshot: StateFlow<WidgetSnapshot> = _widgetSnapshot.asStateFlow()

    val activeDailyQuote: StateFlow<QuoteEntity?> = combine(
        _widgetSnapshot,
        allQuotes
    ) { snapshot, quotes ->
        quotes.firstOrNull { it.id == snapshot.quoteId }
            ?: QuoteEntity(
                id = snapshot.quoteId,
                text = snapshot.text,
                reflection = snapshot.reflection,
                question = snapshot.question,
                emotion = snapshot.emotion
            )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _selectedEmotion = MutableStateFlow(QuoteEmotion.SILENCIO)
    val selectedEmotion: StateFlow<QuoteEmotion> = _selectedEmotion.asStateFlow()

    private val _userPrompt = MutableStateFlow("")
    val userPrompt: StateFlow<String> = _userPrompt.asStateFlow()

    private val _generationState = MutableStateFlow<AiGenerationState>(AiGenerationState.Idle)
    val generationState: StateFlow<AiGenerationState> = _generationState.asStateFlow()

    init {
        viewModelScope.launch {
            val snapshot = repository.ensureSeededAndDailySynced()
            _widgetSnapshot.value = snapshot
        }
        val bgId = _backgroundTrackId.value
        val bgTrack = if (bgId != null) _localTracks.value.firstOrNull { it.id == bgId } else null
        if (bgTrack != null) {
            audioController.playLocalTrack(bgTrack, _localTracks.value, loopSingle = true)
        }
    }

    fun selectTab(tab: AppTab) {
        _currentTab.value = tab
    }

    fun selectEmotion(emotion: QuoteEmotion) {
        _selectedEmotion.value = emotion
    }

    fun updateUserPrompt(text: String) {
        _userPrompt.value = text.take(180)
    }

    fun openQuoteDetail(quoteId: Long, fromWidget: Boolean = false) {
        _detailSelection.value = DetailSelection(quoteId = quoteId, fromWidget = fromWidget)
        viewModelScope.launch {
            if (repository.getQuoteById(quoteId) == null) {
                val snapshot = repository.ensureSeededAndDailySynced()
                _widgetSnapshot.value = snapshot
                if (fromWidget) {
                    _detailSelection.value = DetailSelection(quoteId = snapshot.quoteId, fromWidget = true)
                }
            }
        }
    }

    fun closeDetail() {
        _detailSelection.value = null
    }

    fun generateQuote() {
        if (_generationState.value is AiGenerationState.Loading) return
        val emotion = _selectedEmotion.value
        val promptText = _userPrompt.value

        viewModelScope.launch {
            _generationState.value = AiGenerationState.Loading
            try {
                val created = repository.generateNewQuote(emotion, promptText)
                _generationState.value = AiGenerationState.Success(created)
                _userPrompt.value = ""
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI quote generation timed out", e)
                _generationState.value = AiGenerationState.Error(
                    "La generación tardó demasiado. Revisa tu conexión e inténtalo de nuevo."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI quote generation failed", e)
                _generationState.value = AiGenerationState.Error(
                    e.localizedMessage ?: "No se pudo crear la frase en este momento."
                )
            }
        }
    }

    fun clearGenerationError() {
        if (_generationState.value is AiGenerationState.Error) {
            _generationState.value = AiGenerationState.Idle
        }
    }

    fun toggleFavorite(quote: QuoteEntity) {
        viewModelScope.launch {
            repository.toggleFavorite(quote.id, quote.isFavorite)
            val currentGen = _generationState.value
            if (currentGen is AiGenerationState.Success && currentGen.quote.id == quote.id) {
                _generationState.value = AiGenerationState.Success(
                    currentGen.quote.copy(isFavorite = !quote.isFavorite)
                )
            }
        }
    }

    fun savePersonalNote(quoteId: Long, note: String) {
        viewModelScope.launch {
            repository.updatePersonalNote(quoteId, note)
        }
    }

    fun deleteQuote(quote: QuoteEntity) {
        viewModelScope.launch {
            repository.deleteQuote(quote.id)
            if (_detailSelection.value?.quoteId == quote.id) {
                _detailSelection.value = null
            }
            val currentGen = _generationState.value
            if (currentGen is AiGenerationState.Success && currentGen.quote.id == quote.id) {
                _generationState.value = AiGenerationState.Idle
            }
        }
    }

    fun pinToWidget(quote: QuoteEntity) {
        _widgetSnapshot.value = repository.pinQuoteToWidget(quote)
    }

    fun nextWidgetQuote() {
        viewModelScope.launch {
            _widgetSnapshot.value = repository.advanceWidgetToNextQuote()
        }
    }

    fun setWidgetTheme(theme: WidgetTheme) {
        _widgetSnapshot.value = repository.updateWidgetTheme(theme)
    }

    fun setAutoDailyEnabled(enabled: Boolean) {
        _widgetSnapshot.value = repository.updateAutoDaily(enabled)
    }

    fun syncWidgetSnapshot() {
        _widgetSnapshot.value = repository.getWidgetSnapshot()
    }
}
