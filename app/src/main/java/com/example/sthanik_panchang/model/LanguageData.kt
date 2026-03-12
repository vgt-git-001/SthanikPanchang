package com.example.sthanik_panchang.model

import kotlinx.serialization.Serializable

/**
 * Configuration for supported languages and their script capabilities.
 */
enum class LanguageConfig(val code: String, val hasIast: Boolean) {
    SANSKRIT("sa", true),
    HINDI("hi", false),
    MARATHI("mr", false),
    TAMIL("ta", false),
    TELUGU("te", false)
}

/**
 * Container for a language's localization data, matching the JSON structure.
 */
@Serializable
data class LanguageContainer(
    val language: String,
    val native: LanguageData,
    val iast: LanguageData? = null
)

/**
 * Localization strings for a single script.
 */
@Serializable
data class LanguageData(
    val labels: UiLabels,
    val tithis: List<String>,
    val nakshatras: List<String>,
    val yogas: List<String>,
    val karanas: List<String>,
    val varas: List<String>,
    val months: List<String>,
    val solarMonths: List<String> = emptyList(),
    val rashis: List<String>,
    val ritus: List<String>,
    val samvatsaras: List<String>,
    val muhurtas: List<String>,
    val praharas: List<String> = emptyList(),
    val ayanaNames: Map<String, String>,
    val pakshaNames: Map<String, String>,
    val planets: List<String> = emptyList(),
    val vedicStars: List<String> = emptyList(),
    val cardinalPoints: List<String> = emptyList(),
    val digits: String? = null
)
