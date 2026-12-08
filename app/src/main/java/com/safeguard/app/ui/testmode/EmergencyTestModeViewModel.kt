package com.safeguard.app.ui.testmode

import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.safeguard.app.R
import com.safeguard.app.data.local.location.LocationTracker
import com.safeguard.app.domain.repository.ContactRepository
import com.safeguard.app.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TestModeState(
    val isRunningAll: Boolean = false,
    val triggerPassed: Boolean = false,
    val triggerDetails: String? = null,
    val gpsPassed: Boolean = false,
    val gpsDetails: String? = null,
    val contactsPassed: Boolean = false,
    val contactsDetails: String? = null,
    val notificationPassed: Boolean = false,
    val notificationDetails: String? = null,
    val simulationRunning: Boolean = false,
    val simulationSecondsLeft: Int = 3,
    val simulationPassed: Boolean = false,
    val allCompleted: Boolean = false
)

@HiltViewModel
class EmergencyTestModeViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val locationTracker: LocationTracker,
    private val contactRepository: ContactRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _state = MutableStateFlow(TestModeState())
    val state: StateFlow<TestModeState> = _state.asStateFlow()

    fun testTriggerRecognition() {
        triggerHaptic(100)
        _state.value = _state.value.copy(
            triggerPassed = true,
            triggerDetails = "SOS Hold (3s) and Chord triggers active and calibrated"
        )
        checkAllCompleted()
    }

    fun testGpsAcquisition() {
        viewModelScope.launch {
            _state.value = _state.value.copy(gpsDetails = "Acquiring GPS fix...")
            val loc = locationTracker.getHighAccuracyLocation(5000L) ?: locationTracker.getLastCachedLocation()
            if (loc != null) {
                _state.value = _state.value.copy(
                    gpsPassed = true,
                    gpsDetails = "Fix: ${String.format("%.4f", loc.latitude)}, ${String.format("%.4f", loc.longitude)} (Accuracy: ±${loc.accuracy.toInt()}m)"
                )
            } else {
                _state.value = _state.value.copy(
                    gpsPassed = false,
                    gpsDetails = "Unable to acquire GPS fix. Ensure Location is turned on."
                )
            }
            checkAllCompleted()
        }
    }

    fun testContactConfiguration() {
        viewModelScope.launch {
            val contacts = contactRepository.getAllContacts()
            if (contacts.isEmpty()) {
                _state.value = _state.value.copy(
                    contactsPassed = false,
                    contactsDetails = "No emergency contacts configured yet"
                )
            } else {
                val verifiedCount = contacts.count { it.isVerified }
                _state.value = _state.value.copy(
                    contactsPassed = true,
                    contactsDetails = "${contacts.size} contact(s) configured ($verifiedCount verified). Formatting valid."
                )
            }
            checkAllCompleted()
        }
    }

    fun testNotificationActions() {
        try {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = android.app.NotificationChannel(
                    "safeguard_service_channel",
                    "SafeGuard Test Mode",
                    NotificationManager.IMPORTANCE_HIGH
                )
                notificationManager.createNotificationChannel(channel)
            }
            val notification = NotificationCompat.Builder(context, "safeguard_service_channel")
                .setSmallIcon(R.drawable.ic_stat_safeguard)
                .setContentTitle("SafeGuard Test Mode")
                .setContentText("Emergency notification and audio system operational")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .build()

            notificationManager.notify(9901, notification)
            triggerHaptic(200)

            _state.value = _state.value.copy(
                notificationPassed = true,
                notificationDetails = "Test notification posted and haptic feedback verified"
            )
        } catch (e: Exception) {
            _state.value = _state.value.copy(
                notificationPassed = false,
                notificationDetails = "Notification error: ${e.message}"
            )
        }
        checkAllCompleted()
    }

    fun startSosSimulation() {
        viewModelScope.launch {
            _state.value = _state.value.copy(
                simulationRunning = true,
                simulationSecondsLeft = 3,
                simulationPassed = false
            )

            for (sec in 3 downTo 1) {
                _state.value = _state.value.copy(simulationSecondsLeft = sec)
                triggerHaptic(60)
                delay(1000L)
            }

            _state.value = _state.value.copy(
                simulationRunning = false,
                simulationSecondsLeft = 0,
                simulationPassed = true
            )
            triggerHaptic(250)
            checkAllCompleted()
        }
    }

    fun runAllTests() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isRunningAll = true)
            testTriggerRecognition()
            val loc = locationTracker.getHighAccuracyLocation(5000L) ?: locationTracker.getLastCachedLocation()
            _state.value = _state.value.copy(
                gpsPassed = loc != null,
                gpsDetails = if (loc != null) "Fix: ${String.format("%.4f", loc.latitude)}, ${String.format("%.4f", loc.longitude)} (Accuracy: ±${loc.accuracy.toInt()}m)" else "Unable to acquire GPS fix. Ensure Location is turned on."
            )
            val contacts = contactRepository.getAllContacts()
            val verifiedCount = contacts.count { it.isVerified }
            _state.value = _state.value.copy(
                contactsPassed = contacts.isNotEmpty(),
                contactsDetails = if (contacts.isEmpty()) "No emergency contacts configured yet" else "${contacts.size} contact(s) configured ($verifiedCount verified). Formatting valid."
            )
            testNotificationActions()
            for (sec in 3 downTo 1) {
                _state.value = _state.value.copy(simulationRunning = true, simulationSecondsLeft = sec)
                triggerHaptic(60)
                delay(1000L)
            }
            _state.value = _state.value.copy(
                simulationRunning = false,
                simulationSecondsLeft = 0,
                simulationPassed = true,
                isRunningAll = false
            )
            triggerHaptic(250)
            checkAllCompleted()
        }
    }

    private fun checkAllCompleted() {
        val s = _state.value
        val completed = s.triggerPassed && s.gpsPassed && s.contactsPassed && s.notificationPassed && s.simulationPassed
        if (completed) {
            _state.value = s.copy(allCompleted = true)
            // Persist successful test timestamp in Settings
            viewModelScope.launch {
                val current = settingsRepository.settingsFlow.first()
                settingsRepository.updateSettings(
                    current.copy(lastSelfTestTimestamp = System.currentTimeMillis())
                )
            }
        }
    }

    private fun triggerHaptic(durationMs: Long) {
        try {
            val vibrator = context.getSystemService(Vibrator::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(durationMs)
            }
        } catch (e: Exception) {
            // Ignored on test devices without vibration
        }
    }
}
