package com.saiful.vipremote.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Context
import android.graphics.Path
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.saiful.vipremote.data.model.RemoteCommandType
import com.saiful.vipremote.data.model.RemoteControlCommand
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Consent-gated AccessibilityService for remote support gestures.
 *
 * Security & privacy safeguards:
 * - canRetrieveWindowContent is disabled in accessibility_service_config.xml.
 * - All remote actions are blocked unless [isControlApproved] is explicitly true for the
 *   current active session.
 * - Only normalized TAP, SWIPE, and Back/Home/Recents navigation actions are supported.
 * - Stops immediately when the user taps STOP CONTROL or STOP SHARING.
 */
class RemoteControlAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isServiceBound.value = true
        Log.i(TAG, "AccessibilityService connected (awaiting explicit per-session approval)")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally unused: this service does not read or monitor screen content.
    }

    override fun onInterrupt() {
        _isControlApproved.value = false
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        clearState()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        clearState()
        super.onDestroy()
    }

    private fun clearState() {
        instance = null
        _isServiceBound.value = false
        _isControlApproved.value = false
    }

    private fun performCommand(command: RemoteControlCommand): Boolean {
        if (!_isControlApproved.value) {
            Log.w(TAG, "Blocked remote command: session remote control is not approved.")
            return false
        }

        val now = System.currentTimeMillis()
        if (now - lastExecutedAtMs < MIN_COMMAND_INTERVAL_MS) {
            return false
        }
        lastExecutedAtMs = now

        return when (command.type) {
            RemoteCommandType.GLOBAL_BACK -> performGlobalAction(GLOBAL_ACTION_BACK)
            RemoteCommandType.GLOBAL_HOME -> performGlobalAction(GLOBAL_ACTION_HOME)
            RemoteCommandType.GLOBAL_RECENTS -> performGlobalAction(GLOBAL_ACTION_RECENTS)
            RemoteCommandType.TAP -> dispatchTap(command.startXNorm, command.startYNorm)
            RemoteCommandType.SWIPE -> dispatchSwipe(
                command.startXNorm,
                command.startYNorm,
                command.endXNorm,
                command.endYNorm,
                command.durationMs
            )
        }
    }

    private fun dispatchTap(xNorm: Float, yNorm: Float): Boolean {
        val (width, height) = currentScreenSizePx()
        if (width <= 0 || height <= 0) return false

        val x = (xNorm.coerceIn(0.01f, 0.99f) * width)
        val y = (yNorm.coerceIn(0.01f, 0.99f) * height)

        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 60L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    private fun dispatchSwipe(
        startXNorm: Float,
        startYNorm: Float,
        endXNorm: Float,
        endYNorm: Float,
        durationMs: Long
    ): Boolean {
        val (width, height) = currentScreenSizePx()
        if (width <= 0 || height <= 0) return false

        val x1 = (startXNorm.coerceIn(0.01f, 0.99f) * width)
        val y1 = (startYNorm.coerceIn(0.01f, 0.99f) * height)
        val x2 = (endXNorm.coerceIn(0.01f, 0.99f) * width)
        val y2 = (endYNorm.coerceIn(0.01f, 0.99f) * height)

        val path = Path().apply {
            moveTo(x1, y1)
            lineTo(x2, y2)
        }
        val stroke = GestureDescription.StrokeDescription(
            path,
            0L,
            durationMs.coerceIn(100L, 1500L)
        )
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    @Suppress("DEPRECATION")
    private fun currentScreenSizePx(): Pair<Int, Int> {
        val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return 0 to 0
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.currentWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            val metrics = DisplayMetrics()
            wm.defaultDisplay.getRealMetrics(metrics)
            metrics.widthPixels to metrics.heightPixels
        }
    }

    companion object {
        private const val TAG = "SaifulAccessibility"
        private const val MIN_COMMAND_INTERVAL_MS = 35L

        @Volatile
        private var instance: RemoteControlAccessibilityService? = null

        @Volatile
        private var lastExecutedAtMs: Long = 0L

        private val _isServiceBound = MutableStateFlow(false)
        val isServiceBound: StateFlow<Boolean> = _isServiceBound.asStateFlow()

        private val _isControlApproved = MutableStateFlow(false)
        val isControlApproved: StateFlow<Boolean> = _isControlApproved.asStateFlow()

        fun setSessionControlApproved(approved: Boolean) {
            _isControlApproved.value = approved
        }

        fun executeCommand(command: RemoteControlCommand): Boolean {
            val service = instance ?: return false
            return service.performCommand(command)
        }

        fun isAccessibilityEnabledInSettings(context: Context): Boolean {
            val expected = ComponentName(context, RemoteControlAccessibilityService::class.java)
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false

            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabledServices)
            while (splitter.hasNext()) {
                val componentName = ComponentName.unflattenFromString(splitter.next())
                if (componentName == expected) return true
            }
            return false
        }
    }
}
