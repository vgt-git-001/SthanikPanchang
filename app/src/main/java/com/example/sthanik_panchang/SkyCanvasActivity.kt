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
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager

        rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        magSensor = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        setContent {
            val panchangViewModel: PanchangViewModel = viewModel()
            val uiState by panchangViewModel.uiState.collectAsState()
            
            SthanikPanchangTheme {
                val matrix by _rotationMatrix

                val animatedZoom by animateFloatAsState(
                    targetValue = zoomFactor.floatValue,
                    animationSpec = spring(stiffness = Spring.StiffnessLow),
                    label = "zoom"
                )

                // 1. Always show the dark background immediately
                Box(modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF00050A))) {
                    
                    // 2. Use SkyViewData if available, otherwise fallback to existing Panchang data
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
                            onZoomChange = { zoomFactor.floatValue = it }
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

                    Box(modifier = Modifier.align(Alignment.BottomCenter)) {
                        TimeControllerBar(
                            currentDateTime = currentDateTime,
                            zoneId = zoneId,
                            onDateTimeChanged = { newTime ->
                                val timestamp = newTime.atZone(zoneId).toInstant().toEpochMilli()
                                // Use the lightweight update for scrubbing
                                panchangViewModel.updateSkyViewTime(timestamp)
                            }
                        )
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
    fun SkyView(planets: List<PlanetSkyPosition>, markers: List<SkyMarker>, cardinalNames: List<String>, matrix: FloatArray, zoom: Float, onZoomChange: (Float) -> Unit) {
        val orientation = remember(matrix) {
            val o = FloatArray(3)
            SensorManager.getOrientation(matrix, o)
            o
        }

        val deviceAzimuth = (Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0
        val devicePitch = -Math.toDegrees(orientation[1].toDouble())
        val deviceRoll = Math.toDegrees(orientation[2].toDouble()).toFloat()

        var manualAzimuth by remember { mutableDoubleStateOf(0.0) }
        var manualPitch by remember { mutableDoubleStateOf(0.0) }

        val currentAzimuth = if (isManualMode) manualAzimuth else deviceAzimuth
        val currentPitch = if (isManualMode) manualPitch else devicePitch
        val currentRoll = if (isManualMode) 0f else deviceRoll

        val stars = remember { List(300) { Offset(Random.nextFloat(), Random.nextFloat()) } }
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
                .pointerInput(isManualMode) {
                    detectTransformGestures { _, pan, zoomChange, _ ->
                        val newZoom = (zoomFactor.floatValue * zoomChange).coerceIn(1.0f, 20.0f)
                        onZoomChange(newZoom)
                        if (isManualMode) {
                            val sensitivity = 0.15f / zoomFactor.floatValue
                            manualAzimuth = (manualAzimuth - (pan.x * sensitivity)) % 360.0
                            if (manualAzimuth < 0) manualAzimuth += 360.0
                            manualPitch = (manualPitch + (pan.y * sensitivity)).coerceIn(-90.0, 90.0)
                        }
                    }
                }
                .drawWithCache {
                    val radCamAz = Math.toRadians(currentAzimuth)
                    val radCamEl = Math.toRadians(currentPitch)
                    val sA = sin(-radCamAz)
                    val cA = cos(-radCamAz)
                    val sP = sin(radCamEl)
                    val cP = cos(radCamEl)
                    val center = Offset(size.width / 2f, size.height / 2f)

                    val horizonPath = Path()
                    var started = false
                    for (step in 0..72) {
                        val az = step * 5.0
                        val p = projectStereographicOptimized(az, 0.0, sA, cA, sP, cP, center, zoom, size.width)
                        if (p != null) {
                            if (!started) {
                                horizonPath.moveTo(p.x, p.y)
                                started = true
                            } else {
                                horizonPath.lineTo(p.x, p.y)
                            }
                        } else {
                            started = false 
                        }
                    }

                    val horizonGridPaths = List(4) { Path() }
                    val gridAlts = listOf(-60.0, -30.0, 30.0, 60.0)
                    gridAlts.forEachIndexed { index, alt ->
                        val path = horizonGridPaths[index]
                        var startedGrid = false
                        for (step in 0..120) {
                            val az = (step / 120.0) * 360.0
                            val p = projectStereographicOptimized(az, alt, sA, cA, sP, cP, center, zoom, size.width)
                            if (p != null) {
                                if (!startedGrid) {
                                    path.moveTo(p.x, p.y)
                                    startedGrid = true
                                } else {
                                    path.lineTo(p.x, p.y)
                                }
                            } else {
                                startedGrid = false
                            }
                        }
                    }

                    val markerPaths = mutableMapOf<Int, Path>()
                    markers.forEachIndexed { index, marker ->
                        if (marker.type == MarkerType.RASHI_BOUNDARY || marker.type == MarkerType.NAKSHATRA_DIVIDER || marker.type == MarkerType.ECLIPTIC_LINE || marker.type == MarkerType.LUNAR_ORBIT || marker.type == MarkerType.VEDIC_FIGURE) {
                            val path = Path()
                            if (marker.type == MarkerType.VEDIC_FIGURE) {
                                val p1 = projectStereographicOptimized(marker.azStart, marker.elStart, sA, cA, sP, cP, center, zoom, size.width)
                                val p2 = projectStereographicOptimized(marker.azEnd, marker.elEnd, sA, cA, sP, cP, center, zoom, size.width)
                                if (p1 != null && p2 != null) {
                                    path.moveTo(p1.x, p1.y)
                                    path.lineTo(p2.x, p2.y)
                                    markerPaths[index] = path
                                }
                            } else {
                                val steps = 20
                                var pointsAdded = 0
                                var lastPWasNull = true
                                var prevX = 0f; var prevY = 0f
                                for (i in 0..steps) {
                                    val frac = i.toDouble() / steps
                                    val curAz = marker.azStart + frac * getAngleDiff(marker.azEnd, marker.azStart)
                                    val curEl = marker.elStart + frac * (marker.elEnd - marker.elStart)
                                    val p = projectStereographicOptimized(curAz, curEl, sA, cA, sP, cP, center, zoom, size.width)
                                    if (p != null) {
                                        if (lastPWasNull) {
                                            path.moveTo(p.x, p.y)
                                            lastPWasNull = false
                                        } else {
                                            path.quadraticTo(prevX, prevY, (prevX + p.x) / 2f, (prevY + p.y) / 2f)
                                        }
                                        prevX = p.x; prevY = p.y; pointsAdded++
                                    } else {
                                        lastPWasNull = true
                                    }
                                }
                                if (pointsAdded > 1) {
                                    if (!lastPWasNull) path.lineTo(prevX, prevY)
                                    markerPaths[index] = path
                                }
                            }
                        }
                    }

                    onDrawWithContent {
                        drawRect(Color(0xFF00050A))
                        rotate(degrees = -currentRoll, pivot = center) {
                            if (!horizonPath.isEmpty) {
                                drawPath(horizonPath, Color.Cyan.copy(alpha = 0.2f), style = Stroke(width = 4f))
                            }
                            horizonGridPaths.forEach { drawPath(it, Color.White.copy(alpha = 0.05f), style = Stroke(0.5.dp.toPx())) }
                        }
                        
                        if (starPoints.isNotEmpty()) {
                            drawPoints(starPoints, PointMode.Points, Color.White.copy(alpha = 0.3f), 2f)
                        }
                        
                        rotate(degrees = -currentRoll, pivot = center) {
                            markers.forEachIndexed { index, marker ->
                                val p = projectStereographicOptimized(marker.azStart, marker.elStart, sA, cA, sP, cP, center, zoom, size.width)
                                markerPaths[index]?.let { path ->
                                    val color = when (marker.type) {
                                        MarkerType.RASHI_BOUNDARY -> tertiaryColor.copy(alpha = 0.4f)
                                        MarkerType.ECLIPTIC_LINE -> Color.Cyan.copy(alpha = 0.25f)
                                        MarkerType.LUNAR_ORBIT -> Color.White.copy(alpha = 0.15f)
                                        MarkerType.VEDIC_FIGURE -> Color(outlineVariantArgb).copy(alpha = 0.5f)
                                        else -> outlineVariant.copy(alpha = 0.3f)
                                    }
                                    val strokeWidth = if (marker.type == MarkerType.RASHI_BOUNDARY) stroke1 else stroke08
                                    val style = if (marker.type == MarkerType.VEDIC_FIGURE) {
                                        Stroke(width = 1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)))
                                    } else {
                                        Stroke(strokeWidth)
                                    }
                                    drawPath(path, color, style = style)
                                    
                                    // FIX: Always draw endpoint stars for Figures (Trishanku, Prajapati, etc.)
                                    if (marker.type == MarkerType.VEDIC_FIGURE) {
                                        val pStart = projectStereographicOptimized(marker.azStart, marker.elStart, sA, cA, sP, cP, center, zoom, size.width)
                                        val pEnd = projectStereographicOptimized(marker.azEnd, marker.elEnd, sA, cA, sP, cP, center, zoom, size.width)
                                        if (pStart != null) drawCircle(Color.White.copy(alpha = 0.8f), 2.5f * sqrt(zoom).coerceAtMost(2f), pStart)
                                        if (pEnd != null) drawCircle(Color.White.copy(alpha = 0.8f), 2.5f * sqrt(zoom).coerceAtMost(2f), pEnd)
                                    }
                                }

                                if (p != null) {
                                    when {
                                        marker.type == MarkerType.SPECIAL_MARKER -> { // Vishnu-pada
                                            val radius = 20f * zoom.coerceAtMost(3f)
                                            drawContext.canvas.nativeCanvas.drawCircle(p.x, p.y, radius, vishnuPadaPaint)
                                            drawContext.canvas.nativeCanvas.drawLine(p.x - radius, p.y, p.x + radius, p.y, vishnuPadaPaint)
                                            drawContext.canvas.nativeCanvas.drawLine(p.x, p.y - radius, p.x, p.y + radius, vishnuPadaPaint)
                                            if (zoom > 1.5f) {
                                                // Spaced label: below the crosshair
                                                drawContext.canvas.nativeCanvas.drawText(marker.name, p.x, p.y + radius + 55f, starLabelPaint)
                                            }
                                        }
                                        marker.type == MarkerType.VEDIC_FIGURE -> {
                                            if (zoom > 1.5f && marker.name.isNotEmpty()) {
                                                // Spaced figure label: above the starting star
                                                drawContext.canvas.nativeCanvas.drawText(
                                                    marker.name, p.x, p.y - 50f, 
                                                    starLabelPaint.apply { textSize = 28f * sqrt(zoom); alpha = 200 }
                                                )
                                            }
                                        }
                                        marker.type == MarkerType.STAR_CLUSTER || marker.type == MarkerType.VEDIC_STAR -> {
                                            val starSize = if (marker.id == 2) 5f else 3f
                                            val glowSize = (if (marker.id == 2) 30f else 20f) * zoom.coerceAtMost(2f)
                                            drawCircle(
                                                brush = Brush.radialGradient(
                                                    0f to Color.White.copy(alpha = 0.3f),
                                                    0.5f to Color.Transparent,
                                                    center = p,
                                                    radius = glowSize
                                                ),
                                                radius = glowSize,
                                                center = p
                                            )
                                            drawCircle(Color.White.copy(alpha = 0.9f), starSize * sqrt(zoom).coerceAtMost(2f), p)
                                            
                                            // Spaced star label: below the glow
                                            if (marker.name.isNotEmpty() && (zoom > 1.5f || marker.id < 5)) {
                                                drawContext.canvas.nativeCanvas.drawText(marker.name, p.x, p.y + glowSize + 35f, starLabelPaint.apply { textSize = 24f * sqrt(zoom) })
                                            }
                                        }
                                    }
                                }

                                if (p != null && (marker.type == MarkerType.RASHI_LABEL || marker.type == MarkerType.NAKSHATRA_LABEL)) {
                                    val paint = if (marker.type == MarkerType.RASHI_LABEL) rashiLabelPaint else nakshatraLabelPaint
                                    paint.alpha = (255 * 0.7f).toInt()
                                    drawContext.canvas.nativeCanvas.drawText(marker.name, p.x, p.y + (if (marker.type == MarkerType.RASHI_LABEL) -60f else -30f), paint)
                                }
                                if (p != null && (marker.type == MarkerType.ZENITH || marker.type == MarkerType.NADIR)) {
                                    val crossSize = 15f * sqrt(zoom).coerceAtMost(2f)
                                    val crossColor = if (marker.type == MarkerType.ZENITH) Color.White else Color.Gray.copy(alpha = 0.6f)
                                    drawLine(crossColor, Offset(p.x - crossSize, p.y - crossSize), Offset(p.x + crossSize, p.y + crossSize), 2f)
                                    drawLine(crossColor, Offset(p.x + crossSize, p.y - crossSize), Offset(p.x - crossSize, p.y + crossSize), 2f)
                                }
                            }
                            planets.forEach { planet ->
                                val p = projectStereographicOptimized(planet.azimuth, planet.elevation, sA, cA, sP, cP, center, zoom, size.width)
                                if (p != null) {
                                    val isSunOrMoon = planet.id == SweConst.SE_SUN || planet.id == SweConst.SE_MOON
                                    val isNode = planet.id == SweConst.SE_TRUE_NODE || planet.id == 100 || planet.id == SweConst.SE_MEAN_NODE
                                    val radius = (if (isSunOrMoon) 25f * zoom else 4f * zoom).coerceIn(4f, 300f)
                                    
                                    when {
                                        isNode -> {
                                            drawCircle(
                                                color = Color.Gray.copy(alpha = 0.6f),
                                                radius = radius,
                                                center = p,
                                                style = Stroke(width = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f)))
                                            )
                                        }
                                        planet.id == SweConst.SE_MOON -> {
                                            drawCircle(Color.DarkGray, radius, p)
                                            val k = 1.0 - 2.0 * abs(0.5 - planet.phase)
                                            val terminatorWidthFactor = (1.0 - 2.0 * k).toFloat()
                                            rotate(degrees = planet.phaseAngle.toFloat(), pivot = p) {
                                                val moonPath = Path().apply {
                                                    addArc(
                                                        Rect(p.x - radius, p.y - radius, p.x + radius, p.y + radius),
                                                        -90f,
                                                        180f
                                                    )
                                                    arcTo(
                                                        rect = Rect(
                                                            p.x - radius * abs(terminatorWidthFactor),
                                                            p.y - radius,
                                                            p.x + radius * abs(terminatorWidthFactor),
                                                            p.y + radius
                                                        ),
                                                        startAngleDegrees = 90f,
                                                        sweepAngleDegrees = if (terminatorWidthFactor > 0) -180f else 180f,
                                                        forceMoveTo = false
                                                    )
                                                    close()
                                                }
                                                drawPath(moonPath, Color(0xFFFFF5E1))
                                            }
                                        }
                                        else -> {
                                            drawCircle(planetColor(planet.id), radius, p)
                                        }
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

            CenterAlignedTopAppBar(
                title = { Text("Sky View", style = MaterialTheme.typography.titleMedium, color = Color.White) },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Color.Transparent),
                navigationIcon = {
                    IconButton(onClick = { finish() }) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                    }
                },
                actions = {
                    IconButton(onClick = { onZoomChange(1f) }) {
                        Icon(Icons.Default.RestartAlt, "Reset", tint = Color.White)
                    }
                }
            )

            ExtendedFloatingActionButton(
                onClick = {
                    if (!isManualMode) {
                        manualAzimuth = deviceAzimuth
                        manualPitch = devicePitch
                        unregisterSensors()
                    } else {
                        registerSensors()
                    }
                    isManualMode = !isManualMode
                },
                modifier = Modifier
                    .padding(16.dp)
                    .align(Alignment.BottomEnd),
                containerColor = if (isManualMode) MaterialTheme.colorScheme.primaryContainer 
                                else MaterialTheme.colorScheme.secondaryContainer,
                icon = {
                    Icon(
                        imageVector = if (isManualMode) Icons.Default.TouchApp else Icons.Default.Explore,
                        contentDescription = null
                    )
                },
                text = { 
                    Text(if (isManualMode) "Manual Mode" else "Device Sensor") 
                }
            )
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
        onDateTimeChanged: (LocalDateTime) -> Unit
    ) {
        // Local state for the slider to prevent jumping while dragging
        var sliderValue by remember(currentDateTime) { 
            mutableFloatStateOf((currentDateTime.hour * 60 + currentDateTime.minute).toFloat()) 
        }
        
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .padding(bottom = 80.dp), // Space for FAB
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 1. Date/Time Display
                Text(
                    text = currentDateTime.format(DateTimeFormatter.ofPattern("dd MMM yyyy  HH:mm")),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(8.dp))

                // 2. Step Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onDateTimeChanged(currentDateTime.minusDays(1)) }) {
                        Icon(Icons.Default.KeyboardDoubleArrowLeft, "Prev Day")
                    }
                    IconButton(onClick = { onDateTimeChanged(currentDateTime.minusHours(1)) }) {
                        Icon(Icons.Default.ChevronLeft, "Prev Hour")
                    }
                    
                    // Reset to Now using the app's current timezone
                    FilledTonalIconButton(onClick = { 
                        onDateTimeChanged(LocalDateTime.now(zoneId)) 
                    }) {
                        Icon(Icons.Default.Update, "Reset to Now")
                    }

                    IconButton(onClick = { onDateTimeChanged(currentDateTime.plusHours(1)) }) {
                        Icon(Icons.Default.ChevronRight, "Next Hour")
                    }
                    IconButton(onClick = { onDateTimeChanged(currentDateTime.plusDays(1)) }) {
                        Icon(Icons.Default.KeyboardDoubleArrowRight, "Next Day")
                    }
                }

                // 3. Scrubber Slider
                Slider(
                    value = sliderValue,
                    onValueChange = { newValue ->
                        sliderValue = newValue
                        val totalMinutes = newValue.toInt()
                        val newTime = currentDateTime.withHour(totalMinutes / 60)
                            .withMinute(totalMinutes % 60)
                        onDateTimeChanged(newTime)
                    },
                    valueRange = 0f..1439f,
                    modifier = Modifier.padding(horizontal = 16.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    )
                )
            }
        }
    }
}
