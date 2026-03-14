package com.example.sthanik_panchang

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.example.sthanik_panchang.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException
import java.util.Locale

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class PreferencesManager(private val context: Context) {

    private object PreferencesKeys {
        val AYANAMSA_TYPE = stringPreferencesKey("ayanamsa_type")
        val LUNAR_MONTH_SYSTEM = stringPreferencesKey("lunar_month_system")
        val YEAR_SYSTEM = stringPreferencesKey("year_system")
        val LANGUAGE_SCRIPT = stringPreferencesKey("language_script")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val SHOW_JULIAN_DATE = booleanPreferencesKey("show_julian_date")
        val REMINDERS_JSON = stringPreferencesKey("reminders_json")
        val CUSTOM_COMBINATIONS_JSON = stringPreferencesKey("custom_combinations_json")
        val MANUAL_LOCATION_ENABLED = booleanPreferencesKey("manual_location_enabled")
        val MANUAL_LATITUDE = doublePreferencesKey("manual_latitude")
        val MANUAL_LONGITUDE = doublePreferencesKey("manual_longitude")
        val MANUAL_CITY_NAME = stringPreferencesKey("manual_city_name")
        val SAVED_LOCATIONS_JSON = stringPreferencesKey("saved_locations_json")
        val SELECTED_LOCATION_ID = stringPreferencesKey("selected_location_id")
        val HOME_LOCATION_ID = stringPreferencesKey("home_location_id")
        val HOME_CARD_ORDER = stringPreferencesKey("home_card_order")
        val HIDDEN_CARD_IDS = stringPreferencesKey("hidden_card_ids")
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
            val yearSystem = YearSystem.valueOf(
                preferences[PreferencesKeys.YEAR_SYSTEM] ?: YearSystem.SHAKA.name
            )
            
            val savedScript = preferences[PreferencesKeys.LANGUAGE_SCRIPT]
            val languageScript = if (savedScript != null) {
                LanguageScript.valueOf(savedScript)
            } else {
                getDefaultLanguageScript()
            }

            val notificationsEnabled = preferences[PreferencesKeys.NOTIFICATIONS_ENABLED] ?: true
            val showJulianDate = preferences[PreferencesKeys.SHOW_JULIAN_DATE] ?: false
            
            val remindersJson = preferences[PreferencesKeys.REMINDERS_JSON]
            val reminders = try {
                if (remindersJson != null) {
                    Json.decodeFromString<Map<String, ReminderConfig>>(remindersJson)
                } else {
                    emptyMap()
                }
            } catch (e: Exception) {
                emptyMap()
            }

            val customJson = preferences[PreferencesKeys.CUSTOM_COMBINATIONS_JSON]
            val customCombinations = try {
                if (customJson != null) {
                    Json.decodeFromString<List<CustomCombination>>(customJson)
                } else {
                    emptyList()
                }
            } catch (e: Exception) {
                emptyList()
            }

            val manualLocationEnabled = preferences[PreferencesKeys.MANUAL_LOCATION_ENABLED] ?: false
            val manualLatitude = preferences[PreferencesKeys.MANUAL_LATITUDE] ?: 0.0
            val manualLongitude = preferences[PreferencesKeys.MANUAL_LONGITUDE] ?: 0.0
            val manualCityName = preferences[PreferencesKeys.MANUAL_CITY_NAME]

            val savedLocsJson = preferences[PreferencesKeys.SAVED_LOCATIONS_JSON]
            val savedLocations = try {
                if (savedLocsJson != null) {
                    Json.decodeFromString<List<LocationData>>(savedLocsJson)
                } else {
                    emptyList()
                }
            } catch (e: Exception) {
                emptyList()
            }
            val selectedLocationId = preferences[PreferencesKeys.SELECTED_LOCATION_ID] ?: "current"
            val homeLocationId = preferences[PreferencesKeys.HOME_LOCATION_ID] ?: "current"

            val orderJson = preferences[PreferencesKeys.HOME_CARD_ORDER]
            val homeCardOrder = try {
                if (orderJson != null) {
                    Json.decodeFromString<List<PanchangCardId>>(orderJson)
                } else {
                    listOf(
                        PanchangCardId.VARA_SUMMARY,
                        PanchangCardId.VEDIC_CLOCK,
                        PanchangCardId.TITHI,
                        PanchangCardId.NAKSHATRA,
                        PanchangCardId.YOGA,
                        PanchangCardId.KARANA,
                        PanchangCardId.PRAHARA,
                        PanchangCardId.ALERT_HEALTH,
                        PanchangCardId.MUHURTA,
                        PanchangCardId.SANDHYA_TIMES,
                        PanchangCardId.WESTERN_CALENDAR
                    )
                }
            } catch (e: Exception) {
                listOf(
                    PanchangCardId.VARA_SUMMARY,
                    PanchangCardId.VEDIC_CLOCK,
                    PanchangCardId.TITHI,
                    PanchangCardId.NAKSHATRA,
                    PanchangCardId.YOGA,
                    PanchangCardId.KARANA,
                    PanchangCardId.PRAHARA,
                    PanchangCardId.ALERT_HEALTH,
                    PanchangCardId.MUHURTA,
                    PanchangCardId.SANDHYA_TIMES,
                    PanchangCardId.WESTERN_CALENDAR
                )
            }

            val hiddenJson = preferences[PreferencesKeys.HIDDEN_CARD_IDS]
            val hiddenCardIds = try {
                if (hiddenJson != null) {
                    Json.decodeFromString<List<PanchangCardId>>(hiddenJson)
                } else {
                    emptyList()
                }
            } catch (e: Exception) {
                emptyList()
            }

            AppPreferences(
                ayanamsaType = ayanamsaType,
                lunarMonthSystem = lunarMonthSystem,
                yearSystem = yearSystem,
                languageScript = languageScript,
                notificationEnabled = notificationsEnabled,
                showJulianDate = showJulianDate,
                reminders = reminders,
                customCombinations = customCombinations,
                manualLocationEnabled = manualLocationEnabled,
                manualLatitude = manualLatitude,
                manualLongitude = manualLongitude,
                manualCityName = manualCityName,
                savedLocations = savedLocations,
                selectedLocationId = selectedLocationId,
                homeLocationId = homeLocationId,
                homeCardOrder = homeCardOrder,
                hiddenCardIds = hiddenCardIds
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

    suspend fun updateYearSystem(system: YearSystem) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.YEAR_SYSTEM] = system.name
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

    suspend fun updateReminder(config: ReminderConfig) {
        context.dataStore.edit { preferences ->
            val currentJson = preferences[PreferencesKeys.REMINDERS_JSON]
            val currentMap = try {
                if (currentJson != null) {
                    Json.decodeFromString<Map<String, ReminderConfig>>(currentJson).toMutableMap()
                } else {
                    mutableMapOf()
                }
            } catch (e: Exception) {
                mutableMapOf()
            }
            
            currentMap[config.id] = config
            preferences[PreferencesKeys.REMINDERS_JSON] = Json.encodeToString(currentMap)
        }
    }

    suspend fun saveCustomCombination(combination: CustomCombination) {
        context.dataStore.edit { preferences ->
            val currentJson = preferences[PreferencesKeys.CUSTOM_COMBINATIONS_JSON]
            val currentList = try {
                if (currentJson != null) {
                    Json.decodeFromString<List<CustomCombination>>(currentJson).toMutableList()
                } else {
                    mutableListOf()
                }
            } catch (e: Exception) {
                mutableListOf()
            }
            
            val index = currentList.indexOfFirst { it.id == combination.id }
            if (index != -1) {
                currentList[index] = combination
            } else {
                currentList.add(combination)
            }
            preferences[PreferencesKeys.CUSTOM_COMBINATIONS_JSON] = Json.encodeToString(currentList)
        }
    }

    suspend fun deleteCustomCombination(id: String) {
        context.dataStore.edit { preferences ->
            val currentJson = preferences[PreferencesKeys.CUSTOM_COMBINATIONS_JSON]
            val currentList = try {
                if (currentJson != null) {
                    Json.decodeFromString<List<CustomCombination>>(currentJson).toMutableList()
                } else {
                    mutableListOf()
                }
            } catch (e: Exception) {
                mutableListOf()
            }
            
            currentList.removeAll { it.id == id }
            preferences[PreferencesKeys.CUSTOM_COMBINATIONS_JSON] = Json.encodeToString(currentList)
            
            // Also clean up reminder config
            val remJson = preferences[PreferencesKeys.REMINDERS_JSON]
            if (remJson != null) {
                val remMap = Json.decodeFromString<Map<String, ReminderConfig>>(remJson).toMutableMap()
                remMap.remove(id)
                preferences[PreferencesKeys.REMINDERS_JSON] = Json.encodeToString(remMap)
            }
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

    suspend fun saveLocation(location: LocationData) {
        context.dataStore.edit { preferences ->
            val currentJson = preferences[PreferencesKeys.SAVED_LOCATIONS_JSON]
            val currentList = try {
                if (currentJson != null) {
                    Json.decodeFromString<List<LocationData>>(currentJson).toMutableList()
                } else {
                    mutableListOf()
                }
            } catch (e: Exception) {
                mutableListOf()
            }
            
            if (currentList.none { it.name == location.name }) {
                currentList.add(location)
                preferences[PreferencesKeys.SAVED_LOCATIONS_JSON] = Json.encodeToString(currentList)
            }
        }
    }

    suspend fun deleteLocation(locationName: String) {
        context.dataStore.edit { preferences ->
            val currentJson = preferences[PreferencesKeys.SAVED_LOCATIONS_JSON]
            val currentList = try {
                if (currentJson != null) {
                    Json.decodeFromString<List<LocationData>>(currentJson).toMutableList()
                } else {
                    mutableListOf()
                }
            } catch (e: Exception) {
                mutableListOf()
            }
            
            currentList.removeAll { it.name == locationName }
            preferences[PreferencesKeys.SAVED_LOCATIONS_JSON] = Json.encodeToString(currentList)
            
            if (preferences[PreferencesKeys.SELECTED_LOCATION_ID] == locationName) {
                preferences[PreferencesKeys.SELECTED_LOCATION_ID] = "current"
                preferences[PreferencesKeys.MANUAL_LOCATION_ENABLED] = false
            }
            if (preferences[PreferencesKeys.HOME_LOCATION_ID] == locationName) {
                preferences[PreferencesKeys.HOME_LOCATION_ID] = "current"
                scheduleNotificationSync()
            }
        }
    }

    suspend fun selectLocation(locationId: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.SELECTED_LOCATION_ID] = locationId
            if (locationId == "current") {
                preferences[PreferencesKeys.MANUAL_LOCATION_ENABLED] = false
                preferences.remove(PreferencesKeys.MANUAL_LATITUDE)
                preferences.remove(PreferencesKeys.MANUAL_LONGITUDE)
                preferences.remove(PreferencesKeys.MANUAL_CITY_NAME)
            } else {
                val currentJson = preferences[PreferencesKeys.SAVED_LOCATIONS_JSON]
                val currentList = try {
                    if (currentJson != null) {
                        Json.decodeFromString<List<LocationData>>(currentJson)
                    } else {
                        emptyList()
                    }
                } catch (e: Exception) {
                    emptyList()
                }
                
                val loc = currentList.find { it.name == locationId }
                if (loc != null) {
                    preferences[PreferencesKeys.MANUAL_LOCATION_ENABLED] = true
                    preferences[PreferencesKeys.MANUAL_LATITUDE] = loc.latitude
                    preferences[PreferencesKeys.MANUAL_LONGITUDE] = loc.longitude
                    preferences[PreferencesKeys.MANUAL_CITY_NAME] = loc.name ?: locationId
                } else {
                    // Fallback if not found
                    preferences[PreferencesKeys.SELECTED_LOCATION_ID] = "current"
                    preferences[PreferencesKeys.MANUAL_LOCATION_ENABLED] = false
                }
            }
        }
    }

    suspend fun setHomeLocation(locationId: String) {
        context.dataStore.edit { preferences ->
            val previousHomeLocationId = preferences[PreferencesKeys.HOME_LOCATION_ID] ?: "current"
            if (previousHomeLocationId != locationId) {
                preferences[PreferencesKeys.HOME_LOCATION_ID] = locationId
                scheduleNotificationSync()
            }
        }
    }

    private fun scheduleNotificationSync() {
        // Implementation Detail: Use WorkManager to recalculate all 
        // sunrise-based alarms in the background without blocking the UI.
        com.example.sthanik_panchang.worker.DailyPanchangWorker.enqueue(context)
    }

    suspend fun updateHomeCardOrder(order: List<PanchangCardId>) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.HOME_CARD_ORDER] = Json.encodeToString(order)
        }
    }

    suspend fun updateHiddenCardIds(ids: List<PanchangCardId>) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.HIDDEN_CARD_IDS] = Json.encodeToString(ids)
        }
    }
}
