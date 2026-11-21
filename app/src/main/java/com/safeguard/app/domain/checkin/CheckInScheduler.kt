package com.safeguard.app.domain.checkin

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.safeguard.app.receiver.CheckInReceiver
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CheckInScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    fun scheduleCheckIn(minutes: Int) {
        val triggerAtMs = System.currentTimeMillis() + (minutes * 60 * 1000L)
        Log.i(TAG, "Scheduling check-in reminder in $minutes minutes")

        val intent = Intent(context, CheckInReceiver::class.java).apply {
            action = CheckInReceiver.ACTION_CHECK_IN_REMINDER
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_CHECK_IN,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val am = alarmManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pendingIntent)
        } else {
            am.setExact(AlarmManager.RTC_WAKEUP, triggerAtMs, pendingIntent)
        }
    }

    fun cancelCheckIn() {
        val intent = Intent(context, CheckInReceiver::class.java).apply {
            action = CheckInReceiver.ACTION_CHECK_IN_REMINDER
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_CHECK_IN,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        pendingIntent?.let {
            alarmManager?.cancel(it)
            it.cancel()
        }
    }

    companion object {
        private const val TAG = "CheckInScheduler"
        const val REQUEST_CODE_CHECK_IN = 8001
    }
}
