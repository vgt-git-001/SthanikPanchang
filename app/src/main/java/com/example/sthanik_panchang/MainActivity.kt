package com.example.sthanik_panchang

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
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
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.sthanik_panchang.engine.TimeUtils
import com.example.sthanik_panchang.localization.LocalizerFactory
import com.example.sthanik_panchang.localization.PanchangLocalizer
import com.example.sthanik_panchang.model.*
import com.example.sthanik_panchang.theme.SthanikPanchangTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import swisseph.SweConst
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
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
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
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

    val localizer = remember(uiState.preferences.languageScript) {
        LocalizerFactory.getLocalizer(uiState.preferences.languageScript, context)
    }

    LaunchedEffect(uiState.location, uiState.preferences.manualLocationEnabled, uiState.preferences.manualCityName) {
        if (uiState.preferences.manualLocationEnabled) {
            cityName = uiState.preferences.manualCityName ?: "Manual Location"
        } else {
            uiState.location?.let { loc ->
                getCityName(context, loc.latitude, loc.longitude) { name ->
                    cityName = name
                }
            }
        }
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

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = uiState.selectedDate)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                // 2. YOU MUST wrap the logic in a TextButton
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { selectedMillis ->
                            // 3. Update the ViewModel with the new UTC date
                            viewModel.updateSelectedDate(selectedMillis)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                // Standard dismiss button
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            // 4. The actual picker inside the dialog
            DatePicker(state = datePickerState)
        }
    }

    BackHandler(enabled = activeDialog == SettingsDialogType.LOCATION) {
        activeDialog = null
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
                    onClick = { scope.launch { drawerState.close() }; activeDialog = SettingsDialogType.LOCATION },
                    icon = { Icon(Icons.Default.LocationOn, null) },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
                NavigationDrawerItem(
                    label = { Text("Language") },
                    selected = false,
                    onClick = { scope.launch { drawerState.close() }; activeDialog = SettingsDialogType.LANGUAGE },
                    icon = { Icon(Icons.Default.Language, null) },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
                NavigationDrawerItem(
                    label = { Text("System") },
                    selected = false,
                    onClick = { scope.launch { drawerState.close() }; activeDialog = SettingsDialogType.CALCULATION },
                    icon = { Icon(Icons.Default.Settings, null) },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
                NavigationDrawerItem(
                    label = { Text("Reminders & Alarms") },
                    selected = false,
                    onClick = { scope.launch { drawerState.close() }; activeDialog = SettingsDialogType.NOTIFICATIONS },
                    icon = { Icon(Icons.Default.Notifications, null) },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
                NavigationDrawerItem(
                    label = { Text("Customize Home") },
                    selected = false,
                    onClick = { scope.launch { drawerState.close() }; activeDialog = SettingsDialogType.CUSTOMIZE_HOME },
                    icon = { Icon(Icons.Default.Settings, null) },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
            }
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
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
                    if (uiState.isLoading) {
                        Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(Modifier.height(16.dp))
                            Text(stringResource(R.string.calculating_panchang))
                        }
                    } else if (uiState.error != null) {
                        Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
                            Text(stringResource(R.string.error_message, uiState.error!!), color = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.height(16.dp))
                            Button(onClick = { viewModel.fetchLocationAndCalculate() }) { Text(stringResource(R.string.retry)) }
                        }
                    } else if (uiState.todayPanchang != null) {
                        val timezoneId = uiState.location?.timezoneId ?: "Asia/Kolkata"
                        val isTodaySelected = remember(uiState.selectedDate, timezoneId) {
                            val zone = TimeUtils.getSafeZoneId(timezoneId)
                            val selectedLocalDate = Instant.ofEpochMilli(uiState.selectedDate).atZone(zone).toLocalDate()
                            val todayLocalDate = LocalDate.now(zone)
                            selectedLocalDate == todayLocalDate
                        }

                        PanchangDisplay(
                            todayPanchang = uiState.todayPanchang!!,
                            selectedPanchang = uiState.selectedPanchang ?: uiState.todayPanchang!!,
                            timezoneId = timezoneId,
                            localizer = localizer,
                            prefs = uiState.preferences,
                            isTodaySelected = isTodaySelected,
                            onSelectDate = { showDatePicker = true },
                            onResetToday = { viewModel.updateSelectedDate(System.currentTimeMillis()) },
                            onClickJulian = { activeDialog = SettingsDialogType.JULIAN_DETAIL },
                            onClickPlanets = { activeDialog = SettingsDialogType.PLANETS_DETAIL },
                            onClickSunMoon = { activeDialog = SettingsDialogType.SUN_MOON_DETAIL },
                            onClickKala = { activeDialog = SettingsDialogType.KALA_DETAIL },
                            onClickVara = { activeDialog = SettingsDialogType.VARA_DETAIL }
                        )
                    } else {
                        Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
                            Text(stringResource(R.string.permission_required))
                            Spacer(Modifier.height(16.dp))
                            Button(onClick = { onRequestPermissions { if (it) viewModel.fetchLocationAndCalculate() } }) {
                                Text(stringResource(R.string.grant_permission))
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = activeDialog == SettingsDialogType.LOCATION,
                enter = fadeIn(animationSpec = tween(durationMillis = 200)),
                exit = fadeOut(animationSpec = tween(durationMillis = 200))
            ) {
                FullScreenLocationDialog(viewModel, { activeDialog = null })
            }
        }
    }

    when (activeDialog) {
        SettingsDialogType.LOCATION -> { /* Handled by AnimatedVisibility overlay */ }
        SettingsDialogType.LANGUAGE -> LanguageSettingsDialog(uiState.preferences.languageScript, { viewModel.updateLanguageScript(it) }, { activeDialog = null })
        SettingsDialogType.CALCULATION -> CalculationSettingsDialog(uiState.preferences.ayanamsaType, uiState.preferences.lunarMonthSystem, uiState.preferences.yearSystem, { viewModel.updateAyanamsaType(it) }, { viewModel.updateLunarMonthSystem(it) }, { viewModel.updateYearSystem(it) }, { activeDialog = null })
        SettingsDialogType.NOTIFICATIONS -> NotificationSettingsScreen(uiState.preferences, uiState.todayPanchang, localizer, { viewModel.updateNotificationsEnabled(it) }, { viewModel.updateReminder(it) }, { viewModel.saveCustomCombination(it) }, { viewModel.deleteCustomCombination(it) }, { activeDialog = null })
        SettingsDialogType.JULIAN_DETAIL -> {
            val pToUse = uiState.selectedPanchang ?: uiState.todayPanchang
            if (pToUse != null) {
                JulianDetailScreen(pToUse, localizer, uiState.preferences, uiState.location?.timezoneId ?: "Asia/Kolkata", { showDatePicker = true }, { activeDialog = null })
            }
        }
        SettingsDialogType.PLANETS_DETAIL -> {
            val pToUse = uiState.todayPanchang
            if (pToUse != null) {
                PlanetsDetailScreen(pToUse, localizer, { activeDialog = null })
            }
        }
        SettingsDialogType.SUN_MOON_DETAIL -> {
            val pToUse = uiState.todayPanchang
            if (pToUse != null) {
                SunMoonDetailScreen(pToUse, localizer, uiState.location?.timezoneId ?: "Asia/Kolkata", { activeDialog = null })
            }
        }
        SettingsDialogType.KALA_DETAIL -> {
            val pToUse = uiState.todayPanchang
            if (pToUse != null) {
                KalaDetailScreen(pToUse, localizer, { activeDialog = null })
            }
        }
        SettingsDialogType.VARA_DETAIL -> {
            val pToUse = uiState.todayPanchang
            if (pToUse != null) {
                VaraDetailScreen(pToUse, localizer, uiState.preferences, { activeDialog = null })
            }
        }
        SettingsDialogType.CUSTOMIZE_HOME -> CustomizeHomeDialog(uiState.preferences, { viewModel.updateHomeCardOrder(it) }, { activeDialog = null })
        null -> {}
    }
}

@Composable
fun CustomizeHomeDialog(preferences: AppPreferences, onUpdateOrder: (List<PanchangCardId>) -> Unit, onDismiss: () -> Unit) {
    var currentOrder by remember { mutableStateOf(preferences.homeCardOrder) }

    val displayList = remember(currentOrder) {
        val list = currentOrder.toMutableList()
        if (PanchangCardId.VEDIC_CLOCK !in list) list.add(1, PanchangCardId.VEDIC_CLOCK)
        if (PanchangCardId.SUN_MOON_SUMMARY !in list) list.add(2, PanchangCardId.SUN_MOON_SUMMARY)
        if (PanchangCardId.KALA_SUMMARY !in list) list.add(3, PanchangCardId.KALA_SUMMARY)
        if (PanchangCardId.AYANA_RITU_SUMMARY !in list) list.add(4, PanchangCardId.AYANA_RITU_SUMMARY)
        if (PanchangCardId.ALERT_HEALTH !in list) list.add(PanchangCardId.ALERT_HEALTH)
        if (PanchangCardId.PLANETS_SUMMARY !in list) list.add(PanchangCardId.PLANETS_SUMMARY)
        if (PanchangCardId.SKY_VIEW !in list) list.add(PanchangCardId.SKY_VIEW)
        list
    }

    AlertDialog(onDismissRequest = onDismiss, title = { Text("Customize Home") }, text = {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(displayList) { index, id ->
                ListItem(headlineContent = {
                    Text(id.name.replace("_", " ").lowercase().capitalizeWords())
                }, trailingContent = {
                    Row {
                        IconButton({ val newList = displayList.toMutableList(); val item = newList.removeAt(index); newList.add(index - 1, item); currentOrder = newList }, enabled = index > 0) { Icon(Icons.Default.ExpandLess, null) }
                        IconButton({ val newList = displayList.toMutableList(); val item = newList.removeAt(index); newList.add(index + 1, item); currentOrder = newList }, enabled = index < displayList.size - 1) { Icon(Icons.Default.ExpandMore, null) }
                    }
                })
            }
        }
    }, confirmButton = { Button({ onUpdateOrder(currentOrder); onDismiss() }) { Text("Save") } }, dismissButton = { TextButton(onDismiss) { Text("Cancel") } })
}

@Composable
fun PanchangDisplay(
    todayPanchang: SthanikPanchang,
    selectedPanchang: SthanikPanchang,
    timezoneId: String,
    localizer: PanchangLocalizer,
    prefs: AppPreferences,
    isTodaySelected: Boolean,
    onSelectDate: () -> Unit,
    onResetToday: () -> Unit,
    onClickJulian: () -> Unit,
    onClickPlanets: () -> Unit,
    onClickSunMoon: () -> Unit,
    onClickKala: () -> Unit,
    onClickVara: () -> Unit
) {
    val config = LocalConfiguration.current
    val gridCols = if (config.screenWidthDp < 600) 2 else 4
    val gridIds = setOf(PanchangCardId.TITHI, PanchangCardId.NAKSHATRA, PanchangCardId.YOGA, PanchangCardId.KARANA, PanchangCardId.PRAHARA, PanchangCardId.ALERT_HEALTH, PanchangCardId.PLANETS_SUMMARY, PanchangCardId.SKY_VIEW, PanchangCardId.SUN_MOON_SUMMARY, PanchangCardId.KALA_SUMMARY, PanchangCardId.AYANA_RITU_SUMMARY)

    val cardOrder = remember(prefs.homeCardOrder) {
        val list = prefs.homeCardOrder.toMutableList()
        if (PanchangCardId.VEDIC_CLOCK !in list) list.add(1, PanchangCardId.VEDIC_CLOCK)
        if (PanchangCardId.SUN_MOON_SUMMARY !in list) list.add(2, PanchangCardId.SUN_MOON_SUMMARY)
        if (PanchangCardId.KALA_SUMMARY !in list) list.add(3, PanchangCardId.KALA_SUMMARY)
        if (PanchangCardId.AYANA_RITU_SUMMARY !in list) list.add(4, PanchangCardId.AYANA_RITU_SUMMARY)
        if (PanchangCardId.ALERT_HEALTH !in list) list.add(PanchangCardId.ALERT_HEALTH)
        if (PanchangCardId.PRAHARA !in list) list.add(PanchangCardId.PRAHARA)
        if (PanchangCardId.PLANETS_SUMMARY !in list) list.add(PanchangCardId.PLANETS_SUMMARY)
        if (PanchangCardId.SKY_VIEW !in list) list.add(PanchangCardId.SKY_VIEW)
        list
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        var i = 0
        while (i < cardOrder.size) {
            val id = cardOrder[i]
            if (id in gridIds) {
                val batch = mutableListOf<PanchangCardId>()
                var j = i
                while (j < cardOrder.size && cardOrder[j] in gridIds && batch.size < gridCols) { batch.add(cardOrder[j]); j++ }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    batch.forEach { bid -> PanchangCardDispatcher(bid, todayPanchang, selectedPanchang, localizer, timezoneId, prefs, isTodaySelected, onSelectDate, onResetToday, onClickJulian, onClickPlanets, onClickSunMoon, onClickKala, onClickVara, Modifier.weight(1f)) }
                    repeat(gridCols - batch.size) { Spacer(Modifier.weight(1f)) }
                }
                i = j
            } else {
                PanchangCardDispatcher(id, todayPanchang, selectedPanchang, localizer, timezoneId, prefs, isTodaySelected, onSelectDate, onResetToday, onClickJulian, onClickPlanets, onClickSunMoon, onClickKala, onClickVara, Modifier.fillMaxWidth())
                i++
            }
        }
    }
}

@Composable
fun PanchangCardDispatcher(
    id: PanchangCardId,
    todayPanchang: SthanikPanchang,
    selectedPanchang: SthanikPanchang,
    localizer: PanchangLocalizer,
    timezoneId: String,
    prefs: AppPreferences,
    isTodaySelected: Boolean,
    onSelectDate: () -> Unit,
    onResetToday: () -> Unit,
    onClickJulian: () -> Unit,
    onClickPlanets: () -> Unit,
    onClickSunMoon: () -> Unit,
    onClickKala: () -> Unit,
    onClickVara: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (id) {
        PanchangCardId.VARA_SUMMARY -> VaraHeroCard(todayPanchang, localizer, prefs, onClickVara, modifier)
        PanchangCardId.VEDIC_CLOCK -> VedicClockCard(todayPanchang, localizer, modifier)
        PanchangCardId.TITHI -> M3GridCard(todayPanchang.labels.tithi, todayPanchang.tithi.name, todayPanchang.tithi.endTimeLocal, { todayPanchang.tithi.progress.toFloat() }, localizer, modifier)
        PanchangCardId.NAKSHATRA -> M3GridCard(todayPanchang.labels.nakshatra, todayPanchang.nakshatra.name, todayPanchang.nakshatra.endTimeLocal, { todayPanchang.nakshatra.progress.toFloat() }, localizer, modifier)
        PanchangCardId.YOGA -> M3GridCard(todayPanchang.labels.yoga, todayPanchang.yoga.name, todayPanchang.yoga.endTimeLocal, { todayPanchang.yoga.progress.toFloat() }, localizer, modifier)
        PanchangCardId.KARANA -> M3GridCard(todayPanchang.labels.karana, todayPanchang.karana.name, todayPanchang.karana.endTimeLocal, { todayPanchang.karana.progress.toFloat() }, localizer, modifier)
        PanchangCardId.PRAHARA -> {
            val cp = todayPanchang.currentPrahara
            if (cp != null) {
                M3GridCard(todayPanchang.labels.currentPrahara, cp.name, cp.endTimeLocal, { cp.progress.toFloat() }, localizer, modifier)
            } else Spacer(modifier)
        }
        PanchangCardId.PLANETS_SUMMARY -> PlanetsSummaryCard(todayPanchang, localizer, onClickPlanets, modifier)
        PanchangCardId.MUHURTA -> MuhurtaCard(todayPanchang, localizer, modifier)
        PanchangCardId.SANDHYA_TIMES -> SandhyaTimesCard(todayPanchang, localizer, modifier)
        PanchangCardId.WESTERN_CALENDAR -> GregorianDetailsCard(selectedPanchang, localizer, timezoneId, isTodaySelected, onSelectDate, onResetToday, onClickJulian, modifier)
        PanchangCardId.ALERT_HEALTH -> NotificationHealthTile(LocalContext.current, modifier)
        PanchangCardId.SKY_VIEW -> SkyViewCard(todayPanchang, modifier)
        PanchangCardId.SUN_MOON_SUMMARY -> SunMoonSummaryCard(todayPanchang, localizer, timezoneId, onClickSunMoon, modifier)
        PanchangCardId.KALA_SUMMARY -> KalaSummaryCard(todayPanchang, localizer, onClickKala, modifier)
        PanchangCardId.AYANA_RITU_SUMMARY -> AyanaRituCard(todayPanchang, modifier)
    }
}

@Composable
fun AyanaRituCard(panchang: SthanikPanchang, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.aspectRatio(1f),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp).fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Text(panchang.labels.ayanaRituDetails.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, letterSpacing = 1.sp)
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(panchang.ayana, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(panchang.ritu, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
fun SunMoonSummaryCard(panchang: SthanikPanchang, localizer: PanchangLocalizer, timezoneId: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.aspectRatio(1f).clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp).fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Text(panchang.labels.sunMoonDetails.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, letterSpacing = 1.sp)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.WbSunny, null, modifier = Modifier.size(16.dp), tint = Color(0xFFFBC02D))
                    Text(localizer.formatNumber(formatTime(panchang.sunrise, timezoneId)), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Icon(Icons.Default.WbTwilight, null, modifier = Modifier.size(16.dp), tint = Color(0xFFF57C00))
                    Text(localizer.formatNumber(formatTime(panchang.sunset, timezoneId)), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Brightness2, null, modifier = Modifier.size(16.dp), tint = Color(0xFF90A4AE))
                    Text(panchang.moonrise?.let { localizer.formatNumber(formatTime(it, timezoneId)) } ?: "--:--", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Icon(Icons.Default.Brightness3, null, modifier = Modifier.size(16.dp), tint = Color(0xFF78909C))
                    Text(panchang.moonset?.let { localizer.formatNumber(formatTime(it, timezoneId)) } ?: "--:--", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Icon(Icons.Default.OpenInFull, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SunMoonDetailScreen(panchang: SthanikPanchang, localizer: PanchangLocalizer, timezoneId: String, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Scaffold(
                topBar = {
                    CenterAlignedTopAppBar(
                        title = { Text(panchang.labels.sunMoonDetails) },
                        navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, null) } }
                    )
                }
            ) { padding ->
                LazyColumn(modifier = Modifier.padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    item {
                        CardSection(panchang.labels.sunrise + " & " + panchang.labels.sunset) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                DetailRow(panchang.labels.sunrise, formatTime(panchang.sunrise, timezoneId), localizer, Icons.Default.WbSunny, Color(0xFFFBC02D))
                                DetailRow(panchang.labels.sunset, formatTime(panchang.sunset, timezoneId), localizer, Icons.Default.WbTwilight, Color(0xFFF57C00))
                                DetailRow(panchang.labels.madhyahna, formatTime(panchang.madhyahna, timezoneId), localizer, Icons.Default.VerticalAlignCenter, MaterialTheme.colorScheme.primary)
                                DetailRow(panchang.labels.madhyaratri, formatTime(panchang.madhyaratri, timezoneId), localizer, Icons.Default.VerticalAlignBottom, MaterialTheme.colorScheme.secondary)
                                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                                DetailRow(panchang.labels.dinamana, panchang.dayDuration, localizer, Icons.Default.Timer, MaterialTheme.colorScheme.outline)
                                DetailRow(panchang.labels.ratrimana, panchang.nightDuration, localizer, Icons.Default.TimerOff, MaterialTheme.colorScheme.outline)
                            }
                        }
                    }
                    item {
                        CardSection(panchang.labels.moonrise + " & " + panchang.labels.moonset) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                DetailRow(panchang.labels.moonrise, panchang.moonrise?.let { formatTime(it, timezoneId) } ?: "--:--", localizer, Icons.Default.Brightness2, Color(0xFF90A4AE))
                                DetailRow(panchang.labels.moonset, panchang.moonset?.let { formatTime(it, timezoneId) } ?: "--:--", localizer, Icons.Default.Brightness3, Color(0xFF78909C))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun KalaSummaryCard(panchang: SthanikPanchang, localizer: PanchangLocalizer, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.aspectRatio(1f).clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp).fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Text(panchang.labels.kalaCalculation.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, letterSpacing = 1.sp)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                KalaSummaryRow(panchang.labels.rahuKaalam, panchang.rahuKaalam, localizer)
                KalaSummaryRow(panchang.labels.yamaganda, panchang.yamaganda, localizer)
                KalaSummaryRow(panchang.labels.gulikaKaalam, panchang.gulikaKaalam, localizer)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Icon(Icons.Default.OpenInFull, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
            }
        }
    }
}

@Composable
fun KalaSummaryRow(label: String, window: TimeWindow?, localizer: PanchangLocalizer) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(window?.let { localizer.formatNumber(it.startTimeLocal) } ?: "--:--", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KalaDetailScreen(panchang: SthanikPanchang, localizer: PanchangLocalizer, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Scaffold(
                topBar = {
                    CenterAlignedTopAppBar(
                        title = { Text(panchang.labels.kalaDetails) },
                        navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, null) } }
                    )
                }
            ) { padding ->
                LazyColumn(modifier = Modifier.padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    item {
                        CardSection(panchang.labels.kalaCalculation) {
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                KalaDetailItem(panchang.labels.rahuKaalam, panchang.rahuKaalam, localizer, Icons.Default.Block, MaterialTheme.colorScheme.error)
                                KalaDetailItem(panchang.labels.yamaganda, panchang.yamaganda, localizer, Icons.Default.Warning, Color(0xFFF57C00))
                                KalaDetailItem(panchang.labels.gulikaKaalam, panchang.gulikaKaalam, localizer, Icons.Default.History, MaterialTheme.colorScheme.secondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun KalaDetailItem(label: String, window: TimeWindow?, localizer: PanchangLocalizer, icon: ImageVector, iconColor: Color) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, null, modifier = Modifier.size(24.dp), tint = iconColor)
            Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(8.dp)) {
            Text(
                window?.let { localizer.formatNumber("${it.startTimeLocal} - ${it.endTimeLocal}") } ?: "--:--",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun DetailRow(label: String, value: String, localizer: PanchangLocalizer, icon: ImageVector, iconColor: Color) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, null, modifier = Modifier.size(20.dp), tint = iconColor)
            Text(label, style = MaterialTheme.typography.bodyLarge)
        }
        Text(localizer.formatNumber(value), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun SkyViewCard(panchang: SthanikPanchang, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Card(
        modifier = modifier.aspectRatio(1f).clickable {
            val intent = Intent(context, SkyCanvasActivity::class.java).apply {
                putParcelableArrayListExtra("PLANET_SKY_POSITIONS", ArrayList(panchang.planetSkyPositions))
                putParcelableArrayListExtra("SKY_MARKERS", ArrayList(panchang.skyMarkers))
                putStringArrayListExtra("CARDINAL_POINTS", ArrayList(panchang.cardinalPoints))
            }
            context.startActivity(intent)
        },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp).fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Text("SKY VIEW", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, letterSpacing = 1.sp)
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Icon(
                    Icons.Default.Explore,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(8.dp))
                Text("Explore Sky", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Icon(Icons.Default.OpenInFull, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
            }
        }
    }
}

@Composable
fun NotificationHealthTile(context: Context, modifier: Modifier = Modifier) {
    var refreshCounter by remember { mutableStateOf(0) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshCounter++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val healthStatus = remember(refreshCounter) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val areNotifsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()

        val canScheduleExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else true

        val isIgnoringBattery = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            powerManager.isIgnoringBatteryOptimizations(context.packageName)
        } else true

        val isRestricted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? android.app.usage.UsageStatsManager
            val bucket = usageStatsManager?.appStandbyBucket ?: 0
            bucket == 45 // STANDBY_BUCKET_RESTRICTED
        } else false

        val isDndActive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            notificationManager.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        } else false

        when {
            !areNotifsEnabled -> HealthState.ERROR_NOTIF_DISABLED
            !canScheduleExact -> HealthState.ERROR_EXACT_ALARM_DENIED
            isRestricted || !isIgnoringBattery -> HealthState.WARNING_BATTERY_RESTRICTED
            isDndActive -> HealthState.INFO_DND_ACTIVE
            else -> HealthState.PERFECT
        }
    }

    Card(
        modifier = modifier
            .aspectRatio(1f),
        colors = CardDefaults.cardColors(
            containerColor = when(healthStatus) {
                HealthState.PERFECT -> MaterialTheme.colorScheme.primaryContainer
                HealthState.WARNING_BATTERY_RESTRICTED, HealthState.INFO_DND_ACTIVE -> Color(0xFFFFF9C4) // Amber/Yellow
                else -> MaterialTheme.colorScheme.errorContainer
            }
        ),
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp).fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "ALERT HEALTH",
                style = MaterialTheme.typography.labelSmall,
                color = if (healthStatus == HealthState.PERFECT) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                letterSpacing = 1.sp
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = when(healthStatus) {
                        HealthState.PERFECT -> Icons.Default.CheckCircle
                        HealthState.WARNING_BATTERY_RESTRICTED -> Icons.Default.BatteryAlert
                        HealthState.INFO_DND_ACTIVE -> Icons.Default.DoNotDisturbOn
                        else -> Icons.Default.Error
                    },
                    contentDescription = null,
                    tint = when(healthStatus) {
                        HealthState.PERFECT -> MaterialTheme.colorScheme.primary
                        HealthState.WARNING_BATTERY_RESTRICTED, HealthState.INFO_DND_ACTIVE -> Color(0xFFFBC02D) // Darker Yellow
                        else -> MaterialTheme.colorScheme.error
                    },
                    modifier = Modifier.size(32.dp)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = getHealthMessage(healthStatus),
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 12.sp
                )
            }
            if (healthStatus != HealthState.PERFECT) {
                TextButton(
                    onClick = { handleHealthFix(context, healthStatus) },
                    modifier = Modifier.height(32.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("FIX NOW", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold)
                }
            } else {
                Text(
                    "All Systems Active",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f)
                )
            }
        }
    }
}

fun getHealthMessage(state: HealthState): String = when(state) {
    HealthState.PERFECT -> "Active"
    HealthState.ERROR_NOTIF_DISABLED -> "Notifications Blocked"
    HealthState.ERROR_EXACT_ALARM_DENIED -> "Alarms Restricted"
    HealthState.WARNING_BATTERY_RESTRICTED -> "Battery Restricted"
    HealthState.INFO_DND_ACTIVE -> "DND Mode Active"
}

fun handleHealthFix(context: Context, state: HealthState) {
    val intent = when(state) {
        HealthState.ERROR_NOTIF_DISABLED -> {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        }
        HealthState.ERROR_EXACT_ALARM_DENIED -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                    data = Uri.parse("package:${context.packageName}")
                }
            } else null
        }
        HealthState.WARNING_BATTERY_RESTRICTED -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            } else null
        }
        HealthState.INFO_DND_ACTIVE -> {
            Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
        }
        else -> null
    }

    try {
        intent?.let { context.startActivity(it) }
    } catch (e: Exception) {
        // Fallback to general app settings if specific intent fails
        try {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            })
        } catch (ex: Exception) {}
    }
}

@Composable
fun VaraHeroCard(panchang: SthanikPanchang, localizer: PanchangLocalizer, prefs: AppPreferences, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val labels = panchang.labels
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(28.dp),
        modifier = modifier.clickable { onClick() }
    ) {
        Column(modifier = Modifier.padding(vertical = 24.dp, horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val yrL = if (prefs.yearSystem == YearSystem.VIKRAM) labels.vikram else labels.shaka
            val yrV = if (prefs.yearSystem == YearSystem.VIKRAM) panchang.vikramSamvat else panchang.shakaSamvat
            val samvatsaraName = if (prefs.yearSystem == YearSystem.VIKRAM) panchang.vikramSamvatsaraName else panchang.shakaSamvatsaraName
            
            Text(
                text = "$yrL ${localizer.formatNumber(yrV)} $samvatsaraName ${labels.samvatsara}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            
            Spacer(Modifier.height(8.dp))
            Text(panchang.vara.name, style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(
                text = "${panchang.lunarMonth} ${panchang.paksha} ${panchang.tithi.name}",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                textAlign = TextAlign.Center
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaraDetailScreen(panchang: SthanikPanchang, localizer: PanchangLocalizer, prefs: AppPreferences, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Scaffold(
                topBar = {
                    CenterAlignedTopAppBar(
                        title = { Text(panchang.labels.varaDetails) },
                        navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, null) } }
                    )
                }
            ) { padding ->
                LazyColumn(modifier = Modifier.padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.primaryContainer)) {
                            Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                val yrL = if (prefs.yearSystem == YearSystem.VIKRAM) panchang.labels.vikram else panchang.labels.shaka
                                val yrV = if (prefs.yearSystem == YearSystem.VIKRAM) panchang.vikramSamvat else panchang.shakaSamvat
                                val samvatsaraName = if (prefs.yearSystem == YearSystem.VIKRAM) panchang.vikramSamvatsaraName else panchang.shakaSamvatsaraName
                                
                                Text(
                                    text = "$yrL ${localizer.formatNumber(yrV)} $samvatsaraName ${panchang.labels.samvatsara}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(12.dp))
                                Text(panchang.vara.name, style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                                Text(panchang.lunarMonth, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text(panchang.paksha, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
                            }
                        }
                    }
                    
                    item {
                        CardSection(panchang.labels.astronomicalData) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                DetailRow(panchang.labels.ayana, panchang.ayana, localizer, Icons.Default.SwapCalls, MaterialTheme.colorScheme.primary)
                                DetailRow(panchang.labels.ritu, panchang.ritu, localizer, Icons.Default.WbSunny, MaterialTheme.colorScheme.secondary)
                                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                                DetailRow(panchang.labels.sunRashi, panchang.sunRashi, localizer, Icons.Default.BrightnessHigh, Color(0xFFFBC02D))
                                DetailRow(panchang.labels.moonRashi, panchang.moonRashi, localizer, Icons.Default.BrightnessLow, Color(0xFF90A4AE))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VedicClockCard(panchang: SthanikPanchang, localizer: PanchangLocalizer, modifier: Modifier = Modifier) {
    val baseVt = panchang.vedicTime ?: return

    // Local state to allow fluid ticking without recalculating the whole Panchang
    var ghati by remember(baseVt) { mutableIntStateOf(baseVt.ghati) }
    var pala by remember(baseVt) { mutableIntStateOf(baseVt.pala) }
    var vipala by remember(baseVt) { mutableIntStateOf(baseVt.vipala) }

    // High-frequency tick: 1 Vipala = 0.4 seconds
    LaunchedEffect(baseVt) {
        while (true) {
            kotlinx.coroutines.delay(1000)
            vipala++
            if (vipala >= 60) {
                vipala = 0
                pala++
            }
            if (pala >= 60) {
                pala = 0
                ghati++
            }
        }
    }

    Card(modifier, colors = CardDefaults.cardColors(MaterialTheme.colorScheme.primaryContainer), shape = RoundedCornerShape(28.dp)) {
        Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                panchang.labels.vedicClock.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                letterSpacing = 1.sp
            )
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                // Pass Int directly, let Item handle the "00" formatting
                VedicUnitItem(panchang.labels.ghati, ghati, localizer)
                VedicUnitItem(panchang.labels.pala, pala, localizer)
                VedicUnitItem(panchang.labels.vipala, vipala, localizer)
            }
        }
    }
}

@Composable
fun VedicUnitItem(label: String, value: Int, localizer: PanchangLocalizer) {
    // Optimization: remember the formatted string so it only updates when 'value' changes
    val displayValue = remember(value, localizer) {
        localizer.formatNumber(value.toString().padStart(2, '0'))
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = displayValue,
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold
        )
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(0.7f))
    }
}

@Composable
fun M3GridCard(
    label: String,
    value: String,
    endTime: String?,
    progress: () -> Float, // Changed to a lambda to avoid parent recomposition
    localizer: PanchangLocalizer,
    modifier: Modifier = Modifier
) {
    val configuration = LocalConfiguration.current
    val isTablet = configuration.screenWidthDp >= 600

    val internalPadding = if (isTablet) 24.dp else 18.dp
    val titleStyle = if (isTablet) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall
    val headStyle = if (isTablet) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineSmall

    Card(
        modifier = modifier.aspectRatio(1f),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(internalPadding)
                .fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 1. Title
            Text(
                text = label.uppercase(),
                style = titleStyle,
                color = MaterialTheme.colorScheme.primary,
                letterSpacing = 1.2.sp,
                fontWeight = FontWeight.ExtraBold
            )

            // 2. Center Content
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    fontWeight = FontWeight.Medium
                )

                if (endTime != null) {
                    Text(
                        text = localizer.formatNumber("Ends $endTime"),
                        style = headStyle,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // 3. Optimized Progress Bar
            // Using the lambda 'progress' prevents the whole Card from recomposing
            LinearProgressIndicator(
                progress = { progress().coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isTablet) 10.dp else 8.dp)
                    .clip(CircleShape)
                    .graphicsLayer {
                        // Using graphicsLayer helps smooth out animations/updates
                        // during scrolling by offloading to the GPU
                        clip = true
                    },
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f),
                strokeCap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun MuhurtaCard(panchang: SthanikPanchang, localizer: PanchangLocalizer, modifier: Modifier = Modifier) {
    val ct = System.currentTimeMillis()
    val cm = panchang.muhurtas.find { ct >= it.startTimeUtc && ct < it.endTimeUtc }
    if (cm != null) {
        Card(modifier, colors = CardDefaults.cardColors(MaterialTheme.colorScheme.secondaryContainer), shape = RoundedCornerShape(28.dp)) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(panchang.labels.currentMuhurta, style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(8.dp))
                Text(cm.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("${localizer.formatNumber(cm.startTimeLocal)} - ${localizer.formatNumber(cm.endTimeLocal)}")
                val p = (ct - cm.startTimeUtc).toFloat() / (cm.endTimeUtc - cm.startTimeUtc).toFloat()
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(progress = { p.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(8.dp), strokeCap = StrokeCap.Round)
            }
        }
    }
}

@Composable
fun SandhyaTimesCard(panchang: SthanikPanchang, localizer: PanchangLocalizer, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceVariant), shape = RoundedCornerShape(28.dp)) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(panchang.labels.kalaCalculation, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(12.dp))
            panchang.pratahSandhya?.let {
                SandhyaRow(it.name, it.startTimeLocal, it.endTimeLocal, localizer)
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp), thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
            panchang.sayamSandhya?.let {
                SandhyaRow(it.name, it.startTimeLocal, it.endTimeLocal, localizer)
            }
        }
    }
}

@Composable
fun SandhyaRow(label: String, start: String, end: String, localizer: PanchangLocalizer) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(8.dp)) {
            Text(
                "${localizer.formatNumber(start)} - ${localizer.formatNumber(end)}",
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

@Composable
fun TimeDisplayHero(label: String, time: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f))
        Text(time, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun SummaryInfoItem(label: String, value: String, onPrimary: Boolean = false) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (onPrimary) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = if (onPrimary) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun GregorianDetailsCard(panchang: SthanikPanchang, localizer: PanchangLocalizer, timezoneId: String, isTodaySelected: Boolean, onSelectDate: () -> Unit, onResetToday: () -> Unit, onClickJulian: () -> Unit, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(28.dp), tonalElevation = 1.dp, modifier = modifier.fillMaxWidth().clickable { onClickJulian() }) {
        Column(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Western Calendar", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                Row {
                    IconButton(onClick = onSelectDate) { Icon(Icons.Default.CalendarMonth, null, tint = MaterialTheme.colorScheme.primary) }
                    if (!isTodaySelected) IconButton(onClick = onResetToday) { Icon(Icons.Default.RestartAlt, null, tint = MaterialTheme.colorScheme.secondary) }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    formatFullDate(panchang.date, timezoneId),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (isTodaySelected) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            "TODAY",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), thickness = 0.5.dp)
            TransitionItem("Tithi Transition", panchang.tithi.name, localizer.getTithiName((panchang.tithi.number % 30) + 1), panchang.tithi.endTimeLocal, localizer)
        }
    }
}

@Composable
fun TransitionItem(label: String, from: String, to: String, at: String, localizer: PanchangLocalizer) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(from, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Icon(Icons.Default.Today, null, modifier = Modifier.size(16.dp).padding(horizontal = 4.dp), tint = MaterialTheme.colorScheme.outline)
            Text(to, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = RoundedCornerShape(8.dp)) { Text(localizer.formatNumber(at), modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onTertiaryContainer) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PanchangTopBar(appTitle: String, cityName: String, onMenuClick: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(
        title = {
            Column {
                Text(appTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.LocationOn, null, Modifier.size(14.dp), MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(4.dp))
                    Text(cityName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        navigationIcon = { IconButton(onClick = onMenuClick) { Icon(Icons.Default.Menu, null) } },
        actions = actions
    )
}

@Composable
fun LanguageSettingsDialog(curr: LanguageScript, onUpdate: (LanguageScript) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Language & Script") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { LanguageScript.entries.forEach { s ->
            Row(Modifier.fillMaxWidth().clickable { onUpdate(s) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                RadioButton(curr == s, { onUpdate(s) })
                Spacer(Modifier.width(12.dp))
                Text(s.name.replace("_", " ").lowercase().capitalizeWords())
            }
        } }
    }, confirmButton = { TextButton(onDismiss) { Text("Done") } })
}

@Composable
fun CalculationSettingsDialog(ayan: AyanamsaType, lun: LunarMonthSystem, yr: YearSystem, onA: (AyanamsaType) -> Unit, onL: (LunarMonthSystem) -> Unit, onY: (YearSystem) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Calculation System") }, text = {
        Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            // 1. Year System (Top)
            Text("Year System", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            YearSystem.entries.forEach { s ->
                Row(Modifier.fillMaxWidth().clickable {
                    onY(s)
                    if (s == YearSystem.SHAKA) onL(LunarMonthSystem.AMANTA)
                    else if (s == YearSystem.VIKRAM) onL(LunarMonthSystem.PURNIMANTA)
                }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(yr == s, {
                        onY(s)
                        if (s == YearSystem.SHAKA) onL(LunarMonthSystem.AMANTA)
                        else if (s == YearSystem.VIKRAM) onL(LunarMonthSystem.PURNIMANTA)
                    })
                    Spacer(Modifier.width(8.dp))
                    Text(s.name.lowercase().capitalizeWords())
                }
            }

            HorizontalDivider()

            // 2. Lunar Month System
            Column {
                Text("Lunar Month System", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                LunarMonthSystem.entries.forEach { s ->
                    Row(Modifier.fillMaxWidth().clickable { onL(s) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(lun == s, { onL(s) })
                        Spacer(Modifier.width(8.dp))
                        Text(s.name.lowercase().capitalizeWords())
                    }
                }
                Text(
                    text = "Auto-selected. Tap to change.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 32.dp, top = 2.dp)
                )
            }

            HorizontalDivider()

            // 3. Ayanamsa (Last)
            Text("Ayanamsa", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            AyanamsaType.entries.forEach { t ->
                Row(Modifier.fillMaxWidth().clickable { onA(t) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(ayan == t, { onA(t) })
                    Spacer(Modifier.width(8.dp))
                    Text(t.name.replace("_", " ").lowercase().capitalizeWords())
                }
            }
        }
    }, confirmButton = { TextButton(onDismiss) { Text("Done") } })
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
        if (currentScreen == ReminderScreenType.DASHBOARD) onDismiss()
        else currentScreen = ReminderScreenType.DASHBOARD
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
                        }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                    }
                )
            },
            floatingActionButton = {
                if (currentScreen == ReminderScreenType.CUSTOM) {
                    FloatingActionButton(onClick = { showCustomEditor = CustomCombination(UUID.randomUUID().toString(), "") }) {
                        Icon(Icons.Default.Add, "Add")
                    }
                }
            }
        ) { padding ->
            LazyColumn(modifier = Modifier.padding(padding)) {
                if (currentScreen == ReminderScreenType.DASHBOARD) {
                    item {
                        ListItem(headlineContent = { Text("Master Notifications") }, trailingContent = { Switch(preferences.notificationEnabled, onUpdateNotifications) })
                        HorizontalDivider()
                    }
                    item {
                        Text("Recommended", modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.titleSmall)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
                            QuickSetupCard("Brahma Muhurta", "Daily Alarm", Icons.Default.Alarm) { selectedReminderId = "muhurta_2" to "Brahma Muhurta" }
                            QuickSetupCard("Ekadashi", "Vrat Reminder", Icons.Default.NotificationsActive) { selectedReminderId = "vrat_ekadashi" to "Ekadashi" }
                            QuickSetupCard("Rahu Kaalam", "Daily Alert", Icons.Default.Info) { selectedReminderId = "kala_rahu" to "Rahu Kaalam" }
                        }
                    }
                    item { Text("Categories", modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.titleSmall) }
                    item {
                        CategoryItem("Daily Muhurtas", "Brahma Muhurta, Abhijit, Rahu Kaalam...", Icons.Default.WbSunny) { currentScreen = ReminderScreenType.DAILY_MUHURTAS }
                        CategoryItem("Panchang Changes", "Tithi, Nakshatra, Rashi entry/exit", Icons.Default.AutoGraph) { currentScreen = ReminderScreenType.PANCHANG_CHANGES }
                        CategoryItem("Vrats & Festivals", "Ekadashi, Sankashti, Purnima...", Icons.Default.CalendarToday) { currentScreen = ReminderScreenType.VRATS_FESTIVALS }
                        CategoryItem("Custom Combinations", "e.g., Pushya + Thursday", Icons.Default.Star) { currentScreen = ReminderScreenType.CUSTOM }
                    }
                } else if (currentScreen == ReminderScreenType.CUSTOM) {
                    if (preferences.customCombinations.isEmpty()) {
                        item { Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { Text("No custom combinations.", color = MaterialTheme.colorScheme.onSurfaceVariant) } }
                    } else {
                        items(preferences.customCombinations) { combo ->
                            val cfg = preferences.reminders[combo.id] ?: ReminderConfig(combo.id)
                            ListItem(
                                headlineContent = { Text(combo.name.ifBlank { "Untitled" }) },
                                supportingContent = { Text(listOfNotNull(combo.tithi?.let { "Tithi #$it" }, combo.nakshatra?.let { "Nakshatra #$it" }, combo.vara?.let { localizer.getVaraName(it) }).joinToString(" + ")) },
                                trailingContent = { Row(verticalAlignment = Alignment.CenterVertically) { Switch(cfg.isEnabled, { if (it) selectedReminderId = combo.id to combo.name else onSaveReminder(cfg.copy(isEnabled = false)) }, enabled = preferences.notificationEnabled); IconButton(onClick = { onDeleteCustomCombination(combo.id) }) { Icon(Icons.Default.Delete, "Delete", tint = MaterialTheme.colorScheme.error) } } },
                                modifier = Modifier.clickable { showCustomEditor = combo }
                            )
                        }
                    }
                } else {
                    val list = when (currentScreen) {
                        ReminderScreenType.DAILY_MUHURTAS -> mutableListOf<Pair<String, String>>().apply { if (todayPanchang != null) { todayPanchang.muhurtas.forEach { add("muhurta_${it.number}" to it.name) } }; addAll(listOf("kala_rahu" to "Rahu Kaalam", "kala_yama" to "Yamaganda", "kala_gulika" to "Gulika Kaalam")) }
                        ReminderScreenType.PANCHANG_CHANGES -> listOf("change_tithi" to "Tithi Transition", "change_nakshatra" to "Nakshatra Transition", "change_rashi" to "Rashi Transition")
                        ReminderScreenType.VRATS_FESTIVALS -> listOf("vrat_ekadashi" to "Ekadashi", "vrat_sankashti" to "Sankashti Chaturthi", "vrat_purnima" to "Purnima", "vrat_amavasya" to "Amavasya")
                        else -> emptyList()
                    }
                    items(list) { (id, name) ->
                        val cfg = preferences.reminders[id] ?: ReminderConfig(id)
                        ListItem(
                            headlineContent = { Text(name) },
                            supportingContent = { Text(if (cfg.isEnabled) "${cfg.alertStyle.name.lowercase().capitalizeWords()} - ${cfg.leadTimeMinutes}m before" else "Disabled") },
                            trailingContent = { Switch(cfg.isEnabled, { if (it) selectedReminderId = id to name else onSaveReminder(cfg.copy(isEnabled = false)) }, enabled = preferences.notificationEnabled) },
                            modifier = Modifier.clickable(enabled = preferences.notificationEnabled) { selectedReminderId = id to name }
                        )
                    }
                }
            }
        }
        if (selectedReminderId != null) {
            ModalBottomSheet(onDismissRequest = { selectedReminderId = null }, sheetState = sheetState) {
                ReminderConfigSheet(selectedReminderId!!.second, preferences.reminders[selectedReminderId!!.first] ?: ReminderConfig(selectedReminderId!!.first), { onSaveReminder(it); selectedReminderId = null })
            }
        }
        if (showCustomEditor != null) {
            CustomCombinationEditor(showCustomEditor!!, localizer, { onSaveCustomCombination(it); showCustomEditor = null }, { showCustomEditor = null })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomCombinationEditor(combination: CustomCombination, localizer: PanchangLocalizer, onSave: (CustomCombination) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(combination.name) }
    var tithi by remember { mutableStateOf(combination.tithi) }
    var nak by remember { mutableStateOf(combination.nakshatra) }
    var vara by remember { mutableStateOf(combination.vara) }
    var yoga by remember { mutableStateOf(combination.yoga) }
    var karana by remember { mutableStateOf(combination.karana) }

    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (combination.name.isBlank()) "New Combination" else "Edit Combination") }, text = {
        Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth())
            PanchangPicker("Tithi", tithi, (1..30).toList(), { if (it == null) "None" else "#$it ${localizer.getTithiName(it)}" }) { tithi = it }
            PanchangPicker("Nakshatra", nak, (1..27).toList(), { if (it == null) "None" else "#$it ${localizer.getNakshatraName(it)}" }) { nak = it }
            PanchangPicker("Weekday", vara, (1..7).toList(), { if (it == null) "None" else localizer.getVaraName(it) }) { vara = it }
            PanchangPicker("Yoga", yoga, (1..27).toList(), { if (it == null) "None" else "#$it ${localizer.getYogaName(it)}" }) { yoga = it }
            PanchangPicker("Karana", karana, (1..60).toList(), { if (it == null) "None" else "#$it ${localizer.getKaranaName(it)}" }) { karana = it }
        }
    }, confirmButton = { Button(onClick = { onSave(combination.copy( name = name, tithi = tithi, nakshatra = nak, vara = vara, yoga = yoga, karana = karana)) }) { Text("Save") } }, dismissButton = { TextButton(onDismiss) { Text("Cancel") } })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> PanchangPicker(label: String, current: T?, options: List<T>, format: (T?) -> String, onSelected: (T?) -> Unit) {
    var exp by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(exp, { exp = !exp }) {
        OutlinedTextField(format(current), {}, readOnly = true, label = { Text(label) }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(exp) }, modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth())
        ExposedDropdownMenu(exp, { exp = false }) {
            DropdownMenuItem(text = { Text("None") }, onClick = { onSelected(null); exp = false })
            options.forEach { o -> DropdownMenuItem(text = { Text(format(o)) }, onClick = { onSelected(o); exp = false }) }
        }
    }
}

@Composable
fun QuickSetupCard(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    Card(modifier = Modifier.width(160.dp).padding(8.dp).clickable { onClick() }, colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceVariant)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
fun CategoryItem(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    ListItem(headlineContent = { Text(title) }, supportingContent = { Text(subtitle) }, leadingContent = { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) }, modifier = Modifier.clickable { onClick() })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderConfigSheet(reminderName: String, current: ReminderConfig, onSave: (ReminderConfig) -> Unit) {
    var style by remember { mutableStateOf(current.alertStyle) }
    var time by remember { mutableStateOf(current.leadTimeMinutes.toFloat()) }
    Column(modifier = Modifier.padding(24.dp).padding(bottom = 32.dp)) {
        Text(reminderName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(24.dp))
        Text("Alert Style", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Row {
            FilterChip(style == AlertStyle.ALARM, { style = AlertStyle.ALARM }, label = { Text("Alarm") }, leadingIcon = { if (style == AlertStyle.ALARM) Icon(Icons.Default.Alarm, null, Modifier.size(18.dp)) })
            Spacer(Modifier.width(8.dp))
            FilterChip(style == AlertStyle.NOTIFICATION, { style = AlertStyle.NOTIFICATION }, label = { Text("Notification") }, leadingIcon = { if (style == AlertStyle.NOTIFICATION) Icon(Icons.Default.Notifications, null, Modifier.size(18.dp)) })
        }
        Spacer(Modifier.height(24.dp))
        Text("Remind me before", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Slider(time, { time = it }, valueRange = 0f..60f, steps = 11)
        Text("${time.toInt()} minutes before", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(32.dp))
        Button({ onSave(current.copy(isEnabled = true, alertStyle = style, leadTimeMinutes = time.toInt())) }, Modifier.fillMaxWidth()) { Text("Set Reminder") }
    }
}

enum class ReminderScreenType { DASHBOARD, DAILY_MUHURTAS, PANCHANG_CHANGES, VRATS_FESTIVALS, CUSTOM }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JulianDetailScreen(panchang: SthanikPanchang, localizer: PanchangLocalizer, prefs: AppPreferences, timezoneId: String, onSelectDate: () -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Scaffold(topBar = { CenterAlignedTopAppBar(title = { Text("Pachyatya Dinadarshika") }, navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, null) } }, actions = { IconButton(onClick = onSelectDate) { Icon(Icons.Default.CalendarMonth, null) } }) }) { padding ->
                LazyColumn(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    item { Spacer(Modifier.height(8.dp)) }
                    item { Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.primaryContainer)) { Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text(formatFullDate(panchang.date, timezoneId), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary); Spacer(Modifier.height(8.dp)); Text("${panchang.vara.name}, ${panchang.lunarMonth}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center); Text("${panchang.paksha} ${panchang.tithi.name}", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center); Spacer(Modifier.height(12.dp)); val yrL = if (prefs.yearSystem == YearSystem.VIKRAM) panchang.labels.vikram else panchang.labels.shaka; val yrV = if (prefs.yearSystem == YearSystem.VIKRAM) panchang.vikramSamvat else panchang.shakaSamvat; Text("$yrL ${localizer.formatNumber(yrV)} • ${panchang.samvatsara}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(0.8f), textAlign = TextAlign.Center); Spacer(Modifier.height(16.dp)); HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(0.1f)); Spacer(Modifier.height(16.dp)); Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) { TimeDisplaySmall(panchang.labels.sunrise, localizer.formatNumber(formatTime(panchang.sunrise, timezoneId))); TimeDisplaySmall(panchang.labels.sunset, localizer.formatNumber(formatTime(panchang.sunset, timezoneId))) }; Spacer(Modifier.height(12.dp)); Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) { if (panchang.moonrise != null) { TimeDisplaySmall(panchang.labels.moonrise, localizer.formatNumber(formatTime(panchang.moonrise, timezoneId))) }; if (panchang.moonset != null) { TimeDisplaySmall(panchang.labels.moonset, localizer.formatNumber(formatTime(panchang.moonset, timezoneId))) } } } } }
                    item { CardSection("Panchanga") { Column(verticalArrangement = Arrangement.spacedBy(16.dp)) { val prev = if (panchang.vara.number == 1) 7 else panchang.vara.number - 1; TransitionItem("Vara Transition", localizer.getVaraName(prev), panchang.vara.name, formatTime(panchang.sunrise, timezoneId), localizer); TransitionItem("Tithi Ends", panchang.tithi.name, localizer.getTithiName((panchang.tithi.number % 30) + 1), panchang.tithi.endTimeLocal, localizer); TransitionItem("Nakshatra Ends", panchang.nakshatra.name, localizer.getNakshatraName((panchang.nakshatra.number % 27) + 1), panchang.nakshatra.endTimeLocal, localizer); TransitionItem("Yoga Ends", panchang.yoga.name, localizer.getYogaName((panchang.yoga.number % 27) + 1), panchang.yoga.endTimeLocal, localizer); TransitionItem("Karana Ends", panchang.karana.name, localizer.getKaranaName((panchang.karana.number % 60) + 1), panchang.karana.endTimeLocal, localizer) } } }

                    item { Text("Planet Positions & Transits", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }

                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            shape = RoundedCornerShape(28.dp)
                        ) {
                            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                                val pids = listOf(SweConst.SE_SUN, SweConst.SE_MOON, SweConst.SE_MARS, SweConst.SE_MERCURY, SweConst.SE_JUPITER, SweConst.SE_VENUS, SweConst.SE_SATURN, SweConst.SE_TRUE_NODE, 100)
                                pids.forEachIndexed { index, pid ->
                                    val tr = panchang.julianTransits.find { it.planetId == pid }
                                    val pos = panchang.planetPositions.find { it.planetId == pid }
                                    if (pos != null) {
                                        PlanetUniformRow(pos, tr, localizer)
                                        if (index < pids.size - 1) {
                                            HorizontalDivider(
                                                thickness = 0.5.dp,
                                                color = MaterialTheme.colorScheme.outlineVariant,
                                                modifier = Modifier.padding(horizontal = 16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }
}

@Composable
fun TimeDisplaySmall(label: String, time: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(0.7f))
        Text(time, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

fun getCityName(context: Context, lat: Double, lon: Double, onResult: (String) -> Unit) {
    val geocoder = Geocoder(context, java.util.Locale.getDefault())
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            geocoder.getFromLocation(lat, lon, 1) { addresses -> onResult(addresses.firstOrNull()?.let { it.locality ?: it.subAdminArea } ?: "Unknown") }
        } else {
            @Suppress("DEPRECATION")
            val addresses = geocoder.getFromLocation(lat, lon, 1)
            onResult(addresses?.firstOrNull()?.let { it.locality ?: it.subAdminArea } ?: "Unknown")
        }
    } catch (e: Exception) { onResult("Location Set") }
}

fun String.capitalizeWords(): String = split(" ").joinToString(" ") { it.replaceFirstChar { it.uppercase() } }

private fun hasLocationPermission(context: Context): Boolean = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

fun formatTime(timestamp: Long, timezoneId: String): String = Instant.ofEpochMilli(timestamp).atZone(TimeUtils.getSafeZoneId(timezoneId)).format(DateTimeFormatter.ofPattern("HH:mm"))

@Composable
fun CardSection(title: String, actions: @Composable () -> Unit = {}, content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(28.dp), tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                actions()
            }
            Spacer(modifier = Modifier.height(16.dp))
            content()
        }
    }
}

fun formatFullDate(timestamp: Long, timezoneId: String): String {
    return Instant.ofEpochMilli(timestamp)
        .atZone(TimeUtils.getSafeZoneId(timezoneId))
        .format(DateTimeFormatter.ofPattern("EEE, dd MMM yyyy"))
}

@Composable
fun PlanetsSummaryCard(panchang: SthanikPanchang, localizer: PanchangLocalizer, onClick: () -> Unit, modifier: Modifier = Modifier) {
    var planetIndex by remember { mutableStateOf(0) }
    val planets = panchang.planetPositions.filter { it.planetId != 100 }

    LaunchedEffect(planets) {
        if (planets.isNotEmpty()) {
            while (true) {
                delay(3000)
                planetIndex = (planetIndex + 1) % planets.size
            }
        }
    }

    Card(
        modifier = modifier.aspectRatio(1f).clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp).fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Text(panchang.labels.planetsSummary.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, letterSpacing = 1.sp)

            if (planets.isNotEmpty()) {
                val currentPlanet = planets[planetIndex]
                AnimatedContent(
                    targetState = currentPlanet,
                    transitionSpec = { fadeIn(tween(500)) togetherWith fadeOut(tween(500)) },
                    label = "PlanetCycle"
                ) { planet ->
                    Column {
                        Text(planet.planetName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text("${planet.rashiName} • ${planet.nakshatraName}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.height(4.dp))
                        Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = localizer.formatNumber("${planet.degrees}° ${planet.minutes}'"),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Icon(Icons.Default.OpenInFull, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanetsDetailScreen(panchang: SthanikPanchang, localizer: PanchangLocalizer, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Scaffold(
                topBar = {
                    CenterAlignedTopAppBar(
                        title = { Text(panchang.labels.planetsSummary) },
                        navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, null) } }
                    )
                }
            ) { padding ->
                LazyColumn(modifier = Modifier.padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.primaryContainer)) {
                            Column(Modifier.padding(16.dp)) {
                                Text("Daily Planetary Overview", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Current planetary positions and upcoming Rashi Pravesha transitions.", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            shape = RoundedCornerShape(28.dp)
                        ) {
                            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                                panchang.planetPositions.forEachIndexed { index, pos ->
                                    val transit = panchang.varaTransits.find { it.planetId == pos.planetId }
                                    PlanetUniformRow(pos, transit, localizer)
                                    if (index < panchang.planetPositions.size - 1) {
                                        HorizontalDivider(
                                            thickness = 0.5.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant,
                                            modifier = Modifier.padding(horizontal = 16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }
}

@Composable
fun PlanetUniformRow(
    planet: PlanetPosition,
    transit: PlanetTransit? = null,
    localizer: PanchangLocalizer
) {
    ListItem(
        headlineContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = planet.planetName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (planet.isRetrograde) {
                    Text(
                        text = " (R)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }
        },
        supportingContent = {
            Text(
                text = "${planet.nakshatraName} (${localizer.formatNumber(planet.pada)})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
            )
        },
        trailingContent = {
            Column(horizontalAlignment = Alignment.End) {
                if (transit != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = transit.fromRashi,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.TrendingFlat,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp).padding(horizontal = 4.dp),
                            tint = MaterialTheme.colorScheme.outline
                        )
                        Text(
                            text = transit.toRashi,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = "at ${localizer.formatNumber(transit.transitionTimeLocal)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                } else {
                    Text(
                        text = "${localizer.formatNumber(planet.degreesInRashi)} ${planet.rashiName}",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.End
                    )
                }
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
    )
}