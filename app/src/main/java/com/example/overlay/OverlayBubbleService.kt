package com.example.overlay

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.util.Log
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.ai.MemeAiMatcher
import com.example.data.local.MemeDatabase
import com.example.data.model.InsertMode
import com.example.data.model.SuggestedSticker
import com.example.data.model.ThemeMode
import com.example.data.model.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.MemeRepository
import com.example.media.StickerBridge
import com.example.media.StickerRenderer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.hypot

private const val TAG = "OverlayBubbleService"
private const val CHANNEL_ID = "snapmeme_bubble_channel"
private const val NOTIF_ID = 4201

class OverlayBubbleService : Service() {

    companion object {
        const val ACTION_START_PROJECTION = "com.example.snapmeme.START_PROJECTION"
        const val ACTION_START_PROJECTION_AND_SNAP = "com.example.snapmeme.START_PROJECTION_AND_SNAP"
        const val ACTION_STOP = "com.example.snapmeme.STOP_BUBBLE"
        const val ACTION_SNAP_NOW = "com.example.snapmeme.SNAP_NOW"

        fun startService(context: Context) {
            val intent = Intent(context, OverlayBubbleService::class.java).apply {
                action = ACTION_START_PROJECTION
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopService(context: Context) {
            val intent = Intent(context, OverlayBubbleService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var windowManager: WindowManager
    private lateinit var prefsRepo: UserPreferencesRepository
    private lateinit var memeRepo: MemeRepository
    private val aiMatcher = MemeAiMatcher()

    private var currentPrefs = UserPreferences()

    private var bubbleView: View? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var dismissView: View? = null
    private var dismissParams: WindowManager.LayoutParams? = null
    private var trayView: View? = null
    private var trayParams: WindowManager.LayoutParams? = null

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var screenWidth = 1080
    private var screenHeight = 1920
    private var screenDensity = DisplayMetrics.DENSITY_HIGH

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        prefsRepo = UserPreferencesRepository(this)
        memeRepo = MemeRepository(MemeDatabase.getInstance(this).memeDao())

        updateScreenMetrics()
        createNotificationChannel()
        promoteToForeground(includeMediaProjection = OverlaySessionState.pendingProjectionData != null)

        serviceScope.launch {
            if (memeRepo.getTemplatesOnce().isEmpty()) {
                runCatching { memeRepo.syncLiveTrendingMemes() }
            }
            prefsRepo.preferencesFlow.collect { prefs ->
                val sizeChanged = prefs.bubbleSize != currentPrefs.bubbleSize
                currentPrefs = prefs
                if (sizeChanged && bubbleView != null) {
                    removeBubbleView()
                    showBubble()
                }
            }
        }

        OverlaySessionState.setBubbleRunning(true)
        showBubble()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_START_PROJECTION, ACTION_START_PROJECTION_AND_SNAP -> {
                promoteToForeground(includeMediaProjection = true)
                ensureMediaProjectionReady()
                if (intent.action == ACTION_START_PROJECTION_AND_SNAP) {
                    mainHandler.postDelayed({ triggerOneTapSnap() }, 280L)
                }
            }

            ACTION_SNAP_NOW -> {
                triggerOneTapSnap()
            }
        }
        return START_STICKY
    }

    private fun updateScreenMetrics() {
        val dm = DisplayMetrics()
        val displayManager = getSystemService(DisplayManager::class.java)
        val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
        @Suppress("DEPRECATION")
        display?.getRealMetrics(dm)
        if (dm.widthPixels > 0 && dm.heightPixels > 0) {
            screenWidth = dm.widthPixels
            screenHeight = dm.heightPixels
            screenDensity = dm.densityDpi
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_desc)
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun promoteToForeground(includeMediaProjection: Boolean) {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val fgsType = if (includeMediaProjection) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            } else {
                0
            }
            try {
                startForeground(NOTIF_ID, notification, fgsType)
            } catch (e: Exception) {
                Log.w(TAG, "Falling back foreground notification without projection type", e)
                startForeground(NOTIF_ID, notification)
            }
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, OverlayBubbleService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(R.string.notif_text))
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                getString(R.string.notif_stop_action),
                stopIntent
            )
            .build()
    }

    private fun ensureMediaProjectionReady(): Boolean {
        if (mediaProjection != null && virtualDisplay != null && imageReader != null) {
            return true
        }
        val code = OverlaySessionState.pendingResultCode
        val data = OverlaySessionState.pendingProjectionData ?: return false

        return try {
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val projection = manager.getMediaProjection(code, data)
            if (projection == null) {
                OverlaySessionState.clearProjectionGrant()
                return false
            }
            projection.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    releaseProjectionResources()
                }
            }, mainHandler)

            updateScreenMetrics()
            // Capture at half-res for snappy memory footprint and low latency.
            val capW = (screenWidth / 2).coerceAtLeast(360)
            val capH = (screenHeight / 2).coerceAtLeast(640)
            val reader = ImageReader.newInstance(capW, capH, PixelFormat.RGBA_8888, 2)
            val display = projection.createVirtualDisplay(
                "SnapMemeCapture",
                capW,
                capH,
                screenDensity,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                null,
                mainHandler
            )

            mediaProjection = projection
            imageReader = reader
            virtualDisplay = display
            OverlaySessionState.setHasProjectionToken(true)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize MediaProjection", e)
            OverlaySessionState.clearProjectionGrant()
            false
        }
    }

    private fun releaseProjectionResources() {
        virtualDisplay?.release()
        virtualDisplay = null
        imageReader?.close()
        imageReader = null
        mediaProjection = null
        OverlaySessionState.clearProjectionGrant()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showBubble() {
        if (bubbleView != null) return
        updateScreenMetrics()
        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val sizeDp = currentPrefs.bubbleSize.sizeDp
        val bubble = OverlayUiFactory.createBubbleView(this, sizeDp)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = screenWidth - OverlayUiFactory.dp(this@OverlayBubbleService, sizeDp + 16)
            y = (screenHeight * 0.36f).toInt()
        }

        var initialX = 0
        var initialY = 0
        var touchStartX = 0f
        var touchStartY = 0f
        var isDragging = false
        val touchSlop = OverlayUiFactory.dp(this, 10)

        bubble.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchStartX = event.rawX
                    touchStartY = event.rawY
                    isDragging = false
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchStartX).toInt()
                    val dy = (event.rawY - touchStartY).toInt()
                    if (!isDragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                        isDragging = true
                        showDismissZone()
                    }
                    if (isDragging) {
                        params.x = initialX + dx
                        params.y = (initialY + dy).coerceIn(
                            OverlayUiFactory.dp(this, 40),
                            screenHeight - OverlayUiFactory.dp(this, 100)
                        )
                        try {
                            windowManager.updateViewLayout(bubble, params)
                        } catch (_: Exception) {
                        }
                    }
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (isDragging) {
                        val droppedInDismiss = isNearDismissZone(event.rawX, event.rawY)
                        hideDismissZone()
                        if (droppedInDismiss) {
                            stopSelf()
                        } else {
                            snapBubbleToEdge(bubble, params)
                        }
                    } else {
                        if (currentPrefs.hapticsEnabled) {
                            StickerBridge.triggerLightHaptic(this)
                        }
                        triggerOneTapSnap()
                    }
                    true
                }

                else -> false
            }
        }

        try {
            windowManager.addView(bubble, params)
            bubbleView = bubble
            bubbleParams = params
        } catch (e: Exception) {
            Log.e(TAG, "Unable to attach floating bubble overlay", e)
            Toast.makeText(
                this,
                "Grant 'Display over other apps' permission first.",
                Toast.LENGTH_SHORT
            ).show()
            stopSelf()
        }
    }

    private fun snapBubbleToEdge(view: View, params: WindowManager.LayoutParams) {
        val margin = OverlayUiFactory.dp(this, 12)
        val bubbleW = OverlayUiFactory.dp(this, currentPrefs.bubbleSize.sizeDp + 6)
        val targetX = if (params.x + bubbleW / 2 < screenWidth / 2) {
            margin
        } else {
            screenWidth - bubbleW - margin
        }
        val animator = ValueAnimator.ofInt(params.x, targetX).apply {
            duration = 220L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                params.x = anim.animatedValue as Int
                try {
                    windowManager.updateViewLayout(view, params)
                } catch (_: Exception) {
                }
            }
        }
        animator.start()
    }

    private fun showDismissZone() {
        if (dismissView != null) return
        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val zone = OverlayUiFactory.createDismissZone(this)
        val params = WindowManager.LayoutParams(
            OverlayUiFactory.dp(this, 64),
            OverlayUiFactory.dp(this, 64),
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = OverlayUiFactory.dp(this@OverlayBubbleService, 56)
        }
        try {
            windowManager.addView(zone, params)
            dismissView = zone
            dismissParams = params
        } catch (_: Exception) {
        }
    }

    private fun hideDismissZone() {
        dismissView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
        dismissView = null
        dismissParams = null
    }

    private fun isNearDismissZone(rawX: Float, rawY: Float): Boolean {
        val targetX = screenWidth / 2f
        val targetY = screenHeight - OverlayUiFactory.dp(this, 88).toFloat()
        return hypot(rawX - targetX, rawY - targetY) <= OverlayUiFactory.dp(this, 78)
    }

    private fun triggerOneTapSnap() {
        if (!ensureMediaProjectionReady()) {
            startActivity(CapturePermissionActivity.createIntent(this, snapAfterGrant = true))
            return
        }

        serviceScope.launch {
            dismissTray()
            if (currentPrefs.autoHideOnSnap) {
                bubbleView?.visibility = View.INVISIBLE
            }
            showTray(OverlayTrayState.Capturing)
            delay(180L)

            val captured = withContext(Dispatchers.Default) { grabFrameFromReader() }
            bubbleView?.visibility = View.VISIBLE

            if (captured == null) {
                showTray(
                    OverlayTrayState.Error(
                        "Couldn't grab screen frame. Tap Retry or re-enable capture.",
                        canRetry = true
                    )
                )
                return@launch
            }

            showTray(OverlayTrayState.Analyzing)
            try {
                var templates = memeRepo.getTemplatesOnce()
                if (templates.isEmpty()) {
                    memeRepo.syncLiveTrendingMemes()
                    templates = memeRepo.getTemplatesOnce()
                }
                val prefs = prefsRepo.preferencesFlow.first()
                val downscaled = withContext(Dispatchers.Default) {
                    StickerBridge.downscaleForAi(captured, maxDimension = 1024)
                }
                captured.recycle()
                val result = aiMatcher.analyzeScreenshot(downscaled, templates, prefs)
                downscaled.recycle()

                // Pre-render real meme images off the main thread so overlay pop-in is crisp & instant.
                val renderedMap = withContext(Dispatchers.IO) {
                    result.suggestions.associate { s ->
                        s.id to StickerRenderer.renderStickerBitmap(
                            context = this@OverlayBubbleService,
                            imageUrl = s.template.imageUrl,
                            drawableName = s.template.drawableName,
                            topCaption = s.topCaption,
                            bottomCaption = s.bottomCaption,
                            accent = s.accent
                        )
                    }
                }
                showTray(OverlayTrayState.Ready(result), preRenderedBitmaps = renderedMap)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Screenshot analysis failed", e)
                showTray(
                    OverlayTrayState.Error(
                        e.localizedMessage ?: "AI sticker suggestion failed.",
                        canRetry = true
                    )
                )
            }
        }
    }

    private fun grabFrameFromReader(): Bitmap? {
        val reader = imageReader ?: return null
        val image = reader.acquireLatestImage() ?: return null
        return try {
            val plane = image.planes[0]
            val buffer = plane.buffer
            val pixelStride = plane.pixelStride
            val rowStride = plane.rowStride
            val rowPadding = rowStride - pixelStride * image.width
            val paddedBitmap = Bitmap.createBitmap(
                image.width + rowPadding / pixelStride,
                image.height,
                Bitmap.Config.ARGB_8888
            )
            paddedBitmap.copyPixelsFromBuffer(buffer)
            val cropped = Bitmap.createBitmap(paddedBitmap, 0, 0, image.width, image.height)
            paddedBitmap.recycle()
            cropped
        } catch (e: Exception) {
            Log.e(TAG, "Frame extraction error", e)
            null
        } finally {
            image.close()
        }
    }

    private fun showTray(
        state: OverlayTrayState,
        preRenderedBitmaps: Map<String, Bitmap> = emptyMap()
    ) {
        OverlaySessionState.setTrayState(state)
        dismissTray(updateState = false)
        if (state is OverlayTrayState.Hidden) return

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val systemNight = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val isDark = when (currentPrefs.themeMode) {
            ThemeMode.SYSTEM -> systemNight
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }

        val tray = OverlayUiFactory.createTrayView(
            context = this,
            state = state,
            defaultInsertMode = currentPrefs.defaultInsertMode,
            isDark = isDark,
            preRenderedBitmaps = preRenderedBitmaps,
            onClose = { dismissTray() },
            onRetry = { triggerOneTapSnap() },
            onCopy = { sticker -> handleCopySticker(sticker) },
            onShare = { sticker -> handleShareSticker(sticker) },
            onSave = { sticker -> handleSaveSticker(sticker) },
            onStickerPrimaryTap = { sticker ->
                if (currentPrefs.defaultInsertMode == InsertMode.COPY) {
                    handleCopySticker(sticker)
                } else {
                    handleShareSticker(sticker)
                }
            }
        )

        val marginH = OverlayUiFactory.dp(this, 14)
        val params = WindowManager.LayoutParams(
            screenWidth - marginH * 2,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = OverlayUiFactory.dp(this@OverlayBubbleService, 28)
        }

        try {
            windowManager.addView(tray, params)
            trayView = tray
            trayParams = params
        } catch (e: Exception) {
            Log.e(TAG, "Failed to show sticker suggestion tray", e)
        }
    }

    private fun handleCopySticker(sticker: SuggestedSticker) {
        serviceScope.launch {
            val uri = withContext(Dispatchers.IO) {
                StickerBridge.renderAndGetUri(
                    context = this@OverlayBubbleService,
                    imageUrl = sticker.template.imageUrl,
                    drawableName = sticker.template.drawableName,
                    topCaption = sticker.topCaption,
                    bottomCaption = sticker.bottomCaption,
                    accent = sticker.accent,
                    fileKey = sticker.id
                )
            }
            StickerBridge.copyStickerToClipboard(
                context = this@OverlayBubbleService,
                uri = uri,
                label = sticker.template.title,
                hapticsEnabled = currentPrefs.hapticsEnabled
            )
            memeRepo.recordTemplateUse(sticker.template.id)
            dismissTray()
        }
    }

    private fun handleShareSticker(sticker: SuggestedSticker) {
        serviceScope.launch {
            val uri = withContext(Dispatchers.IO) {
                StickerBridge.renderAndGetUri(
                    context = this@OverlayBubbleService,
                    imageUrl = sticker.template.imageUrl,
                    drawableName = sticker.template.drawableName,
                    topCaption = sticker.topCaption,
                    bottomCaption = sticker.bottomCaption,
                    accent = sticker.accent,
                    fileKey = sticker.id
                )
            }
            memeRepo.recordTemplateUse(sticker.template.id)
            dismissTray()
            StickerBridge.shareStickerToChat(
                context = this@OverlayBubbleService,
                uri = uri,
                hapticsEnabled = currentPrefs.hapticsEnabled
            )
        }
    }

    private fun handleSaveSticker(sticker: SuggestedSticker) {
        serviceScope.launch {
            val contextText = (OverlaySessionState.trayState.value as? OverlayTrayState.Ready)
                ?.result?.chatSummary.orEmpty()
            memeRepo.saveSticker(sticker, chatContext = contextText, isFavorite = true)
            Toast.makeText(
                this@OverlayBubbleService,
                getString(R.string.saved_toast),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun dismissTray(updateState: Boolean = true) {
        trayView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
        trayView = null
        trayParams = null
        if (updateState) {
            OverlaySessionState.setTrayState(OverlayTrayState.Hidden)
        }
    }

    private fun removeBubbleView() {
        bubbleView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
        bubbleView = null
        bubbleParams = null
    }

    override fun onDestroy() {
        super.onDestroy()
        dismissTray()
        hideDismissZone()
        removeBubbleView()
        releaseProjectionResources()
        OverlaySessionState.setBubbleRunning(false)
        serviceScope.cancel()
    }
}
