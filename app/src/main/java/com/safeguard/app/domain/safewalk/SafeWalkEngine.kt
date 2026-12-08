package com.safeguard.app.domain.safewalk

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import com.safeguard.app.domain.model.AlertLevel
import com.safeguard.app.service.AlertForegroundService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

sealed class SafeWalkState {
    object Idle : SafeWalkState()
    data class Active(val remainingSeconds: Int, val totalDurationSeconds: Int) : SafeWalkState()
    data class Challenge(val secondsLeft: Int) : SafeWalkState()
    object Completed : SafeWalkState()
    object Escalated : SafeWalkState()
}

/**
 * State machine managing the Safe Walk countdown timer and 30-second challenge window.
 *
 * Requirements (Spec Section 2.9):
 * - Countdown timer (5-120 min).
 * - When expired, a 30s challenge is presented.
 * - Failure to enter PIN within 30s escalates immediately to Level 2 emergency alert.
 * - Duress PIN secretly triggers Level 2 alert with duress flag while feigning cancellation.
 */
@Singleton
class SafeWalkEngine(
    private val context: Context,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Main
) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(context, Dispatchers.Main)

    private val scope = CoroutineScope(dispatcher + SupervisorJob())
    private val _walkState = MutableStateFlow<SafeWalkState>(SafeWalkState.Idle)
    val walkState: StateFlow<SafeWalkState> = _walkState.asStateFlow()

    private var walkJob: Job? = null
    private var challengeJob: Job? = null
    @Volatile
    private var remainingSec: Int = 0
    @Volatile
    private var totalDurationSec: Int = 0

    val isRunning: Boolean get() = _walkState.value is SafeWalkState.Active || _walkState.value is SafeWalkState.Challenge

    @Synchronized
    fun startWalk(durationMinutes: Int, escalationLevel: AlertLevel = AlertLevel.LEVEL_1) {
        stopWalk()
        totalDurationSec = durationMinutes * 60
        remainingSec = totalDurationSec
        _walkState.value = SafeWalkState.Active(remainingSec, totalDurationSec)
        Log.i(TAG, "Safe Walk started for $durationMinutes minutes ($totalDurationSec seconds)")

        walkJob = scope.launch {
            while (isActive && remainingSec > 0) {
                delay(1000L)
                remainingSec--
                val currentRemaining = remainingSec
                _walkState.value = SafeWalkState.Active(currentRemaining, totalDurationSec)

                // 5-minute and 1-minute reminder vibrations
                if (currentRemaining == 300 || currentRemaining == 60) {
                    vibrateGentleReminder()
                }
            }

            if (remainingSec <= 0) {
                startChallengePhase(escalationLevel)
            }
        }
    }

    /**
     * Extends the active SafeWalk timer to handle travel delays gracefully.
     */
    @Synchronized
    fun extendWalk(additionalMinutes: Int) {
        val current = _walkState.value
        if (current is SafeWalkState.Active) {
            val addedSec = additionalMinutes * 60
            remainingSec += addedSec
            totalDurationSec += addedSec
            _walkState.value = SafeWalkState.Active(remainingSec, totalDurationSec)
            Log.i(TAG, "SafeWalk extended by $additionalMinutes minutes. Remaining: $remainingSec s")
        }
    }

    private fun startChallengePhase(escalationLevel: AlertLevel = AlertLevel.LEVEL_1) {
        Log.w(TAG, "Safe Walk timer expired! Starting 30s emergency challenge")
        vibrateChallengeAlarm()
        _walkState.value = SafeWalkState.Challenge(CHALLENGE_DURATION_SECONDS)

        challengeJob = scope.launch {
            var challengeLeft = CHALLENGE_DURATION_SECONDS
            while (isActive && challengeLeft > 0) {
                delay(1000L)
                challengeLeft--
                _walkState.value = SafeWalkState.Challenge(challengeLeft)
            }

            if (challengeLeft <= 0) {
                escalate(escalationLevel)
            }
        }
    }

    private fun escalate(level: AlertLevel = AlertLevel.LEVEL_1) {
        Log.e(TAG, "Safe Walk 30s challenge expired without PIN! Escalating to $level alert")
        _walkState.value = SafeWalkState.Escalated
        AlertForegroundService.startAlert(context, level, isDuress = false)
    }

    @Synchronized
    fun onPinVerified(isDuress: Boolean) {
        Log.i(TAG, "Safe Walk PIN verified. Duress=$isDuress")
        stopWalk()

        if (isDuress) {
            // Duress PIN entered: fake cancel in UI, but trigger silent emergency alert
            _walkState.value = SafeWalkState.Completed
            AlertForegroundService.startAlert(context, AlertLevel.LEVEL_2, isDuress = true)
        } else {
            _walkState.value = SafeWalkState.Completed
        }
    }

    @Synchronized
    fun stopWalk() {
        walkJob?.cancel()
        walkJob = null
        challengeJob?.cancel()
        challengeJob = null
        if (_walkState.value !is SafeWalkState.Idle && _walkState.value !is SafeWalkState.Escalated) {
            _walkState.value = SafeWalkState.Idle
        }
    }

    private fun vibrateGentleReminder() {
        val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(VibrationEffect.createOneShot(200, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(200)
        }
    }

    private fun vibrateChallengeAlarm() {
        val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        val pattern = longArrayOf(0, 500, 200, 500, 200, 800)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(pattern, -1)
        }
    }

    companion object {
        private const val TAG = "SafeWalkEngine"
        const val CHALLENGE_DURATION_SECONDS = 30
    }
}
