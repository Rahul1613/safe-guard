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
import android.util.Log
import androidx.core.app.NotificationCompat
import com.safeguard.app.MainActivity
import com.safeguard.app.domain.safewalk.SafeWalkEngine
import com.safeguard.app.domain.safewalk.SafeWalkState
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class SafeWalkService : Service() {

    @Inject
    lateinit var safeWalkEngine: SafeWalkEngine

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var collectorJob: kotlinx.coroutines.Job? = null
    private val notificationManager by lazy { getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == ACTION_STOP) {
            safeWalkEngine.stopWalk()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val durationMinutes = intent?.getIntExtra(EXTRA_DURATION_MINUTES, 15) ?: 15
        safeWalkEngine.startWalk(durationMinutes)

        val notification = buildNotification("Safe Walk Started", "Protection is active.")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val hasLoc = androidx.core.content.ContextCompat.checkSelfPermission(
                this, android.Manifest.permission.ACCESS_FINE_LOCATION
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED ||
                androidx.core.content.ContextCompat.checkSelfPermission(
                    this, android.Manifest.permission.ACCESS_COARSE_LOCATION
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            try {
                if (hasLoc) {
                    startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
            } catch (e: SecurityException) {
                Log.e(TAG, "SecurityException starting SafeWalkService foreground: ${e.message}")
                startForeground(NOTIFICATION_ID, notification)
            }
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        collectorJob?.cancel()
        collectorJob = scope.launch {
            safeWalkEngine.walkState.collect { state ->
                when (state) {
                    is SafeWalkState.Active -> {
                        val formattedTime = String.format("%02d:%02d", state.remainingSeconds / 60, state.remainingSeconds % 60)
                        val notif = buildNotification(
                            title = "Safe Walk Active",
                            text = "$formattedTime remaining. Tap to check in safely."
                        )
                        notificationManager.notify(NOTIFICATION_ID, notif)
                    }

                    is SafeWalkState.Challenge -> {
                        val notif = buildChallengeNotification(state.secondsLeft)
                        notificationManager.notify(NOTIFICATION_ID, notif)
                    }

                    is SafeWalkState.Completed, is SafeWalkState.Escalated, is SafeWalkState.Idle -> {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    }
                }
            }
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
        Log.i(TAG, "SafeWalkService stopped")
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Safe Walk Protection",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Shows live remaining time during Safe Walk journeys"
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(title: String, text: String): Notification {
        val tapIntent = Intent(this, MainActivity::class.java).apply {
            putExtra("navigate_to", "safe_walk")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
    }

    private fun buildChallengeNotification(secondsLeft: Int): Notification {
        val fullScreenIntent = Intent(this, MainActivity::class.java).apply {
            putExtra("navigate_to", "safe_walk")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            this,
            1,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("⚠️ SAFE WALK EXPIRED!")
            .setContentText("Enter PIN within ${secondsLeft}s or Level 2 emergency sirens will fire!")
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setOngoing(true)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "safeguard_safewalk_channel"
        const val NOTIFICATION_ID = 3003
        const val EXTRA_DURATION_MINUTES = "extra_duration_minutes"
        const val ACTION_STOP = "com.safeguard.app.action.STOP_SAFE_WALK"
        private const val TAG = "SafeWalkService"

        fun start(context: Context, durationMinutes: Int) {
            val intent = Intent(context, SafeWalkService::class.java).apply {
                putExtra(EXTRA_DURATION_MINUTES, durationMinutes)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, SafeWalkService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
