package com.example.sthanik_panchang.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.sthanik_panchang.FullScreenLocationDialog
import com.example.sthanik_panchang.PanchangViewModel
import com.example.sthanik_panchang.R
import com.example.sthanik_panchang.engine.TimeUtils
import com.example.sthanik_panchang.localization.KnowledgeLocalizerFactory
import com.example.sthanik_panchang.localization.LocalizerFactory
import com.example.sthanik_panchang.model.*
import com.example.sthanik_panchang.ui.components.PanchangDisplay
import com.example.sthanik_panchang.ui.components.PanchangTopBar
import com.example.sthanik_panchang.ui.dialogs.CustomizeHomeDialog
import com.example.sthanik_panchang.util.getCityName
import com.example.sthanik_panchang.util.hasLocationPermission
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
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

    // Localizers are now provided by the ViewModel to prevent main-thread lag
    val localizer = uiState.panchangLocalizer
    val knowledgeLocalizer = uiState.knowledgeLocalizer

    // Hoist scroll state for derived logic
    val listState = rememberLazyListState()
    val isScrolled by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0 }
    }

    // Refresh calculations when app is resumed from background
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshWithSelectedLocation()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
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
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { selectedMillis ->
                            viewModel.updateSelectedDate(selectedMillis)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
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
                        isScrolled = isScrolled,
                        onMenuClick = { scope.launch { drawerState.open() } }
                    )
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (uiState.isLoading && uiState.todayPanchang == null) {
                        Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(Modifier.height(16.dp))
                            Text(stringResource(R.string.calculating_panchang))
                        }
                    } else if (uiState.error != null && uiState.todayPanchang == null) {
                        Column(
                            Modifier.fillMaxSize().padding(16.dp), 
                            Arrangement.Center, 
                            Alignment.CenterHorizontally
                        ) {
                            Text(stringResource(R.string.error_message, uiState.error!!), color = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.height(16.dp))
                            Button(onClick = { viewModel.fetchLocationAndCalculate() }) { Text(stringResource(R.string.retry)) }
                        }
                    } else if (uiState.todayPanchang != null && localizer != null && knowledgeLocalizer != null) {
                        val timezoneId = uiState.location?.timezoneId ?: "Asia/Kolkata"
                        val isTodaySelected = remember(uiState.selectedDate, timezoneId) {
                            val zone = TimeUtils.getSafeZoneId(timezoneId)
                            val selectedLocalDate = Instant.ofEpochMilli(uiState.selectedDate).atZone(zone).toLocalDate()
                            val todayLocalDate = LocalDate.now(zone)
                            selectedLocalDate == todayLocalDate
                        }

                        PanchangDisplay(
                            uiState = uiState,
                            todayPanchang = uiState.todayPanchang!!,
                            selectedPanchang = uiState.selectedPanchang ?: uiState.todayPanchang!!,
                            timezoneId = timezoneId,
                            localizer = localizer,
                            knowledgeLocalizer = knowledgeLocalizer,
                            subhashita = uiState.subhashita,
                            subhashitaLabels = uiState.subhashitaLabels,
                            prefs = uiState.preferences,
                            isTodaySelected = isTodaySelected,
                            listState = listState,
                            onSelectDate = { showDatePicker = true },
                            onResetToday = { viewModel.updateSelectedDate(System.currentTimeMillis()) },
                            onClickJulian = { activeDialog = SettingsDialogType.JULIAN_DETAIL },
                            onClickPlanets = { activeDialog = SettingsDialogType.PLANETS_DETAIL },
                            onClickSunMoon = { activeDialog = SettingsDialogType.SUN_MOON_DETAIL },
                            onClickKala = { activeDialog = SettingsDialogType.KALA_DETAIL },
                            onClickVara = { activeDialog = SettingsDialogType.VARA_DETAIL },
                            onClickRitu = { activeDialog = SettingsDialogType.RITU_DETAIL },
                            onClickSubhashita = { activeDialog = SettingsDialogType.SUBHASHITA_DETAIL },
                            onClickKrishi = { activeDialog = SettingsDialogType.KRISHI_DETAIL }
                        )
                    } else if (!uiState.isLoading) {
                        Column(
                            Modifier.fillMaxSize().padding(16.dp), 
                            Arrangement.Center, 
                            Alignment.CenterHorizontally
                        ) {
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
                FullScreenLocationDialog(viewModel) { activeDialog = null }
            }
        }
    }

    DialogManager(
        activeDialog = activeDialog,
        uiState = uiState,
        viewModel = viewModel,
        onShowDatePicker = { showDatePicker = true },
        onDismiss = { activeDialog = null }
    )
}

@Composable
fun DialogManager(
    activeDialog: SettingsDialogType?,
    uiState: PanchangUiState,
    viewModel: PanchangViewModel,
    onShowDatePicker: () -> Unit,
    onDismiss: () -> Unit
) {
    val localizer = uiState.panchangLocalizer
    val knowledgeLocalizer = uiState.knowledgeLocalizer

    if (localizer == null || knowledgeLocalizer == null) return

    when (activeDialog) {
        SettingsDialogType.LOCATION -> { /* Handled by AnimatedVisibility overlay in MainScreen */ }
        SettingsDialogType.LANGUAGE -> LanguageSettingsDialog(uiState.preferences.languageScript, { viewModel.updateLanguageScript(it) }, onDismiss)
        SettingsDialogType.CALCULATION -> CalculationSettingsDialog(uiState.preferences.ayanamsaType, uiState.preferences.lunarMonthSystem, uiState.preferences.yearSystem, { viewModel.updateAyanamsaType(it) }, { viewModel.updateLunarMonthSystem(it) }, { viewModel.updateYearSystem(it) }, onDismiss)
        SettingsDialogType.NOTIFICATIONS -> NotificationSettingsScreen(uiState.preferences, uiState.todayPanchang, localizer, { viewModel.updateNotificationsEnabled(it) }, { viewModel.updateReminder(it) }, { viewModel.saveCustomCombination(it) }, { viewModel.deleteCustomCombination(it) }, onDismiss)
        SettingsDialogType.JULIAN_DETAIL -> {
            val pToUse = uiState.selectedPanchang ?: uiState.todayPanchang
            if (pToUse != null) {
                JulianDetailScreen(pToUse, localizer, uiState.preferences, uiState.location?.timezoneId ?: "Asia/Kolkata", onShowDatePicker, onDismiss)
            }
        }
        SettingsDialogType.PLANETS_DETAIL -> {
            val pToUse = uiState.todayPanchang
            if (pToUse != null) {
                PlanetsDetailScreen(pToUse, localizer, onDismiss)
            }
        }
        SettingsDialogType.SUN_MOON_DETAIL -> {
            val pToUse = uiState.todayPanchang
            if (pToUse != null) {
                SunMoonDetailScreen(pToUse, localizer, uiState.location?.timezoneId ?: "Asia/Kolkata", onDismiss)
            }
        }
        SettingsDialogType.KALA_DETAIL -> {
            val pToUse = uiState.todayPanchang
            if (pToUse != null) {
                KalaDetailScreen(pToUse, localizer, onDismiss)
            }
        }
        SettingsDialogType.VARA_DETAIL -> {
            val pToUse = uiState.todayPanchang
            if (pToUse != null) {
                VaraDetailScreen(pToUse, localizer, uiState.preferences, onDismiss)
            }
        }
        SettingsDialogType.RITU_DETAIL -> {
            val pToUse = uiState.todayPanchang
            if (pToUse != null) {
                RituDetailScreen(pToUse, knowledgeLocalizer, onDismiss)
            }
        }
        SettingsDialogType.SUBHASHITA_DETAIL -> {
            uiState.subhashita?.let { sub ->
                SubhashitaDetailScreen(
                    subhashita = sub,
                    labels = uiState.subhashitaLabels ?: SubhashitaLabels(),
                    script = uiState.preferences.languageScript,
                    onDismiss = onDismiss
                )
            }
        }
        SettingsDialogType.KRISHI_DETAIL -> {
            uiState.todayPanchang?.let { p ->
                KrishiDetailScreen(p, uiState, onDismiss)
            }
        }
        SettingsDialogType.CUSTOMIZE_HOME -> CustomizeHomeDialog(
            preferences = uiState.preferences, 
            onUpdateOrder = { viewModel.updateHomeCardOrder(it) }, 
            onUpdateHidden = { viewModel.updateHiddenCardIds(it) },
            onDismiss = onDismiss
        )
        null -> {}
        else -> {}
    }
}
