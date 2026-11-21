package com.safeguard.app.domain.fakecall

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.safeguard.app.ui.fakecall.FakeCallActivity
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeCallScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    fun triggerImmediately(callerName: String = "Dad", callerPhone: String = "+91 98765 43210") {
        Log.i(TAG, "Triggering immediate fake call from $callerName")
        val intent = Intent(context, FakeCallActivity::class.java).apply {
            putExtra(FakeCallActivity.EXTRA_CALLER_NAME, callerName)
            putExtra(FakeCallActivity.EXTRA_CALLER_PHONE, callerPhone)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        context.startActivity(intent)
    }

    fun scheduleCall(
        delaySeconds: Int,
        callerName: String = "Dad",
        callerPhone: String = "+91 98765 43210"
    ) {
        if (delaySeconds <= 0) {
            triggerImmediately(callerName, callerPhone)
            return
        }

        Log.i(TAG, "Scheduling fake call in $delaySeconds seconds from $callerName")
        val triggerTimeMs = System.currentTimeMillis() + (delaySeconds * 1000L)
        val intent = Intent(context, FakeCallActivity::class.java).apply {
            putExtra(FakeCallActivity.EXTRA_CALLER_NAME, callerName)
            putExtra(FakeCallActivity.EXTRA_CALLER_PHONE, callerPhone)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE_FAKE_CALL,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val am = alarmManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTimeMs, pendingIntent)
        } else {
            am.setExact(AlarmManager.RTC_WAKEUP, triggerTimeMs, pendingIntent)
        }
    }

    fun cancelScheduledCall() {
        val intent = Intent(context, FakeCallActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE_FAKE_CALL,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        pendingIntent?.let {
            alarmManager?.cancel(it)
            it.cancel()
        }
    }

    companion object {
        private const val TAG = "FakeCallScheduler"
        private const val REQUEST_CODE_FAKE_CALL = 7001
    }
}
