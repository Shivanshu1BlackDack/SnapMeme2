package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.StickerAccent
import com.example.ui.theme.InkBlack
import com.example.ui.theme.LocalStickerExtras
import com.example.ui.viewmodel.EditorDraft

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StickerEditorSheet(
    draft: EditorDraft,
    onTopChange: (String) -> Unit,
    onBottomChange: (String) -> Unit,
    onAccentChange: (StickerAccent) -> Unit,
    onRewriteAi: () -> Unit,
    onSave: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extras = LocalStickerExtras.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = draft.template.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${draft.template.region.label} · ${draft.template.vibe}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("editor_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close_sheet),
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            DieCutStickerPreview(
                drawableRes = draft.template.drawableRes(),
                imageUrl = draft.template.imageUrl,
                topCaption = draft.topCaption,
                bottomCaption = draft.bottomCaption,
                accent = draft.accent,
                contentDescription = "${draft.template.title} sticker preview",
                modifier = Modifier.width(212.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Accent color picker row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StickerAccent.entries.forEach { accent ->
                    val isSelected = draft.accent == accent
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onAccentChange(accent) }
                            .testTag("accent_${accent.code}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (isSelected) 38.dp else 30.dp)
                                .clip(CircleShape)
                                .background(Color(accent.hex))
                                .border(
                                    width = if (isSelected) 3.5.dp else 2.dp,
                                    color = extras.borderColor,
                                    shape = CircleShape
                                )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = draft.topCaption,
                onValueChange = { if (it.length <= 40) onTopChange(it) },
                label = { Text("Top line (optional)") },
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
                    .testTag("editor_top_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = draft.bottomCaption,
                onValueChange = { if (it.length <= 70) onBottomChange(it) },
                label = { Text("Punchline (English, Hindi, or Hinglish)") },
                maxLines = 2,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = extras.borderColor,
                    unfocusedBorderColor = extras.borderColor.copy(alpha = 0.5f),
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_bottom_input")
            )

            Spacer(modifier = Modifier.height(12.dp))

            PopActionButton(
                text = if (draft.isRewriting) "Writing punchline…" else "AI Punchier Rewrite",
                icon = if (draft.isRewriting) null else Icons.Rounded.AutoAwesome,
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = Color.White,
                enabled = !draft.isRewriting,
                onClick = onRewriteAi,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_ai_rewrite_button")
            )

            if (draft.isRewriting) {
                Spacer(modifier = Modifier.height(8.dp))
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
            }

            if (draft.rewriteError != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = draft.rewriteError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PopActionButton(
                    text = stringResource(R.string.action_copy_sticker),
                    icon = Icons.Rounded.ContentCopy,
                    containerColor = extras.badgeMint,
                    contentColor = InkBlack,
                    onClick = onCopy,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("editor_copy_button")
                )
                PopActionButton(
                    text = stringResource(R.string.action_share_sticker),
                    icon = Icons.Rounded.Share,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                    onClick = onShare,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("editor_share_button")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            PopActionButton(
                text = if (draft.existingSavedId > 0L) "Update Saved Sticker" else "Save to Vault",
                icon = Icons.Rounded.Bookmark,
                containerColor = extras.badgeYellow,
                contentColor = InkBlack,
                onClick = onSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_save_button")
            )
        }
    }
}
