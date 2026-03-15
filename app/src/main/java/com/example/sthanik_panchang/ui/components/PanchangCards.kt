package com.example.sthanik_panchang.ui.components

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.sthanik_panchang.SkyCanvasActivity
import com.example.sthanik_panchang.engine.TimeUtils
import com.example.sthanik_panchang.localization.KnowledgeLocalizer
import com.example.sthanik_panchang.localization.PanchangLocalizer
import com.example.sthanik_panchang.model.*
import com.example.sthanik_panchang.util.capitalizeWords
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.format.DateTimeFormatter
import kotlin.math.floor

@Composable
fun SunMoonSummaryCard(panchang: SthanikPanchang, localizer: PanchangLocalizer, timezoneId: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val sunPainter = rememberVectorPainter(Icons.Default.WbSunny)
    val twilightPainter = rememberVectorPainter(Icons.Default.WbTwilight)
    val moon1Painter = rememberVectorPainter(Icons.Default.Brightness2)
    val moon2Painter = rememberVectorPainter(Icons.Default.Brightness3)
    val openPainter = rememberVectorPainter(Icons.Default.OpenInFull)

    Card(
        modifier = modifier
            .aspectRatio(1f)
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(modifier = Modifier
            .padding(16.dp)
            .fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Text(panchang.labels.sunMoonDetails.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, letterSpacing = 1.sp)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(sunPainter, null, modifier = Modifier.size(16.dp), tint = Color(0xFFFBC02D))
                    Text(localizer.formatNumber(formatTime(panchang.sunrise, timezoneId)), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Icon(twilightPainter, null, modifier = Modifier.size(16.dp), tint = Color(0xFFF57C00))
                    Text(localizer.formatNumber(formatTime(panchang.sunset, timezoneId)), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(moon1Painter, null, modifier = Modifier.size(16.dp), tint = Color(0xFF90A4AE))
                    Text(panchang.moonrise?.let { localizer.formatNumber(formatTime(it, timezoneId)) } ?: "--:--", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Icon(moon2Painter, null, modifier = Modifier.size(16.dp), tint = Color(0xFF78909C))
                    Text(panchang.moonset?.let { localizer.formatNumber(formatTime(it, timezoneId)) } ?: "--:--", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Icon(openPainter, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
            }
        }
    }
}

@Composable
fun M3GridCard(
    label: String,
    value: String,
    endTime: String?,
    progress: () -> Float,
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
            Text(
                text = label.uppercase(),
                style = titleStyle,
                color = MaterialTheme.colorScheme.primary,
                letterSpacing = 1.2.sp,
                fontWeight = FontWeight.ExtraBold
            )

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

            LinearProgressIndicator(
                progress = { progress().coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isTablet) 10.dp else 8.dp)
                    .clip(CircleShape),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f),
                strokeCap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun AyanaRituCard(panchang: SthanikPanchang, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.aspectRatio(1f),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(modifier = Modifier
            .padding(16.dp)
            .fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Text(panchang.labels.ayanaRituDetails.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, letterSpacing = 1.sp)
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(panchang.ayana, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(panchang.ritu, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(4.dp))
                Text(panchang.solarMonth, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
fun RitucharyaCard(
    panchang: SthanikPanchang,
    knowledgeLocalizer: KnowledgeLocalizer,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rituInfo = knowledgeLocalizer.getRitucharya(panchang.solarMonthNumber)
    val labels = knowledgeLocalizer.ritucharyaLabels
    val openPainter = rememberVectorPainter(Icons.Default.OpenInFull)

    Card(
        modifier = modifier
            .aspectRatio(1f)
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = labels.ritucharya.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 1.sp
                )
                Text(
                    text = panchang.solarMonth,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (rituInfo != null) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "${labels.dosa}: ${rituInfo.dosa}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = rituInfo.ahara,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Text("Data unavailable", style = MaterialTheme.typography.bodySmall)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Icon(openPainter, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
            }
        }
    }
}

@Composable
fun SubhashitaCard(
    subhashita: Subhashita,
    labels: SubhashitaLabels,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier
        .fillMaxWidth()
        .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = labels.title.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                letterSpacing = 1.sp
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = subhashita.sa,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                lineHeight = 32.sp,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = subhashita.source,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f)
            )
        }
    }
}

@Composable
fun KalaSummaryCard(panchang: SthanikPanchang, localizer: PanchangLocalizer, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val openPainter = rememberVectorPainter(Icons.Default.OpenInFull)
    Card(
        modifier = modifier
            .aspectRatio(1f)
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(modifier = Modifier
            .padding(16.dp)
            .fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Text(panchang.labels.kalaCalculation.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, letterSpacing = 1.sp)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                KalaSummaryRow(panchang.labels.rahuKaalam, panchang.rahuKaalam, localizer)
                KalaSummaryRow(panchang.labels.yamaganda, panchang.yamaganda, localizer)
                KalaSummaryRow(panchang.labels.gulikaKaalam, panchang.gulikaKaalam, localizer)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Icon(openPainter, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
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

@Composable
fun SkyViewCard(panchang: SthanikPanchang, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val explorePainter = rememberVectorPainter(Icons.Default.Explore)
    val openPainter = rememberVectorPainter(Icons.Default.OpenInFull)
    
    Card(
        modifier = modifier
            .aspectRatio(1f)
            .clickable {
                val intent = Intent(context, SkyCanvasActivity::class.java).apply {
                    putParcelableArrayListExtra(
                        "PLANET_SKY_POSITIONS",
                        ArrayList(panchang.planetSkyPositions)
                    )
                    putParcelableArrayListExtra("SKY_MARKERS", ArrayList(panchang.skyMarkers))
                    putStringArrayListExtra("CARDINAL_POINTS", ArrayList(panchang.cardinalPoints))
                }
                context.startActivity(intent)
            },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(modifier = Modifier
            .padding(16.dp)
            .fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Text("SKY VIEW", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, letterSpacing = 1.sp)
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Icon(
                    explorePainter,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(8.dp))
                Text("Explore Sky", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Icon(openPainter, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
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

        val isIgnoringBattery = powerManager.isIgnoringBatteryOptimizations(context.packageName)

        val isRestricted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? android.app.usage.UsageStatsManager
            val bucket = usageStatsManager?.appStandbyBucket ?: 0
            bucket == 45 // STANDBY_BUCKET_RESTRICTED
        } else false

        val isDndActive = notificationManager.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL

        when {
            !areNotifsEnabled -> HealthState.ERROR_NOTIF_DISABLED
            !canScheduleExact -> HealthState.ERROR_EXACT_ALARM_DENIED
            isRestricted || !isIgnoringBattery -> HealthState.WARNING_BATTERY_RESTRICTED
            isDndActive -> HealthState.INFO_DND_ACTIVE
            else -> HealthState.PERFECT
        }
    }

    val statusIcon = when(healthStatus) {
        HealthState.PERFECT -> Icons.Default.CheckCircle
        HealthState.WARNING_BATTERY_RESTRICTED -> Icons.Default.BatteryAlert
        HealthState.INFO_DND_ACTIVE -> Icons.Default.DoNotDisturbOn
        else -> Icons.Default.Error
    }
    val iconPainter = rememberVectorPainter(statusIcon)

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
            modifier = Modifier
                .padding(12.dp)
                .fillMaxSize(),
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
                    iconPainter,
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
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        }
        HealthState.INFO_DND_ACTIVE -> {
            Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
        }
        else -> null
    }

    try {
        intent?.let { context.startActivity(it) }
    } catch (e: Exception) {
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

@Composable
fun VedicClockCard(panchang: SthanikPanchang, localizer: PanchangLocalizer, modifier: Modifier = Modifier) {
    var currentTime by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            currentTime = System.currentTimeMillis()
            delay(1000)
        }
    }

    val derivedVt = remember(currentTime, panchang.sunrise) {
        val sunriseMs = panchang.sunrise
        var elapsedSeconds = (currentTime - sunriseMs) / 1000.0
        if (elapsedSeconds < 0) elapsedSeconds += 86400.0
        
        val totalGhati = elapsedSeconds / 1440.0
        val ghati = floor(totalGhati).toInt()
        val remGhatiFrac = totalGhati - ghati
        val totalPala = remGhatiFrac * 60.0
        val pala = floor(totalPala).toInt()
        val remPalaFrac = totalPala - pala
        val vipala = floor(remPalaFrac * 60.0).toInt()
        
        VedicTime(ghati, pala, vipala, "")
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
                VedicUnitItem(panchang.labels.ghati, derivedVt.ghati, localizer)
                VedicUnitItem(panchang.labels.pala, derivedVt.pala, localizer)
                VedicUnitItem(panchang.labels.vipala, derivedVt.vipala, localizer)
            }
        }
    }
}

@Composable
fun VedicUnitItem(label: String, value: Int, localizer: PanchangLocalizer) {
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
fun MuhurtaCard(panchang: SthanikPanchang, localizer: PanchangLocalizer, modifier: Modifier = Modifier) {
    var currentTime by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            currentTime = System.currentTimeMillis()
        }
    }

    val cm = panchang.muhurtas.find { currentTime >= it.startTimeUtc && currentTime < it.endTimeUtc }
    if (cm != null) {
        Card(modifier, colors = CardDefaults.cardColors(MaterialTheme.colorScheme.secondaryContainer), shape = RoundedCornerShape(28.dp)) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(panchang.labels.currentMuhurta, style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(8.dp))
                Text(cm.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("${localizer.formatNumber(cm.startTimeLocal)} - ${localizer.formatNumber(cm.endTimeLocal)}")
                val p = (currentTime - cm.startTimeUtc).toFloat() / (cm.endTimeUtc - cm.startTimeUtc).toFloat()
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(progress = { p.coerceIn(0f, 1f) }, modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp), strokeCap = StrokeCap.Round)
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
fun GregorianDetailsCard(panchang: SthanikPanchang, localizer: PanchangLocalizer, timezoneId: String, isTodaySelected: Boolean, onSelectDate: () -> Unit, onResetToday: () -> Unit, onClickJulian: () -> Unit, modifier: Modifier = Modifier) {
    val calPainter = rememberVectorPainter(Icons.Default.CalendarMonth)
    val resetPainter = rememberVectorPainter(Icons.Default.RestartAlt)
    
    Surface(shape = RoundedCornerShape(28.dp), tonalElevation = 1.dp, modifier = modifier
        .fillMaxWidth()
        .clickable { onClickJulian() }) {
        Column(modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Western Calendar", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                Row {
                    IconButton(onClick = onSelectDate) { Icon(calPainter, null, tint = MaterialTheme.colorScheme.primary) }
                    if (!isTodaySelected) IconButton(onClick = onResetToday) { Icon(resetPainter, null, tint = MaterialTheme.colorScheme.secondary) }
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
    val todayPainter = rememberVectorPainter(Icons.Default.Today)
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(from, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Icon(todayPainter, null, modifier = Modifier
                .size(16.dp)
                .padding(horizontal = 4.dp), tint = MaterialTheme.colorScheme.outline)
            Text(to, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = RoundedCornerShape(8.dp)) { Text(localizer.formatNumber(at), modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onTertiaryContainer) }
        }
    }
}

@Composable
fun PlanetsSummaryCard(panchang: SthanikPanchang, localizer: PanchangLocalizer, onClick: () -> Unit, modifier: Modifier = Modifier) {
    var planetIndex by remember { mutableIntStateOf(0) }
    val planets = remember(panchang.planetPositions) { panchang.planetPositions.filter { it.planetId != 100 } }
    val openPainter = rememberVectorPainter(Icons.Default.OpenInFull)

    LaunchedEffect(planets) {
        if (planets.isNotEmpty()) {
            while (true) {
                delay(3000)
                planetIndex = (planetIndex + 1) % planets.size
            }
        }
    }

    Card(
        modifier = modifier
            .aspectRatio(1f)
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(modifier = Modifier
            .padding(16.dp)
            .fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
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
                Icon(openPainter, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
            }
        }
    }
}

@Composable
fun KrishiCard(
    panchang: SthanikPanchang,
    uiState: PanchangUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val labels = uiState.krishiLabels
    val solarGuidelines = remember(uiState.krishiSolarData, panchang.ritu) { 
        uiState.krishiSolarData?.krishi_ritu_guidelines?.find { it.ritu == panchang.ritu } 
    }
    val agriPainter = rememberVectorPainter(Icons.Default.Agriculture)
    
    Card(
        modifier = modifier
            .aspectRatio(1f)
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = labels.title.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 1.sp
                )
                Text(
                    text = panchang.ritu,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (solarGuidelines != null) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = labels.rituGuidelines,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    solarGuidelines.krishi.take(2).forEach { item ->
                        Text(
                            text = "• $item",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                Text("No data for current Ritu", style = MaterialTheme.typography.bodySmall)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Icon(agriPainter, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
            }
        }
    }
}

fun formatTime(timestamp: Long, timezoneId: String): String = Instant.ofEpochMilli(timestamp).atZone(TimeUtils.getSafeZoneId(timezoneId)).format(DateTimeFormatter.ofPattern("HH:mm"))

fun formatFullDate(timestamp: Long, timezoneId: String): String {
    return Instant.ofEpochMilli(timestamp)
        .atZone(TimeUtils.getSafeZoneId(timezoneId))
        .format(DateTimeFormatter.ofPattern("EEE, dd MMM yyyy"))
}
