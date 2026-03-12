package com.example.sthanik_panchang.localization

import com.example.sthanik_panchang.model.RitucharyaInfo
import com.example.sthanik_panchang.model.RitucharyaLabels

interface KnowledgeLocalizer {
    val ritucharyaLabels: RitucharyaLabels
    fun getRitucharya(solarMonthNumber: Int): RitucharyaInfo?
}
