package com.safeguard.app.domain.trigger

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import android.widget.Toast
import com.safeguard.app.domain.model.AlertLevel
import com.safeguard.app.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TriggerManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository
) {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val pressCounter = PressCounter()
    private var windowJob: Job? = null

    private val _triggerEvents = MutableSharedFlow<PressResult.TriggerFired>(extraBufferCapacity = 10)
    val triggerEvents: SharedFlow<PressResult.TriggerFired> = _triggerEvents.asSharedFlow()

    private val _pressEvents = MutableSharedFlow<PressResult.PressAccepted>(extraBufferCapacity = 10)
    val pressEvents: SharedFlow<PressResult.PressAccepted> = _pressEvents.asSharedFlow()

    private var isTestMode = false

    init {
        scope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                pressCounter.windowMs = settings.windowMs
                isTestMode = settings.testMode
            }
        }
    }

    /**
     * Entry point for all hardware and virtual triggers.
     *
     * @return True if the event should be swallowed (consumed) by the caller (e.g. AccessibilityService),
     *         false if the system should allow normal event propagation.
     */
    fun onTriggerInput(
        source: TriggerSource = TriggerSource.VOLUME_KEY,
        isRepeat: Boolean = false
    ): Boolean {
        val result = pressCounter.registerPress(source, isRepeat)

        when (result) {
            is PressResult.PressAccepted -> {
                vibrateSingle()
                _pressEvents.tryEmit(result)
                scheduleWindowTimeoutCheck()
                return result.shouldSwallowKey
            }
            is PressResult.TriggerFired -> {
                windowJob?.cancel()
                vibrateDouble()
                handleTriggerFired(result)
                return true
            }
            is PressResult.Ignored -> {
                return false
            }
        }
    }

    /**
     * Direct escalation shortcut for UI panic buttons, widgets, or tiles.
     */
    fun triggerDirect(level: AlertLevel, source: TriggerSource) {
        windowJob?.cancel()
        vibrateDouble()
        val fired = PressResult.TriggerFired(level, source)
        if (level == AlertLevel.LEVEL_1) {
            pressCounter.setLevel1Active()
        } else {
            pressCounter.clearLevel1Active()
        }
        handleTriggerFired(fired)
    }

    fun clearActiveAlert() {
        windowJob?.cancel()
        pressCounter.clearLevel1Active()
    }

    private fun scheduleWindowTimeoutCheck() {
        windowJob?.cancel()
        windowJob = scope.launch {
            delay(pressCounter.windowMs + 50L)
            val timeoutResult = pressCounter.checkWindowTimeout()
            if (timeoutResult is PressResult.TriggerFired) {
                vibrateDouble()
                handleTriggerFired(timeoutResult)
            }
        }
    }

    private fun handleTriggerFired(event: PressResult.TriggerFired) {
        Log.i(TAG, "Trigger fired: Level=${event.level}, Source=${event.source}, TestMode=$isTestMode")

        if (isTestMode) {
            Toast.makeText(
                context,
                "TEST MODE: ${event.level} fired via ${event.source}! (No real alerts sent)",
                Toast.LENGTH_LONG
            ).show()
        } else {
            com.safeguard.app.service.AlertForegroundService.startAlert(context, event.level)
        }

        _triggerEvents.tryEmit(event)
    }

    private fun vibrateSingle() {
        val vibrator = context.getSystemService(Vibrator::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(50)
        }
    }

    private fun vibrateDouble() {
        val vibrator = context.getSystemService(Vibrator::class.java)
        val pattern = longArrayOf(0, 150, 100, 150)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(pattern, -1)
        }
    }

    companion object {
        private const val TAG = "TriggerManager"
    }
}
