package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.QuoteEmotion
import com.example.data.QuoteEntity

@Composable
fun ArchiveScreen(
    allQuotes: List<QuoteEntity>,
    activeWidgetQuoteId: Long,
    onOpenDetail: (QuoteEntity) -> Unit,
    onToggleFavorite: (QuoteEntity) -> Unit,
    onPinWidget: (QuoteEntity) -> Unit,
    onShare: (QuoteEntity) -> Unit,
    onCopy: (QuoteEntity) -> Unit,
    onDelete: (QuoteEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var emotionFilter by rememberSaveable { mutableStateOf<String?>(null) }

    val filteredQuotes = remember(allQuotes, favoritesOnly, emotionFilter) {
        allQuotes.filter { quote ->
            val matchesFav = !favoritesOnly || quote.isFavorite
            val matchesEmotion = emotionFilter == null ||
                quote.emotion.equals(emotionFilter, ignoreCase = true)
            matchesFav && matchesEmotion
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
            ) {
                Text(
                    text = stringResource(R.string.archive_title),
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.archive_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = !favoritesOnly && emotionFilter == null,
                        onClick = {
                            favoritesOnly = false
                            emotionFilter = null
                        },
                        label = { Text(stringResource(R.string.archive_filter_all)) },
                        colors = archiveChipColors(),
                        modifier = Modifier.testTag("filter_all_chip")
                    )
                }
                item {
                    FilterChip(
                        selected = favoritesOnly,
                        onClick = { favoritesOnly = !favoritesOnly },
                        label = { Text(stringResource(R.string.archive_filter_favorites)) },
                        colors = archiveChipColors(),
                        modifier = Modifier.testTag("filter_favorites_chip")
                    )
                }
                items(QuoteEmotion.entries) { emotion ->
                    val selected = emotionFilter == emotion.label
                    FilterChip(
                        selected = selected,
                        onClick = {
                            emotionFilter = if (selected) null else emotion.label
                        },
                        label = { Text(emotion.label) },
                        colors = archiveChipColors(),
                        modifier = Modifier.testTag("filter_emotion_${emotion.name.lowercase()}")
                    )
                }
            }
        }

        if (filteredQuotes.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 460.dp)
                        .padding(vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_empty_journal),
                        contentDescription = stringResource(R.string.cd_empty_illustration),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth(0.82f)
                            .aspectRatio(4f / 3f)
                            .clip(MaterialTheme.shapes.large)
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        text = stringResource(R.string.archive_empty_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.archive_empty_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            items(filteredQuotes, key = { it.id }) { quote ->
                com.example.ui.components.EditorialQuoteCard(
                    quote = quote,
                    isPinnedToWidget = quote.id == activeWidgetQuoteId,
                    onOpenDetail = { onOpenDetail(quote) },
                    onToggleFavorite = { onToggleFavorite(quote) },
                    onPinWidget = { onPinWidget(quote) },
                    onShare = { onShare(quote) },
                    onCopy = { onCopy(quote) },
                    onDelete = if (allQuotes.size > 1) { { onDelete(quote) } } else null,
                    modifier = Modifier.widthIn(max = 600.dp)
                )
            }
        }
    }
}

@Composable
private fun archiveChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
    selectedLabelColor = MaterialTheme.colorScheme.secondary,
    containerColor = MaterialTheme.colorScheme.surfaceContainer,
    labelColor = MaterialTheme.colorScheme.onSurfaceVariant
)
