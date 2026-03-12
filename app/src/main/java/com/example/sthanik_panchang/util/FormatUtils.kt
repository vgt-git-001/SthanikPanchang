package com.example.sthanik_panchang.util

import com.example.sthanik_panchang.engine.TimeUtils
import java.time.Instant
import java.time.format.DateTimeFormatter

fun formatTime(timestamp: Long, timezoneId: String): String = 
    Instant.ofEpochMilli(timestamp)
        .atZone(TimeUtils.getSafeZoneId(timezoneId))
        .format(DateTimeFormatter.ofPattern("HH:mm"))

fun formatFullDate(timestamp: Long, timezoneId: String): String {
    return Instant.ofEpochMilli(timestamp)
        .atZone(TimeUtils.getSafeZoneId(timezoneId))
        .format(DateTimeFormatter.ofPattern("EEE, dd MMM yyyy"))
}
