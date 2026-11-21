package com.safeguard.app.data.local.battery

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Utility to monitor battery percentage for emergency telemetry and low battery warnings.
 */
@Singleton
class BatteryTracker @Inject constructor(
    @ApplicationContext private val context: Context
) {
    /**
     * Returns current battery level as an integer percentage (0-100).
     */
    fun getBatteryPercentage(): Int {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val level = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        if (level in 0..100) return level

        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val batteryStatus = context.registerReceiver(null, filter)
        val currentLevel = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1

        return if (currentLevel >= 0 && scale > 0) {
            ((currentLevel / scale.toFloat()) * 100).toInt()
        } else {
            100 // Fallback estimate
        }
    }
}
