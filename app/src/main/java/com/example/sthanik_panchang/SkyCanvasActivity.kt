package com.example.sthanik_panchang

import android.content.Context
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.sthanik_panchang.model.MarkerType
import com.example.sthanik_panchang.model.PlanetSkyPosition
import com.example.sthanik_panchang.model.SkyMarker
import com.example.sthanik_panchang.theme.SthanikPanchangTheme
import java.util.Locale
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

    // Target zoom factor state
    private val zoomFactor = mutableFloatStateOf(1f)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager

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

        setContent {
            SthanikPanchangTheme {
                val matrix by _rotationMatrix

                // Animate zoom for a smooth "Stellarium" feel
                val animatedZoom by animateFloatAsState(
                    targetValue = zoomFactor.value,
                    animationSpec = spring(stiffness = Spring.StiffnessLow),
                    label = "zoom"
                )

                SkyView(planetPositions, skyMarkers, matrix, animatedZoom) { newZoom ->
                    zoomFactor.value = newZoom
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
    fun SkyView(planets: List<PlanetSkyPosition>, markers: List<SkyMarker>, matrix: FloatArray, zoom: Float, onZoomChange: (Float) -> Unit) {
        val orientation = FloatArray(3)
        SensorManager.getOrientation(matrix, orientation)

        val deviceAzimuth = (Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0
        val devicePitch = -Math.toDegrees(orientation[1].toDouble())
        val deviceRoll = Math.toDegrees(orientation[2].toDouble()).toFloat()

        // Generate a static star field once
        val stars = remember { List(200) { Offset(Random.nextFloat(), Random.nextFloat()) } }
        val secondaryColor = MaterialTheme.colorScheme.secondary.toArgb()
        val tertiaryColor = MaterialTheme.colorScheme.tertiary
        val outlineVariant = MaterialTheme.colorScheme.outlineVariant
        val primaryContainer = MaterialTheme.colorScheme.primaryContainer

        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, zoomChange, _ ->
                        val newZoom = (zoomFactor.value * zoomChange).coerceIn(1.0f, 20.0f)
                        onZoomChange(newZoom)
                    }
                }
            ) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val zoomR = (size.width / 2f) * zoom

                // 1. M3 Atmospheric Gradient
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF00050F), Color(0xFF001A33)),
                        startY = 0f,
                        endY = size.height
                    )
                )

                // 2. Star Field (Static background noise)
                stars.forEach { star ->
                    drawCircle(Color.White.copy(alpha = 0.3f), radius = 1f, center = Offset(star.x * size.width, star.y * size.height))
                }

                rotate(degrees = -deviceRoll, pivot = center) {
                    val horizonY = center.y - (2 * zoomR * tan(Math.toRadians(-devicePitch / 2.0))).toFloat()

                    // 3. M3 Ground (Deep Surface Color)
                    drawRect(
                        color = Color(0xFF0A0C0A),
                        topLeft = Offset(-size.width * 20, horizonY),
                        size = Size(size.width * 40, size.height * 20)
                    )

                    // Draw Haze Gradient above horizon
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

                    // Draw Horizon Line
                    drawLine(
                        color = Color.Cyan.copy(alpha = 0.2f),
                        start = Offset(-size.width * 20, horizonY),
                        end = Offset(size.width * 41, horizonY),
                        strokeWidth = 1.dp.toPx()
                    )

                    // Subtle Azimuthal Grid (Spherical Context)
                    for (alt in listOf(-60.0, -30.0, 30.0, 60.0)) {
                        val yGrid = center.y - (2 * zoomR * tan(Math.toRadians((alt - devicePitch) / 2.0))).toFloat()
                        if (abs(alt - devicePitch) < 90) {
                            drawLine(
                                Color.White.copy(alpha = 0.05f),
                                Offset(-size.width * 20, yGrid),
                                Offset(size.width * 41, yGrid),
                                0.5.dp.toPx()
                            )
                        }
                    }

                    // Cardinal Points
                    val directions = listOf(0.0 to "N", 90.0 to "E", 180.0 to "S", 270.0 to "W")
                    directions.forEach { (az, label) ->
                        val dAz = getAngleDiff(az, deviceAzimuth)
                        val dEl = 0.0 - devicePitch

                        val x = center.x + (2 * zoomR * tan(Math.toRadians(dAz / 2.0))).toFloat()
                        val y = center.y - (2 * zoomR * tan(Math.toRadians(dEl / 2.0))).toFloat()

                        if (abs(dAz) < 90 && abs(dEl) < 90) {
                            drawContext.canvas.nativeCanvas.drawText(label, x, y - 15f, android.graphics.Paint().apply {
                                color = secondaryColor
                                textSize = (45f / sqrt(zoom)).coerceAtLeast(20f)
                                isFakeBoldText = true
                                textAlign = android.graphics.Paint.Align.CENTER
                            })
                        }
                    }

                    // --- DRAW MARKERS (Segmented for Natural Sphere Look) ---
                    markers.forEach { marker ->
                        val isBoundary = marker.type == MarkerType.RASHI_BOUNDARY || marker.type == MarkerType.NAKSHATRA_DIVIDER
                        val isEcliptic = marker.type == MarkerType.ECLIPTIC_LINE
                        val isLabel = marker.type == MarkerType.RASHI_LABEL || marker.type == MarkerType.NAKSHATRA_LABEL
                        val isStar = marker.type == MarkerType.STAR_CLUSTER || marker.type == MarkerType.VEDIC_STAR
                        
                        if (isBoundary || isEcliptic) {
                            val color = when (marker.type) {
                                MarkerType.RASHI_BOUNDARY -> tertiaryColor
                                MarkerType.ECLIPTIC_LINE -> Color.Cyan.copy(alpha = 0.1f)
                                else -> outlineVariant
                            }
                            val stroke = if (marker.type == MarkerType.RASHI_BOUNDARY) 1.5.dp.toPx() else 0.8.dp.toPx()
                            
                            val steps = if (isEcliptic) 20 else 10 
                            for (i in 0 until steps) {
                                val frac1 = i.toDouble() / steps
                                val frac2 = (i + 1).toDouble() / steps
                                
                                val currentAz = marker.azStart + frac1 * getAngleDiff(marker.azEnd, marker.azStart)
                                val currentEl = marker.elStart + frac1 * (marker.elEnd - marker.elStart)
                                
                                val nextAz = marker.azStart + frac2 * getAngleDiff(marker.azEnd, marker.azStart)
                                val nextEl = marker.elStart + frac2 * (marker.elEnd - marker.elStart)

                                val dAz1 = getAngleDiff(currentAz, deviceAzimuth)
                                val dEl1 = currentEl - devicePitch
                                
                                val dAz2 = getAngleDiff(nextAz, deviceAzimuth)
                                val dEl2 = nextEl - devicePitch

                                if (abs(dAz1) < 90 && abs(dEl1) < 90 && abs(dAz2) < 90 && abs(dEl2) < 90) {
                                    val x1 = center.x + (2 * zoomR * tan(Math.toRadians(dAz1 / 2.0))).toFloat()
                                    val y1 = center.y - (2 * zoomR * tan(Math.toRadians(dEl1 / 2.0))).toFloat()
                                    val x2 = center.x + (2 * zoomR * tan(Math.toRadians(dAz2 / 2.0))).toFloat()
                                    val y2 = center.y - (2 * zoomR * tan(Math.toRadians(dEl2 / 2.0))).toFloat()

                                    drawLine(
                                        color = color,
                                        start = Offset(x1, y1),
                                        end = Offset(x2, y2),
                                        strokeWidth = stroke,
                                        pathEffect = if (marker.type == MarkerType.RASHI_BOUNDARY || isEcliptic) null else PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                                    )
                                }
                            }
                        }

                        if (isLabel) {
                            val dAz = getAngleDiff(marker.azStart, deviceAzimuth)
                            val dEl = marker.elStart - devicePitch
                            
                            val xLabel = center.x + (2 * zoomR * tan(Math.toRadians(dAz / 2.0))).toFloat()
                            val yLabel = center.y - (2 * zoomR * tan(Math.toRadians(dEl / 2.0))).toFloat()

                            if (abs(dAz) < 60 && xLabel in 0f..size.width && yLabel in 0f..size.height) {
                                drawContext.canvas.nativeCanvas.drawText(
                                    marker.name,
                                    xLabel,
                                    yLabel,
                                    android.graphics.Paint().apply {
                                        this.color = (if (marker.type == MarkerType.RASHI_LABEL) tertiaryColor else outlineVariant).toArgb()
                                        this.textSize = (if (marker.type == MarkerType.RASHI_LABEL) 32f else 24f) * sqrt(zoom).coerceAtMost(2f)
                                        this.alpha = 255
                                        this.textAlign = android.graphics.Paint.Align.CENTER
                                    }
                                )
                            }
                        }

                        if (isStar) {
                            val dAz = getAngleDiff(marker.azStart, deviceAzimuth)
                            val dEl = marker.elStart - devicePitch
                            
                            val x = center.x + (2 * zoomR * tan(Math.toRadians(dAz / 2.0))).toFloat()
                            val y = center.y - (2 * zoomR * tan(Math.toRadians(dEl / 2.0))).toFloat()

                            if (abs(dAz) < 90 && x in 0f..size.width && y in 0f..size.height) {
                                val isDhruva = marker.name.contains("Dhruva")
                                val isSirius = marker.name.contains("Mrigavyadha")
                                val isKrittika = marker.name == "Krittika" || marker.name == "" // krittika cluster secondary stars
                                
                                val glowColor = when {
                                    isDhruva -> tertiaryColor
                                    isSirius -> Color.Cyan
                                    else -> primaryContainer
                                }
                                val glowAlpha = if (isKrittika) 0.3f else 0.6f
                                val glowSize = (if (isSirius) 30f else 20f) * zoom.coerceAtMost(3f)

                                // 1. Draw the "Glow"
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(glowColor.copy(alpha = glowAlpha), Color.Transparent),
                                        center = Offset(x, y),
                                        radius = glowSize
                                    ),
                                    radius = glowSize,
                                    center = Offset(x, y)
                                )

                                // 2. Draw the Star Core
                                drawCircle(
                                    color = Color.White,
                                    radius = (if (isSirius) 4f else 3f) * sqrt(zoom),
                                    center = Offset(x, y)
                                )

                                // 3. Label
                                if (zoom > 2.5f && marker.name.isNotEmpty()) {
                                    drawContext.canvas.nativeCanvas.drawText(
                                        marker.name,
                                        x,
                                        y + glowSize + 10f,
                                        android.graphics.Paint().apply {
                                            color = Color.White.toArgb()
                                            textSize = 28f * sqrt(zoom).coerceAtMost(1.5f)
                                            textAlign = android.graphics.Paint.Align.CENTER
                                            typeface = Typeface.DEFAULT_BOLD
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // 4. Planets with M3 Glow
                    planets.forEach { planet ->
                        val dAz = getAngleDiff(planet.azimuth, deviceAzimuth)
                        val dEl = planet.elevation - devicePitch
                        val x = center.x + (2 * zoomR * tan(Math.toRadians(dAz / 2.0))).toFloat()
                        val y = center.y - (2 * zoomR * tan(Math.toRadians(dEl / 2.0))).toFloat()

                        if (abs(dAz) < 85 && abs(dEl) < 85) { 
                            if (x in -100f..size.width + 100f && y in -100f..size.height + 100f) {
                                val dotRadius = (4.dp.toPx() * sqrt(zoom)).coerceIn(4f, 20f)
                                val glowRadius = (12.dp.toPx() * sqrt(zoom)).coerceIn(10f, 50f)
                                val labelSize = (32f * sqrt(zoom)).coerceIn(20f, 60f)

                                drawCircle(
                                    color = Color.White.copy(alpha = 0.2f),
                                    radius = glowRadius,
                                    center = Offset(x, y)
                                )
                                drawCircle(
                                    color = Color.White,
                                    radius = dotRadius,
                                    center = Offset(x, y)
                                )

                                drawContext.canvas.nativeCanvas.drawText(
                                    planet.name,
                                    x,
                                    y - glowRadius - 10f,
                                    android.graphics.Paint().apply {
                                        color = android.graphics.Color.WHITE
                                        textSize = labelSize
                                        textAlign = android.graphics.Paint.Align.CENTER
                                    }
                                )
                            }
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

            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(24.dp)
                    .fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                tonalElevation = 4.dp
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = "Current Orientation",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Azimuth: ${deviceAzimuth.toInt()}°", style = MaterialTheme.typography.bodySmall)
                        Text("Pitch: ${devicePitch.toInt()}°", style = MaterialTheme.typography.bodySmall)
                        Text("Zoom: ${String.format(Locale.getDefault(), "%.1f", zoom)}x", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

private fun getAngleDiff(target: Double, current: Double): Double {
    var diff = target - current
    while (diff > 180) diff -= 360.0
    while (diff < -180) diff += 360.0
    return diff
}
