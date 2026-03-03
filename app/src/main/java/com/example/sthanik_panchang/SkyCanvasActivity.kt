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
            intent.getParcelableArrayListExtra<PlanetSkyPosition>("PLANET_SKY_POSITIONS")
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
        val boundaryPath = remember { Path() }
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
            ) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val zoomR2 = size.width * zoom

                // 1. M3 Atmospheric Gradient
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF00050F), Color(0xFF001A33)),
                        startY = 0f,
                        endY = size.height
                    )
                )

                // 2. Star Field (Optimized with drawPoints)
                if (starPoints.isNotEmpty()) {
                    drawPoints(
                        points = starPoints,
                        pointMode = PointMode.Points,
                        color = Color.White.copy(alpha = 0.3f),
                        strokeWidth = 2f
                    )
                }

                rotate(degrees = -currentRoll, pivot = center) {
                    val pitchOffset = fastTanHalf(-currentPitch)
                    val horizonY = center.y - (zoomR2 * pitchOffset)

                    // 3. M3 Ground
                    drawRect(
                        color = Color(0xFF0A0C0A),
                        topLeft = Offset(-size.width * 20, horizonY),
                        size = Size(size.width * 40, size.height * 20)
                    )

                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to Color.Transparent,
                            1f to Color(0xFF001A33).copy(alpha = 0.5f),
                            startY = horizonY - 100f,
                            endY = horizonY
                        ),
                        topLeft = Offset(-size.width * 20, horizonY - 100f),
                        size = Size(size.width * 41, 100f)
                    )

                    drawLine(
                        color = Color.Cyan.copy(alpha = 0.2f),
                        start = Offset(-size.width * 20, horizonY),
                        end = Offset(size.width * 41, horizonY),
                        strokeWidth = 1.dp.toPx()
                    )

                    // Subtle Azimuthal Grid
                    for (alt in listOf(-60.0, -30.0, 30.0, 60.0)) {
                        val dEl = alt - currentPitch
                        if (abs(dEl) < 90) {
                            val yGrid = center.y - (zoomR2 * fastTanHalf(dEl))
                            drawLine(
                                Color.White.copy(alpha = 0.05f),
                                Offset(-size.width * 20, yGrid),
                                Offset(size.width * 41, yGrid),
                                0.5.dp.toPx()
                            )
                        }
                    }

                    // Cardinal Points
                    directions.forEach { (az, label) ->
                        val dAz = getAngleDiff(az, currentAzimuth)
                        if (abs(dAz) < 90) {
                            val dEl = 0.0 - currentPitch
                            if (abs(dEl) < 90) {
                                val x = center.x + (zoomR2 * fastTanHalf(dAz))
                                val y = center.y - (zoomR2 * fastTanHalf(dEl))
                                drawContext.canvas.nativeCanvas.drawText(label, x, y - 15f, cardinalPaint)
                            }
                        }
                    }

                    // --- DRAW MARKERS ---
                    markers.forEach { marker ->
                        val dAzStart = getAngleDiff(marker.azStart, currentAzimuth)
                        // Culling: If the start is way off screen, skip
                        if (abs(dAzStart) > 100) return@forEach

                        val isBoundary = marker.type == MarkerType.RASHI_BOUNDARY || marker.type == MarkerType.NAKSHATRA_DIVIDER
                        val isEcliptic = marker.type == MarkerType.ECLIPTIC_LINE
                        val isLabel = marker.type == MarkerType.RASHI_LABEL || marker.type == MarkerType.NAKSHATRA_LABEL
                        val isStar = marker.type == MarkerType.STAR_CLUSTER || marker.type == MarkerType.VEDIC_STAR
                        val isFixedPoint = marker.type == MarkerType.ZENITH || marker.type == MarkerType.NADIR

                        if (isBoundary || isEcliptic) {
                            val color = when (marker.type) {
                                MarkerType.RASHI_BOUNDARY -> tertiaryColor.copy(alpha = 0.4f)
                                MarkerType.ECLIPTIC_LINE -> Color.Cyan.copy(alpha = 0.25f)
                                else -> outlineVariant.copy(alpha = 0.3f)
                            }
                            val strokeWidth = if (marker.type == MarkerType.RASHI_BOUNDARY) stroke1 else stroke08

                            // High density for smoothness
                            val isNearPole = abs(marker.elStart) >65 || abs(marker.elEnd) > 65
                            val steps = when {
                                isNearPole && zoom > 10f -> 150
                                isNearPole -> 100
                                zoom > 5f -> 80
                                else -> 60
                            }

                            boundaryPath.reset()
                            var prevX = 0f
                            var prevY = 0f
                            var pointsAdded = 0

                            for (i in 0..steps) {
                                val frac = i.toDouble() / steps
                                val currentAzStep = marker.azStart + frac * getAngleDiff(marker.azEnd, marker.azStart)
                                val currentElStep = marker.elStart + frac * (marker.elEnd - marker.elStart)

                                val dAz = getAngleDiff(currentAzStep, currentAzimuth)
                                val dEl = currentElStep - currentPitch

                                if (abs(dAz) < 110 && abs(dEl) < 110) {
                                    // High-precision math
                                    val radAz = Math.toRadians(dAz)
                                    val radEl = Math.toRadians(dEl)
                                    val x = center.x + (zoomR2 * kotlin.math.tan(radAz / 2.0)).toFloat()
                                    val y = center.y - (zoomR2 * kotlin.math.tan(radEl / 2.0)).toFloat()

                                    when (pointsAdded) {
                                        0 -> {
                                            boundaryPath.moveTo(x, y)
                                        }
                                        1 -> {
                                            // Start the liquid flow with a simple quadratic to the midpoint
                                            val midX = (prevX + x) / 2f
                                            val midY = (prevY + y) / 2f
                                            boundaryPath.quadraticTo(prevX, prevY, midX, midY)
                                        }
                                        else -> {
                                            // --- THE LIQUID CUBIC SPLINE ---
                                            // Instead of drawing to (x,y), we draw to the MIDPOINT.
                                            // This forces the curve to be tangent to the segment, creating a "B-Spline".
                                            val midX = (prevX + x) / 2f
                                            val midY = (prevY + y) / 2f

                                            // The "Tension" control point is the previous point
                                            boundaryPath.quadraticTo(prevX, prevY, midX, midY)
                                        }
                                    }
                                    prevX = x; prevY = y
                                    pointsAdded++
                                } else {
                                    pointsAdded = 0
                                }
                            }

                            // Close the final segment
                            if (pointsAdded > 0) boundaryPath.lineTo(prevX, prevY)

                            drawPath(
                                path = boundaryPath,
                                color = color,
                                style = Stroke(
                                    width = strokeWidth
                                )
                            )
                        }

                        // --- OPTIMIZED LABELS WITH SPACING ---
                        if (isLabel) {
                            // Offset Y based on type to prevent overlap with planets on the ecliptic
                            val verticalOffset = when(marker.type) {
                                MarkerType.RASHI_LABEL -> -60f // Move Rashi labels higher
                                MarkerType.NAKSHATRA_LABEL -> -30f // Nakshatras slightly above ecliptic
                                else -> 0f
                            }
                            
                            val dEl = marker.elStart - currentPitch
                            if (abs(dAzStart) < 100 && abs(dEl) < 100) {
                                val xLabel = center.x + (zoomR2 * fastTanHalf(dAzStart))
                                val yLabel = center.y - (zoomR2 * fastTanHalf(dEl)) + verticalOffset

                                if (xLabel in 0f..size.width && yLabel in 0f..size.height) {
                                    val paint = if (marker.type == MarkerType.RASHI_LABEL) rashiLabelPaint else nakshatraLabelPaint
                                    // Reduce label alpha via paint to make it less distracting
                                    paint.alpha = (255 * 0.7f).toInt() 
                                    drawContext.canvas.nativeCanvas.drawText(marker.name, xLabel, yLabel, paint)
                                }
                            }
                        }

                        // --- STAR FIELD (Using DrawScope circles) ---
                        if (isStar) {
                            val dEl = marker.elStart - currentPitch
                            if (abs(dAzStart) < 100 && abs(dEl) < 100) {
                                val x = center.x + (zoomR2 * fastTanHalf(dAzStart))
                                val y = center.y - (zoomR2 * fastTanHalf(dEl))

                                if (x in -50f..size.width + 50f && y in -50f..size.height + 50f) {
                                    // Identify Major Stars by ID instead of hardcoded strings
                                    // 0: Dhruva, 2: Mrigavyadha
                                    val isMajorStar = marker.type == MarkerType.VEDIC_STAR && (marker.id == 0 || marker.id == 2)
                                    val isSirius = marker.type == MarkerType.VEDIC_STAR && marker.id == 2

                                    // 1. Draw Star Glow/Point
                                    val glowSize = (if (isSirius) 30f else 20f) * zoom.coerceAtMost(2f)
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            0f to Color.White.copy(alpha = 0.4f),
                                            0.4f to Color.Transparent,
                                            center = Offset(x, y),
                                            radius = glowSize
                                        ),
                                        radius = glowSize,
                                        center = Offset(x, y)
                                    )

                                    drawCircle(
                                        color = Color.White.copy(alpha = 0.9f),
                                        radius = (if (isMajorStar) 3.5f else 2f) * sqrt(zoom).coerceAtMost(2f),
                                        center = Offset(x, y)
                                    )

                                    // 2. Draw Star Label
                                    // Only show labels when zoomed in slightly to avoid clutter,
                                    // OR always show for major stars like Dhruva.
                                    if (zoom > 2.5f || isMajorStar) {
                                        nakshatraLabelPaint.textSize = (24f * sqrt(zoom)).coerceIn(20f, 40f)
                                        nakshatraLabelPaint.alpha = (255 * 0.8f).toInt()
                                        nakshatraLabelPaint.textAlign = android.graphics.Paint.Align.LEFT

                                        drawContext.canvas.nativeCanvas.drawText(
                                            marker.name,
                                            x + 25f,
                                            y + 25f,
                                            nakshatraLabelPaint
                                        )
                                    }
                                }
                            }
                        }

                        // --- ZENITH & NADIR (Cross Marks) ---
                        if (isFixedPoint) {
                            val dEl = marker.elStart - currentPitch
                            if (abs(dAzStart) < 100 && abs(dEl) < 100) {
                                val x = center.x + (zoomR2 * fastTanHalf(dAzStart))
                                val y = center.y - (zoomR2 * fastTanHalf(dEl))

                                if (x in -100f..size.width + 100f && y in -100f..size.height + 100f) {
                                    val crossSize = 15f * sqrt(zoom).coerceAtMost(2f)
                                    val crossColor = if (marker.type == MarkerType.ZENITH) Color.White else Color.Gray.copy(alpha = 0.6f)
                                    
                                    // Draw Cross (X)
                                    drawLine(crossColor, Offset(x - crossSize, y - crossSize), Offset(x + crossSize, y + crossSize), 2f)
                                    drawLine(crossColor, Offset(x + crossSize, y - crossSize), Offset(x - crossSize, y + crossSize), 2f)

                                    // Label
                                    nakshatraLabelPaint.textSize = (24f * sqrt(zoom)).coerceIn(20f, 36f)
                                    nakshatraLabelPaint.color = crossColor.toArgb()
                                    nakshatraLabelPaint.textAlign = android.graphics.Paint.Align.CENTER
                                    drawContext.canvas.nativeCanvas.drawText(marker.name, x, y + crossSize + 30f, nakshatraLabelPaint)
                                }
                            }
                        }
                    }

                    // 4. Planets
                    planets.forEach { planet ->
                        val dAz = getAngleDiff(planet.azimuth, currentAzimuth)
                        val dEl = planet.elevation - currentPitch
                        
                        // Generous culling: allow objects slightly "behind" the 180-deg field of view
                        if (abs(dAz) > 100 || abs(dEl) > 100) return@forEach

                        val x = center.x + (zoomR2 * fastTanHalf(dAz))
                        val y = center.y - (zoomR2 * fastTanHalf(dEl))

                        val isNode = planet.id == SweConst.SE_TRUE_NODE || planet.id == 100

                        if (x in -150f..size.width + 150f && y in -150f..size.height + 150f) {
                            val isSunOrMoon = planet.id == SweConst.SE_SUN || planet.id == SweConst.SE_MOON
                            
                            val targetRadius = if (isNode) {
                                val radius = 12f * zoom.coerceAtMost(2f)
                                // RAHU & KETU: Kept as mathematical points
                                drawCircle(
                                    color = Color.Gray.copy(alpha = 0.6f),
                                    radius = radius,
                                    center = Offset(x, y),
                                    style = Stroke(
                                        width = 2f,
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f))
                                    )
                                )
                                radius
                            } else {
                                // 1. Calculate a "Visual Size" factor
                                val baseMinRadius = if (isSunOrMoon) 25f * zoom else 4f * zoom

                                // PHYSICAL PLANETS: Calculated size and glow
                                val baseAngularSize = when(planet.id) {
                                    SweConst.SE_SUN -> 1920f 
                                    SweConst.SE_MOON -> 1860f
                                    SweConst.SE_JUPITER -> 45f
                                    SweConst.SE_VENUS -> 40f
                                    SweConst.SE_SATURN -> 20f
                                    SweConst.SE_MARS -> 15f
                                    else -> 8f
                                }

                                val planetColor = when(planet.id) {
                                    SweConst.SE_SUN -> Color(0xFFFFD700)
                                    SweConst.SE_MOON -> Color.White
                                    SweConst.SE_MARS -> Color(0xFFEAA590)
                                    SweConst.SE_JUPITER -> Color(0xFFFFE0B2)
                                    SweConst.SE_SATURN -> Color(0xFFFDE3A7)
                                    SweConst.SE_VENUS -> Color(0xFFFFFDE7)
                                    SweConst.SE_MERCURY -> Color(0xFFFFF9C4)
                                    else -> Color.White
                                }

                                // 2. Adjust physical radius calculation
                                val visualScale = if (isSunOrMoon) 2.5f else 1.0f 
                                val angularSizeDeg = baseAngularSize / 3600f
                                val physicalRadius = (angularSizeDeg * (PI / 180.0) * zoomR2).toFloat() * visualScale
                                
                                // 3. Final radius with a healthy floor
                                val radius = physicalRadius.coerceIn(baseMinRadius, 300f * zoom)
                                val glowRadius = radius * (if (isSunOrMoon) 1.5f else 2.5f)

                                // --- RENDERING ---

                                // 1. Draw Glow (Sun gets a warmer glow)
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        0.0f to (if(planet.id == SweConst.SE_SUN) Color(0xFFFFE082) else planetColor).copy(alpha = 0.4f),
                                        1.0f to Color.Transparent,
                                        center = Offset(x, y),
                                        radius = glowRadius
                                    ),
                                    radius = glowRadius,
                                    center = Offset(x, y)
                                )

                                if (planet.id == SweConst.SE_MOON) {
                                    // --- MOON PHASE RENDERING ---
                                    drawCircle(
                                        color = Color(0xFF151515), 
                                        radius = radius,
                                        center = Offset(x, y)
                                    )

                                    rotate(planet.phaseAngle.toFloat(), pivot = Offset(x, y)) {
                                        val phase = planet.phase.toFloat() // 0.0 -> 0.5 (Full) -> 1.0
                                        val moonPath = Path().apply {
                                            addOval(Rect(x - radius, y - radius, x + radius, y + radius))
                                        }
                                        drawContext.canvas.save()
                                        drawContext.canvas.clipPath(moonPath)

                                        val shadowShift = radius * 2.2f * (0.5f - phase)
                                        drawCircle(
                                            color = Color.White,
                                            radius = radius,
                                            center = Offset(x - shadowShift, y)
                                        )
                                        drawContext.canvas.restore()
                                    }
                                } else {
                                    drawCircle(
                                        color = planetColor,
                                        radius = radius,
                                        center = Offset(x, y)
                                    )
                                }
                                radius
                            }
                            
                            // Labeling logic - planet.name is already localized by the calculator
                            val labelName = planet.name
                            val labelSize = (32f * sqrt(zoom)).coerceIn(20f, 60f)
                            val offsetLabel = (15.dp.toPx() * sqrt(zoom)).coerceIn(15f, 60f)
                            planetLabelPaint.textSize = labelSize
                            drawContext.canvas.nativeCanvas.drawText(
                                labelName,
                                x, 
                                y - targetRadius - offsetLabel, 
                                planetLabelPaint
                            )
                        }
                    }
                }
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
}

private fun getAngleDiff(target: Double, current: Double): Double {
    var diff = target - current
    while (diff > 180) diff -= 360.0
    while (diff < -180) diff += 360.0
    return diff
}

/**
 * Small angle approximation for tan(toRadians(angleDeg / 2.0)).
 * Visual difference is negligible for angles < 20 degrees but much faster.
 */
private fun fastTanHalf(angleDeg: Double): Float {
    val halfAngleRad = angleDeg * (PI / 360.0)
    return if (abs(angleDeg) < 20.0) {
        halfAngleRad.toFloat()
    } else {
        tan(halfAngleRad).toFloat()
    }
}
