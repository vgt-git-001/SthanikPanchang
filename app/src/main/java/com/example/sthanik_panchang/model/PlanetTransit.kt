package com.example.sthanik_panchang.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable

@Serializable
@Parcelize
data class PlanetTransit(
    val planetId: Int,
    val planetName: String,
    val fromRashi: String,
    val toRashi: String,
    val transitionTimestamp: Long, // Unix UTC
    val transitionTimeLocal: String // Formatted HH:mm:ss
) : Parcelable
