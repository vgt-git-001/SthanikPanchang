package com.example.sthanik_panchang

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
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
import com.example.sthanik_panchang.ui.theme.SthanikPanchangTheme
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class SettingsDialogType {
    LOCATION,
    LANGUAGE,
    CALCULATION,
    NOTIFICATIONS
}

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
            SthanikPanchangTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    PanchangScreen(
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
    viewModel: PanchangViewModel = viewModel(),
    onRequestPermissions: (onResult: (Boolean) -> Unit) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var cityName by remember { mutableStateOf("Locating...") }
    
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var activeDialog by remember { mutableStateOf<SettingsDialogType?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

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
                    label = { Text("Alerts") },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        activeDialog = SettingsDialogType.NOTIFICATIONS
                    },
                    icon = { Icon(Icons.Default.Notifications, contentDescription = null) },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                NavigationDrawerItem(
                    label = { Text("Reset to Today") },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        viewModel.updateSelectedDate(System.currentTimeMillis())
                    },
                    icon = { Icon(Icons.Default.Today, contentDescription = null) },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
            }
        }
    ) {
        Scaffold(
            topBar = {
                PanchangTopBar(
                    appTitle = uiState.sthanikPanchang?.labels?.appTitle ?: stringResource(R.string.app_title),
                    cityName = cityName,
                    onMenuClick = { scope.launch { drawerState.open() } },
                    onCalendarClick = { showDatePicker = true }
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
                // Show currently viewed date if not today
                val isToday = Math.abs(uiState.selectedDate - System.currentTimeMillis()) < 24 * 60 * 60 * 1000L
                if (!isToday) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Default.History, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Viewing: ${formatFullDate(uiState.selectedDate)}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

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

                    uiState.sthanikPanchang != null -> {
                        val panchang = uiState.sthanikPanchang!!
                        val timezoneId = uiState.location?.timezoneId ?: "Asia/Kolkata"
                        PanchangDisplay(panchang = panchang, timezoneId = timezoneId, localizer = localizer)
                        
                        // New Bottom Card for Transitions and Julian Date
                        TransitionAndJulianCard(panchang = panchang, localizer = localizer, timezoneId = timezoneId)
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
        SettingsDialogType.NOTIFICATIONS -> NotificationSettingsDialog(
            sthanikPanchang = uiState.sthanikPanchang,
            preferences = uiState.preferences,
            localizer = localizer,
            onUpdateNotifications = { viewModel.updateNotificationsEnabled(it) },
            onToggleReminder = { viewModel.toggleMuhurtaReminder(it) },
            onDismiss = { activeDialog = null }
        )
        null -> {}
    }
}

@Composable
fun TransitionAndJulianCard(panchang: SthanikPanchang, localizer: PanchangLocalizer, timezoneId: String) {
    CardSection(title = "Transitions & Details") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
fun PanchangTopBar(appTitle: String, cityName: String, onMenuClick: () -> Unit, onCalendarClick: () -> Unit) {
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
        },
        actions = {
            IconButton(onClick = onCalendarClick) {
                Icon(Icons.Default.CalendarMonth, contentDescription = "Select Date")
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

@Composable
fun NotificationSettingsDialog(
    sthanikPanchang: SthanikPanchang?,
    preferences: AppPreferences,
    localizer: PanchangLocalizer,
    onUpdateNotifications: (Boolean) -> Unit,
    onToggleReminder: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Muhurta Reminders") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Master Notifications", fontWeight = FontWeight.Bold)
                    Switch(checked = preferences.notificationEnabled, onCheckedChange = onUpdateNotifications)
                }
                
                HorizontalDivider()

                if (sthanikPanchang != null) {
                    Text("Upcoming Muhurtas", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    val currentTime = System.currentTimeMillis()
                    val upcomingMuhurtas = sthanikPanchang.muhurtas.filter { it.startTimeUtc > currentTime }
                    
                    if (upcomingMuhurtas.isEmpty()) {
                        Text("No more muhurtas for today.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        upcomingMuhurtas.forEach { muhurta ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggleReminder(muhurta.number) }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = preferences.muhurtaReminders.contains(muhurta.number),
                                    onCheckedChange = { onToggleReminder(muhurta.number) },
                                    enabled = preferences.notificationEnabled
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(muhurta.name)
                                    Text(localizer.formatNumber(muhurta.startTimeLocal), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                } else {
                    Text("Calculated data required to show upcoming muhurtas.")
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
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
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary
            )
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
