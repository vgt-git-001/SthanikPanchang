package com.example.sthanik_panchang

import android.graphics.DashPathEffect
import android.graphics.Typeface
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.view.Surface
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.sthanik_panchang.model.MarkerType
import com.example.sthanik_panchang.model.PlanetSkyPosition
import com.example.sthanik_panchang.model.SkyMarker
import com.example.sthanik_panchang.theme.SthanikPanchangTheme
import swisseph.SweConst
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.*
import kotlin.random.Random

class SkyCanvasActivity : ComponentActivity(), SensorEventListener {
    private lateinit var sensorManager: SensorManager

    private var rotationSensor: Sensor? = null
    private var accelSensor: Sensor? = null
    private var magSensor: Sensor? = null

    private val accelReading = FloatArray(3)
    private val magReading = FloatArray(3)

    private val _rotationMatrix = mutableStateOf(FloatArray(9).apply { this[0] = 1f; this[4] = 1f; this[8] = 1f })
    private var lastUpdate = 0L

    private val zoomFactor = mutableFloatStateOf(1f)
    private var isManualMode by mutableStateOf(false)
    
    // Global state for manual orientation to allow reset from external button
    private val manualAzimuth = mutableDoubleStateOf(0.0)
    private val manualPitch = mutableDoubleStateOf(0.0)

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager

        rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        magSensor = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        setContent {
            val panchangViewModel: PanchangViewModel = viewModel()
            val uiState by panchangViewModel.uiState.collectAsState()
            var isTimeTravelExpanded by remember { mutableStateOf(false) }
            var isUiVisible by remember { mutableStateOf(true) }
            
            SthanikPanchangTheme {
                val matrix by _rotationMatrix

                val animatedZoom by animateFloatAsState(
                    targetValue = zoomFactor.floatValue,
                    animationSpec = spring(stiffness = Spring.StiffnessLow),
                    label = "zoom"
                )

                Box(modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF00050A))
                    .pointerInput(isTimeTravelExpanded) {
                        detectTapGestures {
                            if (isTimeTravelExpanded) {
                                isTimeTravelExpanded = false
                            } else {
                                isUiVisible = !isUiVisible
                            }
                        }
                    }) {
                    
                    val skyData = uiState.skyViewData
                    val planets = skyData?.planetSkyPositions ?: uiState.selectedPanchang?.planetSkyPositions ?: uiState.todayPanchang?.planetSkyPositions
                    val markers = skyData?.skyMarkers ?: uiState.selectedPanchang?.skyMarkers ?: uiState.todayPanchang?.skyMarkers
                    val cardinalNames = skyData?.cardinalPoints ?: uiState.selectedPanchang?.cardinalPoints ?: uiState.todayPanchang?.cardinalPoints ?: emptyList()

                    if (planets != null && markers != null) {
                        SkyView(
                            planets = planets,
                            markers = markers,
                            cardinalNames = cardinalNames,
                            matrix = matrix,
                            zoom = animatedZoom,
                            onZoomChange = { zoomFactor.floatValue = it },
                            onTap = {
                                if (isTimeTravelExpanded) {
                                    isTimeTravelExpanded = false
                                } else {
                                    isUiVisible = !isUiVisible
                                }
                            }
                        )
                    } else if (uiState.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    val zoneId = remember(uiState.location?.timezoneId) {
                        ZoneId.of(uiState.location?.timezoneId ?: "Asia/Kolkata")
                    }
                    val currentDateTime = LocalDateTime.ofInstant(
                        Instant.ofEpochMilli(uiState.selectedDate), 
                        zoneId
                    )

                    // Top UI - AppBar
                    AnimatedVisibility(
                        visible = isUiVisible,
                        enter = fadeIn() + slideInVertically(initialOffsetY = { -it }),
                        exit = fadeOut() + slideOutVertically(targetOffsetY = { -it })
                    ) {
                        CenterAlignedTopAppBar(
                            title = { Text("Sky View", style = MaterialTheme.typography.titleMedium, color = Color.White) },
                            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Color.Transparent),
                            navigationIcon = {
                                IconButton(onClick = { finish() }) { Icon(Icons.Default.Close, "Close", tint = Color.White) }
                            }
                        )
                    }

                    // Bottom UI - Buttons and Time Travel
                    AnimatedVisibility(
                        visible = isUiVisible,
                        enter = fadeIn() + slideInVertically(initialOffsetY = { it }),
                        exit = fadeOut() + slideOutVertically(targetOffsetY = { it }),
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 16.dp)
                        ) {
                            // Action Buttons Column
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(end = 16.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                // 1. Reset Zoom / Center Button
                                val isZoomed = zoomFactor.floatValue > 1.05f
                                val isWandered = isManualMode && (abs(manualPitch.doubleValue) > 2.0 || abs(manualAzimuth.doubleValue % 360.0) > 5.0)
                                val showResetAction = isZoomed || isWandered
                                
                                SmallFloatingActionButton(
                                    onClick = { 
                                        if (isZoomed) {
                                            zoomFactor.floatValue = 1f 
                                        } else if (isWandered) {
                                            manualPitch.doubleValue = 0.0
                                            manualAzimuth.doubleValue = 0.0
                                        }
                                    },
                                    containerColor = if (showResetAction) MaterialTheme.colorScheme.primaryContainer 
                                                    else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                                    contentColor = if (showResetAction) MaterialTheme.colorScheme.onPrimaryContainer 
                                                  else Color.White.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isZoomed) Icons.Default.RestartAlt else Icons.Default.NearMe,
                                        contentDescription = if (isZoomed) "Reset Zoom" else "Center Horizon",
                                        modifier = Modifier.size(24.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                // 2. Mode Switch Button
                                SmallFloatingActionButton(
                                    onClick = {
                                        if (!isManualMode) {
                                            val o = FloatArray(3)
                                            SensorManager.getOrientation(matrix, o)
                                            manualAzimuth.doubleValue = (Math.toDegrees(o[0].toDouble()) + 360.0) % 360.0
                                            manualPitch.doubleValue = -Math.toDegrees(o[1].toDouble())
                                            unregisterSensors()
                                        } else {
                                            registerSensors()
                                        }
                                        isManualMode = !isManualMode
                                    },
                                    containerColor = if (isManualMode) MaterialTheme.colorScheme.primaryContainer 
                                                    else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                                    contentColor = if (isManualMode) MaterialTheme.colorScheme.onPrimaryContainer 
                                                  else Color.White,
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isManualMode) Icons.Default.TouchApp else Icons.Default.Explore,
                                        contentDescription = if (isManualMode) "Manual Mode" else "Sensor Mode",
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            TimeControllerBar(
                                currentDateTime = currentDateTime,
                                zoneId = zoneId,
                                isExpanded = isTimeTravelExpanded,
                                onExpandToggle = { isTimeTravelExpanded = !isTimeTravelExpanded },
                                onDateTimeChanged = { newTime ->
                                    val timestamp = newTime.atZone(zoneId).toInstant().toEpochMilli()
                                    panchangViewModel.updateSkyViewTime(timestamp)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (!isManualMode) registerSensors()
    }

    override fun onPause() {
        super.onPause()
        unregisterSensors()
    }

    private fun registerSensors() {
        rotationSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        } ?: run {
            sensorManager.registerListener(this, accelSensor, SensorManager.SENSOR_DELAY_UI)
            sensorManager.registerListener(this, magSensor, SensorManager.SENSOR_DELAY_UI)
        }
    }

    private fun unregisterSensors() {
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val now = System.currentTimeMillis()
        if (now - lastUpdate < 33) return 

        val m = FloatArray(9)
        var success = false

        if (event?.sensor?.type == Sensor.TYPE_ROTATION_VECTOR) {
            SensorManager.getRotationMatrixFromVector(m, event.values)
            success = true
        } else {
            if (event?.sensor?.type == Sensor.TYPE_ACCELEROMETER) {
                System.arraycopy(event.values, 0, accelReading, 0, 3)
            } else if (event?.sensor?.type == Sensor.TYPE_MAGNETIC_FIELD) {
                System.arraycopy(event.values, 0, magReading, 0, 3)
            }
            if (accelReading[0] != 0f && magReading[0] != 0f) {
                success = SensorManager.getRotationMatrix(m, null, accelReading, magReading)
            }
        }

        if (success) {
            lastUpdate = now
            val remapped = FloatArray(9)
            @Suppress("DEPRECATION")
            val rotation = windowManager.defaultDisplay.rotation
            when (rotation) {
                Surface.ROTATION_0 -> SensorManager.remapCoordinateSystem(m, SensorManager.AXIS_X, SensorManager.AXIS_Z, remapped)
                Surface.ROTATION_90 -> SensorManager.remapCoordinateSystem(m, SensorManager.AXIS_Z, SensorManager.AXIS_MINUS_X, remapped)
                Surface.ROTATION_180 -> SensorManager.remapCoordinateSystem(m, SensorManager.AXIS_MINUS_X, SensorManager.AXIS_MINUS_Z, remapped)
                Surface.ROTATION_270 -> SensorManager.remapCoordinateSystem(m, SensorManager.AXIS_MINUS_Z, SensorManager.AXIS_X, remapped)
                else -> SensorManager.remapCoordinateSystem(m, SensorManager.AXIS_X, SensorManager.AXIS_Z, remapped)
            }
            _rotationMatrix.value = remapped
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun SkyView(planets: List<PlanetSkyPosition>, markers: List<SkyMarker>, cardinalNames: List<String>, matrix: FloatArray, zoom: Float, onZoomChange: (Float) -> Unit, onTap: () -> Unit) {
        val orientation = remember(matrix) {
            val o = FloatArray(3)
            SensorManager.getOrientation(matrix, o)
            o
        }

        val deviceAzimuth = (Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0
        val devicePitch = -Math.toDegrees(orientation[1].toDouble())
        val deviceRoll = Math.toDegrees(orientation[2].toDouble()).toFloat()

        val currentAzimuth = if (isManualMode) manualAzimuth.doubleValue else deviceAzimuth
        val currentPitch = if (isManualMode) manualPitch.doubleValue else devicePitch
        val currentRoll = if (isManualMode) 0f else deviceRoll

        val stars = remember { List(200) { Offset(Random.nextFloat(), Random.nextFloat()) } }
        var canvasSize by remember { mutableStateOf(Size.Zero) }
        val starPoints = remember(stars, canvasSize) {
            if (canvasSize == Size.Zero) emptyList()
            else stars.map { Offset(it.x * canvasSize.width, it.y * canvasSize.height) }
        }

        val density = LocalDensity.current
        val secondaryColor = MaterialTheme.colorScheme.secondary.toArgb()
        val tertiaryColor = MaterialTheme.colorScheme.tertiary
        val tertiaryColorArgb = tertiaryColor.toArgb()
        val outlineVariant = MaterialTheme.colorScheme.outlineVariant
        val outlineVariantArgb = outlineVariant.toArgb()

        val cardinalPaint = remember(density, secondaryColor) {
            android.graphics.Paint().apply {
                color = secondaryColor
                textSize = with(density) { 20.sp.toPx() }
                isFakeBoldText = true
                textAlign = android.graphics.Paint.Align.CENTER
                isAntiAlias = true
            }
        }

        val rashiLabelPaint = remember(zoom, tertiaryColorArgb) {
            android.graphics.Paint().apply {
                color = tertiaryColorArgb
                textSize = 32f * sqrt(zoom).coerceAtMost(2f)
                textAlign = android.graphics.Paint.Align.CENTER
                isAntiAlias = false
            }
        }

        val nakshatraLabelPaint = remember(zoom, outlineVariantArgb) {
            android.graphics.Paint().apply {
                color = outlineVariantArgb
                textSize = 24f * sqrt(zoom).coerceAtMost(2f)
                textAlign = android.graphics.Paint.Align.CENTER
                isAntiAlias = false
            }
        }

        val starLabelPaint = remember(zoom) {
            android.graphics.Paint().apply {
                color = android.graphics.Color.WHITE
                textSize = 24f * sqrt(zoom).coerceAtMost(2f)
                textAlign = android.graphics.Paint.Align.CENTER
                isAntiAlias = false
                alpha = (255 * 0.6f).toInt()
            }
        }

        val vishnuPadaPaint = remember(tertiaryColorArgb) {
            android.graphics.Paint().apply {
                color = tertiaryColorArgb
                style = android.graphics.Paint.Style.STROKE
                strokeWidth = 3f
                isAntiAlias = true
            }
        }

        val planetLabelPaint = remember(zoom) {
            android.graphics.Paint().apply {
                color = android.graphics.Color.WHITE
                textAlign = android.graphics.Paint.Align.CENTER
                isAntiAlias = false
            }
        }

        val directions = remember(cardinalNames) {
            val fallbacks = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
            List(8) { i -> (i * 45.0) to (cardinalNames.getOrElse(i) { fallbacks[i] }) }
        }

        val stroke1 = with(LocalDensity.current) { 1.dp.toPx() }
        val stroke08 = with(LocalDensity.current) { 0.8.dp.toPx() }

        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { canvasSize = it.toSize() }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { onTap() },
                        onDoubleTap = { onZoomChange(1f) }
                    )
                }
                .pointerInput(isManualMode) {
                    detectTransformGestures { _, pan, zoomChange, _ ->
                        val newZoom = (zoomFactor.floatValue * zoomChange).coerceIn(1.0f, 20.0f)
                        onZoomChange(newZoom)
                        if (isManualMode) {
                            val sensitivity = 0.15f / zoomFactor.floatValue
                            manualAzimuth.doubleValue = (manualAzimuth.doubleValue - (pan.x * sensitivity)) % 360.0
                            if (manualAzimuth.doubleValue < 0) manualAzimuth.doubleValue += 360.0
                            manualPitch.doubleValue = (manualPitch.doubleValue + (pan.y * sensitivity)).coerceIn(-90.0, 90.0)
                        }
                    }
                }
                .drawWithCache {
                    val radCamAz = Math.toRadians(currentAzimuth)
                    val radCamEl = Math.toRadians(currentPitch)
                    val sA = sin(-radCamAz); val cA = cos(-radCamAz)
                    val sP = sin(radCamEl); val cP = cos(radCamEl)
                    val center = Offset(size.width / 2f, size.height / 2f)

                    onDrawWithContent {
                        drawRect(Color(0xFF00050A))
                        
                        rotate(degrees = -currentRoll, pivot = center) {
                            // Horizon line
                            var prevH: Offset? = null
                            for (step in 0..36) { // Reduced resolution
                                val p = projectStereographicOptimized(step * 10.0, 0.0, sA, cA, sP, cP, center, zoom, size.width)
                                if (p != null && prevH != null) drawLine(Color.Cyan.copy(alpha = 0.2f), prevH!!, p, 4f)
                                prevH = p
                            }

                            // Markers (Boundaries, Lines) - No more intermediate interpolation!
                            markers.forEach { marker ->
                                if (marker.type == MarkerType.RASHI_LABEL || marker.type == MarkerType.NAKSHATRA_LABEL || marker.type == MarkerType.SPECIAL_MARKER || marker.type == MarkerType.VEDIC_STAR || marker.type == MarkerType.STAR_CLUSTER || marker.type == MarkerType.ZENITH || marker.type == MarkerType.NADIR) return@forEach
                                
                                val p1 = projectStereographicOptimized(marker.azStart, marker.elStart, sA, cA, sP, cP, center, zoom, size.width)
                                val p2 = projectStereographicOptimized(marker.azEnd, marker.elEnd, sA, cA, sP, cP, center, zoom, size.width)
                                
                                if (p1 != null && p2 != null) {
                                    val color = when (marker.type) {
                                        MarkerType.RASHI_BOUNDARY -> tertiaryColor.copy(alpha = 0.35f)
                                        MarkerType.ECLIPTIC_LINE -> Color.Cyan.copy(alpha = 0.2f)
                                        MarkerType.LUNAR_ORBIT -> Color.White.copy(alpha = 0.1f)
                                        MarkerType.VEDIC_FIGURE -> Color(outlineVariantArgb).copy(alpha = 0.4f)
                                        else -> outlineVariant.copy(alpha = 0.25f)
                                    }
                                    val style = if (marker.type == MarkerType.VEDIC_FIGURE) {
                                        Stroke(width = 1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)))
                                    } else {
                                        Stroke(if (marker.type == MarkerType.RASHI_BOUNDARY) stroke1 else stroke08)
                                    }
                                    drawLine(color, p1, p2, (style as Stroke).width, pathEffect = style.pathEffect)

                                    if (marker.type == MarkerType.VEDIC_FIGURE) {
                                        drawCircle(Color.White.copy(alpha = 0.7f), 2.5f * sqrt(zoom).coerceAtMost(2f), p1)
                                        drawCircle(Color.White.copy(alpha = 0.7f), 2.5f * sqrt(zoom).coerceAtMost(2f), p2)
                                    }
                                }
                            }
                        }

                        if (starPoints.isNotEmpty()) {
                            drawPoints(starPoints, PointMode.Points, Color.White.copy(alpha = 0.3f), 2f)
                        }

                        rotate(degrees = -currentRoll, pivot = center) {
                            markers.forEach { marker ->
                                val p = projectStereographicOptimized(marker.azStart, marker.elStart, sA, cA, sP, cP, center, zoom, size.width) ?: return@forEach
                                when (marker.type) {
                                    MarkerType.SPECIAL_MARKER -> {
                                        val radius = 20f * zoom.coerceAtMost(3f)
                                        drawContext.canvas.nativeCanvas.drawCircle(p.x, p.y, radius, vishnuPadaPaint)
                                        drawContext.canvas.nativeCanvas.drawLine(p.x - radius, p.y, p.x + radius, p.y, vishnuPadaPaint)
                                        drawContext.canvas.nativeCanvas.drawLine(p.x, p.y - radius, p.x, p.y + radius, vishnuPadaPaint)
                                        if (zoom > 1.5f) drawContext.canvas.nativeCanvas.drawText(marker.name, p.x, p.y + radius + 55f, starLabelPaint)
                                    }
                                    MarkerType.VEDIC_FIGURE -> {
                                        if (zoom > 1.5f && marker.name.isNotEmpty()) {
                                            drawContext.canvas.nativeCanvas.drawText(marker.name, p.x, p.y - 50f, starLabelPaint.apply { textSize = 28f * sqrt(zoom); alpha = 200 } )
                                        }
                                    }
                                    MarkerType.STAR_CLUSTER, MarkerType.VEDIC_STAR -> {
                                        val isImportant = marker.id < 5
                                        val starSize = if (marker.id == 2) 5f else 3f
                                        val glowSize = (if (marker.id == 2) 30f else 20f) * zoom.coerceAtMost(2f)
                                        drawCircle(Brush.radialGradient(0f to Color.White.copy(alpha = 0.3f), 0.5f to Color.Transparent, center = p, radius = glowSize), radius = glowSize, center = p)
                                        drawCircle(Color.White.copy(alpha = 0.9f), starSize * sqrt(zoom).coerceAtMost(2f), p)
                                        if (marker.name.isNotEmpty() && (zoom > 1.5f || isImportant)) {
                                            drawContext.canvas.nativeCanvas.drawText(marker.name, p.x, p.y + glowSize + 35f, starLabelPaint.apply { textSize = 24f * sqrt(zoom) })
                                        }
                                    }
                                    MarkerType.RASHI_LABEL, MarkerType.NAKSHATRA_LABEL -> {
                                        val paint = if (marker.type == MarkerType.RASHI_LABEL) rashiLabelPaint else nakshatraLabelPaint
                                        paint.alpha = (255 * 0.7f).toInt()
                                        drawContext.canvas.nativeCanvas.drawText(marker.name, p.x, p.y + (if (marker.type == MarkerType.RASHI_LABEL) -60f else -30f), paint)
                                    }
                                    MarkerType.ZENITH, MarkerType.NADIR -> {
                                        val crossSize = 15f * sqrt(zoom).coerceAtMost(2f)
                                        val crossColor = if (marker.type == MarkerType.ZENITH) Color.White else Color.Gray.copy(alpha = 0.6f)
                                        drawLine(crossColor, Offset(p.x - crossSize, p.y - crossSize), Offset(p.x + crossSize, p.y + crossSize), 2f)
                                        drawLine(crossColor, Offset(p.x + crossSize, p.y - crossSize), Offset(p.x - crossSize, p.y + crossSize), 2f)
                                    }
                                    else -> {}
                                }
                            }
                            planets.forEach { planet ->
                                projectStereographicOptimized(planet.azimuth, planet.elevation, sA, cA, sP, cP, center, zoom, size.width)?.let { p ->
                                    val isSunOrMoon = planet.id == SweConst.SE_SUN || planet.id == SweConst.SE_MOON
                                    val isNode = planet.id == SweConst.SE_TRUE_NODE || planet.id == 100 || planet.id == SweConst.SE_MEAN_NODE
                                    val radius = (if (isSunOrMoon) 25f * zoom else 4f * zoom).coerceIn(4f, 300f)
                                    when {
                                        isNode -> drawCircle(Color.Gray.copy(alpha = 0.6f), radius, p, style = Stroke(2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f))))
                                        planet.id == SweConst.SE_MOON -> {
                                            drawCircle(Color.DarkGray, radius, p)
                                            val k = 1.0 - 2.0 * abs(0.5 - planet.phase)
                                            val term = (1.0 - 2.0 * k).toFloat()
                                            rotate(degrees = planet.phaseAngle.toFloat(), pivot = p) {
                                                val path = Path().apply {
                                                    addArc(Rect(p.x - radius, p.y - radius, p.x + radius, p.y + radius), -90f, 180f)
                                                    arcTo(Rect(p.x - radius * abs(term), p.y - radius, p.x + radius * abs(term), p.y + radius), 90f, if (term > 0) -180f else 180f, false)
                                                    close()
                                                }
                                                drawPath(path, Color(0xFFFFF5E1))
                                            }
                                        }
                                        else -> drawCircle(planetColor(planet.id), radius, p)
                                    }
                                    planetLabelPaint.textSize = (32f * sqrt(zoom)).coerceIn(20f, 60f)
                                    drawContext.canvas.nativeCanvas.drawText(planet.name, p.x, p.y - radius - 35f, planetLabelPaint)
                                }
                            }
                            directions.forEach { (az, label) ->
                                projectStereographicOptimized(az, 0.0, sA, cA, sP, cP, center, zoom, size.width)?.let {
                                    drawContext.canvas.nativeCanvas.drawText(label, it.x, it.y - 15f, cardinalPaint)
                                }
                            }
                        }
                    }
                }
            ) { }

            Box(Modifier.size(6.dp).align(Alignment.Center).background(Color.White.copy(0.15f)))
        }
    }

    private fun planetColor(id: Int) = when(id) {
        SweConst.SE_SUN -> Color(0xFFFFD700)
        SweConst.SE_MARS -> Color(0xFFEAA590)
        SweConst.SE_JUPITER -> Color(0xFFFFE0B2)
        else -> Color.White
    }

    private fun projectStereographicOptimized(targetAz: Double, targetEl: Double, sA: Double, cA: Double, sP: Double, cP: Double, center: Offset, zoom: Float, width: Float): Offset? {
        val radAz = Math.toRadians(targetAz); val radEl = Math.toRadians(targetEl)
        val px = cos(radEl) * sin(radAz); val py = sin(radEl); val pz = cos(radEl) * cos(radAz)
        val x1 = px * cA + pz * sA; val z1 = -px * sA + pz * cA
        val y2 = py * cP - z1 * sP; val z2 = py * sP + z1 * cP
        if (z2 < -0.8) return null
        val f = (width * zoom) / (1.0 + z2)
        return Offset(center.x + (x1 * f).toFloat(), center.y - (y2 * f).toFloat())
    }

    private fun getAngleDiff(target: Double, current: Double): Double {
        var diff = target - current
        while (diff > 180) diff -= 360.0
        while (diff < -180) diff += 360.0
        return diff
    }

    @Composable
    fun TimeControllerBar(
        currentDateTime: LocalDateTime,
        zoneId: ZoneId,
        isExpanded: Boolean,
        onExpandToggle: () -> Unit,
        onDateTimeChanged: (LocalDateTime) -> Unit
    ) {
        var sliderValue by remember(currentDateTime) { 
            mutableFloatStateOf((currentDateTime.hour * 60 + currentDateTime.minute).toFloat()) 
        }
        
        var previewTime by remember(currentDateTime) { mutableStateOf(currentDateTime) }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .animateContentSize()
                .clickable { onExpandToggle() },
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier.padding(12.dp), 
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 1. Date/Time Row (Always visible)
                Text(
                    text = previewTime.format(DateTimeFormatter.ofPattern("dd MMM yyyy  HH:mm")),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (isExpanded) {
                    Spacer(modifier = Modifier.height(12.dp))

                    // 2. Step Controls (White arrow markers)
                    Row(
                        modifier = Modifier.fillMaxWidth(), 
                        horizontalArrangement = Arrangement.SpaceEvenly, 
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onDateTimeChanged(currentDateTime.minusDays(1)) }) { 
                            Icon(Icons.Default.KeyboardDoubleArrowLeft, "Prev Day", tint = Color.White) 
                        }
                        IconButton(onClick = { onDateTimeChanged(currentDateTime.minusHours(1)) }) { 
                            Icon(Icons.Default.ChevronLeft, "Prev Hour", tint = Color.White) 
                        }
                        
                        FilledTonalIconButton(
                            onClick = { onDateTimeChanged(LocalDateTime.now(zoneId)) },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer
                            )
                        ) { 
                            Icon(Icons.Default.Update, "Now", tint = Color.White) 
                        }

                        IconButton(onClick = { onDateTimeChanged(currentDateTime.plusHours(1)) }) { 
                            Icon(Icons.Default.ChevronRight, "Next Hour", tint = Color.White) 
                        }
                        IconButton(onClick = { onDateTimeChanged(currentDateTime.plusDays(1)) }) { 
                            Icon(Icons.Default.KeyboardDoubleArrowRight, "Next Day", tint = Color.White) 
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // 3. Scrubber Slider
                    Slider(
                        value = sliderValue,
                        onValueChange = { newValue ->
                            sliderValue = newValue
                            val totalMinutes = newValue.toInt()
                            previewTime = currentDateTime.withHour(totalMinutes / 60).withMinute(totalMinutes % 60)
                        },
                        onValueChangeFinished = {
                            onDateTimeChanged(previewTime)
                        },
                        valueRange = 0f..1439f,
                        modifier = Modifier.padding(horizontal = 16.dp),
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.White,
                            inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                        )
                    )
                }
            }
        }
    }
}
