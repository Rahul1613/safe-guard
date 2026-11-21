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
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.sqrt

@AndroidEntryPoint
class GuardForegroundService : Service(), SensorEventListener {

    @Inject
    lateinit var triggerManager: TriggerManager

    @Inject
    lateinit var settingsRepository: SettingsRepository

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var wakeLock: PowerManager.WakeLock? = null
    private var sensorManager: SensorManager? = null
    private var accelerometer: Sensor? = null
    private var mediaSession: MediaSession? = null
    private var silentAudioTrack: AudioTrack? = null

    // Shake detection parameters
    private var isShakeEnabled = false
    private var lastShakeTime = 0L
    private var shakeCount = 0
    private val shakeThreshold = 14.5f // Acceleration magnitude threshold

    override fun onCreate() {
        super.onCreate()
        acquireWakeLock()
        createNotificationChannel()
        setupShakeDetector()
        setupMediaSessionFallback()

        scope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                isShakeEnabled = settings.shakeEnabled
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
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
        sensorManager?.unregisterListener(this)
        mediaSession?.release()
        silentAudioTrack?.release()
        releaseWakeLock()
        Log.i(TAG, "GuardForegroundService stopped")
    }

    override fun onBind(intent: Intent?): IBinder? = null

    // --- Shake Sensor Listener ---
    private fun setupShakeDetector() {
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        accelerometer?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (!isShakeEnabled || event == null) return

        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]
        val gForce = sqrt((x * x + y * y + z * z).toDouble()).toFloat() - SensorManager.GRAVITY_EARTH

        if (gForce > shakeThreshold) {
            val now = System.currentTimeMillis()
            if (now - lastShakeTime < 2000L) {
                shakeCount++
                if (shakeCount >= 3) {
                    Log.i(TAG, "3 strong shakes detected! Registering shake trigger sequence.")
                    shakeCount = 0
                    // 3 shakes within 2s counts as 3 presses per spec section 2.2
                    repeat(3) {
                        triggerManager.onTriggerInput(source = TriggerSource.SHAKE)
                    }
                }
            } else {
                shakeCount = 1
            }
            lastShakeTime = now
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    // --- Bluetooth Earbuds & Headset Button Listener via MediaSession ---
    private fun setupMediaSessionFallback() {
        try {
            mediaSession = MediaSession(this, "SafeGuardMediaSession").apply {
                setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS or MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS)
                setPlaybackState(
                    PlaybackState.Builder()
                        .setActions(
                            PlaybackState.ACTION_PLAY or
                            PlaybackState.ACTION_PAUSE or
                            PlaybackState.ACTION_PLAY_PAUSE or
                            PlaybackState.ACTION_SKIP_TO_NEXT or
                            PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                            PlaybackState.ACTION_FAST_FORWARD or
                            PlaybackState.ACTION_REWIND
                        )
                        .setState(PlaybackState.STATE_PLAYING, 0, 1.0f)
                        .build()
                )
                setCallback(object : MediaSession.Callback() {
                    override fun onMediaButtonEvent(mediaButtonIntent: Intent): Boolean {
                        val keyEvent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            mediaButtonIntent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            mediaButtonIntent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
                        }

                        if (keyEvent?.action == KeyEvent.ACTION_DOWN) {
                            Log.i(TAG, "Bluetooth earbud/earpod button pressed: keyCode=${keyEvent.keyCode}")
                            triggerManager.onTriggerInput(source = TriggerSource.BLUETOOTH_BUTTON)
                            return true
                        }
                        return super.onMediaButtonEvent(mediaButtonIntent)
                    }
                })
                isActive = true
            }
            Log.i(TAG, "MediaSession active for Bluetooth earbud / headset emergency triggers.")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to initialize MediaSession fallback: ${e.message}")
        }
    }

    private fun acquireWakeLock() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SafeGuard:GuardWakeLock").apply {
            setReferenceCounted(false)
            acquire(24 * 60 * 60 * 1000L) // 24 hours keep-alive
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error releasing wake lock: ${e.message}")
        }
    }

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
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopService(context: Context) {
            val intent = Intent(context, GuardForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
