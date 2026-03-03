package com.example.sthanik_panchang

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
import androidx.compose.animation.core.copy
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import com.example.sthanik_panchang.model.MarkerType
import com.example.sthanik_panchang.model.PlanetSkyPosition
import com.example.sthanik_panchang.model.SkyMarker
import com.example.sthanik_panchang.theme.SthanikPanchangTheme
import swisseph.SweConst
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

    // Target zoom factor state
    private val zoomFactor = mutableFloatStateOf(1f)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager

        rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        magSensor = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        val planetPositions = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayListExtra("PLANET_SKY_POSITIONS", PlanetSkyPosition::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableArrayListExtra<PlanetSkyPosition>("PlanetSkyPosition")
        } ?: emptyList()

        val skyMarkers = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayListExtra("SKY_MARKERS", SkyMarker::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableArrayListExtra<SkyMarker>("SKY_MARKERS")
        } ?: emptyList()

        val cardinalPoints = intent.getStringArrayListExtra("CARDINAL_POINTS") ?: emptyList<String>()

        setContent {
            SthanikPanchangTheme {
                val matrix by _rotationMatrix

                // Animate zoom for a smooth "Stellarium" feel
                val animatedZoom by animateFloatAsState(
                    targetValue = zoomFactor.floatValue,
                    animationSpec = spring(stiffness = Spring.StiffnessLow),
                    label = "zoom"
                )

                SkyView(planetPositions, skyMarkers, cardinalPoints, matrix, animatedZoom) { newZoom ->
                    zoomFactor.floatValue = newZoom
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        rotationSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        } ?: run {
            sensorManager.registerListener(this, accelSensor, SensorManager.SENSOR_DELAY_GAME)
            sensorManager.registerListener(this, magSensor, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    override fun onPause() {
        super.onPause()
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val now = System.currentTimeMillis()
        if (now - lastUpdate < 16) return // Cap at ~60fps to save battery
        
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

        var isManualMode by remember { mutableStateOf(false) }
        var manualAzimuth by remember { mutableDoubleStateOf(0.0) }
        var manualPitch by remember { mutableDoubleStateOf(0.0) }

        val currentAzimuth = if (isManualMode) manualAzimuth else deviceAzimuth
        val currentPitch = if (isManualMode) manualPitch else devicePitch
        val currentRoll = if (isManualMode) 0f else deviceRoll

        // Generate a static star field once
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

        // Pre-create Paint objects outside DrawScope to avoid allocation during draw
        val cardinalPaint = remember(density, secondaryColor) {
            android.graphics.Paint().apply {
                color = secondaryColor
                textSize = with(density) { 20.sp.toPx() } // Fixed size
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

        val planetLabelPaint = remember(zoom) {
            android.graphics.Paint().apply {
                color = android.graphics.Color.WHITE
                textAlign = android.graphics.Paint.Align.CENTER
                isAntiAlias = false
            }
        }

        // Cardinal directions: N, NE, E, SE, S, SW, W, NW
        val directions = remember(cardinalNames) {
            val fallbacks = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
            List(8) { i ->
                (i * 45.0) to (cardinalNames.getOrElse(i) { fallbacks[i] })
            }
        }

        // Outside the Canvas, remember these to avoid re-allocation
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
                    // Pre-calculate camera sin/cos
                    val radCamAz = Math.toRadians(currentAzimuth)
                    val radCamEl = Math.toRadians(currentPitch)
                    val sA = sin(-radCamAz)
                    val cA = cos(-radCamAz)
                    val sP = sin(radCamEl)
                    val cP = cos(radCamEl)

                    val center = Offset(size.width / 2f, size.height / 2f)
                    
                    // Robust projection helper for background geometry (handles the back singularity)
                    fun projectRobust(az: Double, el: Double): Offset {
                        val rAz = Math.toRadians(az); val rEl = Math.toRadians(el)
                        val px = cos(rEl) * sin(rAz); val py = sin(rEl); val pz = cos(rEl) * cos(rAz)
                        val x1 = px * cA + pz * sA; val z1 = -px * sA + pz * cA
                        val y2 = py * cP - z1 * sP; val z2 = py * sP + z1 * cP
                        val f = (size.width * zoom) / (1.0 + z2.coerceAtLeast(-0.999))
                        return Offset(center.x + (x1 * f).toFloat(), center.y - (y2 * f).toFloat())
                    }

                    // 1. SKY DOME (Segmented Triangle Fan from Zenith to Horizon)
                    // This is stable at all pitch values and prevents vertical singularity lines.
                    val skyPath = Path()
                    val pZenith = projectRobust(0.0, 90.0)
                    for (i in 0 until 72) {
                        val az1 = i * 5.0
                        val az2 = (i + 1) * 5.0
                        val h1 = projectRobust(az1, 0.0)
                        val h2 = projectRobust(az2, 0.0)
                        
                        skyPath.moveTo(pZenith.x, pZenith.y)
                        skyPath.lineTo(h1.x, h1.y)
                        skyPath.lineTo(h2.x, h2.y)
                        skyPath.close()
                    }

                    // 2. HORIZON GLOW (Atmospheric edge)
                    val horizonPath = Path()
                    var started = false
                    for (step in 0..72) {
                        val p = projectStereographicOptimized(step * 5.0, 0.0, sA, cA, sP, cP, center, zoom, size.width)
                        if (p != null) {
                            if (!started) { horizonPath.moveTo(p.x, p.y); started = true }
                            else horizonPath.lineTo(p.x, p.y)
                        }
                    }

                    // Build Grid Paths
                    val horizonGridPaths = List(4) { Path() }
                    val gridAlts = listOf(-60.0, -30.0, 30.0, 60.0)
                    gridAlts.forEachIndexed { index, alt ->
                        val path = horizonGridPaths[index]
                        var startedGrid = false
                        for (step in 0..120) {
                            val az = (step / 120.0) * 360.0
                            val p = projectStereographicOptimized(az, alt, sA, cA, sP, cP, center, zoom, size.width)
                            if (p != null) {
                                if (!startedGrid) { path.moveTo(p.x, p.y); startedGrid = true }
                                else path.lineTo(p.x, p.y)
                            }
                        }
                        if (startedGrid) path.close()
                    }

                    // Build Marker Paths
                    val markerPaths = mutableMapOf<Int, Path>()
                    markers.forEachIndexed { index, marker ->
                        if (marker.type == MarkerType.RASHI_BOUNDARY || marker.type == MarkerType.NAKSHATRA_DIVIDER || marker.type == MarkerType.ECLIPTIC_LINE) {
                            val path = Path()
                            val steps = 40
                            var pointsAdded = 0
                            var prevX = 0f
                            var prevY = 0f

                            for (i in 0..steps) {
                                val frac = i.toDouble() / steps
                                val currentAzStep = marker.azStart + frac * getAngleDiff(marker.azEnd, marker.azStart)
                                val currentElStep = marker.elStart + frac * (marker.elEnd - marker.elStart)

                                val p = projectStereographicOptimized(currentAzStep, currentElStep, sA, cA, sP, cP, center, zoom, size.width)
                                if (p != null) {
                                    if (pointsAdded == 0) {
                                        path.moveTo(p.x, p.y)
                                    } else {
                                        val midX = (prevX + p.x) / 2f
                                        val midY = (prevY + p.y) / 2f
                                        path.quadraticTo(prevX, prevY, midX, midY)
                                    }
                                    prevX = p.x; prevY = p.y
                                    pointsAdded++
                                }
                            }
                            if (pointsAdded > 1) {
                                path.lineTo(prevX, prevY)
                                markerPaths[index] = path
                            }
                        }
                    }

                    onDrawWithContent {
                        val center = Offset(size.width / 2f, size.height / 2f)

                        // A. THE UNIVERSE (Bottom Layer - Solid Black as requested)
                        drawRect(Color(0xFF00050A))

                        // B. THE SKY DOME (Middle Layer)
                        rotate(degrees = -currentRoll, pivot = center) {
                            if (!skyPath.isEmpty) {
                                drawPath(
                                    path = skyPath,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(Color(0xFF000814), Color(0xFF001A33)),
                                        startY = 0f, endY = size.height
                                    )
                                )
                            }
                            // Horizon Glow (Atmospheric edge)
                            if (!horizonPath.isEmpty) {
                                drawPath(
                                    path = horizonPath,
                                    color = Color.Cyan.copy(alpha = 0.2f),
                                    style = Stroke(width = 4f)
                                )
                            }
                        }

                        // C. CELESTIAL OBJECTS (Top Layer - Always visible)
                        // Objects are drawn last so they remain visible above both Sky and Ground layers.
                        if (starPoints.isNotEmpty()) {
                            drawPoints(starPoints, PointMode.Points, Color.White.copy(alpha = 0.3f), 2f)
                        }

                        rotate(degrees = -currentRoll, pivot = center) {
                            // Grid
                            horizonGridPaths.forEach { path ->
                                drawPath(path, Color.White.copy(alpha = 0.05f), style = Stroke(0.5.dp.toPx()))
                            }

                            // Markers & Labels
                            markers.forEachIndexed { index, marker ->
                                val p = projectStereographicOptimized(marker.azStart, marker.elStart, sA, cA, sP, cP, center, zoom, size.width)
                                
                                val path = markerPaths[index]
                                if (path != null) {
                                    val color = when (marker.type) {
                                        MarkerType.RASHI_BOUNDARY -> tertiaryColor.copy(alpha = 0.4f)
                                        MarkerType.ECLIPTIC_LINE -> Color.Cyan.copy(alpha = 0.25f)
                                        else -> outlineVariant.copy(alpha = 0.3f)
                                    }
                                    val strokeWidth = if (marker.type == MarkerType.RASHI_BOUNDARY) stroke1 else stroke08
                                    drawPath(path, color, style = Stroke(strokeWidth))
                                }

                                if (p != null && (marker.type == MarkerType.STAR_CLUSTER || marker.type == MarkerType.VEDIC_STAR)) {
                                    val isSirius = marker.id == 2
                                    val glowSize = (if (isSirius) 30f else 20f) * zoom.coerceAtMost(2f)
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
                                    drawCircle(
                                        color = Color.White.copy(alpha = 0.9f),
                                        radius = (if (marker.id == 0 || marker.id == 2) 3.5f else 2f) * sqrt(zoom).coerceAtMost(2f),
                                        center = p
                                    )
                                }

                                if (p != null && (marker.type == MarkerType.ZENITH || marker.type == MarkerType.NADIR)) {
                                    val crossSize = 15f * sqrt(zoom).coerceAtMost(2f)
                                    val crossColor = if (marker.type == MarkerType.ZENITH) Color.White else Color.Gray.copy(alpha = 0.6f)
                                    drawLine(crossColor, Offset(p.x - crossSize, p.y - crossSize), Offset(p.x + crossSize, p.y + crossSize), 2f)
                                    drawLine(crossColor, Offset(p.x + crossSize, p.y - crossSize), Offset(p.x - crossSize, p.y + crossSize), 2f)
                                }
                                
                                if (p != null && (marker.type == MarkerType.RASHI_LABEL || marker.type == MarkerType.NAKSHATRA_LABEL)) {
                                    val verticalOffset = if (marker.type == MarkerType.RASHI_LABEL) -60f else -30f
                                    val paint = if (marker.type == MarkerType.RASHI_LABEL) rashiLabelPaint else nakshatraLabelPaint
                                    paint.alpha = (255 * 0.7f).toInt() 
                                    drawContext.canvas.nativeCanvas.drawText(marker.name, p.x, p.y + verticalOffset, paint)
                                }
                            }

                            // Planets
                            planets.forEach { planet ->
                                val p = projectStereographicOptimized(planet.azimuth, planet.elevation, sA, cA, sP, cP, center, zoom, size.width)
                                if (p != null) {
                                    val isNode = planet.id == SweConst.SE_TRUE_NODE || planet.id == 100
                                    val isSunOrMoon = planet.id == SweConst.SE_SUN || planet.id == SweConst.SE_MOON
                                    val baseMinRadius = if (isSunOrMoon) 25f * zoom else 4f * zoom
                                    
                                    val planetColor = when(planet.id) {
                                        SweConst.SE_SUN -> Color(0xFFFFD700)
                                        SweConst.SE_MARS -> Color(0xFFEAA590)
                                        SweConst.SE_JUPITER -> Color(0xFFFFE0B2)
                                        else -> Color.White
                                    }

                                    val radius = baseMinRadius.coerceIn(baseMinRadius, 300f * zoom)
                                    
                                    if (isNode) {
                                        drawCircle(Color.Gray.copy(alpha = 0.6f), 12f * zoom.coerceAtMost(2f), p, style = Stroke(2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f))))
                                    } else {
                                        drawCircle(
                                            brush = Brush.radialGradient(0f to planetColor.copy(alpha = 0.4f), 1f to Color.Transparent, center = p, radius = radius * 2),
                                            radius = radius * 2,
                                            center = p
                                        )
                                        drawCircle(planetColor, radius, p)
                                    }
                                    
                                    planetLabelPaint.textSize = (32f * sqrt(zoom)).coerceIn(20f, 60f)
                                    drawContext.canvas.nativeCanvas.drawText(planet.name, p.x, p.y - radius - 20f, planetLabelPaint)
                                }
                            }

                            // Cardinal Points
                            directions.forEach { (az, label) ->
                                val p = projectStereographicOptimized(az, 0.0, sA, cA, sP, cP, center, zoom, size.width)
                                if (p != null) {
                                     drawContext.canvas.nativeCanvas.drawText(label, p.x, p.y - 15f, cardinalPaint)
                                }
                            }
                        }
                    }
                }
            ) {
                // Content is drawn via drawWithCache
            }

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

    /**
     * Optimized Stereographic Projection.
     * Pre-calculated camera sin/cos values are passed in.
     */
    private fun projectStereographicOptimized(
        targetAz: Double, targetEl: Double,
        sA: Double, cA: Double, sP: Double, cP: Double,
        center: Offset,
        zoom: Float,
        width: Float
    ): Offset? {
        val radAz = Math.toRadians(targetAz)
        val radEl = Math.toRadians(targetEl)

        val px = cos(radEl) * sin(radAz)
        val py = sin(radEl)
        val pz = cos(radEl) * cos(radAz)

        val x1 = px * cA + pz * sA
        val z1 = -px * sA + pz * cA

        val y2 = py * cP - z1 * sP
        val z2 = py * sP + z1 * cP

        if (z2 < -0.8) return null 

        val f = (width * zoom) / (1.0 + z2)
        
        return Offset(
            center.x + (x1 * f).toFloat(),
            center.y - (y2 * f).toFloat()
        )
    }

    private fun getAngleDiff(target: Double, current: Double): Double {
        var diff = target - current
        while (diff > 180) diff -= 360.0
        while (diff < -180) diff += 360.0
        return diff
    }
}
