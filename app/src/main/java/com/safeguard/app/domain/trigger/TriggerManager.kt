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

    @Volatile
    private var isTestMode = false
    @Volatile
    private var lastFiredTimestamp = 0L

    /**
     * Pocket Mode Guard: True when the proximity sensor detects the device is inside a pocket or bag.
     * When true, ambiguous 2-press volume timeout triggers are suppressed.
     */
    @Volatile
    var isPocketCovered: Boolean = false

    private val audioManager by lazy {
        context.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager
    }

    private val powerManager by lazy {
        context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
    }

    private val keyguardManager by lazy {
        context.getSystemService(Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager
    }

    init {
        scope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                pressCounter.windowMs = settings.windowMs
                isTestMode = settings.testMode
            }
        }
    }

    /**
     * Checks if active media playback (Spotify, YouTube, Instagram) or a phone call is in progress.
     */
    fun isMediaOrCallActive(): Boolean {
        val am = audioManager ?: return false
        val isMusic = am.isMusicActive
        val isCall = am.mode == android.media.AudioManager.MODE_IN_CALL ||
                     am.mode == android.media.AudioManager.MODE_IN_COMMUNICATION ||
                     am.mode == android.media.AudioManager.MODE_RINGTONE
        return isMusic || isCall
    }

    /**
     * Screen-On & Unlocked Context Check:
     * When user is actively using their phone with the screen ON and unlocked,
     * volume button clicks are media/notification adjustments 99% of the time.
     */
    fun isScreenOnAndUnlocked(): Boolean {
        val isInteractive = powerManager?.isInteractive ?: false
        val isLocked = keyguardManager?.isKeyguardLocked ?: false
        return isInteractive && !isLocked
    }

    /**
     * Entry point for all hardware and virtual triggers.
     *
     * @return True if the event should be swallowed (consumed) by the caller (e.g. AccessibilityService),
     *         false if the system should allow normal event propagation.
     */
    fun onTriggerInput(
        source: TriggerSource = TriggerSource.VOLUME_KEY,
        isRepeat: Boolean = false,
        keyCode: Int = 0
    ): Boolean {
        if (source == TriggerSource.VOLUME_KEY) {
            val mediaActive = isMediaOrCallActive()
            val screenActive = isScreenOnAndUnlocked()
            if (mediaActive || isPocketCovered || screenActive) {
                Log.d(TAG, "Volume trigger input ignored by false-alarm guard (media=$mediaActive, pocket=$isPocketCovered, screen=$screenActive)")
                return false
            }
        }

        val result = pressCounter.registerPress(source, isRepeat, keyCode)

        when (result) {
            is PressResult.PressAccepted -> {
                vibrateSingle()
                _pressEvents.tryEmit(result)
                scheduleWindowTimeoutCheck()
                return result.shouldSwallowKey
            }
            is PressResult.TriggerFired -> {
                windowJob?.cancel()
                lastFiredTimestamp = System.currentTimeMillis()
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
     * Dedicated hardware SOS trigger (e.g. 3-second hold or Volume Up+Down chord).
     * Bypasses click counters to guarantee deliberate activation without false alarms.
     */
    fun triggerDedicatedHold(
        level: AlertLevel = AlertLevel.LEVEL_2,
        source: TriggerSource = TriggerSource.VOLUME_KEY
    ) {
        val now = System.currentTimeMillis()
        if (now - lastFiredTimestamp < TRIGGER_COOLDOWN_MS) {
            Log.d(TAG, "Dedicated trigger ignored due to cooldown (${(TRIGGER_COOLDOWN_MS - (now - lastFiredTimestamp)) / 1000}s remaining)")
            return
        }
        lastFiredTimestamp = now
        val result = pressCounter.registerDedicatedHold(source, level)
        if (result is PressResult.TriggerFired) {
            windowJob?.cancel()
            vibrateDouble()
            handleTriggerFired(result)
        }
    }

    /**
     * Direct escalation shortcut for UI panic buttons, widgets, or tiles.
     */
    fun triggerDirect(level: AlertLevel, source: TriggerSource) {
        val now = System.currentTimeMillis()
        if (now - lastFiredTimestamp < TRIGGER_COOLDOWN_MS && level != AlertLevel.LEVEL_2) {
            Log.d(TAG, "Direct trigger ignored due to active cooldown")
            return
        }
        lastFiredTimestamp = now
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
                // False-alarm protection for 2-press timeout:
                // If media is playing, device is in a call, device is inside pocket,
                // or screen is ON and unlocked (interactive app usage),
                // suppress ambiguous 2-press Level 1 volume alert.
                if (timeoutResult.level == AlertLevel.LEVEL_1 && timeoutResult.source == TriggerSource.VOLUME_KEY) {
                    val mediaActive = isMediaOrCallActive()
                    val screenActive = isScreenOnAndUnlocked()
                    if (mediaActive || isPocketCovered || screenActive) {
                        Log.i(TAG, "Suppressed Level 1 trigger (False-alarm filter: mediaActive=$mediaActive, pocketCovered=$isPocketCovered, screenActive=$screenActive)")
                        pressCounter.reset()
                        return@launch
                    }
                }
                vibrateDouble()
                handleTriggerFired(timeoutResult)
            }
        }
    }

    fun fireEmergencyTrigger(level: AlertLevel, source: TriggerSource) {
        val now = System.currentTimeMillis()
        if (now - lastFiredTimestamp < TRIGGER_COOLDOWN_MS) {
            Log.d(TAG, "Suppressed $source trigger during cooldown period.")
            return
        }
        lastFiredTimestamp = now
        if (level == AlertLevel.LEVEL_1) {
            pressCounter.setLevel1Active()
        } else {
            pressCounter.clearLevel1Active()
        }
        vibrateDouble()
        handleTriggerFired(PressResult.TriggerFired(level, source))
    }

    private fun handleTriggerFired(event: PressResult.TriggerFired) {
        Log.i(TAG, "Trigger fired: Level=${event.level}, Source=${event.source}, TestMode=$isTestMode")

        if (isTestMode) {
            scope.launch(Dispatchers.Main) {
                Toast.makeText(
                    context,
                    "TEST MODE: ${event.level} fired via ${event.source}! (No real alerts sent)",
                    Toast.LENGTH_LONG
                ).show()
            }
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
        const val TRIGGER_COOLDOWN_MS = 30_000L // 30 seconds cooldown between repeated triggers
    }
}
