package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.BubbleSize
import com.example.data.model.HumorTone
import com.example.data.model.InsertMode
import com.example.data.model.ThemeMode
import com.example.data.model.UserPreferences
import com.example.ui.components.PopActionButton
import com.example.ui.components.PopChip
import com.example.ui.components.PopStickerCard
import com.example.ui.theme.InkBlack
import com.example.ui.theme.LocalStickerExtras

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    prefs: UserPreferences,
    onEnglishChange: (Boolean) -> Unit,
    onHindiDesiChange: (Boolean) -> Unit,
    onInsertModeChange: (InsertMode) -> Unit,
    onToneChange: (HumorTone) -> Unit,
    onBubbleSizeChange: (BubbleSize) -> Unit,
    onAutoHideChange: (Boolean) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onClearCache: () -> Unit
) {
    val extras = LocalStickerExtras.current

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Customize languages, humor spice, and bubble behavior",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Language packs
            item {
                PopStickerCard(containerColor = MaterialTheme.colorScheme.surface) {
                    Text(
                        text = "Trending Meme Language Packs",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    ToggleSettingRow(
                        title = "Global English Memes",
                        subtitle = "Internet classics, sarcasm, side-eye & reaction slang",
                        checked = prefs.englishEnabled,
                        tag = "toggle_english_pack",
                        onCheckedChange = onEnglishChange
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    ToggleSettingRow(
                        title = "Hindi & Desi Memes",
                        subtitle = "Hinglish & Devanagari punchlines, chai uncle & drama",
                        checked = prefs.hindiDesiEnabled,
                        tag = "toggle_hindi_pack",
                        onCheckedChange = onHindiDesiChange
                    )
                }
            }

            // Insert mode
            item {
                PopStickerCard(containerColor = MaterialTheme.colorScheme.surface) {
                    Text(
                        text = "Default Sticker Tap Action",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        InsertMode.entries.forEach { mode ->
                            PopChip(
                                label = mode.label,
                                selected = prefs.defaultInsertMode == mode,
                                onClick = { onInsertModeChange(mode) },
                                selectedColor = extras.badgeMint,
                                modifier = Modifier.testTag("insert_mode_${mode.code}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = prefs.defaultInsertMode.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Humor Tone & Bubble Size
            item {
                PopStickerCard(containerColor = MaterialTheme.colorScheme.surface) {
                    Text(
                        text = "Humor Spice Level",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        HumorTone.entries.forEach { tone ->
                            PopChip(
                                label = tone.label,
                                selected = prefs.humorTone == tone,
                                onClick = { onToneChange(tone) },
                                selectedColor = extras.badgeYellow,
                                modifier = Modifier.testTag("tone_${tone.code}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Floating Bubble Size",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        BubbleSize.entries.forEach { size ->
                            PopChip(
                                label = size.label,
                                selected = prefs.bubbleSize == size,
                                onClick = { onBubbleSizeChange(size) },
                                selectedColor = MaterialTheme.colorScheme.secondary,
                                selectedTextColor = Color.White,
                                modifier = Modifier.testTag("bubble_size_${size.code}")
                            )
                        }
                    }
                }
            }

            // Experience toggles
            item {
                PopStickerCard(containerColor = MaterialTheme.colorScheme.surface) {
                    ToggleSettingRow(
                        title = "Auto-Hide Bubble on Capture",
                        subtitle = "Briefly hides the floating icon so screenshots stay clean",
                        checked = prefs.autoHideOnSnap,
                        tag = "toggle_auto_hide",
                        onCheckedChange = onAutoHideChange
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    ToggleSettingRow(
                        title = "Haptic Pop Feedback",
                        subtitle = "Light buzz when snapping or copying stickers",
                        checked = prefs.hapticsEnabled,
                        tag = "toggle_haptics",
                        onCheckedChange = onHapticsChange
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "App & Overlay Theme",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Follows your phone's dark mode automatically when set to Device",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            PopChip(
                                label = mode.label,
                                selected = prefs.themeMode == mode,
                                onClick = { onThemeModeChange(mode) },
                                selectedColor = extras.badgeYellow,
                                modifier = Modifier.testTag("theme_mode_${mode.code}")
                            )
                        }
                    }
                }
            }

            // Privacy & cache
            item {
                PopStickerCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Screenshot Privacy",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Chat screenshots are captured only when you tap the bubble, analyzed in memory to generate meme captions, and immediately discarded. They are never saved to your gallery.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    PopActionButton(
                        text = "Clear Temporary Sticker Cache",
                        icon = Icons.Rounded.CleaningServices,
                        containerColor = extras.badgeYellow,
                        contentColor = InkBlack,
                        onClick = onClearCache,
                        modifier = Modifier.testTag("clear_cache_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = InkBlack,
                checkedTrackColor = LocalStickerExtras.current.badgeMint
            ),
            modifier = Modifier.testTag(tag)
        )
    }
}
