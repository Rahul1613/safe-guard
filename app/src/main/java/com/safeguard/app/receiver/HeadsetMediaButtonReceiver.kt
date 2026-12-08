package com.safeguard.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import android.view.KeyEvent
import com.safeguard.app.domain.model.AlertLevel
import com.safeguard.app.domain.trigger.TriggerManager
import com.safeguard.app.domain.trigger.TriggerSource
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Handles media button presses from wired headphones or Bluetooth headsets.
 * 4 rapid clicks on the Play/Pause button triggers a discreet Level 1 SOS
 * without taking the phone out of a pocket or bag.
 */
@AndroidEntryPoint
class HeadsetMediaButtonReceiver : BroadcastReceiver() {

    @Inject
    lateinit var triggerManager: TriggerManager

    override fun onReceive(context: Context?, intent: Intent?) {
        if (intent?.action != Intent.ACTION_MEDIA_BUTTON) return

        val keyEvent = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
        } ?: return
        if (keyEvent.action != KeyEvent.ACTION_DOWN) return

        val keyCode = keyEvent.keyCode
        if (keyCode == KeyEvent.KEYCODE_HEADSETHOOK ||
            keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE ||
            keyCode == KeyEvent.KEYCODE_MEDIA_PLAY
        ) {
            val shouldFire = synchronized(lock) {
                val now = System.currentTimeMillis()
                if (now - lastClickTimestamp > CLICK_WINDOW_MS) {
                    clickCount = 1
                } else {
                    clickCount++
                }
                lastClickTimestamp = now
                Log.d(TAG, "Headset button clicked: count=$clickCount")

                if (clickCount >= REQUIRED_CLICKS) {
                    clickCount = 0
                    true
                } else {
                    false
                }
            }

            if (shouldFire) {
                if (isOrderedBroadcast) {
                    abortBroadcast()
                }
                Log.w(TAG, "4 Headset clicks detected! Firing discreet Level 1 Emergency SOS.")
                triggerManager.fireEmergencyTrigger(AlertLevel.LEVEL_1, TriggerSource.HEADSET_BUTTON)
            }
        }
    }

    companion object {
        private const val TAG = "HeadsetMediaReceiver"
        private const val CLICK_WINDOW_MS = 2500L
        private const val REQUIRED_CLICKS = 4
        private val lock = Any()

        private var clickCount = 0
        private var lastClickTimestamp = 0L
    }
}
