package com.example.sthanik_panchang.worker

import android.app.AlarmManager
import android.app.Application
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.sthanik_panchang.PreferencesManager
import com.example.sthanik_panchang.engine.PanchangCalculator
import com.example.sthanik_panchang.localization.LocalizerFactory
import com.example.sthanik_panchang.model.*
import kotlinx.coroutines.flow.first
import swisseph.SweConst
import swisseph.SwissEph
import java.io.File
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class DailyPanchangWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        Log.d("DailyPanchangWorker", "Starting daily panchang calculation and alarm scheduling")
        
        val application = applicationContext as Application
        val preferencesManager = PreferencesManager(application)
        val prefs = preferencesManager.preferencesFlow.first()
        
        if (!prefs.notificationEnabled) {
            cancelAllAlarms(application, prefs)
            return Result.success()
        }

        val swe = SwissEph().apply {
            val assetPath = application.filesDir.absolutePath
            listOf("seas_18.se1", "semo_18.se1", "sepl_18.se1").forEach { fileName ->
                val file = File(application.filesDir, fileName)
                if (!file.exists()) {
                    try {
                        application.assets.open(fileName).use { input ->
                            file.outputStream().use { output ->
                                input.copyTo(output)
                            }
                        }
                    } catch (e: Exception) {
                        Log.e("DailyPanchangWorker", "Failed to copy ephemeris file: $fileName", e)
                    }
                }
            }
            swe_set_ephe_path(assetPath)
        }

        try {
            val locationData = if (prefs.manualLocationEnabled) {
                LocationData(prefs.manualLatitude, prefs.manualLongitude)
            } else {
                null 
            }

            if (locationData == null) {
                Log.w("DailyPanchangWorker", "No location data available for calculation")
                return Result.retry()
            }

            val iflag = when (prefs.ayanamsaType) {
                AyanamsaType.RAMAN -> SweConst.SE_SIDM_RAMAN
                AyanamsaType.KRISHNAMURTI -> SweConst.SE_SIDM_KRISHNAMURTI
                AyanamsaType.YUKTESHWAR -> SweConst.SE_SIDM_YUKTESHWAR
                AyanamsaType.LAHIRI_CHITRA -> SweConst.SE_SIDM_LAHIRI
            }
            swe.swe_set_sid_mode(iflag, 0.0, 0.0)

            val localizer = LocalizerFactory.getLocalizer(prefs.languageScript, application)
            val calculator = PanchangCalculator(swe)
            val todayPanchang = calculator.calculate(
                timestamp = System.currentTimeMillis(),
                location = locationData,
                prefs = prefs,
                localizer = localizer
            )

            scheduleAlarms(application, todayPanchang, prefs, locationData.timezoneId)

        } catch (e: Exception) {
            Log.e("DailyPanchangWorker", "Error in daily calculation", e)
            return Result.failure()
        } finally {
            swe.swe_close()
        }

        return Result.success()
    }

    private fun scheduleAlarms(context: Context, panchang: SthanikPanchang, prefs: AppPreferences, timezoneId: String) {
        val currentTime = System.currentTimeMillis()
        
        // 1. Muhurtas
        panchang.muhurtas.forEach { muhurta ->
            val id = "muhurta_${muhurta.number}"
            val config = prefs.reminders[id]
            if (config?.isEnabled == true) {
                setAlarm(context, id, muhurta.name, muhurta.startTimeUtc, config.leadTimeMinutes, config.alertStyle, currentTime)
            }
        }

        // 2. Kala
        val kalaList = listOf(
            Triple("kala_rahu", "Rahu Kaalam", panchang.rahuKaalam),
            Triple("kala_yama", "Yamaganda", panchang.yamaganda),
            Triple("kala_gulika", "Gulika Kaalam", panchang.gulikaKaalam)
        )
        kalaList.forEach { (id, name, window) ->
            val config = prefs.reminders[id]
            if (config?.isEnabled == true && window != null) {
                val eventTime = unixTimestampOfLocalTime(window.startTimeLocal, panchang.date, timezoneId)
                setAlarm(context, id, name, eventTime, config.leadTimeMinutes, config.alertStyle, currentTime)
            }
        }

        // 3. Transitions
        val transitions = listOf(
            Triple("change_tithi", "Tithi Transition", panchang.tithi.endTimeUtc),
            Triple("change_nakshatra", "Nakshatra Transition", panchang.nakshatra.endTimeUtc)
        )
        transitions.forEach { (id, name, eventTime) ->
            val config = prefs.reminders[id]
            if (config?.isEnabled == true) {
                setAlarm(context, id, name, eventTime, config.leadTimeMinutes, config.alertStyle, currentTime)
            }
        }

        // 4. Vrats
        val vrats = listOf(
            Triple("vrat_ekadashi", "Ekadashi", if (panchang.sunriseTithiNumber % 15 == 11) panchang.sunrise else 0L),
            Triple("vrat_sankashti", "Sankashti Chaturthi", if (panchang.sunriseTithiNumber == 19) panchang.sunrise else 0L),
            Triple("vrat_purnima", "Purnima", if (panchang.sunriseTithiNumber == 15) panchang.sunrise else 0L),
            Triple("vrat_amavasya", "Amavasya", if (panchang.sunriseTithiNumber == 30) panchang.sunrise else 0L)
        )
        vrats.forEach { (id, name, eventTime) ->
            val config = prefs.reminders[id]
            if (config?.isEnabled == true && eventTime > 0) {
                setAlarm(context, id, name, eventTime, config.leadTimeMinutes, config.alertStyle, currentTime)
            }
        }

        // 5. Custom Combinations
        prefs.customCombinations.forEach { combo ->
            val config = prefs.reminders[combo.id]
            if (config?.isEnabled == true) {
                if (matchesCustomCombination(combo, panchang)) {
                    setAlarm(context, combo.id, combo.name, panchang.sunrise, config.leadTimeMinutes, config.alertStyle, currentTime)
                }
            }
        }
    }

    private fun setAlarm(context: Context, id: String, name: String, eventTime: Long, leadTime: Int, style: AlertStyle, currentTime: Long) {
        val triggerTime = eventTime - (leadTime * 60 * 1000)
        if (triggerTime <= currentTime) return

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra("extra_title", name)
            putExtra("extra_style", style.name)
            putExtra("extra_id", id)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                } else {
                    // Fallback to inexact alarm if permission is missing
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
            } else {
                alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
            }
        } catch (e: SecurityException) {
            Log.e("DailyPanchangWorker", "SecurityException while scheduling exact alarm: ${e.message}")
            // Final fallback to inexact
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
            } else {
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
            }
        }
    }

    private fun cancelAllAlarms(context: Context, prefs: AppPreferences) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        prefs.reminders.keys.forEach { id ->
            val intent = Intent(context, ReminderReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                id.hashCode(),
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
            }
        }
    }

    private fun matchesCustomCombination(combo: CustomCombination, panchang: SthanikPanchang): Boolean {
        if (combo.tithi != null && panchang.sunriseTithiNumber != combo.tithi) return false
        if (combo.nakshatra != null && panchang.nakshatra.number != combo.nakshatra) return false
        if (combo.vara != null && panchang.vara.number != combo.vara) return false
        if (combo.month != null && panchang.lunarMonthNumber != combo.month) return false
        if (combo.paksha != null) {
            val isShukla = panchang.sunriseTithiNumber <= 15
            if (combo.paksha == 1 && !isShukla) return false
            if (combo.paksha == 2 && isShukla) return false
        }
        return true
    }

    private fun unixTimestampOfLocalTime(timeStr: String, baseDate: Long, timezoneId: String): Long {
        try {
            val zone = ZoneId.of(timezoneId)
            val base = Instant.ofEpochMilli(baseDate).atZone(zone).toLocalDate()
            val formatter = DateTimeFormatter.ofPattern("HH:mm")
            val time = LocalTime.parse(timeStr, formatter)
            return base.atTime(time).atZone(zone).toInstant().toEpochMilli()
        } catch (e: Exception) {
            return 0L
        }
    }
}
