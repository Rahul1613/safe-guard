package com.safeguard.app.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Build
import android.util.Log
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.safeguard.app.domain.alert.sender.WhatsAppAutoSendController
import com.safeguard.app.domain.trigger.TriggerManager
import com.safeguard.app.domain.trigger.TriggerSource
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class SafeGuardAccessibilityService : AccessibilityService() {

    @Inject
    lateinit var triggerManager: TriggerManager

    @Inject
    lateinit var whatsAppAutoSendController: WhatsAppAutoSendController

    private var isSwallowingKeys = false
    private var volUpHoldJob: kotlinx.coroutines.Job? = null
    private var volDownHoldJob: kotlinx.coroutines.Job? = null
    private var chordJob: kotlinx.coroutines.Job? = null
    private var isVolUpPressed = false
    private var isVolDownPressed = false
    private val serviceScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main + kotlinx.coroutines.SupervisorJob())

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val keyCode = event.keyCode
        val isVolumeKey = keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_UP

        if (!isVolumeKey) {
            return super.onKeyEvent(event)
        }

        if (event.action == KeyEvent.ACTION_DOWN) {
            val isRepeat = event.repeatCount > 0

            if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) isVolUpPressed = true
            if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) isVolDownPressed = true

            // Dedicated Chord Trigger: Volume Up + Down held simultaneously for 2 seconds
            if (isVolUpPressed && isVolDownPressed && chordJob == null) {
                chordJob = serviceScope.launch {
                    kotlinx.coroutines.delay(2000L)
                    Log.i(TAG, "Volume Up+Down chord held for 2s! Dedicated SOS triggered.")
                    triggerManager.triggerDedicatedHold(com.safeguard.app.domain.model.AlertLevel.LEVEL_2, TriggerSource.VOLUME_KEY)
                }
            }

            // Dedicated Long Press: 3-Second Single Volume Key Hold (tracked per key)
            if (!isRepeat) {
                if (keyCode == KeyEvent.KEYCODE_VOLUME_UP && volUpHoldJob == null) {
                    volUpHoldJob = serviceScope.launch {
                        kotlinx.coroutines.delay(3000L)
                        Log.i(TAG, "Volume Up key held for 3 seconds! Panic SOS triggered.")
                        triggerManager.triggerDedicatedHold(com.safeguard.app.domain.model.AlertLevel.LEVEL_2, TriggerSource.VOLUME_KEY)
                    }
                } else if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN && volDownHoldJob == null) {
                    volDownHoldJob = serviceScope.launch {
                        kotlinx.coroutines.delay(3000L)
                        Log.i(TAG, "Volume Down key held for 3 seconds! Panic SOS triggered.")
                        triggerManager.triggerDedicatedHold(com.safeguard.app.domain.model.AlertLevel.LEVEL_2, TriggerSource.VOLUME_KEY)
                    }
                }
            }

            isSwallowingKeys = triggerManager.onTriggerInput(
                source = TriggerSource.VOLUME_KEY,
                isRepeat = isRepeat,
                keyCode = keyCode
            )
            Log.d(TAG, "Volume key down (code=$keyCode, repeat=$isRepeat), swallow=$isSwallowingKeys")
            return isSwallowingKeys
        } else if (event.action == KeyEvent.ACTION_UP) {
            if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
                isVolUpPressed = false
                volUpHoldJob?.cancel()
                volUpHoldJob = null
            }
            if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
                isVolDownPressed = false
                volDownHoldJob?.cancel()
                volDownHoldJob = null
            }

            if (!isVolUpPressed || !isVolDownPressed) {
                chordJob?.cancel()
                chordJob = null
            }

            return isSwallowingKeys
        }

        return super.onKeyEvent(event)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Privacy by design: never read or inspect window content or third-party app UIs.
    }

    override fun onInterrupt() {
        isVolUpPressed = false
        isVolDownPressed = false
        chordJob?.cancel()
        chordJob = null
        volUpHoldJob?.cancel()
        volUpHoldJob = null
        volDownHoldJob?.cancel()
        volDownHoldJob = null
        Log.w(TAG, "SafeGuardAccessibilityService interrupted")
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.i(TAG, "SafeGuardAccessibilityService connected and filtering volume keys")
        whatsAppAutoSendController.onPerformGestureClick = { x, y ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                val path = Path().apply { moveTo(x, y) }
                val stroke = GestureDescription.StrokeDescription(path, 0, 100)
                val gesture = GestureDescription.Builder().addStroke(stroke).build()
                dispatchGesture(gesture, null, null)
                Log.i(TAG, "Dispatched physical tap gesture at ($x, $y)")
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        volUpHoldJob?.cancel()
        volDownHoldJob?.cancel()
        chordJob?.cancel()
        serviceScope.cancel()
        whatsAppAutoSendController.onPerformGestureClick = null
    }

    companion object {
        private const val TAG = "SafeGuardA11yService"
    }
}
