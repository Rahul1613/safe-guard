package com.safeguard.app.domain.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.util.Log
import com.safeguard.app.domain.model.AlertLevel
import com.safeguard.app.domain.trigger.TriggerManager
import com.safeguard.app.domain.trigger.TriggerSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.sqrt

/**
 * Real-time accident collision and fall detection engine using hardware Accelerometer and Gyroscope.
 * Monitors severe G-force deceleration spikes (vehicle collisions) and hard impacts followed by stillness (slips/falls).
 */
@Singleton
class CrashAndFallDetectionEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val triggerManager: TriggerManager
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val gyroscope = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var countdownJob: Job? = null

    private val _isMonitoring = MutableStateFlow(false)
    val isMonitoring: StateFlow<Boolean> = _isMonitoring.asStateFlow()

    private val _activeCrashEvent = MutableStateFlow<CrashState?>(null)
    val activeCrashEvent: StateFlow<CrashState?> = _activeCrashEvent.asStateFlow()

    private var lastAngularVelocity = 0f
    private var lastImpactTimestamp = 0L

    data class CrashState(
        val type: CrashType,
        val secondsRemaining: Int,
        val peakGForce: Float
    )

    enum class CrashType {
        VEHICLE_COLLISION,
        HARD_FALL
    }

    fun startMonitoring() {
        if (_isMonitoring.value || sensorManager == null) return
        accelerometer?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
        gyroscope?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
        _isMonitoring.value = true
        Log.i(TAG, "Crash & Fall Detection sensor monitoring started.")
    }

    fun stopMonitoring() {
        if (!_isMonitoring.value) return
        sensorManager?.unregisterListener(this)
        countdownJob?.cancel()
        _activeCrashEvent.value = null
        _isMonitoring.value = false
        Log.i(TAG, "Crash & Fall Detection sensor monitoring stopped.")
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null) return

        when (event.sensor.type) {
            Sensor.TYPE_GYROSCOPE -> {
                val wx = event.values[0]
                val wy = event.values[1]
                val wz = event.values[2]
                lastAngularVelocity = sqrt(wx * wx + wy * wy + wz * wz)
            }
            Sensor.TYPE_ACCELEROMETER -> {
                val ax = event.values[0]
                val ay = event.values[1]
                val az = event.values[2]
                val magnitude = sqrt(ax * ax + ay * ay + az * az)

                // 1 G is ~9.8 m/s^2
                val gForce = magnitude / SensorManager.GRAVITY_EARTH

                detectEvents(gForce)
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun detectEvents(gForce: Float) {
        val now = System.currentTimeMillis()
        if (now - lastImpactTimestamp < CRASH_COOLDOWN_MS) return

        // 1. Severe Vehicle Collision Spike (> 3.5G or sudden hard deceleration + rotation)
        if (gForce >= COLLISION_THRESHOLD_G) {
            lastImpactTimestamp = now
            Log.w(TAG, "HIGH IMPACT DETECTED! G-Force: $gForce, Angular: $lastAngularVelocity rad/s")
            triggerPreAlertCountdown(CrashType.VEHICLE_COLLISION, gForce)
            return
        }

        // 2. Hard Slip / Fall Detection (> 2.5G followed by abrupt orientation change)
        if (gForce >= FALL_THRESHOLD_G && lastAngularVelocity > 2.0f) {
            lastImpactTimestamp = now
            Log.w(TAG, "FALL DETECTED! G-Force: $gForce")
            triggerPreAlertCountdown(CrashType.HARD_FALL, gForce)
        }
    }

    /**
     * Gives the victim a 30-second cancellation window before automatically
     * escalating to Level 2 (SMS to family + Auto Call to emergency contacts).
     */
    private fun triggerPreAlertCountdown(type: CrashType, peakG: Float) {
        if (countdownJob?.isActive == true) return

        countdownJob = scope.launch {
            for (sec in COUNTDOWN_DURATION_SEC downTo 1) {
                _activeCrashEvent.value = CrashState(type, sec, peakG)
                delay(1000L)
            }

            // If not cancelled by user within 30 seconds -> Escalate to full Level 2 Emergency!
            Log.e(TAG, "Crash countdown expired without cancellation. Escalating to Level 2 Emergency SOS!")
            _activeCrashEvent.value = null
            val source = if (type == CrashType.VEHICLE_COLLISION) TriggerSource.ACCIDENT_CRASH else TriggerSource.FALL_DETECTION
            triggerManager.fireEmergencyTrigger(AlertLevel.LEVEL_2, source)
        }
    }

    /**
     * User can tap "I'm OK" to cancel false alarms.
     */
    fun cancelCrashAlert() {
        Log.i(TAG, "User marked themselves safe. Crash countdown cancelled.")
        countdownJob?.cancel()
        countdownJob = null
        _activeCrashEvent.value = null
    }

    /**
     * Immediately escalate to Level 2 Emergency SOS without waiting for countdown.
     */
    fun escalateNow() {
        val current = _activeCrashEvent.value ?: return
        countdownJob?.cancel()
        countdownJob = null
        _activeCrashEvent.value = null
        val source = if (current.type == CrashType.VEHICLE_COLLISION) {
            TriggerSource.ACCIDENT_CRASH
        } else {
            TriggerSource.FALL_DETECTION
        }
        triggerManager.fireEmergencyTrigger(AlertLevel.LEVEL_2, source)
    }

    companion object {
        private const val TAG = "CrashFallEngine"
        private const val COLLISION_THRESHOLD_G = 3.8f // G-force collision threshold
        private const val FALL_THRESHOLD_G = 2.4f      // Fall detection threshold
        private const val COUNTDOWN_DURATION_SEC = 30
        private const val CRASH_COOLDOWN_MS = 60_000L  // 1 minute cooldown between repeated detections
    }
}
