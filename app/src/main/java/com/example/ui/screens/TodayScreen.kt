package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.QuoteEmotion
import com.example.data.QuoteEntity
import com.example.data.WidgetSnapshot
import com.example.ui.AiGenerationState
import com.example.ui.components.EditorialQuoteCard
import com.example.ui.components.EmotionPill
import com.example.ui.theme.Obsidian

@Composable
fun TodayScreen(
    dailyQuote: QuoteEntity?,
    widgetSnapshot: WidgetSnapshot,
    selectedEmotion: QuoteEmotion,
    userPrompt: String,
    generationState: AiGenerationState,
    onSelectEmotion: (QuoteEmotion) -> Unit,
    onUpdatePrompt: (String) -> Unit,
    onGenerateClick: () -> Unit,
    onRetryGenerate: () -> Unit,
    onOpenDetail: (QuoteEntity) -> Unit,
    onToggleFavorite: (QuoteEntity) -> Unit,
    onPinWidget: (QuoteEntity) -> Unit,
    onShare: (QuoteEntity) -> Unit,
    onCopy: (QuoteEntity) -> Unit,
    isAudioPlaying: Boolean = false,
    onToggleQuickAudio: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Editorial Masthead
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.app_tagline),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    onClick = onToggleQuickAudio,
                    shape = RoundedCornerShape(999.dp),
                    color = if (isAudioPlaying) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isAudioPlaying) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline
                        }
                    ),
                    modifier = Modifier.testTag("masthead_audio_toggle")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = if (isAudioPlaying) {
                                Icons.Filled.Pause
                            } else {
                                Icons.Outlined.MusicNote
                            },
                            contentDescription = stringResource(R.string.cd_play_pause),
                            tint = if (isAudioPlaying) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isAudioPlaying) {
                                stringResource(R.string.music_pause_in_app)
                            } else {
                                stringResource(R.string.nav_music)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isAudioPlaying) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }

        // Hero Daily Quote Card over rain-streaked nocturnal photography
        if (dailyQuote != null) {
            item {
                DailyHeroQuoteCard(
                    quote = dailyQuote,
                    displayDate = widgetSnapshot.displayDate,
                    onOpenDetail = { onOpenDetail(dailyQuote) },
                    onToggleFavorite = { onToggleFavorite(dailyQuote) },
                    onShare = { onShare(dailyQuote) },
                    onCopy = { onCopy(dailyQuote) },
                    onPinWidget = { onPinWidget(dailyQuote) },
                    modifier = Modifier.widthIn(max = 600.dp)
                )
            }
        }

        // AI Quote Generator Section
        item {
            GeneratorSection(
                selectedEmotion = selectedEmotion,
                userPrompt = userPrompt,
                isLoading = generationState is AiGenerationState.Loading,
                onSelectEmotion = onSelectEmotion,
                onUpdatePrompt = onUpdatePrompt,
                onGenerateClick = onGenerateClick,
                modifier = Modifier.widthIn(max = 600.dp)
            )
        }

        // Transparent AI Error Card
        if (generationState is AiGenerationState.Error) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .testTag("generation_error_card"),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = generationState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(
                            onClick = onRetryGenerate,
                            modifier = Modifier
                                .align(Alignment.End)
                                .testTag("retry_generate_button")
                        ) {
                            Text(
                                text = stringResource(R.string.today_retry),
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
        }

        // Newly Generated Quote Result
        item {
            AnimatedVisibility(
                visible = generationState is AiGenerationState.Success,
                enter = fadeIn(spring()) + slideInVertically(spring()) { it / 4 },
                exit = fadeOut()
            ) {
                if (generationState is AiGenerationState.Success) {
                    val created = generationState.quote
                    EditorialQuoteCard(
                        quote = created,
                        isPinnedToWidget = widgetSnapshot.quoteId == created.id,
                        onOpenDetail = { onOpenDetail(created) },
                        onToggleFavorite = { onToggleFavorite(created) },
                        onPinWidget = { onPinWidget(created) },
                        onShare = { onShare(created) },
                        onCopy = { onCopy(created) },
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .testTag("generated_quote_result")
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyHeroQuoteCard(
    quote: QuoteEntity,
    displayDate: String,
    onOpenDetail: () -> Unit,
    onToggleFavorite: () -> Unit,
    onShare: () -> Unit,
    onCopy: () -> Unit,
    onPinWidget: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onOpenDetail,
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .testTag("daily_hero_card"),
        shape = MaterialTheme.shapes.extraLarge,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)),
        color = MaterialTheme.colorScheme.surface
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(
                    id = com.example.ui.components.QuoteBackdropResolver.resolve(quote)
                ),
                contentDescription = stringResource(R.string.cd_hero_background),
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )

            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Obsidian.copy(alpha = 0.42f),
                                Obsidian.copy(alpha = 0.68f),
                                Obsidian.copy(alpha = 0.90f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 22.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EmotionPill(
                        label = stringResource(R.string.today_section_daily),
                        isAccent = true
                    )
                    Text(
                        text = displayDate,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.9f)
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                Text(
                    text = "“${quote.text}”",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = quote.emotion.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Button(
                        onClick = onOpenDetail,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("hero_view_detail_button")
                    ) {
                        Text(
                            text = stringResource(R.string.today_action_details),
                            style = MaterialTheme.typography.labelLarge
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier.testTag("hero_favorite_button")
                        ) {
                            Icon(
                                imageVector = if (quote.isFavorite) {
                                    Icons.Filled.Favorite
                                } else {
                                    Icons.Outlined.FavoriteBorder
                                },
                                contentDescription = stringResource(R.string.cd_favorite_toggle),
                                tint = if (quote.isFavorite) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color.White.copy(alpha = 0.85f)
                                },
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        IconButton(
                            onClick = onCopy,
                            modifier = Modifier.testTag("hero_copy_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = stringResource(R.string.cd_copy_quote),
                                tint = Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        IconButton(
                            onClick = onShare,
                            modifier = Modifier.testTag("hero_share_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = stringResource(R.string.cd_share_quote),
                                tint = Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        IconButton(
                            onClick = onPinWidget,
                            modifier = Modifier.testTag("hero_pin_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PushPin,
                                contentDescription = stringResource(R.string.cd_pin_widget),
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GeneratorSection(
    selectedEmotion: QuoteEmotion,
    userPrompt: String,
    isLoading: Boolean,
    onSelectEmotion: (QuoteEmotion) -> Unit,
    onUpdatePrompt: (String) -> Unit,
    onGenerateClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.today_section_generate),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = stringResource(R.string.today_generate_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(14.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(QuoteEmotion.entries) { emotion ->
                    val selected = emotion == selectedEmotion
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectEmotion(emotion) },
                        label = {
                            Text(
                                text = emotion.label,
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                            selectedLabelColor = MaterialTheme.colorScheme.secondary,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = MaterialTheme.colorScheme.outline,
                            selectedBorderColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("emotion_chip_${emotion.name.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = userPrompt,
                onValueChange = onUpdatePrompt,
                label = { Text(stringResource(R.string.today_prompt_label)) },
                placeholder = { Text(stringResource(R.string.today_prompt_placeholder)) },
                singleLine = false,
                maxLines = 3,
                shape = MaterialTheme.shapes.medium,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                    cursorColor = MaterialTheme.colorScheme.primary,
                    focusedLabelColor = MaterialTheme.colorScheme.secondary,
                    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("generator_prompt_input")
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedButton(
                onClick = onGenerateClick,
                enabled = !isLoading,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isLoading) {
                        MaterialTheme.colorScheme.outline
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    contentColor = MaterialTheme.colorScheme.secondary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("generate_quote_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.today_generating),
                        style = MaterialTheme.typography.labelLarge
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.today_generate_button),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
