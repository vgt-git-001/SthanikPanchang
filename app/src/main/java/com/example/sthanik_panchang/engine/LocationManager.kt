package com.example.sthanik_panchang.engine

import android.annotation.SuppressLint
import android.content.Context
import android.location.LocationManager as AndroidLocationManager
import android.os.Looper
import android.util.Log
import com.example.sthanik_panchang.model.LocationData
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import java.util.TimeZone

class LocationManager(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val fusedLocationClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)
    private val timeZoneProvider = TimeZoneProvider.getInstance(context)

    private var locationCallback: LocationCallback? = null

    fun isLocationEnabled(): Boolean {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as AndroidLocationManager
        return lm.isProviderEnabled(AndroidLocationManager.GPS_PROVIDER) ||
                lm.isProviderEnabled(AndroidLocationManager.NETWORK_PROVIDER)
    }

    @SuppressLint("MissingPermission")
    fun getCurrentLocation(
        onSuccess: (LocationData) -> Unit,
        onError: (Exception) -> Unit
    ) {
        if (!isLocationEnabled()) {
            onError(Exception("Location services are disabled. Please enable GPS in settings."))
            return
        }

        // Try last location first for instant results
        fusedLocationClient.lastLocation.addOnSuccessListener { location ->
            if (location != null && (System.currentTimeMillis() - location.time) < 3600000) { // 1 hour threshold
                onSuccess(createLocationData(location))
                // Still request a fresh update in background to stay accurate, 
                // but UI is already satisfied.
                requestFreshLocation({}, {}) 
            } else {
                requestFreshLocation(onSuccess, onError)
            }
        }.addOnFailureListener {
            requestFreshLocation(onSuccess, onError)
        }
    }

    @SuppressLint("MissingPermission")
    private fun requestFreshLocation(
        onSuccess: (LocationData) -> Unit,
        onError: (Exception) -> Unit
    ) {
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5000)
            .setMaxUpdates(1)
            .build()

        fusedLocationClient.requestLocationUpdates(locationRequest, object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val location = result.lastLocation
                if (location != null) {
                    onSuccess(createLocationData(location))
                } else {
                    onError(Exception("Could not retrieve current location update."))
                }
            }
        }, Looper.getMainLooper()).addOnFailureListener { onError(it) }
    }

    private fun createLocationData(location: android.location.Location): LocationData {
        return LocationData(
            latitude = location.latitude,
            longitude = location.longitude,
            altitude = location.altitude,
            timezoneId = getTimezoneId(location.latitude, location.longitude)
        )
    }

    /**
     * Determines the Timezone ID using local database.
     * This provides standard IANA IDs (e.g., "Asia/Kolkata") offline.
     */
    fun getTimezoneId(latitude: Double, longitude: Double): String {
        return try {
            timeZoneProvider.getTimeZoneId(latitude, longitude)
        } catch (e: Exception) {
            Log.e("LocationManager", "TimeZoneProvider error: ${e.message}")
            TimeZone.getDefault().id
        }
    }

    fun stopLocationUpdates() {
        locationCallback?.let {
            fusedLocationClient.removeLocationUpdates(it)
            locationCallback = null
        }
    }
}
