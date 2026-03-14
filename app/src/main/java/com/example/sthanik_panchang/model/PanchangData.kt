package com.example.sthanik_panchang.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable

@Serializable
@Parcelize
data class LocationData(
    val latitude: Double,
    val longitude: Double,
    val altitude: Double = 0.0,
    val timezoneId: String? = null,
    val name: String? = null
) : Parcelable

@Serializable
@Parcelize
data class PanchangElement(
    val number: Int,
    val name: String,
    val progress: Double, // 0.0 to 1.0
    val endTimeUtc: Long, // Unix timestamp in UTC
    val endTimeLocal: String, // Formatted local time
    val durationMinutes: Double
) : Parcelable

@Serializable
@Parcelize
data class Muhurta(
    val number: Int,
    val name: String,
    val startTimeUtc: Long,
    val endTimeUtc: Long,
    val startTimeLocal: String,
    val endTimeLocal: String,
    val isCurrent: Boolean
) : Parcelable

@Serializable
@Parcelize
data class Prahara(
    val number: Int,
    val name: String,
    val startTimeUtc: Long,
    val endTimeUtc: Long,
    val startTimeLocal: String,
    val endTimeLocal: String,
    val progress: Double,
    val isCurrent: Boolean
) : Parcelable

@Serializable
@Parcelize
data class TimeWindow(
    val name: String,
    val startTimeLocal: String,
    val endTimeLocal: String
) : Parcelable

@Serializable
@Parcelize
data class PlanetPosition(
    val planetId: Int,
    val planetName: String,
    val rashiName: String,
    val degrees: Int,
    val minutes: Int,
    val seconds: Int,
    val longitude: Double,
    val latitude: Double,
    val distance: Double,
    val longitudeSpeed: Double,
    val formattedLongitude: String, // DD° MM' SS"
    val degreesInRashi: String, // e.g. "14° 22'"
    val nakshatraName: String,
    val pada: Int,
    val isRetrograde: Boolean = false
) : Parcelable

@Serializable
@Parcelize
data class VedicTime(
    val ghati: Int,
    val pala: Int,
    val vipala: Int,
    val formatted: String // Ghati : Pala : Vipala
) : Parcelable

@Serializable
@Parcelize
data class SkyViewData(
    val planetSkyPositions: List<PlanetSkyPosition> = emptyList(),
    val skyMarkers: List<SkyMarker> = emptyList(),
    val cardinalPoints: List<String> = emptyList()
) : Parcelable

@Serializable
@Parcelize
data class SthanikPanchang(
    val date: Long, // Unix timestamp at 00:00 local time
    val julianDate: Double = 0.0,
    val gmst: Double = 0.0,
    val deltaT: Double = 0.0,
    val sunrise: Long, // Unix timestamp UTC
    val sunset: Long, // Unix timestamp UTC
    val madhyahna: Long = 0L,
    val madhyaratri: Long = 0L,
    val moonrise: Long?,
    val moonset: Long?,
    val dayDuration: String = "", // Formatted HH:mm or Ghati:Pala
    val nightDuration: String = "",
    val tithi: PanchangElement,
    val nakshatra: PanchangElement,
    val yoga: PanchangElement,
    val karana: PanchangElement,
    val vara: PanchangElement, // Weekday
    val paksha: String,
    val lunarMonth: String,
    val lunarMonthNumber: Int = 0,
    val isAdhika: Boolean = false,
    val solarMonth: String = "", // Suśruta Saṃhitā Solar Month
    val solarMonthNumber: Int = 0,
    val ritu: String,
    val ayana: String,
    val shakaSamvat: Int = 0,
    val vikramSamvat: Int = 0,
    val samvatsara: String = "", // Displays Samvatsara based on chosen Era
    val shakaSamvatsaraName: String = "",
    val vikramSamvatsaraName: String = "",
    val sunriseTithiName: String = "",
    val sunriseTithiNumber: Int = 0,
    val sunrisePaksha: String = "",
    val sunRashi: String,
    val moonRashi: String,
    val muhurtas: List<Muhurta> = emptyList(),
    val praharas: List<Prahara> = emptyList(),
    val currentPrahara: Prahara? = null,
    val abhijitMuhurta: TimeWindow? = null,
    val rahuKaalam: TimeWindow? = null,
    val yamaganda: TimeWindow? = null,
    val gulikaKaalam: TimeWindow? = null,
    val pratahSandhya: TimeWindow? = null,
    val sayamSandhya: TimeWindow? = null,
    val vedicTime: VedicTime? = null,
    val sankranti: TimeWindow? = null,
    val varaTransits: List<PlanetTransit> = emptyList(),
    val julianTransits: List<PlanetTransit> = emptyList(),
    val planetPositions: List<PlanetPosition> = emptyList(),
    val sunrisePlanetPositions: List<PlanetPosition> = emptyList(), // Added for Vara-based summary
    val planetSkyPositions: List<PlanetSkyPosition> = emptyList(), // Added for Canvas Sky View
    val skyMarkers: List<SkyMarker> = emptyList(), // Rashi/Nakshatra markers
    val cardinalPoints: List<String> = emptyList(), // Localized cardinal points for Sky View
    val labels: UiLabels = UiLabels(), // Added for translations
    val isCalculated: Boolean = false
) : Parcelable

@Serializable
@Parcelize
data class UiLabels(
    val appTitle: String = "Sthanik Panchang",
    val sunrise: String = "Sunrise",
    val sunset: String = "Sunset",
    val moonrise: String = "Moonrise",
    val moonset: String = "Moonset",
    val madhyahna: String = "Madhyāhna",
    val madhyaratri: String = "Madhyarātri",
    val dinamana: String = "Dinamānam",
    val ratrimana: String = "Rātrimānam",
    val tithi: String = "Tithi",
    val nakshatra: String = "Nakshatra",
    val yoga: String = "Yoga",
    val karana: String = "Karana",
    val vara: String = "Vara",
    val masa: String = "Masa",
    val solarMasa: String = "Solar Masa",
    val paksha: String = "Paksha",
    val ritu: String = "Ritu",
    val ayana: String = "Ayana",
    val sunRashi: String = "Sun Rashi",
    val moonRashi: String = "Moon Rashi",
    val abhijitMuhurta: String = "Abhijit Muhurta",
    val rahuKaalam: String = "Rahu Kaalam",
    val yamaganda: String = "Yamaganda",
    val gulikaKaalam: String = "Gulika Kaalam",
    val pratahSandhya: String = "Prātaḥ Sandhyā",
    val sayamSandhya: String = "Sāyaṃ Sandhyā",
    val vedicClock: String = "Vedic Clock",
    val ghati: String = "Ghati",
    val pala: String = "Pala",
    val vipala: String = "Vipala",
    val kalaCalculation: String = "Kala Calculation",
    val lunarInfo: String = "Lunar Info",
    val currentMuhurta: String = "Current Muhurta",
    val currentPrahara: String = "Current Prahara",
    val endsAt: String = "Ends: %s",
    val adhika: String = "Adhika",
    val sankranti: String = "Sankranti",
    val reminders: String = "Reminders",
    val muhurtaReminders: String = "Muhurta Reminders",
    val tithiReminders: String = "Tithi Reminders",
    val shaka: String = "Shaka",
    val vikram: String = "Vikram",
    val samvatsara: String = "Samvatsara",
    val gregorianDate: String = "Gregorian Date",
    val rashiPravesha: String = "Rashi Pravesha",
    val astronomicalData: String = "Astronomical Data",
    val planetsSummary: String = "Planet Positions",
    val zenith: String = "Zenith (Khamadhya)",
    val nadir: String = "Nadir (Adhaswastik)",
    val sunMoonDetails: String = "Sun & Moon Details",
    val kalaDetails: String = "Kala (Rahu, Yama, Gulika)",
    val ayanaRituDetails: String = "Ayana & Ritu",
    val varaDetails: String = "Vara & Samvat Details"
) : Parcelable

@Serializable
@Parcelize
data class ReminderConfig(
    val id: String,
    val isEnabled: Boolean = false,
    val alertStyle: AlertStyle = AlertStyle.NOTIFICATION,
    val leadTimeMinutes: Int = 0
) : Parcelable

@Serializable
@Parcelize
data class CustomCombination(
    val id: String,
    val name: String,
    val tithi: Int? = null,
    val nakshatra: Int? = null,
    val vara: Int? = null,
    val yoga: Int? = null,
    val karana: Int? = null,
    val month: Int? = null,
    val paksha: Int? = null // 1 for Shukla, 2 for Krishna
) : Parcelable

@Serializable
enum class AlertStyle {
    NOTIFICATION,
    ALARM
}

@Serializable
enum class PanchangCardId {
    VARA_SUMMARY,
    VEDIC_CLOCK,
    SUBHASHITA,
    TITHI,
    NAKSHATRA,
    YOGA,
    KARANA,
    PRAHARA,
    PLANETS_SUMMARY,
    MUHURTA,
    SANDHYA_TIMES,
    WESTERN_CALENDAR,
    ALERT_HEALTH,
    SKY_VIEW,
    SUN_MOON_SUMMARY,
    KALA_SUMMARY,
    AYANA_RITU_SUMMARY,
    RITUCHARYA,
    KRISHI
}

@Serializable
@Parcelize
data class AppPreferences(
    val ayanamsaType: AyanamsaType = AyanamsaType.LAHIRI_CHITRA,
    val lunarMonthSystem: LunarMonthSystem = LunarMonthSystem.AMANTA,
    val yearSystem: YearSystem = YearSystem.SHAKA,
    val languageScript: LanguageScript = LanguageScript.SANSKRIT_IAST,
    val notificationEnabled: Boolean = true,
    val showJulianDate: Boolean = false,
    val reminders: Map<String, ReminderConfig> = emptyMap(),
    val customCombinations: List<CustomCombination> = emptyList(),
    val manualLocationEnabled: Boolean = false,
    val manualLatitude: Double = 0.0,
    val manualLongitude: Double = 0.0,
    val manualCityName: String? = null,
    val savedLocations: List<LocationData> = emptyList(),
    val selectedLocationId: String? = "current",
    val homeLocationId: String = "current",
    val isPremium: Boolean = false,
    val homeCardOrder: List<PanchangCardId> = listOf(
        PanchangCardId.VARA_SUMMARY,
        PanchangCardId.VEDIC_CLOCK,
        PanchangCardId.SUBHASHITA,
        PanchangCardId.SUN_MOON_SUMMARY,
        PanchangCardId.KALA_SUMMARY,
        PanchangCardId.AYANA_RITU_SUMMARY,
        PanchangCardId.RITUCHARYA,
        PanchangCardId.TITHI,
        PanchangCardId.NAKSHATRA,
        PanchangCardId.YOGA,
        PanchangCardId.KARANA,
        PanchangCardId.PRAHARA,
        PanchangCardId.PLANETS_SUMMARY,
        PanchangCardId.SKY_VIEW,
        PanchangCardId.ALERT_HEALTH,
        PanchangCardId.MUHURTA,
        PanchangCardId.SANDHYA_TIMES,
        PanchangCardId.WESTERN_CALENDAR,
        PanchangCardId.KRISHI
    ),
    val hiddenCardIds: List<PanchangCardId> = emptyList()
) : Parcelable

@Serializable
enum class AyanamsaType {
    LAHIRI_CHITRA, // Chitra Paksha (Default)
    RAMAN,        // Raman Ayanamsa
    KRISHNAMURTI, // Krishnamurti Ayanamsa
    YUKTESHWAR    // Yukteshwar Ayanamsa
}

@Serializable
enum class LunarMonthSystem {
    AMANTA,     // Month ends at Amavasya (New Moon)
    PURNIMANTA  // Month ends at Purnima (Full Moon)
}

@Serializable
enum class YearSystem {
    SHAKA,
    VIKRAM
}

@Serializable
enum class LanguageScript {
    SANSKRIT_IAST,
    SANSKRIT_DEVANAGARI,
    HINDI_DEVANAGARI,
    MARATHI_DEVANAGARI,
    TAMIL,
    TELUGU
}

enum class SettingsDialogType {
    LOCATION,
    LANGUAGE,
    CALCULATION,
    NOTIFICATIONS,
    JULIAN_DETAIL,
    PLANETS_DETAIL,
    CUSTOMIZE_HOME,
    SUN_MOON_DETAIL,
    KALA_DETAIL,
    VARA_DETAIL,
    SUBHASHITA_DETAIL,
    RITU_DETAIL,
    KRISHI_DETAIL
}

enum class NotificationCategory {
    DAILY_MUHURTAS,
    PANCHANG_CHANGES,
    VRATS_FESTIVALS,
    CUSTOM
}
