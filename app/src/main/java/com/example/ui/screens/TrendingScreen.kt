package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.FeedSyncState
import com.example.data.model.MemeRegion
import com.example.data.model.MemeTemplate
import com.example.data.model.StickerAccent
import com.example.ui.components.DieCutStickerPreview
import com.example.ui.components.PopActionButton
import com.example.ui.components.PopChip
import com.example.ui.components.PopStickerCard
import com.example.ui.components.StickerBadgePill
import com.example.ui.theme.InkBlack
import com.example.ui.theme.LocalStickerExtras

@Composable
fun TrendingScreen(
    templates: List<MemeTemplate>,
    feedSyncState: FeedSyncState,
    onRefreshFeed: () -> Unit,
    onImportFromGallery: (Uri) -> Unit,
    onDeleteImported: (MemeTemplate) -> Unit,
    onTemplateClick: (MemeTemplate) -> Unit
) {
    val extras = LocalStickerExtras.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedRegion by remember { mutableStateOf<MemeRegion?>(null) }
    var importedOnly by remember { mutableStateOf(false) }
    var selectedVibe by remember { mutableStateOf("All") }

    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let(onImportFromGallery)
    }

    val vibes = remember { listOf("All", "Sarcasm", "Roast", "Shock", "Drama", "Relatable", "Wholesome") }

    val filtered by remember(templates, searchQuery, selectedRegion, importedOnly, selectedVibe) {
        derivedStateOf {
            val q = searchQuery.trim().lowercase()
            templates.filter { t ->
                val matchesImported = !importedOnly || t.isUserImported
                val matchesRegion = selectedRegion == null || t.region == selectedRegion
                val matchesVibe = selectedVibe == "All" || t.vibe.equals(selectedVibe, ignoreCase = true)
                val matchesQuery = q.isEmpty() ||
                    t.title.lowercase().contains(q) ||
                    t.tags.lowercase().contains(q) ||
                    t.sourceName.lowercase().contains(q)
                matchesImported && matchesRegion && matchesVibe && matchesQuery
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Live Viral Memes",
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Imgflip classics, Reddit Indian/Global feeds & your IG/X/YT imports",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                }
                IconButton(
                    onClick = onRefreshFeed,
                    enabled = feedSyncState !is FeedSyncState.Syncing,
                    modifier = Modifier.testTag("refresh_live_feed_button")
                ) {
                    if (feedSyncState is FeedSyncState.Syncing) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh live memes",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PopActionButton(
                    text = "Import IG / X / YT",
                    icon = Icons.Rounded.AddPhotoAlternate,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                    onClick = {
                        pickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("import_meme_button")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search Drake, Hera Pheri, Distracted, Imgflip…") },
                leadingIcon = {
                    Icon(imageVector = Icons.Rounded.Search, contentDescription = null)
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = extras.borderColor,
                    unfocusedBorderColor = extras.borderColor.copy(alpha = 0.5f),
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("trending_search_input")
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Region & Source chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    PopChip(
                        label = "All (${templates.size})",
                        selected = selectedRegion == null && !importedOnly,
                        onClick = {
                            selectedRegion = null
                            importedOnly = false
                        },
                        selectedColor = extras.badgeYellow,
                        modifier = Modifier.testTag("region_chip_all")
                    )
                }
                item {
                    PopChip(
                        label = "Global EN",
                        selected = selectedRegion == MemeRegion.GLOBAL_EN && !importedOnly,
                        onClick = {
                            selectedRegion = MemeRegion.GLOBAL_EN
                            importedOnly = false
                        },
                        selectedColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = Color.White,
                        modifier = Modifier.testTag("region_chip_en")
                    )
                }
                item {
                    PopChip(
                        label = "Hindi & Desi",
                        selected = selectedRegion == MemeRegion.HINDI_DESI && !importedOnly,
                        onClick = {
                            selectedRegion = MemeRegion.HINDI_DESI
                            importedOnly = false
                        },
                        selectedColor = extras.badgeMint,
                        modifier = Modifier.testTag("region_chip_desi")
                    )
                }
                item {
                    PopChip(
                        label = "My Imports",
                        selected = importedOnly,
                        onClick = {
                            importedOnly = !importedOnly
                            if (importedOnly) selectedRegion = null
                        },
                        selectedColor = MaterialTheme.colorScheme.secondary,
                        selectedTextColor = Color.White,
                        modifier = Modifier.testTag("region_chip_imported")
                    )
                }
            }

            // Vibe chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(vibes) { vibe ->
                    PopChip(
                        label = vibe,
                        selected = selectedVibe == vibe,
                        onClick = { selectedVibe = vibe },
                        selectedColor = MaterialTheme.colorScheme.secondary,
                        selectedTextColor = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            when {
                feedSyncState is FeedSyncState.Syncing && templates.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(strokeWidth = 3.5.dp)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Pulling original trending memes…",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }

                filtered.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        PopStickerCard(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.widthIn(max = 360.dp)
                        ) {
                            Text(
                                text = if (feedSyncState is FeedSyncState.Error) {
                                    "Couldn't load live meme feeds"
                                } else {
                                    "No memes match this filter"
                                },
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = (feedSyncState as? FeedSyncState.Error)?.message
                                    ?: "Try clearing search/filters or import any meme screenshot directly from Instagram, X, or YouTube.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            PopActionButton(
                                text = "Refresh Live Feed",
                                icon = Icons.Rounded.Refresh,
                                containerColor = extras.badgeYellow,
                                contentColor = InkBlack,
                                onClick = onRefreshFeed,
                                modifier = Modifier.testTag("empty_trending_retry_button")
                            )
                        }
                    }
                }

                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 156.dp),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filtered, key = { it.id }) { template ->
                            val accent = when {
                                template.isUserImported -> StickerAccent.INDIGO
                                template.region == MemeRegion.HINDI_DESI -> StickerAccent.CORAL
                                else -> StickerAccent.YELLOW
                            }
                            PopStickerCard(
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentPadding = PaddingValues(10.dp),
                                onClick = { onTemplateClick(template) },
                                modifier = Modifier.testTag("template_card_${template.id}")
                            ) {
                                DieCutStickerPreview(
                                    drawableRes = template.drawableRes(),
                                    imageUrl = template.imageUrl,
                                    topCaption = template.defaultTop,
                                    bottomCaption = template.defaultBottom,
                                    accent = accent,
                                    contentDescription = template.title,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = template.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (template.isUserImported) {
                                        IconButton(onClick = { onDeleteImported(template) }) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Delete imported meme",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StickerBadgePill(
                                        text = template.region.badgeText,
                                        backgroundColor = if (template.region == MemeRegion.HINDI_DESI) {
                                            extras.badgeMint
                                        } else {
                                            extras.badgeYellow
                                        }
                                    )
                                    Text(
                                        text = template.sourceName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
