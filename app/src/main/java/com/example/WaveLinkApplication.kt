package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class WaveLinkApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            val serviceChannel = NotificationChannel(
                CHANNEL_INTERCOM_SERVICE,
                getString(R.string.intercom_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                setShowBadge(false)
            }
            val incomingChannel = NotificationChannel(
                CHANNEL_INCOMING_CALL,
                getString(R.string.incoming_call_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                enableVibration(true)
            }
            nm.createNotificationChannel(serviceChannel)
            nm.createNotificationChannel(incomingChannel)
        }
    }

    companion object {
        const val CHANNEL_INTERCOM_SERVICE = "wavelink_intercom_service"
        const val CHANNEL_INCOMING_CALL = "wavelink_incoming_call"
    }
}
