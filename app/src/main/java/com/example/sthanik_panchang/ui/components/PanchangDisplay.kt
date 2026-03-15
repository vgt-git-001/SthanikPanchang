package com.example.sthanik_panchang.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.sthanik_panchang.localization.KnowledgeLocalizer
import com.example.sthanik_panchang.localization.PanchangLocalizer
import com.example.sthanik_panchang.model.*

@Composable
fun PanchangDisplay(
    uiState: PanchangUiState,
    todayPanchang: SthanikPanchang,
    selectedPanchang: SthanikPanchang,
    timezoneId: String,
    localizer: PanchangLocalizer,
    knowledgeLocalizer: KnowledgeLocalizer,
    subhashita: Subhashita?,
    subhashitaLabels: SubhashitaLabels?,
    prefs: AppPreferences,
    isTodaySelected: Boolean,
    listState: LazyListState, // Hoisted for scroll-dependent logic
    onSelectDate: () -> Unit,
    onResetToday: () -> Unit,
    onClickJulian: () -> Unit,
    onClickPlanets: () -> Unit,
    onClickSunMoon: () -> Unit,
    onClickKala: () -> Unit,
    onClickVara: () -> Unit,
    onClickRitu: () -> Unit,
    onClickSubhashita: () -> Unit,
    onClickKrishi: () -> Unit
) {
    val config = LocalConfiguration.current
    val gridCols = if (config.screenWidthDp < 600) 2 else 4
    val gridIds = remember { setOf(PanchangCardId.TITHI, PanchangCardId.NAKSHATRA, PanchangCardId.YOGA, PanchangCardId.KARANA, PanchangCardId.PRAHARA, PanchangCardId.ALERT_HEALTH, PanchangCardId.PLANETS_SUMMARY, PanchangCardId.SKY_VIEW, PanchangCardId.SUN_MOON_SUMMARY, PanchangCardId.KALA_SUMMARY, PanchangCardId.AYANA_RITU_SUMMARY, PanchangCardId.RITUCHARYA, PanchangCardId.KRISHI) }

    val processedItems = remember(prefs.homeCardOrder, prefs.hiddenCardIds, gridCols) {
        val list = prefs.homeCardOrder.toMutableList()
        if (PanchangCardId.VEDIC_CLOCK !in list) list.add(1.coerceAtMost(list.size), PanchangCardId.VEDIC_CLOCK)
        if (PanchangCardId.SUN_MOON_SUMMARY !in list) list.add(2.coerceAtMost(list.size), PanchangCardId.SUN_MOON_SUMMARY)
        if (PanchangCardId.KALA_SUMMARY !in list) list.add(3.coerceAtMost(list.size), PanchangCardId.KALA_SUMMARY)
        if (PanchangCardId.AYANA_RITU_SUMMARY !in list) list.add(4.coerceAtMost(list.size), PanchangCardId.AYANA_RITU_SUMMARY)
        if (PanchangCardId.ALERT_HEALTH !in list) list.add(PanchangCardId.ALERT_HEALTH)
        if (PanchangCardId.RITUCHARYA !in list) list.add(PanchangCardId.RITUCHARYA)
        if (PanchangCardId.PRAHARA !in list) list.add(PanchangCardId.PRAHARA)
        if (PanchangCardId.PLANETS_SUMMARY !in list) list.add(PanchangCardId.PLANETS_SUMMARY)
        if (PanchangCardId.SKY_VIEW !in list) list.add(PanchangCardId.SKY_VIEW)
        if (PanchangCardId.SUBHASHITA !in list) list.add(1.coerceAtMost(list.size), PanchangCardId.SUBHASHITA)
        if (PanchangCardId.KRISHI !in list) list.add(PanchangCardId.KRISHI)
        
        val filteredList = list.filter { it !in prefs.hiddenCardIds }
        
        val finalItems = mutableListOf<List<PanchangCardId>>()
        var i = 0
        while (i < filteredList.size) {
            val id = filteredList[i]
            if (id in gridIds) {
                val batch = mutableListOf<PanchangCardId>()
                var j = i
                while (j < filteredList.size && filteredList[j] in gridIds && batch.size < gridCols) {
                    batch.add(filteredList[j])
                    j++
                }
                finalItems.add(batch)
                i = j
            } else {
                finalItems.add(listOf(id))
                i++
            }
        }
        finalItems
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(16.dp)
    ) {
        items(
            items = processedItems,
            key = { batch -> batch.joinToString("-") { it.name } },
            contentType = { batch -> if (batch.size > 1) "grid_row" else batch[0].name }
        ) { batch ->
            if (batch.size > 1 || (batch.isNotEmpty() && batch[0] in gridIds)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    batch.forEach { bid ->
                        PanchangCardDispatcher(bid, todayPanchang, selectedPanchang, localizer, timezoneId, prefs, isTodaySelected, onSelectDate, onResetToday, onClickJulian, onClickPlanets, onClickSunMoon, onClickKala, onClickVara, onClickRitu, Modifier.weight(1f), knowledgeLocalizer, subhashita, subhashitaLabels, onClickSubhashita, uiState, onClickKrishi)
                    }
                    if (batch.size < gridCols) {
                        repeat(gridCols - batch.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            } else if (batch.isNotEmpty()) {
                PanchangCardDispatcher(batch[0], todayPanchang, selectedPanchang, localizer, timezoneId, prefs, isTodaySelected, onSelectDate, onResetToday, onClickJulian, onClickPlanets, onClickSunMoon, onClickKala, onClickVara, onClickRitu, Modifier.fillMaxWidth(), knowledgeLocalizer, subhashita, subhashitaLabels, onClickSubhashita, uiState, onClickKrishi)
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
    onClickRitu: () -> Unit,
    modifier: Modifier = Modifier,
    knowledgeLocalizer: KnowledgeLocalizer,
    subhashita: Subhashita? = null,
    subhashitaLabels: SubhashitaLabels? = null,
    onClickSubhashita: () -> Unit = {},
    uiState: PanchangUiState? = null,
    onClickKrishi: () -> Unit = {}
) {
    // Optimization: Move string formatting out of the direct composition block if possible
    // For grid cards, we pre-format the 'Ends at' text
    val labels = todayPanchang.labels
    
    when (id) {
        PanchangCardId.VARA_SUMMARY -> VaraHeroCard(todayPanchang, localizer, prefs, onClickVara, modifier)
        PanchangCardId.VEDIC_CLOCK -> VedicClockCard(todayPanchang, localizer, modifier)
        
        PanchangCardId.TITHI -> {
            val endTime = remember(todayPanchang.tithi.endTimeLocal, localizer) {
                localizer.formatNumber(labels.endsAt.format(todayPanchang.tithi.endTimeLocal))
            }
            M3GridCard(labels.tithi, todayPanchang.tithi.name, endTime, { todayPanchang.tithi.progress.toFloat() }, localizer, modifier)
        }
        PanchangCardId.NAKSHATRA -> {
            val endTime = remember(todayPanchang.nakshatra.endTimeLocal, localizer) {
                localizer.formatNumber(labels.endsAt.format(todayPanchang.nakshatra.endTimeLocal))
            }
            M3GridCard(labels.nakshatra, todayPanchang.nakshatra.name, endTime, { todayPanchang.nakshatra.progress.toFloat() }, localizer, modifier)
        }
        PanchangCardId.YOGA -> {
            val endTime = remember(todayPanchang.yoga.endTimeLocal, localizer) {
                localizer.formatNumber(labels.endsAt.format(todayPanchang.yoga.endTimeLocal))
            }
            M3GridCard(labels.yoga, todayPanchang.yoga.name, endTime, { todayPanchang.yoga.progress.toFloat() }, localizer, modifier)
        }
        PanchangCardId.KARANA -> {
            val endTime = remember(todayPanchang.karana.endTimeLocal, localizer) {
                localizer.formatNumber(labels.endsAt.format(todayPanchang.karana.endTimeLocal))
            }
            M3GridCard(labels.karana, todayPanchang.karana.name, endTime, { todayPanchang.karana.progress.toFloat() }, localizer, modifier)
        }
        PanchangCardId.PRAHARA -> {
            val cp = todayPanchang.currentPrahara
            if (cp != null) {
                val endTime = remember(cp.endTimeLocal, localizer) {
                    localizer.formatNumber(labels.endsAt.format(cp.endTimeLocal))
                }
                M3GridCard(labels.currentPrahara, cp.name, endTime, { cp.progress.toFloat() }, localizer, modifier)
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
        PanchangCardId.RITUCHARYA -> RitucharyaCard(todayPanchang, knowledgeLocalizer, onClickRitu, modifier)
        PanchangCardId.SUBHASHITA -> {
            if (subhashita != null) {
                SubhashitaCard(subhashita, subhashitaLabels!!, onClickSubhashita, modifier)
            } else Spacer(modifier)
        }
        PanchangCardId.KRISHI -> {
            if (uiState != null) {
                KrishiCard(todayPanchang, uiState, onClickKrishi, modifier)
            } else Spacer(modifier)
        }
        else -> {}
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PanchangTopBar(
    appTitle: String, 
    cityName: String, 
    isScrolled: Boolean, // New: reacts to scroll
    onMenuClick: () -> Unit, 
    actions: @Composable RowScope.() -> Unit = {}
) {
    val menuPainter = rememberVectorPainter(Icons.Default.Menu)
    val locationPainter = rememberVectorPainter(Icons.Default.LocationOn)
    
    // Dynamic container color based on scroll state
    val containerColor = if (isScrolled) {
        MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp)
    } else {
        MaterialTheme.colorScheme.surface
    }

    TopAppBar(
        title = {
            Column {
                Text(appTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(locationPainter, null, Modifier.size(14.dp), MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(4.dp))
                    Text(cityName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        navigationIcon = { IconButton(onClick = onMenuClick) { Icon(menuPainter, null) } },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = containerColor)
    )
}
