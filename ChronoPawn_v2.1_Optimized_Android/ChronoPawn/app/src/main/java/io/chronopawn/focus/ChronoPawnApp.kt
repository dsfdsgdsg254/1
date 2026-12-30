package io.chronopawn.focus

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager

class ChronoPawnApp : Application() {

    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            FOCUS_CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val FOCUS_CHANNEL_ID = "chronopawn_focus_channel"
    }
}
