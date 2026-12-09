package com.saiful.vipremote

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.saiful.vipremote.data.firebase.AuthRepository
import com.saiful.vipremote.data.firebase.RemoteDatabaseRepository
import com.saiful.vipremote.data.preferences.SettingsRepository
import com.saiful.vipremote.service.ScreenShareService
import com.saiful.vipremote.webrtc.ActiveSessionCoordinator

class SaifulVipRemoteApp : Application() {

    val authRepository: AuthRepository by lazy { AuthRepository() }
    val databaseRepository: RemoteDatabaseRepository by lazy { RemoteDatabaseRepository() }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }
    val sessionCoordinator: ActiveSessionCoordinator by lazy {
        ActiveSessionCoordinator(this, databaseRepository)
    }

    override fun onCreate() {
        super.onCreate()
        AppContextHolder.init(this)
        FirebaseSetup.initialize()
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            ScreenShareService.CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_desc)
            setShowBadge(true)
        }
        manager.createNotificationChannel(channel)
    }
}
