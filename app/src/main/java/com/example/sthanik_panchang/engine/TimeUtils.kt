package com.example.sthanik_panchang.engine

import android.util.Log
import java.time.ZoneId
import java.util.TimeZone

object TimeUtils {
    private const val DEFAULT_TZ = "Asia/Kolkata"

    /**
     * Safely returns a ZoneId. If the provided id is invalid (e.g., "Maharashtra"),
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
}
