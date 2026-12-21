package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.configureAppCheck
import com.example.ui.AppTab
import com.example.ui.MainViewModel
import com.example.ui.components.MiniAudioPlayerBar
import com.example.ui.components.copyQuoteToClipboard
import com.example.ui.components.shareQuote
import com.example.ui.screens.ArchiveScreen
import com.example.ui.screens.MusicScreen
import com.example.ui.screens.QuoteDetailScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.screens.WidgetScreen
import com.example.ui.theme.EcosTheme
import com.example.widget.DailyQuoteWidgetProvider
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        handleWidgetIntent(intent)

        setContent {
            EcosTheme {
                EcosApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWidgetIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.syncWidgetSnapshot()
    }

    private fun handleWidgetIntent(intent: Intent?) {
        if (intent == null) return
        val fromWidget = intent.getBooleanExtra(DailyQuoteWidgetProvider.EXTRA_FROM_WIDGET, false)
        val quoteId = intent.getLongExtra(DailyQuoteWidgetProvider.EXTRA_QUOTE_ID, -1L)
        if (fromWidget && quoteId > 0L) {
            viewModel.openQuoteDetail(quoteId, fromWidget = true)
            // Clear extras so configuration changes don't reopen detail unexpectedly.
            intent.removeExtra(DailyQuoteWidgetProvider.EXTRA_FROM_WIDGET)
            intent.removeExtra(DailyQuoteWidgetProvider.EXTRA_QUOTE_ID)
        }
    }
}

@Composable
private fun EcosApp(viewModel: MainViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val allQuotes by viewModel.allQuotes.collectAsStateWithLifecycle()
    val widgetSnapshot by viewModel.widgetSnapshot.collectAsStateWithLifecycle()
    val activeDailyQuote by viewModel.activeDailyQuote.collectAsStateWithLifecycle()
    val selectedEmotion by viewModel.selectedEmotion.collectAsStateWithLifecycle()
    val userPrompt by viewModel.userPrompt.collectAsStateWithLifecycle()
    val generationState by viewModel.generationState.collectAsStateWithLifecycle()
    val detailSelection by viewModel.detailSelection.collectAsStateWithLifecycle()
    val detailQuote by viewModel.selectedDetailQuote.collectAsStateWithLifecycle()
    val favoriteTrackIds by viewModel.favoriteTrackIds.collectAsStateWithLifecycle()
    val localTracks by viewModel.localTracks.collectAsStateWithLifecycle()
    val backgroundTrackId by viewModel.backgroundTrackId.collectAsStateWithLifecycle()
    val audioState by viewModel.audioState.collectAsStateWithLifecycle()

    val showToast: (String) -> Unit = { message ->
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    val activeDetail = detailQuote
    if (detailSelection != null && activeDetail != null) {
        Box(modifier = Modifier.fillMaxSize()) {
            QuoteDetailScreen(
                quote = activeDetail,
                fromWidget = detailSelection?.fromWidget == true,
                isPinnedToWidget = widgetSnapshot.quoteId == activeDetail.id,
                onBack = { viewModel.closeDetail() },
                onToggleFavorite = { viewModel.toggleFavorite(activeDetail) },
                onPinWidget = {
                    viewModel.pinToWidget(activeDetail)
                    showToast(context.getString(R.string.widget_updated_toast))
                },
                onShare = { shareQuote(context, activeDetail) },
                onCopy = {
                    copyQuoteToClipboard(context, activeDetail)
                    showToast(context.getString(R.string.today_copied_toast))
                },
                onSaveNote = { note ->
                    viewModel.savePersonalNote(activeDetail.id, note)
                    showToast(context.getString(R.string.detail_note_saved_toast))
                }
            )
            MiniAudioPlayerBar(
                state = audioState,
                onTogglePlayPause = viewModel::toggleAudioPlayPause,
                onPrevious = viewModel::playPreviousTrack,
                onNext = viewModel::playNextTrack,
                onCycleRepeat = viewModel::cycleRepeatMode,
                onClose = viewModel::dismissAudioPlayer,
                onOpenMusicTab = {
                    viewModel.closeDetail()
                    viewModel.selectTab(AppTab.MUSIC)
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
            )
        }
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            Column {
                MiniAudioPlayerBar(
                    state = audioState,
                    onTogglePlayPause = viewModel::toggleAudioPlayPause,
                    onPrevious = viewModel::playPreviousTrack,
                    onNext = viewModel::playNextTrack,
                    onCycleRepeat = viewModel::cycleRepeatMode,
                    onClose = viewModel::dismissAudioPlayer,
                    onOpenMusicTab = { viewModel.selectTab(AppTab.MUSIC) }
                )
                NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp
            ) {
                val navColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.secondary,
                    selectedTextColor = MaterialTheme.colorScheme.secondary,
                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )

                NavigationBarItem(
                    selected = currentTab == AppTab.TODAY,
                    onClick = { viewModel.selectTab(AppTab.TODAY) },
                    icon = {
                        Icon(
                            imageVector = if (currentTab == AppTab.TODAY) {
                                Icons.Filled.AutoStories
                            } else {
                                Icons.Outlined.AutoStories
                            },
                            contentDescription = stringResource(R.string.nav_today)
                        )
                    },
                    label = { Text(stringResource(R.string.nav_today)) },
                    colors = navColors,
                    modifier = Modifier.testTag("nav_today")
                )

                NavigationBarItem(
                    selected = currentTab == AppTab.ARCHIVE,
                    onClick = { viewModel.selectTab(AppTab.ARCHIVE) },
                    icon = {
                        Icon(
                            imageVector = if (currentTab == AppTab.ARCHIVE) {
                                Icons.Filled.Bookmark
                            } else {
                                Icons.Outlined.BookmarkBorder
                            },
                            contentDescription = stringResource(R.string.nav_archive)
                        )
                    },
                    label = { Text(stringResource(R.string.nav_archive)) },
                    colors = navColors,
                    modifier = Modifier.testTag("nav_archive")
                )

                NavigationBarItem(
                    selected = currentTab == AppTab.MUSIC,
                    onClick = { viewModel.selectTab(AppTab.MUSIC) },
                    icon = {
                        Icon(
                            imageVector = if (currentTab == AppTab.MUSIC) {
                                Icons.Filled.MusicNote
                            } else {
                                Icons.Outlined.MusicNote
                            },
                            contentDescription = stringResource(R.string.nav_music)
                        )
                    },
                    label = { Text(stringResource(R.string.nav_music)) },
                    colors = navColors,
                    modifier = Modifier.testTag("nav_music")
                )

                NavigationBarItem(
                    selected = currentTab == AppTab.WIDGET,
                    onClick = { viewModel.selectTab(AppTab.WIDGET) },
                    icon = {
                        Icon(
                            imageVector = if (currentTab == AppTab.WIDGET) {
                                Icons.Filled.Widgets
                            } else {
                                Icons.Outlined.Widgets
                            },
                            contentDescription = stringResource(R.string.nav_widget)
                        )
                    },
                    label = { Text(stringResource(R.string.nav_widget)) },
                    colors = navColors,
                    modifier = Modifier.testTag("nav_widget")
                )
            }
            }
        }
    ) { innerPadding ->
        AnimatedContent(
            targetState = currentTab,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "tab_transition",
            modifier = Modifier.padding(innerPadding)
        ) { tab ->
            when (tab) {
                AppTab.TODAY -> TodayScreen(
                    dailyQuote = activeDailyQuote,
                    widgetSnapshot = widgetSnapshot,
                    selectedEmotion = selectedEmotion,
                    userPrompt = userPrompt,
                    generationState = generationState,
                    onSelectEmotion = viewModel::selectEmotion,
                    onUpdatePrompt = viewModel::updateUserPrompt,
                    onGenerateClick = viewModel::generateQuote,
                    onRetryGenerate = {
                        viewModel.clearGenerationError()
                        viewModel.generateQuote()
                    },
                    onOpenDetail = { viewModel.openQuoteDetail(it.id) },
                    onToggleFavorite = viewModel::toggleFavorite,
                    onPinWidget = {
                        viewModel.pinToWidget(it)
                        showToast(context.getString(R.string.widget_updated_toast))
                    },
                    onShare = { shareQuote(context, it) },
                    onCopy = {
                        copyQuoteToClipboard(context, it)
                        showToast(context.getString(R.string.today_copied_toast))
                    },
                    isAudioPlaying = audioState.isPlaying,
                    onToggleQuickAudio = viewModel::toggleAudioPlayPause
                )

                AppTab.ARCHIVE -> ArchiveScreen(
                    allQuotes = allQuotes,
                    activeWidgetQuoteId = widgetSnapshot.quoteId,
                    onOpenDetail = { viewModel.openQuoteDetail(it.id) },
                    onToggleFavorite = viewModel::toggleFavorite,
                    onPinWidget = {
                        viewModel.pinToWidget(it)
                        showToast(context.getString(R.string.widget_updated_toast))
                    },
                    onShare = { shareQuote(context, it) },
                    onCopy = {
                        copyQuoteToClipboard(context, it)
                        showToast(context.getString(R.string.today_copied_toast))
                    },
                    onDelete = {
                        viewModel.deleteQuote(it)
                        showToast(context.getString(R.string.archive_deleted_toast))
                    }
                )

                AppTab.MUSIC -> MusicScreen(
                    tracks = viewModel.musicTracks,
                    localTracks = localTracks,
                    backgroundTrackId = backgroundTrackId,
                    favoriteTrackIds = favoriteTrackIds,
                    audioState = audioState,
                    onAddLocalUris = { uris ->
                        viewModel.addLocalAudioUris(uris) { count ->
                            if (count > 0) {
                                showToast(context.getString(R.string.local_added_toast, count))
                            }
                        }
                    },
                    onPlayLocalTrack = viewModel::playLocalTrack,
                    onToggleBackgroundTrack = { track ->
                        viewModel.toggleBackgroundTrack(track) { enabled ->
                            showToast(
                                context.getString(
                                    if (enabled) R.string.local_set_bg_toast
                                    else R.string.local_unset_bg_toast
                                )
                            )
                        }
                    },
                    onRemoveLocalTrack = { track ->
                        viewModel.removeLocalTrack(track)
                        showToast(context.getString(R.string.local_removed_toast))
                    },
                    onPlayTrack = viewModel::playTrack,
                    onToggleAmbient = viewModel::toggleAmbient,
                    onSelectRepeatMode = viewModel::setRepeatMode,
                    onToggleFavorite = viewModel::toggleTrackFavorite,
                    onShowMessage = showToast
                )

                AppTab.WIDGET -> WidgetScreen(
                    snapshot = widgetSnapshot,
                    onSelectTheme = viewModel::setWidgetTheme,
                    onToggleAutoDaily = viewModel::setAutoDailyEnabled,
                    onNextQuote = viewModel::nextWidgetQuote,
                    onOpenDetailFromPreview = { id ->
                        viewModel.openQuoteDetail(id, fromWidget = true)
                    },
                    onShowMessage = showToast
                )
            }
        }
    }
}
