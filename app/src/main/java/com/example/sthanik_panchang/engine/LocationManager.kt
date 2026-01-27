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
import kotlinx.coroutines.tasks.await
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
            onError(Exception("Location services are disabled. Please enable GPS/Location in settings."))
            return
        }

        scope.launch(Dispatchers.IO) {
            try {
                val location = fusedLocationClient.lastLocation.await()
                if (location != null) {
                    val timezoneId = getTimezoneId(location.latitude, location.longitude)
                    val locationData = LocationData(
                        latitude = location.latitude,
                        longitude = location.longitude,
                        altitude = location.altitude,
                        timezoneId = timezoneId
                    )
                    onSuccess(locationData)
                } else {
                    requestSingleLocationUpdate(onSuccess, onError)
                }
            } catch (e: Exception) {
                Log.e("LocationManager", "Error getting location: ${e.message}")
                onError(e)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun requestSingleLocationUpdate(
        onSuccess: (LocationData) -> Unit,
        onError: (Exception) -> Unit
    ) {
        val locationRequest = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY,
            10000 // 10 seconds
        ).build()

        locationCallback = object : LocationCallback() {
            override fun onLocationResult(locationResult: LocationResult) {
                val location = locationResult.lastLocation
                if (location != null) {
                    fusedLocationClient.removeLocationUpdates(this)
                    val timezoneId = getTimezoneId(location.latitude, location.longitude)
                    val locationData = LocationData(
                        latitude = location.latitude,
                        longitude = location.longitude,
                        altitude = location.altitude,
                        timezoneId = timezoneId
                    )
                    onSuccess(locationData)
                } else {
                    onError(Exception("Could not retrieve location update. Ensure location is enabled."))
                }
            }
        }

        locationCallback?.let { callback ->
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                callback,
                Looper.getMainLooper()
            ).addOnFailureListener { e ->
                onError(e)
            }
        }
    }

    private fun getTimezoneId(latitude: Double, longitude: Double): String {
        return TimeZone.getDefault().id
    }

    fun stopLocationUpdates() {
        locationCallback?.let {
            fusedLocationClient.removeLocationUpdates(it)
            locationCallback = null
        }
    }
}
