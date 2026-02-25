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

        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5000)
            .setMaxUpdates(1)
            .build()

        fusedLocationClient.requestLocationUpdates(locationRequest, object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val location = result.lastLocation
                if (location != null) {
                    val timezoneId = getTimezoneId(location.latitude, location.longitude)
                    onSuccess(LocationData(
                        latitude = location.latitude,
                        longitude = location.longitude,
                        altitude = location.altitude,
                        timezoneId = timezoneId
                    ))
                } else {
                    onError(Exception("Could not retrieve current location update."))
                }
            }
        }, Looper.getMainLooper()).addOnFailureListener { onError(it) }
    }

    /**
     * Determines the Timezone ID.
     * Note: TimeZoneMapper was removed from android-maps-utils v3.0+.
     * Falling back to device default or a specific logic.
     */
    fun getTimezoneId(latitude: Double, longitude: Double): String {
        return try {
            // Since TimeZoneMapper is removed, we use the device's default timezone as a primary fallback
            // for the current location. For a full offline lat/lng to TZ mapping, 
            // a library like 'com.github.amulyakhare:timezonepicker' or 'timeshape' would be needed.
            TimeZone.getDefault().id
        } catch (e: Exception) {
            Log.e("LocationManager", "TimeZone error: ${e.message}")
            "Asia/Kolkata" // Safe fallback for India
        }
    }

    fun stopLocationUpdates() {
        locationCallback?.let {
            fusedLocationClient.removeLocationUpdates(it)
            locationCallback = null
        }
    }
}
