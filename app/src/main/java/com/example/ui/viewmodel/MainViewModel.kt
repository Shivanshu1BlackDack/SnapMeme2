package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.MemeAiMatcher
import com.example.data.local.MemeDatabase
import com.example.data.model.AnalysisUiState
import com.example.data.model.BubbleSize
import com.example.data.model.FeedSyncState
import com.example.data.model.HumorTone
import com.example.data.model.InsertMode
import com.example.data.model.MemeRegion
import com.example.data.model.MemeTemplate
import com.example.data.model.SavedSticker
import com.example.data.model.StickerAccent
import com.example.data.model.SuggestedSticker
import com.example.data.model.ThemeMode
import com.example.data.model.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.MemeRepository
import com.example.media.StickerBridge
import com.example.media.StickerRenderer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "MainViewModel"

data class EditorDraft(
    val existingSavedId: Long = 0L,
    val template: MemeTemplate,
    val topCaption: String,
    val bottomCaption: String,
    val accent: StickerAccent,
    val chatContext: String = "",
    val isRewriting: Boolean = false,
    val rewriteError: String? = null
)

data class PendingImportDraft(
    val sourceUri: Uri,
    val sourceLabel: String = "Imported",
    val title: String = "",
    val region: MemeRegion = MemeRegion.GLOBAL_EN,
    val vibe: String = "Sarcasm"
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = MemeRepository(MemeDatabase.getInstance(application).memeDao())
    private val prefsRepo = UserPreferencesRepository(application)
    private val aiMatcher = MemeAiMatcher()

    val templates: StateFlow<List<MemeTemplate>> = repo.templates.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val savedStickers: StateFlow<List<SavedSticker>> = repo.savedStickers.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val preferences: StateFlow<UserPreferences> = prefsRepo.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserPreferences()
    )

    private val _feedSyncState = MutableStateFlow<FeedSyncState>(FeedSyncState.Idle)
    val feedSyncState: StateFlow<FeedSyncState> = _feedSyncState.asStateFlow()

    private val _analysisState = MutableStateFlow<AnalysisUiState>(AnalysisUiState.Idle)
    val analysisState: StateFlow<AnalysisUiState> = _analysisState.asStateFlow()

    private val _editorDraft = MutableStateFlow<EditorDraft?>(null)
    val editorDraft: StateFlow<EditorDraft?> = _editorDraft.asStateFlow()

    private val _pendingImport = MutableStateFlow<PendingImportDraft?>(null)
    val pendingImport: StateFlow<PendingImportDraft?> = _pendingImport.asStateFlow()

    private val _chatInput = MutableStateFlow("")
    val chatInput: StateFlow<String> = _chatInput.asStateFlow()

    private val _toastEvent = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastEvent = _toastEvent.asSharedFlow()

    private var lastRetryAction: (() -> Unit)? = null

    init {
        refreshLiveMemes(showToast = false)
    }

    fun refreshLiveMemes(showToast: Boolean = true) {
        viewModelScope.launch {
            _feedSyncState.value = FeedSyncState.Syncing
            try {
                val count = repo.syncLiveTrendingMemes()
                val all = repo.getTemplatesOnce()
                _feedSyncState.value = FeedSyncState.Ready(totalCount = all.size, liveCount = count)
                if (showToast) {
                    _toastEvent.tryEmit("Synced $count real trending memes!")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Live meme sync failed", e)
                _feedSyncState.value = FeedSyncState.Error(
                    e.localizedMessage ?: "Couldn't load live meme feeds."
                )
                if (showToast) {
                    _toastEvent.tryEmit(e.localizedMessage ?: "Failed to refresh trending memes.")
                }
            }
        }
    }

    fun startImportFromUri(uri: Uri, sourceLabel: String = "Imported") {
        _pendingImport.value = PendingImportDraft(
            sourceUri = uri,
            sourceLabel = sourceLabel
        )
    }

    fun updatePendingImportTitle(title: String) {
        _pendingImport.value = _pendingImport.value?.copy(title = title)
    }

    fun updatePendingImportRegion(region: MemeRegion) {
        _pendingImport.value = _pendingImport.value?.copy(region = region)
    }

    fun updatePendingImportVibe(vibe: String) {
        _pendingImport.value = _pendingImport.value?.copy(vibe = vibe)
    }

    fun confirmImportMeme() {
        val draft = _pendingImport.value ?: return
        viewModelScope.launch {
            try {
                val imported = repo.importRealMemeFromUri(
                    context = getApplication(),
                    sourceUri = draft.sourceUri,
                    title = draft.title,
                    region = draft.region,
                    vibe = draft.vibe,
                    sourceLabel = draft.sourceLabel
                )
                _pendingImport.value = null
                _toastEvent.tryEmit("Added \"${imported.title}\" to your meme catalog!")
                openEditorForTemplate(imported)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed importing meme image", e)
                _toastEvent.tryEmit(e.localizedMessage ?: "Could not import image.")
            }
        }
    }

    fun dismissImportDialog() {
        _pendingImport.value = null
    }

    fun deleteImportedTemplate(template: MemeTemplate) {
        viewModelScope.launch {
            repo.deleteImportedTemplate(template)
            _toastEvent.tryEmit("Removed imported meme.")
        }
    }

    fun updateChatInput(value: String) {
        _chatInput.value = value
    }

    fun analyzeChatLine(overrideText: String? = null) {
        val text = (overrideText ?: _chatInput.value).trim()
        if (text.isBlank()) {
            _toastEvent.tryEmit("Type or paste a chat line first.")
            return
        }
        _chatInput.value = text
        lastRetryAction = { analyzeChatLine(text) }

        viewModelScope.launch {
            _analysisState.value = AnalysisUiState.Analyzing
            try {
                var allTemplates = repo.getTemplatesOnce()
                if (allTemplates.isEmpty()) {
                    repo.syncLiveTrendingMemes()
                    allTemplates = repo.getTemplatesOnce()
                }
                if (allTemplates.isEmpty()) {
                    _analysisState.value = AnalysisUiState.Error(
                        "No trending memes loaded yet. Tap Refresh in Trending or check your connection."
                    )
                    return@launch
                }
                val result = aiMatcher.analyzeChatText(text, allTemplates, preferences.value)
                _analysisState.value = AnalysisUiState.Success(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat text analysis failed", e)
                _analysisState.value = AnalysisUiState.Error(
                    message = e.localizedMessage ?: "AI analysis failed. Check your connection.",
                    canRetry = true
                )
            }
        }
    }

    fun analyzePickedScreenshot(uri: Uri) {
        lastRetryAction = { analyzePickedScreenshot(uri) }
        viewModelScope.launch {
            _analysisState.value = AnalysisUiState.Analyzing
            try {
                val bitmap = withContext(Dispatchers.IO) { decodeBitmap(uri) }
                if (bitmap == null) {
                    _analysisState.value = AnalysisUiState.Error("Couldn't read that screenshot image.")
                    return@launch
                }
                val scaled = withContext(Dispatchers.Default) {
                    StickerBridge.downscaleForAi(bitmap, maxDimension = 1024)
                }
                bitmap.recycle()
                var allTemplates = repo.getTemplatesOnce()
                if (allTemplates.isEmpty()) {
                    repo.syncLiveTrendingMemes()
                    allTemplates = repo.getTemplatesOnce()
                }
                val result = aiMatcher.analyzeScreenshot(scaled, allTemplates, preferences.value)
                scaled.recycle()
                _analysisState.value = AnalysisUiState.Success(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Screenshot analysis failed", e)
                _analysisState.value = AnalysisUiState.Error(
                    message = e.localizedMessage ?: "AI screenshot analysis failed.",
                    canRetry = true
                )
            }
        }
    }

    fun retryLastAnalysis() {
        lastRetryAction?.invoke()
    }

    fun copySuggestion(sticker: SuggestedSticker) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val uri = withContext(Dispatchers.IO) {
                StickerBridge.renderAndGetUri(
                    context = ctx,
                    imageUrl = sticker.template.imageUrl,
                    drawableName = sticker.template.drawableName,
                    topCaption = sticker.topCaption,
                    bottomCaption = sticker.bottomCaption,
                    accent = sticker.accent,
                    fileKey = sticker.id
                )
            }
            StickerBridge.copyStickerToClipboard(
                context = ctx,
                uri = uri,
                label = sticker.template.title,
                hapticsEnabled = preferences.value.hapticsEnabled,
                showToast = false
            )
            repo.recordTemplateUse(sticker.template.id)
            _toastEvent.tryEmit("Sticker copied! Tap paste in your chat.")
        }
    }

    fun shareSuggestion(sticker: SuggestedSticker, targetPackage: String? = null) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val uri = withContext(Dispatchers.IO) {
                StickerBridge.renderAndGetUri(
                    context = ctx,
                    imageUrl = sticker.template.imageUrl,
                    drawableName = sticker.template.drawableName,
                    topCaption = sticker.topCaption,
                    bottomCaption = sticker.bottomCaption,
                    accent = sticker.accent,
                    fileKey = sticker.id
                )
            }
            repo.recordTemplateUse(sticker.template.id)
            StickerBridge.shareStickerToChat(
                context = ctx,
                uri = uri,
                targetPackage = targetPackage,
                hapticsEnabled = preferences.value.hapticsEnabled
            )
        }
    }

    fun saveSuggestion(sticker: SuggestedSticker, chatContext: String) {
        viewModelScope.launch {
            repo.saveSticker(sticker, chatContext = chatContext, isFavorite = true)
            _toastEvent.tryEmit("Saved to Vault!")
        }
    }

    fun copySavedSticker(sticker: SavedSticker) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val uri = withContext(Dispatchers.IO) {
                StickerBridge.renderAndGetUri(
                    context = ctx,
                    imageUrl = sticker.imageUrl,
                    drawableName = sticker.drawableName,
                    topCaption = sticker.topCaption,
                    bottomCaption = sticker.bottomCaption,
                    accent = sticker.accent,
                    fileKey = "saved_${sticker.id}"
                )
            }
            StickerBridge.copyStickerToClipboard(
                context = ctx,
                uri = uri,
                label = sticker.title,
                hapticsEnabled = preferences.value.hapticsEnabled,
                showToast = false
            )
            repo.recordShare(sticker.id)
            _toastEvent.tryEmit("Sticker copied! Tap paste in your chat.")
        }
    }

    fun shareSavedSticker(sticker: SavedSticker) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val uri = withContext(Dispatchers.IO) {
                StickerBridge.renderAndGetUri(
                    context = ctx,
                    imageUrl = sticker.imageUrl,
                    drawableName = sticker.drawableName,
                    topCaption = sticker.topCaption,
                    bottomCaption = sticker.bottomCaption,
                    accent = sticker.accent,
                    fileKey = "saved_${sticker.id}"
                )
            }
            repo.recordShare(sticker.id)
            StickerBridge.shareStickerToChat(
                context = ctx,
                uri = uri,
                hapticsEnabled = preferences.value.hapticsEnabled
            )
        }
    }

    fun toggleFavorite(sticker: SavedSticker) {
        viewModelScope.launch {
            repo.toggleFavorite(sticker.id, sticker.isFavorite)
        }
    }

    fun deleteSavedSticker(sticker: SavedSticker) {
        viewModelScope.launch {
            repo.deleteSticker(sticker.id)
            _toastEvent.tryEmit("Removed from Vault.")
        }
    }

    fun openEditorForTemplate(template: MemeTemplate) {
        val defaultAccent = if (template.region == MemeRegion.HINDI_DESI) {
            StickerAccent.CORAL
        } else {
            StickerAccent.YELLOW
        }
        _editorDraft.value = EditorDraft(
            template = template,
            topCaption = template.defaultTop,
            bottomCaption = template.defaultBottom,
            accent = defaultAccent
        )
    }

    fun openEditorForSuggestion(suggestion: SuggestedSticker, chatContext: String) {
        _editorDraft.value = EditorDraft(
            template = suggestion.template,
            topCaption = suggestion.topCaption,
            bottomCaption = suggestion.bottomCaption,
            accent = suggestion.accent,
            chatContext = chatContext
        )
    }

    fun openEditorForSaved(saved: SavedSticker) {
        val fallbackTemplate = MemeTemplate(
            id = saved.templateId,
            title = saved.title,
            drawableName = saved.drawableName,
            imageUrl = saved.imageUrl,
            region = if (saved.languageTag == "EN") MemeRegion.GLOBAL_EN else MemeRegion.HINDI_DESI,
            vibe = saved.vibe,
            tags = "",
            defaultTop = saved.topCaption,
            defaultBottom = saved.bottomCaption,
            description = saved.title
        )
        val template = templates.value.firstOrNull { it.id == saved.templateId } ?: fallbackTemplate
        _editorDraft.value = EditorDraft(
            existingSavedId = saved.id,
            template = template,
            topCaption = saved.topCaption,
            bottomCaption = saved.bottomCaption,
            accent = saved.accent,
            chatContext = saved.chatContext
        )
    }

    fun updateEditorTop(text: String) {
        _editorDraft.value = _editorDraft.value?.copy(topCaption = text)
    }

    fun updateEditorBottom(text: String) {
        _editorDraft.value = _editorDraft.value?.copy(bottomCaption = text)
    }

    fun updateEditorAccent(accent: StickerAccent) {
        _editorDraft.value = _editorDraft.value?.copy(accent = accent)
    }

    fun rewriteEditorWithAi() {
        val draft = _editorDraft.value ?: return
        viewModelScope.launch {
            _editorDraft.value = draft.copy(isRewriting = true, rewriteError = null)
            try {
                val (top, bottom) = aiMatcher.rewriteCaption(
                    template = draft.template,
                    currentBottom = draft.bottomCaption,
                    contextHint = draft.chatContext,
                    prefs = preferences.value
                )
                _editorDraft.value = _editorDraft.value?.copy(
                    topCaption = top,
                    bottomCaption = bottom,
                    isRewriting = false,
                    rewriteError = null
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI caption rewrite failed", e)
                _editorDraft.value = _editorDraft.value?.copy(
                    isRewriting = false,
                    rewriteError = e.localizedMessage ?: "Couldn't rewrite caption."
                )
            }
        }
    }

    fun saveEditorDraft() {
        val draft = _editorDraft.value ?: return
        viewModelScope.launch {
            repo.saveCustomSticker(
                template = draft.template,
                topCaption = draft.topCaption,
                bottomCaption = draft.bottomCaption,
                accentCode = draft.accent.code,
                chatContext = draft.chatContext,
                existingId = draft.existingSavedId,
                isFavorite = true
            )
            _toastEvent.tryEmit("Sticker saved to Vault!")
            _editorDraft.value = null
        }
    }

    fun copyEditorDraft() {
        val draft = _editorDraft.value ?: return
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val uri = withContext(Dispatchers.IO) {
                StickerBridge.renderAndGetUri(
                    context = ctx,
                    imageUrl = draft.template.imageUrl,
                    drawableName = draft.template.drawableName,
                    topCaption = draft.topCaption,
                    bottomCaption = draft.bottomCaption,
                    accent = draft.accent,
                    fileKey = "draft_${draft.template.id}_${System.currentTimeMillis()}"
                )
            }
            StickerBridge.copyStickerToClipboard(
                context = ctx,
                uri = uri,
                label = draft.template.title,
                hapticsEnabled = preferences.value.hapticsEnabled,
                showToast = false
            )
            repo.recordTemplateUse(draft.template.id)
            _toastEvent.tryEmit("Sticker copied! Tap paste in your chat.")
        }
    }

    fun shareEditorDraft() {
        val draft = _editorDraft.value ?: return
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val uri = withContext(Dispatchers.IO) {
                StickerBridge.renderAndGetUri(
                    context = ctx,
                    imageUrl = draft.template.imageUrl,
                    drawableName = draft.template.drawableName,
                    topCaption = draft.topCaption,
                    bottomCaption = draft.bottomCaption,
                    accent = draft.accent,
                    fileKey = "draft_${draft.template.id}_${System.currentTimeMillis()}"
                )
            }
            repo.recordTemplateUse(draft.template.id)
            StickerBridge.shareStickerToChat(
                context = ctx,
                uri = uri,
                hapticsEnabled = preferences.value.hapticsEnabled
            )
        }
    }

    fun dismissEditor() {
        _editorDraft.value = null
    }

    // Preferences actions
    fun setEnglishEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepo.setEnglishEnabled(enabled) }
    fun setHindiDesiEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepo.setHindiDesiEnabled(enabled) }
    fun setDefaultInsertMode(mode: InsertMode) = viewModelScope.launch { prefsRepo.setDefaultInsertMode(mode) }
    fun setHumorTone(tone: HumorTone) = viewModelScope.launch { prefsRepo.setHumorTone(tone) }
    fun setBubbleSize(size: BubbleSize) = viewModelScope.launch { prefsRepo.setBubbleSize(size) }
    fun setAutoHideOnSnap(enabled: Boolean) = viewModelScope.launch { prefsRepo.setAutoHideOnSnap(enabled) }
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    fun setHapticsEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepo.setHapticsEnabled(enabled) }

    fun clearStickerCache() {
        viewModelScope.launch {
            val removed = withContext(Dispatchers.IO) {
                StickerRenderer.clearCache(getApplication())
            }
            _toastEvent.tryEmit(
                if (removed > 0) "Cleared $removed cached sticker/template files." else "Cache is already clean!"
            )
        }
    }

    private fun decodeBitmap(uri: Uri): Bitmap? {
        val ctx = getApplication<Application>()
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(ctx.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } else {
                @Suppress("DEPRECATION")
                MediaStore.Images.Media.getBitmap(ctx.contentResolver, uri)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed decoding picked screenshot", e)
            null
        }
    }
}
