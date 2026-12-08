package com.safeguard.app.receiver

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.safeguard.app.MainActivity
import com.safeguard.app.R
import com.safeguard.app.domain.model.AlertLevel
import com.safeguard.app.service.AlertForegroundService
import dagger.hilt.android.AndroidEntryPoint

/**
 * Handles scheduled check-in reminders, "I'm Safe" confirmations,
 * and 10-minute unacknowledged escalation to Level 1 alert.
 */
@AndroidEntryPoint
class CheckInReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        when (action) {
            ACTION_CHECK_IN_REMINDER -> {
                val hasNotifPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    androidx.core.content.ContextCompat.checkSelfPermission(
                        context, android.Manifest.permission.POST_NOTIFICATIONS
                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                } else true

                if (!hasNotifPerm) {
                    Log.w(TAG, "POST_NOTIFICATIONS denied; skipping check-in notification & timeout to avoid silent false alarm.")
                    return
                }
                Log.i(TAG, "Check-in reminder triggered. Showing notification with 10-minute timeout.")
                createNotificationChannel(notificationManager)
                showCheckInNotification(context, notificationManager)
                scheduleEscalationTimeout(context)
            }

            ACTION_CHECK_IN_SAFE -> {
                Log.i(TAG, "User confirmed 'I'm Safe'! Cancelling escalation alarm and dismissing notification.")
                notificationManager.cancel(NOTIFICATION_ID)
                cancelEscalationTimeout(context)
            }

            ACTION_CHECK_IN_TIMEOUT -> {
                Log.e(TAG, "Check-in reminder was not acknowledged within 10 minutes! Escalating to Level 1 alert.")
                notificationManager.cancel(NOTIFICATION_ID)
                try {
                    AlertForegroundService.startAlert(context, AlertLevel.LEVEL_1)
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to start AlertForegroundService on check-in timeout: ${e.message}")
                }
            }
        }
    }

    private fun showCheckInNotification(context: Context, manager: NotificationManager) {
        val safeIntent = Intent(context, CheckInReceiver::class.java).apply {
            action = ACTION_CHECK_IN_SAFE
        }
        val safePendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_SAFE,
            safeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle("SafeGuard Check-in")
            .setContentText("Are you safe? Tap 'I'm Safe' to confirm. Auto-alert in 10 mins.")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openAppPendingIntent)
            .setAutoCancel(true)
            .addAction(android.R.drawable.checkbox_on_background, "I'm Safe", safePendingIntent)
            .build()

        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun scheduleEscalationTimeout(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val timeoutMs = System.currentTimeMillis() + TIMEOUT_DURATION_MS

        val intent = Intent(context, CheckInReceiver::class.java).apply {
            action = ACTION_CHECK_IN_TIMEOUT
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_TIMEOUT,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timeoutMs, pendingIntent)
                } else {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timeoutMs, pendingIntent)
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timeoutMs, pendingIntent)
            } else {
                alarmManager.setExact(AlarmManager.RTC_WAKEUP, timeoutMs, pendingIntent)
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException scheduling check-in timeout alarm: ${e.message}")
        }
    }

    private fun cancelEscalationTimeout(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, CheckInReceiver::class.java).apply {
            action = ACTION_CHECK_IN_TIMEOUT
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_TIMEOUT,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        pendingIntent?.let {
            alarmManager.cancel(it)
            it.cancel()
        }
    }

    private fun createNotificationChannel(manager: NotificationManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Check-in Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Periodic check-in safety reminders"
            }
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_ID = "safeguard_checkin_channel"
        const val NOTIFICATION_ID = 4004
        const val ACTION_CHECK_IN_REMINDER = "com.safeguard.app.ACTION_CHECK_IN_REMINDER"
        const val ACTION_CHECK_IN_SAFE = "com.safeguard.app.ACTION_CHECK_IN_SAFE"
        const val ACTION_CHECK_IN_TIMEOUT = "com.safeguard.app.ACTION_CHECK_IN_TIMEOUT"
        const val TIMEOUT_DURATION_MS = 10 * 60 * 1000L // 10 minutes
        const val REQUEST_CODE_SAFE = 8002
        const val REQUEST_CODE_TIMEOUT = 8003
        private const val TAG = "CheckInReceiver"
    }
}
