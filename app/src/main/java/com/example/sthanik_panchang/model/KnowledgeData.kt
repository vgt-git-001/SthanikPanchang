package com.example.sthanik_panchang.model

import kotlinx.serialization.Serializable

@Serializable
data class RitucharyaInfo(
    val dosa: String,
    val ahara: String,
    val vihara: String,
    val varjya: String
)

@Serializable
data class RitucharyaLabels(
    val ritucharya: String = "Ritucharya",
    val dosa: String = "Dosa",
    val ahara: String = "Ahara",
    val vihara: String = "Vihara",
    val varjya: String = "Varjya"
)

@Serializable
data class SubhashitaLabels(
    val title: String = "Subhashita",
    val source: String = "Source",
    val anvaya: String = "Anvaya",
    val translation: String = "Translation"
)

@Serializable
data class RitucharyaData(
    val ritucharyaLabels: RitucharyaLabels,
    val ritucharya: Map<String, RitucharyaInfo>
)

@Serializable
data class RitucharyaContainer(
    val native: RitucharyaData,
    val iast: RitucharyaData? = null
)

@Serializable
data class SubhashitaContainer(
    val labels: Map<String, SubhashitaLabels>,
    val items: List<Subhashita>
)

@Serializable
data class KrishiSolarData(
    val krishi_ritu_guidelines: List<KrishiRituGuideline>
)

@Serializable
data class KrishiRituGuideline(
    val ritu: String,
    val months: List<String>,
    val krishi: List<String>
)

@Serializable
data class KrishiLunarData(
    val moon_based_krishi: MoonBasedKrishi
)

@Serializable
data class MoonBasedKrishi(
    val paksha_rules: PakshaRules,
    val tithi_rules: TithiRules,
    val purnima_rules: List<String>,
    val amavasya_rules: List<String>
)

@Serializable
data class PakshaRules(
    val shukla_paksha: List<String>,
    val krishna_paksha: List<String>
)

@Serializable
data class TithiRules(
    val avoid_tithis: List<String>,
    val favorable_tithis: List<String>
)

@Serializable
data class KrishiNakshatraData(
    val nakshatra_rules: Map<String, List<String>> = emptyMap()
)

@Serializable
data class KrishiLabels(
    val title: String = "Krishi",
    val rituGuidelines: String = "Ritu Guidelines",
    val lunarRules: String = "Lunar Rules",
    val nakshatraRules: String = "Nakshatra Rules",
    val paksha: String = "Paksha",
    val tithi: String = "Tithi",
    val favorable: String = "Favorable",
    val avoid: String = "Avoid"
)
