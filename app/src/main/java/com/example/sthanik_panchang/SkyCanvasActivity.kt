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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import com.example.sthanik_panchang.model.PlanetSkyPosition
import swisseph.SweConst

class SkyCanvasActivity : ComponentActivity(), SensorEventListener {
    private lateinit var sensorManager: SensorManager
    private var rotationSensor: Sensor? = null

    // Using a single State for the matrix to trigger recomposition
    private val _rotationMatrix = mutableStateOf(FloatArray(9).apply { this[0] = 1f; this[4] = 1f; this[8] = 1f })

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

        val planetPositions = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayListExtra("PLANET_SKY_POSITIONS", PlanetSkyPosition::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableArrayListExtra<PlanetSkyPosition>("PLANET_SKY_POSITIONS")
        } ?: emptyList()

        setContent {
            val matrix by _rotationMatrix
            SkyView(planetPositions, matrix)
        }
    }

    override fun onResume() {
        super.onResume()
        rotationSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    override fun onPause() {
        super.onPause()
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type == Sensor.TYPE_ROTATION_VECTOR) {
            val m = FloatArray(9)
            SensorManager.getRotationMatrixFromVector(m, event.values)

            // STABILIZATION FIX: 
            // We need to remap based on how the user is holding the phone.
            val remapped = FloatArray(9)
            @Suppress("DEPRECATION")
            val rotation = windowManager.defaultDisplay.rotation
            
            when (rotation) {
                Surface.ROTATION_0 -> // Portrait
                    SensorManager.remapCoordinateSystem(m, SensorManager.AXIS_X, SensorManager.AXIS_Z, remapped)
                Surface.ROTATION_90 -> // Landscape Left
                    SensorManager.remapCoordinateSystem(m, SensorManager.AXIS_Z, SensorManager.AXIS_MINUS_X, remapped)
                Surface.ROTATION_270 -> // Landscape Right
                    SensorManager.remapCoordinateSystem(m, SensorManager.AXIS_MINUS_Z, SensorManager.AXIS_X, remapped)
                else -> 
                    SensorManager.remapCoordinateSystem(m, SensorManager.AXIS_X, SensorManager.AXIS_Z, remapped)
            }
            
            _rotationMatrix.value = remapped
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    @Composable
    fun SkyView(planets: List<PlanetSkyPosition>, matrix: FloatArray) {
        val orientation = FloatArray(3)
        SensorManager.getOrientation(matrix, orientation)

        // Azimuth (Yaw)
        val deviceAzimuth = (Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0
        
        // Pitch (Altitude): 0 is horizon.
        val devicePitch = Math.toDegrees(orientation[1].toDouble())
        
        // Roll (Tilt)
        val deviceRoll = Math.toDegrees(orientation[2].toDouble()).toFloat()

        Box(modifier = Modifier.fillMaxSize().background(Color(0xFF00050F))) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                
                // FOV Logic: Stellarium uses ~60-70 degrees for a realistic feel.
                val fovDegrees = 70f 
                val fovRadians = Math.toRadians(fovDegrees.toDouble())
                val focalLength = size.width / (2.0 * Math.tan(fovRadians / 2.0))

                rotate(degrees = -deviceRoll, pivot = center) {
                    
                    // --- 1. PROJECTION CALCULATION ---
                    val verticalAngleRad = Math.toRadians(devicePitch)
                    val horizonYOffset = (focalLength * Math.tan(verticalAngleRad)).toFloat()
                    val horizonY = center.y - horizonYOffset // INVERTED FIX

                    // --- 2. DRAW GROUND ---
                    drawRect(
                        color = Color(0xFF050F05), // Darker ground
                        topLeft = Offset(-size.width * 2, horizonY),
                        size = androidx.compose.ui.geometry.Size(size.width * 5, size.height * 5)
                    )

                    // --- 3. DRAW HORIZON LINE ---
                    drawLine(
                        color = Color.Cyan.copy(alpha = 0.2f),
                        start = Offset(-size.width, horizonY),
                        end = Offset(size.width * 2, horizonY),
                        strokeWidth = 3.dp.toPx()
                    )

                    // --- 4. DRAW DIRECTIONS ---
                    val directions = listOf(0.0 to "N", 90.0 to "E", 180.0 to "S", 270.0 to "W")
                    directions.forEach { (az, label) ->
                        val dAz = getAngleDiff(az, deviceAzimuth)
                        val dAzRad = Math.toRadians(dAz)
                        
                        // X-Projection: Using Tan for wide-angle perspective
                        val x = center.x + (focalLength * Math.tan(dAzRad)).toFloat()

                        if (Math.abs(dAz) < 90) { // Only draw if in front of the "camera"
                            drawContext.canvas.nativeCanvas.drawText(label, x, horizonY - 15f, android.graphics.Paint().apply {
                                color = android.graphics.Color.RED
                                textSize = 45f
                                isFakeBoldText = true
                                textAlign = android.graphics.Paint.Align.CENTER
                            })
                        }
                    }

                    // --- 5. DRAW PLANETS ---
                    planets.forEach { planet ->
                        val dAz = getAngleDiff(planet.azimuth, deviceAzimuth)
                        val dAzRad = Math.toRadians(dAz)
                        
                        val planetX = center.x + (focalLength * Math.tan(dAzRad)).toFloat()
                        // Stabilize planet relative to projected horizon
                        val planetY = horizonY - (focalLength * Math.tan(Math.toRadians(planet.elevation))).toFloat()

                        if (Math.abs(dAz) < 50) {
                            drawCircle(
                                color = Color.White,
                                radius = 5.dp.toPx(),
                                center = Offset(planetX, planetY)
                            )
                            drawContext.canvas.nativeCanvas.drawText(
                                planet.name, 
                                planetX, 
                                planetY - 30f, 
                                android.graphics.Paint().apply {
                                    color = android.graphics.Color.WHITE
                                    textSize = 32f
                                    textAlign = android.graphics.Paint.Align.CENTER
                                }
                            )
                        }
                    }
                }
            }
            
            // Central Crosshair (Dim)
            Box(Modifier.size(2.dp).align(Alignment.Center).background(Color.White.copy(0.3f)))

            // Close Button
            IconButton(onClick = { finish() }, modifier = Modifier.padding(16.dp).align(Alignment.TopStart)) {
                Icon(Icons.Default.Close, "Close", tint = Color.White)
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
