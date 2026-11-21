package com.safeguard.app.service

import android.accessibilityservice.AccessibilityService
import android.util.Log
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.safeguard.app.domain.trigger.TriggerManager
import com.safeguard.app.domain.trigger.TriggerSource
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class SafeGuardAccessibilityService : AccessibilityService() {

    @Inject
    lateinit var triggerManager: TriggerManager

    private var isSwallowingKeys = false

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val keyCode = event.keyCode
        val isVolumeKey = keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN

        if (!isVolumeKey) {
            return super.onKeyEvent(event)
        }

        if (event.action == KeyEvent.ACTION_DOWN) {
            val isRepeat = event.repeatCount > 0
            isSwallowingKeys = triggerManager.onTriggerInput(
                source = TriggerSource.VOLUME_KEY,
                isRepeat = isRepeat
            )
            Log.d(TAG, "Volume key down (code=$keyCode, repeat=$isRepeat), swallow=$isSwallowingKeys")
            return isSwallowingKeys
        } else if (event.action == KeyEvent.ACTION_UP) {
            // If the sequence is actively swallowing keys, consume the ACTION_UP too
            return isSwallowingKeys
        }

        return super.onKeyEvent(event)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Will be used in Phase 8 for Mode B WhatsApp auto-send detection
    }

    override fun onInterrupt() {
        Log.w(TAG, "SafeGuardAccessibilityService interrupted")
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.i(TAG, "SafeGuardAccessibilityService connected and filtering volume keys")
    }

    companion object {
        private const val TAG = "SafeGuardA11yService"
    }
}
