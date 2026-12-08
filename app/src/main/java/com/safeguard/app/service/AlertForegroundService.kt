package com.safeguard.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import com.safeguard.app.MainActivity
import com.safeguard.app.domain.alert.AlertOrchestrator
import com.safeguard.app.domain.model.AlertLevel
import com.safeguard.app.domain.model.CancelledBy
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class AlertForegroundService : Service() {

    @Inject
    lateinit var alertOrchestrator: AlertOrchestrator

    @Inject
    lateinit var recoveryManager: com.safeguard.app.domain.recovery.EmergencyRecoveryManager

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var wakeLock: PowerManager.WakeLock? = null
    private var countdownJob: kotlinx.coroutines.Job? = null

    override fun onCreate() {
        super.onCreate()
        acquireWakeLock()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action

        if (action == ACTION_STOP_ALERT) {
            countdownJob?.cancel()
            countdownJob = null
            val cancelledByStr = intent.getStringExtra(EXTRA_CANCELLED_BY) ?: CancelledBy.PIN.name
            val cancelledBy = runCatching { CancelledBy.valueOf(cancelledByStr) }.getOrDefault(CancelledBy.PIN)
            scope.launch {
                alertOrchestrator.cancelAlert(cancelledBy)
                if (cancelledBy == CancelledBy.DURESS) {
                    // Keep service alive silently for covert duress tracking & evidence capture
                    val silentNotif = buildOngoingAlertNotification(AlertLevel.LEVEL_1, isCovertDuress = true)
                    val nm = getSystemService(NotificationManager::class.java)
                    nm?.notify(NOTIFICATION_ID, silentNotif)
                } else {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf(startId)
                }
            }
            return START_NOT_STICKY
        }

        // Handle OS restart with null intent: only resume if an active emergency was persisted
        val isRestartFromNull = intent == null
        if (isRestartFromNull && !recoveryManager.isEmergencyInterrupted()) {
            Log.i(TAG, "AlertForegroundService restarted with null intent and no active emergency; stopping.")
            stopSelf(startId)
            return START_NOT_STICKY
        }

        val level = if (isRestartFromNull) {
            recoveryManager.getInterruptedLevel()
        } else {
            val levelStr = intent?.getStringExtra(EXTRA_ALERT_LEVEL) ?: AlertLevel.LEVEL_1.name
            runCatching { AlertLevel.valueOf(levelStr) }.getOrDefault(AlertLevel.LEVEL_1)
        }
        val isDuress = if (isRestartFromNull) {
            recoveryManager.isInterruptedDuress()
        } else {
            intent?.getBooleanExtra(EXTRA_IS_DURESS, false) ?: false
        }

        val notification = buildOngoingAlertNotification(level, isCovertDuress = isDuress)
        startForegroundSafely(notification)

        scope.launch {
            Log.i(TAG, "AlertForegroundService active for level $level (duress=$isDuress, restart=$isRestartFromNull)")
            when (level) {
                AlertLevel.LEVEL_2 -> {
                    countdownJob?.cancel()
                    alertOrchestrator.startLevel2Alert(isDuress = isDuress)
                }
                AlertLevel.FAST_CALL -> {
                    countdownJob?.cancel()
                    alertOrchestrator.startFastCall()
                }
                else -> {
                    countdownJob?.cancel()
                    if (isRestartFromNull) {
                        alertOrchestrator.startLevel1Alert(isDuress = isDuress)
                    } else {
                        // 5-second countdown grace period with haptic pulse to allow false-alarm cancellation
                        countdownJob = launch {
                            val vibrator = getSystemService(android.os.Vibrator::class.java)
                            for (sec in 5 downTo 1) {
                                updateCountdownNotification(sec)
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    vibrator?.vibrate(android.os.VibrationEffect.createOneShot(80, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
                                }
                                kotlinx.coroutines.delay(1000L)
                            }
                            val finalNotification = buildOngoingAlertNotification(AlertLevel.LEVEL_1, isCovertDuress = isDuress)
                            val nm = getSystemService(NotificationManager::class.java)
                            nm?.notify(NOTIFICATION_ID, finalNotification)
                            alertOrchestrator.startLevel1Alert(isDuress = isDuress)
                        }
                    }
                }
            }
        }

        return START_STICKY
    }

    private fun startForegroundSafely(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            var fgType = 0
            val hasLocation = androidx.core.content.ContextCompat.checkSelfPermission(
                this, android.Manifest.permission.ACCESS_FINE_LOCATION
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED ||
                androidx.core.content.ContextCompat.checkSelfPermission(
                    this, android.Manifest.permission.ACCESS_COARSE_LOCATION
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (hasLocation) {
                fgType = fgType or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val hasCamera = androidx.core.content.ContextCompat.checkSelfPermission(
                    this, android.Manifest.permission.CAMERA
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                val hasMic = androidx.core.content.ContextCompat.checkSelfPermission(
                    this, android.Manifest.permission.RECORD_AUDIO
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                if (hasCamera) fgType = fgType or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
                if (hasMic) fgType = fgType or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            }
            try {
                if (fgType != 0) {
                    startForeground(NOTIFICATION_ID, notification, fgType)
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
            } catch (e: SecurityException) {
                Log.e(TAG, "SecurityException starting foreground with types=$fgType: ${e.message}")
                try {
                    startForeground(NOTIFICATION_ID, notification)
                } catch (e2: Exception) {
                    Log.e(TAG, "Fallback startForeground failed: ${e2.message}")
                }
            }
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
        releaseWakeLock()
        Log.i(TAG, "AlertForegroundService stopped")
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun acquireWakeLock() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SafeGuard:AlertWakeLock").apply {
            setReferenceCounted(false)
            acquire(5 * 60 * 1000L) // 5 minutes transient safety wakelock
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error releasing alert wake lock: ${e.message}")
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "SafeGuard Emergency Alert",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Ongoing location transmission during an active emergency alert"
                setShowBadge(true)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun buildOngoingAlertNotification(
        level: AlertLevel = AlertLevel.LEVEL_1,
        isCovertDuress: Boolean = false
    ): Notification {
        if (isCovertDuress) {
            return NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("SafeGuard Protection")
                .setContentText("Background safety service running")
                .setSmallIcon(com.safeguard.app.R.drawable.ic_stat_safeguard)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_MIN)
                .build()
        }

        val destination = when (level) {
            AlertLevel.LEVEL_2 -> "level_2_emergency"
            AlertLevel.FAST_CALL -> "home"
            else -> "countdown"
        }
        val title = when (level) {
            AlertLevel.LEVEL_2 -> "EMERGENCY ALERT (LEVEL 2)"
            AlertLevel.FAST_CALL -> "Emergency Fast Call Active"
            else -> "Emergency Alert Active"
        }
        val text = when (level) {
            AlertLevel.LEVEL_2 -> "Siren, strobe, and emergency calling active"
            AlertLevel.FAST_CALL -> "Calling family members and emergency contacts"
            else -> "Transmitting live location and notifying contacts"
        }

        val fullScreenIntent = Intent(this, MainActivity::class.java).apply {
            putExtra("navigate_to", destination)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            this,
            0,
            fullScreenIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // Always require PIN verification by opening the PIN screen instead of stopping directly
        val cancelPinIntent = Intent(this, MainActivity::class.java).apply {
            putExtra("navigate_to", if (level == AlertLevel.LEVEL_2) "level_2_emergency" else "countdown")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val cancelPendingIntent = PendingIntent.getActivity(
            this,
            999,
            cancelPinIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(com.safeguard.app.R.drawable.ic_stat_safeguard)
            .setOngoing(true)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "CANCEL (ENTER PIN)", cancelPendingIntent)
            .build()
    }

    private fun updateCountdownNotification(secondsLeft: Int) {
        val cancelPinIntent = Intent(this, MainActivity::class.java).apply {
            putExtra("navigate_to", "countdown")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val cancelPendingIntent = PendingIntent.getActivity(
            this,
            999,
            cancelPinIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val fullScreenIntent = Intent(this, MainActivity::class.java).apply {
            putExtra("navigate_to", "countdown")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            this,
            0,
            fullScreenIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Emergency Alert Triggering in ${secondsLeft}s")
            .setContentText("Tap 'CANCEL (ENTER PIN)' if triggered by mistake")
            .setSmallIcon(com.safeguard.app.R.drawable.ic_stat_safeguard)
            .setOngoing(true)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "CANCEL (ENTER PIN)", cancelPendingIntent)
            .build()

        val nm = getSystemService(NotificationManager::class.java)
        nm?.notify(NOTIFICATION_ID, notification)
    }

    companion object {
        const val CHANNEL_ID = "safeguard_alert_channel"
        const val NOTIFICATION_ID = 2002
        const val ACTION_START_ALERT = "com.safeguard.app.action.START_ALERT"
        const val ACTION_STOP_ALERT = "com.safeguard.app.action.STOP_ALERT"
        const val EXTRA_ALERT_LEVEL = "extra_alert_level"
        const val EXTRA_IS_DURESS = "extra_is_duress"
        const val EXTRA_CANCELLED_BY = "extra_cancelled_by"
        private const val TAG = "AlertForegroundService"

        fun startAlert(context: Context, level: AlertLevel, isDuress: Boolean = false) {
            val intent = Intent(context, AlertForegroundService::class.java).apply {
                action = ACTION_START_ALERT
                putExtra(EXTRA_ALERT_LEVEL, level.name)
                putExtra(EXTRA_IS_DURESS, isDuress)
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start AlertForegroundService: ${e.message}")
            }
        }

        fun stopAlert(context: Context, cancelledBy: CancelledBy = CancelledBy.PIN) {
            val intent = Intent(context, AlertForegroundService::class.java).apply {
                action = ACTION_STOP_ALERT
                putExtra(EXTRA_CANCELLED_BY, cancelledBy.name)
            }
            try {
                context.startService(intent)
            } catch (e: IllegalStateException) {
                Log.w(TAG, "AlertForegroundService not running or backgrounded during stopAlert: ${e.message}")
            }
        }
    }
}
