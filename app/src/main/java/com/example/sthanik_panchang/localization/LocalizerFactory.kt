package com.example.sthanik_panchang.localization

import android.content.Context
import com.example.sthanik_panchang.model.LanguageConfig
import com.example.sthanik_panchang.model.LanguageContainer
import com.example.sthanik_panchang.model.LanguageScript
import com.example.sthanik_panchang.localization.implementations.JsonLocalizer
import com.example.sthanik_panchang.localization.implementations.DefaultLocalizer
import kotlinx.serialization.json.Json
import java.util.concurrent.ConcurrentHashMap

object LocalizerFactory {
    private val json = Json { 
        ignoreUnknownKeys = true 
        coerceInputValues = true
    }

    // Cache to prevent expensive re-parsing of JSON files
    private val cache = ConcurrentHashMap<Pair<LanguageScript, Boolean>, PanchangLocalizer>()

    /**
     * Gets a localizer based on the selected LanguageScript.
     */
    fun getLocalizer(script: LanguageScript, context: Context): PanchangLocalizer {
        val (config, useIast) = when (script) {
            LanguageScript.SANSKRIT_IAST -> LanguageConfig.SANSKRIT to true
            LanguageScript.SANSKRIT_DEVANAGARI -> LanguageConfig.SANSKRIT to false
            LanguageScript.HINDI_DEVANAGARI -> LanguageConfig.HINDI to false
            LanguageScript.MARATHI_DEVANAGARI -> LanguageConfig.MARATHI to false
            LanguageScript.TAMIL -> LanguageConfig.TAMIL to false
            LanguageScript.TELUGU -> LanguageConfig.TELUGU to false
        }

        val cacheKey = script to useIast
        return cache.getOrPut(cacheKey) {
            getLocalizerByConfig(context, config, useIast)
        }
    }

    /**
     * Internal helper to load JSON by LanguageConfig.
     */
    private fun getLocalizerByConfig(context: Context, config: LanguageConfig, useIast: Boolean): PanchangLocalizer {
        return try {
            val fileName = "lang/${config.code}.json"
            val jsonString = context.assets.open(fileName).bufferedReader().use { it.readText() }
            
            val container = json.decodeFromString<LanguageContainer>(jsonString)
            
            // Pick IAST if requested and available, otherwise fallback to native
            val selectedData = if (useIast && container.iast != null) {
                container.iast
            } else {
                container.native
            }
            
            JsonLocalizer(selectedData)
        } catch (e: Exception) {
            e.printStackTrace()
            // Fallback to the hardcoded DefaultLocalizer
            DefaultLocalizer()
        }
    }
}
