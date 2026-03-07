package com.example.sthanik_panchang.model

data class PanchangUiState(
    val isLoading: Boolean = false,
    val location: LocationData? = null,
    val todayPanchang: SthanikPanchang? = null,
    val selectedPanchang: SthanikPanchang? = null,
    val skyViewData: SkyViewData? = null,
    val preferences: AppPreferences = AppPreferences(),
    val selectedDate: Long = System.currentTimeMillis(),
    val error: String? = null
)
