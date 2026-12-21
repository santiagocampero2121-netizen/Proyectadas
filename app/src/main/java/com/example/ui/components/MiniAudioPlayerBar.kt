package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.AudioPlayerState
import com.example.audio.PlaybackMode
import com.example.audio.RepeatMode
import com.example.data.formatDurationMs

@Composable
fun MiniAudioPlayerBar(
    state: AudioPlayerState,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    onClose: () -> Unit,
    onOpenMusicTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = state.hasActiveSession,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier
    ) {
        val isTrackBased = state.mode == PlaybackMode.TRACK_PREVIEW || state.mode == PlaybackMode.LOCAL_TRACK
        Surface(
            onClick = onOpenMusicTab,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .testTag("mini_audio_player_bar"),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            tonalElevation = 4.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = when (state.mode) {
                            PlaybackMode.AMBIENT -> Icons.Outlined.NightsStay
                            PlaybackMode.LOCAL_TRACK -> Icons.Outlined.LibraryMusic
                            else -> Icons.Outlined.GraphicEq
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 6.dp)
                    ) {
                        Text(
                            text = when (state.mode) {
                                PlaybackMode.AMBIENT -> stringResource(R.string.ambient_track_title)
                                PlaybackMode.LOCAL_TRACK -> state.currentLocalTrack?.title.orEmpty()
                                PlaybackMode.TRACK_PREVIEW -> state.currentTrack?.title.orEmpty()
                                PlaybackMode.NONE -> ""
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                state.isLoading -> stringResource(R.string.music_loading_preview)
                                state.errorMessage != null -> state.errorMessage
                                state.mode == PlaybackMode.AMBIENT -> stringResource(R.string.ambient_track_subtitle)
                                state.mode == PlaybackMode.LOCAL_TRACK -> buildString {
                                    append(state.currentLocalTrack?.artist.orEmpty())
                                    if (state.durationMs > 0L) {
                                        append(" · ")
                                        append(formatDurationMs(state.progressMs))
                                        append(" / ")
                                        append(formatDurationMs(state.durationMs))
                                    } else {
                                        append(" · ")
                                        append(stringResource(R.string.local_full_song_badge))
                                    }
                                }
                                else -> buildString {
                                    append(state.currentTrack?.artist.orEmpty())
                                    append(" · ")
                                    append(stringResource(R.string.music_preview_badge))
                                }
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (state.errorMessage != null) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (isTrackBased) {
                        IconButton(
                            onClick = onPrevious,
                            modifier = Modifier.testTag("mini_player_prev")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SkipPrevious,
                                contentDescription = stringResource(R.string.cd_previous_track),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    IconButton(
                        onClick = onTogglePlayPause,
                        modifier = Modifier.testTag("mini_player_play_pause")
                    ) {
                        if (state.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        } else {
                            Icon(
                                imageVector = if (state.isPlaying) {
                                    Icons.Filled.Pause
                                } else {
                                    Icons.Filled.PlayArrow
                                },
                                contentDescription = stringResource(R.string.cd_play_pause),
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }

                    if (isTrackBased) {
                        IconButton(
                            onClick = onNext,
                            modifier = Modifier.testTag("mini_player_next")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SkipNext,
                                contentDescription = stringResource(R.string.cd_next_track),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        IconButton(
                            onClick = onCycleRepeat,
                            modifier = Modifier.testTag("mini_player_repeat")
                        ) {
                            Icon(
                                imageVector = when (state.repeatMode) {
                                    RepeatMode.ONE -> Icons.Filled.RepeatOne
                                    RepeatMode.ALL, RepeatMode.OFF -> Icons.Filled.Repeat
                                },
                                contentDescription = stringResource(R.string.cd_repeat_mode),
                                tint = when (state.repeatMode) {
                                    RepeatMode.OFF -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                    RepeatMode.ALL, RepeatMode.ONE -> MaterialTheme.colorScheme.secondary
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("mini_player_close")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.cd_close_player),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                if (isTrackBased && state.durationMs > 0L) {
                    val progress = (state.progressMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.outline
                    )
                }
            }
        }
    }
}
