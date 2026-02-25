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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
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
     * Fast offline mapping for Timezone.
     * Heuristic: If inside India bounding box, use Asia/Kolkata.
     * Fallback: System Default (safe for current location).
     */
    fun getTimezoneId(latitude: Double, longitude: Double): String {
        // India bounding box (approximate)
        val isIndia = latitude in 8.0..37.0 && longitude in 68.0..97.0
        if (isIndia) return "Asia/Kolkata"

        // For international locations, use system default or UTC
        val defaultId = TimeZone.getDefault().id
        return if (defaultId.contains("/")) defaultId else "UTC"
    }

    fun stopLocationUpdates() {
        locationCallback?.let {
            fusedLocationClient.removeLocationUpdates(it)
            locationCallback = null
        }
    }
}
