package com.seventeenpi.core.common

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import com.seventeenpi.container
import com.seventeenpi.engine.growth.StepMath
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Reads the phone's step counter (if it has one and the person allowed "Physical activity") and adds the new steps
 * to today. Called when Health & Fitness opens and about every 15 minutes, so the split between days is approximate.
 */
object StepSampler {
    fun hasSensor(ctx: Context): Boolean = ctx.getSystemService(SensorManager::class.java)?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null
    fun permitted(ctx: Context): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
        ctx.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

    suspend fun sample(ctx: Context): Boolean {
        if (!ctx.container.lifePrefs.values.value.steps || !hasSensor(ctx) || !permitted(ctx)) return false
        val sm = ctx.getSystemService(SensorManager::class.java) ?: return false
        val sensor = sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) ?: return false
        val reading = withTimeoutOrNull(4_000) {
            suspendCancellableCoroutine<Long> { cont ->
                val l = object : SensorEventListener {
                    override fun onSensorChanged(e: SensorEvent) { sm.unregisterListener(this); if (cont.isActive) cont.resume(e.values[0].toLong()) }
                    override fun onAccuracyChanged(s: Sensor?, a: Int) {}
                }
                sm.registerListener(l, sensor, SensorManager.SENSOR_DELAY_NORMAL)
                cont.invokeOnCancellation { sm.unregisterListener(l) }
            }
        } ?: return false
        val p = ctx.getSharedPreferences("step_sampler", Context.MODE_PRIVATE)
        val last = if (p.contains("last")) p.getLong("last", 0) else null
        val add = StepMath.delta(last, reading)
        p.edit().putLong("last", reading).apply()
        if (add > 0) ctx.container.life.addSteps(add.toInt())
        return true
    }

    /** Forget the last reading (when counting is turned off), so turning it on again does not add old steps. */
    fun reset(ctx: Context) = ctx.getSharedPreferences("step_sampler", Context.MODE_PRIVATE).edit().clear().apply()
}
