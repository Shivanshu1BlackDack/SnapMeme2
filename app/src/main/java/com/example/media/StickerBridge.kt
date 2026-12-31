package com.example.media

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.model.StickerAccent
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

object StickerBridge {

    fun getUriForFile(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun renderAndGetUri(
        context: Context,
        imageUrl: String?,
        drawableName: String,
        topCaption: String,
        bottomCaption: String,
        accent: StickerAccent,
        fileKey: String
    ): Uri {
        val file = StickerRenderer.renderStickerToCache(
            context = context,
            imageUrl = imageUrl,
            drawableName = drawableName,
            topCaption = topCaption,
            bottomCaption = bottomCaption,
            accent = accent,
            fileKey = fileKey
        )
        return getUriForFile(context, file)
    }

    fun copyStickerToClipboard(
        context: Context,
        uri: Uri,
        label: String = "SnapMeme Sticker",
        hapticsEnabled: Boolean = true,
        showToast: Boolean = true
    ): Boolean {
        return try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newUri(context.contentResolver, label, uri)
            clipboard.setPrimaryClip(clip)
            if (hapticsEnabled) {
                triggerLightHaptic(context)
            }
            if (showToast) {
                Toast.makeText(
                    context,
                    context.getString(R.string.copied_toast),
                    Toast.LENGTH_SHORT
                ).show()
            }
            true
        } catch (e: Exception) {
            Toast.makeText(
                context,
                "Could not copy sticker: ${e.localizedMessage}",
                Toast.LENGTH_SHORT
            ).show()
            false
        }
    }

    fun shareStickerToChat(
        context: Context,
        uri: Uri,
        targetPackage: String? = null,
        hapticsEnabled: Boolean = true
    ) {
        if (hapticsEnabled) {
            triggerLightHaptic(context)
        }
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (targetPackage != null) {
                `package` = targetPackage
            }
        }
        val launchIntent = if (targetPackage != null &&
            sendIntent.resolveActivity(context.packageManager) != null
        ) {
            sendIntent
        } else {
            Intent.createChooser(sendIntent, "Send Meme Sticker")
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(launchIntent)
    }

    fun downscaleForAi(source: Bitmap, maxDimension: Int = 1024): Bitmap {
        val w = source.width
        val h = source.height
        val longest = max(w, h)
        if (longest <= maxDimension) {
            return source.copy(Bitmap.Config.ARGB_8888, false)
        }
        val ratio = maxDimension.toFloat() / longest.toFloat()
        val newW = (w * ratio).roundToInt().coerceAtLeast(1)
        val newH = (h * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, newW, newH, true)
    }

    @Suppress("DEPRECATION")
    fun triggerLightHaptic(context: Context) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                manager.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(25L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                vibrator.vibrate(25L)
            }
        } catch (_: Exception) {
            // Haptics are optional
        }
    }
}
