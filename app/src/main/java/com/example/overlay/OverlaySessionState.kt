package com.example.overlay

import android.content.Intent
import com.example.data.model.ChatAnalysisResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface OverlayTrayState {
    data object Hidden : OverlayTrayState
    data object Capturing : OverlayTrayState
    data object Analyzing : OverlayTrayState
    data class Ready(val result: ChatAnalysisResult) : OverlayTrayState
    data class Error(val message: String, val canRetry: Boolean = true) : OverlayTrayState
}

object OverlaySessionState {
    private val _isBubbleRunning = MutableStateFlow(false)
    val isBubbleRunning: StateFlow<Boolean> = _isBubbleRunning.asStateFlow()

    private val _hasProjectionToken = MutableStateFlow(false)
    val hasProjectionToken: StateFlow<Boolean> = _hasProjectionToken.asStateFlow()

    private val _trayState = MutableStateFlow<OverlayTrayState>(OverlayTrayState.Hidden)
    val trayState: StateFlow<OverlayTrayState> = _trayState.asStateFlow()

    // In-memory projection consent handoff between MainActivity/CapturePermissionActivity and Service.
    @Volatile
    var pendingResultCode: Int = 0
    @Volatile
    var pendingProjectionData: Intent? = null

    fun setBubbleRunning(running: Boolean) {
        _isBubbleRunning.value = running
    }

    fun setHasProjectionToken(active: Boolean) {
        _hasProjectionToken.value = active
    }

    fun setTrayState(state: OverlayTrayState) {
        _trayState.value = state
    }

    fun storeProjectionGrant(resultCode: Int, data: Intent) {
        pendingResultCode = resultCode
        pendingProjectionData = data
        _hasProjectionToken.value = true
    }

    fun clearProjectionGrant() {
        pendingResultCode = 0
        pendingProjectionData = null
        _hasProjectionToken.value = false
    }
}
