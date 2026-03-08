package com.example.sthanik_panchang.engine

import android.util.Log
import com.example.sthanik_panchang.model.*
import java.time.Instant
import java.time.ZoneId
import java.util.TimeZone
import kotlin.math.floor

object TimeUtils {
    private const val DEFAULT_TZ = "Asia/Kolkata"

    /**
     * Safely returns a ZoneId. If the provided id is invalid,
     * it falls back to the device's default timezone or "Asia/Kolkata".
     */
    fun getSafeZoneId(id: String?): ZoneId {
        if (id.isNullOrBlank()) return ZoneId.of(DEFAULT_TZ)
        
        return try {
            ZoneId.of(id)
        } catch (e: Exception) {
            Log.w("TimeUtils", "Invalid TimeZone ID: $id. Falling back.")
            try {
                ZoneId.of(TimeZone.getDefault().id)
            } catch (e2: Exception) {
                ZoneId.of(DEFAULT_TZ)
            }
        }
    }
    
    /**
     * Checks if a TimeZone ID is a valid standard IANA ID.
     */
    fun isValidIanaId(id: String?): Boolean {
        if (id.isNullOrBlank()) return false
        return try {
            ZoneId.of(id)
            true
        } catch (e: Exception) {
            false
        }
    }

    fun calculateVedicTime(timestamp: Long, sunriseUtcMs: Long): VedicTime {
        if (sunriseUtcMs <= 0) return VedicTime(0, 0, 0, "00 : 00 : 00")
        var elapsedSeconds = (timestamp - sunriseUtcMs) / 1000.0
        if (elapsedSeconds < 0) elapsedSeconds += 86400.0
        val totalGhati = elapsedSeconds / 1440.0
        val ghati = floor(totalGhati).toInt()
        val remGhatiFrac = totalGhati - ghati
        val totalPala = remGhatiFrac * 60.0
        val pala = floor(totalPala).toInt()
        val remPalaFrac = totalPala - pala
        val vipala = floor(remPalaFrac * 60.0).toInt()
        return VedicTime(ghati, pala, vipala, "%02d : %02d : %02d".format(ghati, pala, vipala))
    }

    fun calculateElementProgress(element: PanchangElement, now: Long): Float {
        if (element.durationMinutes <= 0) return element.progress.toFloat()
        val start = element.endTimeUtc - (element.durationMinutes * 60000).toLong()
        return ((now - start).toFloat() / (element.durationMinutes * 60000).toFloat()).coerceIn(0f, 1f)
    }

    fun calculatePraharaProgress(prahara: Prahara, now: Long): Float {
        if (prahara.endTimeUtc <= prahara.startTimeUtc) return prahara.progress.toFloat()
        return ((now - prahara.startTimeUtc).toFloat() / (prahara.endTimeUtc - prahara.startTimeUtc).toFloat()).coerceIn(0f, 1f)
    }

    fun calculateMuhurtaProgress(muhurta: Muhurta, now: Long): Float {
        if (muhurta.endTimeUtc <= muhurta.startTimeUtc) return 0f
        return ((now - muhurta.startTimeUtc).toFloat() / (muhurta.endTimeUtc - muhurta.startTimeUtc).toFloat()).coerceIn(0f, 1f)
    }
}
