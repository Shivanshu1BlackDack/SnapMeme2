package com.example.overlay

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

class CapturePermissionActivity : ComponentActivity() {

    private var triggerSnapAfterGrant = false

    private val projectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            OverlaySessionState.storeProjectionGrant(result.resultCode, data)
            val serviceIntent = Intent(this, OverlayBubbleService::class.java).apply {
                action = if (triggerSnapAfterGrant) {
                    OverlayBubbleService.ACTION_START_PROJECTION_AND_SNAP
                } else {
                    OverlayBubbleService.ACTION_START_PROJECTION
                }
            }
            ContextCompat.startForegroundService(this, serviceIntent)
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        triggerSnapAfterGrant = intent?.getBooleanExtra(EXTRA_SNAP_AFTER_GRANT, false) ?: false
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projectionLauncher.launch(manager.createScreenCaptureIntent())
    }

    companion object {
        const val EXTRA_SNAP_AFTER_GRANT = "extra_snap_after_grant"

        fun createIntent(context: Context, snapAfterGrant: Boolean): Intent =
            Intent(context, CapturePermissionActivity::class.java).apply {
                putExtra(EXTRA_SNAP_AFTER_GRANT, snapAfterGrant)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
    }
}
