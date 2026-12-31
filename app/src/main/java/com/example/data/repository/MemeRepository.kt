package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.data.local.MemeDao
import com.example.data.local.MemeTemplateEntity
import com.example.data.local.SavedStickerEntity
import com.example.data.model.MemeRegion
import com.example.data.model.MemeTemplate
import com.example.data.model.SavedSticker
import com.example.data.model.SuggestedSticker
import com.example.data.remote.MemeFeedItem
import com.example.data.remote.MemeNetworkClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

private const val TAG = "MemeRepository"

class MemeRepository(private val dao: MemeDao) {

    val templates: Flow<List<MemeTemplate>> = dao.observeTemplates().map { rows ->
        rows.map { it.toDomain() }
    }

    val savedStickers: Flow<List<SavedSticker>> = dao.observeSavedStickers().map { rows ->
        rows.map { it.toDomain() }
    }

    suspend fun getTemplatesOnce(): List<MemeTemplate> =
        dao.getTemplatesOnce().map { it.toDomain() }

    /**
     * Fetches real trending meme templates from Imgflip (top 100 original internet memes)
     * plus live Indian & Global viral memes from meme-api.com (Reddit Indian & Global feeds).
     * Never returns fake/placeholder items — throws if all live feeds fail and cache is empty.
     */
    suspend fun syncLiveTrendingMemes(): Int = coroutineScope {
        dao.removeLegacyBundledTemplates()

        val existingUsage = dao.getTemplatesOnce().associate { it.id to it.usageCount }
        val collected = mutableListOf<MemeTemplateEntity>()
        val errors = mutableListOf<String>()

        val imgflipJob = async(Dispatchers.IO) {
            try {
                val res = MemeNetworkClient.imgflipApi.getMemes()
                if (res.success && res.data != null) {
                    res.data.memes
                        .filter { isSupportedImageUrl(it.url) }
                        .take(55)
                        .map { meme ->
                            val id = "imgflip_${meme.id}"
                            MemeTemplateEntity(
                                id = id,
                                title = meme.name.trim(),
                                drawableName = "",
                                imageUrl = meme.url,
                                sourceName = "Imgflip",
                                isUserImported = false,
                                postLink = "https://imgflip.com/memegenerator/${meme.id}",
                                upvotes = (100 - (res.data.memes.indexOf(meme))).coerceAtLeast(1) * 100,
                                regionCode = MemeRegion.GLOBAL_EN.code,
                                vibe = inferVibeFromTitle(meme.name),
                                tags = "${meme.name.lowercase()},viral,classic,imgflip,twitter,instagram,youtube",
                                defaultTop = "",
                                defaultBottom = meme.name.take(36),
                                description = "Original viral internet meme template: ${meme.name}",
                                usageCount = existingUsage[id] ?: 0
                            )
                        }
                } else {
                    emptyList()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Imgflip fetch failed", e)
                errors += "Imgflip: ${e.localizedMessage ?: "error"}"
                emptyList()
            }
        }

        val desiJob = async(Dispatchers.IO) {
            fetchSubreddit("indianmemetemplates", 25, MemeRegion.HINDI_DESI, existingUsage, errors)
        }

        val globalFeedJob = async(Dispatchers.IO) {
            fetchSubreddit("MemeTemplatesOfficial", 20, MemeRegion.GLOBAL_EN, existingUsage, errors)
        }

        val viralMixJob = async(Dispatchers.IO) {
            fetchSubreddit("IndianDankMemes", 10, MemeRegion.HINDI_DESI, existingUsage, errors)
        }

        collected += imgflipJob.await()
        collected += desiJob.await()
        collected += globalFeedJob.await()
        collected += viralMixJob.await()

        val unique = collected.distinctBy { it.imageUrl }
        if (unique.isNotEmpty()) {
            dao.upsertTemplates(unique)
            return@coroutineScope unique.size
        }

        val cachedCount = dao.getTemplatesOnce().size
        if (cachedCount > 0) {
            return@coroutineScope cachedCount
        }
        throw IllegalStateException(
            errors.joinToString(" · ").ifBlank { "Unable to reach live meme feeds. Check internet connection." }
        )
    }

    private suspend fun fetchSubreddit(
        subreddit: String,
        count: Int,
        region: MemeRegion,
        existingUsage: Map<String, Int>,
        errors: MutableList<String>
    ): List<MemeTemplateEntity> = try {
        val res = MemeNetworkClient.memeFeedApi.getSubredditMemes(subreddit, count)
        res.memes
            .filter { !it.nsfw && !it.spoiler && isSupportedImageUrl(it.url) }
            .map { item -> item.toEntity(region, existingUsage) }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "meme-api fetch failed for r/$subreddit", e)
        errors += "r/$subreddit: ${e.localizedMessage ?: "error"}"
        emptyList()
    }

    private fun MemeFeedItem.toEntity(
        region: MemeRegion,
        existingUsage: Map<String, Int>
    ): MemeTemplateEntity {
        val cleanTitle = title
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(48)
            .ifBlank { if (region == MemeRegion.HINDI_DESI) "Desi Viral Template" else "Viral Meme Template" }
        val id = "reddit_${subreddit}_${url.hashCode().toUInt()}"
        return MemeTemplateEntity(
            id = id,
            title = cleanTitle,
            drawableName = "",
            imageUrl = url,
            sourceName = "r/$subreddit",
            isUserImported = false,
            postLink = postLink.ifBlank { null },
            upvotes = ups,
            regionCode = region.code,
            vibe = inferVibeFromTitle(cleanTitle),
            tags = "$cleanTitle,$subreddit,${region.label},viral,trending,instagram,twitter,youtube".lowercase(),
            defaultTop = "",
            defaultBottom = "",
            description = "Trending viral meme template from r/$subreddit: $cleanTitle",
            usageCount = existingUsage[id] ?: 0
        )
    }

    suspend fun importRealMemeFromUri(
        context: Context,
        sourceUri: Uri,
        title: String,
        region: MemeRegion,
        vibe: String,
        sourceLabel: String = "Imported"
    ): MemeTemplate = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "custom_templates").apply { mkdirs() }
        val id = "user_${UUID.randomUUID().toString().take(10)}"
        val destFile = File(dir, "$id.jpg")

        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            FileOutputStream(destFile).use { output ->
                input.copyTo(output)
            }
        } ?: throw IllegalStateException("Could not open the selected meme image.")

        val cleanTitle = title.trim().ifBlank { "My Viral Meme" }
        val entity = MemeTemplateEntity(
            id = id,
            title = cleanTitle,
            drawableName = "",
            imageUrl = Uri.fromFile(destFile).toString(),
            sourceName = sourceLabel,
            isUserImported = true,
            postLink = null,
            upvotes = 99999,
            regionCode = region.code,
            vibe = vibe,
            tags = "$cleanTitle,$vibe,${region.label},imported,instagram,twitter,youtube".lowercase(),
            defaultTop = "",
            defaultBottom = "",
            description = "User-imported original viral meme: $cleanTitle",
            usageCount = 1
        )
        dao.upsertTemplate(entity)
        entity.toDomain()
    }

    suspend fun deleteImportedTemplate(template: MemeTemplate) {
        if (!template.isUserImported) return
        dao.deleteUserTemplate(template.id)
        template.imageUrl?.takeIf { it.startsWith("file://") }?.let { path ->
            runCatching { File(Uri.parse(path).path.orEmpty()).delete() }
        }
    }

    suspend fun recordTemplateUse(templateId: String) {
        dao.incrementTemplateUsage(templateId)
    }

    suspend fun saveSticker(
        suggestion: SuggestedSticker,
        chatContext: String,
        isFavorite: Boolean = true
    ): Long {
        dao.incrementTemplateUsage(suggestion.template.id)
        return dao.upsertSavedSticker(
            SavedStickerEntity(
                templateId = suggestion.template.id,
                drawableName = suggestion.template.drawableName,
                imageUrl = suggestion.template.imageUrl,
                title = suggestion.template.title,
                topCaption = suggestion.topCaption,
                bottomCaption = suggestion.bottomCaption,
                languageTag = suggestion.languageTag,
                vibe = suggestion.vibe,
                chatContext = chatContext,
                accentCode = suggestion.accent.code,
                isFavorite = isFavorite
            )
        )
    }

    suspend fun saveCustomSticker(
        template: MemeTemplate,
        topCaption: String,
        bottomCaption: String,
        accentCode: String,
        chatContext: String,
        existingId: Long = 0L,
        isFavorite: Boolean = true
    ): Long {
        dao.incrementTemplateUsage(template.id)
        return dao.upsertSavedSticker(
            SavedStickerEntity(
                id = existingId,
                templateId = template.id,
                drawableName = template.drawableName,
                imageUrl = template.imageUrl,
                title = template.title,
                topCaption = topCaption.trim(),
                bottomCaption = bottomCaption.trim(),
                languageTag = if (template.region == MemeRegion.HINDI_DESI) "HINGLISH" else "EN",
                vibe = template.vibe,
                chatContext = chatContext,
                accentCode = accentCode,
                isFavorite = isFavorite
            )
        )
    }

    suspend fun toggleFavorite(id: Long, current: Boolean) = dao.setFavorite(id, !current)
    suspend fun recordShare(id: Long) = dao.incrementShareCount(id)
    suspend fun deleteSticker(id: Long) = dao.deleteSavedSticker(id)

    private fun isSupportedImageUrl(url: String): Boolean {
        val lower = url.lowercase()
        if (!lower.startsWith("https://")) return false
        return lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
            lower.endsWith(".png") || lower.endsWith(".webp") ||
            lower.contains("i.imgflip.com/")
    }

    private fun inferVibeFromTitle(title: String): String {
        val t = title.lowercase()
        return when {
            listOf("roast", "burn", "clown", "drake", "distracted", "chad", "sigma", "uno", "slap", "destroy").any { it in t } -> "Roast"
            listOf("shock", "surprised", "pikachu", "panic", "kalm", "panik", "wait", "what", "bruh", "kya", "abba", "arre").any { it in t } -> "Shock"
            listOf("cry", "sad", "pain", "disaster", "fine", "doge", "cheems", "dukhi", "ro", "bura", "bye", "run").any { it in t } -> "Drama"
            listOf("wholesome", "happy", "hug", "love", "pyaar", "cat", "cute", "good", "dog", "win", "success").any { it in t } -> "Wholesome"
            listOf("brain", "think", "math", "change my mind", "buttons", "gru", "trade", "exam", "job", "office", "relatable").any { it in t } -> "Relatable"
            else -> "Sarcasm"
        }
    }

    private fun MemeTemplateEntity.toDomain() = MemeTemplate(
        id = id,
        title = title,
        drawableName = drawableName,
        imageUrl = imageUrl,
        sourceName = sourceName,
        isUserImported = isUserImported,
        postLink = postLink,
        upvotes = upvotes,
        region = MemeRegion.fromCode(regionCode),
        vibe = vibe,
        tags = tags,
        defaultTop = defaultTop,
        defaultBottom = defaultBottom,
        description = description,
        usageCount = usageCount
    )

    private fun SavedStickerEntity.toDomain() = SavedSticker(
        id = id,
        templateId = templateId,
        drawableName = drawableName,
        imageUrl = imageUrl,
        title = title,
        topCaption = topCaption,
        bottomCaption = bottomCaption,
        languageTag = languageTag,
        vibe = vibe,
        chatContext = chatContext,
        accentCode = accentCode,
        isFavorite = isFavorite,
        shareCount = shareCount,
        createdAt = createdAt
    )
}
