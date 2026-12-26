package com.example.ui.glass

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.example.ui.theme.LocalGlassConfig

@Immutable
data class TiltVector(
    val x: Float = 0f,
    val y: Float = 0f
)

@Composable
fun rememberDeviceTilt(): TiltVector {
    val config = LocalGlassConfig.current
    if (config.reduceMotion) return TiltVector(0f, 0f)

    val context = LocalContext.current
    var tilt by remember { mutableStateOf(TiltVector()) }

    DisposableEffect(context, config.reduceMotion) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sensorManager == null || accelerometer == null) {
            onDispose { }
        } else {
            var filteredX = 0f
            var filteredY = 0f
            var lastEmitMs = 0L
            val alpha = 0.14f

            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val now = System.currentTimeMillis()
                    if (now - lastEmitMs < 33L) return // ~30fps cap
                    lastEmitMs = now

                    val normX = (event.values[0] / 9.81f).coerceIn(-1f, 1f)
                    val normY = (event.values[1] / 9.81f).coerceIn(-1f, 1f)
                    filteredX += alpha * (normX - filteredX)
                    filteredY += alpha * (normY - filteredY)
                    tilt = TiltVector(x = filteredX, y = filteredY)
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            sensorManager.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_UI)
            onDispose {
                sensorManager.unregisterListener(listener)
            }
        }
    }
    return tilt
}
