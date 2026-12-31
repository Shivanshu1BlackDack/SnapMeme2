package com.example.overlay

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.ChatAnalysisResult
import com.example.data.model.InsertMode
import com.example.data.model.SuggestedSticker
import com.example.media.StickerRenderer

object OverlayUiFactory {

    private val INK = Color.parseColor("#141416")
    private val CREAM = Color.parseColor("#FFFBF2")
    private val DARK_BG = Color.parseColor("#14131B")
    private val DARK_CARD = Color.parseColor("#1F1D29")
    private val DARK_BORDER = Color.parseColor("#EBE6FF")
    private val DARK_MUTED = Color.parseColor("#B8B3CC")
    private val CORAL = Color.parseColor("#FF5436")
    private val INDIGO = Color.parseColor("#4D4DFF")
    private val YELLOW = Color.parseColor("#FFD426")
    private val MINT = Color.parseColor("#2CE59B")
    private val MUTED = Color.parseColor("#5A5866")

    fun dp(context: Context, value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        ).toInt()

    private fun popFont(context: Context): Typeface =
        ResourcesCompat.getFont(context, R.font.baloo_2) ?: Typeface.DEFAULT_BOLD

    private fun bodyFont(context: Context): Typeface =
        ResourcesCompat.getFont(context, R.font.plus_jakarta_sans) ?: Typeface.DEFAULT

    fun createBubbleView(context: Context, sizeDp: Int): FrameLayout {
        val sizePx = dp(context, sizeDp)
        val shadowOffset = dp(context, 3)

        val root = FrameLayout(context).apply {
            contentDescription = context.getString(R.string.cd_floating_bubble)
        }

        val shadow = View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(INK)
            }
        }
        root.addView(
            shadow,
            FrameLayout.LayoutParams(sizePx, sizePx).apply {
                leftMargin = shadowOffset
                topMargin = shadowOffset
            }
        )

        val bubbleFace = FrameLayout(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(CORAL)
                setStroke(dp(context, 3), INK)
            }
        }

        val icon = ImageView(context).apply {
            setImageResource(R.drawable.ic_snapmeme_mascot)
            scaleType = ImageView.ScaleType.CENTER_CROP
            clipToOutline = true
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL }
        }
        val inset = dp(context, 4)
        bubbleFace.addView(
            icon,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ).apply {
                setMargins(inset, inset, inset, inset)
            }
        )

        // Small live mint status dot indicating armed bubble
        val badge = View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(MINT)
                setStroke(dp(context, 2), INK)
            }
        }
        val badgeSize = dp(context, 14)
        bubbleFace.addView(
            badge,
            FrameLayout.LayoutParams(badgeSize, badgeSize).apply {
                gravity = Gravity.BOTTOM or Gravity.END
                rightMargin = dp(context, 2)
                bottomMargin = dp(context, 2)
            }
        )

        root.addView(bubbleFace, FrameLayout.LayoutParams(sizePx, sizePx))
        return root
    }

    fun createDismissZone(context: Context): FrameLayout {
        val diameter = dp(context, 64)
        return FrameLayout(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#E6141416"))
                setStroke(dp(context, 3), YELLOW)
            }
            val label = TextView(context).apply {
                text = "✕"
                setTextColor(Color.WHITE)
                textSize = 22f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
            }
            addView(
                label,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
            layoutParams = FrameLayout.LayoutParams(diameter, diameter)
        }
    }

    fun createTrayView(
        context: Context,
        state: OverlayTrayState,
        defaultInsertMode: InsertMode,
        isDark: Boolean = false,
        preRenderedBitmaps: Map<String, Bitmap> = emptyMap(),
        onClose: () -> Unit,
        onRetry: () -> Unit,
        onCopy: (SuggestedSticker) -> Unit,
        onShare: (SuggestedSticker) -> Unit,
        onSave: (SuggestedSticker) -> Unit,
        onStickerPrimaryTap: (SuggestedSticker) -> Unit
    ): View {
        val trayBg = if (isDark) DARK_BG else CREAM
        val border = if (isDark) DARK_BORDER else INK
        val fg = if (isDark) CREAM else INK
        val mutedFg = if (isDark) DARK_MUTED else MUTED

        val outer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(context, 26).toFloat()
                setColor(trayBg)
                setStroke(dp(context, 3), border)
            }
            setPadding(dp(context, 14), dp(context, 12), dp(context, 14), dp(context, 14))
            elevation = dp(context, 10).toFloat()
        }

        // Header bar
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val brandPill = TextView(context).apply {
            text = "SNAPMEME"
            typeface = popFont(context)
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(dp(context, 10), dp(context, 3), dp(context, 10), dp(context, 3))
            background = GradientDrawable().apply {
                cornerRadius = dp(context, 99).toFloat()
                setColor(CORAL)
                setStroke(dp(context, 2), INK)
            }
        }
        header.addView(brandPill)

        val statusLabel = TextView(context).apply {
            typeface = bodyFont(context)
            textSize = 12f
            setTextColor(mutedFg)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(context, 8), 0, dp(context, 8), 0)
            text = when (state) {
                OverlayTrayState.Capturing -> "Snapping screen…"
                OverlayTrayState.Analyzing -> "Reading vibe & jokes…"
                is OverlayTrayState.Ready -> state.result.detectedLanguage
                is OverlayTrayState.Error -> "Oops!"
                OverlayTrayState.Hidden -> ""
            }
        }
        header.addView(
            statusLabel,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )

        val closeBtn = TextView(context).apply {
            text = "✕"
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(fg)
            gravity = Gravity.CENTER
            minWidth = dp(context, 48)
            minHeight = dp(context, 48)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (isDark) DARK_CARD else Color.WHITE)
                setStroke(dp(context, 2), border)
            }
            contentDescription = context.getString(R.string.cd_close_sheet)
            setOnClickListener { onClose() }
        }
        header.addView(closeBtn, LinearLayout.LayoutParams(dp(context, 48), dp(context, 48)))
        outer.addView(header)

        when (state) {
            OverlayTrayState.Capturing, OverlayTrayState.Analyzing -> {
                val loadingRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(context, 8), dp(context, 20), dp(context, 8), dp(context, 16))
                }
                val spinner = ProgressBar(context)
                loadingRow.addView(spinner, LinearLayout.LayoutParams(dp(context, 28), dp(context, 28)))
                val text = TextView(context).apply {
                    text = if (state is OverlayTrayState.Capturing) {
                        "Capturing current chat frame…"
                    } else {
                        "Matching Global & Desi meme stickers…"
                    }
                    typeface = popFont(context)
                    textSize = 16f
                    setTextColor(fg)
                    setPadding(dp(context, 12), 0, 0, 0)
                }
                loadingRow.addView(text)
                outer.addView(loadingRow)
            }

            is OverlayTrayState.Error -> {
                val errText = TextView(context).apply {
                    text = state.message
                    typeface = bodyFont(context)
                    textSize = 13f
                    setTextColor(fg)
                    setPadding(dp(context, 4), dp(context, 10), dp(context, 4), dp(context, 10))
                }
                outer.addView(errText)

                if (state.canRetry) {
                    val retryBtn = TextView(context).apply {
                        text = context.getString(R.string.action_retry)
                        typeface = popFont(context)
                        textSize = 14f
                        setTextColor(INK)
                        gravity = Gravity.CENTER
                        minHeight = dp(context, 48)
                        background = GradientDrawable().apply {
                            cornerRadius = dp(context, 14).toFloat()
                            setColor(YELLOW)
                            setStroke(dp(context, 2), INK)
                        }
                        setOnClickListener { onRetry() }
                    }
                    outer.addView(
                        retryBtn,
                        LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            dp(context, 48)
                        )
                    )
                }
            }

            is OverlayTrayState.Ready -> {
                addReadyContent(
                    context = context,
                    parent = outer,
                    result = state.result,
                    defaultInsertMode = defaultInsertMode,
                    isDark = isDark,
                    preRenderedBitmaps = preRenderedBitmaps,
                    onCopy = onCopy,
                    onShare = onShare,
                    onSave = onSave,
                    onStickerPrimaryTap = onStickerPrimaryTap
                )
            }

            OverlayTrayState.Hidden -> Unit
        }

        return outer
    }

    private fun addReadyContent(
        context: Context,
        parent: LinearLayout,
        result: ChatAnalysisResult,
        defaultInsertMode: InsertMode,
        isDark: Boolean,
        preRenderedBitmaps: Map<String, Bitmap>,
        onCopy: (SuggestedSticker) -> Unit,
        onShare: (SuggestedSticker) -> Unit,
        onSave: (SuggestedSticker) -> Unit,
        onStickerPrimaryTap: (SuggestedSticker) -> Unit
    ) {
        val summaryView = TextView(context).apply {
            text = result.chatSummary
            typeface = bodyFont(context)
            textSize = 13f
            setTextColor(if (isDark) CREAM else INK)
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(context, 4), dp(context, 6), dp(context, 4), dp(context, 2))
        }
        parent.addView(summaryView)

        val tipView = TextView(context).apply {
            text = if (defaultInsertMode == InsertMode.COPY) {
                "Tap any sticker to copy it for instant paste"
            } else {
                "Tap any sticker to share straight into chat"
            }
            typeface = bodyFont(context)
            textSize = 11f
            setTextColor(if (isDark) YELLOW else INDIGO)
            setPadding(dp(context, 4), 0, dp(context, 4), dp(context, 8))
        }
        parent.addView(tipView)

        val scroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
        }
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(context, 2), dp(context, 4), dp(context, 4))
        }

        result.suggestions.forEach { sticker ->
            row.addView(
                createStickerTile(
                    context = context,
                    sticker = sticker,
                    isDark = isDark,
                    preRendered = preRenderedBitmaps[sticker.id],
                    onCopy = { onCopy(sticker) },
                    onShare = { onShare(sticker) },
                    onSave = { onSave(sticker) },
                    onPrimaryTap = { onStickerPrimaryTap(sticker) }
                ),
                LinearLayout.LayoutParams(dp(context, 166), LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    rightMargin = dp(context, 10)
                }
            )
        }

        scroll.addView(row)
        parent.addView(scroll)
    }

    private fun createStickerTile(
        context: Context,
        sticker: SuggestedSticker,
        isDark: Boolean,
        preRendered: Bitmap?,
        onCopy: () -> Unit,
        onShare: () -> Unit,
        onSave: () -> Unit,
        onPrimaryTap: () -> Unit
    ): LinearLayout {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(context, 20).toFloat()
                setColor(if (isDark) DARK_CARD else Color.WHITE)
                setStroke(dp(context, 2), if (isDark) DARK_BORDER else INK)
            }
            setPadding(dp(context, 8), dp(context, 8), dp(context, 8), dp(context, 8))
        }

        val rendered: Bitmap = preRendered ?: StickerRenderer.renderStickerBitmap(
            context = context,
            imageUrl = sticker.template.imageUrl,
            drawableName = sticker.template.drawableName,
            topCaption = sticker.topCaption,
            bottomCaption = sticker.bottomCaption,
            accent = sticker.accent
        )
        val preview = ImageView(context).apply {
            setImageBitmap(rendered)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "${sticker.template.title}: ${sticker.bottomCaption}"
            setOnClickListener { onPrimaryTap() }
        }
        card.addView(
            preview,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(context, 146)
            )
        )

        val meta = TextView(context).apply {
            text = "${sticker.languageTag} · ${sticker.vibe}"
            typeface = bodyFont(context)
            textSize = 10f
            setTextColor(if (isDark) DARK_MUTED else MUTED)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(context, 2), dp(context, 4), dp(context, 2), dp(context, 4))
        }
        card.addView(meta)

        val actionRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        val copyBtn = makeMiniPill(context, "Copy", MINT, INK, onCopy)
        val shareBtn = makeMiniPill(context, "Send", INDIGO, Color.WHITE, onShare)
        val saveBtn = makeMiniPill(context, "★", YELLOW, INK, onSave)

        actionRow.addView(copyBtn, LinearLayout.LayoutParams(0, dp(context, 48), 1f).apply {
            rightMargin = dp(context, 4)
        })
        actionRow.addView(shareBtn, LinearLayout.LayoutParams(0, dp(context, 48), 1f).apply {
            rightMargin = dp(context, 4)
        })
        actionRow.addView(saveBtn, LinearLayout.LayoutParams(dp(context, 48), dp(context, 48)))

        card.addView(actionRow)
        return card
    }

    private fun makeMiniPill(
        context: Context,
        label: String,
        bgColor: Int,
        textColor: Int,
        onClick: () -> Unit
    ): TextView = TextView(context).apply {
        text = label
        typeface = popFont(context)
        textSize = 12f
        setTextColor(textColor)
        gravity = Gravity.CENTER
        background = GradientDrawable().apply {
            cornerRadius = dp(context, 12).toFloat()
            setColor(bgColor)
            setStroke(dp(context, 2), INK)
        }
        setOnClickListener { onClick() }
    }
}
