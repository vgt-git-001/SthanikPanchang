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
    val elevation: Double,  // -90 to 90 (Horizon is 0)
    val phase: Double = 0.5, // 0.0 (New) -> 0.5 (Full) -> 1.0 (New)
    val phaseAngle: Double = 0.0, // Position angle of the bright limb
    // Unit sphere coordinates (x=East, y=Up, z=South)
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f
) : Parcelable

@Serializable
@Parcelize
data class SkyMarker(
    val name: String,
    val azStart: Double,
    val elStart: Double,
    val azEnd: Double,
    val elEnd: Double,
    val type: MarkerType,
    val id: Int = -1,
    // Unit sphere coordinates
    val xStart: Float = 0f,
    val yStart: Float = 0f,
    val zStart: Float = 0f,
    val xEnd: Float = 0f,
    val yEnd: Float = 0f,
    val zEnd: Float = 0f
) : Parcelable

@Serializable
enum class MarkerType {
    RASHI_BOUNDARY,
    NAKSHATRA_DIVIDER,
    ECLIPTIC_LINE,
    LUNAR_ORBIT,
    RASHI_LABEL,
    NAKSHATRA_LABEL,
    STAR_CLUSTER,
    VEDIC_STAR,
    ZENITH,
    NADIR,
    MYTHIC_FIGURE_LINE,
    VEDIC_FIGURE,
    SPECIAL_MARKER
}
