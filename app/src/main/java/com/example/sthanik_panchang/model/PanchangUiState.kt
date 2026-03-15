package com.example.sthanik_panchang.model

import com.example.sthanik_panchang.localization.KnowledgeLocalizer
import com.example.sthanik_panchang.localization.PanchangLocalizer

data class PanchangUiState(
    val isLoading: Boolean = false,
    val location: LocationData? = null,
    val todayPanchang: SthanikPanchang? = null,
    val selectedPanchang: SthanikPanchang? = null,
    val skyViewData: SkyViewData? = null,
    val subhashita: Subhashita? = null,
    val subhashitaLabels: SubhashitaLabels? = null,
    val ritucharyaInfo: RitucharyaInfo? = null,
    val krishiSolarData: KrishiSolarData? = null,
    val krishiLunarData: KrishiLunarData? = null,
    val krishiNakshatraData: KrishiNakshatraData? = null,
    val krishiLabels: KrishiLabels = KrishiLabels(),
    val knowledgeLocalizer: KnowledgeLocalizer? = null,
    val panchangLocalizer: PanchangLocalizer? = null,
    val preferences: AppPreferences = AppPreferences(),
    val homeCardOrder: List<PanchangCardId> = emptyList(),
    val selectedDate: Long = System.currentTimeMillis(),
    val error: String? = null
)
