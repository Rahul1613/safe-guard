package com.safeguard.app.domain.recovery

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.safeguard.app.domain.model.AlertLevel
import com.safeguard.app.service.AlertForegroundService
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EmergencyRecoveryManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun markEmergencyActive(sessionId: Long, level: AlertLevel, isDuress: Boolean = false) {
        prefs.edit()
            .putBoolean(KEY_IS_ACTIVE, true)
            .putLong(KEY_SESSION_ID, sessionId)
            .putString(KEY_LEVEL, level.name)
            .putBoolean(KEY_IS_DURESS, isDuress)
            .putLong(KEY_TIMESTAMP, System.currentTimeMillis())
            .commit()
        Log.i(TAG, "Emergency state persisted for recovery: Session #$sessionId, Level: $level, Duress: $isDuress")
    }

    fun markEmergencyResolved() {
        prefs.edit()
            .putBoolean(KEY_IS_ACTIVE, false)
            .putLong(KEY_SESSION_ID, 0L)
            .putString(KEY_LEVEL, AlertLevel.NONE.name)
            .putBoolean(KEY_IS_DURESS, false)
            .commit()
        Log.i(TAG, "Emergency state cleared. No interrupted session to recover.")
    }

    fun isEmergencyInterrupted(): Boolean {
        val isActive = prefs.getBoolean(KEY_IS_ACTIVE, false)
        val timestamp = prefs.getLong(KEY_TIMESTAMP, 0L)
        // If an emergency was active within the last 60 minutes, it is considered interrupted
        val withinTimeWindow = (System.currentTimeMillis() - timestamp) < MAX_RECOVERY_WINDOW_MS
        return isActive && withinTimeWindow
    }

    fun getInterruptedSessionId(): Long = prefs.getLong(KEY_SESSION_ID, 0L)

    fun isInterruptedDuress(): Boolean = prefs.getBoolean(KEY_IS_DURESS, false)

    fun getInterruptedLevel(): AlertLevel {
        val levelStr = prefs.getString(KEY_LEVEL, AlertLevel.LEVEL_1.name) ?: AlertLevel.LEVEL_1.name
        val parsed = runCatching { AlertLevel.valueOf(levelStr) }.getOrDefault(AlertLevel.LEVEL_1)
        return if (parsed == AlertLevel.NONE) AlertLevel.LEVEL_1 else parsed
    }

    fun checkAndRecover(context: Context): Boolean {
        if (!isEmergencyInterrupted()) return false

        val sessionId = getInterruptedSessionId()
        val level = getInterruptedLevel()
        val isDuress = isInterruptedDuress()
        Log.w(TAG, "RECOVERING INTERRUPTED EMERGENCY! Session #$sessionId, Level $level, Duress=$isDuress after process termination.")

        try {
            AlertForegroundService.startAlert(
                context = context,
                level = level,
                isDuress = isDuress
            )
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to resume AlertForegroundService during recovery: ${e.message}", e)
            return false
        }
    }

    companion object {
        private const val TAG = "EmergencyRecovery"
        private const val PREFS_NAME = "safeguard_emergency_recovery"
        private const val KEY_IS_ACTIVE = "is_emergency_active"
        private const val KEY_SESSION_ID = "active_session_id"
        private const val KEY_LEVEL = "active_level"
        private const val KEY_IS_DURESS = "active_is_duress"
        private const val KEY_TIMESTAMP = "active_timestamp"
        private const val MAX_RECOVERY_WINDOW_MS = 3600_000L // 1 hour recovery window
    }
}
