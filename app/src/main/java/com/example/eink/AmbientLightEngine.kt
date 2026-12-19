package com.example.eink

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.ln

data class AmbientLightState(
    val rawLux: Float = 180f,
    val smoothedLux: Float = 180f,
    val sensorAvailable: Boolean = false,
    val reflectanceGain: Float = 0.94f,
    val autoDimAlpha: Float = 0f,
    val autoWarmthFactor: Float = 0.02f
)

object AmbientLightCurve {
    fun smoothLux(previous: Float, rawLux: Float): Float {
        val clamped = rawLux.coerceAtLeast(0f)
        return previous * 0.75f + clamped * 0.25f
    }

    fun compute(lux: Float, isDarkTone: Boolean, sensorAvailable: Boolean = true): AmbientLightState {
        val safeLux = lux.coerceAtLeast(0f)
        val reflectanceGain = if (isDarkTone) {
            0.90f + (ln(safeLux.coerceIn(1f, 2500f) + 1f) / ln(2501f)) * 0.10f
        } else {
            0.78f + (ln(safeLux.coerceIn(1f, 2500f) + 1f) / ln(2501f)) * 0.22f
        }
        val autoDimAlpha = if (isDarkTone) {
            if (safeLux < 10f) 0.14f else 0f
        } else {
            when {
                safeLux < 5f -> 0.34f
                safeLux < 15f -> 0.24f
                safeLux < 40f -> 0.12f
                safeLux < 90f -> 0.04f
                else -> 0f
            }
        }
        val autoWarmthFactor = if (isDarkTone) {
            0.04f
        } else {
            when {
                safeLux < 15f -> 0.16f
                safeLux < 60f -> 0.09f
                else -> 0.02f
            }
        }
        return AmbientLightState(
            rawLux = safeLux,
            smoothedLux = safeLux,
            sensorAvailable = sensorAvailable,
            reflectanceGain = reflectanceGain,
            autoDimAlpha = autoDimAlpha,
            autoWarmthFactor = autoWarmthFactor
        )
    }

    fun computeManual(brightness: Float): AmbientLightState {
        val b = brightness.coerceIn(0.03f, 1.0f)
        return AmbientLightState(
            rawLux = 0f,
            smoothedLux = 0f,
            sensorAvailable = false,
            reflectanceGain = 0.70f + b * 0.30f,
            autoDimAlpha = (1.0f - b) * 0.82f,
            autoWarmthFactor = 0f
        )
    }
}

class AmbientLightEngine(
    context: Context,
    private val onStateChanged: (AmbientLightState) -> Unit
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val lightSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)

    private var smoothedLux = 180f
    private var isDarkTone = false
    private var isRegistered = false

    val hasSensor: Boolean get() = lightSensor != null

    fun setDarkTone(dark: Boolean) {
        isDarkTone = dark
        if (isRegistered) {
            emitCurrent()
        }
    }

    fun start() {
        if (lightSensor == null) {
            onStateChanged(AmbientLightCurve.compute(180f, isDarkTone, sensorAvailable = false))
            return
        }
        if (!isRegistered) {
            isRegistered = sensorManager?.registerListener(
                this,
                lightSensor,
                SensorManager.SENSOR_DELAY_UI
            ) == true
        }
        emitCurrent()
    }

    fun stop() {
        if (isRegistered) {
            sensorManager?.unregisterListener(this)
            isRegistered = false
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val lux = event?.values?.firstOrNull() ?: return
        smoothedLux = AmbientLightCurve.smoothLux(smoothedLux, lux)
        emitCurrent(rawLux = lux)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun emitCurrent(rawLux: Float = smoothedLux) {
        val computed = AmbientLightCurve.compute(smoothedLux, isDarkTone, sensorAvailable = hasSensor)
        onStateChanged(computed.copy(rawLux = rawLux))
    }
}
