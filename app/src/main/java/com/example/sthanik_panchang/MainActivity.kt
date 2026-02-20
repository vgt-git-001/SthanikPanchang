package com.example.sthanik_panchang

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.sthanik_panchang.localization.LocalizerFactory
import com.example.sthanik_panchang.localization.PanchangLocalizer
import com.example.sthanik_panchang.model.*
import com.example.sthanik_panchang.theme.SthanikPanchangTheme
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

class MainActivity : ComponentActivity() {
    private var onPermissionsResult: ((Boolean) -> Unit)? = null

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineLocationGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarseLocationGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false
        
        val granted = fineLocationGranted || coarseLocationGranted
        onPermissionsResult?.invoke(granted)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: PanchangViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsState()
            
            SthanikPanchangTheme(languageScript = uiState.preferences.languageScript) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    PanchangScreen(
                        viewModel = viewModel,
                        onRequestPermissions = { onResult ->
                            onPermissionsResult = onResult
                            val permissions = mutableListOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                permissions.add(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            requestPermissionLauncher.launch(permissions.toTypedArray())
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PanchangScreen(
    viewModel: PanchangViewModel,
    onRequestPermissions: (onResult: (Boolean) -> Unit) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var cityName by remember { mutableStateOf("Locating...") }
    
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var activeDialog by remember { mutableStateOf<SettingsDialogType?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showBatteryOptimizationDialog by remember { mutableStateOf(false) }
    var showExactAlarmDialog by remember { mutableStateOf(false) }

    val localizer = remember(uiState.preferences.languageScript) {
        LocalizerFactory.getLocalizer(uiState.preferences.languageScript, context)
    }

    LaunchedEffect(Unit) {
        if (!uiState.preferences.manualLocationEnabled) {
            if (hasLocationPermission(context)) {
                viewModel.fetchLocationAndCalculate()
            } else {
                onRequestPermissions { granted ->
                    if (granted) {
                        viewModel.fetchLocationAndCalculate()
                    }
                }
            }
        } else {
            viewModel.fetchLocationAndCalculate()
        }

        // Check for battery optimization
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            if (!powerManager.isIgnoringBatteryOptimizations(context.packageName)) {
                showBatteryOptimizationDialog = true
            }
        }

        // Check for exact alarm permission on Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!alarmManager.canScheduleExactAlarms()) {
                showExactAlarmDialog = true
            }
        }
    }

    if (showBatteryOptimizationDialog) {
        AlertDialog(
            onDismissRequest = { showBatteryOptimizationDialog = false },
            title = { Text("Disable Battery Optimization") },
            text = { Text("To ensure alarms and notifications work accurately while the app is closed, please disable battery optimization for Sthanik Panchang.") },
            confirmButton = {
                TextButton(onClick = {
                    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }
                    context.startActivity(intent)
                    showBatteryOptimizationDialog = false
                }) { Text("Allow") }
            },
            dismissButton = {
                TextButton(onClick = { showBatteryOptimizationDialog = false }) { Text("Later") }
            }
        )
    }

    if (showExactAlarmDialog) {
        AlertDialog(
            onDismissRequest = { showExactAlarmDialog = false },
            title = { Text("Exact Alarms Permission") },
            text = { Text("This app needs permission to set exact alarms for accurate Panchang event notifications.") },
            confirmButton = {
                TextButton(onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                            data = Uri.parse("package:${context.packageName}")
                        }
                        context.startActivity(intent)
                    }
                    showExactAlarmDialog = false
                }) { Text("Grant") }
            },
            dismissButton = {
                TextButton(onClick = { showExactAlarmDialog = false }) { Text("Later") }
            }
        )
    }

    LaunchedEffect(uiState.location, uiState.preferences.manualLocationEnabled) {
        if (uiState.preferences.manualLocationEnabled) {
            cityName = uiState.preferences.manualCityName ?: "Custom Location"
        } else {
            uiState.location?.let {
                getCityName(context, it.latitude, it.longitude) { name ->
                    cityName = name
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = uiState.selectedDate
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let {
                        viewModel.updateSelectedDate(it)
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Settings",
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 16.dp),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                NavigationDrawerItem(
                    label = { Text("Location") },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        activeDialog = SettingsDialogType.LOCATION
                    },
                    icon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
                NavigationDrawerItem(
                    label = { Text("Language") },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        activeDialog = SettingsDialogType.LANGUAGE
                    },
                    icon = { Icon(Icons.Default.Language, contentDescription = null) },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
                NavigationDrawerItem(
                    label = { Text("System") },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        activeDialog = SettingsDialogType.CALCULATION
                    },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
                NavigationDrawerItem(
                    label = { Text("Reminders & Alarms") },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        activeDialog = SettingsDialogType.NOTIFICATIONS
                    },
                    icon = { Icon(Icons.Default.Notifications, contentDescription = null) },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
            }
        }
    ) {
        Scaffold(
            topBar = {
                PanchangTopBar(
                    appTitle = uiState.todayPanchang?.labels?.appTitle ?: stringResource(R.string.app_title),
                    cityName = cityName,
                    onMenuClick = { scope.launch { drawerState.open() } }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                when {
                    uiState.isLoading -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(stringResource(R.string.calculating_panchang))
                        }
                    }

                    uiState.error != null -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = stringResource(R.string.error_message, uiState.error!!),
                                color = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(onClick = { viewModel.fetchLocationAndCalculate() }) {
                                Text(stringResource(R.string.retry))
                            }
                        }
                    }

                    uiState.todayPanchang != null -> {
                        val timezoneId = uiState.location?.timezoneId ?: "Asia/Kolkata"
                        
                        // Main Panchang (Today)
                        PanchangDisplay(panchang = uiState.todayPanchang!!, timezoneId = timezoneId, localizer = localizer)
                        
                        // Gregorian Date Details (Selected Date)
                        uiState.selectedPanchang?.let { selected ->
                            GregorianDetailsCard(
                                panchang = selected,
                                localizer = localizer,
                                timezoneId = timezoneId,
                                isTodaySelected = Math.abs(uiState.selectedDate - System.currentTimeMillis()) < 60000,
                                onSelectDate = { showDatePicker = true },
                                onResetToday = { viewModel.updateSelectedDate(System.currentTimeMillis()) }
                            )
                        }
                    }
                    
                    else -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(stringResource(R.string.permission_required))
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(onClick = { 
                                onRequestPermissions { granted ->
                                    if (granted) viewModel.fetchLocationAndCalculate()
                                }
                            }) {
                                Text(stringResource(R.string.grant_permission))
                            }
                        }
                    }
                }
            }
        }
    }

    // Handle Active Dialogs
    when (activeDialog) {
        SettingsDialogType.LOCATION -> LocationSettingsDialog(
            preferences = uiState.preferences,
            onUpdateManualLocation = { enabled, lat, lon, city -> 
                viewModel.updateManualLocation(enabled, lat, lon, city) 
            },
            onDismiss = { activeDialog = null }
        )
        SettingsDialogType.LANGUAGE -> LanguageSettingsDialog(
            currentScript = uiState.preferences.languageScript,
            onUpdate = { viewModel.updateLanguageScript(it) },
            onDismiss = { activeDialog = null }
        )
        SettingsDialogType.CALCULATION -> CalculationSettingsDialog(
            ayanamsaType = uiState.preferences.ayanamsaType,
            lunarMonthSystem = uiState.preferences.lunarMonthSystem,
            onUpdateAyanamsa = { viewModel.updateAyanamsaType(it) },
            onUpdateLunarMonth = { viewModel.updateLunarMonthSystem(it) },
            onDismiss = { activeDialog = null }
        )
        SettingsDialogType.NOTIFICATIONS -> NotificationSettingsScreen(
            preferences = uiState.preferences,
            todayPanchang = uiState.todayPanchang,
            localizer = localizer,
            onUpdateNotifications = { viewModel.updateNotificationsEnabled(it) },
            onSaveReminder = { viewModel.updateReminder(it) },
            onSaveCustomCombination = { viewModel.saveCustomCombination(it) },
            onDeleteCustomCombination = { viewModel.deleteCustomCombination(it) },
            onDismiss = { activeDialog = null }
        )
        null -> {}
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationSettingsScreen(
    preferences: AppPreferences,
    todayPanchang: SthanikPanchang?,
    localizer: PanchangLocalizer,
    onUpdateNotifications: (Boolean) -> Unit,
    onSaveReminder: (ReminderConfig) -> Unit,
    onSaveCustomCombination: (CustomCombination) -> Unit,
    onDeleteCustomCombination: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var currentScreen by remember { mutableStateOf(ReminderScreenType.DASHBOARD) }
    var selectedReminderId by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showCustomEditor by remember { mutableStateOf<CustomCombination?>(null) }
    val sheetState = rememberModalBottomSheetState()

    BackHandler {
        if (currentScreen == ReminderScreenType.DASHBOARD) {
            onDismiss()
        } else {
            currentScreen = ReminderScreenType.DASHBOARD
        }
    }

    Surface(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(when (currentScreen) {
                            ReminderScreenType.DASHBOARD -> "Reminders & Alarms"
                            ReminderScreenType.DAILY_MUHURTAS -> "Daily Muhurtas"
                            ReminderScreenType.PANCHANG_CHANGES -> "Panchang Changes"
                            ReminderScreenType.VRATS_FESTIVALS -> "Vrats & Festivals"
                            ReminderScreenType.CUSTOM -> "Custom Combinations"
                        })
                    },
                    navigationIcon = {
                        IconButton(onClick = {
                            if (currentScreen == ReminderScreenType.DASHBOARD) onDismiss()
                            else currentScreen = ReminderScreenType.DASHBOARD
                        }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            },
            floatingActionButton = {
                if (currentScreen == ReminderScreenType.CUSTOM) {
                    FloatingActionButton(onClick = { 
                        showCustomEditor = CustomCombination(id = UUID.randomUUID().toString(), name = "") 
                    }) {
                        Icon(Icons.Default.Add, "Add Combination")
                    }
                }
            }
        ) { padding ->
            LazyColumn(modifier = Modifier.padding(padding)) {
                if (currentScreen == ReminderScreenType.DASHBOARD) {
                    // Master Switch
                    item {
                        ListItem(
                            headlineContent = { Text("Master Notifications") },
                            trailingContent = {
                                Switch(checked = preferences.notificationEnabled, onCheckedChange = onUpdateNotifications)
                            }
                        )
                        HorizontalDivider()
                    }

                    // 1. QUICK SETUP (FAVORITES)
                    item {
                        Text("Recommended", style = MaterialTheme.typography.titleSmall, 
                             modifier = Modifier.padding(16.dp))
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
                            QuickSetupCard("Brahma Muhurta", "Daily Alarm", Icons.Default.Alarm) {
                                selectedReminderId = "muhurta_2" to "Brahma Muhurta"
                            }
                            QuickSetupCard("Ekadashi", "Vrat Reminder", Icons.Default.NotificationsActive) {
                                selectedReminderId = "vrat_ekadashi" to "Ekadashi"
                            }
                            QuickSetupCard("Rahu Kaalam", "Daily Alert", Icons.Default.Info) {
                                selectedReminderId = "kala_rahu" to "Rahu Kaalam"
                            }
                        }
                    }

                    // 2. CATEGORIES
                    item { Text("Categories", style = MaterialTheme.typography.titleSmall, 
                                modifier = Modifier.padding(16.dp)) }
                    
                    item {
                        CategoryItem("Daily Muhurtas", "Brahma Muhurta, Abhijit, Rahu Kaalam...", Icons.Default.WbSunny) {
                            currentScreen = ReminderScreenType.DAILY_MUHURTAS
                        }
                        CategoryItem("Panchang Changes", "Tithi, Nakshatra, Rashi entry/exit", Icons.Default.AutoGraph) {
                            currentScreen = ReminderScreenType.PANCHANG_CHANGES
                        }
                        CategoryItem("Vrats & Festivals", "Ekadashi, Sankashti, Purnima...", Icons.Default.CalendarToday) {
                            currentScreen = ReminderScreenType.VRATS_FESTIVALS
                        }
                        CategoryItem("Custom Combinations", "e.g., Pushya + Thursday", Icons.Default.Star) {
                            currentScreen = ReminderScreenType.CUSTOM
                        }
                    }
                } else if (currentScreen == ReminderScreenType.CUSTOM) {
                    if (preferences.customCombinations.isEmpty()) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                Text("No custom combinations defined.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    } else {
                        items(preferences.customCombinations) { combo ->
                            val config = preferences.reminders[combo.id] ?: ReminderConfig(combo.id)
                            ListItem(
                                headlineContent = { Text(combo.name.ifBlank { "Untitled Combination" }) },
                                supportingContent = {
                                    val summary = mutableListOf<String>()
                                    combo.tithi?.let { summary.add("Tithi #$it") }
                                    combo.nakshatra?.let { summary.add("Nakshatra #$it") }
                                    combo.vara?.let { summary.add(localizer.getVaraName(it)) }
                                    Text(summary.joinToString(" + "))
                                },
                                trailingContent = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Switch(
                                            checked = config.isEnabled,
                                            onCheckedChange = { 
                                                if (it) selectedReminderId = combo.id to combo.name
                                                else onSaveReminder(config.copy(isEnabled = false))
                                            },
                                            enabled = preferences.notificationEnabled
                                        )
                                        IconButton(onClick = { onDeleteCustomCombination(combo.id) }) {
                                            Icon(Icons.Default.Delete, "Delete", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                },
                                modifier = Modifier.clickable { showCustomEditor = combo }
                            )
                        }
                    }
                } else {
                    // Category Content
                    val items = when (currentScreen) {
                        ReminderScreenType.DAILY_MUHURTAS -> {
                            val list = mutableListOf<Pair<String, String>>()
                            todayPanchang?.muhurtas?.forEach { list.add("muhurta_${it.number}" to it.name) }
                            list.add("kala_rahu" to "Rahu Kaalam")
                            list.add("kala_yama" to "Yamaganda")
                            list.add("kala_gulika" to "Gulika Kaalam")
                            list
                        }
                        ReminderScreenType.PANCHANG_CHANGES -> {
                            listOf(
                                "change_tithi" to "Tithi Transition",
                                "change_nakshatra" to "Nakshatra Transition",
                                "change_rashi" to "Rashi Transition"
                            )
                        }
                        ReminderScreenType.VRATS_FESTIVALS -> {
                            listOf(
                                "vrat_ekadashi" to "Ekadashi",
                                "vrat_sankashti" to "Sankashti Chaturthi",
                                "vrat_purnima" to "Purnima",
                                "vrat_amavasya" to "Amavasya"
                            )
                        }
                        else -> emptyList()
                    }

                    items(items) { (id, name) ->
                        val config = preferences.reminders[id] ?: ReminderConfig(id)
                        ListItem(
                            headlineContent = { Text(name) },
                            supportingContent = {
                                if (config.isEnabled) {
                                    Text("${config.alertStyle.name.lowercase().capitalizeWords()} - ${config.leadTimeMinutes}m before")
                                } else {
                                    Text("Disabled")
                                }
                            },
                            trailingContent = {
                                Switch(
                                    checked = config.isEnabled,
                                    onCheckedChange = { 
                                        if (it) selectedReminderId = id to name
                                        else onSaveReminder(config.copy(isEnabled = false))
                                    },
                                    enabled = preferences.notificationEnabled
                                )
                            },
                            modifier = Modifier.clickable(enabled = preferences.notificationEnabled) {
                                selectedReminderId = id to name
                            }
                        )
                    }
                }
            }
        }

        if (selectedReminderId != null) {
            ModalBottomSheet(
                onDismissRequest = { selectedReminderId = null },
                sheetState = sheetState
            ) {
                ReminderConfigSheet(
                    reminderId = selectedReminderId!!.first,
                    reminderName = selectedReminderId!!.second,
                    currentConfig = preferences.reminders[selectedReminderId!!.first] ?: ReminderConfig(selectedReminderId!!.first),
                    onSave = {
                        onSaveReminder(it)
                        selectedReminderId = null
                    }
                )
            }
        }

        if (showCustomEditor != null) {
            CustomCombinationEditor(
                combination = showCustomEditor!!,
                localizer = localizer,
                onSave = {
                    onSaveCustomCombination(it)
                    showCustomEditor = null
                },
                onDismiss = { showCustomEditor = null }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomCombinationEditor(
    combination: CustomCombination,
    localizer: PanchangLocalizer,
    onSave: (CustomCombination) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(combination.name) }
    var selectedTithi by remember { mutableStateOf(combination.tithi) }
    var selectedNakshatra by remember { mutableStateOf(combination.nakshatra) }
    var selectedVara by remember { mutableStateOf(combination.vara) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (combination.name.isBlank()) "New Combination" else "Edit Combination") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name (e.g. Guru Pushya)") },
                    modifier = Modifier.fillMaxWidth()
                )

                PanchangPicker(
                    label = "Tithi",
                    current = selectedTithi,
                    options = (1..30).toList(),
                    toValue = { if (it == 0) null else it },
                    format = { if (it == null) "None" else "#$it ${localizer.getTithiName(it)}" }
                ) { selectedTithi = it }

                PanchangPicker(
                    label = "Nakshatra",
                    current = selectedNakshatra,
                    options = (1..27).toList(),
                    toValue = { if (it == 0) null else it },
                    format = { if (it == null) "None" else "#$it ${localizer.getNakshatraName(it)}" }
                ) { selectedNakshatra = it }

                PanchangPicker(
                    label = "Weekday",
                    current = selectedVara,
                    options = (1..7).toList(),
                    toValue = { if (it == 0) null else it },
                    format = { if (it == null) "None" else localizer.getVaraName(it) }
                ) { selectedVara = it }
            }
        },
        confirmButton = {
            Button(onClick = { 
                onSave(combination.copy(
                    name = name,
                    tithi = selectedTithi,
                    nakshatra = selectedNakshatra,
                    vara = selectedVara
                )) 
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> PanchangPicker(
    label: String,
    current: T?,
    options: List<T>,
    toValue: (Int) -> T?,
    format: (T?) -> String,
    onSelected: (T?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded }
    ) {
        OutlinedTextField(
            value = format(current),
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor().fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            DropdownMenuItem(
                text = { Text("None") },
                onClick = { onSelected(null); expanded = false }
            )
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(format(option)) },
                    onClick = { onSelected(option); expanded = false }
                )
            }
        }
    }
}

@Composable
fun QuickSetupCard(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .width(160.dp)
            .padding(8.dp)
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
fun CategoryItem(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        modifier = Modifier.clickable { onClick() }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderConfigSheet(
    reminderId: String,
    reminderName: String,
    currentConfig: ReminderConfig,
    onSave: (ReminderConfig) -> Unit
) {
    var alertStyle by remember { mutableStateOf(currentConfig.alertStyle) }
    var leadTime by remember { mutableFloatStateOf(currentConfig.leadTimeMinutes.toFloat()) }

    Column(modifier = Modifier.padding(24.dp).padding(bottom = 32.dp)) {
        Text(reminderName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        
        Spacer(Modifier.height(24.dp))
        
        Text("Alert Style", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(8.dp))
        Row {
            FilterChip(
                selected = alertStyle == AlertStyle.ALARM,
                onClick = { alertStyle = AlertStyle.ALARM },
                label = { Text("Alarm (Sound)") },
                leadingIcon = { if (alertStyle == AlertStyle.ALARM) Icon(Icons.Default.Alarm, null, Modifier.size(18.dp)) }
            )
            Spacer(Modifier.width(8.dp))
            FilterChip(
                selected = alertStyle == AlertStyle.NOTIFICATION,
                onClick = { alertStyle = AlertStyle.NOTIFICATION },
                label = { Text("Notification") },
                leadingIcon = { if (alertStyle == AlertStyle.NOTIFICATION) Icon(Icons.Default.Notifications, null, Modifier.size(18.dp)) }
            )
        }

        Spacer(Modifier.height(24.dp))

        Text("Remind me before", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(8.dp))
        Slider(
            value = leadTime,
            onValueChange = { leadTime = it },
            valueRange = 0f..60f,
            steps = 11 // 0, 5, 10, ... 60
        )
        Text("${leadTime.toInt()} minutes before event", style = MaterialTheme.typography.bodyMedium)
        
        Spacer(Modifier.height(32.dp))
        
        Button(
            onClick = { 
                onSave(currentConfig.copy(
                    isEnabled = true,
                    alertStyle = alertStyle,
                    leadTimeMinutes = leadTime.toInt()
                )) 
            }, 
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Set Reminder")
        }
    }
}

enum class ReminderScreenType {
    DASHBOARD,
    DAILY_MUHURTAS,
    PANCHANG_CHANGES,
    VRATS_FESTIVALS,
    CUSTOM
}

@Composable
fun GregorianDetailsCard(
    panchang: SthanikPanchang,
    localizer: PanchangLocalizer,
    timezoneId: String,
    isTodaySelected: Boolean,
    onSelectDate: () -> Unit,
    onResetToday: () -> Unit
) {
    CardSection(
        title = panchang.labels.gregorianDate,
        actions = {
            Row {
                IconButton(onClick = onSelectDate) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = "Select Date", tint = MaterialTheme.colorScheme.primary)
                }
                if (!isTodaySelected) {
                    IconButton(onClick = onResetToday) {
                        Icon(Icons.Default.Today, contentDescription = "Reset to Today", tint = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Display Date
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatFullDate(panchang.date),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (isTodaySelected) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = "TODAY",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp)

            // Julian Date
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = "Julian Date", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(text = String.format(Locale.US, "%.5f", panchang.julianDate), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            }
            
            HorizontalDivider(thickness = 0.5.dp)
            
            // Vara Transition
            val prevVaraNum = if (panchang.vara.number == 1) 7 else panchang.vara.number - 1
            val prevVaraName = localizer.getVaraName(prevVaraNum)
            TransitionItem(
                label = "Vara Transition",
                from = prevVaraName,
                to = panchang.vara.name,
                at = formatTime(panchang.sunrise, timezoneId),
                localizer = localizer
            )
            
            // Tithi Transition
            val nextTithiNum = (panchang.tithi.number % 30) + 1
            val nextTithiName = localizer.getTithiName(nextTithiNum)
            TransitionItem(
                label = "Tithi Transition",
                from = panchang.tithi.name,
                to = nextTithiName,
                at = panchang.tithi.endTimeLocal,
                localizer = localizer
            )

            // Nakshatra Transition
            val nextNakNum = (panchang.nakshatra.number % 27) + 1
            val nextNakName = localizer.getNakshatraName(nextNakNum)
            TransitionItem(
                label = "Nakshatra Transition",
                from = panchang.nakshatra.name,
                to = nextNakName,
                at = panchang.nakshatra.endTimeLocal,
                localizer = localizer
            )
        }
    }
}

@Composable
fun TransitionItem(label: String, from: String, to: String, at: String, localizer: PanchangLocalizer) {
    Column {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = from, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Icon(Icons.Default.Today, null, modifier = Modifier.size(16.dp).padding(horizontal = 4.dp), tint = MaterialTheme.colorScheme.outline)
            Text(text = to, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = MaterialTheme.shapes.small
            ) {
                Text(
                    text = localizer.formatNumber(at),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
        }
    }
}

fun formatFullDate(timestamp: Long): String {
    return Instant.ofEpochMilli(timestamp)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("EEE, dd MMM yyyy"))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PanchangTopBar(appTitle: String, cityName: String, onMenuClick: () -> Unit) {
    TopAppBar(
        title = {
            Column {
                Text(
                    text = appTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = cityName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        navigationIcon = {
            IconButton(onClick = onMenuClick) {
                Icon(Icons.Default.Menu, contentDescription = "Menu")
            }
        }
    )
}

@Composable
fun LocationSettingsDialog(
    preferences: AppPreferences,
    onUpdateManualLocation: (Boolean, Double, Double, String?) -> Unit,
    onDismiss: () -> Unit
) {
    var manualEnabled by remember { mutableStateOf(preferences.manualLocationEnabled) }
    var latText by remember { mutableStateOf(preferences.manualLatitude.toString()) }
    var lonText by remember { mutableStateOf(preferences.manualLongitude.toString()) }
    var cityText by remember { mutableStateOf(preferences.manualCityName ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Location Settings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { manualEnabled = false }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = !manualEnabled, onClick = { manualEnabled = false })
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Current Location (GPS)")
                        Text("Automatically detect location", style = MaterialTheme.typography.labelSmall)
                    }
                }

                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { 
                            if (preferences.isPremium) {
                                manualEnabled = true
                            }
                        }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = manualEnabled, 
                        onClick = { 
                            if (preferences.isPremium) manualEnabled = true 
                        },
                        enabled = preferences.isPremium
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Manual Location",
                                color = if (preferences.isPremium) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                            )
                            if (!preferences.isPremium) {
                                Spacer(Modifier.width(8.dp))
                                Icon(Icons.Default.Star, "Premium", Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
                            }
                        }
                        Text("Set coordinates manually", style = MaterialTheme.typography.labelSmall)
                    }
                }

                if (manualEnabled && preferences.isPremium) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = cityText,
                            onValueChange = { cityText = it },
                            label = { Text("City Name") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = latText,
                                onValueChange = { latText = it },
                                label = { Text("Latitude") },
                                modifier = Modifier.weight(1f),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                            )
                            OutlinedTextField(
                                value = lonText,
                                onValueChange = { lonText = it },
                                label = { Text("Longitude") },
                                modifier = Modifier.weight(1f),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                            )
                        }
                    }
                } else if (!preferences.isPremium) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            "Manual location selection is a Premium feature.",
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val lat = latText.toDoubleOrNull() ?: 0.0
                val lon = lonText.toDoubleOrNull() ?: 0.0
                onUpdateManualLocation(manualEnabled, lat, lon, cityText.ifBlank { null })
                onDismiss()
            }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun LanguageSettingsDialog(
    currentScript: LanguageScript,
    onUpdate: (LanguageScript) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Language & Script") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LanguageScript.entries.forEach { script ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onUpdate(script) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = currentScript == script, onClick = { onUpdate(script) })
                        Spacer(Modifier.width(12.dp))
                        Text(script.name.replace("_", " ").lowercase().capitalizeWords())
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
fun CalculationSettingsDialog(
    ayanamsaType: AyanamsaType,
    lunarMonthSystem: LunarMonthSystem,
    onUpdateAyanamsa: (AyanamsaType) -> Unit,
    onUpdateLunarMonth: (LunarMonthSystem) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Calculation System") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("Ayanamsa", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                AyanamsaType.entries.forEach { type ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onUpdateAyanamsa(type) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = ayanamsaType == type, onClick = { onUpdateAyanamsa(type) })
                        Spacer(Modifier.width(8.dp))
                        Text(type.name.replace("_", " ").lowercase().capitalizeWords())
                    }
                }
                
                HorizontalDivider()
                
                Text("Lunar Month System", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                LunarMonthSystem.entries.forEach { system ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onUpdateLunarMonth(system) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = lunarMonthSystem == system, onClick = { onUpdateLunarMonth(system) })
                        Spacer(Modifier.width(8.dp))
                        Text(system.name.lowercase().capitalizeWords())
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}

fun getCityName(context: Context, lat: Double, lon: Double, onResult: (String) -> Unit) {
    val geocoder = android.location.Geocoder(context, java.util.Locale.getDefault())
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            geocoder.getFromLocation(lat, lon, 1) { addresses ->
                val city = addresses.firstOrNull()?.let { it.locality ?: it.subAdminArea } ?: "Unknown"
                onResult(city)
            }
        } else {
            // Legacy support
            @Suppress("DEPRECATION")
            val addresses = geocoder.getFromLocation(lat, lon, 1)
            val city = addresses?.firstOrNull()?.let { it.locality ?: it.subAdminArea } ?: "Unknown"
            onResult(city)
        }
    } catch (e: Exception) {
        onResult("Location Set")
    }
}

fun String.capitalizeWords(): String = split(" ").joinToString(" ") { it.replaceFirstChar { char -> char.uppercase() } }

private fun hasLocationPermission(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
}

@Composable
fun PanchangDisplay(panchang: SthanikPanchang, timezoneId: String, localizer: PanchangLocalizer) {
    val labels = panchang.labels

    // 1. Summary Card (Primary context)
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = MaterialTheme.shapes.extraLarge,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "${labels.shaka} ${localizer.formatNumber(panchang.shakaSamvat)} • ${panchang.samvatsara} ${labels.samvatsara}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "${panchang.vara.name}, ${panchang.lunarMonth}",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
            Text(
                text = "${panchang.paksha} ${panchang.tithi.name}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                textAlign = TextAlign.Center
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.1f))
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SummaryInfoItem(labels.sunRashi, panchang.sunRashi, true)
                SummaryInfoItem(labels.moonRashi, panchang.moonRashi, true)
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SummaryInfoItem(labels.ayana, panchang.ayana, true)
                SummaryInfoItem(labels.ritu, panchang.ritu, true)
            }
        }
    }

    // 2. Tithi Card
    PanchangElementCard(
        element = panchang.tithi, 
        label = "${labels.tithi} (${panchang.paksha})",
        endsAtLabel = labels.endsAt,
        localizer = localizer
    )

    // 3. Day Info Card (Sunrise/Sunset, Moonrise/Moonset, Kala)
    CardSection(title = labels.kalaCalculation) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val varaStart = panchang.sunrise
            val varaEnd = panchang.vara.endTimeUtc

            val celestialEvents = mutableListOf<Pair<String, Long>>()
            celestialEvents.add(labels.sunrise to panchang.sunrise)
            celestialEvents.add(labels.sunset to panchang.sunset)
            
            panchang.moonrise?.let { 
                if (it >= varaStart && it < varaEnd) {
                    celestialEvents.add(labels.moonrise to it)
                }
            }
            panchang.moonset?.let { 
                if (it >= varaStart && it < varaEnd) {
                    celestialEvents.add(labels.moonset to it)
                }
            }
            
            panchang.sankranti?.let {
                celestialEvents.add(it.name to unixTimestampOfLocalTime(it.startTimeLocal, panchang.date, timezoneId))
            }
            
            val sortedEvents = celestialEvents.sortedBy { it.second }
            
            sortedEvents.chunked(2).forEach { rowEvents ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    rowEvents.forEach { (label, time) ->
                        TimeDisplay(label = label, time = localizer.formatNumber(formatTime(time, timezoneId)))
                    }
                    if (rowEvents.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), thickness = 0.5.dp)

            // Abhijit Muhurta
            panchang.abhijitMuhurta?.let {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = labels.abhijitMuhurta,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = "${localizer.formatNumber(it.startTimeLocal)} - ${localizer.formatNumber(it.endTimeLocal)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), thickness = 0.5.dp)
            }

            // Kala info
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                panchang.rahuKaalam?.let { 
                    KalaRow(labels.rahuKaalam, localizer.formatNumber(it.startTimeLocal), localizer.formatNumber(it.endTimeLocal))
                }
                panchang.yamaganda?.let { 
                    KalaRow(labels.yamaganda, localizer.formatNumber(it.startTimeLocal), localizer.formatNumber(it.endTimeLocal))
                }
                panchang.gulikaKaalam?.let { 
                    KalaRow(labels.gulikaKaalam, localizer.formatNumber(it.startTimeLocal), localizer.formatNumber(it.endTimeLocal))
                }
            }
        }
    }

    // 4. Other Elements
    PanchangElementCard(
        element = panchang.nakshatra, 
        label = labels.nakshatra,
        endsAtLabel = labels.endsAt,
        localizer = localizer
    )
    PanchangElementCard(
        element = panchang.yoga, 
        label = labels.yoga,
        endsAtLabel = labels.endsAt,
        localizer = localizer
    )
    PanchangElementCard(
        element = panchang.karana, 
        label = labels.karana,
        endsAtLabel = labels.endsAt,
        localizer = localizer
    )
    
    // 5. Current Muhurta
    val currentTime = System.currentTimeMillis()
    val currentMuhurta = panchang.muhurtas.find { currentTime >= it.startTimeUtc && currentTime < it.endTimeUtc }
    currentMuhurta?.let {
        CardSection(title = labels.currentMuhurta) {
            Column {
                Text(
                    text = it.name,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = "${localizer.formatNumber(it.startTimeLocal)} - ${localizer.formatNumber(it.endTimeLocal)}",
                    style = MaterialTheme.typography.bodyMedium
                )
                
                val progress = (currentTime - it.startTimeUtc).toFloat() / (it.endTimeUtc - it.startTimeUtc).toFloat()
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(8.dp),
                    strokeCap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
fun SummaryInfoItem(label: String, value: String, onPrimary: Boolean = false) {
    Column {
        Text(
            text = label, 
            style = MaterialTheme.typography.labelSmall, 
            color = if (onPrimary) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f) 
                    else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value, 
            style = MaterialTheme.typography.bodyMedium, 
            fontWeight = FontWeight.Bold,
            color = if (onPrimary) MaterialTheme.colorScheme.onPrimaryContainer 
                    else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun KalaRow(label: String, start: String, end: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
        Text(text = "$start - $end", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun CardSection(
    title: String,
    actions: @Composable () -> Unit = {},
    content: @Composable () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
                actions()
            }
            Spacer(modifier = Modifier.height(16.dp))
            content()
        }
    }
}

@Composable
fun PanchangElementCard(
    element: PanchangElement,
    label: String,
    endsAtLabel: String,
    localizer: PanchangLocalizer
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = element.name,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.medium
                ) {
                    Text(
                        text = "#${localizer.formatNumber(element.number)}",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = endsAtLabel.replace("%s", localizer.formatNumber(element.endTimeLocal)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                
                Text(
                    text = "${(element.progress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { element.progress.toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                strokeCap = StrokeCap.Round,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
fun TimeDisplay(label: String, time: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = time,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

fun formatTime(timestamp: Long, timezoneId: String): String {
    val formatter = DateTimeFormatter.ofPattern("HH:mm")
    return Instant.ofEpochMilli(timestamp)
        .atZone(ZoneId.of(timezoneId))
        .format(formatter)
}

fun unixTimestampOfLocalTime(timeStr: String, baseDate: Long, timezoneId: String): Long {
    // Helper to get rough timestamp for sorting in UI
    try {
        val zone = ZoneId.of(timezoneId)
        val base = Instant.ofEpochMilli(baseDate).atZone(zone).toLocalDate()
        val formatter = DateTimeFormatter.ofPattern("HH:mm")
        val time = java.time.LocalTime.parse(timeStr, formatter)
        return base.atTime(time).atZone(zone).toInstant().toEpochMilli()
    } catch (e: Exception) {
        return baseDate
    }
}
