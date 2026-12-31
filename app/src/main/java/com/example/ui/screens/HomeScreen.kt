package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AnalysisUiState
import com.example.data.model.InsertMode
import com.example.data.model.SavedSticker
import com.example.data.model.SuggestedSticker
import com.example.data.model.UserPreferences
import com.example.overlay.OverlayBubbleService
import com.example.overlay.OverlaySessionState
import com.example.ui.components.DieCutStickerPreview
import com.example.ui.components.PopActionButton
import com.example.ui.components.PopStickerCard
import com.example.ui.components.StickerBadgePill
import com.example.ui.theme.InkBlack
import com.example.ui.theme.LocalStickerExtras

@Composable
fun HomeScreen(
    prefs: UserPreferences,
    templateCount: Int,
    chatInput: String,
    analysisState: AnalysisUiState,
    recentSaved: List<SavedSticker>,
    onChatInputChange: (String) -> Unit,
    onAnalyzeChatLine: (String?) -> Unit,
    onAnalyzeScreenshot: (Uri) -> Unit,
    onRetryAnalysis: () -> Unit,
    onCopySuggestion: (SuggestedSticker) -> Unit,
    onShareSuggestion: (SuggestedSticker) -> Unit,
    onSaveSuggestion: (SuggestedSticker, String) -> Unit,
    onEditSuggestion: (SuggestedSticker, String) -> Unit,
    onOpenSavedSticker: (SavedSticker) -> Unit,
    onNavigateToTrending: () -> Unit,
    onRequestProjectionAndStart: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val extras = LocalStickerExtras.current

    val isBubbleRunning by OverlaySessionState.isBubbleRunning.collectAsStateWithLifecycle()
    val hasProjectionToken by OverlaySessionState.hasProjectionToken.collectAsStateWithLifecycle()

    var hasOverlayPermission by remember {
        mutableStateOf(Settings.canDrawOverlays(context))
    }
    var hasNotifPermission by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
        )
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlayPermission = Settings.canDrawOverlays(context)
                hasNotifPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let(onAnalyzeScreenshot)
    }

    val openOverlaySettings = {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        )
        context.startActivity(intent)
    }

    val samplePrompts = remember {
        listOf(
            "Bro I just slept through my morning exam",
            "Kal se pakka gym start karunga bhai",
            "She said 'k' after I wrote a 3-paragraph apology"
        )
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Pop-Art Hero Banner
            item {
                HeroBannerCard(
                    englishOn = prefs.englishEnabled,
                    hindiOn = prefs.hindiDesiEnabled
                )
            }

            // 2. Floating Bubble Power Switch Card
            item {
                BubblePowerCard(
                    isRunning = isBubbleRunning,
                    hasOverlayPermission = hasOverlayPermission,
                    hasProjection = hasProjectionToken,
                    onToggle = { turnOn ->
                        if (turnOn) {
                            if (!hasOverlayPermission) {
                                openOverlaySettings()
                            } else if (!hasProjectionToken) {
                                onRequestProjectionAndStart()
                            } else {
                                OverlayBubbleService.startService(context)
                            }
                        } else {
                            OverlayBubbleService.stopService(context)
                        }
                    }
                )
            }

            // 3. Compact Quick Setup Checklist
            item {
                PopStickerCard(containerColor = MaterialTheme.colorScheme.surface) {
                    Text(
                        text = stringResource(R.string.perm_section_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    PermissionRow(
                        icon = Icons.Rounded.Layers,
                        title = stringResource(R.string.perm_overlay_title),
                        subtitle = stringResource(R.string.perm_overlay_desc),
                        granted = hasOverlayPermission,
                        tag = "perm_overlay_button",
                        onClick = openOverlaySettings
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    PermissionRow(
                        icon = Icons.Rounded.Screenshot,
                        title = stringResource(R.string.perm_capture_title),
                        subtitle = stringResource(R.string.perm_capture_desc),
                        granted = hasProjectionToken,
                        tag = "perm_capture_button",
                        onClick = onRequestProjectionAndStart
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Spacer(modifier = Modifier.height(8.dp))
                        PermissionRow(
                            icon = Icons.Rounded.NotificationsActive,
                            title = stringResource(R.string.perm_notif_title),
                            subtitle = stringResource(R.string.perm_notif_desc),
                            granted = hasNotifPermission,
                            tag = "perm_notif_button",
                            onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                        )
                    }
                }
            }

            // 4. Quick Test Studio (Zero-Permission Photo Picker + Chat Input -> Real Gemini AI)
            item {
                PopStickerCard(containerColor = MaterialTheme.colorScheme.surface) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StickerBadgePill(
                            text = "LIVE AI",
                            backgroundColor = MaterialTheme.colorScheme.secondary,
                            contentColor = Color.White
                        )
                        Text(
                            text = stringResource(R.string.quick_test_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = chatInput,
                        onValueChange = onChatInputChange,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.quick_test_hint),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        maxLines = 3,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = extras.borderColor,
                            unfocusedBorderColor = extras.borderColor.copy(alpha = 0.55f),
                            focusedContainerColor = MaterialTheme.colorScheme.background,
                            unfocusedContainerColor = MaterialTheme.colorScheme.background
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_line_input")
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(samplePrompts) { sample ->
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.tertiaryContainer)
                                    .border(1.5.dp, extras.borderColor, CircleShape)
                                    .clickable { onAnalyzeChatLine(sample) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = sample,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = InkBlack,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PopActionButton(
                            text = stringResource(R.string.action_suggest_memes),
                            icon = Icons.Rounded.AutoAwesome,
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color.White,
                            enabled = analysisState !is AnalysisUiState.Analyzing,
                            onClick = { onAnalyzeChatLine(null) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("suggest_memes_button")
                        )
                        PopActionButton(
                            text = stringResource(R.string.action_pick_screenshot),
                            icon = Icons.Rounded.PhotoLibrary,
                            containerColor = extras.badgeYellow,
                            contentColor = InkBlack,
                            enabled = analysisState !is AnalysisUiState.Analyzing,
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pick_screenshot_button")
                        )
                    }
                }
            }

            // 5. AI Results / Loading / Error Area
            item {
                AnimatedVisibility(
                    visible = analysisState !is AnalysisUiState.Idle,
                    enter = fadeIn() + expandVertically()
                ) {
                    when (val state = analysisState) {
                        AnalysisUiState.Idle -> Unit
                        AnalysisUiState.Analyzing -> {
                            PopStickerCard(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    modifier = Modifier.padding(vertical = 8.dp)
                                ) {
                                    CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.secondary,
                                        strokeWidth = 3.5.dp,
                                        modifier = Modifier.size(30.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Scanning mood & slang…",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        Text(
                                            text = "Pairing Global English & Desi memes with custom captions",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                        )
                                    }
                                }
                            }
                        }

                        is AnalysisUiState.Error -> {
                            PopStickerCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                    Text(
                                        text = "Couldn't generate stickers",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                if (state.canRetry) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    PopActionButton(
                                        text = stringResource(R.string.action_retry),
                                        icon = Icons.Rounded.Refresh,
                                        containerColor = extras.badgeYellow,
                                        contentColor = InkBlack,
                                        onClick = onRetryAnalysis,
                                        modifier = Modifier.testTag("retry_ai_button")
                                    )
                                }
                            }
                        }

                        is AnalysisUiState.Success -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                PopStickerCard(
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        StickerBadgePill(
                                            text = state.result.detectedLanguage.uppercase(),
                                            backgroundColor = MaterialTheme.colorScheme.secondary,
                                            contentColor = Color.White
                                        )
                                        Text(
                                            text = state.result.chatSummary,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = InkBlack,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }

                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    contentPadding = PaddingValues(end = 6.dp)
                                ) {
                                    items(state.result.suggestions, key = { it.id }) { sticker ->
                                        SuggestionStickerCard(
                                            sticker = sticker,
                                            defaultInsertMode = prefs.defaultInsertMode,
                                            onCopy = { onCopySuggestion(sticker) },
                                            onShare = { onShareSuggestion(sticker) },
                                            onSave = {
                                                onSaveSuggestion(sticker, state.result.chatSummary)
                                            },
                                            onEdit = {
                                                onEditSuggestion(sticker, state.result.chatSummary)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6. Recent Saved Stickers Strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (recentSaved.isNotEmpty()) "Recent Vault Stickers" else "Explore Meme Packs",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "See all →",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onNavigateToTrending() }
                            .padding(horizontal = 12.dp, vertical = 12.dp)
                            .testTag("see_all_packs_button")
                    )
                }
                if (recentSaved.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(recentSaved.take(6), key = { it.id }) { saved ->
                            Column(
                                modifier = Modifier
                                    .width(124.dp)
                                    .clickable { onOpenSavedSticker(saved) },
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                DieCutStickerPreview(
                                    drawableRes = saved.drawableRes(),
                                    imageUrl = saved.imageUrl,
                                    topCaption = saved.topCaption,
                                    bottomCaption = saved.bottomCaption,
                                    accent = saved.accent,
                                    contentDescription = saved.title,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                } else {
                    PopStickerCard(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        onClick = onNavigateToTrending
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Image,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (templateCount > 0) {
                                        "$templateCount Live Trending Meme Templates"
                                    } else {
                                        "Loading Live Trending Memes…"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Pulled live from Imgflip & Reddit Indian/Global feeds — plus import from IG, X, or YouTube",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroBannerCard(
    englishOn: Boolean,
    hindiOn: Boolean
) {
    val extras = LocalStickerExtras.current
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hero_snapmeme)
    } else null

    PopStickerCard(
        containerColor = MaterialTheme.colorScheme.surface,
        contentPadding = PaddingValues(0.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            AsyncImage(
                model = R.drawable.img_hero_snapmeme,
                contentDescription = stringResource(R.string.cd_hero_banner),
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 8.2f)
            )
            // Soft bottom band for crisp headline legibility
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(InkBlack.copy(alpha = 0.86f))
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SnapMeme",
                            style = MaterialTheme.typography.headlineLarge,
                            color = Color.White
                        )
                        Text(
                            text = stringResource(R.string.hero_tagline),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (englishOn) {
                            StickerBadgePill("EN", extras.badgeYellow)
                        }
                        if (hindiOn) {
                            StickerBadgePill("HI/DESI", extras.badgeMint)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BubblePowerCard(
    isRunning: Boolean,
    hasOverlayPermission: Boolean,
    hasProjection: Boolean,
    onToggle: (Boolean) -> Unit
) {
    val extras = LocalStickerExtras.current
    val pulse by rememberInfiniteTransition(label = "bubble_pulse").animateFloat(
        initialValue = 1f,
        targetValue = if (isRunning) 1.07f else 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "scale"
    )

    PopStickerCard(
        containerColor = if (isRunning) extras.badgeMint else MaterialTheme.colorScheme.primaryContainer
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .scale(pulse)
                    .clip(CircleShape)
                    .background(if (isRunning) MaterialTheme.colorScheme.primary else extras.badgeYellow)
                    .border(2.5.dp, extras.borderColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                val preview = if (LocalInspectionMode.current) {
                    painterResource(R.drawable.ic_snapmeme_mascot)
                } else null
                AsyncImage(
                    model = R.drawable.ic_snapmeme_mascot,
                    contentDescription = stringResource(R.string.cd_floating_bubble),
                    placeholder = preview,
                    error = preview,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isRunning) {
                        stringResource(R.string.bubble_active_title)
                    } else {
                        stringResource(R.string.bubble_inactive_title)
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = InkBlack
                )
                Text(
                    text = when {
                        isRunning -> stringResource(R.string.bubble_active_subtitle)
                        !hasOverlayPermission -> "Tap Enable below to allow the floating bubble"
                        !hasProjection -> "Tap switch to arm one-tap screenshot capture"
                        else -> stringResource(R.string.bubble_inactive_subtitle)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = InkBlack.copy(alpha = 0.8f)
                )
            }

            Switch(
                checked = isRunning,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = InkBlack,
                    checkedTrackColor = Color.White,
                    uncheckedThumbColor = InkBlack,
                    uncheckedTrackColor = MaterialTheme.colorScheme.surface
                ),
                modifier = Modifier.testTag("bubble_power_switch")
            )
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    val extras = LocalStickerExtras.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.5.dp, extras.borderColor.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
            .clickable(enabled = !granted, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (granted) Icons.Rounded.CheckCircle else icon,
            contentDescription = null,
            tint = if (granted) Color(0xFF0E9F6E) else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        StickerBadgePill(
            text = if (granted) stringResource(R.string.action_ready) else stringResource(R.string.action_grant),
            backgroundColor = if (granted) extras.badgeMint else extras.badgeYellow,
            contentColor = InkBlack
        )
    }
}

@Composable
private fun SuggestionStickerCard(
    sticker: SuggestedSticker,
    defaultInsertMode: InsertMode,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onSave: () -> Unit,
    onEdit: () -> Unit
) {
    val extras = LocalStickerExtras.current
    PopStickerCard(
        containerColor = MaterialTheme.colorScheme.surface,
        contentPadding = PaddingValues(10.dp),
        onClick = if (defaultInsertMode == InsertMode.COPY) onCopy else onShare,
        modifier = Modifier.width(196.dp)
    ) {
        DieCutStickerPreview(
            drawableRes = sticker.template.drawableRes(),
            imageUrl = sticker.template.imageUrl,
            topCaption = sticker.topCaption,
            bottomCaption = sticker.bottomCaption,
            accent = sticker.accent,
            contentDescription = "${sticker.template.title}: ${sticker.bottomCaption}",
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StickerBadgePill(
                text = sticker.languageTag,
                backgroundColor = if (sticker.languageTag == "EN") extras.badgeYellow else extras.badgeMint
            )
            Text(
                text = sticker.vibe,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = sticker.reason,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButtonAction(Icons.Rounded.ContentCopy, "Copy sticker", onCopy)
            IconButtonAction(Icons.Rounded.Share, "Share sticker", onShare)
            IconButtonAction(Icons.Rounded.Edit, "Edit caption", onEdit)
            IconButtonAction(Icons.Rounded.Bookmark, "Save sticker", onSave)
        }
    }
}

@Composable
private fun IconButtonAction(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(1.5.dp, LocalStickerExtras.current.borderColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
