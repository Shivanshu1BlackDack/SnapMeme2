package com.example.ui.screens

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.SavedSticker
import com.example.ui.components.DieCutStickerPreview
import com.example.ui.components.PopActionButton
import com.example.ui.components.PopChip
import com.example.ui.components.PopStickerCard
import com.example.ui.components.StickerBadgePill
import com.example.ui.theme.LocalStickerExtras

@Composable
fun SavedScreen(
    stickers: List<SavedSticker>,
    onCopy: (SavedSticker) -> Unit,
    onShare: (SavedSticker) -> Unit,
    onEdit: (SavedSticker) -> Unit,
    onToggleFavorite: (SavedSticker) -> Unit,
    onDelete: (SavedSticker) -> Unit,
    onExploreTemplates: () -> Unit
) {
    val extras = LocalStickerExtras.current
    var favoritesOnly by remember { mutableStateOf(false) }

    val displayed = remember(stickers, favoritesOnly) {
        if (favoritesOnly) stickers.filter { it.isFavorite } else stickers
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Sticker Vault",
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Your favorite custom captions and recent snaps",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PopChip(
                    label = "All Saved (${stickers.size})",
                    selected = !favoritesOnly,
                    onClick = { favoritesOnly = false },
                    selectedColor = extras.badgeYellow,
                    modifier = Modifier.testTag("vault_filter_all")
                )
                PopChip(
                    label = "Favorites",
                    selected = favoritesOnly,
                    onClick = { favoritesOnly = true },
                    selectedColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = Color.White,
                    modifier = Modifier.testTag("vault_filter_favorites")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (displayed.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 64.dp),
                    contentAlignment = Alignment.Center
                ) {
                    PopStickerCard(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.widthIn(max = 360.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val preview = if (LocalInspectionMode.current) {
                                painterResource(R.drawable.img_meme_faint_panda)
                            } else null
                            AsyncImage(
                                model = R.drawable.img_meme_faint_panda,
                                contentDescription = "Empty vault illustration",
                                placeholder = preview,
                                error = preview,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(120.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.empty_saved_title),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.empty_saved_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            PopActionButton(
                                text = "Browse Trending Packs",
                                icon = Icons.Rounded.Explore,
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = Color.White,
                                onClick = onExploreTemplates,
                                modifier = Modifier.testTag("empty_vault_explore_button")
                            )
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 158.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(displayed, key = { it.id }) { sticker ->
                        PopStickerCard(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentPadding = PaddingValues(10.dp),
                            onClick = { onEdit(sticker) }
                        ) {
                            DieCutStickerPreview(
                                drawableRes = sticker.drawableRes(),
                                imageUrl = sticker.imageUrl,
                                topCaption = sticker.topCaption,
                                bottomCaption = sticker.bottomCaption,
                                accent = sticker.accent,
                                contentDescription = sticker.title,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StickerBadgePill(
                                    text = sticker.languageTag,
                                    backgroundColor = if (sticker.languageTag == "EN") {
                                        extras.badgeYellow
                                    } else {
                                        extras.badgeMint
                                    }
                                )
                                Text(
                                    text = "${sticker.shareCount}× sent",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                IconButton(onClick = { onCopy(sticker) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = stringResource(R.string.action_copy_sticker),
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                IconButton(onClick = { onShare(sticker) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = stringResource(R.string.action_share_sticker),
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                IconButton(onClick = { onToggleFavorite(sticker) }) {
                                    Icon(
                                        imageVector = if (sticker.isFavorite) {
                                            Icons.Rounded.Favorite
                                        } else {
                                            Icons.Rounded.FavoriteBorder
                                        },
                                        contentDescription = stringResource(R.string.cd_favorite_toggle),
                                        tint = if (sticker.isFavorite) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                                IconButton(onClick = { onDelete(sticker) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.cd_delete_sticker),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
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
