package com.example.sthanik_panchang.model

data class PanchangUiState(
    val isLoading: Boolean = false,
    val location: LocationData? = null,
    val sthanikPanchang: SthanikPanchang? = null,
    val preferences: AppPreferences = AppPreferences(),
    val selectedDate: Long = System.currentTimeMillis(),
    val error: String? = null
)
