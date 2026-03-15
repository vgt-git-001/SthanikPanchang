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
import com.example.sthanik_panchang.localization.KnowledgeLocalizerFactory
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
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException

class PanchangViewModel(application: Application) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(PanchangUiState())
    val uiState: StateFlow<PanchangUiState> = _uiState.asStateFlow()

    private val swe = SwissEph()
    private val locationManager = LocationManager(application, viewModelScope)
    private val preferencesManager = PreferencesManager(application)
    private val workManager = WorkManager.getInstance(application)
    private var refreshJob: Job? = null
    private var lastFullCalculationTime: Long = 0
    private var lastReminderScheduleTime: Long = 0
    private var lastCalculationDate: Long = 0
    
    private var panchangCalculationJob: Job? = null
    private var skyCalculationJob: Job? = null
    private val calculator = PanchangCalculator(swe)

    private var subhashitaContainer: SubhashitaContainer? = null
    private val json = Json { ignoreUnknownKeys = true }

    init {
        // Initialize Ephemeris Files and Localizers in background
        viewModelScope.launch(Dispatchers.IO) {
            try {
                loadSubhashitas()
                loadKrishiData()
                val assetPath = getApplication<Application>().filesDir.absolutePath
                val filesToCopy = listOf("seas_18.se1", "semo_18.se1", "sepl_18.se1")
                
                filesToCopy.forEach { fileName ->
                    val file = File(getApplication<Application>().filesDir, fileName)
                    if (!file.exists() || file.length() < 1000) {
                        getApplication<Application>().assets.open(fileName).use { input ->
                            FileOutputStream(file).use { output ->
                                input.copyTo(output)
                            }
                        }
                    }
                }
                
                synchronized(swe) {
                    swe.swe_set_ephe_path(assetPath)
                }
                
                preferencesManager.preferencesFlow.collectLatest { prefs ->
                    val oldPrefs = _uiState.value.preferences
                    
                    // Pre-load localizers in background thread
                    val kl = KnowledgeLocalizerFactory.getRitucharyaLocalizer(prefs.languageScript, getApplication())
                    val pl = LocalizerFactory.getLocalizer(prefs.languageScript, getApplication())
                    
                    _uiState.update { it.copy(
                        preferences = prefs,
                        knowledgeLocalizer = kl,
                        panchangLocalizer = pl
                    ) }

                    updateSubhashitaLabels(prefs.languageScript)

                    if (oldPrefs.selectedLocationId != prefs.selectedLocationId || 
                        oldPrefs.ayanamsaType != prefs.ayanamsaType || 
                        oldPrefs.lunarMonthSystem != prefs.lunarMonthSystem ||
                        oldPrefs.languageScript != prefs.languageScript) {
                        refreshWithSelectedLocation()
                    } else if (uiState.value.todayPanchang == null) {
                        refreshWithSelectedLocation()
                    }
                }
            } catch (e: Exception) {
                Log.e("PanchangViewModel", "Initialization error: ${e.message}")
            }
        }
    }

    private fun loadSubhashitas() {
        try {
            val jsonString = getApplication<Application>().assets.open("knowledge/subhashitas/subhashitani.json").bufferedReader().use { it.readText() }
            subhashitaContainer = json.decodeFromString(jsonString)
            updateDailySubhashita()
        } catch (e: Exception) {
            Log.e("PanchangViewModel", "Error loading subhashitas: ${e.message}")
        }
    }

    private fun loadKrishiData() {
        try {
            val solarJson = getApplication<Application>().assets.open("knowledge/krishi/krishi_solar_data.json").bufferedReader().use { it.readText() }
            val lunarJson = getApplication<Application>().assets.open("knowledge/krishi/krishi_lunar_data.json").bufferedReader().use { it.readText() }
            val nakshatraJson = try {
                getApplication<Application>().assets.open("knowledge/krishi/krishi_nakshatra_data.json").bufferedReader().use { it.readText() }
            } catch (e: Exception) { "{}" }

            val solarData: KrishiSolarData = json.decodeFromString(solarJson)
            val lunarData: KrishiLunarData = json.decodeFromString(lunarJson)
            val nakshatraData: KrishiNakshatraData = if (nakshatraJson.isBlank() || nakshatraJson == "") KrishiNakshatraData() else json.decodeFromString(nakshatraJson)

            _uiState.update { it.copy(
                krishiSolarData = solarData,
                krishiLunarData = lunarData,
                krishiNakshatraData = nakshatraData
            ) }
        } catch (e: Exception) {
            Log.e("PanchangViewModel", "Error loading Krishi data: ${e.message}")
        }
    }

    private fun updateDailySubhashita() {
        val container = subhashitaContainer ?: return
        if (container.items.isEmpty()) return
        val dayOfYear = LocalDate.now().dayOfYear
        val subhashita = container.items[dayOfYear % container.items.size]
        _uiState.update { it.copy(subhashita = subhashita) }
    }

    private fun updateSubhashitaLabels(script: LanguageScript) {
        val container = subhashitaContainer ?: return
        val langKey = when (script) {
            LanguageScript.SANSKRIT_IAST -> "en"
            LanguageScript.SANSKRIT_DEVANAGARI -> "sa"
            LanguageScript.HINDI_DEVANAGARI -> "hi"
            LanguageScript.MARATHI_DEVANAGARI -> "mr"
            LanguageScript.TAMIL -> "ta"
            LanguageScript.TELUGU -> "te"
        }
        val labels = container.labels[langKey] ?: container.labels["en"]
        _uiState.update { it.copy(subhashitaLabels = labels) }
    }

    fun refreshWithSelectedLocation() {
        val prefs = _uiState.value.preferences
        if (prefs.selectedLocationId == "current") {
            fetchLocationAndCalculate()
        } else {
            val savedLoc = prefs.savedLocations.find { it.name == prefs.selectedLocationId }
            if (savedLoc != null) {
                viewModelScope.launch {
                    _uiState.update { it.copy(location = savedLoc, isLoading = false) }
                    val now = System.currentTimeMillis()
                    val isLive = Math.abs(_uiState.value.selectedDate - now) < 60000
                    val targetTime = if (isLive) now else _uiState.value.selectedDate
                    
                    calculatePanchang(savedLoc, prefs, targetTime, forceReminders = true)
                    startAutoRefresh(savedLoc)
                }
            }
        }
    }

    fun fetchLocationAndCalculate() {
        val prefs = uiState.value.preferences
        _uiState.update { it.copy(isLoading = true) }

        locationManager.getCurrentLocation(
            onSuccess = { locationData ->
                viewModelScope.launch {
                    _uiState.update { it.copy(location = locationData) }
                    val now = System.currentTimeMillis()
                    val isLive = Math.abs(_uiState.value.selectedDate - now) < 60000
                    val targetTime = if (isLive) now else _uiState.value.selectedDate
                    
                    calculatePanchang(locationData, uiState.value.preferences, targetTime, forceReminders = true)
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
                val now = System.currentTimeMillis()
                // Only auto-calculate "now" if we are already very close to "now" (live mode)
                val isLive = Math.abs(_uiState.value.selectedDate - now) < 60000
                
                if (isLive && now - lastFullCalculationTime >= 60000) {
                    calculatePanchang(locationData, uiState.value.preferences, now)
                }
                
                delay(10000) 
            }
        }
    }

    fun updateSelectedDate(timestamp: Long) {
        val timezoneId = uiState.value.location?.timezoneId ?: "Asia/Kolkata"
        val zone = try { ZoneId.of(timezoneId) } catch (e: Exception) { ZoneId.of("Asia/Kolkata") }
        val date = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()
        val normalizedTimestamp = date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        updateSelectedDateTime(normalizedTimestamp)
    }

    fun updateSelectedDateTime(timestamp: Long) {
        _uiState.update { it.copy(selectedDate = timestamp) }
        val location = uiState.value.location
        if (location != null) {
            calculatePanchang(location, uiState.value.preferences, timestamp)
        }
    }

    fun updateSkyViewTime(timestamp: Long) {
        _uiState.update { it.copy(selectedDate = timestamp) }
        val location = uiState.value.location ?: return
        val prefs = uiState.value.preferences
        
        skyCalculationJob?.cancel()
        skyCalculationJob = viewModelScope.launch(Dispatchers.Default) {
            try {
                val localizer = LocalizerFactory.getLocalizer(prefs.languageScript, getApplication())
                val skyData = synchronized(swe) {
                    calculator.calculateSkyOnly(timestamp, location, localizer)
                }
                withContext(Dispatchers.Main) {
                    _uiState.update { it.copy(skyViewData = skyData) }
                }
            } catch (e: Exception) {
                Log.e("PanchangViewModel", "Sky calculation error: ${e.message}")
            }
        }
    }

    private fun calculatePanchang(
        locationData: LocationData, 
        prefs: AppPreferences, 
        selectedTimestamp: Long,
        forceReminders: Boolean = false
    ) {
        panchangCalculationJob?.cancel()
        panchangCalculationJob = viewModelScope.launch(Dispatchers.Default) {
            try {
                val tzString = locationData.timezoneId ?: "Asia/Kolkata"
                val zoneId = try { ZoneId.of(tzString) } catch (e: Exception) { ZoneId.of("Asia/Kolkata") }
                val validatedLocation = locationData.copy(timezoneId = zoneId.id)
                val localizer = LocalizerFactory.getLocalizer(prefs.languageScript, getApplication())
                
                val todayPanchang: SthanikPanchang
                val selectedPanchang: SthanikPanchang
                val now = System.currentTimeMillis()

                synchronized(swe) {
                    val iflag = when (prefs.ayanamsaType) {
                        AyanamsaType.RAMAN -> SweConst.SE_SIDM_RAMAN
                        AyanamsaType.KRISHNAMURTI -> SweConst.SE_SIDM_KRISHNAMURTI
                        AyanamsaType.YUKTESHWAR -> SweConst.SE_SIDM_YUKTESHWAR
                        AyanamsaType.LAHIRI_CHITRA -> SweConst.SE_SIDM_LAHIRI
                    }
                    swe.swe_set_sid_mode(iflag, 0.0, 0.0)
                    
                    todayPanchang = calculator.calculate(now, validatedLocation, prefs, localizer)

                    val isVeryCloseToNow = Math.abs(selectedTimestamp - now) < 5000
                    selectedPanchang = if (isVeryCloseToNow) {
                        todayPanchang 
                    } else {
                        calculator.calculate(selectedTimestamp, validatedLocation, prefs, localizer)
                    }
                }

                // Update Ritucharya based on today's solar month
                val kl = _uiState.value.knowledgeLocalizer
                val ritucharya = kl?.getRitucharya(todayPanchang.solarMonthNumber)

                val dateChanged = todayPanchang.date != lastCalculationDate
                lastCalculationDate = todayPanchang.date
                if (Math.abs(selectedTimestamp - now) < 60000) {
                    lastFullCalculationTime = now
                }

                if (dateChanged) {
                    updateDailySubhashita()
                }

                withContext(Dispatchers.Main) {
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            location = validatedLocation,
                            todayPanchang = todayPanchang,
                            selectedPanchang = selectedPanchang,
                            selectedDate = selectedTimestamp,
                            ritucharyaInfo = ritucharya,
                            skyViewData = SkyViewData(
                                planetSkyPositions = selectedPanchang.planetSkyPositions,
                                skyMarkers = selectedPanchang.skyMarkers,
                                cardinalPoints = selectedPanchang.cardinalPoints
                            ),
                            error = null
                        )
                    }
                }

                if (prefs.homeLocationId == prefs.selectedLocationId || prefs.homeLocationId == "current") {
                    if (Math.abs(now - todayPanchang.date) < 86400000 * 2) {
                        val shouldSchedule = forceReminders || dateChanged || (now - lastReminderScheduleTime > 600000)
                        if (shouldSchedule) {
                            scheduleReminders(todayPanchang, prefs, zoneId.id, force = forceReminders || dateChanged)
                            lastReminderScheduleTime = now
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("PanchangViewModel", "Calculation error: ${e.message}")
                withContext(Dispatchers.Main) {
                    _uiState.update { state ->
                        state.copy(isLoading = false, error = e.message ?: "Calculation failed")
                    }
                }
            }
        }
    }

    private fun isSameDay(t1: Long, t2: Long, tz: String): Boolean {
        val zone = try { ZoneId.of(tz) } catch (e: Exception) { ZoneId.of("Asia/Kolkata") }
        return Instant.ofEpochMilli(t1).atZone(zone).toLocalDate() == Instant.ofEpochMilli(t2).atZone(zone).toLocalDate()
    }

    fun updateAyanamsaType(type: AyanamsaType) { viewModelScope.launch { preferencesManager.updateAyanamsaType(type) } }
    fun updateLunarMonthSystem(system: LunarMonthSystem) { viewModelScope.launch { preferencesManager.updateLunarMonthSystem(system) } }
    fun updateYearSystem(system: YearSystem) { viewModelScope.launch { preferencesManager.updateYearSystem(system) } }
    fun updateLanguageScript(script: LanguageScript) { viewModelScope.launch { preferencesManager.updateLanguageScript(script) } }
    fun updateNotificationsEnabled(enabled: Boolean) { viewModelScope.launch { preferencesManager.updateNotificationsEnabled(enabled) } }
    fun updateShowJulianDate(show: Boolean) { viewModelScope.launch { preferencesManager.updateShowJulianDate(show) } }
    fun saveLocation(location: LocationData) { viewModelScope.launch { preferencesManager.saveLocation(location) } }
    fun deleteLocation(locationName: String) { viewModelScope.launch { preferencesManager.deleteLocation(locationName) } }
    fun selectLocation(locationId: String) { viewModelScope.launch { preferencesManager.selectLocation(locationId) } }
    fun setHomeLocation(locationId: String) { viewModelScope.launch { preferencesManager.setHomeLocation(locationId) } }
    fun updateReminder(config: ReminderConfig) { viewModelScope.launch { preferencesManager.updateReminder(config) } }
    fun saveCustomCombination(combination: CustomCombination) { viewModelScope.launch { preferencesManager.saveCustomCombination(combination) } }
    fun deleteCustomCombination(id: String) { viewModelScope.launch { preferencesManager.deleteCustomCombination(id) } }
    fun updateHomeCardOrder(order: List<PanchangCardId>) { viewModelScope.launch { preferencesManager.updateHomeCardOrder(order) } }
    fun updateHiddenCardIds(ids: List<PanchangCardId>) { viewModelScope.launch { preferencesManager.updateHiddenCardIds(ids) } }

    private fun scheduleReminders(panchang: SthanikPanchang, prefs: AppPreferences, timezoneId: String, force: Boolean = false) {
        if (!prefs.notificationEnabled) {
            workManager.cancelAllWorkByTag("reminder")
            return
        }
        val currentTime = System.currentTimeMillis()
        val policy = if (force) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP
        val scheduledIds = mutableSetOf<String>()
        panchang.muhurtas.forEach { muhurta ->
            val id = "muhurta_${muhurta.number}"
            val config = prefs.reminders[id]
            if (config?.isEnabled == true) {
                scheduleWork(id, muhurta.name, muhurta.startTimeUtc, config.leadTimeMinutes, config.alertStyle, currentTime, policy)
                scheduledIds.add(id)
            }
        }
        val kalaList = listOf(Triple("kala_rahu", "Rahu Kaalam", panchang.rahuKaalam), Triple("kala_yama", "Yamaganda", panchang.yamaganda), Triple("kala_gulika", "Gulika Kaalam", panchang.gulikaKaalam))
        kalaList.forEach { (id, name, window) ->
            val config = prefs.reminders[id]
            if (config?.isEnabled == true && window != null) {
                val eventTime = unixTimestampOfLocalTime(window.startTimeLocal, panchang.date, timezoneId)
                scheduleWork(id, name, eventTime, config.leadTimeMinutes, config.alertStyle, currentTime, policy)
                scheduledIds.add(id)
            }
        }
        val transitions = listOf(Triple("change_tithi", "Tithi Transition", panchang.tithi.endTimeUtc), Triple("change_nakshatra", "Nakshatra Transition", panchang.nakshatra.endTimeUtc))
        transitions.forEach { (id, name, eventTime) ->
            val config = prefs.reminders[id]
            if (config?.isEnabled == true) {
                scheduleWork(id, name, eventTime, config.leadTimeMinutes, config.alertStyle, currentTime, policy)
                scheduledIds.add(id)
            }
        }
        val vrats = listOf(Triple("vrat_ekadashi", "Ekadashi", if (panchang.sunriseTithiNumber % 15 == 11) panchang.sunrise else 0L), Triple("vrat_sankashti", "Sankashti Chaturthi", if (panchang.sunriseTithiNumber == 19) panchang.sunrise else 0L), Triple("vrat_purnima", "Purnima", if (panchang.sunriseTithiNumber == 15) panchang.sunrise else 0L), Triple("vrat_amavasya", "Amavasya", if (panchang.sunriseTithiNumber == 30) panchang.sunrise else 0L))
        vrats.forEach { (id, name, eventTime) ->
            val config = prefs.reminders[id]
            if (config?.isEnabled == true && eventTime > 0) {
                scheduleWork(id, name, eventTime, config.leadTimeMinutes, config.alertStyle, currentTime, policy)
                scheduledIds.add(id)
            }
        }
        prefs.customCombinations.forEach { combo ->
            val config = prefs.reminders[combo.id]
            if (config?.isEnabled == true && matchesCustomCombination(combo, panchang)) {
                scheduleWork(combo.id, combo.name, panchang.sunrise, config.leadTimeMinutes, config.alertStyle, currentTime, policy)
                scheduledIds.add(combo.id)
            }
        }
        prefs.reminders.keys.forEach { id -> if (id !in scheduledIds) workManager.cancelUniqueWork(id) }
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

    private fun scheduleWork(id: String, name: String, eventTime: Long, leadTime: Int, style: AlertStyle, currentTime: Long, policy: ExistingWorkPolicy) {
        val triggerTime = eventTime - (leadTime * 60 * 1000)
        val delay = triggerTime - currentTime
        val shouldTriggerNow = delay < 0 && eventTime > currentTime && policy == ExistingWorkPolicy.REPLACE
        if (delay > 0 || shouldTriggerNow) {
            val actualDelay = if (shouldTriggerNow) 0L else delay.coerceAtLeast(0L)
            val workRequest = OneTimeWorkRequestBuilder<MuhurtaReminderWorker>().setInitialDelay(actualDelay, TimeUnit.MILLISECONDS).addTag("reminder").setInputData(workDataOf("muhurta_name" to name, "alert_style" to style.name)).build()
            workManager.enqueueUniqueWork(id, policy, workRequest)
        }
    }

    private fun unixTimestampOfLocalTime(timeStr: String, baseDate: Long, timezoneId: String): Long {
        try {
            val zone = ZoneId.of(timezoneId)
            val base = Instant.ofEpochMilli(baseDate).atZone(zone).toLocalDate()
            val formatter = DateTimeFormatter.ofPattern("HH:mm")
            val time = LocalTime.parse(timeStr, formatter)
            return base.atTime(time).atZone(zone).toInstant().toEpochMilli()
        } catch (e: Exception) { return 0L }
    }

    override fun onCleared() {
        super.onCleared()
        locationManager.stopLocationUpdates()
        refreshJob?.cancel()
        panchangCalculationJob?.cancel()
        skyCalculationJob?.cancel()
        synchronized(swe) { swe.swe_close() }
    }
}
