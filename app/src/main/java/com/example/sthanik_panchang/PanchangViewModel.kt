package com.example.sthanik_panchang

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.*
import com.example.sthanik_panchang.engine.PanchangCalculator
import com.example.sthanik_panchang.engine.LocationManager
import com.example.sthanik_panchang.model.*
import com.example.sthanik_panchang.worker.MuhurtaReminderWorker
import com.example.sthanik_panchang.localization.LocalizerFactory
import swisseph.SweConst
import swisseph.SwissEph
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

class PanchangViewModel(application: Application) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(PanchangUiState())
    val uiState: StateFlow<PanchangUiState> = _uiState.asStateFlow()

    private val swe = SwissEph().apply {
        val assetPath = application.filesDir.absolutePath
        listOf("seas_18.se1", "semo_18.se1", "sepl_18.se1").forEach { fileName ->
            val file = File(application.filesDir, fileName)
            if (!file.exists()) {
                application.assets.open(fileName).use { input ->
                    file.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
            }
        }
        swe_set_ephe_path(assetPath)
    }
    private val locationManager = LocationManager(application, viewModelScope)
    private val preferencesManager = PreferencesManager(application)
    private val workManager = WorkManager.getInstance(application)
    private var refreshJob: Job? = null
    private var lastCalculationDate: Long = 0

    init {
        viewModelScope.launch {
            preferencesManager.preferencesFlow.collectLatest { prefs ->
                _uiState.update { it.copy(preferences = prefs) }
                
                val locationToUse = if (prefs.manualLocationEnabled) {
                    LocationData(prefs.manualLatitude, prefs.manualLongitude)
                } else {
                    uiState.value.location
                }

                locationToUse?.let { location ->
                    calculatePanchang(location, prefs, uiState.value.selectedDate, forceReminders = true)
                }
            }
        }
    }

    fun fetchLocationAndCalculate() {
        val prefs = uiState.value.preferences
        if (prefs.manualLocationEnabled) {
            val manualLocation = LocationData(prefs.manualLatitude, prefs.manualLongitude)
            _uiState.update { it.copy(location = manualLocation, isLoading = false) }
            calculatePanchang(manualLocation, prefs, uiState.value.selectedDate)
            startAutoRefresh(manualLocation)
            return
        }

        _uiState.update { it.copy(isLoading = true) }

        locationManager.getCurrentLocation(
            onSuccess = { locationData ->
                viewModelScope.launch {
                    _uiState.update { it.copy(location = locationData) }
                    calculatePanchang(locationData, uiState.value.preferences, uiState.value.selectedDate)
                    startAutoRefresh(locationData)
                }
            },
            onError = { error ->
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        error = error.message ?: "Location error"
                    )
                }
            }
        )
    }

    private fun startAutoRefresh(locationData: LocationData) {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            while (isActive) {
                delay(60000) // 1 minute
                calculatePanchang(locationData, uiState.value.preferences, uiState.value.selectedDate)
            }
        }
    }

    fun updateSelectedDate(timestamp: Long) {
        _uiState.update { it.copy(selectedDate = timestamp) }
        val location = uiState.value.location
        if (location != null) {
            calculatePanchang(location, uiState.value.preferences, timestamp)
        } else {
             fetchLocationAndCalculate()
        }
    }

    private fun calculatePanchang(
        locationData: LocationData, 
        prefs: AppPreferences, 
        selectedTimestamp: Long,
        forceReminders: Boolean = false
    ) {
        viewModelScope.launch {
            try {
                val iflag = when (prefs.ayanamsaType) {
                    AyanamsaType.RAMAN -> SweConst.SE_SIDM_RAMAN
                    AyanamsaType.KRISHNAMURTI -> SweConst.SE_SIDM_KRISHNAMURTI
                    AyanamsaType.YUKTESHWAR -> SweConst.SE_SIDM_YUKTESHWAR
                    AyanamsaType.LAHIRI_CHITRA -> SweConst.SE_SIDM_LAHIRI
                }
                swe.swe_set_sid_mode(iflag, 0.0, 0.0)

                val localizer = LocalizerFactory.getLocalizer(prefs.languageScript, getApplication())
                val calculator = PanchangCalculator(swe)

                // Always calculate today's panchang
                val todayPanchang = calculator.calculate(
                    timestamp = System.currentTimeMillis(),
                    location = locationData,
                    prefs = prefs,
                    localizer = localizer
                )

                val dateChanged = todayPanchang.date != lastCalculationDate
                lastCalculationDate = todayPanchang.date

                // Calculate selected date panchang
                val isTodaySelected = Math.abs(selectedTimestamp - System.currentTimeMillis()) < 60000
                val selectedPanchang = if (isTodaySelected) todayPanchang else {
                    calculator.calculate(
                        timestamp = selectedTimestamp,
                        location = locationData,
                        prefs = prefs,
                        localizer = localizer
                    )
                }

                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        location = locationData,
                        todayPanchang = todayPanchang,
                        selectedPanchang = selectedPanchang,
                        selectedDate = selectedTimestamp,
                        error = null
                    )
                }

                val isTodayActuallyCalculated = Math.abs(System.currentTimeMillis() - todayPanchang.date) < 86400000 * 2 
                if (isTodayActuallyCalculated) {
                    scheduleReminders(todayPanchang, prefs, locationData.timezoneId, force = forceReminders || dateChanged)
                }

            } catch (e: Exception) {
                Log.e("PanchangViewModel", "Calculation error: ${e.message}")
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        error = e.message ?: "Calculation failed"
                    )
                }
            }
        }
    }

    fun updateAyanamsaType(type: AyanamsaType) {
        viewModelScope.launch { preferencesManager.updateAyanamsaType(type) }
    }

    fun updateLunarMonthSystem(system: LunarMonthSystem) {
        viewModelScope.launch { preferencesManager.updateLunarMonthSystem(system) }
    }

    fun updateLanguageScript(script: LanguageScript) {
        viewModelScope.launch { preferencesManager.updateLanguageScript(script) }
    }

    fun updateNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.updateNotificationsEnabled(enabled) }
    }

    fun updateShowJulianDate(show: Boolean) {
        viewModelScope.launch { preferencesManager.updateShowJulianDate(show) }
    }

    fun updateManualLocation(enabled: Boolean, lat: Double, lon: Double, cityName: String?) {
        viewModelScope.launch { 
            preferencesManager.updateManualLocation(enabled, lat, lon, cityName)
            if (enabled) {
                val location = LocationData(lat, lon)
                _uiState.update { it.copy(location = location) }
                calculatePanchang(location, uiState.value.preferences.copy(
                    manualLocationEnabled = enabled,
                    manualLatitude = lat,
                    manualLongitude = lon,
                    manualCityName = cityName
                ), uiState.value.selectedDate, forceReminders = true)
            } else {
                fetchLocationAndCalculate()
            }
        }
    }

    fun updateReminder(config: ReminderConfig) {
        viewModelScope.launch {
            preferencesManager.updateReminder(config)
        }
    }

    fun saveCustomCombination(combination: CustomCombination) {
        viewModelScope.launch {
            preferencesManager.saveCustomCombination(combination)
        }
    }

    fun deleteCustomCombination(id: String) {
        viewModelScope.launch {
            preferencesManager.deleteCustomCombination(id)
        }
    }

    private fun scheduleReminders(panchang: SthanikPanchang, prefs: AppPreferences, timezoneId: String, force: Boolean = false) {
        if (!prefs.notificationEnabled) {
            workManager.cancelAllWorkByTag("reminder")
            return
        }
        
        val currentTime = System.currentTimeMillis()
        val policy = if (force) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP
        val scheduledIds = mutableSetOf<String>()

        // 1. Muhurtas
        panchang.muhurtas.forEach { muhurta ->
            val id = "muhurta_${muhurta.number}"
            val config = prefs.reminders[id]
            if (config?.isEnabled == true) {
                scheduleWork(id, muhurta.name, muhurta.startTimeUtc, config.leadTimeMinutes, config.alertStyle, currentTime, policy)
                scheduledIds.add(id)
            }
        }

        // 2. Kala (Rahu, Yama, Gulika)
        val kalaList = listOf(
            Triple("kala_rahu", "Rahu Kaalam", panchang.rahuKaalam),
            Triple("kala_yama", "Yamaganda", panchang.yamaganda),
            Triple("kala_gulika", "Gulika Kaalam", panchang.gulikaKaalam)
        )
        kalaList.forEach { (id, name, window) ->
            val config = prefs.reminders[id]
            if (config?.isEnabled == true && window != null) {
                val eventTime = unixTimestampOfLocalTime(window.startTimeLocal, panchang.date, timezoneId)
                scheduleWork(id, name, eventTime, config.leadTimeMinutes, config.alertStyle, currentTime, policy)
                scheduledIds.add(id)
            }
        }

        // 3. Transitions
        val transitions = listOf(
            Triple("change_tithi", "Tithi Transition", panchang.tithi.endTimeUtc),
            Triple("change_nakshatra", "Nakshatra Transition", panchang.nakshatra.endTimeUtc)
        )
        transitions.forEach { (id, name, eventTime) ->
            val config = prefs.reminders[id]
            if (config?.isEnabled == true) {
                scheduleWork(id, name, eventTime, config.leadTimeMinutes, config.alertStyle, currentTime, policy)
                scheduledIds.add(id)
            }
        }

        // 4. Vrats
        val vrats = listOf(
            Triple("vrat_ekadashi", "Ekadashi", if (panchang.sunriseTithiNumber % 15 == 11) panchang.sunrise else 0L),
            Triple("vrat_sankashti", "Sankashti Chaturthi", if (panchang.sunriseTithiNumber == 19) panchang.sunrise else 0L),
            Triple("vrat_purnima", "Purnima", if (panchang.sunriseTithiNumber == 15) panchang.sunrise else 0L),
            Triple("vrat_amavasya", "Amavasya", if (panchang.sunriseTithiNumber == 30) panchang.sunrise else 0L)
        )
        vrats.forEach { (id, name, eventTime) ->
            val config = prefs.reminders[id]
            if (config?.isEnabled == true && eventTime > 0) {
                scheduleWork(id, name, eventTime, config.leadTimeMinutes, config.alertStyle, currentTime, policy)
                scheduledIds.add(id)
            }
        }

        // 5. Custom Combinations
        prefs.customCombinations.forEach { combo ->
            val config = prefs.reminders[combo.id]
            if (config?.isEnabled == true) {
                if (matchesCustomCombination(combo, panchang)) {
                    scheduleWork(combo.id, combo.name, panchang.sunrise, config.leadTimeMinutes, config.alertStyle, currentTime, policy)
                    scheduledIds.add(combo.id)
                }
            }
        }

        // Cleanup disabled reminders
        prefs.reminders.keys.forEach { id ->
            if (id !in scheduledIds) {
                workManager.cancelUniqueWork(id)
            }
        }
    }

    private fun matchesCustomCombination(combo: CustomCombination, panchang: SthanikPanchang): Boolean {
        if (combo.tithi != null && panchang.sunriseTithiNumber != combo.tithi) return false
        if (combo.nakshatra != null && panchang.nakshatra.number != combo.nakshatra) return false
        if (combo.vara != null && panchang.vara.number != combo.vara) return false
        if (combo.month != null && panchang.lunarMonthNumber != combo.month) return false
        if (combo.paksha != null) {
            val isShukla = panchang.sunriseTithiNumber <= 15
            if (combo.paksha == 1 && !isShukla) return false
            if (combo.paksha == 2 && isShukla) return false
        }
        return true
    }

    private fun scheduleWork(
        id: String, 
        name: String, 
        eventTime: Long, 
        leadTime: Int, 
        style: AlertStyle, 
        currentTime: Long,
        policy: ExistingWorkPolicy
    ) {
        val triggerTime = eventTime - (leadTime * 60 * 1000)
        val delay = triggerTime - currentTime
        
        // If trigger time is in the past, but event is still in the future, trigger now if forced
        val shouldTriggerNow = delay < 0 && eventTime > currentTime && policy == ExistingWorkPolicy.REPLACE
        
        if (delay > 0 || shouldTriggerNow) {
            val actualDelay = if (shouldTriggerNow) 0L else delay.coerceAtLeast(0L)
            val workRequest = OneTimeWorkRequestBuilder<MuhurtaReminderWorker>()
                .setInitialDelay(actualDelay, TimeUnit.MILLISECONDS)
                .addTag("reminder")
                .setInputData(workDataOf(
                    "muhurta_name" to name,
                    "alert_style" to style.name
                ))
                .build()
            workManager.enqueueUniqueWork(
                id,
                policy,
                workRequest
            )
        }
    }

    private fun unixTimestampOfLocalTime(timeStr: String, baseDate: Long, timezoneId: String): Long {
        try {
            val zone = ZoneId.of(timezoneId)
            val base = Instant.ofEpochMilli(baseDate).atZone(zone).toLocalDate()
            val formatter = DateTimeFormatter.ofPattern("HH:mm")
            val time = LocalTime.parse(timeStr, formatter)
            return base.atTime(time).atZone(zone).toInstant().toEpochMilli()
        } catch (e: Exception) {
            return 0L
        }
    }

    override fun onCleared() {
        super.onCleared()
        locationManager.stopLocationUpdates()
        refreshJob?.cancel()
        swe.swe_close()
    }
}
