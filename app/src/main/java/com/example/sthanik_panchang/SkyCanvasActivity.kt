package com.example.sthanik_panchang

import android.content.Context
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.sthanik_panchang.model.PlanetSkyPosition
import kotlin.math.*

class SkyCanvasActivity : ComponentActivity(), SensorEventListener {
    private lateinit var sensorManager: SensorManager

    private var rotationSensor: Sensor? = null
    private var accelSensor: Sensor? = null
    private var magSensor: Sensor? = null

    private val accelReading = FloatArray(3)
    private val magReading = FloatArray(3)

    private val _rotationMatrix = mutableStateOf(FloatArray(9).apply { this[0] = 1f; this[4] = 1f; this[8] = 1f })

    // Target zoom factor state
    private var zoomFactor = mutableFloatStateOf(1f)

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

        setContent {
            val matrix by _rotationMatrix
            
            // Animate zoom for a smooth "Stellarium" feel
            val animatedZoom by animateFloatAsState(
                targetValue = zoomFactor.floatValue,
                animationSpec = spring(stiffness = Spring.StiffnessLow),
                label = "zoom"
            )

            SkyView(planetPositions, matrix, animatedZoom) { newZoom ->
                zoomFactor.floatValue = newZoom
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

    @Composable
    fun SkyView(planets: List<PlanetSkyPosition>, matrix: FloatArray, zoom: Float, onZoomChange: (Float) -> Unit) {
        val orientation = FloatArray(3)
        SensorManager.getOrientation(matrix, orientation)

        val deviceAzimuth = (Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0
        // Invert pitch to ensure objects move down when phone tilts up
        val devicePitch = -Math.toDegrees(orientation[1].toDouble())
        val deviceRoll = Math.toDegrees(orientation[2].toDouble()).toFloat()

        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF00050F))
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, zoomChange, _ ->
                        // Always calculate based on the current target (zoomFactor) to keep responsive
                        val newZoom = (zoomFactor.floatValue * zoomChange).coerceIn(1.0f, 20.0f)
                        onZoomChange(newZoom)
                    }
                }
            ) {
                val center = Offset(size.width / 2f, size.height / 2f)
                
                // Stereographic Projection: R is the radius of the "Sky Sphere".
                val R = (size.width / 2f) * zoom

                rotate(degrees = -deviceRoll, pivot = center) {
                    // Corrected Horizon logic: Distance = 2 * R * tan(angle / 2)
                    // The "angle" for the horizon is -devicePitch relative to screen center.
                    val horizonY = center.y - (2 * R * tan(Math.toRadians(-devicePitch / 2.0))).toFloat()

                    // Draw Ground
                    drawRect(
                        color = Color(0xFF050F05),
                        topLeft = Offset(-size.width * 20, horizonY),
                        size = androidx.compose.ui.geometry.Size(size.width * 40, size.height * 20)
                    )

                    // Draw Horizon Line
                    drawLine(
                        color = Color.Cyan.copy(alpha = 0.3f),
                        start = Offset(-size.width * 20, horizonY),
                        end = Offset(size.width * 41, horizonY),
                        strokeWidth = 2.dp.toPx()
                    )

                    // Cardinal Points (Locked to Horizon)
                    val directions = listOf(0.0 to "N", 90.0 to "E", 180.0 to "S", 270.0 to "W")
                    directions.forEach { (az, label) ->
                        val dAz = getAngleDiff(az, deviceAzimuth)
                        val dEl = 0.0 - devicePitch 

                        val xOffset = (2 * R * tan(Math.toRadians(dAz / 2.0))).toFloat()
                        val yOffset = (2 * R * tan(Math.toRadians(dEl / 2.0))).toFloat()

                        val x = center.x + xOffset
                        val y = center.y - yOffset

                        if (x in -100f..size.width + 100f && y in -100f..size.height + 100f) {
                            drawContext.canvas.nativeCanvas.drawText(label, x, y - 15f, android.graphics.Paint().apply {
                                color = android.graphics.Color.RED
                                textSize = (45f / sqrt(zoom)).coerceAtLeast(20f)
                                isFakeBoldText = true
                                textAlign = android.graphics.Paint.Align.CENTER
                            })
                        }
                    }

                    // Planets
                    planets.forEach { planet ->
                        val dAz = getAngleDiff(planet.azimuth, deviceAzimuth)
                        val dEl = planet.elevation - devicePitch

                        val xOffset = (2 * R * tan(Math.toRadians(dAz / 2.0))).toFloat()
                        val yOffset = (2 * R * tan(Math.toRadians(dEl / 2.0))).toFloat()

                        val planetX = center.x + xOffset
                        val planetY = center.y - yOffset

                        if (planetX in -100f..size.width + 100f && planetY in -100f..size.height + 100f) {
                            val dotRadius = (6.dp.toPx() * sqrt(zoom)).coerceIn(4f, 30f)
                            val labelSize = (32f * sqrt(zoom)).coerceIn(20f, 60f)

                            drawCircle(
                                color = Color.White,
                                radius = dotRadius,
                                center = Offset(planetX, planetY)
                            )

                            drawContext.canvas.nativeCanvas.drawText(
                                planet.name,
                                planetX,
                                planetY - dotRadius - 10f,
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

            // Central Guide
            Box(Modifier.size(6.dp).align(Alignment.Center).background(Color.White.copy(0.2f)))

            // UI Layer
            Column(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(16.dp)
                    .align(Alignment.TopStart)
            ) {
                // Close Button
                IconButton(
                    onClick = { finish() },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.Close, "Close", tint = Color.White)
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Reset Zoom Button
                IconButton(
                    onClick = { zoomFactor.floatValue = 1f },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.RestartAlt, "Reset Zoom", tint = Color.White)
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
}
