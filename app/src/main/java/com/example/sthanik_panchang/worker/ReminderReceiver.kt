package com.example.sthanik_panchang.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.sthanik_panchang.model.AlertStyle

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra("extra_title") ?: "Panchang Event"
        val alertStyleStr = intent.getStringExtra("extra_style") ?: AlertStyle.NOTIFICATION.name
        val alertStyle = try {
            AlertStyle.valueOf(alertStyleStr)
        } catch (e: Exception) {
            AlertStyle.NOTIFICATION
        }

        Log.d("ReminderReceiver", "Alarm received for $title with style $alertStyle")
        showNotification(context, title, alertStyle)
    }

    private fun showNotification(context: Context, name: String, style: AlertStyle) {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val channelId = if (style == AlertStyle.ALARM) "panchang_alarms" else "panchang_notifications"
        val channelName = if (style == AlertStyle.ALARM) "Panchang Alarms" else "Panchang Notifications"
        val importance = if (style == AlertStyle.ALARM) NotificationManager.IMPORTANCE_HIGH else NotificationManager.IMPORTANCE_DEFAULT

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, channelName, importance).apply {
                description = if (style == AlertStyle.ALARM) "Critical Panchang Alarms" else "Panchang Reminders"
                if (style == AlertStyle.ALARM) {
                    val audioAttributes = AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .build()
                    setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM), audioAttributes)
                }
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(if (style == AlertStyle.ALARM) "Alarm: $name" else "Reminder: $name")
            .setContentText("The event $name is starting soon.")
            .setPriority(if (style == AlertStyle.ALARM) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setCategory(if (style == AlertStyle.ALARM) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        if (style == AlertStyle.ALARM) {
            builder.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))
            builder.setOngoing(true)
        } else {
            builder.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
        }

        notificationManager.notify(name.hashCode(), builder.build())
    }
}
