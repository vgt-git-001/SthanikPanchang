package com.example.sthanik_panchang.localization

import android.content.Context
import com.example.sthanik_panchang.localization.implementations.JsonKnowledgeLocalizer
import com.example.sthanik_panchang.model.LanguageScript
import com.example.sthanik_panchang.model.RitucharyaContainer
import kotlinx.serialization.json.Json

object KnowledgeLocalizerFactory {
    private val json = Json { ignoreUnknownKeys = true }

    fun getRitucharyaLocalizer(script: LanguageScript, context: Context): KnowledgeLocalizer {
        val useIast = script == LanguageScript.SANSKRIT_IAST
        return try {
            val jsonString = context.assets.open("knowledge/ritucharya/ayu_sa.json").bufferedReader().use { it.readText() }
            val container = json.decodeFromString<RitucharyaContainer>(jsonString)
            JsonKnowledgeLocalizer(container, useIast)
        } catch (e: Exception) {
            // Fallback or empty implementation if file not found
            object : KnowledgeLocalizer {
                override val ritucharyaLabels = com.example.sthanik_panchang.model.RitucharyaLabels()
                override fun getRitucharya(solarMonthNumber: Int) = null
            }
        }
    }
}
