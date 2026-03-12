package com.example.sthanik_panchang.localization.implementations

import com.example.sthanik_panchang.localization.KnowledgeLocalizer
import com.example.sthanik_panchang.model.RitucharyaContainer
import com.example.sthanik_panchang.model.RitucharyaData
import com.example.sthanik_panchang.model.RitucharyaInfo
import com.example.sthanik_panchang.model.RitucharyaLabels

class JsonKnowledgeLocalizer(
    private val container: RitucharyaContainer,
    private val useIast: Boolean
) : KnowledgeLocalizer {

    private val data: RitucharyaData = if (useIast && container.iast != null) container.iast else container.native

    override val ritucharyaLabels: RitucharyaLabels = data.ritucharyaLabels

    // Month names as keys in the JSON for Suśruta Saṃhitā Solar Months
    private val monthKeys = listOf(
        "Tapaḥ", "Tapasya", "Madhu", "Mādhava", "Śuci", "Śukra",
        "Nabha", "Nabhasya", "Iṣa", "Ūrja", "Saha", "Sahasya"
    )

    override fun getRitucharya(solarMonthNumber: Int): RitucharyaInfo? {
        if (solarMonthNumber < 1 || solarMonthNumber > 12) return null
        val key = monthKeys[solarMonthNumber - 1]
        return data.ritucharya[key]
    }
}
