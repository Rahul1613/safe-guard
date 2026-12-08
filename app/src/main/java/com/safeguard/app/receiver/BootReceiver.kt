package com.safeguard.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.safeguard.app.service.GuardForegroundService

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        Log.i(TAG, "Boot event received: $action")

        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == "android.intent.action.QUICKBOOT_POWERON"
        ) {
            try {
                GuardForegroundService.startService(context)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start GuardForegroundService on boot ($action): ${e.message}")
            }
        }
    }

    companion object {
        private const val TAG = "BootReceiver"
    }
}
