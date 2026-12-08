package com.safeguard.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.util.Log
import com.safeguard.app.R
import com.safeguard.app.data.local.location.LocationTracker
import com.safeguard.app.domain.alert.sender.SmsSender
import com.safeguard.app.domain.repository.ContactRepository
import com.safeguard.app.domain.repository.SettingsRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LowBatteryAlertHandler(
    private val contactRepository: ContactRepository,
    private val settingsRepository: SettingsRepository,
    private val locationTracker: LocationTracker,
    private val smsSender: SmsSender,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    @Inject
    constructor(
        contactRepository: ContactRepository,
        settingsRepository: SettingsRepository,
        locationTracker: LocationTracker,
        smsSender: SmsSender
    ) : this(contactRepository, settingsRepository, locationTracker, smsSender, Dispatchers.IO)

    private val scope = CoroutineScope(dispatcher + SupervisorJob())
    @Volatile
    private var hasTriggeredForCycle = false

    fun checkBatteryLevel(context: Context, batteryPercent: Int, onComplete: () -> Unit = {}) {
        if (batteryPercent > RESET_THRESHOLD_PERCENT) {
            hasTriggeredForCycle = false
            onComplete()
            return
        }

        if (hasTriggeredForCycle) {
            onComplete()
            return
        }
        hasTriggeredForCycle = true

        scope.launch {
            try {
                val settings = settingsRepository.settingsFlow.first()
                if (batteryPercent <= settings.lowBatteryPercent) {
                    Log.w(TAG, "Battery level critical ($batteryPercent%). Dispatching single emergency SMS alert.")

                    val location = locationTracker.getHighAccuracyLocation(5000L)
                    val mapsUrl = location?.toMapsUrl() ?: "https://maps.google.com"
                    val messageText = context.getString(R.string.low_battery_sms_template, batteryPercent, mapsUrl)

                    val contacts = contactRepository.getAllContacts()
                    contacts.forEach { contact ->
                        launch {
                            runCatching {
                                smsSender.sendEmergencySms(
                                    sessionId = 0L,
                                    contact = contact,
                                    messageText = messageText,
                                    simSubId = settings.simSubId,
                                    isTestMode = settings.testMode
                                )
                            }.onFailure { e ->
                                Log.w(TAG, "Failed to send low battery SMS to ${contact.phone}: ${e.message}")
                            }
                        }
                    }
                } else {
                    hasTriggeredForCycle = false
                }
            } finally {
                onComplete()
            }
        }
    }

    companion object {
        private const val TAG = "LowBatteryAlertHandler"
        private const val RESET_THRESHOLD_PERCENT = 15
    }
}

@AndroidEntryPoint
class BatteryReceiver : BroadcastReceiver() {

    @Inject
    lateinit var alertHandler: LowBatteryAlertHandler

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BATTERY_CHANGED || action == Intent.ACTION_BATTERY_LOW) {
            var level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            var scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            if (level < 0 || scale <= 0) {
                val sticky = context.applicationContext.registerReceiver(
                    null,
                    android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED)
                )
                level = sticky?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
                scale = sticky?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            }
            val batteryPct = if (level >= 0 && scale > 0) {
                ((level / scale.toFloat()) * 100).toInt()
            } else if (action == Intent.ACTION_BATTERY_LOW) {
                15
            } else {
                -1
            }

            if (batteryPct >= 0) {
                val pendingResult = goAsync()
                alertHandler.checkBatteryLevel(context, batteryPct) {
                    pendingResult.finish()
                }
            }
        } else if (action == Intent.ACTION_BATTERY_OKAY) {
            alertHandler.checkBatteryLevel(context, 20)
        }
    }
}
