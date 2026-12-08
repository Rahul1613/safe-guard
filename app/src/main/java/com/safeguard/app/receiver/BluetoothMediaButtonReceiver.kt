package com.safeguard.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import android.view.KeyEvent
import com.safeguard.app.domain.trigger.TriggerManager
import com.safeguard.app.domain.trigger.TriggerSource
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class BluetoothMediaButtonReceiver : BroadcastReceiver() {

    @Inject
    lateinit var triggerManager: TriggerManager

    override fun onReceive(context: Context, intent: Intent) {
        if (Intent.ACTION_MEDIA_BUTTON == intent.action) {
            val keyEvent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
            }

            if (keyEvent?.action == KeyEvent.ACTION_DOWN) {
                Log.i(TAG, "Bluetooth headset/earbud button pressed: keyCode=${keyEvent.keyCode}")
                triggerManager.fireEmergencyTrigger(
                    com.safeguard.app.domain.model.AlertLevel.LEVEL_1,
                    TriggerSource.BLUETOOTH_BUTTON
                )
            }
        }
    }

    companion object {
        private const val TAG = "BluetoothMediaButton"
    }
}
