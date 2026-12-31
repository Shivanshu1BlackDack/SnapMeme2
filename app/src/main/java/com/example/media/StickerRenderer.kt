package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.MemeDrawableMapper
import com.example.data.model.StickerAccent
import com.example.data.remote.MemeNetworkClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

object StickerRenderer {
    private const val CANVAS_SIZE = 512

    fun renderStickerToCache(
        context: Context,
        imageUrl: String?,
        drawableName: String,
        topCaption: String,
        bottomCaption: String,
        accent: StickerAccent,
        fileKey: String
    ): File {
        val bitmap = renderStickerBitmap(
            context = context,
            imageUrl = imageUrl,
            drawableName = drawableName,
            topCaption = topCaption,
            bottomCaption = bottomCaption,
            accent = accent
        )
        val dir = File(context.cacheDir, "stickers").apply { mkdirs() }
        val safeKey = fileKey.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(48)
        val outFile = File(dir, "sticker_${safeKey}.png")
        FileOutputStream(outFile).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, stream)
        }
        bitmap.recycle()
        return outFile
    }

    fun renderStickerBitmap(
        context: Context,
        imageUrl: String?,
        drawableName: String,
        topCaption: String,
        bottomCaption: String,
        accent: StickerAccent
    ): Bitmap {
        val output = Bitmap.createBitmap(CANVAS_SIZE, CANVAS_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val inkColor = Color.parseColor("#141416")
        val accentColor = accent.hex.toInt()
        val font = ResourcesCompat.getFont(context, R.font.baloo_2) ?: Typeface.DEFAULT_BOLD

        // 1. Offset hard pop shadow card
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            style = Paint.Style.FILL
        }
        val shadowRect = RectF(28f, 28f, CANVAS_SIZE - 14f, CANVAS_SIZE - 14f)
        canvas.drawRoundRect(shadowRect, 48f, 48f, shadowPaint)

        // 2. White die-cut vinyl sticker body
        val cardRect = RectF(16f, 16f, CANVAS_SIZE - 26f, CANVAS_SIZE - 26f)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(cardRect, 44f, 44f, cardPaint)

        // 3. Draw real meme image (remote HTTPS cached, local file:// import, or fallback drawable)
        val art = loadTemplateBitmap(context, imageUrl, drawableName)
        if (art != null) {
            val hasTop = topCaption.isNotBlank()
            val hasBottom = bottomCaption.isNotBlank()
            val artTop = if (hasTop) 90f else 32f
            val artBottom = if (hasBottom) 368f else 468f
            val availableH = artBottom - artTop
            val availableW = cardRect.width() - 36f
            val scale = minOf(availableW / art.width, availableH / art.height)
            val dw = art.width * scale
            val dh = art.height * scale
            val left = cardRect.centerX() - dw / 2f
            val top = artTop + (availableH - dh) / 2f
            val dst = RectF(left, top, left + dw, top + dh)
            canvas.drawBitmap(art, Rect(0, 0, art.width, art.height), dst, Paint(Paint.FILTER_BITMAP_FLAG))
            art.recycle()
        }

        // 4. Optional top ribbon pill
        if (topCaption.isNotBlank()) {
            drawCaptionStrip(
                canvas = canvas,
                text = topCaption.uppercase(),
                font = font,
                rect = RectF(cardRect.left + 20f, cardRect.top + 16f, cardRect.right - 20f, cardRect.top + 82f),
                bgColor = Color.parseColor("#141416"),
                textColor = Color.WHITE,
                strokeColor = accentColor,
                baseSize = 28f
            )
        }

        // 5. Optional bottom caption banner
        if (bottomCaption.isNotBlank()) {
            val bottomBg = accentColor
            val isLightBg = accent == StickerAccent.YELLOW || accent == StickerAccent.MINT
            val bottomTextColor = if (isLightBg) inkColor else Color.WHITE
            drawCaptionStrip(
                canvas = canvas,
                text = bottomCaption,
                font = font,
                rect = RectF(cardRect.left + 16f, cardRect.bottom - 114f, cardRect.right - 16f, cardRect.bottom - 16f),
                bgColor = bottomBg,
                textColor = bottomTextColor,
                strokeColor = inkColor,
                baseSize = 34f
            )
        }

        // 6. Thick outer ink border for die-cut comic pop finish
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            style = Paint.Style.STROKE
            strokeWidth = 10f
        }
        canvas.drawRoundRect(cardRect, 44f, 44f, borderPaint)

        return output
    }

    private fun loadTemplateBitmap(
        context: Context,
        imageUrl: String?,
        drawableName: String
    ): Bitmap? {
        if (!imageUrl.isNullOrBlank()) {
            if (imageUrl.startsWith("file://")) {
                val path = Uri.parse(imageUrl).path
                if (!path.isNullOrBlank() && File(path).exists()) {
                    return decodeSampledFile(File(path))
                }
            } else if (imageUrl.startsWith("https://") || imageUrl.startsWith("http://")) {
                val cached = fetchAndCacheRemoteImage(context, imageUrl)
                if (cached != null) {
                    return decodeSampledFile(cached)
                }
            }
        }
        if (drawableName.isNotBlank()) {
            val resId = MemeDrawableMapper.resolve(drawableName)
            return BitmapFactory.decodeResource(context.resources, resId)
        }
        return null
    }

    private fun fetchAndCacheRemoteImage(context: Context, url: String): File? {
        val cacheDir = File(context.cacheDir, "template_cache").apply { mkdirs() }
        val file = File(cacheDir, "tpl_${url.hashCode().toUInt()}.img")
        if (file.exists() && file.length() > 0L) {
            return file
        }
        return try {
            val request = Request.Builder().url(url).build()
            MemeNetworkClient.okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val bytes = response.body?.bytes() ?: return null
                FileOutputStream(file).use { it.write(bytes) }
                file
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeSampledFile(file: File, maxDim: Int = 640): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sampleSize = 1
        while (bounds.outWidth / sampleSize > maxDim || bounds.outHeight / sampleSize > maxDim) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return BitmapFactory.decodeFile(file.absolutePath, opts)
    }

    private fun drawCaptionStrip(
        canvas: Canvas,
        text: String,
        font: Typeface,
        rect: RectF,
        bgColor: Int,
        textColor: Int,
        strokeColor: Int,
        baseSize: Float
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bgColor
            style = Paint.Style.FILL
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = strokeColor
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        canvas.drawRoundRect(rect, 22f, 22f, bgPaint)
        canvas.drawRoundRect(rect, 22f, 22f, strokePaint)

        val innerWidth = max(40, (rect.width() - 28f).toInt())
        var textSize = baseSize
        var layout: StaticLayout
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(font, Typeface.BOLD)
            color = textColor
            this.textSize = textSize
        }

        while (true) {
            layout = StaticLayout.Builder.obtain(text, 0, text.length, textPaint, innerWidth)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setIncludePad(false)
                .setMaxLines(2)
                .build()
            if (layout.height <= rect.height() - 12f || textSize <= 18f) {
                break
            }
            textSize -= 2f
            textPaint.textSize = textSize
        }

        canvas.save()
        val dy = rect.centerY() - layout.height / 2f
        val dx = rect.centerX() - innerWidth / 2f
        canvas.translate(dx, dy)
        layout.draw(canvas)
        canvas.restore()
    }

    fun clearCache(context: Context): Int {
        var count = 0
        listOf("stickers", "template_cache").forEach { folder ->
            val dir = File(context.cacheDir, folder)
            if (dir.exists()) {
                dir.listFiles()?.forEach {
                    if (it.delete()) count++
                }
            }
        }
        return count
    }
}
