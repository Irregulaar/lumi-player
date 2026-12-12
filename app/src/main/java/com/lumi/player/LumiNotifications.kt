package com.lumi.player

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context

object LumiNotifications {
    const val CHANNEL_DOWNLOADS = "lumi_downloads"
    const val DOWNLOAD_NOTIFICATION_ID = 7101

    fun createChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val downloads = NotificationChannel(
            CHANNEL_DOWNLOADS,
            context.getString(R.string.download_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.download_channel_description)
            setShowBadge(false)
        }
        manager.createNotificationChannel(downloads)
    }
}
