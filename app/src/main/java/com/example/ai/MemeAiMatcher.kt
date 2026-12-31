package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.ChatAnalysisResult
import com.example.data.model.HumorTone
import com.example.data.model.MemeRegion
import com.example.data.model.MemeTemplate
import com.example.data.model.StickerAccent
import com.example.data.model.SuggestedSticker
import com.example.data.model.UserPreferences
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID

private const val TAG = "MemeAiMatcher"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class MemeAiMatcher {

    private val suggestionSchema = Schema.obj(
        properties = mapOf(
            "chatSummary" to Schema.string(
                description = "One short punchy line summarizing what is happening in the chat (max 10 words)."
            ),
            "detectedLanguage" to Schema.string(
                description = "Detected chat language: English, Hindi, or Hinglish."
            ),
            "suggestions" to Schema.array(
                description = "4 to 5 ranked meme sticker suggestions tailored to the conversation.",
                items = Schema.obj(
                    properties = mapOf(
                        "templateId" to Schema.string(
                            description = "Exact ID from the provided template catalog."
                        ),
                        "topCaption" to Schema.string(
                            description = "Short punchy top caption (0 to 4 words, optional empty string)."
                        ),
                        "bottomCaption" to Schema.string(
                            description = "Hilarious, relatable meme reply line (2 to 7 words) matching the requested language style."
                        ),
                        "languageTag" to Schema.enumeration(
                            values = listOf("EN", "HI", "HINGLISH"),
                            description = "Language used for this sticker caption."
                        ),
                        "vibe" to Schema.string(
                            description = "One word vibe such as Sarcasm, Roast, Shock, Drama, Wholesome, Relatable."
                        ),
                        "reason" to Schema.string(
                            description = "3 to 6 word reason why this meme fits the chat."
                        ),
                        "accent" to Schema.enumeration(
                            values = listOf("coral", "yellow", "indigo", "mint", "pink"),
                            description = "Sticker banner color accent."
                        )
                    ),
                    optionalProperties = listOf("topCaption")
                )
            )
        )
    )

    private val rewriteSchema = Schema.obj(
        properties = mapOf(
            "topCaption" to Schema.string(description = "Short punchy top line (0 to 4 words)."),
            "bottomCaption" to Schema.string(description = "Fresh hilarious bottom punchline (2 to 7 words).")
        )
    )

    private fun createMatcherModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = suggestionSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private fun createRewriteModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = rewriteSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryMatcherModel by lazy {
        createMatcherModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackMatcherModel by lazy {
        createMatcherModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val primaryRewriteModel by lazy {
        createRewriteModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackRewriteModel by lazy {
        createRewriteModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun analyzeScreenshot(
        bitmap: Bitmap,
        templates: List<MemeTemplate>,
        prefs: UserPreferences
    ): ChatAnalysisResult {
        val allowedTemplates = filterTemplatesByPrefs(templates, prefs)
        val promptText = buildPromptInstructions(
            sourceDescription = "Inspect this chat screenshot carefully. Read the latest messages, who is reacting to whom, tone, emojis, slang, and language (English, Hindi, or Hinglish).",
            templates = allowedTemplates,
            prefs = prefs
        )
        val multimodalPrompt = content {
            image(bitmap)
            text(promptText)
        }
        return executeMatch(multimodalPrompt, allowedTemplates)
    }

    suspend fun analyzeChatText(
        chatText: String,
        templates: List<MemeTemplate>,
        prefs: UserPreferences
    ): ChatAnalysisResult {
        val allowedTemplates = filterTemplatesByPrefs(templates, prefs)
        val promptText = buildPromptInstructions(
            sourceDescription = "Read this chat message/conversation:\n\"\"\"$chatText\"\"\"",
            templates = allowedTemplates,
            prefs = prefs
        )
        val textPrompt = content {
            text(promptText)
        }
        return executeMatch(textPrompt, allowedTemplates)
    }

    suspend fun rewriteCaption(
        template: MemeTemplate,
        currentBottom: String,
        contextHint: String,
        prefs: UserPreferences
    ): Pair<String, String> {
        val languageInstruction = when {
            prefs.hindiDesiEnabled && prefs.englishEnabled ->
                "If this template is desi, feel free to write Hinglish or punchy Hindi/English; otherwise crisp meme English."
            prefs.hindiDesiEnabled -> "Write in witty Hinglish or crisp Hindi."
            else -> "Write in crisp internet-meme English."
        }
        val toneInstruction = when (prefs.humorTone) {
            HumorTone.WHOLESOME -> "Keep it warm, playful, and wholesome."
            HumorTone.BALANCED -> "Keep it witty, relatable, and fun."
            HumorTone.SPICY -> "Make it boldly sarcastic and roast-ready without hate or slurs."
        }
        val prompt = """
            You are a meme caption writer for a pop-art sticker app.
            Template: ${template.title} (${template.description})
            Current bottom caption: "$currentBottom"
            Chat context hint: "${contextHint.ifBlank { "everyday friend group chat" }}"
            $languageInstruction
            $toneInstruction
            Return ONE fresh, funnier, shorter replacement sticker caption (max 4 words top, max 7 words bottom).
        """.trimIndent()

        val jsonText = runWithFallback(primaryRewriteModel, fallbackRewriteModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonText.isBlank()) {
            throw IllegalStateException("AI returned an empty caption response.")
        }
        val json = JSONObject(jsonText)
        val top = json.optString("topCaption").trim()
        val bottom = json.optString("bottomCaption").trim()
        if (bottom.isBlank()) {
            throw IllegalStateException("AI returned an invalid caption.")
        }
        return top to bottom
    }

    private suspend fun executeMatch(
        prompt: com.google.firebase.ai.type.Content,
        allowedTemplates: List<MemeTemplate>
    ): ChatAnalysisResult {
        val rawJson = runWithFallback(primaryMatcherModel, fallbackMatcherModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (rawJson.isBlank()) {
            throw IllegalStateException("AI returned an empty response. Please try again.")
        }
        return parseAnalysisResult(rawJson, allowedTemplates)
    }

    private fun parseAnalysisResult(
        rawJson: String,
        templates: List<MemeTemplate>
    ): ChatAnalysisResult {
        val json = JSONObject(rawJson)
        val summary = json.optString("chatSummary").ifBlank { "Ready with meme reactions" }
        val detectedLang = json.optString("detectedLanguage").ifBlank { "English" }
        val array = json.optJSONArray("suggestions")
            ?: throw IllegalStateException("AI response did not include suggestions.")

        val byId = templates.associateBy { it.id }
        val parsed = mutableListOf<SuggestedSticker>()

        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val templateId = item.optString("templateId")
            val template = byId[templateId] ?: templates.getOrNull(i % templates.size) ?: continue
            val top = item.optString("topCaption").trim()
            val bottom = item.optString("bottomCaption").trim().ifBlank { template.defaultBottom }
            val langTag = item.optString("languageTag").ifBlank {
                if (template.region == MemeRegion.HINDI_DESI) "HINGLISH" else "EN"
            }
            val vibe = item.optString("vibe").ifBlank { template.vibe }
            val reason = item.optString("reason").ifBlank { "Fits the vibe" }
            val accent = StickerAccent.fromCode(item.optString("accent", "yellow"))

            parsed.add(
                SuggestedSticker(
                    id = "${template.id}_${UUID.randomUUID().toString().take(8)}",
                    template = template,
                    topCaption = top,
                    bottomCaption = bottom,
                    languageTag = langTag,
                    vibe = vibe,
                    reason = reason,
                    accent = accent
                )
            )
        }

        if (parsed.isEmpty()) {
            throw IllegalStateException("No matching stickers returned. Try again.")
        }

        return ChatAnalysisResult(
            chatSummary = summary,
            detectedLanguage = detectedLang,
            suggestions = parsed.distinctBy { "${it.template.id}:${it.bottomCaption}" }.take(5)
        )
    }

    private fun filterTemplatesByPrefs(
        templates: List<MemeTemplate>,
        prefs: UserPreferences
    ): List<MemeTemplate> {
        val filtered = templates.filter {
            (prefs.englishEnabled && it.region == MemeRegion.GLOBAL_EN) ||
                (prefs.hindiDesiEnabled && it.region == MemeRegion.HINDI_DESI)
        }.ifEmpty { templates }

        val imported = filtered.filter { it.isUserImported }
        val desi = filtered.filter { !it.isUserImported && it.region == MemeRegion.HINDI_DESI }.take(20)
        val global = filtered.filter { !it.isUserImported && it.region == MemeRegion.GLOBAL_EN }.take(20)
        return (imported + desi + global).distinctBy { it.id }.take(45)
    }

    private fun buildPromptInstructions(
        sourceDescription: String,
        templates: List<MemeTemplate>,
        prefs: UserPreferences
    ): String {
        val catalogLines = templates.joinToString("\n") { t ->
            "- id=\"${t.id}\" | source=${t.sourceName} | region=${t.region.label} | name=\"${t.title}\" | vibe=${t.vibe}"
        }
        val languageMix = when {
            prefs.englishEnabled && prefs.hindiDesiEnabled ->
                "Mix BOTH Global English internet meme captions (EN) AND authentic Hindi/Desi Hinglish punchlines (HINGLISH or crisp Devanagari HI) across the 4-5 suggestions, prioritizing the chat's detected language."
            prefs.hindiDesiEnabled ->
                "Use ONLY authentic Hindi & Desi memes (Hinglish and crisp Devanagari HI punchlines)."
            else ->
                "Use ONLY crisp Global English internet meme slang (EN)."
        }
        val toneRule = when (prefs.humorTone) {
            HumorTone.WHOLESOME -> "Tone: warm, supportive, hilarious and wholesome."
            HumorTone.BALANCED -> "Tone: sharp, witty, relatable group-chat humor."
            HumorTone.SPICY -> "Tone: playful sarcastic roasts and dramatic burns (never hateful, slurs, or abusive)."
        }
        return """
            You are SnapMeme, a witty meme sticker matchmaker for chat screenshots.
            $sourceDescription

            Select 4 to 5 DISTINCT templates from the catalog below and write fresh, punchy reaction sticker captions replying directly to the chat.
            $languageMix
            $toneRule

            Rules:
            - Only use exact templateId values from the catalog.
            - Keep captions ultra-short and readable on a square 512px sticker (topCaption: 0-4 words, bottomCaption: 2-7 words).
            - Never repeat the exact chat text verbatim; write a hilarious *reaction*.
            - Vary the accent colors across coral, yellow, indigo, mint, pink.

            Catalog:
            $catalogLines
        """.trimIndent()
    }
}
