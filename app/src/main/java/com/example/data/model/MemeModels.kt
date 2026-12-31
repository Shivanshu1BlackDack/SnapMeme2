package com.example.data.model

import androidx.annotation.DrawableRes
import com.example.R

enum class MemeRegion(val code: String, val label: String, val badgeText: String) {
    GLOBAL_EN("global_en", "Global English", "EN"),
    HINDI_DESI("hindi_desi", "Hindi & Desi", "HI/DESI");

    companion object {
        fun fromCode(code: String): MemeRegion =
            entries.firstOrNull { it.code == code } ?: GLOBAL_EN
    }
}

enum class InsertMode(val code: String, val label: String, val description: String) {
    COPY("copy", "Copy to Clipboard", "One-tap copy so you can paste right from Gboard"),
    SHARE("share", "Direct Share", "Opens chat share sheet straight to WhatsApp, TG & more");

    companion object {
        fun fromCode(code: String): InsertMode =
            entries.firstOrNull { it.code == code } ?: COPY
    }
}

enum class HumorTone(val code: String, val label: String) {
    WHOLESOME("wholesome", "Wholesome"),
    BALANCED("balanced", "Balanced"),
    SPICY("spicy", "Spicy Roast");

    companion object {
        fun fromCode(code: String): HumorTone =
            entries.firstOrNull { it.code == code } ?: BALANCED
    }
}

enum class BubbleSize(val code: String, val label: String, val sizeDp: Int) {
    COMPACT("compact", "Compact", 52),
    NORMAL("normal", "Normal", 60),
    LARGE("large", "Big Pop", 68);

    companion object {
        fun fromCode(code: String): BubbleSize =
            entries.firstOrNull { it.code == code } ?: NORMAL
    }
}

enum class StickerAccent(val code: String, val label: String, val hex: Long) {
    CORAL("coral", "Coral", 0xFFFF5436),
    YELLOW("yellow", "Yellow", 0xFFFFD426),
    INDIGO("indigo", "Indigo", 0xFF4D4DFF),
    MINT("mint", "Mint", 0xFF2CE59B),
    PINK("pink", "Pink", 0xFFFF5CA8);

    companion object {
        fun fromCode(code: String): StickerAccent =
            entries.firstOrNull { it.code == code } ?: YELLOW
    }
}

enum class ThemeMode(val code: String, val label: String) {
    SYSTEM("system", "Device"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromCode(code: String): ThemeMode =
            entries.firstOrNull { it.code == code } ?: SYSTEM
    }
}

data class MemeTemplate(
    val id: String,
    val title: String,
    val drawableName: String,
    val imageUrl: String? = null,
    val sourceName: String = "Live Feed",
    val isUserImported: Boolean = false,
    val postLink: String? = null,
    val upvotes: Int = 0,
    val region: MemeRegion,
    val vibe: String,
    val tags: String,
    val defaultTop: String,
    val defaultBottom: String,
    val description: String,
    val usageCount: Int = 0
) {
    @DrawableRes
    fun drawableRes(): Int = MemeDrawableMapper.resolve(drawableName)

    fun coilModel(): Any = imageUrl?.takeIf { it.isNotBlank() } ?: drawableRes()
}

object MemeDrawableMapper {
    @DrawableRes
    fun resolve(name: String): Int = when (name) {
        "img_meme_sideeye_shiba" -> R.drawable.img_meme_sideeye_shiba
        "img_meme_tea_cat" -> R.drawable.img_meme_tea_cat
        "img_meme_shock_hamster" -> R.drawable.img_meme_shock_hamster
        "img_meme_swag_duck" -> R.drawable.img_meme_swag_duck
        "img_meme_chai_uncle" -> R.drawable.img_meme_chai_uncle
        "img_meme_forehead_bhai" -> R.drawable.img_meme_forehead_bhai
        "img_meme_kurta_swag" -> R.drawable.img_meme_kurta_swag
        "img_meme_drama_goat" -> R.drawable.img_meme_drama_goat
        "img_meme_brain_pigeon" -> R.drawable.img_meme_brain_pigeon
        "img_meme_bye_frog" -> R.drawable.img_meme_bye_frog
        "img_meme_smirk_cat" -> R.drawable.img_meme_smirk_cat
        "img_meme_faint_panda" -> R.drawable.img_meme_faint_panda
        else -> R.drawable.img_hero_snapmeme
    }
}

data class SuggestedSticker(
    val id: String,
    val template: MemeTemplate,
    val topCaption: String,
    val bottomCaption: String,
    val languageTag: String,
    val vibe: String,
    val reason: String,
    val accent: StickerAccent = StickerAccent.YELLOW
)

data class ChatAnalysisResult(
    val chatSummary: String,
    val detectedLanguage: String,
    val suggestions: List<SuggestedSticker>
)

data class SavedSticker(
    val id: Long = 0,
    val templateId: String,
    val drawableName: String,
    val imageUrl: String? = null,
    val title: String,
    val topCaption: String,
    val bottomCaption: String,
    val languageTag: String,
    val vibe: String,
    val chatContext: String,
    val accentCode: String,
    val isFavorite: Boolean,
    val shareCount: Int,
    val createdAt: Long
) {
    @DrawableRes
    fun drawableRes(): Int = MemeDrawableMapper.resolve(drawableName)

    fun coilModel(): Any = imageUrl?.takeIf { it.isNotBlank() } ?: drawableRes()

    val accent: StickerAccent get() = StickerAccent.fromCode(accentCode)
}

data class UserPreferences(
    val englishEnabled: Boolean = true,
    val hindiDesiEnabled: Boolean = true,
    val defaultInsertMode: InsertMode = InsertMode.COPY,
    val humorTone: HumorTone = HumorTone.BALANCED,
    val bubbleSize: BubbleSize = BubbleSize.NORMAL,
    val autoHideOnSnap: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val hapticsEnabled: Boolean = true
)

sealed interface AnalysisUiState {
    data object Idle : AnalysisUiState
    data object Analyzing : AnalysisUiState
    data class Success(val result: ChatAnalysisResult) : AnalysisUiState
    data class Error(val message: String, val canRetry: Boolean = true) : AnalysisUiState
}

sealed interface FeedSyncState {
    data object Idle : FeedSyncState
    data object Syncing : FeedSyncState
    data class Ready(val totalCount: Int, val liveCount: Int) : FeedSyncState
    data class Error(val message: String) : FeedSyncState
}
