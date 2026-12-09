package com.saiful.vipremote.service

import android.app.Activity
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.saiful.vipremote.MainActivity
import com.saiful.vipremote.R
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface ScreenShareServiceEvent {
    data class StartCaptureRequested(val permissionData: Intent) : ScreenShareServiceEvent
    data object StopSharingRequested : ScreenShareServiceEvent
    data object StopControlRequested : ScreenShareServiceEvent
}

object ScreenShareServiceBridge {
    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _events = MutableSharedFlow<ScreenShareServiceEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<ScreenShareServiceEvent> = _events.asSharedFlow()

    internal fun setRunning(running: Boolean) {
        _isRunning.value = running
    }

    internal fun emit(event: ScreenShareServiceEvent) {
        _events.tryEmit(event)
    }
}

class ScreenShareService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_SHARE -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val peerUsername = intent.getStringExtra(EXTRA_PEER_USERNAME) ?: "peer"
                val controlActive = intent.getBooleanExtra(EXTRA_CONTROL_ACTIVE, false)
                @Suppress("DEPRECATION")
                val resultData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }

                if (resultCode != Activity.RESULT_OK || resultData == null) {
                    stopForegroundAndSelf()
                    return START_NOT_STICKY
                }

                val notification = buildNotification(peerUsername, controlActive)
                val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                } else {
                    0
                }
                ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
                ScreenShareServiceBridge.setRunning(true)
                ScreenShareServiceBridge.emit(ScreenShareServiceEvent.StartCaptureRequested(resultData))
            }

            ACTION_UPDATE_NOTIFICATION -> {
                val peerUsername = intent.getStringExtra(EXTRA_PEER_USERNAME) ?: "peer"
                val controlActive = intent.getBooleanExtra(EXTRA_CONTROL_ACTIVE, false)
                if (ScreenShareServiceBridge.isRunning.value) {
                    val manager = getSystemService(NotificationManager::class.java)
                    manager?.notify(NOTIFICATION_ID, buildNotification(peerUsername, controlActive))
                }
            }

            ACTION_STOP_CONTROL -> {
                RemoteControlAccessibilityService.setSessionControlApproved(false)
                ScreenShareServiceBridge.emit(ScreenShareServiceEvent.StopControlRequested)
            }

            ACTION_STOP_SHARE -> {
                RemoteControlAccessibilityService.setSessionControlApproved(false)
                ScreenShareServiceBridge.emit(ScreenShareServiceEvent.StopSharingRequested)
                stopForegroundAndSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        ScreenShareServiceBridge.setRunning(false)
        RemoteControlAccessibilityService.setSessionControlApproved(false)
        super.onDestroy()
    }

    private fun stopForegroundAndSelf() {
        ScreenShareServiceBridge.setRunning(false)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildNotification(peerUsername: String, controlActive: Boolean): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopShareIntent = Intent(this, ScreenShareService::class.java).apply {
            action = ACTION_STOP_SHARE
        }
        val stopSharePendingIntent = PendingIntent.getService(
            this,
            1,
            stopShareIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val bodyText = if (controlActive) {
            getString(R.string.notification_sharing_with_control_body, peerUsername)
        } else {
            getString(R.string.notification_sharing_body, peerUsername)
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.notification_sharing_title))
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPendingIntent)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                getString(R.string.notification_stop_action),
                stopSharePendingIntent
            )

        if (controlActive) {
            val stopControlIntent = Intent(this, ScreenShareService::class.java).apply {
                action = ACTION_STOP_CONTROL
            }
            val stopControlPendingIntent = PendingIntent.getService(
                this,
                2,
                stopControlIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                android.R.drawable.ic_lock_lock,
                getString(R.string.notification_stop_control_action),
                stopControlPendingIntent
            )
        }

        return builder.build()
    }

    companion object {
        const val CHANNEL_ID = "saiful_vip_screen_share"
        private const val NOTIFICATION_ID = 4091

        private const val ACTION_START_SHARE = "com.saiful.vipremote.action.START_SHARE"
        private const val ACTION_STOP_SHARE = "com.saiful.vipremote.action.STOP_SHARE"
        private const val ACTION_STOP_CONTROL = "com.saiful.vipremote.action.STOP_CONTROL"
        private const val ACTION_UPDATE_NOTIFICATION = "com.saiful.vipremote.action.UPDATE_NOTIFICATION"

        private const val EXTRA_RESULT_CODE = "extra_result_code"
        private const val EXTRA_RESULT_DATA = "extra_result_data"
        private const val EXTRA_PEER_USERNAME = "extra_peer_username"
        private const val EXTRA_CONTROL_ACTIVE = "extra_control_active"

        fun start(context: Context, resultCode: Int, data: Intent, peerUsername: String) {
            val intent = Intent(context, ScreenShareService::class.java).apply {
                action = ACTION_START_SHARE
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
                putExtra(EXTRA_PEER_USERNAME, peerUsername)
                putExtra(EXTRA_CONTROL_ACTIVE, false)
            }
            context.startForegroundService(intent)
        }

        fun updateNotification(context: Context, peerUsername: String, controlActive: Boolean) {
            if (!ScreenShareServiceBridge.isRunning.value) return
            val intent = Intent(context, ScreenShareService::class.java).apply {
                action = ACTION_UPDATE_NOTIFICATION
                putExtra(EXTRA_PEER_USERNAME, peerUsername)
                putExtra(EXTRA_CONTROL_ACTIVE, controlActive)
            }
            context.startService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, ScreenShareService::class.java).apply {
                action = ACTION_STOP_SHARE
            }
            if (ScreenShareServiceBridge.isRunning.value) {
                context.startService(intent)
            } else {
                context.stopService(Intent(context, ScreenShareService::class.java))
            }
        }
    }
}
