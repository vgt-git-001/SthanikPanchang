package com.example.sthanik_panchang

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.example.sthanik_panchang.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.util.Locale

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class PreferencesManager(private val context: Context) {

    private object PreferencesKeys {
        val AYANAMSA_TYPE = stringPreferencesKey("ayanamsa_type")
        val LUNAR_MONTH_SYSTEM = stringPreferencesKey("lunar_month_system")
        val LANGUAGE_SCRIPT = stringPreferencesKey("language_script")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val SHOW_JULIAN_DATE = booleanPreferencesKey("show_julian_date")
        val MUHURTA_REMINDERS = stringSetPreferencesKey("muhurta_reminders")
        val MANUAL_LOCATION_ENABLED = booleanPreferencesKey("manual_location_enabled")
        val MANUAL_LATITUDE = doublePreferencesKey("manual_latitude")
        val MANUAL_LONGITUDE = doublePreferencesKey("manual_longitude")
        val MANUAL_CITY_NAME = stringPreferencesKey("manual_city_name")
    }

    private fun getDefaultLanguageScript(): LanguageScript {
        val locale = Locale.getDefault()
        return when (locale.language) {
            "hi" -> LanguageScript.HINDI_DEVANAGARI
            "mr" -> LanguageScript.MARATHI_DEVANAGARI
            "ta" -> LanguageScript.TAMIL
            "sa" -> LanguageScript.SANSKRIT_DEVANAGARI
            else -> LanguageScript.SANSKRIT_IAST
        }
    }

    val preferencesFlow: Flow<AppPreferences> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            val ayanamsaType = AyanamsaType.valueOf(
                preferences[PreferencesKeys.AYANAMSA_TYPE] ?: AyanamsaType.LAHIRI_CHITRA.name
            )
            val lunarMonthSystem = LunarMonthSystem.valueOf(
                preferences[PreferencesKeys.LUNAR_MONTH_SYSTEM] ?: LunarMonthSystem.AMANTA.name
            )
            
            val savedScript = preferences[PreferencesKeys.LANGUAGE_SCRIPT]
            val languageScript = if (savedScript != null) {
                LanguageScript.valueOf(savedScript)
            } else {
                getDefaultLanguageScript()
            }

            val notificationsEnabled = preferences[PreferencesKeys.NOTIFICATIONS_ENABLED] ?: true
            val showJulianDate = preferences[PreferencesKeys.SHOW_JULIAN_DATE] ?: false
            val muhurtaReminders = preferences[PreferencesKeys.MUHURTA_REMINDERS]?.map { it.toInt() }?.toSet() ?: emptySet()

            val manualLocationEnabled = preferences[PreferencesKeys.MANUAL_LOCATION_ENABLED] ?: false
            val manualLatitude = preferences[PreferencesKeys.MANUAL_LATITUDE] ?: 0.0
            val manualLongitude = preferences[PreferencesKeys.MANUAL_LONGITUDE] ?: 0.0
            val manualCityName = preferences[PreferencesKeys.MANUAL_CITY_NAME]

            AppPreferences(
                ayanamsaType = ayanamsaType,
                lunarMonthSystem = lunarMonthSystem,
                languageScript = languageScript,
                notificationEnabled = notificationsEnabled,
                showJulianDate = showJulianDate,
                muhurtaReminders = muhurtaReminders,
                manualLocationEnabled = manualLocationEnabled,
                manualLatitude = manualLatitude,
                manualLongitude = manualLongitude,
                manualCityName = manualCityName
            )
        }

    suspend fun updateAyanamsaType(ayanamsaType: AyanamsaType) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.AYANAMSA_TYPE] = ayanamsaType.name
        }
    }

    suspend fun updateLunarMonthSystem(system: LunarMonthSystem) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.LUNAR_MONTH_SYSTEM] = system.name
        }
    }

    suspend fun updateLanguageScript(script: LanguageScript) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.LANGUAGE_SCRIPT] = script.name
        }
    }

    suspend fun updateNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.NOTIFICATIONS_ENABLED] = enabled
        }
    }

    suspend fun updateShowJulianDate(show: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.SHOW_JULIAN_DATE] = show
        }
    }

    suspend fun updateMuhurtaReminders(reminders: Set<Int>) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.MUHURTA_REMINDERS] = reminders.map { it.toString() }.toSet()
        }
    }

    suspend fun updateManualLocation(enabled: Boolean, lat: Double, lon: Double, cityName: String?) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.MANUAL_LOCATION_ENABLED] = enabled
            preferences[PreferencesKeys.MANUAL_LATITUDE] = lat
            preferences[PreferencesKeys.MANUAL_LONGITUDE] = lon
            if (cityName != null) {
                preferences[PreferencesKeys.MANUAL_CITY_NAME] = cityName
            } else {
                preferences.remove(PreferencesKeys.MANUAL_CITY_NAME)
            }
        }
    }
}
