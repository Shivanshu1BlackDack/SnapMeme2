package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.media.projection.MediaProjectionManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.MemeRegion
import com.example.data.model.ThemeMode
import com.example.overlay.OverlayBubbleService
import com.example.overlay.OverlaySessionState
import com.example.ui.components.HalftoneBackground
import com.example.ui.components.PopActionButton
import com.example.ui.components.PopChip
import com.example.ui.components.StickerEditorSheet
import com.example.ui.theme.InkBlack
import com.example.ui.theme.LocalStickerExtras
import com.example.ui.theme.SnapMemeTheme
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.PendingImportDraft

enum class SnapMemeTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    HOME("home", R.string.nav_home, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_home"),
    TRENDING("trending", R.string.nav_trending, Icons.Rounded.LocalFireDepartment, Icons.Outlined.LocalFireDepartment, "nav_trending"),
    SAVED("saved", R.string.nav_saved, Icons.Rounded.Bookmark, Icons.Outlined.BookmarkBorder, "nav_saved"),
    SETTINGS("settings", R.string.nav_settings, Icons.Rounded.Tune, Icons.Outlined.Tune, "nav_settings")
}

@Composable
fun SnapMemeApp(viewModel: MainViewModel) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val templates by viewModel.templates.collectAsStateWithLifecycle()
    val savedStickers by viewModel.savedStickers.collectAsStateWithLifecycle()
    val feedSyncState by viewModel.feedSyncState.collectAsStateWithLifecycle()
    val analysisState by viewModel.analysisState.collectAsStateWithLifecycle()
    val chatInput by viewModel.chatInput.collectAsStateWithLifecycle()
    val editorDraft by viewModel.editorDraft.collectAsStateWithLifecycle()
    val pendingImport by viewModel.pendingImport.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by rememberSaveable { mutableStateOf(SnapMemeTab.HOME) }

    LaunchedEffect(Unit) {
        viewModel.toastEvent.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    if (currentTab != SnapMemeTab.HOME) {
        BackHandler {
            currentTab = SnapMemeTab.HOME
        }
    }

    val projectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            OverlaySessionState.storeProjectionGrant(result.resultCode, data)
            val serviceIntent = android.content.Intent(context, OverlayBubbleService::class.java).apply {
                action = OverlayBubbleService.ACTION_START_PROJECTION
            }
            ContextCompat.startForegroundService(context, serviceIntent)
        }
    }

    val requestProjection = {
        val manager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projectionLauncher.launch(manager.createScreenCaptureIntent())
    }

    val isDark = when (prefs.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    SnapMemeTheme(darkTheme = isDark) {
        val extras = LocalStickerExtras.current

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                containerColor = Color.Transparent,
                snackbarHost = {
                    SnackbarHost(snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = InkBlack,
                            contentColor = Color.White
                        )
                    }
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            SnapMemeTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = InkBlack,
                                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                        indicatorColor = extras.badgeYellow,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                HalftoneBackground(modifier = Modifier.padding(innerPadding)) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (useRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                            ) {
                                SnapMemeTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = stringResource(tab.labelRes)
                                            )
                                        },
                                        label = { Text(stringResource(tab.labelRes)) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = InkBlack,
                                            indicatorColor = extras.badgeYellow
                                        ),
                                        modifier = Modifier.testTag(tab.tag)
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                        ) {
                            when (currentTab) {
                                SnapMemeTab.HOME -> HomeScreen(
                                    prefs = prefs,
                                    templateCount = templates.size,
                                    chatInput = chatInput,
                                    analysisState = analysisState,
                                    recentSaved = savedStickers,
                                    onChatInputChange = viewModel::updateChatInput,
                                    onAnalyzeChatLine = viewModel::analyzeChatLine,
                                    onAnalyzeScreenshot = viewModel::analyzePickedScreenshot,
                                    onRetryAnalysis = viewModel::retryLastAnalysis,
                                    onCopySuggestion = viewModel::copySuggestion,
                                    onShareSuggestion = viewModel::shareSuggestion,
                                    onSaveSuggestion = viewModel::saveSuggestion,
                                    onEditSuggestion = viewModel::openEditorForSuggestion,
                                    onOpenSavedSticker = viewModel::openEditorForSaved,
                                    onNavigateToTrending = { currentTab = SnapMemeTab.TRENDING },
                                    onRequestProjectionAndStart = requestProjection
                                )

                                SnapMemeTab.TRENDING -> TrendingScreen(
                                    templates = templates,
                                    feedSyncState = feedSyncState,
                                    onRefreshFeed = { viewModel.refreshLiveMemes(showToast = true) },
                                    onImportFromGallery = { uri -> viewModel.startImportFromUri(uri, "Imported") },
                                    onDeleteImported = viewModel::deleteImportedTemplate,
                                    onTemplateClick = viewModel::openEditorForTemplate
                                )

                                SnapMemeTab.SAVED -> SavedScreen(
                                    stickers = savedStickers,
                                    onCopy = viewModel::copySavedSticker,
                                    onShare = viewModel::shareSavedSticker,
                                    onEdit = viewModel::openEditorForSaved,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onDelete = viewModel::deleteSavedSticker,
                                    onExploreTemplates = { currentTab = SnapMemeTab.TRENDING }
                                )

                                SnapMemeTab.SETTINGS -> SettingsScreen(
                                    prefs = prefs,
                                    onEnglishChange = viewModel::setEnglishEnabled,
                                    onHindiDesiChange = viewModel::setHindiDesiEnabled,
                                    onInsertModeChange = viewModel::setDefaultInsertMode,
                                    onToneChange = viewModel::setHumorTone,
                                    onBubbleSizeChange = viewModel::setBubbleSize,
                                    onAutoHideChange = viewModel::setAutoHideOnSnap,
                                    onThemeModeChange = viewModel::setThemeMode,
                                    onHapticsChange = viewModel::setHapticsEnabled,
                                    onClearCache = viewModel::clearStickerCache
                                )
                            }
                        }
                    }
                }
            }

            editorDraft?.let { draft ->
                StickerEditorSheet(
                    draft = draft,
                    onTopChange = viewModel::updateEditorTop,
                    onBottomChange = viewModel::updateEditorBottom,
                    onAccentChange = viewModel::updateEditorAccent,
                    onRewriteAi = viewModel::rewriteEditorWithAi,
                    onSave = viewModel::saveEditorDraft,
                    onCopy = viewModel::copyEditorDraft,
                    onShare = viewModel::shareEditorDraft,
                    onDismiss = viewModel::dismissEditor
                )
            }

            pendingImport?.let { draft ->
                ImportMemeDialog(
                    draft = draft,
                    onTitleChange = viewModel::updatePendingImportTitle,
                    onRegionChange = viewModel::updatePendingImportRegion,
                    onVibeChange = viewModel::updatePendingImportVibe,
                    onConfirm = viewModel::confirmImportMeme,
                    onDismiss = viewModel::dismissImportDialog
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ImportMemeDialog(
    draft: PendingImportDraft,
    onTitleChange: (String) -> Unit,
    onRegionChange: (MemeRegion) -> Unit,
    onVibeChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalStickerExtras.current
    val vibes = remember { listOf("Sarcasm", "Roast", "Shock", "Drama", "Relatable", "Wholesome") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background,
        title = {
            Text(
                text = "Import Viral Meme",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AsyncImage(
                    model = draft.sourceUri,
                    contentDescription = "Selected meme image",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .clip(RoundedCornerShape(16.dp))
                )
                OutlinedTextField(
                    value = draft.title,
                    onValueChange = onTitleChange,
                    label = { Text("Meme name (e.g. Hera Pheri Wait, IG Reel Reaction)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("import_meme_title_input")
                )
                Text(
                    text = "Region / Language",
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MemeRegion.entries.forEach { region ->
                        PopChip(
                            label = region.label,
                            selected = draft.region == region,
                            onClick = { onRegionChange(region) },
                            selectedColor = if (region == MemeRegion.HINDI_DESI) extras.badgeMint else extras.badgeYellow
                        )
                    }
                }
                Text(
                    text = "Vibe",
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    vibes.forEach { vibe ->
                        PopChip(
                            label = vibe,
                            selected = draft.vibe == vibe,
                            onClick = { onVibeChange(vibe) },
                            selectedColor = MaterialTheme.colorScheme.secondary,
                            selectedTextColor = Color.White
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                PopActionButton(
                    text = "Add to Meme Catalog",
                    icon = Icons.Rounded.Check,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                    onClick = onConfirm,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("confirm_import_meme_button")
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
