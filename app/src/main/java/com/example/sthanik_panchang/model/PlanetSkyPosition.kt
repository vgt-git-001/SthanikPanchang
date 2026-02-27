package com.example.sthanik_panchang.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable

@Serializable
@Parcelize
data class PlanetSkyPosition(
    val id: Int,
    val name: String,
    val azimuth: Double,   // 0 to 360 (North is 0, East is 90)
    val elevation: Double  // -90 to 90 (Horizon is 0)
) : Parcelable
