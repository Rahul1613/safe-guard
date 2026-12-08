package com.safeguard.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import android.view.KeyEvent
import androidx.core.app.NotificationCompat
import com.safeguard.app.MainActivity
import com.safeguard.app.R
import com.safeguard.app.domain.repository.SettingsRepository
import com.safeguard.app.domain.trigger.TriggerManager
import com.safeguard.app.domain.trigger.TriggerSource
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.sqrt

@AndroidEntryPoint
class GuardForegroundService : Service(), SensorEventListener {

    @Inject
    lateinit var triggerManager: TriggerManager

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var smsSender: com.safeguard.app.domain.alert.sender.SmsSender

    @Inject
    lateinit var emergencyRecoveryManager: com.safeguard.app.domain.recovery.EmergencyRecoveryManager

    @Inject
    lateinit var crashDetectionEngine: com.safeguard.app.domain.sensor.CrashAndFallDetectionEngine

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var sensorManager: SensorManager? = null
    private var accelerometer: Sensor? = null
    private var proximitySensor: Sensor? = null
    private var networkCallback: android.net.ConnectivityManager.NetworkCallback? = null
    private var batteryReceiver: com.safeguard.app.receiver.BatteryReceiver? = null
    private var isAccelerometerRegistered = false

    // Shake detection parameters
    private var isShakeEnabled = false
    private var lastShakeTime = 0L
    private var shakeCount = 0
    private val shakeThreshold = 14.5f // Acceleration magnitude threshold

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        setupSensors()
        setupBatteryMonitor()
        setupNetworkAndSmsRecovery()

        scope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                if (isShakeEnabled != settings.shakeEnabled) {
                    isShakeEnabled = settings.shakeEnabled
                    updateAccelerometerRegistration()
                }
                if (settings.crashDetectionEnabled && !crashDetectionEngine.isMonitoring.value) {
                    crashDetectionEngine.startMonitoring()
                } else if (!settings.crashDetectionEnabled && crashDetectionEngine.isMonitoring.value) {
                    crashDetectionEngine.stopMonitoring()
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildOngoingNotification()
        startForeground(NOTIFICATION_ID, notification)
        Log.i(TAG, "GuardForegroundService running (START_STICKY)")
        emergencyRecoveryManager.checkAndRecover(applicationContext)
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
        crashDetectionEngine.stopMonitoring()
        sensorManager?.unregisterListener(this)
        isAccelerometerRegistered = false
        networkCallback?.let { cb ->
            try {
                val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
                cm?.unregisterNetworkCallback(cb)
            } catch (e: Exception) {
                Log.w(TAG, "Error unregistering network callback: ${e.message}")
            }
        }
        networkCallback = null
        batteryReceiver?.let { br ->
            try {
                unregisterReceiver(br)
            } catch (e: Exception) {
                Log.w(TAG, "Error unregistering battery receiver: ${e.message}")
            }
        }
        batteryReceiver = null
        Log.i(TAG, "GuardForegroundService stopped")
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun setupBatteryMonitor() {
        try {
            val receiver = com.safeguard.app.receiver.BatteryReceiver()
            val filter = android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(receiver, filter)
            }
            batteryReceiver = receiver
        } catch (e: Exception) {
            Log.w(TAG, "Failed to register runtime BatteryReceiver: ${e.message}")
        }
    }

    // --- Network & Offline SMS Recovery ---
    private fun setupNetworkAndSmsRecovery() {
        try {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
            val callback = object : android.net.ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: android.net.Network) {
                    Log.i(TAG, "Network connection restored. Checking offline SMS queue...")
                    scope.launch {
                        smsSender.flushQueuedMessages()
                    }
                }
            }
            networkCallback = callback
            cm?.registerDefaultNetworkCallback(callback)
        } catch (e: Exception) {
            Log.w(TAG, "Could not register default network callback: ${e.message}")
        }

        // Periodic recovery check every 15s if messages are queued in offline buffer
        scope.launch {
            while (isActive) {
                delay(15000L)
                if (smsSender.hasQueuedMessages()) {
                    smsSender.flushQueuedMessages()
                }
            }
        }
    }

    // --- Shake Sensor & Pocket Proximity Listener ---
    private fun setupSensors() {
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        updateAccelerometerRegistration()

        // Pocket Mode Proximity Guard
        proximitySensor = sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY)
        proximitySensor?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
            Log.i(TAG, "Proximity sensor registered for Pocket Mode defense")
        }
    }

    private fun updateAccelerometerRegistration() {
        val sm = sensorManager ?: return
        val accel = accelerometer ?: return
        if (isShakeEnabled && !isAccelerometerRegistered) {
            sm.registerListener(this, accel, SensorManager.SENSOR_DELAY_UI)
            isAccelerometerRegistered = true
        } else if (!isShakeEnabled && isAccelerometerRegistered) {
            sm.unregisterListener(this, accel)
            isAccelerometerRegistered = false
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null) return

        if (event.sensor.type == Sensor.TYPE_PROXIMITY) {
            val distance = event.values[0]
            val maxRange = event.sensor.maximumRange
            // When covered in pocket/bag, distance is near 0
            val covered = distance < 3.0f || (distance < maxRange && distance < 5.0f)
            triggerManager.isPocketCovered = covered
            Log.d(TAG, "Proximity sensor changed: distance=$distance, covered=$covered")
            return
        }

        if (!isShakeEnabled || event.sensor.type != Sensor.TYPE_ACCELEROMETER) return

        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]
        val gForce = sqrt((x * x + y * y + z * z).toDouble()).toFloat() - SensorManager.GRAVITY_EARTH

        if (gForce > shakeThreshold) {
            val now = System.currentTimeMillis()
            val delta = now - lastShakeTime
            // Debounce individual shake peaks (250ms) to avoid counting one drop as 3 shakes
            if (delta < 250L) return

            if (delta < 2000L) {
                shakeCount++
                if (shakeCount >= 3) {
                    Log.i(TAG, "3 strong shakes detected! Registering shake escalation.")
                    shakeCount = 0
                    triggerManager.onTriggerInput(source = TriggerSource.SHAKE)
                }
            } else {
                shakeCount = 1
            }
            lastShakeTime = now
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "SafeGuard Protection Guard",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Monitors volume triggers and emergency alerts"
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun buildOngoingNotification(): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("SafeGuard Protection Active")
            .setContentText("Emergency volume trigger and background monitor running")
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "safeguard_guard_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_START = "com.safeguard.app.action.START_GUARD"
        const val ACTION_STOP = "com.safeguard.app.action.STOP_GUARD"
        private const val TAG = "GuardForegroundService"

        fun startService(context: Context) {
            val intent = Intent(context, GuardForegroundService::class.java).apply {
                action = ACTION_START
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start GuardForegroundService: ${e.message}")
            }
        }

        fun stopService(context: Context) {
            val intent = Intent(context, GuardForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.startService(intent)
            } catch (e: IllegalStateException) {
                Log.w(TAG, "GuardForegroundService not running or backgrounded during stopService: ${e.message}")
            }
        }
    }
}
