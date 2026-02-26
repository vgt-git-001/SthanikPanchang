package com.example.sthanik_panchang

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build

class SthanikPanchangApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(NotificationManager::class.java)

            // Alarm Channel
            val alarmChannel = NotificationChannel(
                "panchang_alarms",
                "Panchang Alarms",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Critical Panchang Alarms"
                val audioAttributes = AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .build()
                setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM), audioAttributes)
                enableVibration(true)
            }

            // Notification Channel
            val reminderChannel = NotificationChannel(
                "panchang_notifications",
                "Panchang Notifications",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Panchang Reminders"
                enableVibration(true)
            }

            notificationManager.createNotificationChannels(listOf(alarmChannel, reminderChannel))
        }
    }
}
