package com.example.sthanik_panchang.worker

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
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

        // These channels are created in SthanikPanchangApplication
        val channelId = if (style == AlertStyle.ALARM) "panchang_alarms" else "panchang_notifications"
        
        // 1. Unique Notification ID to avoid overwriting different events
        val notificationId = name.hashCode() + style.ordinal
        
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(if (style == AlertStyle.ALARM) "🔔 Alarm: $name" else "📍 Reminder: $name")
            .setContentText("The event $name is starting soon.")
            // 2. High priority and Category for system behavior
            .setPriority(if (style == AlertStyle.ALARM) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_HIGH)
            .setCategory(if (style == AlertStyle.ALARM) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            // 3. Use system defaults for sound/vibrate as configured in the channel
            .setDefaults(NotificationCompat.DEFAULT_ALL) 
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        if (style == AlertStyle.ALARM) {
            // 4. FullScreenIntent (null here, but wakes screen) and Ongoing for Alarms
            builder.setFullScreenIntent(null, true) 
            builder.setOngoing(true)
        }

        notificationManager.notify(notificationId, builder.build())
    }
}
