package com.example.sthanik_panchang.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.os.Build
import androidx.core.content.ContextCompat

fun getCityName(context: Context, lat: Double, lon: Double, onResult: (String) -> Unit) {
    val geocoder = Geocoder(context, java.util.Locale.getDefault())
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            geocoder.getFromLocation(lat, lon, 1) { addresses -> 
                onResult(addresses.firstOrNull()?.let { it.locality ?: it.subAdminArea } ?: "Unknown") 
            }
        } else {
            @Suppress("DEPRECATION")
            val addresses = geocoder.getFromLocation(lat, lon, 1)
            onResult(addresses?.firstOrNull()?.let { it.locality ?: it.subAdminArea } ?: "Unknown")
        }
    } catch (e: Exception) { 
        onResult("Location Set") 
    }
}

fun hasLocationPermission(context: Context): Boolean = 
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED || 
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
