package com.example.sthanik_panchang.worker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_LOCKED_BOOT_COMPLETED) {
            Log.d("BootReceiver", "Device rebooted ($action), ensuring daily panchang worker is scheduled")
            // Re-schedule the daily worker that will then schedule the AlarmManager alarms
            scheduleDailyWorker(context)
        }
    }

    companion object {
        fun scheduleDailyWorker(context: Context) {
            val workRequest = PeriodicWorkRequestBuilder<DailyPanchangWorker>(24, TimeUnit.HOURS)
                .addTag("daily_panchang_refresh")
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "DailyPanchangRefresh",
                ExistingPeriodicWorkPolicy.KEEP,
                workRequest
            )
        }
    }
}
