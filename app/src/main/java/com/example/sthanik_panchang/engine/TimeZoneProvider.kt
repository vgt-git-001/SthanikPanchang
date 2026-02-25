package com.example.sthanik_panchang.engine

import android.content.Context
import android.graphics.PointF
import android.util.Base64
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.TimeZone

@Serializable
data class TimeZoneRecord(
    val tzid: String,
    val minLat: Double,
    val maxLat: Double,
    val minLng: Double,
    val maxLng: Double,
    val polygon: String,
    val offset: Int,
    val abbreviation: String,
    val canonicalLink: String? = null
)

class TimeZoneProvider private constructor(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }
    private var database: List<TimeZoneRecord>? = null

    companion object {
        @Volatile
        private var INSTANCE: TimeZoneProvider? = null

        fun getInstance(context: Context): TimeZoneProvider {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: TimeZoneProvider(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    private fun getDatabase(): List<TimeZoneRecord> {
        if (database == null) {
            try {
                val jsonString = context.assets.open("master_timezone_database.json")
                    .bufferedReader().use { it.readText() }
                database = json.decodeFromString<List<TimeZoneRecord>>(jsonString)
            } catch (e: Exception) {
                e.printStackTrace()
                database = emptyList()
            }
        }
        return database!!
    }

    fun getTimeZoneId(lat: Double, lng: Double): String {
        val candidates = getDatabase().filter {
            lat in it.minLat..it.maxLat && lng in it.minLng..it.maxLng
        }

        return when {
            candidates.isEmpty() -> TimeZone.getDefault().id
            candidates.size == 1 -> candidates[0].tzid
            else -> {
                // Tier 2: Precise Polygon Check
                candidates.find { isPointInPolygon(lat, lng, it.polygon) }?.tzid 
                    ?: candidates[0].tzid
            }
        }
    }

    private fun isPointInPolygon(testLat: Double, testLng: Double, base64Polygon: String): Boolean {
        val points = decodeBase64Polygon(base64Polygon)
        var isInside = false
        var j = points.size - 1
        for (i in points.indices) {
            if ((points[i].y > testLat) != (points[j].y > testLat) &&
                (testLng < (points[j].x - points[i].x) * (testLat - points[i].y) / 
                (points[j].y - points[i].y) + points[i].x)) {
                isInside = !isInside
            }
            j = i
        }
        return isInside
    }

    private fun decodeBase64Polygon(base64Str: String): List<PointF> {
        return try {
            val data = Base64.decode(base64Str, Base64.DEFAULT)
            val buffer = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
            val points = mutableListOf<PointF>()
            while (buffer.hasRemaining()) {
                val lon = buffer.get()
                val lat = buffer.get()
                points.add(PointF(lon, lat))
            }
            points
        } catch (e: Exception) {
            emptyList()
        }
    }
}
