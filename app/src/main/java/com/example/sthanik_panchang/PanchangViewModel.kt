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
                    calculatePanchang(location, prefs, uiState.value.selectedDate)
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
                // Auto-refresh only for the "current" view, not if a specific date is selected?
                // Actually, if selectedDate is "now", we should refresh.
                if (Math.abs(uiState.value.selectedDate - System.currentTimeMillis()) < 60000) {
                     calculatePanchang(locationData, uiState.value.preferences, System.currentTimeMillis())
                }
            }
        }
    }

    fun updateSelectedDate(timestamp: Long) {
        _uiState.update { it.copy(selectedDate = timestamp, isLoading = true) }
        val location = uiState.value.location
        if (location != null) {
            calculatePanchang(location, uiState.value.preferences, timestamp)
        } else {
             fetchLocationAndCalculate()
        }
    }

    fun calculatePanchang(locationData: LocationData, prefs: AppPreferences, timestamp: Long) {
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

                val panchang = calculator.calculate(
                    timestamp = timestamp,
                    location = locationData,
                    prefs = prefs,
                    localizer = localizer
                )

                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        location = locationData,
                        sthanikPanchang = panchang,
                        selectedDate = timestamp,
                        error = null
                    )
                }

                scheduleReminders(panchang, prefs)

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
                ), uiState.value.selectedDate)
            } else {
                fetchLocationAndCalculate()
            }
        }
    }

    fun toggleMuhurtaReminder(muhurtaNumber: Int) {
        viewModelScope.launch {
            val currentReminders = uiState.value.preferences.muhurtaReminders.toMutableSet()
            if (currentReminders.contains(muhurtaNumber)) {
                currentReminders.remove(muhurtaNumber)
            } else {
                currentReminders.add(muhurtaNumber)
            }
            preferencesManager.updateMuhurtaReminders(currentReminders)
        }
    }

    private fun scheduleReminders(panchang: SthanikPanchang, prefs: AppPreferences) {
        workManager.cancelAllWorkByTag("muhurta_reminder")
        if (!prefs.notificationEnabled) return
        val currentTime = System.currentTimeMillis()
        panchang.muhurtas.forEach { muhurta ->
            if (prefs.muhurtaReminders.contains(muhurta.number)) {
                val delay = muhurta.startTimeUtc - currentTime
                if (delay > 0) {
                    val workRequest = OneTimeWorkRequestBuilder<MuhurtaReminderWorker>()
                        .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                        .addTag("muhurta_reminder")
                        .setInputData(workDataOf(
                            "muhurta_name" to muhurta.name,
                            "muhurta_number" to muhurta.number
                        ))
                        .build()
                    workManager.enqueueUniqueWork(
                        "muhurta_${muhurta.number}",
                        ExistingWorkPolicy.REPLACE,
                        workRequest
                    )
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        locationManager.stopLocationUpdates()
        refreshJob?.cancel()
        swe.swe_close()
    }
}
