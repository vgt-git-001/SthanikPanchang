package com.example.sthanik_panchang.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.sthanik_panchang.localization.KnowledgeLocalizer
import com.example.sthanik_panchang.localization.PanchangLocalizer
import com.example.sthanik_panchang.model.*
import com.example.sthanik_panchang.ui.components.*
import com.example.sthanik_panchang.util.capitalizeWords
import com.example.sthanik_panchang.util.formatFullDate
import com.example.sthanik_panchang.util.formatTime
import swisseph.SweConst

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RituDetailScreen(panchang: SthanikPanchang, knowledgeLocalizer: KnowledgeLocalizer, onDismiss: () -> Unit) {
    val rituInfo = knowledgeLocalizer.getRitucharya(panchang.solarMonthNumber)
    val labels = knowledgeLocalizer.ritucharyaLabels

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Scaffold(
                topBar = {
                    CenterAlignedTopAppBar(
                        title = { Text(labels.ritucharya) },
                        navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, null) } }
                    )
                }
            ) { padding ->
                if (rituInfo != null) {
                    LazyColumn(
                        modifier = Modifier.padding(padding).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item {
                            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.primaryContainer)) {
                                Column(Modifier.padding(16.dp)) {
                                    Text(panchang.solarMonth, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                                    Text(panchang.ritu, style = MaterialTheme.typography.titleMedium)
                                }
                            }
                        }
                        item {
                            CardSection(labels.dosa) {
                                Text(rituInfo.dosa, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                        item {
                            CardSection(labels.ahara) {
                                Text(rituInfo.ahara, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                        item {
                            CardSection(labels.vihara) {
                                Text(rituInfo.vihara, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                        item {
                            CardSection(labels.varjya) {
                                Text(rituInfo.varjya, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubhashitaDetailScreen(
    subhashita: Subhashita,
    labels: SubhashitaLabels,
    script: LanguageScript,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Scaffold(
                topBar = {
                    CenterAlignedTopAppBar(
                        title = { Text(labels.title) },
                        navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, null) } }
                    )
                }
            ) { padding ->
                LazyColumn(
                    modifier = Modifier.padding(padding).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.primaryContainer)) {
                            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(subhashita.sa, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                                Spacer(Modifier.height(8.dp))
                                Text(subhashita.sa_iast, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    item {
                        CardSection(labels.source) {
                            Text(subhashita.source, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    item {
                        CardSection(labels.anvaya) {
                            Text(subhashita.anvaya, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    item {
                        val langKey = when (script) {
                            LanguageScript.SANSKRIT_IAST -> "en"
                            LanguageScript.SANSKRIT_DEVANAGARI -> "sa"
                            LanguageScript.HINDI_DEVANAGARI -> "hi"
                            LanguageScript.MARATHI_DEVANAGARI -> "mr"
                            LanguageScript.TAMIL -> "ta"
                            LanguageScript.TELUGU -> "te"
                        }
                        val translation = subhashita.translation[langKey] ?: subhashita.translation["hi"] ?: ""
                        CardSection(labels.translation) {
                            Text(translation, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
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
                LazyColumn(modifier = Modifier
                    .padding(padding)
                    .padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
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
                LazyColumn(modifier = Modifier
                    .padding(padding)
                    .padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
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
                LazyColumn(modifier = Modifier
                    .padding(padding)
                    .padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JulianDetailScreen(panchang: SthanikPanchang, localizer: PanchangLocalizer, prefs: AppPreferences, timezoneId: String, onSelectDate: () -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Scaffold(topBar = { CenterAlignedTopAppBar(title = { Text("Pachyatya Dinadarshika") }, navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, null) } }, actions = { IconButton(onClick = onSelectDate) { Icon(Icons.Default.CalendarMonth, null) } }) }) { padding ->
                LazyColumn(modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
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
                LazyColumn(modifier = Modifier
                    .padding(padding)
                    .padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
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
                            modifier = Modifier
                                .size(14.dp)
                                .padding(horizontal = 4.dp),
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

@Composable
fun CardSection(title: String, actions: @Composable () -> Unit = {}, content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(28.dp), tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                actions()
            }
            Spacer(modifier = Modifier.height(16.dp))
            content()
        }
    }
}

@Composable
fun LanguageSettingsDialog(curr: LanguageScript, onUpdate: (LanguageScript) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Language & Script") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { LanguageScript.entries.forEach { s ->
            Row(Modifier
                .fillMaxWidth()
                .clickable { onUpdate(s) }
                .padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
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
            Text("Year System", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            YearSystem.entries.forEach { s ->
                Row(Modifier
                    .fillMaxWidth()
                    .clickable {
                        onY(s)
                        if (s == YearSystem.SHAKA) onL(LunarMonthSystem.AMANTA)
                        else if (s == YearSystem.VIKRAM) onL(LunarMonthSystem.PURNIMANTA)
                    }
                    .padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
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

            Column {
                Text("Lunar Month System", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                LunarMonthSystem.entries.forEach { s ->
                    Row(Modifier
                        .fillMaxWidth()
                        .clickable { onL(s) }
                        .padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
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

            Text("Ayanamsa", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            AyanamsaType.entries.forEach { t ->
                Row(Modifier
                    .fillMaxWidth()
                    .clickable { onA(t) }
                    .padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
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
fun KrishiDetailScreen(panchang: SthanikPanchang, uiState: PanchangUiState, onDismiss: () -> Unit) {
    val labels = uiState.krishiLabels
    val solarGuidelines = uiState.krishiSolarData?.krishi_ritu_guidelines?.find { it.ritu == panchang.ritu }
    val lunarRules = uiState.krishiLunarData?.moon_based_krishi
    val nakRules = uiState.krishiNakshatraData?.nakshatra_rules?.get(panchang.nakshatra.name) ?: emptyList()

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Scaffold(
                topBar = {
                    CenterAlignedTopAppBar(
                        title = { Text(labels.title) },
                        navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, null) } }
                    )
                }
            ) { padding ->
                LazyColumn(
                    modifier = Modifier.padding(padding).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.primaryContainer)) {
                            Column(Modifier.padding(16.dp)) {
                                Text(panchang.ritu, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                                Text("${panchang.lunarMonth}, ${panchang.paksha}, ${panchang.tithi.name}", style = MaterialTheme.typography.titleMedium)
                                Text(panchang.nakshatra.name, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }

                    if (solarGuidelines != null) {
                        item {
                            CardSection(labels.rituGuidelines) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    solarGuidelines.krishi.forEach { item ->
                                        Text("• $item", style = MaterialTheme.typography.bodyLarge)
                                    }
                                }
                            }
                        }
                    }

                    if (lunarRules != null) {
                        item {
                            CardSection(labels.lunarRules) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    // Paksha Rule
                                    val isShukla = panchang.sunriseTithiNumber <= 15
                                    val pakshaItems = if (isShukla) lunarRules.paksha_rules.shukla_paksha else lunarRules.paksha_rules.krishna_paksha
                                    Text(labels.paksha + " (${panchang.paksha})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                                    pakshaItems.forEach { Text("• $it", style = MaterialTheme.typography.bodyLarge) }
                                    
                                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                                    // Tithi Rule
                                    Text(labels.tithi + " (${panchang.tithi.name})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                                    val tithiNumStr = panchang.tithi.number.toString()
                                    val isAvoid = tithiNumStr in lunarRules.tithi_rules.avoid_tithis
                                    val isFavorable = tithiNumStr in lunarRules.tithi_rules.favorable_tithis
                                    
                                    if (isAvoid) Text(labels.avoid, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                                    else if (isFavorable) Text(labels.favorable, color = Color(0xFF43A047), fontWeight = FontWeight.Bold)
                                    
                                    // Purnima/Amavasya specific
                                    if (panchang.tithi.number == 15) lunarRules.purnima_rules.forEach { Text("• $it", style = MaterialTheme.typography.bodyLarge) }
                                    if (panchang.tithi.number == 30) lunarRules.amavasya_rules.forEach { Text("• $it", style = MaterialTheme.typography.bodyLarge) }
                                }
                            }
                        }
                    }

                    if (nakRules.isNotEmpty()) {
                        item {
                            CardSection(labels.nakshatraRules + " (${panchang.nakshatra.name})") {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    nakRules.forEach { item ->
                                        Text("• $item", style = MaterialTheme.typography.bodyLarge)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
