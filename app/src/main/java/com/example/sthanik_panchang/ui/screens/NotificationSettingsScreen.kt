package com.example.sthanik_panchang.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.sthanik_panchang.localization.PanchangLocalizer
import com.example.sthanik_panchang.model.*
import com.example.sthanik_panchang.util.capitalizeWords
import java.util.*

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
                        Row(modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp)) {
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
                        item { Box(modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp), contentAlignment = Alignment.Center) { Text("No custom combinations.", color = MaterialTheme.colorScheme.onSurfaceVariant) } }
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
                ReminderConfigSheet(selectedReminderId!!.second, preferences.reminders[selectedReminderId!!.first] ?: ReminderConfig(selectedReminderId!!.first)) { onSaveReminder(it); selectedReminderId = null }
            }
        }
        if (showCustomEditor != null) {
            CustomCombinationEditor(showCustomEditor!!, localizer, { onSaveCustomCombination(it); showCustomEditor = null }) { showCustomEditor = null }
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
        OutlinedTextField(format(current), {}, readOnly = true, label = { Text(label) }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(exp) }, modifier = Modifier
            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
            .fillMaxWidth())
        ExposedDropdownMenu(exp, { exp = false }) {
            DropdownMenuItem(text = { Text("None") }, onClick = { onSelected(null); exp = false })
            options.forEach { o -> DropdownMenuItem(text = { Text(format(o)) }, onClick = { onSelected(o); exp = false }) }
        }
    }
}

@Composable
fun QuickSetupCard(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    Card(modifier = Modifier
        .width(160.dp)
        .padding(8.dp)
        .clickable { onClick() }, colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceVariant)) {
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
    var time by remember { mutableFloatStateOf(current.leadTimeMinutes.toFloat()) }
    Column(modifier = Modifier
        .padding(24.dp)
        .padding(bottom = 32.dp)) {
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
