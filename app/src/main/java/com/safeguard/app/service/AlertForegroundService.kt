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

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        acquireWakeLock()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action

        if (action == ACTION_STOP_ALERT) {
            val cancelledByStr = intent.getStringExtra(EXTRA_CANCELLED_BY) ?: CancelledBy.PIN.name
            val cancelledBy = runCatching { CancelledBy.valueOf(cancelledByStr) }.getOrDefault(CancelledBy.PIN)
            scope.launch {
                alertOrchestrator.cancelAlert(cancelledBy)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
            return START_NOT_STICKY
        }

        val levelStr = intent?.getStringExtra(EXTRA_ALERT_LEVEL) ?: AlertLevel.LEVEL_1.name
        val isDuress = intent?.getBooleanExtra(EXTRA_IS_DURESS, false) ?: false
        val level = runCatching { AlertLevel.valueOf(levelStr) }.getOrDefault(AlertLevel.LEVEL_1)

        val notification = buildOngoingAlertNotification(level)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        scope.launch {
            Log.i(TAG, "AlertForegroundService active for level $level (duress=$isDuress)")
            when (level) {
                AlertLevel.LEVEL_2 -> alertOrchestrator.startLevel2Alert(isDuress = isDuress)
                AlertLevel.FAST_CALL -> alertOrchestrator.startFastCall()
                else -> alertOrchestrator.startLevel1Alert(isDuress = isDuress)
            }
        }

        return START_STICKY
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
            acquire(60 * 60 * 1000L) // 1 hour safety wakelock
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

    private fun buildOngoingAlertNotification(level: AlertLevel = AlertLevel.LEVEL_1): Notification {
        val destination = when (level) {
            AlertLevel.LEVEL_2 -> "level_2_emergency"
            AlertLevel.FAST_CALL -> "home"
            else -> "countdown"
        }
        val title = when (level) {
            AlertLevel.LEVEL_2 -> "🚨 EMERGENCY ALERT (LEVEL 2)"
            AlertLevel.FAST_CALL -> "📞 Emergency Fast Call Active"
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

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setOngoing(true)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .build()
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
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopAlert(context: Context, cancelledBy: CancelledBy = CancelledBy.PIN) {
            val intent = Intent(context, AlertForegroundService::class.java).apply {
                action = ACTION_STOP_ALERT
                putExtra(EXTRA_CANCELLED_BY, cancelledBy.name)
            }
            context.startService(intent)
        }
    }
}
